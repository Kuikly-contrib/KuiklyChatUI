package com.tencent.kuiklybase.chat.compose.ui

/**
 * Zero-regex O(n) linear Markdown prose stripper for paragraph selection sheets.
 * Shields inline code literals, handles images/links/emphasis, and avoids backtracking.
 */
internal fun markdownProseToPlainText(source: String): String {
    val out = StringBuilder(source.length)
    var lineStart = 0
    while (lineStart <= source.length) {
        val nl = source.indexOf('\n', lineStart)
        val lineEnd = if (nl < 0) source.length else nl
        val cleaned = stripMarkdownSelectionLine(source.substring(lineStart, lineEnd))
        if (cleaned != null) {
            if (out.isNotEmpty()) out.append('\n')
            out.append(cleaned)
        }
        if (nl < 0) break
        lineStart = nl + 1
    }
    return out.toString().trim()
}

private fun stripMarkdownSelectionLine(line: String): String? {
    val trimmed = line.trim()
    if (trimmed.isEmpty()) return null
    if (isMarkdownHorizontalRule(trimmed)) return null
    val withoutHeading = stripMarkdownHeadingPrefix(trimmed)
    val withoutQuote = stripMarkdownQuotePrefix(withoutHeading)
    val bulletEnd = findMarkdownBulletEnd(withoutQuote)
    val prefix = if (bulletEnd > 0) withoutQuote.substring(0, bulletEnd) else ""
    val body = if (bulletEnd > 0) withoutQuote.substring(bulletEnd) else withoutQuote
    val cleaned = stripInlineMarkdownLinear(body).trimEnd()
    if (prefix.isEmpty() && cleaned.isBlank()) return null
    return prefix + cleaned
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
    if (i == 0 || i >= text.length || (text[i] != ' ' && text[i] != '\t')) return text
    while (i < text.length && (text[i] == ' ' || text[i] == '\t')) i += 1
    return text.substring(i)
}

private fun stripMarkdownQuotePrefix(text: String): String {
    var i = 0
    while (i < text.length && text[i] == '>') {
        i += 1
        while (i < text.length && (text[i] == ' ' || text[i] == '\t')) i += 1
    }
    return if (i == 0) text else text.substring(i)
}

private fun findMarkdownBulletEnd(text: String): Int {
    var i = 0
    while (i < text.length && (text[i] == ' ' || text[i] == '\t')) i += 1
    if (i >= text.length) return 0
    val ch = text[i]
    if (ch == '-' || ch == '*' || ch == '+') {
        var next = i + 1
        if (next < text.length && (text[next] == ' ' || text[next] == '\t')) {
            while (next < text.length && (text[next] == ' ' || text[next] == '\t')) next += 1
            return next
        }
        return 0
    }
    if (ch.isDigit()) {
        var next = i
        while (next < text.length && text[next].isDigit()) next += 1
        if (next < text.length && (text[next] == '.' || text[next] == ')')) {
            next += 1
            if (next < text.length && (text[next] == ' ' || text[next] == '\t')) {
                while (next < text.length && (text[next] == ' ' || text[next] == '\t')) next += 1
                return next
            }
        }
    }
    return 0
}

private fun stripInlineMarkdownLinear(text: String): String {
    if (!text.contains('`') && !text.contains("](") && !text.contains('*') && !text.contains('_')) {
        return text
    }
    val out = StringBuilder(text.length)
    var i = 0
    var nextBacktick = -1
    var segStart = 0
    while (i < text.length) {
        if (text[i] == '`') {
            if (nextBacktick <= i) {
                nextBacktick = text.indexOf('`', i + 1).let { if (it < 0) text.length else it }
            }
            if (nextBacktick > i + 1 && nextBacktick < text.length) {
                if (i > segStart) out.append(stripNonCodeInline(text.substring(segStart, i)))
                out.append(text, i + 1, nextBacktick)
                i = nextBacktick + 1
                segStart = i
                continue
            }
        }
        i += 1
    }
    if (segStart < text.length) {
        out.append(stripNonCodeInline(text.substring(segStart)))
    }
    return out.toString()
}

private fun stripNonCodeInline(segment: String): String {
    val withoutLinks = stripMarkdownLinksAndImages(segment)
    var current = withoutLinks
    var guard = 0
    while (guard < 3) {
        val next = stripEmphasisLinear(current)
        if (next == current) break
        current = next
        guard += 1
    }
    return current
}

private fun stripMarkdownLinksAndImages(text: String): String {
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
        val isImage = open > i && text[open - 1] == '!'
        val prefixEnd = if (isImage) open - 1 else open
        if (nextCloseBracket + 1 < text.length && text[nextCloseBracket + 1] == '(') {
            val closeParen = text.indexOf(')', nextCloseBracket + 2)
            if (closeParen < 0) {
                out.append(text, i, text.length)
                break
            }
            val labelStart = open + 1
            val validLink = isImage || (nextCloseBracket > labelStart && closeParen > nextCloseBracket + 2)
            if (validLink) {
                out.append(text, i, prefixEnd)
                val label = text.substring(labelStart, nextCloseBracket)
                out.append(if (isImage) label.trim() else label)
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

private fun stripEmphasisLinear(source: String): String {
    if (!source.contains('*') && !source.contains('_')) return source
    val buffer = StringBuilder(source.length)
    var index = 0
    var nextSingleStar = -1
    var nextDoubleStar = -1
    var nextSingleUnderscore = -1
    var nextDoubleUnderscore = -1
    while (index < source.length) {
        val ch = source[index]
        if (ch == '*' || ch == '_') {
            val isDouble = index + 1 < source.length && source[index + 1] == ch
            val markerLen = if (isDouble) 2 else 1
            val validStart = if (isDouble) {
                true
            } else {
                val prev = if (index == 0) ' ' else source[index - 1]
                val next = if (index + 1 < source.length) source[index + 1] else ' '
                !prev.isLetterOrDigit() && !next.isWhitespace() && next != ch
            }
            if (validStart) {
                val from = index + markerLen
                val candidate = when {
                    ch == '*' && isDouble -> {
                        if (nextDoubleStar <= from) nextDoubleStar = findCloseMarker(source, from, '*', 2)
                        nextDoubleStar
                    }
                    ch == '*' -> {
                        if (nextSingleStar <= from) nextSingleStar = findCloseMarker(source, from, '*', 1)
                        nextSingleStar
                    }
                    isDouble -> {
                        if (nextDoubleUnderscore <= from) nextDoubleUnderscore = findCloseMarker(source, from, '_', 2)
                        nextDoubleUnderscore
                    }
                    else -> {
                        if (nextSingleUnderscore <= from) nextSingleUnderscore = findCloseMarker(source, from, '_', 1)
                        nextSingleUnderscore
                    }
                }
                if (candidate in (from + 1) until source.length) {
                    buffer.append(source, from, candidate)
                    index = candidate + markerLen
                    continue
                }
            }
            buffer.append(source, index, index + markerLen)
            index += markerLen
            continue
        }
        buffer.append(ch)
        index += 1
    }
    return buffer.toString()
}

private fun findCloseMarker(source: String, from: Int, ch: Char, markerLen: Int): Int {
    var i = from
    while (i < source.length) {
        if (source[i] == '\n') return source.length
        if (source[i] == ch && (markerLen == 1 || (i + 1 < source.length && source[i + 1] == ch))) {
            val after = i + markerLen
            val next = if (after < source.length) source[after] else ' '
            if (markerLen == 1 && next.isLetterOrDigit()) {
                i += 1
                continue
            }
            if (i == from) return source.length
            return i
        }
        i += 1
    }
    return source.length
}
