package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.border
import com.tencent.kuikly.compose.foundation.clickable
import com.tencent.kuikly.compose.foundation.layout.Arrangement
import com.tencent.kuikly.compose.foundation.layout.ExperimentalLayoutApi
import com.tencent.kuikly.compose.foundation.layout.FlowRow
import com.tencent.kuikly.compose.foundation.layout.Row
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.shape.RoundedCornerShape
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.draw.clip
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.text.font.FontWeight
import com.tencent.kuikly.compose.ui.text.style.TextOverflow
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatStrings
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

public const val CHAT_AI_CITATIONS_METADATA_KEY: String = "ai.citations"
public const val CHAT_AI_FEEDBACK_METADATA_KEY: String = "ai.feedback"

public enum class ChatAiFeedback {
    NONE,
    LIKED,
    DISLIKED,
}

public data class ChatCitation(
    val id: String,
    val title: String,
    val url: String = "",
    val snippet: String = "",
)

public data class ChatAiActions(
    val showActionBar: Boolean = true,
    val onCopy: ((ChatMessage) -> Unit)? = null,
    val onRegenerate: ((ChatMessage) -> Unit)? = null,
    val onFeedback: ((ChatMessage, ChatAiFeedback) -> Unit)? = null,
    val feedbackForMessage: (ChatMessage) -> ChatAiFeedback = { parseFeedbackFromMetadata(it) },
    val citationsForMessage: (ChatMessage) -> List<ChatCitation> = { parseCitationsFromMetadata(it) },
    val onCitationClick: ((ChatMessage, ChatCitation) -> Unit)? = null,
)

internal fun parseFeedbackFromMetadata(message: ChatMessage): ChatAiFeedback =
    when (message.metadata[CHAT_AI_FEEDBACK_METADATA_KEY]?.uppercase()) {
        "LIKED" -> ChatAiFeedback.LIKED
        "DISLIKED" -> ChatAiFeedback.DISLIKED
        else -> ChatAiFeedback.NONE
    }

internal fun parseCitationsFromMetadata(message: ChatMessage): List<ChatCitation> {
    val raw = message.metadata[CHAT_AI_CITATIONS_METADATA_KEY]?.trim().orEmpty()
    if (raw.isEmpty()) return emptyList()
    return runCatching {
        Json.parseToJsonElement(raw).jsonArray.mapIndexedNotNull { idx, elem ->
            val obj = elem.jsonObject
            val title = obj["title"]?.jsonPrimitive?.content.orEmpty()
            val url = obj["url"]?.jsonPrimitive?.content.orEmpty()
            val snippet = obj["snippet"]?.jsonPrimitive?.content.orEmpty()
            val id = obj["id"]?.jsonPrimitive?.content.orEmpty().ifBlank { "${idx + 1}" }
            if (title.isBlank() && url.isBlank()) null else ChatCitation(id, title.ifBlank { url }, url, snippet)
        }
    }.getOrDefault(emptyList())
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChatAiCitationsStrip(
    message: ChatMessage,
    citations: List<ChatCitation>,
    theme: ChatTheme,
    onCitationClick: ((ChatCitation) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    if (citations.isEmpty()) return
    FlowRow(
        modifier = modifier.padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        citations.forEachIndexed { index, citation ->
            val shape = RoundedCornerShape(10.dp)
            Row(
                modifier = Modifier
                    .clip(shape)
                    .background(Color(theme.chipBackgroundColor), shape)
                    .border(1.dp, Color(theme.chipBorderColor), shape)
                    .then(if (onCitationClick != null) Modifier.clickable { onCitationClick(citation) } else Modifier)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "[${index + 1}]",
                    color = Color(theme.accentColor),
                    fontSize = (theme.smallFontSize - 1f).sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = citation.title,
                    color = Color(theme.inkSoftColor),
                    fontSize = (theme.smallFontSize - 1f).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun ChatAiReplyActionBar(
    message: ChatMessage,
    theme: ChatTheme,
    strings: ChatStrings,
    actions: ChatAiActions,
    onCopy: (() -> Unit)?,
    onRegenerate: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    var copied by remember(message.id) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1400L)
            copied = false
        }
    }
    val currentFeedback = actions.feedbackForMessage(message)
    Row(
        modifier = modifier.padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onCopy != null) {
            AiActionChip(
                label = if (copied) "✓ ${strings.copied}" else strings.copy,
                active = copied,
                theme = theme,
                onClick = {
                    onCopy()
                    copied = true
                },
            )
        }
        if (onRegenerate != null) {
            AiActionChip(
                label = "↻ 重新生成",
                active = false,
                theme = theme,
                onClick = onRegenerate,
            )
        }
        actions.onFeedback?.let { onFeedback ->
            AiActionChip(
                label = "👍",
                active = currentFeedback == ChatAiFeedback.LIKED,
                theme = theme,
                onClick = {
                    val next = if (currentFeedback == ChatAiFeedback.LIKED) ChatAiFeedback.NONE else ChatAiFeedback.LIKED
                    onFeedback(message, next)
                },
            )
            AiActionChip(
                label = "👎",
                active = currentFeedback == ChatAiFeedback.DISLIKED,
                theme = theme,
                onClick = {
                    val next = if (currentFeedback == ChatAiFeedback.DISLIKED) ChatAiFeedback.NONE else ChatAiFeedback.DISLIKED
                    onFeedback(message, next)
                },
            )
        }
    }
}

@Composable
private fun AiActionChip(
    label: String,
    active: Boolean,
    theme: ChatTheme,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(8.dp)
    Text(
        text = label,
        color = Color(if (active) theme.accentColor else theme.inkSoftColor),
        fontSize = theme.smallFontSize.sp,
        modifier = Modifier
            .clip(shape)
            .background(
                Color(if (active) theme.accentColor else theme.surfaceMutedColor)
                    .copy(alpha = if (active) 0.14f else 1f),
                shape,
            )
            .clickable(onClickLabel = label, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}
