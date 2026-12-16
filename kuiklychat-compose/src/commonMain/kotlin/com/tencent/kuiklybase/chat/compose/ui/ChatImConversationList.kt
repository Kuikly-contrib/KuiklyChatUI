/*
 * 暂时从 ChatUI 公共组件中移除：会话列表不作为 ChatUI 的组成内容。
 * 保留源码以便后续恢复；取消注释即可重新启用 ChatImConversationList / ChatImConversationItem / ChatImConversationStrings。
 * package com.tencent.kuiklybase.chat.compose.ui
 *
 * import androidx.compose.runtime.Composable
 * import androidx.compose.runtime.getValue
 * import androidx.compose.runtime.mutableStateOf
 * import androidx.compose.runtime.remember
 * import androidx.compose.runtime.setValue
 * import com.tencent.kuikly.compose.foundation.ExperimentalFoundationApi
 * import com.tencent.kuikly.compose.foundation.background
 * import com.tencent.kuikly.compose.foundation.border
 * import com.tencent.kuikly.compose.foundation.clickable
 * import com.tencent.kuikly.compose.foundation.combinedClickable
 * import com.tencent.kuikly.compose.foundation.gestures.detectHorizontalDragGestures
 * import com.tencent.kuikly.compose.foundation.interaction.MutableInteractionSource
 * import com.tencent.kuikly.compose.foundation.layout.Arrangement
 * import com.tencent.kuikly.compose.foundation.layout.Box
 * import com.tencent.kuikly.compose.foundation.layout.Column
 * import com.tencent.kuikly.compose.foundation.layout.Row
 * import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
 * import com.tencent.kuikly.compose.foundation.layout.height
 * import com.tencent.kuikly.compose.foundation.layout.heightIn
 * import com.tencent.kuikly.compose.foundation.layout.padding
 * import com.tencent.kuikly.compose.foundation.layout.size
 * import com.tencent.kuikly.compose.foundation.layout.widthIn
 * import com.tencent.kuikly.compose.foundation.lazy.LazyColumn
 * import com.tencent.kuikly.compose.foundation.lazy.items
 * import com.tencent.kuikly.compose.foundation.shape.CircleShape
 * import com.tencent.kuikly.compose.foundation.shape.RoundedCornerShape
 * import com.tencent.kuikly.compose.material3.Text
 * import com.tencent.kuikly.compose.ui.Alignment
 * import com.tencent.kuikly.compose.ui.Modifier
 * import com.tencent.kuikly.compose.ui.graphics.Color
 * import com.tencent.kuikly.compose.ui.input.pointer.pointerInput
 * import com.tencent.kuikly.compose.ui.text.font.FontWeight
 * import com.tencent.kuikly.compose.ui.text.style.TextOverflow
 * import com.tencent.kuikly.compose.ui.unit.dp
 * import com.tencent.kuikly.compose.ui.unit.sp
 * import com.tencent.kuiklybase.chat.compose.core.ChatStrings
 * import com.tencent.kuiklybase.chat.compose.core.ChatTheme
 * import com.tencent.kuiklybase.chat.compose.core.ChatUser
 * import com.tencent.kuiklybase.chat.compose.core.MessageStatus
 *
 * /** Display data from the host's conversation directory. IDs must be unique within a list. */
 * public data class ChatImConversationItem(
 *     val id: String,
 *     val title: String,
 *     val preview: String = "",
 *     val timeLabel: String = "",
 *     val unreadCount: Int = 0,
 *     /** Avatar source and initial; defaults to the title initial when empty. */
 *     val avatar: ChatUser? = null,
 *     val isPinned: Boolean = false,
 *     /** Muted rooms show a neutral dot instead of an unread count. */
 *     val isMuted: Boolean = false,
 *     val hasMention: Boolean = false,
 *     /** Unsent composer text; shown instead of [preview]. */
 *     val draft: String = "",
 *     val typingLabel: String = "",
 *     val isOnline: Boolean = false,
 *     val lastMessageStatus: MessageStatus? = null,
 * )
 *
 * public data class ChatImConversationStrings(
 *     val empty: String = "暂无会话",
 *     val unread: (Int) -> String = { "未读 " + it + " 条" },
 *     val mention: String = "[有人@我]",
 *     val draft: String = "[草稿]",
 *     val pinned: String = "已置顶",
 *     val muted: String = "免打扰",
 * )
 *
 * /** Displays the supplied order. The host owns sorting, filtering, and read state. */
 * @OptIn(ExperimentalFoundationApi::class)
 * @Composable
 * public fun ChatImConversationList(
 *     conversations: List<ChatImConversationItem>,
 *     onOpen: (ChatImConversationItem) -> Unit,
 *     modifier: Modifier = Modifier,
 *     selectedId: String? = null,
 *     theme: ChatTheme = ChatTheme.Default,
 *     emptyLabel: String = "暂无会话",
 *     unreadLabel: (Int) -> String = { "未读 " + it + " 条" },
 *     strings: ChatImConversationStrings = ChatImConversationStrings(empty = emptyLabel, unread = unreadLabel),
 *     onLongPress: ((ChatImConversationItem) -> Unit)? = null,
 *     mediaConfig: ChatMediaConfig = ChatMediaConfig.Default,
 *     showAvatars: Boolean = true,
 *     onTogglePin: ((ChatImConversationItem) -> Unit)? = null,
 *     onToggleMute: ((ChatImConversationItem) -> Unit)? = null,
 *     onDelete: ((ChatImConversationItem) -> Unit)? = null,
 * ) {
 *     // Only image avatars need a loader; initials must not require the host cache module.
 *     val needsMedia = showAvatars && conversations.any { !it.avatar?.avatar.isNullOrBlank() }
 *     val mediaRuntime = if (needsMedia) rememberChatMediaRuntime(mediaConfig) else null
 *     val hasSwipeActions = onTogglePin != null || onToggleMute != null || onDelete != null
 *     var revealedId by remember { mutableStateOf<String?>(null) }
 *     LazyColumn(modifier = modifier.background(Color(theme.backgroundColor))) {
 *         if (conversations.isEmpty()) item {
 *             Text(strings.empty, modifier = Modifier.padding(16.dp), color = Color(theme.inkSoftColor))
 *         }
 *         items(conversations, key = { it.id }) { item ->
 *             val selected = item.id == selectedId
 *             val previewPrefix = when {
 *                 item.hasMention && item.unreadCount > 0 -> strings.mention
 *                 item.draft.isNotBlank() && item.typingLabel.isBlank() -> strings.draft
 *                 else -> ""
 *             }
 *             val previewText = item.typingLabel.ifBlank { item.draft.ifBlank { item.preview } }
 *             val label = listOf(item.title, strings.pinned.takeIf { item.isPinned }.orEmpty(),
 *                 previewPrefix + previewText, item.timeLabel,
 *                 strings.unread(item.unreadCount).takeIf { item.unreadCount > 0 }.orEmpty(),
 *                 strings.muted.takeIf { item.isMuted }.orEmpty())
 *                 .filter { it.isNotBlank() }.joinToString("，")
 *             val interaction = remember { MutableInteractionSource() }
 *             val isRevealed = hasSwipeActions && revealedId == item.id
 *             Column(
 *                 modifier = Modifier
 *                     .fillMaxWidth()
 *                     .background(when {
 *                         selected -> Color(theme.surfaceMutedColor)
 *                         item.isPinned -> Color(theme.surfaceMutedColor).copy(alpha = 0.6f)
 *                         else -> Color(theme.composerColor)
 *                     }),
 *             ) {
 *             Row(
 *                 modifier = Modifier.fillMaxWidth().heightIn(min = 74.dp)
 *                     .then(
 *                         if (hasSwipeActions) {
 *                             Modifier.pointerInput(item.id) {
 *                                 detectHorizontalDragGestures { _, dragAmount ->
 *                                     if (dragAmount < -18f) revealedId = item.id
 *                                     else if (dragAmount > 18f && revealedId == item.id) revealedId = null
 *                                 }
 *                             }
 *                         } else {
 *                             Modifier
 *                         }
 *                     )
 *                     .combinedClickable(
 *                         interactionSource = interaction, indication = null,
 *                         onClickLabel = label, onLongClick = onLongPress?.let { { it(item) } },
 *                         onClick = {
 *                             if (isRevealed) revealedId = null else onOpen(item)
 *                         },
 *                     )
 *                     .padding(horizontal = 16.dp, vertical = 11.dp),
 *                 horizontalArrangement = Arrangement.spacedBy(12.dp),
 *                 verticalAlignment = Alignment.CenterVertically,
 *             ) {
 *                 if (showAvatars) {
 *                     val user = item.avatar ?: ChatUser(item.id, item.title)
 *                     Box {
 *                         if (mediaRuntime != null && user.avatar.isNotBlank()) {
 *                             ChatAvatar(user = user, theme = theme, strings = ChatStrings.Default,
 *                                 size = 48.dp, onClick = null, mediaRuntime = mediaRuntime)
 *                         } else {
 *                             InitialAvatar(user, theme)
 *                         }
 *                         if (item.isOnline) {
 *                             Box(
 *                                 Modifier
 *                                     .align(Alignment.BottomEnd)
 *                                     .size(12.dp)
 *                                     .background(Color(theme.successColor), CircleShape)
 *                                     .border(2.dp, Color(theme.backgroundColor), CircleShape),
 *                             )
 *                         }
 *                     }
 *                 }
 *                 Column(Modifier.weight(1f)) {
 *                     Text(item.title, color = Color(theme.incomingTextColor), fontSize = theme.fontSize.sp,
 *                         fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
 *                     Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
 *                         when (item.lastMessageStatus) {
 *                             MessageStatus.FAILED -> Text("!", color = Color(theme.errorColor), fontSize = theme.smallFontSize.sp, fontWeight = FontWeight.Bold)
 *                             MessageStatus.SENDING -> Text("⏳", color = Color(theme.placeholderColor), fontSize = theme.smallFontSize.sp)
 *                             else -> Unit
 *                         }
 *                         if (previewPrefix.isNotEmpty()) {
 *                             Text(previewPrefix, color = Color(theme.errorColor), fontSize = theme.smallFontSize.sp, maxLines = 1)
 *                         }
 *                         Text(previewText, color = Color(if (item.typingLabel.isNotBlank()) theme.accentColor else theme.inkSoftColor),
 *                             fontSize = theme.smallFontSize.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
 *                     }
 *                 }
 *                 if (isRevealed) {
 *                     Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
 *                         onTogglePin?.let { pin ->
 *                             SwipeActionButton(if (item.isPinned) "取消置顶" else "置顶", theme.accentColor) {
 *                                 revealedId = null
 *                                 pin(item)
 *                             }
 *                         }
 *                         onToggleMute?.let { mute ->
 *                             SwipeActionButton(if (item.isMuted) "响铃" else "免打扰", theme.inkSoftColor) {
 *                                 revealedId = null
 *                                 mute(item)
 *                             }
 *                         }
 *                         onDelete?.let { del ->
 *                             SwipeActionButton("删除", theme.errorColor) {
 *                                 revealedId = null
 *                                 del(item)
 *                             }
 *                         }
 *                     }
 *                 } else {
 *                     Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
 *                         Text(item.timeLabel, color = Color(theme.placeholderColor), fontSize = theme.smallFontSize.sp)
 *                         UnreadMarker(item, theme)
 *                     }
 *                 }
 *             }
 *             Box(
 *                 modifier = Modifier
 *                     .fillMaxWidth()
 *                     .padding(start = if (showAvatars) 76.dp else 16.dp)
 *                     .height(0.5.dp)
 *                     .background(Color(theme.borderColor)),
 *             )
 *             }
 *         }
 *     }
 * }
 *
 * @Composable
 * private fun SwipeActionButton(label: String, bgColor: Long, onClick: () -> Unit) {
 *     Text(
 *         text = label,
 *         color = Color.White,
 *         fontSize = 12.sp,
 *         modifier = Modifier
 *             .background(Color(bgColor), RoundedCornerShape(6.dp))
 *             .clickable(onClickLabel = label, onClick = onClick)
 *             .padding(horizontal = 8.dp, vertical = 6.dp),
 *     )
 * }
 *
 * @Composable
 * private fun InitialAvatar(user: ChatUser, theme: ChatTheme) {
 *     Box(Modifier.size(48.dp).background(Color(theme.avatarBackgroundColor), CircleShape), contentAlignment = Alignment.Center) {
 *         Text(avatarInitial(user), color = Color(theme.avatarForegroundColor), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
 *     }
 * }
 *
 * @Composable
 * private fun UnreadMarker(item: ChatImConversationItem, theme: ChatTheme) {
 *     if (item.unreadCount <= 0) {
 *         if (item.isMuted) {
 *             Text(
 *                 text = "免打扰",
 *                 color = Color(theme.placeholderColor),
 *                 fontSize = (theme.smallFontSize - 1f).sp,
 *             )
 *         }
 *         return
 *     }
 *     if (item.isMuted) {
 *         Box(Modifier.size(10.dp).background(Color(theme.placeholderColor), CircleShape))
 *         return
 *     }
 *     val count = if (item.unreadCount > 99) "99+" else item.unreadCount.toString()
 *     Box(
 *         Modifier.heightIn(min = 18.dp).widthIn(min = 18.dp)
 *             .background(Color(theme.errorColor), RoundedCornerShape(9.dp)).padding(horizontal = 5.dp),
 *         contentAlignment = Alignment.Center,
 *     ) {
 *         Text(count, color = Color(theme.accentForegroundColor), fontSize = (theme.smallFontSize - 1f).sp)
 *     }
 * }
 *
 */
