package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.border
import com.tencent.kuikly.compose.foundation.clickable
import com.tencent.kuikly.compose.foundation.interaction.MutableInteractionSource
import com.tencent.kuikly.compose.foundation.layout.Arrangement
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.Row
import com.tencent.kuikly.compose.foundation.layout.Spacer
import com.tencent.kuikly.compose.foundation.layout.fillMaxSize
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.height
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.lazy.LazyColumn
import com.tencent.kuikly.compose.foundation.lazy.itemsIndexed
import com.tencent.kuikly.compose.foundation.shape.RoundedCornerShape
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.draw.clip
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.text.font.FontFamily
import com.tencent.kuikly.compose.ui.text.font.FontWeight
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatStrings
import com.tencent.kuiklybase.chat.compose.core.ChatTheme

/**
 * Paragraph and code-block picker sheet for copying parts of long messages without dragging
 * selection handles across tall bubbles.
 */
@Composable
public fun ChatMessageTextSelectionSheet(
    message: ChatMessage,
    theme: ChatTheme = ChatTheme.Default,
    strings: ChatStrings = ChatStrings.Default,
    topSafeInsetDp: Float = 0f,
    onDismiss: () -> Unit,
    onCopy: (String) -> Unit,
) {
    val blocks = remember(message.id, message.parts) { splitMessageSelectionBlocks(message) }
    var selection by remember(blocks) {
        mutableStateOf(if (blocks.size == 1) ChatTextBlockSelection(0, 0) else ChatTextBlockSelection())
    }
    val selectedRange = selection.range(blocks.size)
    val selectedCount = selectedRange?.let { it.last - it.first + 1 } ?: 0
    val selectedAll = selection.coversAll(blocks.size)
    val sheetShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    val ink = Color(theme.incomingTextColor)
    val muted = Color(theme.placeholderColor)
    val surface = Color(theme.composerColor)
    val accent = Color(theme.accentColor)
    val border = Color(theme.borderColor)

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x66000000))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(top = (topSafeInsetDp.coerceAtLeast(0f) + 40f).dp)
                .clip(sheetShape)
                .background(surface, sheetShape)
                .border(1.dp, border, sheetShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.selectText,
                        color = ink,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = when {
                            blocks.isEmpty() -> strings.empty
                            blocks.size == 1 -> strings.copy
                            else -> "点选段落起止位置可连续选中"
                        },
                        color = muted,
                        fontSize = 12.sp,
                    )
                }
                Text(
                    text = strings.im.cancel,
                    color = muted,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }

            Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(border))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(blocks) { index, block ->
                    val isSelected = selectedRange != null && index in selectedRange
                    val isCode = block.kind == ChatTextSelectionBlockKind.CODE
                    val blockShape = RoundedCornerShape(12.dp)
                    val bg = when {
                        isSelected -> accent.copy(alpha = if (theme.isDarkTheme) 0.24f else 0.12f)
                        isCode -> Color(theme.surfaceMutedColor)
                        else -> Color(theme.backgroundColor)
                    }
                    val blockBorder = if (isSelected) accent else border
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(blockShape)
                            .background(bg, blockShape)
                            .border(if (isSelected) 1.5.dp else 1.dp, blockBorder, blockShape)
                            .clickable { selection = selection.tap(index, blocks.size) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = block.text,
                            color = ink,
                            fontSize = (if (isCode) maxOf(12f, theme.fontSize - 2f) else maxOf(14f, theme.fontSize - 1f)).sp,
                            fontFamily = if (isCode) FontFamily.Monospace else FontFamily.Default,
                        )
                    }
                }
            }

            Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(border))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val secondaryShape = RoundedCornerShape(12.dp)
                Box(
                    modifier = Modifier
                        .clip(secondaryShape)
                        .background(Color(theme.surfaceMutedColor), secondaryShape)
                        .clickable(enabled = blocks.isNotEmpty()) {
                            selection = selection.toggleAll(blocks.size)
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (selectedAll) "取消全选" else "全选",
                        color = ink,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }

                val canCopy = selectedCount > 0
                val primaryShape = RoundedCornerShape(12.dp)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(primaryShape)
                        .background(if (canCopy) accent else Color(theme.surfaceMutedColor), primaryShape)
                        .clickable(enabled = canCopy) {
                            val text = extractSelectedBlockText(blocks, selection)
                            if (text.isNotEmpty()) {
                                onCopy(text)
                                onDismiss()
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (canCopy) "${strings.copy} ($selectedCount)" else strings.copy,
                        color = if (canCopy) Color(theme.accentForegroundColor) else muted,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}
