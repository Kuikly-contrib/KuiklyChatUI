package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.clickable
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.ColumnScope
import com.tencent.kuikly.compose.foundation.layout.Row
import com.tencent.kuikly.compose.foundation.layout.Spacer
import com.tencent.kuikly.compose.foundation.layout.fillMaxSize
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.height
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.layout.size
import com.tencent.kuikly.compose.foundation.shape.RoundedCornerShape
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.draw.clip
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.input.pointer.pointerInput
import com.tencent.kuikly.compose.ui.semantics.contentDescription
import com.tencent.kuikly.compose.ui.semantics.semantics
import com.tencent.kuikly.compose.ui.semantics.testTag
import com.tencent.kuikly.compose.ui.text.font.FontWeight
import com.tencent.kuikly.compose.ui.text.style.TextOverflow
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import com.tencent.kuiklybase.chat.compose.core.ChatTheme

/**
 * Reusable bottom sheet container with scrim dismiss, drag handle, header bar, and optional
 * accessibility tag on the scrim leaf.
 */
@Composable
public fun ChatBottomSheet(
    title: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    theme: ChatTheme = ChatTheme.Default,
    bottomInsetDp: Float = 0f,
    scrimColor: Color = Color(0x66000000),
    scrimTestTag: String? = null,
    closeLabel: String = "关闭",
    headerContent: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimColor)
                .clickable(onClick = onClose)
                .semantics {
                    contentDescription = "$closeLabel$title"
                    if (scrimTestTag != null) testTag = scrimTestTag
                },
        )
        val sheetShape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(sheetShape)
                .background(Color(theme.backgroundColor)),
        ) {
            Box(
                modifier = Modifier.matchParentSize().pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) awaitPointerEvent()
                    }
                },
            )
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp)) {
                Box(
                    modifier = Modifier
                        .padding(top = 8.dp, bottom = 2.dp)
                        .size(36.dp, 4.dp)
                        .align(Alignment.CenterHorizontally)
                        .background(Color(theme.chipBorderColor), RoundedCornerShape(2.dp)),
                )
                if (headerContent != null) {
                    headerContent()
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = title,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(theme.incomingTextColor),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = closeLabel,
                            fontSize = 13.sp,
                            color = Color(theme.accentColor),
                            modifier = Modifier
                                .semantics { contentDescription = closeLabel }
                                .clickable(onClick = onClose)
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                        )
                    }
                }
                content()
            }
        }
        if (bottomInsetDp > 0f) {
            Spacer(Modifier.height(bottomInsetDp.dp))
        }
    }
}
