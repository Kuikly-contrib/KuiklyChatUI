package com.kuikly.kuiklychat.dsl.chat

import com.kuikly.kuiklychat.module.KRSseModule
import com.tencent.kuikly.core.manager.BridgeManager
import com.tencent.kuikly.core.manager.PagerManager
import com.tencent.kuikly.core.nvi.serialization.json.JSONArray
import com.tencent.kuikly.core.nvi.serialization.json.JSONObject
import com.tencent.kuikly.core.timer.setTimeout
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

internal actual fun streamKimiA2ui(
    apiKey: String,
    model: String,
    prompt: String,
    history: List<KimiTurn>,
): Flow<String> = callbackFlow {
    logAgentCardDemo("llm_prompt", A2UI_DEMO_SYSTEM_PROMPT)
    logAgentCardDemo("user_prompt", prompt)

    val pageId = BridgeManager.currentPageId
    val request = JSONObject()
        .put("model", model)
        .put("stream", true)
        .put(
            "messages",
            JSONArray().apply {
                put(JSONObject().put("role", "system").put("content", A2UI_DEMO_SYSTEM_PROMPT))
                history.forEach { turn ->
                    put(JSONObject().put("role", turn.role).put("content", turn.content))
                }
                put(JSONObject().put("role", "user").put("content", prompt))
            },
        )
    applyKimiSpeedOptions(request, model)
    logAgentCardDemo("llm_request_json", request.toString())

    val headers = JSONObject()
        .put("Authorization", "Bearer $apiKey")
        .put("Content-Type", "application/json")
        .put("Accept", "text/event-stream")

    var handle: KRSseModule.StreamRequestHandle? = null
    var closed = false

    setTimeout(pageId, 0) {
        if (closed) return@setTimeout
        runCatching {
            val sseModule = PagerManager.getPager(pageId)
                .acquireModule<KRSseModule>(KRSseModule.MODULE_NAME)
            handle = sseModule.httpStreamRequest(
                url = "https://api.moonshot.cn/v1/chat/completions",
                method = "POST",
                param = request,
                headers = headers,
                timeoutSeconds = 90,
            ) { event, data, statusCode ->
                when (event) {
                    "data" -> if (data.isNotEmpty()) trySend(data)
                    "complete" -> close()
                    "error" -> close(IllegalStateException("Kimi 请求失败（$statusCode）：$data"))
                }
            }
        }.onFailure { error ->
            close(error)
        }
    }

    awaitClose {
        closed = true
        setTimeout(pageId, 0) {
            handle?.close()
        }
    }
}

private fun applyKimiSpeedOptions(request: JSONObject, model: String) {
    when {
        model.startsWith("kimi-k3") -> request
            .put("temperature", 1)
            .put("reasoning_effort", "low")
        model == "kimi-k2.6" || model == "kimi-k2.5" -> request
            .put("temperature", 0.6)
            .put("thinking", JSONObject().put("type", "disabled"))
        else -> request.put("reasoning_effort", "low")
    }
}
