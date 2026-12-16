package com.kuikly.kuiklychat.dsl.chat

import com.tencent.kuikly.core.module.CallbackFn
import com.tencent.kuikly.core.module.Module
import com.tencent.kuikly.core.nvi.serialization.json.JSONObject

/**
 * Demo-layer Kuikly module bridging iOS native Telegram-style long-press message menu (`KRChatImMenuModule`).
 */
internal class ChatImNativeMenuModule : Module() {

    override fun moduleName(): String = MODULE_NAME

    fun showNativeMessageMenu(payload: JSONObject, callback: CallbackFn) {
        toNative(
            false,
            "showNativeMessageMenu",
            payload.toString(),
            callback,
            true,
        )
    }

    companion object {
        const val MODULE_NAME = "KRChatImMenuModule"
    }
}
