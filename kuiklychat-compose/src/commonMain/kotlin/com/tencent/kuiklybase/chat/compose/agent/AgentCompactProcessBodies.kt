package com.tencent.kuiklybase.chat.compose.agent

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

private val VIEW_CARD_KINDS = setOf("terminal", "read", "diff", "search", "web")
private val VIEW_CARD_JSON = Json { isLenient = true }
private const val MAX_VIEW_CARD_PARSE_CHARS = 65_536

/**
 * Decodes DSH-style structured `view.card` tool outputs (`terminal`, `read`, `diff`, `search`, `web`)
 * into readable plain text, falling back to `diff` / `output` / `error`.
 */
internal fun decodeAgentToolOutputBody(record: AgentCardRecord): String {
    val fallback = record.diff ?: record.output ?: record.error.orEmpty()
    val view = findViewCardObject(record) ?: return fallback
    return when (view.optStr("card")) {
        "terminal" -> view.optStr("output").ifEmpty { fallback }
        "read" -> decodeReadCard(view).ifEmpty { fallback }
        "diff" -> decodeDiffCard(view).ifEmpty { fallback }
        "search" -> decodeSearchCard(view).ifEmpty { fallback }
        "web" -> decodeWebCard(view).ifEmpty { fallback }
        else -> fallback
    }
}

private fun findViewCardObject(record: AgentCardRecord): JsonObject? =
    listOfNotNull(record.input, record.output, record.diff).firstNotNullOfOrNull { raw ->
        if (raw.length > MAX_VIEW_CARD_PARSE_CHARS || !raw.contains("\"card\"")) return@firstNotNullOfOrNull null
        val trimmed = raw.trimStart()
        if (!trimmed.startsWith("{")) return@firstNotNullOfOrNull null
        runCatching { VIEW_CARD_JSON.parseToJsonElement(trimmed) as? JsonObject }
            .getOrNull()
            ?.takeIf { it.optStr("card") in VIEW_CARD_KINDS }
    }

private fun decodeReadCard(view: JsonObject): String =
    mapObjects(view["lines"] as? JsonArray) { line ->
        "${line.optInt("number")}\t${line.optStr("text")}"
    }.joinToString("\n").trim()

private fun decodeDiffCard(view: JsonObject): String =
    mapObjects(view["diffs"] as? JsonArray) { diff ->
        listOf(
            diff.optStr("path"),
            "--- old",
            "+++ new",
            diff.optStr("oldText"),
            diff.optStr("newText"),
        ).joinToString("\n")
    }.joinToString("\n").trim()

private fun decodeSearchCard(view: JsonObject): String = when (view.optStr("shape")) {
    "paths" -> extractStrings(view["paths"] as? JsonArray).joinToString("\n")
    else -> mapObjects(view["files"] as? JsonArray) { file ->
        buildString {
            appendLine(file.optStr("path"))
            mapObjects(file["matches"] as? JsonArray) { match ->
                "${match.optInt("lineNumber")}\t${match.optStr("line")}"
            }.forEach(::appendLine)
        }.trimEnd()
    }.joinToString("\n").trim()
}

private fun decodeWebCard(view: JsonObject): String = when (view.optStr("kind")) {
    "fetch" -> "${view.optStr("url")}\nHTTP ${view.optInt("statusCode")}"
    else -> buildString {
        view.optStr("answer").takeIf { it.isNotBlank() }?.let(::appendLine)
        mapObjects(view["sources"] as? JsonArray) { source ->
            val title = source.optStr("title").ifBlank { source.optStr("url") }
            val url = source.optStr("url")
            if (title == url) title else "$title $url"
        }.joinToString("\n").trim().takeIf { it.isNotBlank() }?.let(::appendLine)
    }.trim()
}

private fun JsonObject.optStr(key: String): String =
    runCatching { this[key]?.jsonPrimitive?.contentOrNull }.getOrNull().orEmpty()

private fun JsonObject.optInt(key: String): Int =
    runCatching { this[key]?.jsonPrimitive?.intOrNull }.getOrNull() ?: 0

private fun extractStrings(array: JsonArray?): List<String> = buildList {
    if (array == null) return@buildList
    for (elem in array) {
        val value = runCatching { elem.jsonPrimitive.contentOrNull }.getOrNull().orEmpty()
        if (value.isNotBlank()) add(value)
    }
}

private inline fun mapObjects(array: JsonArray?, render: (JsonObject) -> String): List<String> = buildList {
    if (array == null) return@buildList
    for (elem in array) {
        val obj = elem as? JsonObject ?: continue
        add(render(obj))
    }
}
