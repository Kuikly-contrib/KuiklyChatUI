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
    normalized.split(BLANK_LINE_REGEX).forEach { paragraph ->
        val trimmed = paragraph.trim()
        if (trimmed.isNotEmpty()) appendWrappedParagraph(blocks, trimmed)
    }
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
    if (HORIZONTAL_RULE_REGEX.matches(trimmed)) return null
    val withoutHeading = trimmed.replace(HEADING_PREFIX_REGEX, "")
    val withoutQuote = withoutHeading.replace(QUOTE_PREFIX_REGEX, "")
    return withoutQuote
        .replace(INLINE_LINK_REGEX, "$1")
        .replace(INLINE_STYLE_REGEX, "$1")
        .trim()
        .takeIf { it.isNotEmpty() }
}

private const val AUTO_BLOCK_PICKER_CHAR_THRESHOLD = 280
private const val MAX_PARAGRAPH_BLOCK_CHARS = 240
private const val MAX_CODE_BLOCK_LINES = 18
private val BLANK_LINE_REGEX = Regex("""\n\s*\n+""")
private val HORIZONTAL_RULE_REGEX = Regex("""^([-*_]\s*){3,}$""")
private val HEADING_PREFIX_REGEX = Regex("""^#{1,6}\s+""")
private val QUOTE_PREFIX_REGEX = Regex("""^(?:>\s*)+""")
private val INLINE_LINK_REGEX = Regex("""\[([^\]]+)]\([^)]+\)""")
private val INLINE_STYLE_REGEX = Regex("""\*\*([^*]+)\*\*|__([^_]+)__|`([^`]+)`""")
