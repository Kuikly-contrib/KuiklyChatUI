package com.tencent.kuiklybase.chat.compose.ui

import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.MessagePart
import com.tencent.kuiklybase.chat.compose.core.TextFormat

internal enum class ChatTextSelectionBlockKind {
    TEXT,
    CODE,
}

internal data class ChatTextSelectionBlock(
    val text: String,
    val kind: ChatTextSelectionBlockKind,
    val leadingSeparator: String = "\n\n",
)

/**
 * Tap-range selection state for the paragraph / code-block picker sheet.
 * First tap selects a single block; second tap extends the range; third tap resets to the new block.
 */
internal data class ChatTextBlockSelection(
    val anchor: Int? = null,
    val end: Int? = null,
) {
    fun range(count: Int): IntRange? {
        val start = anchor ?: return null
        val finish = end ?: return null
        if (count <= 0 || start !in 0 until count || finish !in 0 until count) return null
        return minOf(start, finish)..maxOf(start, finish)
    }

    fun coversAll(count: Int): Boolean {
        val selected = range(count) ?: return false
        return count > 0 && selected.first == 0 && selected.last == count - 1
    }

    fun tap(index: Int, count: Int): ChatTextBlockSelection {
        if (count <= 0 || index !in 0 until count) return this
        val selected = range(count)
        if (selected == null) return ChatTextBlockSelection(index, index)
        if (selected.first == selected.last) {
            if (selected.first == index) return ChatTextBlockSelection()
            return ChatTextBlockSelection(anchor = selected.first, end = index)
        }
        return ChatTextBlockSelection(index, index)
    }

    fun toggleAll(count: Int): ChatTextBlockSelection {
        if (count <= 0) return ChatTextBlockSelection()
        return if (coversAll(count)) ChatTextBlockSelection() else ChatTextBlockSelection(0, count - 1)
    }
}

internal fun shouldUseBlockPickerSheet(
    mode: ChatTextSelectionMode,
    text: String,
    blocks: List<ChatTextSelectionBlock>,
): Boolean = when (mode) {
    ChatTextSelectionMode.NATIVE_HANDLE -> false
    ChatTextSelectionMode.BLOCK_PICKER_SHEET -> true
    ChatTextSelectionMode.AUTO -> text.length >= AUTO_BLOCK_PICKER_CHAR_THRESHOLD || blocks.size >= 2
}

internal fun splitMessageSelectionBlocks(message: ChatMessage): List<ChatTextSelectionBlock> {
    val blocks = mutableListOf<ChatTextSelectionBlock>()
    message.parts.filterIsInstance<MessagePart.Text>().forEach { part ->
        val partBlocks = when (part.format) {
            TextFormat.MARKDOWN -> splitMarkdownSelectionBlocks(part.value)
            TextFormat.PLAIN -> splitPlainSelectionBlocks(part.value)
        }
        if (partBlocks.isEmpty()) return@forEach
        if (blocks.isEmpty()) {
            blocks += partBlocks
        } else {
            val first = partBlocks.first()
            blocks += if (first.leadingSeparator.isEmpty()) first.copy(leadingSeparator = "\n\n") else first
            blocks += partBlocks.drop(1)
        }
    }
    if (blocks.isNotEmpty()) return blocks
    return splitPlainSelectionBlocks(extractChatMessageCopyText(message))
}

internal fun extractSelectedBlockText(
    blocks: List<ChatTextSelectionBlock>,
    selection: ChatTextBlockSelection,
): String {
    val range = selection.range(blocks.size) ?: return ""
    val builder = StringBuilder()
    for (index in range) {
        val block = blocks[index]
        if (builder.isNotEmpty()) builder.append(block.leadingSeparator)
        builder.append(block.text)
    }
    return builder.toString().trim('\n', '\r')
}

private fun splitPlainSelectionBlocks(source: String): List<ChatTextSelectionBlock> {
    val normalized = source.replace("\r\n", "\n").replace('\r', '\n').trim()
    if (normalized.isEmpty()) return emptyList()
    val blocks = mutableListOf<ChatTextSelectionBlock>()
    val paragraph = StringBuilder()
    fun flushParagraph() {
        val trimmed = paragraph.toString().trim()
        paragraph.clear()
        if (trimmed.isNotEmpty()) appendWrappedParagraph(blocks, trimmed)
    }
    var lineStart = 0
    while (lineStart <= normalized.length) {
        val nextNewline = normalized.indexOf('\n', lineStart)
        val lineEnd = if (nextNewline < 0) normalized.length else nextNewline
        val line = normalized.substring(lineStart, lineEnd)
        if (line.isBlank()) {
            flushParagraph()
        } else {
            if (paragraph.isNotEmpty()) paragraph.append('\n')
            paragraph.append(line)
        }
        if (nextNewline < 0) break
        lineStart = nextNewline + 1
    }
    flushParagraph()
    return blocks
}

private fun splitMarkdownSelectionBlocks(source: String): List<ChatTextSelectionBlock> {
    val normalized = source.replace("\r\n", "\n").replace('\r', '\n').trim()
    if (normalized.isEmpty()) return emptyList()
    val blocks = mutableListOf<ChatTextSelectionBlock>()
    val lines = normalized.split('\n')
    val prose = StringBuilder()

    fun flushProse() {
        val raw = prose.toString().trim()
        prose.clear()
        if (raw.isEmpty()) return
        val cleaned = raw.split('\n').mapNotNull(::stripMarkdownLinePrefix).joinToString("\n").trim()
        if (cleaned.isNotEmpty()) appendWrappedParagraph(blocks, cleaned)
    }

    var index = 0
    while (index < lines.size) {
        val fence = openingFenceMarker(lines[index])
        if (fence != null) {
            flushProse()
            val body = StringBuilder()
            index += 1
            while (index < lines.size && !isClosingFenceLine(lines[index], fence)) {
                if (body.isNotEmpty()) body.append('\n')
                body.append(lines[index])
                index += 1
            }
            if (index < lines.size) index += 1
            appendCodeBlock(blocks, body.toString().trimEnd())
            continue
        }
        if (lines[index].isBlank()) {
            flushProse()
        } else {
            if (prose.isNotEmpty()) prose.append('\n')
            prose.append(lines[index])
        }
        index += 1
    }
    flushProse()
    return blocks
}

private fun appendWrappedParagraph(target: MutableList<ChatTextSelectionBlock>, text: String) {
    if (text.length <= MAX_PARAGRAPH_BLOCK_CHARS) {
        target += ChatTextSelectionBlock(text = text, kind = ChatTextSelectionBlockKind.TEXT)
        return
    }
    var start = 0
    var firstChunk = true
    while (start < text.length) {
        val limit = (start + MAX_PARAGRAPH_BLOCK_CHARS).coerceAtMost(text.length)
        val splitAt = if (limit == text.length) {
            limit
        } else {
            findSentenceBreak(text, start, limit)
        }
        val chunk = text.substring(start, splitAt).trim()
        if (chunk.isNotEmpty()) {
            target += ChatTextSelectionBlock(
                text = chunk,
                kind = ChatTextSelectionBlockKind.TEXT,
                leadingSeparator = if (firstChunk) "\n\n" else "\n",
            )
            firstChunk = false
        }
        start = splitAt
    }
}

private fun appendCodeBlock(target: MutableList<ChatTextSelectionBlock>, code: String) {
    if (code.isEmpty()) return
    val lines = code.split('\n')
    if (lines.size <= MAX_CODE_BLOCK_LINES) {
        target += ChatTextSelectionBlock(text = code, kind = ChatTextSelectionBlockKind.CODE)
        return
    }
    var index = 0
    var first = true
    while (index < lines.size) {
        val end = (index + MAX_CODE_BLOCK_LINES).coerceAtMost(lines.size)
        val chunk = lines.subList(index, end).joinToString("\n")
        target += ChatTextSelectionBlock(
            text = chunk,
            kind = ChatTextSelectionBlockKind.CODE,
            leadingSeparator = if (first) "\n\n" else "\n",
        )
        first = false
        index = end
    }
}

private fun findSentenceBreak(text: String, start: Int, limit: Int): Int {
    val minBreak = start + (MAX_PARAGRAPH_BLOCK_CHARS / 2)
    for (i in (limit - 1) downTo minBreak) {
        val ch = text[i]
        if (ch == '\n' || ch == '。' || ch == '！' || ch == '？' || ch == '.' || ch == '!' || ch == '?') {
            return i + 1
        }
    }
    return limit
}

private fun openingFenceMarker(line: String): Char? {
    val trimmed = line.trimStart()
    return when {
        trimmed.startsWith("```") -> '`'
        trimmed.startsWith("~~~") -> '~'
        else -> null
    }
}

private fun isClosingFenceLine(line: String, marker: Char): Boolean {
    val trimmed = line.trim()
    return trimmed.length >= 3 && trimmed.all { it == marker }
}

private fun stripMarkdownLinePrefix(line: String): String? {
    val trimmed = line.trim()
    if (trimmed.isEmpty()) return null
    if (isMarkdownHorizontalRule(trimmed)) return null
    val withoutHeading = stripMarkdownHeadingPrefix(trimmed)
    val withoutQuote = stripMarkdownQuotePrefix(withoutHeading)
    val withoutLinks = stripMarkdownInlineLinks(withoutQuote)
    return stripMarkdownInlineStyles(withoutLinks)
        .trim()
        .takeIf { it.isNotEmpty() }
}

private fun isMarkdownHorizontalRule(trimmed: String): Boolean {
    var markerCount = 0
    for (ch in trimmed) {
        when {
            ch == '-' || ch == '*' || ch == '_' -> markerCount += 1
            ch.isWhitespace() -> Unit
            else -> return false
        }
    }
    return markerCount >= 3
}

private fun stripMarkdownHeadingPrefix(text: String): String {
    var i = 0
    while (i < text.length && i < 6 && text[i] == '#') i += 1
    if (i == 0 || i >= text.length || !text[i].isWhitespace()) return text
    while (i < text.length && text[i].isWhitespace()) i += 1
    return text.substring(i)
}

private fun stripMarkdownQuotePrefix(text: String): String {
    var i = 0
    while (i < text.length && text[i] == '>') {
        i += 1
        while (i < text.length && text[i].isWhitespace()) i += 1
    }
    return if (i == 0) text else text.substring(i)
}

private fun stripMarkdownInlineLinks(text: String): String {
    if (!text.contains("](")) return text
    val out = StringBuilder(text.length)
    var i = 0
    var nextCloseBracket = -1
    while (i < text.length) {
        val open = text.indexOf('[', i)
        if (open < 0) {
            out.append(text, i, text.length)
            break
        }
        if (nextCloseBracket <= open) {
            nextCloseBracket = text.indexOf(']', open + 1)
        }
        if (nextCloseBracket < 0) {
            out.append(text, i, text.length)
            break
        }
        if (nextCloseBracket + 1 < text.length && text[nextCloseBracket + 1] == '(') {
            val closeParen = text.indexOf(')', nextCloseBracket + 2)
            if (closeParen < 0) {
                out.append(text, i, text.length)
                break
            }
            if (nextCloseBracket > open + 1 && closeParen > nextCloseBracket + 2) {
                out.append(text, i, open)
                out.append(text, open + 1, nextCloseBracket)
            } else {
                out.append(text, i, closeParen + 1)
            }
            i = closeParen + 1
        } else {
            out.append(text, i, nextCloseBracket + 1)
            i = nextCloseBracket + 1
        }
    }
    return out.toString()
}

private fun stripMarkdownInlineStyles(text: String): String {
    if (!text.contains("**") && !text.contains("__") && !text.contains('`')) return text
    val out = StringBuilder(text.length)
    var i = 0
    var nextStar = -1
    var nextUnderscore = -1
    var nextBacktick = -1
    while (i < text.length) {
        val ch = text[i]
        if (ch == '*' && i + 1 < text.length && text[i + 1] == '*') {
            if (nextStar <= i + 1) {
                nextStar = text.indexOf('*', i + 2).let { if (it < 0) text.length else it }
            }
            if (nextStar > i + 2 && nextStar + 1 < text.length && text[nextStar + 1] == '*') {
                out.append(text, i + 2, nextStar)
                i = nextStar + 2
                continue
            }
            out.append("**")
            i += 2
            continue
        }
        if (ch == '_' && i + 1 < text.length && text[i + 1] == '_') {
            if (nextUnderscore <= i + 1) {
                nextUnderscore = text.indexOf('_', i + 2).let { if (it < 0) text.length else it }
            }
            if (nextUnderscore > i + 2 && nextUnderscore + 1 < text.length && text[nextUnderscore + 1] == '_') {
                out.append(text, i + 2, nextUnderscore)
                i = nextUnderscore + 2
                continue
            }
            out.append("__")
            i += 2
            continue
        }
        if (ch == '`') {
            if (nextBacktick <= i) {
                nextBacktick = text.indexOf('`', i + 1).let { if (it < 0) text.length else it }
            }
            if (nextBacktick > i + 1 && nextBacktick < text.length) {
                out.append(text, i + 1, nextBacktick)
                i = nextBacktick + 1
                continue
            }
            out.append('`')
            i += 1
            continue
        }
        out.append(ch)
        i += 1
    }
    return out.toString()
}

private const val AUTO_BLOCK_PICKER_CHAR_THRESHOLD = 280
private const val MAX_PARAGRAPH_BLOCK_CHARS = 240
private const val MAX_CODE_BLOCK_LINES = 18
