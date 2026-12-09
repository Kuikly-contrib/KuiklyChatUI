package com.tencent.kuiklybase.chat.compose.core

/** Semantic tokens shared by Compose and the future Kuikly DSL renderer. */
public data class ChatTheme(
    val backgroundColor: Long = 0xFFF8FAFC,
    val incomingBubbleColor: Long = 0xFFFFFFFF,
    val outgoingBubbleColor: Long = 0xFF2563EB,
    val incomingTextColor: Long = 0xFF1E293B,
    val outgoingTextColor: Long = 0xFFFFFFFF,
    val placeholderColor: Long = 0xFF94A3B8,
    val composerColor: Long = 0xFFFFFFFF,
    val borderColor: Long = 0xFFE2E8F0,
    val errorColor: Long = 0xFFDC2626,
    val accentColor: Long = 0xFF2563EB,
    val avatarBackgroundColor: Long = 0xFFCBD5E1,
    val avatarForegroundColor: Long = 0xFF334155,
    val timeTextColor: Long = 0xFF94A3B8,
    val systemBackgroundColor: Long = 0xFFE2E8F0,
    val systemTextColor: Long = 0xFF64748B,
    val dateSeparatorBgColor: Long = 0xFFCECECE,
    val dateSeparatorTextColor: Long = 0xFFFFFFFF,
    val fontSize: Float = 16f,
    val smallFontSize: Float = 12f,
    val bubbleRadius: Float = 18f,
    val bubbleRadiusSmall: Float = 4f,
    val systemRadius: Float = 12f,
    val contentPadding: Float = 12f,
    val chipBackgroundColor: Long = 0xFFF3F4F6,
    val chipBorderColor: Long = 0xFFE5E7EB,
    val accentForegroundColor: Long = 0xFFFFFFFF,
    val selectionColor: Long = 0xFF2563EB,
    val surfaceMutedColor: Long = 0xFFF1F5F9,
    val inkSoftColor: Long = 0xFF475569,
    val successColor: Long = 0xFF16A34A,
    val warningColor: Long = 0xFFD97706,
) {
    public companion object {
        public val Default: ChatTheme = ChatTheme()
    }
}

public data class ChatStrings(
    val inputPlaceholder: String = "输入消息",
    val send: String = "发送",
    val stop: String = "停止",
    val loading: String = "加载中…",
    val loadEarlier: String = "加载更早消息",
    val empty: String = "暂无消息",
    val retry: String = "重试",
    val restoreDraft: String = "编辑",
    val copy: String = "复制",
    val selectText: String = "选择文本",
    val copied: String = "已复制",
    val queued: String = "待发送",
    val partial: String = "内容不完整",
    val failed: String = "发送失败",
    val sending: String = "发送中",
    val streaming: String = "生成中",
    val cancelled: String = "已取消",
    val scrollToBottom: String = "回到底部",
    val imageLoadFailed: String = "图片加载失败",
    val attachmentFallbackName: String = "附件",
    val photoLibraryLabel: String = "相册",
    val cameraLabel: String = "拍照",
    val fileLabel: String = "文件",
    val attachmentSheetTitle: String = "添加附件",
    val today: String = "今天",
    val yesterday: String = "昨天",
) {
    public companion object {
        public val Default: ChatStrings = ChatStrings()
    }
}
