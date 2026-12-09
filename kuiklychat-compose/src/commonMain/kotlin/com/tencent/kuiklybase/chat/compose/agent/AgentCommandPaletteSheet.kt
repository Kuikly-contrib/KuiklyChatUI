package com.tencent.kuiklybase.chat.compose.agent

import androidx.compose.runtime.Composable
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.clickable
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.Row
import com.tencent.kuikly.compose.foundation.layout.Spacer
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.height
import com.tencent.kuikly.compose.foundation.layout.heightIn
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.lazy.LazyColumn
import com.tencent.kuikly.compose.foundation.lazy.items
import com.tencent.kuikly.compose.material3.ModalBottomSheet
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.platform.LocalConfiguration
import com.tencent.kuikly.compose.ui.semantics.contentDescription
import com.tencent.kuikly.compose.ui.semantics.semantics
import com.tencent.kuikly.compose.ui.text.font.FontWeight
import com.tencent.kuikly.compose.ui.text.style.TextOverflow
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import com.tencent.kuiklybase.chat.compose.core.ChatTheme

public data class AgentSlashCommand(
    val name: String,
    val description: String = "",
    val argumentHint: String = "",
    val group: String = "command",
)

@Composable
public fun AgentCommandPaletteSheet(
    visible: Boolean,
    commands: List<AgentSlashCommand>,
    loading: Boolean = false,
    error: String = "",
    title: String = "斜杠命令与技能",
    theme: ChatTheme = ChatTheme.Default,
    onRefresh: (() -> Unit)? = null,
    onSelect: (AgentSlashCommand) -> Unit,
    onDismiss: () -> Unit,
) {
    if (!visible) return
    val listHeight = (LocalConfiguration.current.pageViewHeight * 0.56f).coerceAtLeast(220f).coerceAtMost(480f)
    ModalBottomSheet(
        visible = visible,
        onDismissRequest = onDismiss,
        containerColor = Color(theme.composerColor),
        scrimColor = Color(0x66000000),
        dismissOnDrag = true,
        dismissThreshold = 0.25f,
        animationDurationMillis = 250,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(theme.incomingTextColor),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = when {
                            loading -> "正在查询可用命令与技能…"
                            error.isNotBlank() -> error
                            commands.isEmpty() -> "暂无可用命令"
                            else -> "共 ${commands.size} 项（点击插入输入框）"
                        },
                        fontSize = 12.sp,
                        color = if (error.isNotBlank() && !loading) Color(theme.errorColor) else Color(theme.inkSoftColor),
                    )
                }
                if (onRefresh != null && !loading) {
                    Text(
                        text = "刷新",
                        fontSize = 13.sp,
                        color = Color(theme.accentColor),
                        modifier = Modifier
                            .semantics { contentDescription = "刷新" }
                            .clickable(onClick = onRefresh)
                            .padding(8.dp),
                    )
                }
            }
            if (!loading && commands.isNotEmpty()) {
                val grouped = commands.groupBy { it.group }
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = listHeight.dp)) {
                    grouped.forEach { (groupKey, groupItems) ->
                        item(key = "header-$groupKey") {
                            Box(
                                modifier = Modifier.fillMaxWidth()
                                    .background(Color(theme.surfaceMutedColor))
                                    .padding(horizontal = 20.dp, vertical = 7.dp),
                            ) {
                                val headerTitle = when (groupKey) {
                                    "skill" -> "技能 (Skills)"
                                    "command" -> "命令 (Commands)"
                                    else -> groupKey
                                }
                                Text(headerTitle, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color(theme.inkSoftColor))
                            }
                        }
                        items(groupItems, key = { "$groupKey-${it.name}" }) { item ->
                            CommandRow(item, theme) {
                                onDismiss()
                                onSelect(item)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommandRow(
    command: AgentSlashCommand,
    theme: ChatTheme,
    onClick: () -> Unit,
) {
    val rowDescription = listOfNotNull(
        "/${command.name}",
        command.argumentHint.takeIf { it.isNotBlank() },
        command.description.takeIf { it.isNotBlank() },
    ).joinToString(" ")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = rowDescription }
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "/${command.name}",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = Color(theme.incomingTextColor),
            )
            if (command.argumentHint.isNotBlank()) {
                Text(
                    text = " ${command.argumentHint}",
                    fontSize = 12.sp,
                    color = Color(theme.placeholderColor),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (command.description.isNotBlank()) {
            Text(
                text = command.description,
                fontSize = 12.sp,
                color = Color(theme.inkSoftColor),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
    Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(1.dp).background(Color(theme.borderColor)))
}
