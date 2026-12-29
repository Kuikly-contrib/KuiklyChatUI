package com.tencent.kuiklybase.chat.compose.agent

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

private val TOOL_SUMMARY_KEYS = listOf(
    "title",
    "description",
    "objective",
    "task",
    "task_name",
    "name",
    "question",
    "prompt",
    "message",
    "command",
    "cmd",
    "raw",
    "query",
    "pattern",
    "url",
    "uri",
    "file_path",
    "file",
    "path",
    "target",
    "action",
    "status",
)
private val SHELL_WRAPPER_PREFIXES = listOf("/bin/zsh -lc ", "/bin/bash -lc ", "zsh -lc ", "bash -lc ", "sh -c ")
private val LENIENT_JSON = Json { isLenient = true }
private const val MAX_JSON_PARSE_CHARS = 8_192
private const val MAX_TOOL_SUMMARY_SCAN_CHARS = 4_096
private const val MAX_TOOL_SUMMARY_VALUE_CHARS = 256

public fun cleanAgentToolSummary(inputSummary: String?, input: String?): String {
    val candidate = firstNonBlankTrimmed(inputSummary)
        ?: firstNonBlankTrimmed(input)
        ?: return ""
    val unwrapped = if (candidate.startsWith("{")) {
        val parsed = if (candidate.length <= MAX_JSON_PARSE_CHARS) {
            runCatching {
                val obj = LENIENT_JSON.parseToJsonElement(candidate) as? JsonObject ?: return@runCatching null
                TOOL_SUMMARY_KEYS.firstNotNullOfOrNull { k ->
                    obj[k]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
                }
            }.getOrNull()
        } else {
            null
        }
        parsed ?: extractPartialJsonField(candidate) ?: candidate.take(MAX_TOOL_SUMMARY_VALUE_CHARS)
    } else {
        candidate.take(MAX_TOOL_SUMMARY_VALUE_CHARS)
    }
    val cleaned = stripShellWrapper(unwrapped)
    val lineEnd = cleaned.indexOfAny(charArrayOf('\n', '\r'))
    val firstLine = if (lineEnd >= 0) cleaned.substring(0, lineEnd) else cleaned
    return firstLine.trim().take(MAX_TOOL_SUMMARY_VALUE_CHARS)
}

private fun firstNonBlankTrimmed(raw: String?): String? {
    if (raw.isNullOrEmpty()) return null
    var start = 0
    var end = raw.length
    while (start < end && raw[start].isWhitespace()) start++
    while (end > start && raw[end - 1].isWhitespace()) end--
    if (start >= end) return null
    return if (start == 0 && end == raw.length) raw else raw.substring(start, end)
}

/**
 * Bounded O(n) linear scanner for partial/streaming/escaped JSON tool inputs.
 * Avoids nested-quantifier Regex backtracking (e.g. `((?:\\.|[^"\\])*)`) which can
 * freeze Kotlin/Native threads on large or unclosed JSON payloads.
 */
private fun extractPartialJsonField(raw: String): String? {
    val limit = minOf(raw.length, MAX_TOOL_SUMMARY_SCAN_CHARS)
    for (key in TOOL_SUMMARY_KEYS) {
        val value = findJsonStringValueLinear(raw, key, limit, MAX_TOOL_SUMMARY_VALUE_CHARS)
        if (value.isNotEmpty()) return value
    }
    return null
}

private fun findJsonStringValueLinear(
    raw: String,
    key: String,
    limit: Int,
    maxValueChars: Int,
): String {
    val needle = "\"$key\""
    var searchFrom = 0
    while (searchFrom < limit) {
        val keyIdx = raw.indexOf(needle, startIndex = searchFrom)
        if (keyIdx < 0 || keyIdx + needle.length >= limit) return ""
        var i = keyIdx + needle.length
        while (i < limit && raw[i].isWhitespace()) i++
        if (i >= limit || raw[i] != ':') {
            searchFrom = keyIdx + needle.length
            continue
        }
        i++
        while (i < limit && raw[i].isWhitespace()) i++
        if (i >= limit || raw[i] != '"') {
            searchFrom = i
            continue
        }
        i++ // skip opening quote
        val out = StringBuilder(minOf(maxValueChars, 128))
        val valueScanLimit = minOf(raw.length, limit + maxValueChars * 2)
        while (i < valueScanLimit && out.length < maxValueChars) {
            val ch = raw[i]
            if (ch == '\\' && i + 1 < raw.length) {
                val next = raw[i + 1]
                when (next) {
                    'n', 'r', 't' -> out.append(' ')
                    '"', '\\', '/' -> out.append(next)
                    'u' -> {
                        if (i + 5 < raw.length) {
                            val code = raw.substring(i + 2, i + 6).toIntOrNull(16)
                            if (code != null) {
                                out.append(code.toChar())
                                i += 6
                                continue
                            }
                        }
                    }
                    else -> out.append(next)
                }
                i += 2
                continue
            }
            if (ch == '"') break
            out.append(ch)
            i++
        }
        val result = out.toString().trim()
        if (result.isNotEmpty()) return result
        searchFrom = i + 1
    }
    return ""
}

private fun stripShellWrapper(cmd: String): String {
    var s = cmd.trim()
    for (prefix in SHELL_WRAPPER_PREFIXES) {
        if (s.startsWith(prefix)) {
            s = s.removePrefix(prefix).trim()
            if ((s.startsWith("\"") && s.endsWith("\"") && s.length >= 2) ||
                (s.startsWith("'") && s.endsWith("'") && s.length >= 2)) {
                s = s.substring(1, s.length - 1)
            } else if (s.startsWith("\"") || s.startsWith("'")) s = s.drop(1)
            break
        }
    }
    return s.replace("\\\"", "\"").trim()
}

public fun extractAgentReasoningSummary(
    raw: String,
    streaming: Boolean,
    strings: AgentStrings = AgentStrings.Default,
): String {
    val lines = raw.lineSequence().map { line ->
        line.trim().removePrefix("### ").removePrefix("## ").removePrefix("# ")
            .removePrefix("- ").replace("**", "").replace("`", "").trim()
    }.filter { it.isNotEmpty() }.toList()
    if (lines.isEmpty()) return if (streaming) strings.thinkingAnalyzing else ""
    return if (streaming) lines.last() else lines.first()
}

internal fun toolCategoryGlyph(category: AgentToolCategory): AgentGlyph = when (category) {
    AgentToolCategory.SHELL -> AgentGlyph.TERMINAL
    AgentToolCategory.EDIT -> AgentGlyph.PENCIL
    AgentToolCategory.READ -> AgentGlyph.FILE_TEXT
    AgentToolCategory.SEARCH, AgentToolCategory.WEB -> AgentGlyph.SEARCH
    AgentToolCategory.AGENT -> AgentGlyph.BOT
    AgentToolCategory.SKILL -> AgentGlyph.SPARKLES
    AgentToolCategory.OTHER -> AgentGlyph.CODE
}

internal fun buildAgentToolBody(record: AgentCardRecord): String =
    listOfNotNull(
        record.input?.takeIf { it.isNotBlank() }?.let { "输入：\n$it" },
        record.output?.takeIf { it.isNotBlank() }?.let { "输出：\n$it" },
        record.diff?.takeIf { it.isNotBlank() }?.let { "变更：\n$it" },
        record.error?.takeIf { it.isNotBlank() }?.let { "错误：\n$it" },
    ).joinToString("\n\n").ifBlank { record.body }

internal fun pickAgentToolJsonText(record: AgentCardRecord): String? =
    listOfNotNull(record.output, record.input)
        .map { it.trim() }
        .firstOrNull { it.startsWith("{") || it.startsWith("[") }
