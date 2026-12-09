package com.tencent.kuiklybase.chat.compose.agent

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

private val TOOL_SUMMARY_KEYS = listOf("command", "cmd", "raw", "path", "file_path", "file", "query", "url", "pattern")
private val LENIENT_JSON = Json { isLenient = true }

public fun cleanAgentToolSummary(inputSummary: String?, input: String?): String {
    val candidate = inputSummary?.trim()?.takeIf { it.isNotEmpty() }
        ?: input?.trim()?.takeIf { it.isNotEmpty() }
        ?: return ""
    val unwrapped = if (candidate.startsWith("{")) {
        runCatching {
            val obj = LENIENT_JSON.parseToJsonElement(candidate) as? JsonObject ?: return@runCatching null
            TOOL_SUMMARY_KEYS.firstNotNullOfOrNull { k ->
                obj[k]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
            }
        }.getOrNull() ?: extractPartialJsonField(candidate) ?: candidate
    } else candidate
    return stripShellWrapper(unwrapped).lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty()
}

private fun extractPartialJsonField(raw: String): String? {
    val match = Regex(""""(?:command|cmd|raw|path|file_path|file|query|url|pattern)"\s*:\s*"((?:\\.|[^"\\])*)"""")
        .find(raw) ?: return null
    return match.groupValues[1]
        .replace("\\\"", "\"").replace("\\\\", "\\").replace("\\n", " ")
        .trim().takeIf { it.isNotEmpty() }
}

private fun stripShellWrapper(cmd: String): String {
    var s = cmd.trim()
    for (prefix in listOf("/bin/zsh -lc ", "/bin/bash -lc ", "zsh -lc ", "bash -lc ", "sh -c ")) {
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
