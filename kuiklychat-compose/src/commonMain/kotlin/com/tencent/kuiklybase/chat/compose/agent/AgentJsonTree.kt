package com.tencent.kuiklybase.chat.compose.agent

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Client-only tree projection for JSON-shaped tool `input` / `output` text. */
public data class AgentJsonTreeNode(
    val id: String,
    val label: String,
    val preview: String,
    val depth: Int,
    val children: List<AgentJsonTreeNode>,
)

public object AgentJsonTree {
    private const val MAX_DEPTH = 8
    private const val MAX_CHILDREN = 80
    private const val PREVIEW_LIMIT = 140
    private val json = Json { isLenient = true }

    public fun parse(raw: String): List<AgentJsonTreeNode>? {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("{") && !trimmed.startsWith("[")) return null
        val root = runCatching { json.parseToJsonElement(trimmed) }.getOrNull() ?: return null
        if (root !is JsonObject && root !is JsonArray) return null
        return children(root, "$", 0)
    }

    private fun children(value: JsonElement, id: String, depth: Int): List<AgentJsonTreeNode> {
        if (depth >= MAX_DEPTH) return emptyList()
        return when (value) {
            is JsonObject -> value.entries.take(MAX_CHILDREN).flatMap { (key, child) ->
                node(key, child, "$id.$key", depth)
            }
            is JsonArray -> value.take(MAX_CHILDREN).flatMapIndexed { index, child ->
                val key = "[$index]"
                node(key, child, "$id$key", depth)
            }
            else -> emptyList()
        }
    }

    private fun node(label: String, value: JsonElement, id: String, depth: Int): List<AgentJsonTreeNode> {
        val kids = children(value, id, depth + 1)
        return listOf(
            AgentJsonTreeNode(
                id = id,
                label = label,
                preview = preview(value),
                depth = depth,
                children = kids,
            ),
        )
    }

    private fun preview(value: JsonElement): String = when (value) {
        is JsonObject -> "{…}"
        is JsonArray -> "[…]"
        is JsonNull -> "null"
        is JsonPrimitive -> if (value.isString) value.content else value.content
    }.let { text ->
        if (text.length <= PREVIEW_LIMIT) text else text.take(PREVIEW_LIMIT) + "…"
    }
}
