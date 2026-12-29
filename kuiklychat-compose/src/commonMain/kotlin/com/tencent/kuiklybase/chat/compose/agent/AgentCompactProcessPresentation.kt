package com.tencent.kuiklybase.chat.compose.agent

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

private const val MAX_LIVE_DETAIL_CHARS = 160
private const val MAX_JSON_DETAIL_PARSE_CHARS = 8_192
private val COMPACT_LENIENT_JSON = Json { isLenient = true }

private val LIVE_TOOL_DETAIL_KEYS = listOf(
    "title",
    "description",
    "objective",
    "task",
    "task_name",
    "name",
    "question",
    "questions",
    "prompt",
    "message",
    "command",
    "cmd",
    "queries",
    "query",
    "pattern",
    "url",
    "uri",
    "file_path",
    "path",
    "target",
    "action",
    "status",
)

public enum class AgentProcessActivity(
    public val runningLabel: String,
    public val preparingLabel: String,
    public val doneLabel: String,
) {
    THINKING("正在分析请求", "准备调用工具", "已完成分析"),
    READ("正在读取文件", "准备读取文件", "已读取文件"),
    READ_IMAGE("正在读取图片", "准备读取图片", "已读取图片"),
    SEARCH("正在搜索代码", "准备搜索代码", "已搜索代码"),
    WRITE("正在写入文件", "准备写入文件", "已写入文件"),
    EDIT("正在编辑文件", "准备编辑文件", "修改了文件"),
    COMMANDS("正在运行命令", "准备运行命令", "执行了命令"),
    CODE("正在运行代码", "准备运行代码", "运行了代码"),
    WEB_SEARCH("正在搜索网页", "准备搜索网页", "已搜索网页"),
    WEB_FETCH("正在访问网页", "准备访问网页", "已访问网页"),
    SUBAGENTS("正在协调子智能体", "准备协调子智能体", "已协调子智能体"),
    PLAN("正在更新计划", "准备更新计划", "更新了计划"),
    QUESTIONS("等待你的操作", "准备提问", "向用户提出了问题"),
    TOOLS("正在调用工具", "准备调用工具", "已调用工具"),
    CONTEXT("正在分析请求", "准备调用工具", "已注入上下文"),
}

public data class AgentRollingStatus(
    val rollKey: String,
    val activity: AgentProcessActivity,
    val label: String,
    val detail: String,
)

public data class AgentCompactHeaderModel(
    val isActive: Boolean,
    val activity: AgentProcessActivity,
    val expandedTitle: String,
    val collapsedDoneTitle: String,
    val rollingStatus: AgentRollingStatus?,
    val trailingNote: String?,
    val isErrorNote: Boolean,
    val isWarningNote: Boolean,
)

public data class AgentCompactRowModel(
    val recordId: String,
    val activity: AgentProcessActivity,
    val title: String,
    val summary: String,
    val insertions: Int? = null,
    val deletions: Int? = null,
    val isRunning: Boolean = false,
    val isError: Boolean = false,
    val isStopped: Boolean = false,
    val expandable: Boolean = false,
)

public fun classifyAgentRecordActivity(record: AgentCardRecord): AgentProcessActivity? = when (record.kind) {
    AgentCardKind.REASONING -> null
    AgentCardKind.PLAN -> AgentProcessActivity.PLAN
    AgentCardKind.FILE_CHANGE -> AgentProcessActivity.EDIT
    AgentCardKind.TOOL_CALL -> classifyToolActivity(record.toolName ?: record.title, record.category)
    else -> null
}

private fun classifyToolActivity(
    rawToolName: String,
    category: AgentToolCategory?,
): AgentProcessActivity {
    val name = rawToolName.trim().lowercase()
    return when {
        name == "read" -> AgentProcessActivity.READ
        name == "read_image" -> AgentProcessActivity.READ_IMAGE
        name == "grep" || name == "glob" || name == "ls" || name.endsWith("_inspect") -> AgentProcessActivity.SEARCH
        name == "write" -> AgentProcessActivity.WRITE
        name == "edit" || name == "apply_patch" || name == "multiedit" || name == "notebookedit" ->
            AgentProcessActivity.EDIT
        name == "bash" || name == "pwsh" || name == "shell" || name == "exec_command" || name == "write_stdin" ||
            name.endsWith("_bash") || name.startsWith("terminal_") -> AgentProcessActivity.COMMANDS
        name == "run_code" || name == "cua_run_code" -> AgentProcessActivity.CODE
        name == "web_search" || name == "websearch" -> AgentProcessActivity.WEB_SEARCH
        name == "web_fetch" || name == "webfetch" -> AgentProcessActivity.WEB_FETCH
        name == "subagent" || name.startsWith("subagent_") || name == "agent" || name == "task" ->
            AgentProcessActivity.SUBAGENTS
        name == "todo_write" || name == "create_goal" || name == "update_goal" || name == "get_goal" ->
            AgentProcessActivity.PLAN
        name == "ask_user_question" || name == "request_user_input" -> AgentProcessActivity.QUESTIONS
        else -> when (category) {
            AgentToolCategory.SHELL -> AgentProcessActivity.COMMANDS
            AgentToolCategory.READ -> AgentProcessActivity.READ
            AgentToolCategory.EDIT -> AgentProcessActivity.EDIT
            AgentToolCategory.SEARCH -> AgentProcessActivity.SEARCH
            AgentToolCategory.WEB -> AgentProcessActivity.WEB_SEARCH
            AgentToolCategory.AGENT -> AgentProcessActivity.SUBAGENTS
            AgentToolCategory.SKILL, AgentToolCategory.OTHER, null -> AgentProcessActivity.TOOLS
        }
    }
}

public fun rankAgentGroupActivities(records: List<AgentCardRecord>): List<AgentProcessActivity> {
    val seen = HashSet<String>()
    val counts = LinkedHashMap<AgentProcessActivity, Int>()
    for (record in records) {
        val dedupeKey = record.toolCallId?.takeIf { it.isNotBlank() } ?: record.recordId
        if (!seen.add(dedupeKey)) continue
        val activity = classifyAgentRecordActivity(record) ?: continue
        counts[activity] = (counts[activity] ?: 0) + 1
    }
    return counts.entries.sortedByDescending { it.value }.map { it.key }
}

public fun composeAgentDoneTitle(ranked: List<AgentProcessActivity>): String {
    if (ranked.isEmpty()) return AgentProcessActivity.THINKING.doneLabel
    val labels = ranked.take(3).map { it.doneLabel }
    return when (labels.size) {
        1 -> labels[0]
        2 -> {
            val first = labels[0]
            val second = labels[1]
            val joinedSecond = if (first.startsWith("已") && second.startsWith("已")) {
                second.removePrefix("已")
            } else {
                second
            }
            "${first}并${joinedSecond}"
        }
        else -> {
            val title = labels.joinToString("，")
            if (ranked.size > 3) "${title}等" else title
        }
    }
}

internal fun normalizeAgentDetail(raw: String, maxChars: Int = MAX_LIVE_DETAIL_CHARS): String {
    if (raw.isEmpty() || maxChars <= 0) return ""
    val out = StringBuilder(minOf(raw.length, maxChars + 2))
    var pendingSpace = false
    var truncated = false
    for (i in raw.indices) {
        val ch = raw[i]
        if (ch.isWhitespace()) {
            if (out.isNotEmpty()) pendingSpace = true
            continue
        }
        if (pendingSpace) {
            if (out.length >= maxChars) {
                truncated = true
                break
            }
            out.append(' ')
            pendingSpace = false
        }
        if (out.length >= maxChars) {
            truncated = true
            break
        }
        out.append(ch)
    }
    if (!truncated) return out.toString()
    val keep = (maxChars - 1).coerceAtLeast(1)
    while (out.length > keep) out.deleteAt(out.length - 1)
    while (out.isNotEmpty() && out[out.length - 1].isWhitespace()) out.deleteAt(out.length - 1)
    out.append('…')
    return out.toString()
}

public fun extractAgentToolLiveDetail(record: AgentCardRecord): String {
    val rawInput = record.input?.trim()
    if (!rawInput.isNullOrEmpty() && rawInput.startsWith("{") && rawInput.length <= MAX_JSON_DETAIL_PARSE_CHARS) {
        val parsed = runCatching { COMPACT_LENIENT_JSON.parseToJsonElement(rawInput) as? JsonObject }.getOrNull()
        if (parsed != null) {
            for (key in LIVE_TOOL_DETAIL_KEYS) {
                val elem = parsed[key] ?: continue
                val candidate = extractJsonDetailValue(elem, key)
                if (candidate.isNotEmpty()) return candidate
            }
        }
    }
    val cleaned = normalizeAgentDetail(cleanAgentToolSummary(record.inputSummary, record.input))
    if (cleaned.isNotEmpty()) return cleaned

    val summaryFallback = normalizeAgentDetail(record.inputSummary.orEmpty())
    if (summaryFallback.isNotEmpty()) return summaryFallback

    val closed = record.complete || record.status in setOf(
        AgentToolStatus.COMPLETED,
        AgentToolStatus.FAILED,
        AgentToolStatus.CANCELLED,
    )
    return if (closed) normalizeAgentDetail(record.toolName.orEmpty()) else ""
}

private fun extractJsonDetailValue(elem: JsonElement, key: String): String {
    if (key == "questions" && elem is JsonArray) {
        for (item in elem) {
            val obj = item as? JsonObject ?: continue
            val question = (obj["question"] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
            if (question != null) {
                val normalized = normalizeAgentDetail(question)
                if (normalized.isNotEmpty()) return normalized
            }
        }
        return ""
    }
    if (elem is JsonPrimitive && elem.isString) {
        return normalizeAgentDetail(elem.content)
    }
    if (key == "queries" && elem is JsonArray) {
        val items = mutableListOf<String>()
        for (item in elem) {
            val prim = item as? JsonPrimitive
            if (prim == null || !prim.isString) return ""
            items += prim.content
        }
        return normalizeAgentDetail(items.joinToString(", "))
    }
    return ""
}

public fun extractAgentLiveReasoningParagraph(raw: String): Pair<Int, String> {
    if (raw.isBlank()) return -1 to ""
    val paragraphs = splitByBlankLinesLinear(raw)
    for (index in paragraphs.lastIndex downTo 0) {
        val cleaned = normalizeAgentDetail(paragraphs[index].replace("**", ""))
        if (cleaned.isNotEmpty()) return index to cleaned
    }
    return -1 to ""
}

public fun extractAgentRowReasoningPreview(raw: String, streaming: Boolean): String {
    if (raw.isBlank()) return ""
    val line = if (streaming) {
        latestCompletedParagraphFirstLine(raw).ifBlank { firstNonBlankLineLinear(raw) }
    } else {
        firstNonBlankLineLinear(raw)
    }
    return normalizeAgentDetail(line.replace("**", ""))
}

private fun splitByBlankLinesLinear(raw: String): List<String> {
    val result = mutableListOf<String>()
    val buf = StringBuilder()
    var lineStart = 0
    while (lineStart <= raw.length) {
        val nl = raw.indexOf('\n', lineStart)
        val lineEnd = if (nl < 0) raw.length else nl
        val trimmedEnd = if (lineEnd > lineStart && raw[lineEnd - 1] == '\r') lineEnd - 1 else lineEnd
        var blank = true
        for (k in lineStart until trimmedEnd) {
            val ch = raw[k]
            if (ch != ' ' && ch != '\t') {
                blank = false
                break
            }
        }
        if (blank) {
            result += buf.toString()
            buf.clear()
        } else {
            if (buf.isNotEmpty()) buf.append('\n')
            buf.append(raw, lineStart, trimmedEnd)
        }
        if (nl < 0) break
        lineStart = nl + 1
    }
    result += buf.toString()
    return result
}

internal fun firstNonBlankLineLinear(text: String): String {
    var start = 0
    while (start <= text.length) {
        val newline = text.indexOf('\n', startIndex = start)
        val end = if (newline == -1) text.length else newline
        val candidate = text.substring(start, end).trim()
        if (candidate.isNotEmpty()) return candidate
        if (newline == -1) return ""
        start = newline + 1
    }
    return ""
}

private fun latestCompletedParagraphFirstLine(text: String): String {
    var summary = ""
    var inParagraph = false
    var capturedFirstLine = false
    var lineStart = 0
    while (lineStart <= text.length) {
        val nl = text.indexOf('\n', lineStart)
        val lineEnd = if (nl < 0) text.length else nl
        val line = text.substring(lineStart, lineEnd).trim()
        if (line.isEmpty()) {
            inParagraph = false
            capturedFirstLine = false
        } else if (!inParagraph) {
            inParagraph = true
            if (nl >= 0) {
                summary = line
                capturedFirstLine = true
            }
        } else if (!capturedFirstLine && nl >= 0) {
            summary = line
            capturedFirstLine = true
        }
        if (nl < 0) break
        lineStart = nl + 1
    }
    return summary
}
