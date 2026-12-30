---
last_updated: 2026-12-29
status: active
owner: @kuikly-chat-team
---

# KuiklyChat UI — API Reference

> This reference covers the Kotlin SDK's current entry points. The base version `1.5.0` comes from `gradle.properties` (`MAVEN_VERSION`) and does not imply a binary ABI guarantee.
>
> Coordinates: `com.tencent.kuiklybase:kuiklychat-compose:1.5.0-2.1.21` and `com.tencent.kuiklybase:kuiklychat-compat:1.5.0-2.1.21`. HarmonyOS uses `1.5.0-2.0.21-KBA-010`. Artifacts are uploaded to `kuikly-open` and resolved by hosts from `https://mirrors.tencent.com/nexus/repository/maven-tencent/`.

## Table of Contents

- [Authentication](#authentication)
- [ChatController](#chatcontroller)
  - [Construct ChatController](#construct-chatcontroller)
  - [sendText](#sendtext)
  - [sendMessage](#sendmessage)
  - [dispatch](#dispatch)
- [Kuikly DSL](#kuikly-dsl)
  - [ChatControllerSession](#chatcontrollersession)
  - [ChatDockComposer](#chatdockcomposer)
  - [ChatWelcomeState](#chatwelcomestate)
- [Kuikly Compose DSL](#kuikly-compose-dsl)
  - [ChatScreen](#chatscreen)
  - [Message Overrides, Agent Process Binding & Attachment Picker](#message-overrides-agent-process-binding--attachment-picker-recommended-pattern)
  - [Legacy Compatibility: Message Model & Builders](#legacy-compatibility-message-model-9-variants--builders-dispatch-deprecated)
  - [Compose IM](#compose-im)
  - [ChatAgentComposer](#chatagentcomposer)
  - [ChatLiquidGlass](#chatliquidglass)
- [ChatMessage](#chatmessage)
- [Additional Public API](#additional-public-api)
- [Complete Public Surface](#complete-public-surface)

## Authentication

None. Callers construct `ChatController` in process and pass it to a UI entry. Network credentials, if any, stay in the host's `ChatMessageSender`.

---

## ChatController

Package: `com.tencent.kuiklybase.chat.compose.core`. Module: `kuiklychat-core` (pulled in by compose and compat).

Single state owner for both UI stacks. It does not render and does not import AG-UI types.

### Construct ChatController

Creates the session state, optional send pipeline, and optional history loader.

**Parameters**

| Name | In | Type | Required | Description |
|------|----|------|----------|-------------|
| `currentUser` | argument | `ChatUser` | yes | The local participant. `id` and `name` are used for outgoing messages. |
| `scope` | argument | `CoroutineScope` | yes | Scope for send and history jobs. Cancel it when the page is destroyed, or call `dispose()`. |
| `sender` | argument | `ChatMessageSender?` | no | Returns `Flow<ChatStreamEvent>`. `null` marks the user message sent immediately. |
| `historyLoader` | argument | `ChatHistoryLoader?` | no | Loads the first page when `initialMessages` is empty. |
| `initialMessages` | argument | `List<ChatMessage>` | no | Seed list. Default `emptyList()`. |
| `assistantUser` | argument | `ChatUser` | no | Author of streamed replies. Default `ChatUser("assistant", "Assistant")`. |
| `clock` | argument | `ChatClock` | no | Timestamps. Default `ChatClock.System`. |
| `logger` | argument | `ChatLogger?` | no | Optional structured logger. Default `null`. |

**Responses**

| Result | Description |
|--------|-------------|
| instance | `state` / `stateFlow` hold `ChatState`. `effects` emits `ScrollToBottom`, `ShowError`, or `CopyToClipboard`. |

```kotlin
val scope = CoroutineScope(SupervisorJob())
val controller = ChatController(
    currentUser = ChatUser(id = "me", name = "我"),
    scope = scope,
    sender = ChatMessageSender { message ->
        flow {
            emit(ChatStreamEvent.TextDelta(text = "收到：${message.text}"))
            emit(ChatStreamEvent.Completed)
        }
    },
)
```

### sendText

Accepts a trimmed text message. With a sender configured, messages submitted during another send or while disconnected are queued in submission order.

**Parameters**

| Name | In | Type | Required | Description |
|------|----|------|----------|-------------|
| `rawText` | argument | `String` | yes | User text. Blank input is rejected. |

**Responses**

| Result | Description |
|--------|-------------|
| `true` | Message appended and sent or queued. Without a sender, it is marked sent locally. |
| `false` | Text is blank or the controller has been disposed. |

```kotlin
controller.sendText("今晚吃什么")
```

### sendMessage

Same as `sendText`, plus attachments.

**Parameters**

| Name | In | Type | Required | Description |
|------|----|------|----------|-------------|
| `rawText` | argument | `String` | yes | May be empty when `attachments` is not. |
| `attachments` | argument | `List<MessagePart.Attachment>` | no | Image or file parts. Default `emptyList()`. |

The overload with `replyTo: QuotedPreview?` preserves the quote in the submitted message and on retry. Attachment validation can also cause `sendMessage` to return `false`.

```kotlin
controller.sendMessage("看看这张图", listOf(attachment))
```

### dispatch

Applies a `ChatIntent`. UI code should prefer this over mutating `ChatState` directly.

**Parameters**

| Name | In | Type | Required | Description |
|------|----|------|----------|-------------|
| `intent` | argument | `ChatIntent` | yes | `SendText`, `SendMessage`, `StopGeneration`, `RetryMessage`, `LoadEarlier`, `Refresh`, `ClearError`, `ClearUnread`, `DeleteMessage`, `UpsertMessage`, `ReplaceMessages`, `SetListNearBottom`. |

```kotlin
controller.dispatch(ChatIntent.StopGeneration)
controller.dispose()
scope.cancel()
```

Other methods on the same class, taken from source: `stopGeneration()`, `retryMessage(messageId)`, `loadEarlier()`, `refresh()`, `deleteMessage(messageId)`, `clearError()`, `clearUnread()`, `upsertExternalMessage(message)`, `replaceExternalMessages(messages, hasMoreEarlier)`, `dispose()`.

---

## Kuikly DSL

Package: `com.tencent.kuiklybase.chat.session.controller` and `com.tencent.kuiklybase.chat.composer`. Module: `kuiklychat-compat`.

### ChatControllerSession

Renders the AI chat page: header, message list, welcome state, scroll-to-bottom button, optional dock composer, and image preview. The parent must give it a bounded height (`flex(1f)`).

**Parameters**

| Name | In | Type | Required | Description |
|------|----|------|----------|-------------|
| `controller` | argument | `ChatController` | yes | State source. |
| `theme` | argument | `ChatTheme` | no | Default `ChatTheme.Default`. |
| `strings` | argument | `ChatStrings` | no | Default `ChatStrings.Default`. |
| `showDateSeparators` | argument | `Boolean` | no | Default `true`. |
| `showHeader` | argument | `Boolean` | no | Default `true`. Set to `false` when the host renders its own navigation bar. |
| `showComposer` | argument | `Boolean` | no | Default `true`. Set to `false` when the host renders its own input and drives `ChatController` directly. |
| `dateTimeFormatter` | argument | `ChatDateTimeFormatter` | no | Default `LocalChatDateTimeFormatter.Default`. |
| `dateSeparatorClock` | argument | `ChatClock` | no | Default `ChatClock.System`. |
| `composerBottomInset` | argument | `Float` | no | Optional bottom inset for the dock. Default `0f`; the demo does not apply a safe-area inset. |
| `loadEarlierThreshold` | argument | `Float` | no | Default `100f`. |
| `headerTitle` | argument | `String` | no | Default `"对话"`. |
| `welcomeTitle` | argument | `String` | no | Default `"今天想聊点什么"`. |
| `welcomeSubtitle` | argument | `String` | no | Default `"点一条日常提示，或自己写"`. |
| `suggestions` | argument | `List<ChatSuggestion>` | no | Four built-in prompts when omitted. |
| `onCopyToClipboard` | argument | `((String) -> Unit)?` | no | Handles `ChatEffect.CopyToClipboard`. |
| `renderMessage` | argument | `(ViewContainer<*, *>.(ChatMessage) -> Boolean)?` | no | Return `true` to skip the default message body. |
| `conversationHost` | argument | `ChatConversationHost?` | no | Enables the conversation drawer. |

```kotlin
View {
    attr {
        flex(1f)
        flexDirection(FlexDirection.COLUMN)
    }
    ChatControllerSession(controller = controller)
}
```

### ChatDockComposer

Bottom input used inside `ChatControllerSession`. Hosts can also place it themselves. The add button stays hidden unless `attachmentPicker` or `onPickAttachments` is set.

**Parameters** (`ChatDockComposerConfig`)

| Name | In | Type | Required | Description |
|------|----|------|----------|-------------|
| `theme` | config | `ChatTheme` | no | Default `ChatTheme.Default`. |
| `placeholder` | config | `String` | no | Default `"输入消息"`. |
| `expandedPlaceholder` | config | `String` | no | Default `"输入消息"`. |
| `safeAreaBottom` | config | `Float` | no | Bottom inset. |
| `maxAttachmentCount` | config | `Int` | no | Default `9`. |
| `attachmentSource` | config | `LlmAttachmentSource` | no | Default `PHOTO_LIBRARY`. |
| `attachmentPicker` | config | `LlmAttachmentPicker?` | no | Host-owned picker; enables the add button. |
| `sending` | config | `() -> Boolean` | no | Return an observable-backed value so the button switches to stop. |
| `draftText` | config | `() -> String` | no | Supplies the text used when the send button is pressed. |
| `onDraftTextChange` | config | `(String) -> Unit` | no | Receives input edits; pair with `ChatController.setDraft()` for a host-owned draft. |
| `onSend` | config | `(String, List<MessagePart.Attachment>) -> Boolean` | no | Return whether the send was accepted. |
| `onStop` | config | `() -> Unit` | no | Stop control. |
| `attachmentTitle` / `cameraLabel` / `galleryLabel` | config | `String` | no | Labels for the attachment sheet. |
| `onPickAttachments` | config | `((remaining: Int, accept: (List<MessagePart.Attachment>) -> Unit) -> Unit)?` | no | Host picker. `null` hides the add button unless a picker is set. |
| `onPreviewAttachment` | config | `(String) -> Unit` | no | Called when a draft attachment is previewed. |
| `maxTextLength` | config | `Int?` | no | Maximum draft characters; values are safely trimmed. |
| `autofocus` | config | `Boolean` | no | Requests composer focus on first render (Compose). |
| `onKeyboardHeightChange` | config | `(Float) -> Unit` | no | Receives keyboard height changes. |
| `useInternalKeyboardLift` | config | `Boolean` | no | Default `true`; set `false` when the host positions the dock itself. |

```kotlin
ChatDockComposer {
    placeholder = "输入消息"
    sending = { controller.state.isSending }
    draftText = { controller.state.draftText }
    onDraftTextChange = { controller.setDraft(it) }
    onSend = { text, attachments -> controller.sendMessage(text, attachments) }
    onStop = { controller.dispatch(ChatIntent.StopGeneration) }
}
```

### ChatWelcomeState

Empty-state block. `ChatControllerSession` already shows one. `ChatSuggestion` fields are `text`, `prompt` (defaults to `text`), and optional `accentColor`. `ChatWelcomeStateConfig` also accepts `heroText`, `primaryColor`, `surfaceColor`, `titleColor`, `subtitleColor`, and `borderColor`.

```kotlin
ChatWelcomeState {
    title = "今天想聊点什么"
    subtitle = "点一条日常提示，或自己写"
    suggestions = listOf(ChatSuggestion(text = "今晚吃什么", prompt = "帮我挑三道家常菜"))
    onSuggestionClick = { controller.sendText(it.prompt) }
}
```

Image preview is `ChatZoomImage` (`viewName` `"ChatZoomImage"`). Android, iOS, and Harmony hosts must register a native view of that name. Pinch range in those views is 1x to 4x.

---

## Kuikly Compose DSL

Package: `com.tencent.kuiklybase.chat.compose.ui`. Module: `kuiklychat-compose`.

### ChatScreen

Compose entry bound to the same `ChatController`. Two overloads exist: one without user resolution, and one that takes `ChatUserResolutionConfig` (`cacheNamespace` must be non-blank).

**Parameters**

| Name | In | Type | Required | Description |
|------|----|------|----------|-------------|
| `controller` | argument | `ChatController` | yes | Same controller as the DSL session. |
| `userResolution` | argument | `ChatUserResolutionConfig` | no | Second overload only. |
| `modifier` | argument | `Modifier` | no | Default `Modifier`. |
| `theme` | argument | `ChatTheme` | no | Default `ChatTheme.Default`. |
| `strings` | argument | `ChatStrings` | no | Default `ChatStrings.Default`. |
| `config` | argument | `ChatScreenConfig` | no | Default `ChatScreenConfig.Default`. |
| `slots` | argument | `ChatSlots` | no | Default `ChatSlots.Default`. |
| `callbacks` | argument | `ChatCallbacks` | no | Default `ChatCallbacks.Empty`. |
| `mediaConfig` | argument | `ChatMediaConfig` | no | Default `ChatMediaConfig.Default`. |
| `textRenderConfig` | argument | `ChatTextRenderConfig` | no | Default `ChatTextRenderConfig.Default`. |
| `rendererRegistry` | argument | `MessageRendererRegistry` | no | Deprecated compatibility fallback; prefer `ChatSlots.messageRowContent` and `ChatSlots.agentProcess`. |
| `listState` | argument | `LazyListState` | no | Defaults to a list state remembered for this controller. |
| `conversationKey` | argument | `String` | no | Identity of the displayed room. Default empty string. |
| `isLoadingInitial` / `loadingEarlier` | argument | `Boolean` | no | Host-provided loading flags. Both default to `false`. |
| `preset` | argument | `ChatScreenPreset` | no | Defaults to `config.preset`. Use `AGENT` for Agent chat. |
| `im` | argument | `ChatImConfig?` | no | Optional IM configuration; `ChatImScreen` is the dedicated IM entry. |

```kotlin
ChatScreen(
    controller = controller,
    theme = ChatTheme.Default,
)
```

`ChatScreenConfig` controls sender names, avatars, grouped/time/status chrome, date separators, grouping windows, composer style (`STANDARD`, `FLOATING_CAPSULE`, `AGENT_CARD`), liquid glass (`enableLiquidGlass`), external Agent run state (`isExternalGenerating`, `composerAllowSubmit`, generating/sending placeholders), bubble width ratio, and composer bottom inset. `ChatSlots` controls list, composer (`composerHeaderContent`, `composerAboveContent`, `composerToolbarLeadingContent`, `composerToolbarTrailingContent`, `pendingAttachmentsContent`, `errorBannerContent`), and message-content slots. `ChatCallbacks` additionally exposes `onStopGeneration` and `onComposerTopChanged` for Agent sessions and floating overlays.

### Message Overrides, Agent Process Binding & Attachment Picker (Recommended Pattern)

`kuiklychat-compose` standardizes message customization on a single primary pattern:

1. **Row override & wrapper (`ChatSlots.messageRowContent`)**: receives `(message, groupStatus, defaultRow)`. Calling `defaultRow()` renders the complete default row (native `agentProcess` section, system notice, or full `ChatMessageRow` bubble). Custom bubbles inside `messageRowContent` can read `LocalChatMessageSelection.current` (`ChatMessageSelectionController`) together with `ChatSelectableMessage` to reuse the SDK's built-in finger-anchored action menu and block text selection sheet.
2. **Text-part override (`ChatSlots.textPartContent`)**: overrides Markdown/text rendering inside the default bubble without replacing row chrome.
3. **First-class Agent process binding (`ChatSlots.agentProcess` / `ChatAgentProcessBinding`)**: binds `groupForMessage` (`AgentDisplayGroup?`) and `recordForMessage` (`AgentCardRecord?`) directly to `ChatScreen` / `ChatMessageList` with dedicated `LazyColumn` content types (`"agent_process_group"` / `"agent_process_record"`).

**`ChatAgentProcessBinding` Parameters** (`com.tencent.kuiklybase.chat.compose.ui`)

| Field | Type | Default | Description |
|-------|------|---------|-------------|
| `groupForMessage` | `(ChatMessage) -> AgentDisplayGroup?` | `{ null }` | Resolves an Agent process group for a message row. |
| `recordForMessage` | `(ChatMessage) -> AgentCardRecord?` | `{ null }` | Resolves a standalone process record (`AgentSessionCard`) when no group matched. |
| `foldStateProvider` | `() -> AgentRunFoldState` | `{ AgentRunFoldState() }` | Supplies fold/expand state (read lazily inside `derivedStateOf`). |
| `timelineStateProvider` | `() -> AgentCardTimelineState` | `{ AgentCardTimelineState() }` | Supplies per-card disclosure/body/JSON tree expansion state. |
| `onToggleGroup` | `(groupId: String, currentlyExpanded: Boolean) -> Unit` | `{ _, _ -> }` | Called when the user taps a process group header. |
| `onCardAction` | `(AgentCardAction) -> Unit` | `{}` | Handles disclosure, body, JSON node, and full-record fetch actions. |
| `theme` | `AgentCardTheme?` | `null` | Defaults to `AgentCardTheme.fromChatTheme(chatTheme)` when omitted. |
| `strings` | `AgentStrings` | `AgentStrings.Default` | Localized labels for process headers and cards. |
| `compactStyle` | `Boolean` | `true` | Uses `AgentCompactRunProcessGroupSection` when `true`, `AgentRunProcessGroupSection` when `false`. |
| `showDuration` | `Boolean` | `true` | Controls elapsed-time display in compact headers. |
| `expandWhileActive` | `Boolean` | `false` | Keeps active or uncollapsed intermediate process groups expanded by default. |
| `maxExpandedHeightDp` | `Float?` | `null` | Optional bounded height for non-compact `AgentRunProcessGroupSection`. |
| `activityIcon` | `(@Composable (AgentProcessActivity, Color, Boolean) -> Unit)?` | `null` | Optional icon override for compact process headers and rows. |
| `headerContent` | `(@Composable (ChatMessage, AgentDisplayGroup) -> Unit)?` | `null` | Optional slot rendered immediately above a process group (e.g. team author header). |
| `recordHeaderContent` | `(@Composable (ChatMessage, AgentCardRecord) -> Unit)?` | `null` | Optional slot rendered above a standalone process record card. |

4. **Built-in attachment picker (`ChatAttachmentPicker`)**: UI-only hosts use `kuiklychat-compose` directly without depending on `kuiklychat-ai`:

| Symbol | Package / SourceSet | Description |
|--------|---------------------|-------------|
| `ChatAttachmentSource` / `ChatAttachmentKind` | `compose.ui` (`commonMain`) | Capture sources (`PHOTO_LIBRARY`, `CAMERA`, `FILE`) and categories (`IMAGE`, `FILE`, `AUDIO`). |
| `ChatPickedAttachment` | `compose.ui` (`commonMain`) | Platform-neutral picked payload with `.toMessageAttachment(): MessagePart.Attachment`. |
| `ChatAttachmentPicker` | `compose.ui` (`commonMain`) | Host picker contract (`supportedSources`, `pick(source, maxCount)`). |
| `ChatAttachmentPickerRegistry` | `compose.ui` (`commonMain`) | Process-local registry (`current`, `install`, `clear`) used by Android Activity hosts. |
| `ChatAttachmentPickerModule` | `compose.ui` (`commonMain`) | Kuikly Module bridge (`"KRChatAttachmentPickerModule"`) matching `KuiklyChatIOS` and `KuiklyChatOhos`. |
| `chatAttachmentPickerExternalModules()` | `compose.ui` (`commonMain`) | Module map merged in `Pager.createExternalModules()` on iOS / HarmonyOS. |
| `resolveChatAttachmentPicker(pager)` | `compose.ui` (`commonMain`) | Resolves `ChatAttachmentPickerRegistry.current`, falling back to `createChatAttachmentPicker(pager)`. |
| `ChatCallbacks.withAttachmentPicker(picker, maxCount)` | `compose.ui` (`commonMain`) | Wires `attachmentCommandTiles` and `pickAttachmentsFromCommand` in one call. |
| `AndroidChatAttachmentPickerRegistry` | `compose.platform.android` (`androidMain`) | Ready-to-use Android photo/camera/document picker (`install(activity, wrapper?)`, `dispatchActivityResult`, `dispatchPermissionResult`, `clear`). |

### Legacy Compatibility: Message Model (9 Variants) & Builders Dispatch (Deprecated)

> **Deprecated for new integrations**: `ChatSlots.messageContent`, `ChatSlots.message.builders` (`ChatMessageBuilders` / `ChatDefaultMessageBuilders`), and `MessageRendererRegistry` remain compiling for compatibility with existing hosts and IM demos, and are annotated `@Deprecated(level = DeprecationLevel.WARNING)`. New integrations should use `ChatSlots.messageRowContent`, `ChatSlots.agentProcess`, and `ChatSlots.textPartContent`.

Following Flyer Chat (`flutter_chat_core` + `flutter_chat_ui`), `kuiklychat-core` defines 9 canonical message variants (`ChatMessageVariant`, derived via `ChatMessage.messageVariant()`), while `kuiklychat-compose` provides the shared chat shell (`ChatScreen`, `ChatMessageList`, `ChatMessageRow`, `ChatComposer`) and dispatches message body rendering by type through `ChatSlots.message.builders` (`ChatMessageBuilders`):

| Variant (`ChatMessageVariant`) | Core `MessagePart` | `ChatMessageBuilders` slot | Default when omitted | Official optional builder |
|---|---|---|---|---|
| `TEXT` | `MessagePart.Text` | `textMessageBuilder` | Built-in `TextPartContent` | — |
| `TEXT_STREAM` | `MessagePart.TextStream` (or `Text` while `STREAMING`) | `textStreamMessageBuilder` | Built-in streaming text/Markdown | — |
| `IMAGE` | `MessagePart.Attachment` (`image/*`) | `imageMessageBuilder` | Empty (renders nothing) | `ChatDefaultMessageBuilders.Image` |
| `FILE` | `MessagePart.Attachment` (other MIME) | `fileMessageBuilder` | Empty (renders nothing) | `ChatDefaultMessageBuilders.File` |
| `VIDEO` | `MessagePart.Attachment` (`video/*`) | `videoMessageBuilder` | Empty (renders nothing) | Host-injected (reference: `ChatDefaultMessageBuilders.Video`) |
| `AUDIO` | `MessagePart.Attachment` (`audio/*`) | `audioMessageBuilder` | Empty (renders nothing) | Host-injected (reference: `ChatDefaultMessageBuilders.Audio`) |
| `SYSTEM` | `MessagePart.SystemNotice` | `systemMessageBuilder` | Empty (renders nothing) | `ChatDefaultMessageBuilders.System` |
| `CUSTOM` | `MessagePart.Custom` / `AgentCardContent` / `Location` | `customMessageBuilder` / `locationMessageBuilder` | Registry first; otherwise a placeholder for `Custom` or `AgentCardContent`, and no content for `Location` | Host-injected (`locationMessageBuilder` / `MessageRenderer`) |
| `UNSUPPORTED` | `MessagePart.Unsupported` (or empty `parts`) | `unsupportedMessageBuilder` | Built-in unsupported notice | — |

- Use `ChatDefaultMessageBuilders.standard()` to opt into the official image, file, and system notice renderers in one line; audio, video, location, and custom cards are injected by the host as needed.
- A matching `MessageRendererRegistry` entry or its fallback handles the whole message before per-part Builders run. To render `MessagePart.Custom` with `customMessageBuilder`, pass `MessageRendererRegistry.Empty` or a registry with no matching renderer or fallback. To render an `AgentCardContent` message through the registry, register a renderer under `AGENT_CARD_RENDERER_KEY`.
- Outer message chrome (avatar, grouping spacing, time/read status, tap/long-press/swipe-to-reply gestures, reactions, quote/pin banners, and `leading/trailing/top/bottom/header` slots) is always wrapped by `ChatMessageRow`.

```kotlin
ChatScreen(
    controller = controller,
    slots = ChatSlots(
        message = ChatMessageSlots(
            builders = ChatDefaultMessageBuilders.standard().copy(
                audioMessageBuilder = { message, attachment, isMine, modifier, onClick ->
                    MyVoiceBubble(message, attachment, isMine, modifier, onClick)
                },
                locationMessageBuilder = { message, location, isMine, modifier, onClick ->
                    MyLocationCard(message, location, isMine, modifier, onClick)
                },
            ),
        ),
    ),
)
```

### Compose IM

`ChatImScreen` is the general-purpose entry for one-to-one and group rooms. It reuses the standard composer, bubble list, media loader and theme, and adds the IM behaviour that Agent chat does not need. `ChatScreen` stays the entry for Agent sessions.

| Capability | Behaviour |
|---|---|
| Message menu | Long-press or the accessibility action opens an anchored popover by default. A bottom-sheet style is also available. Reply is built in for sent messages; copy requires `ChatCallbacks.onCopyToClipboard`. Reactions, edit, pin, forward, recall, delete and additional actions depend on the host callbacks and message state. Recall asks for confirmation and honours `canRecall`. |
| Quoted reply | The quote reaches `ChatMessageSender` as `replyToId` and `quotedPreview` and survives retry. Tapping a quote scrolls to and highlights the original; quotes outside loaded history go to `onQuoteClick`. |
| Edit | Edit loads the text into the composer under an edit banner. Sending calls `onEditMessage(message, newText)` and restores the earlier draft. |
| Reactions | Chips wrap below the bubble. Own reactions are highlighted and tappable. |
| Receipts | Outgoing messages show “已送达” when `metadata[CHAT_IM_DELIVERED_METADATA_KEY] == "true"`, “已读” for one reader and “N 人已读” for several readers in `readBy`. |
| @mentions | `mentionCandidates` drives an @ suggestion list in the composer and highlights mentions in messages; mentions of the current user get a background. Use `extractChatImMentions` in the sender to build mention ids. |
| Rich text | URLs become clickable through `ChatCallbacks.onLinkClick`. Messages of one to three emoji render large without a bubble. `linkPreviewLoader` adds a host-resolved link card; the SDK never fetches pages. |
| Media | Tapping an image opens a full-screen pager over every image in the room. `audio/*` and `video/*` attachments render voice and video cards; playback stays with `onAttachmentClick`, and `attachmentDurationMillis` supplies durations. |
| Unread | `firstUnreadMessageId` inserts a “以下为新消息” divider; compute it with `messages.firstUnreadMessageId(lastReadId, me.id)`. The typing row (`typingUsers` / `typingLabel`) is no longer rendered by ChatUI; the parameters remain on the API for compatibility. |

```kotlin
ChatImScreen(
    controller = controller,
    conversationKey = roomId,
    mentionCandidates = room.members,
    firstUnreadMessageId = controller.state.messages.firstUnreadMessageId(lastReadId, me.id),
    callbacks = ChatCallbacks(onCopyToClipboard = clipboard::set, onLinkClick = { _, url -> router.open(url) }),
    actions = ChatImActions(
        onToggleReaction = { message, emoji -> api.react(message.id, emoji); controller.toggleReaction(message.id, emoji) },
        onEditMessage = { message, text -> api.edit(message.id, text); controller.editMessageText(message.id, text) },
        onRecallMessage = { message -> api.recall(message.id); controller.recallMessage(message.id) },
        canRecall = { now() - it.createdAt < 2 * 60_000 },
        onTogglePin = { message -> controller.setMessagePinned(message.id, !message.isPinned) },
        onForwardMessage = { message -> router.pickRoom(message) },
        linkPreviewLoader = { url -> api.unfurl(url) },
    ),
)
```

The helpers in `ChatControllerIm.kt` only rewrite local state through `upsertExternalMessage`. The host owns transport, permissions, persistence and server reconciliation. Apply remote read receipts with `controller.markReadBy(readerId, upToMessageId)`. Use one controller per room for independent drafts and history. An overridden `messageContent` or `messageRowContent` owns the whole row and bypasses the IM decorations, and a host `onMessageLongPress` replaces the built-in menu.

会话列表组件（`ChatImConversationList` / `ChatImConversationItem` / `ChatImConversationStrings`）已从 ChatUI 移除，不再作为 SDK 的组成内容；宿主自行实现会话列表。

### ChatAgentComposer

Agent-oriented two-row rounded card composer (`RoundedCornerShape(22.dp)`) used automatically when `ChatScreenConfig.composerStyle == ChatComposerStyle.AGENT_CARD`, and also exposed directly for hosts with custom conversation shells.

**Parameters**

| Name | In | Type | Required | Description |
|------|----|------|----------|-------------|
| `controller` | argument | `ChatController` | yes | State owner for draft text, draft attachments, sending state, and errors. |
| `theme` | argument | `ChatTheme` | no | Colors and font scale. Default `ChatTheme.Default`. |
| `strings` | argument | `ChatStrings` | no | Localized labels and default placeholder. Default `ChatStrings.Default`. |
| `config` | argument | `ChatScreenConfig` | no | Controls `enableLiquidGlass`, `composerAllowSubmit`, `isExternalGenerating`, placeholders, `maxLines`, `maxTextLength`, and `composerBottomInsetDp`. |
| `slots` | argument | `ChatSlots` | no | Supports `composerHeaderContent`, `composerAboveContent`, `pendingAttachmentsContent`, `attachmentButtonContent`, `composerToolbarLeadingContent`, `composerToolbarTrailingContent`, `composerTrailingContent`, and `errorBannerContent`. |
| `callbacks` | argument | `ChatCallbacks` | no | Supports `onTextChanged`, `onAttachmentRequest`, `pickAttachmentsFromCommand`, `attachmentCommandTiles`, `onStopGeneration`, and `onComposerTopChanged`. |
| `keyboardVisible` | argument | `Boolean` | no | Initial keyboard visibility hint. Default `false`. |
| `onKeyboardHeightChange` | argument | `(Float) -> Unit` | no | Receives keyboard height updates from `keyboardHeightChange`. |
| `modifier` | argument | `Modifier` | no | Outer container modifier. Default `Modifier`. |

### ChatLiquidGlass

Helper APIs for Kuikly native iOS 26+ liquid glass adaptation in Compose UI.

| Declaration | Description |
|-------------|-------------|
| `isChatLiquidGlassSupported(): Boolean` | Returns `PlatformUtils.isLiquidGlassSupported()` (true on iOS 26+ with Kuikly 2.5+, false on Android/older iOS/HarmonyOS). |
| `Modifier.chatLiquidGlass(style, tintColor, interactive, enable): Modifier` | Applies native `liquidGlass(...)` only when `enable && isChatLiquidGlassSupported()`. Do not nest `chatLiquidGlass`, and use `Color.Transparent` as surface fill when enabled. |

---

## ChatMessage

Package: `com.tencent.kuiklybase.chat.compose.core`.

| Field | Type | Description |
|-------|------|-------------|
| `id` | `String` | Stable id. |
| `author` | `ChatUser` | `id`, `name`, `avatar`. |
| `parts` | `List<MessagePart>` | `Text`, `TextStream`, `Attachment`, `Location`, `AgentCardContent`, `Custom`, `SystemNotice`, `Unsupported`. |
| `status` | `MessageStatus` | `SENDING`, `STREAMING`, `STREAMING_PARTIAL`, `SENT`, `FAILED`, `CANCELLED`. |
| `createdAt` | `Long` | Epoch millis. |
| `replyToId` | `String?` | Referenced message id. |
| `metadata` | `Map<String, String>` | Host-owned metadata. |
| `outgoing` | `Boolean` | True for the active user's own message. |
| `reactions` | `List<ReactionItem>` | Reactions attached to the message. |
| `threadCount` | `Int` | Thread reply count. |
| `isEdited` / `isDeleted` / `isPinned` | `Boolean` | Message state flags. |
| `readBy` | `List<String>` | User ids that have read the message. |
| `quotedPreview` | `QuotedPreview?` | Cached quoted-message preview. |
| `text` | `String` | Joined `Text` and `TextStream` values. Not a constructor argument. |

```kotlin
ChatMessage(
    id = "user-1",
    author = ChatUser(id = "me", name = "我"),
    parts = listOf(MessagePart.Text("你好")),
    status = MessageStatus.SENT,
    createdAt = 1_758_000_000_000L,
    outgoing = true,
)
```

---

## Additional Public API

The host-facing entries above share `ChatController`. Other public groups are:

- Conversation storage: `ChatConversationStore`, `MemoryChatConversationStore`, `ChatConversationSummary`, `ChatConversationDirectory`, `ChatConversationHost`, plus `ChatController.showConversation()` / `regenerateReply()`.
- Kuikly DSL session and channel helpers: `sessionChatMessage()`, `ChatMessageHelper`, `ChatWelcomeStateConfig`, `ChatSuggestionBar()`, `ChatChannelList()`, `ChatChannelHeader()`, `ChatChannelMemberList()`, and the channel config/slot/theme types.
- Compose extension points: `ChatSlots` (`messageRowContent`, `agentProcess`, `textPartContent`), `ChatAgentProcessBinding`, `ChatAttachmentPicker`, `ChatAttachmentPickerModule`, `ChatAttachmentPickerRegistry`, `resolveChatAttachmentPicker`, `ChatCallbacks.withAttachmentPicker`, `LocalChatMessageSelection`, `ChatScreenConfig`, `ChatUserResolutionConfig`, `ChatBottomSheet`, and media/cache helpers. Deprecated compatibility: `MessageRendererRegistry`, `defaultChatRendererRegistry()`, `ChatMessageBuilders`, `ChatDefaultMessageBuilders`.
- Agent components (`compose.agent`): `AgentRunTimelineGrouper`, `AgentCardTimelineStateReducer`, `AgentStrings`, `AgentSessionCard`, `AgentRunProcessGroupSection`, `AgentInteractionCard`, `AgentInteractionDock`, `AgentCommandPaletteSheet`, `AgentContextUsage`.
- KuiklyAI provider layer: `LlmProvider`, `LlmTransport`, `SseDecoder`, `LlmChatMessage`. `LlmChatController` / `rememberLlmChatController()` are legacy convenience wrappers; the recommended UI state entry is `ChatController`.
- Preview / Mock in `:kuiklychat-testing`: `ChatPreviewData` and `MockChatRepository`.

Each entry is declared in the current source and gated by `explicitApi()`; the keep-set policy is documented in [`public-keep-set.md`](public-keep-set.md).

## Complete Public Surface

`scripts/public-api-baseline.txt` is the machine-checked index of top-level public declarations in the `core`, `compose`, `compat`, and `ai` `commonMain` source sets. `bash scripts/check-public-api.sh` compares the current source against this baseline and fails on added or removed declarations. Refer to the source and its KDoc for complete signatures and member behaviour. This text baseline is not a binary compatibility guarantee.
