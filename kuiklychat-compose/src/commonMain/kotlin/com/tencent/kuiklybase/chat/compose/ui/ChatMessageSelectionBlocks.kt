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
    ChatTextSelectionMode.DISABLED -> false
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

internal fun splitPlainSelectionBlocks(
    source: String,
    paragraphLimit: Int = MAX_PARAGRAPH_BLOCK_CHARS,
): List<ChatTextSelectionBlock> {
    val normalized = source.replace("\r\n", "\n").replace('\r', '\n').trim()
    if (normalized.isEmpty()) return emptyList()
    val blocks = mutableListOf<ChatTextSelectionBlock>()
    val paragraph = StringBuilder()
    fun flushParagraph() {
        val trimmed = paragraph.toString().trim()
        paragraph.clear()
        if (trimmed.isNotEmpty()) appendWrappedParagraph(blocks, trimmed, paragraphLimit)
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

internal fun splitMarkdownSelectionBlocks(
    source: String,
    paragraphLimit: Int = MAX_PARAGRAPH_BLOCK_CHARS,
    codeLineLimit: Int = MAX_CODE_BLOCK_LINES,
): List<ChatTextSelectionBlock> {
    val normalized = source.replace("\r\n", "\n").replace('\r', '\n').trim()
    if (normalized.isEmpty()) return emptyList()
    val blocks = mutableListOf<ChatTextSelectionBlock>()
    val lines = normalized.split('\n')
    val prose = StringBuilder()

    fun flushProse() {
        val raw = prose.toString().trim()
        prose.clear()
        if (raw.isEmpty()) return
        val cleaned = markdownProseToPlainText(raw).trim()
        if (cleaned.isNotEmpty()) appendWrappedParagraph(blocks, cleaned, paragraphLimit)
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
            appendCodeBlock(blocks, body.toString().trimEnd(), codeLineLimit)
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

private data class SelectionParagraphPiece(val text: String, val separatorBefore: String)
private data class SelectionParagraphAtom(val separatorBefore: String, val text: String)

private fun appendWrappedParagraph(
    target: MutableList<ChatTextSelectionBlock>,
    text: String,
    limit: Int,
) {
    val pieces = if (limit < 1 || text.length <= limit) {
        listOf(SelectionParagraphPiece(text, ""))
    } else {
        packParagraphPieces(text, limit)
    }
    pieces.forEachIndexed { index, piece ->
        if (piece.text.isEmpty()) return@forEachIndexed
        target += ChatTextSelectionBlock(
            text = piece.text,
            kind = ChatTextSelectionBlockKind.TEXT,
            leadingSeparator = if (index == 0) "\n\n" else piece.separatorBefore,
        )
    }
}

private fun appendCodeBlock(
    target: MutableList<ChatTextSelectionBlock>,
    code: String,
    lineLimit: Int,
) {
    if (code.isBlank()) return
    val lines = code.split('\n')
    if (lineLimit < 1 || lines.size <= lineLimit) {
        target += ChatTextSelectionBlock(text = code, kind = ChatTextSelectionBlockKind.CODE)
        return
    }
    var index = 0
    var first = true
    while (index < lines.size) {
        val end = (index + lineLimit).coerceAtMost(lines.size)
        val chunk = lines.subList(index, end).joinToString("\n")
        if (chunk.isNotBlank()) {
            target += ChatTextSelectionBlock(
                text = chunk,
                kind = ChatTextSelectionBlockKind.CODE,
                leadingSeparator = if (first) "\n\n" else "\n",
            )
            first = false
        }
        index = end
    }
}

private fun packParagraphPieces(text: String, limit: Int): List<SelectionParagraphPiece> {
    val pieces = mutableListOf<SelectionParagraphPiece>()
    var current = ""
    var currentSeparator = ""
    fun flush() {
        if (current.isNotEmpty()) pieces += SelectionParagraphPiece(current, currentSeparator)
        current = ""
    }
    for (atom in splitParagraphAtoms(text)) {
        if (atom.text.length > limit) {
            flush()
            hardWrapPiece(atom.text, limit).forEachIndexed { index, chunk ->
                pieces += SelectionParagraphPiece(
                    text = chunk.text,
                    separatorBefore = if (index == 0) atom.separatorBefore else chunk.separatorBefore,
                )
            }
            continue
        }
        val joiner = if (current.isEmpty()) "" else atom.separatorBefore
        val next = current + joiner + atom.text
        if (current.isNotEmpty() && next.length > limit) {
            flush()
            current = atom.text
            currentSeparator = atom.separatorBefore
        } else {
            if (current.isEmpty()) currentSeparator = atom.separatorBefore
            current = next
        }
    }
    flush()
    return pieces
}

private fun splitParagraphAtoms(text: String): List<SelectionParagraphAtom> {
    val atoms = mutableListOf<SelectionParagraphAtom>()
    val buffer = StringBuilder()
    var separatorBefore = ""
    var index = 0
    fun emit(nextSeparator: String) {
        val value = buffer.toString().trim()
        buffer.clear()
        if (value.isEmpty()) {
            if (nextSeparator == "\n") separatorBefore = "\n"
            return
        }
        atoms += SelectionParagraphAtom(separatorBefore, value)
        separatorBefore = nextSeparator
    }
    while (index < text.length) {
        val char = text[index]
        if (char == '\n') {
            emit("\n")
            index += 1
            continue
        }
        buffer.append(char)
        val sentenceEnd = char == '。' || char == '！' || char == '？' || char == '!' || char == '?' ||
            (char == '.' && (index + 1 >= text.length || text[index + 1].isWhitespace()))
        if (sentenceEnd) {
            var next = index + 1
            var separator = ""
            if (next < text.length && (text[next] == ' ' || text[next] == '\t')) {
                separator = " "
                while (next < text.length && (text[next] == ' ' || text[next] == '\t')) next += 1
            }
            emit(separator)
            index = next
            continue
        }
        index += 1
    }
    emit("")
    return atoms
}

private fun hardWrapPiece(text: String, limit: Int): List<SelectionParagraphPiece> {
    if (limit < 1) return listOf(SelectionParagraphPiece(text, ""))
    val pieces = mutableListOf<SelectionParagraphPiece>()
    var rest = text.trim()
    var separatorBefore = ""
    while (rest.length > limit) {
        var splitAt = limit
        var breakChar = '\u0000'
        var cursor = limit - 1
        val earliest = limit / 2
        while (cursor >= earliest) {
            val candidate = rest[cursor]
            if (candidate == '\n' || candidate == ' ' || candidate == '，' || candidate == '、' || candidate == '；') {
                splitAt = cursor
                breakChar = candidate
                break
            }
            cursor -= 1
        }
        val chunk = rest.substring(0, splitAt).trim()
        if (chunk.isNotEmpty()) pieces += SelectionParagraphPiece(chunk, separatorBefore)
        if (breakChar == '\u0000') {
            separatorBefore = ""
            rest = rest.substring(splitAt).trimStart()
        } else {
            separatorBefore = if (breakChar == '\n') "\n" else if (breakChar == ' ') " " else ""
            var next = splitAt + 1
            while (next < rest.length && (rest[next] == ' ' || rest[next] == '\n')) {
                if (rest[next] == '\n') separatorBefore = "\n"
                next += 1
            }
            rest = rest.substring(next)
        }
    }
    if (rest.isNotEmpty()) pieces += SelectionParagraphPiece(rest.trim(), separatorBefore)
    return pieces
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

private const val AUTO_BLOCK_PICKER_CHAR_THRESHOLD = 280
private const val MAX_PARAGRAPH_BLOCK_CHARS = 280
private const val MAX_CODE_BLOCK_LINES = 32
