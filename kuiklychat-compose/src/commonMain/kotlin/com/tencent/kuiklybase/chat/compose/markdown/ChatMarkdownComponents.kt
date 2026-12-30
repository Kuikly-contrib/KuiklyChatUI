package com.tencent.kuiklybase.chat.compose.markdown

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
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.Row
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.layout.size
import com.tencent.kuikly.compose.foundation.shape.RoundedCornerShape
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.draw.clip
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.semantics.contentDescription
import com.tencent.kuikly.compose.ui.semantics.semantics
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import com.tencent.kuiklybase.chat.compose.agent.AgentGlyph
import com.tencent.kuiklybase.chat.compose.agent.AgentGlyphIcon
import com.tencent.kuiklybase.chat.compose.ui.ChatCopyMenuIcon
import com.tencent.kuiklybase.chat.compose.ui.ChatPlatformDisableSelection
import com.tencent.kuiklybase.markdown.compose.LocalMarkdownColors
import com.tencent.kuiklybase.markdown.compose.components.MarkdownComponentModel
import com.tencent.kuiklybase.markdown.compose.components.MarkdownComponents
import com.tencent.kuiklybase.markdown.compose.components.markdownComponents
import com.tencent.kuiklybase.markdown.compose.elements.MarkdownBlockQuote
import com.tencent.kuiklybase.markdown.compose.elements.MarkdownBulletList
import com.tencent.kuiklybase.markdown.compose.elements.MarkdownCode
import com.tencent.kuiklybase.markdown.compose.elements.MarkdownCodeBlock
import com.tencent.kuiklybase.markdown.compose.elements.MarkdownCodeFence
import com.tencent.kuiklybase.markdown.compose.elements.MarkdownDivider
import com.tencent.kuiklybase.markdown.compose.elements.MarkdownHeader
import com.tencent.kuiklybase.markdown.compose.elements.MarkdownOrderedList
import com.tencent.kuiklybase.markdown.compose.elements.MarkdownParagraph
import com.tencent.kuiklybase.markdown.compose.elements.MarkdownTable
import com.tencent.kuiklybase.markdown.compose.elements.listDepth
import kotlinx.coroutines.delay
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.MarkdownTokenTypes
import org.intellij.markdown.ast.ASTNode

private val COPIED_GREEN = Color(0xFF16A34A)

internal fun isLeadingMarkdownBlock(content: String, node: ASTNode): Boolean {
    val start = node.startOffset.coerceIn(0, content.length)
    for (index in 0 until start) {
        if (!content[index].isWhitespace()) return false
    }
    return true
}

internal fun markdownBlockTopSpacingDp(
    content: String,
    node: ASTNode,
    listDepth: Int = 0,
): Float {
    if (listDepth > 0) return 4f
    if (isLeadingMarkdownBlock(content, node)) return 0f
    return when (node.type) {
        MarkdownElementTypes.ATX_1,
        MarkdownElementTypes.SETEXT_1,
        -> 18f
        MarkdownElementTypes.ATX_2,
        MarkdownElementTypes.SETEXT_2,
        -> 16f
        MarkdownElementTypes.ATX_3 -> 14f
        MarkdownElementTypes.ATX_4,
        MarkdownElementTypes.ATX_5,
        MarkdownElementTypes.ATX_6,
        MarkdownTokenTypes.HORIZONTAL_RULE,
        -> 12f
        MarkdownElementTypes.ORDERED_LIST,
        MarkdownElementTypes.UNORDERED_LIST,
        -> 8f
        else -> 10f
    }
}

@Composable
private fun SpacedMarkdownBlock(
    model: MarkdownComponentModel,
    listDepth: Int = 0,
    bottomDp: Float = 0f,
    content: @Composable () -> Unit,
) {
    val topDp = markdownBlockTopSpacingDp(model.content, model.node, listDepth)
    if (topDp > 0f || bottomDp > 0f) {
        Box(modifier = Modifier.fillMaxWidth().padding(top = topDp.dp, bottom = bottomDp.dp)) {
            content()
        }
    } else {
        content()
    }
}

internal val CHAT_MARKDOWN_COMPONENTS: MarkdownComponents = markdownComponents(
    paragraph = { model ->
        SpacedMarkdownBlock(model) {
            MarkdownParagraph(model.content, model.node, style = model.typography.paragraph)
        }
    },
    heading1 = { model ->
        SpacedMarkdownBlock(model) {
            MarkdownHeader(model.content, model.node, style = model.typography.h1)
        }
    },
    heading2 = { model ->
        SpacedMarkdownBlock(model) {
            MarkdownHeader(model.content, model.node, style = model.typography.h2)
        }
    },
    heading3 = { model ->
        SpacedMarkdownBlock(model) {
            MarkdownHeader(model.content, model.node, style = model.typography.h3)
        }
    },
    heading4 = { model ->
        SpacedMarkdownBlock(model) {
            MarkdownHeader(model.content, model.node, style = model.typography.h4)
        }
    },
    heading5 = { model ->
        SpacedMarkdownBlock(model) {
            MarkdownHeader(model.content, model.node, style = model.typography.h5)
        }
    },
    heading6 = { model ->
        SpacedMarkdownBlock(model) {
            MarkdownHeader(model.content, model.node, style = model.typography.h6)
        }
    },
    setextHeading1 = { model ->
        SpacedMarkdownBlock(model) {
            MarkdownHeader(
                model.content,
                model.node,
                style = model.typography.h1,
                contentChildType = MarkdownTokenTypes.SETEXT_CONTENT,
            )
        }
    },
    setextHeading2 = { model ->
        SpacedMarkdownBlock(model) {
            MarkdownHeader(
                model.content,
                model.node,
                style = model.typography.h2,
                contentChildType = MarkdownTokenTypes.SETEXT_CONTENT,
            )
        }
    },
    orderedList = { model ->
        val depth = model.listDepth
        SpacedMarkdownBlock(model, listDepth = depth) {
            MarkdownOrderedList(model.content, model.node, style = model.typography.ordered, depth = depth)
        }
    },
    unorderedList = { model ->
        val depth = model.listDepth
        SpacedMarkdownBlock(model, listDepth = depth) {
            MarkdownBulletList(model.content, model.node, style = model.typography.bullet, depth = depth)
        }
    },
    blockQuote = { model ->
        SpacedMarkdownBlock(model) {
            MarkdownBlockQuote(model.content, model.node, style = model.typography.quote)
        }
    },
    codeBlock = { model ->
        SpacedMarkdownBlock(model) {
            MarkdownCodeBlock(model.content, model.node, style = model.typography.code)
        }
    },
    table = { model ->
        SpacedMarkdownBlock(model) {
            MarkdownTable(model.content, model.node, style = model.typography.table)
        }
    },
    horizontalRule = { model ->
        SpacedMarkdownBlock(model, bottomDp = 12f) {
            MarkdownDivider(Modifier.fillMaxWidth())
        }
    },
    codeFence = { model ->
        val onCopy = LocalCopyCodeHandler.current
        val customBlocks = LocalMarkdownCustomBlocks.current
        val headerBg = LocalCodeHeaderBackground.current
        val borderColor = LocalCodeBorderColor.current
        val isComplete = model.node.children.lastOrNull()?.type?.name == "CODE_FENCE_END"
        val topSpacingDp = markdownBlockTopSpacingDp(model.content, model.node)
        MarkdownCodeFence(
            content = model.content,
            node = model.node,
            style = model.typography.code,
        ) { code, language, style ->
            val customRenderer = resolveMarkdownCustomBlockRenderer(language, customBlocks)
            if (customRenderer != null) {
                Box(modifier = Modifier.fillMaxWidth().padding(top = topSpacingDp.dp)) {
                    customRenderer.Render(
                        ChatMarkdownCustomBlock(
                            type = language?.trim().orEmpty(),
                            payload = code,
                            isComplete = isComplete,
                        ),
                    )
                }
                return@MarkdownCodeFence
            }
            val colors = LocalMarkdownColors.current
            val shape = RoundedCornerShape(CHAT_MARKDOWN_DIMENS.codeBackgroundCornerSize)
            var copied by remember(code) { mutableStateOf(false) }
            LaunchedEffect(copied) {
                if (copied) {
                    delay(1400L)
                    copied = false
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = topSpacingDp.dp)
                    .clip(shape)
                    .background(colors.codeBackground)
                    .then(
                        if (borderColor != Color.Unspecified) {
                            Modifier.border(0.5.dp, borderColor, shape)
                        } else {
                            Modifier
                        },
                    ),
            ) {
                if (!language.isNullOrBlank() || onCopy != null) {
                    ChatPlatformDisableSelection {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    headerBg.takeUnless { it == Color.Unspecified }
                                        ?: colors.inlineCodeBackground,
                                )
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = language.orEmpty().ifBlank { "code" },
                                color = colors.text.copy(alpha = 0.68f),
                                fontSize = 11.sp,
                            )
                            if (onCopy != null) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .semantics {
                                            contentDescription = if (copied) "已复制" else "复制代码"
                                        }
                                        .clickable {
                                            onCopy(code)
                                            copied = true
                                        }
                                        .padding(horizontal = 4.dp, vertical = 2.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (copied) {
                                        AgentGlyphIcon(AgentGlyph.CHECK, COPIED_GREEN, 14.dp)
                                    } else {
                                        ChatCopyMenuIcon(colors.text.copy(alpha = 0.68f), Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                MarkdownCode(
                    code = code,
                    language = language,
                    style = style,
                    showLanguageHeader = false,
                )
            }
        }
    },
)
