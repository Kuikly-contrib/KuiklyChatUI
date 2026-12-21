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
    /** Explicit dark-mode override; null derives darkness from [backgroundColor] luminance. */
    val isDark: Boolean? = null,
) {
    /** Effective dark-theme flag used by Markdown, scrollbars, and adaptive surfaces. */
    public val isDarkTheme: Boolean
        get() = isDark ?: isDarkArgbColor(backgroundColor)

    public companion object {
        public val Default: ChatTheme = ChatTheme()
    }
}

private fun isDarkArgbColor(argb: Long): Boolean {
    val r = ((argb shr 16) and 0xFF) / 255.0
    val g = ((argb shr 8) and 0xFF) / 255.0
    val b = (argb and 0xFF) / 255.0
    val luminance = 0.2126 * r + 0.7152 * g + 0.0722 * b
    return luminance < 0.5
}

public data class ChatImStrings(
    val reply: String = "回复",
    val cancelReply: String = "取消引用",
    val attachment: String = "附件",
    val read: String = "已读",
    val readCount: (Int) -> String = { "${it} 人已读" },
    val delivered: String = "已送达",
    val edited: String = "已编辑",
    val pinned: String = "已置顶",
    val deleted: String = "消息已撤回",
    val actions: String = "消息操作",
    val reaction: (String) -> String = { "回应 ${it}" },
    val typing: (List<String>) -> String = { names ->
        if (names.size == 1) "${names.first()} 正在输入" else "${names.size} 人正在输入"
    },
    val copy: String = "复制",
    val edit: String = "编辑",
    val editing: String = "编辑消息",
    val cancelEdit: String = "取消编辑",
    val pin: String = "置顶",
    val unpin: String = "取消置顶",
    val recall: String = "撤回",
    val recallConfirm: String = "撤回后，所有人都将看不到这条消息。",
    val forward: String = "转发",
    val delete: String = "删除",
    val cancel: String = "取消",
    val newMessages: String = "以下为新消息",
    val voice: String = "语音",
    val video: String = "视频",
    val play: String = "播放",
    val pause: String = "暂停",
    val multiSelect: String = "多选",
    val selectedCount: (Int) -> String = { "已选 ${it} 条" },
    val unreadJump: (Int) -> String = { "${it} 条新消息" },
    val pinnedBannerCount: (Int) -> String = { "置顶消息 (${it})" },
    val location: String = "位置",
    val save: String = "保存",
    val holdToTalk: String = "按住说话",
    val releaseToSend: String = "松开发送",
    val mentionAll: String = "所有人",
    val markRead: String = "标为已读",
    val markUnread: String = "标为未读",
    val mute: String = "免打扰",
    val unmute: String = "取消免打扰",
)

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
    val im: ChatImStrings = ChatImStrings(),
) {
    public companion object {
        public val Default: ChatStrings = ChatStrings()
    }
}
