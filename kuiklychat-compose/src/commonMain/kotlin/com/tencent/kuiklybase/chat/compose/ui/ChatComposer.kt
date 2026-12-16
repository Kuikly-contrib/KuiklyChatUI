package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.border
import com.tencent.kuikly.compose.foundation.clickable
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.Row
import com.tencent.kuikly.compose.foundation.layout.Spacer
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.height
import com.tencent.kuikly.compose.foundation.layout.heightIn
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.layout.width
import com.tencent.kuikly.compose.foundation.shape.RoundedCornerShape
import com.tencent.kuikly.compose.foundation.text.BasicTextField
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.draw.clip
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.graphics.SolidColor
import com.tencent.kuikly.compose.ui.text.TextRange
import com.tencent.kuikly.compose.ui.text.TextStyle
import com.tencent.kuikly.compose.ui.text.input.TextFieldValue
import com.tencent.kuikly.compose.ui.focus.FocusRequester
import com.tencent.kuikly.compose.ui.focus.focusRequester
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import com.tencent.kuikly.compose.extension.keyboardHeightChange
import com.tencent.kuiklybase.chat.compose.core.ChatController
import com.tencent.kuiklybase.chat.compose.core.ChatIntent
import com.tencent.kuiklybase.chat.compose.core.ChatStrings
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun ChatComposer(
    controller: ChatController,
    theme: ChatTheme,
    strings: ChatStrings,
    config: ChatScreenConfig,
    slots: ChatSlots,
    callbacks: ChatCallbacks,
    onKeyboardHeightChange: ((Float) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val im = LocalChatIm.current
    val focusRequester = remember(controller) { FocusRequester() }
    LaunchedEffect(controller, config.autofocus) {
        if (config.autofocus) focusRequester.requestFocus()
    }
    var isPickingAttachment by remember(controller) { mutableStateOf(false) }
    val state = controller.collectChatState()
    val input = state.draftText
    val pendingAttachments = state.draftAttachments
    val isSending = im == null && state.isSending
    val canSend = (input.isNotBlank() || pendingAttachments.isNotEmpty()) && !isSending && config.composerAllowSubmit
    val sessionError = state.error
    val attachmentRequest = callbacks.onAttachmentRequest
    val commandPick = callbacks.pickAttachmentsFromCommand
    val commandTiles = callbacks.attachmentCommandTiles.ifEmpty {
        ChatAttachmentCommandTile.entries.toList()
    }
    var showAttachmentSheet by remember(controller) { mutableStateOf(false) }
    var showEmojiPicker by remember(controller) { mutableStateOf(false) }
    var voiceMode by remember(controller) { mutableStateOf(false) }
    val useCommandSheet = commandPick != null

    fun sendOrStop() {
        if (isSending) {
            controller.dispatch(ChatIntent.StopGeneration)
        } else if (canSend) {
            if (submitImDraft(controller, im, input, pendingAttachments)) {
                callbacks.onTextChanged?.invoke(controller.state.draftText)
            }
        }
    }

    fun pickFromCommand(tile: ChatAttachmentCommandTile) {
        val pick = commandPick ?: return
        scope.launch {
            isPickingAttachment = true
            try {
                val picked = pick(tile)
                controller.setDraftAttachments(mergePickedAttachments(pendingAttachments, picked))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                callbacks.onAttachmentRequestError?.invoke(error)
            } finally {
                isPickingAttachment = false
            }
        }
    }

    var textFieldValue by remember(controller) {
        mutableStateOf(TextFieldValue(text = input, selection = TextRange(input.length)))
    }
    var lastDispatchedDraft by remember(controller) { mutableStateOf(input) }
    LaunchedEffect(input) {
        if (input != lastDispatchedDraft && input != textFieldValue.text) {
            textFieldValue = TextFieldValue(text = input, selection = TextRange(input.length))
        }
        if (input == lastDispatchedDraft || input != textFieldValue.text) {
            lastDispatchedDraft = input
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(theme.composerColor))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(Color(theme.borderColor)),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = theme.contentPadding.dp,
                    end = theme.contentPadding.dp,
                    top = 10.dp,
                    bottom = 10.dp + config.composerBottomInsetDp.dp,
                )
        ) {
        if (sessionError != null) {
            Text(
                text = "${strings.failed}: ${sessionError.message}",
                color = Color(theme.errorColor),
                fontSize = theme.smallFontSize.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { controller.dispatch(ChatIntent.ClearError) }
                    .padding(bottom = 8.dp)
            )
        }
        slots.composerHeaderContent?.invoke()
        if (slots.composerHeaderContent != null) {
            Spacer(Modifier.height(8.dp))
        }
        if (useCommandSheet) {
            ChatComposerDshInputCard(
                input = input,
                onInputChange = {
                    controller.setDraft(it)
                    callbacks.onTextChanged?.invoke(it)
                },
                pendingAttachments = pendingAttachments,
                onRemoveAttachment = { attachmentId ->
                    controller.setDraftAttachments(pendingAttachments.filterNot { it.id == attachmentId })
                },
                theme = theme,
                strings = strings,
                config = config,
                isSending = isSending,
                canSend = canSend,
                isPickingAttachment = isPickingAttachment,
                onOpenAttachmentSheet = { showAttachmentSheet = true },
                onSendOrStop = { sendOrStop() },
                onKeyboardHeightChange = onKeyboardHeightChange,
                pendingContent = slots.pendingAttachmentsContent,
            )
            ChatAttachmentCommandSheet(
                visible = showAttachmentSheet,
                tiles = commandTiles,
                theme = theme,
                strings = strings,
                onDismiss = { showAttachmentSheet = false },
                onPickTile = { tile -> pickFromCommand(tile) },
            )
        } else {
        ChatComposerPendingAttachments(
            attachments = pendingAttachments,
            theme = theme,
            strings = strings,
            onRemove = { attachmentId ->
                    controller.setDraftAttachments(pendingAttachments.filterNot { it.id == attachmentId })
            },
            content = slots.pendingAttachmentsContent,
        )
        if (pendingAttachments.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            slots.composerLeadingContent?.invoke()
            if (slots.composerLeadingContent != null) Spacer(Modifier.width(8.dp))

            if (attachmentRequest != null) {
                ChatComposerAttachmentButton(
                    enabled = !isSending && !isPickingAttachment,
                    isPicking = isPickingAttachment,
                    theme = theme,
                    onClickLabel = CHAT_ACCESSIBILITY_ADD_ATTACHMENT,
                    onClick = {
                        scope.launch {
                            isPickingAttachment = true
                            try {
                                val picked = attachmentRequest()
                                controller.setDraftAttachments(
                                    mergePickedAttachments(pendingAttachments, picked),
                                )
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (error: Throwable) {
                                callbacks.onAttachmentRequestError?.invoke(error)
                            } finally {
                                isPickingAttachment = false
                            }
                        }
                    },
                    content = slots.attachmentButtonContent,
                )
                Spacer(Modifier.width(8.dp))
            }

            if (slots.composer.voiceRecorderContent != null) {
                ChatPressableText(
                    enabled = true,
                    onClick = {
                        voiceMode = !voiceMode
                        if (voiceMode) showEmojiPicker = false
                    },
                    onClickLabel = strings.im.voice,
                    modifier = Modifier.padding(end = 6.dp),
                ) { _ ->
                    Text(if (voiceMode) "⌨" else "🎤", fontSize = 20.sp)
                }
            }

            if (voiceMode && slots.composer.voiceRecorderContent != null) {
                Box(modifier = Modifier.weight(1f)) {
                    slots.composer.voiceRecorderContent.invoke { voiceAttachment ->
                        controller.sendMessage("", listOf(voiceAttachment), im?.ui?.quote ?: state.replyingTo)
                        voiceMode = false
                    }
                }
            } else {
                val inputShape = RoundedCornerShape(20.dp)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 40.dp, max = 112.dp)
                        .clip(inputShape)
                        .background(Color(theme.surfaceMutedColor), inputShape)
                        .border(1.dp, Color(theme.borderColor), inputShape)
                        .clickable { focusRequester.requestFocus() }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    BasicTextField(
                        value = textFieldValue,
                        onValueChange = { next ->
                            val clampedText = config.maxTextLength?.let { next.text.take(it) } ?: next.text
                            val clampedValue = if (clampedText == next.text) {
                                next
                            } else {
                                next.copy(
                                    text = clampedText,
                                    selection = TextRange(
                                        next.selection.start.coerceIn(0, clampedText.length),
                                        next.selection.end.coerceIn(0, clampedText.length),
                                    ),
                                )
                            }
                            textFieldValue = clampedValue
                            if (clampedValue.text != lastDispatchedDraft) {
                                lastDispatchedDraft = clampedValue.text
                                controller.setDraft(clampedValue.text)
                                callbacks.onTextChanged?.invoke(clampedValue.text)
                            }
                        },
                        textStyle = TextStyle(
                            color = Color(theme.incomingTextColor),
                            fontSize = theme.fontSize.sp,
                        ),
                        cursorBrush = SolidColor(Color(theme.accentColor)),
                        maxLines = config.maxLines,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .then(
                                if (onKeyboardHeightChange != null) {
                                    Modifier.keyboardHeightChange { onKeyboardHeightChange(it.height) }
                                } else {
                                    Modifier
                                },
                            ),
                        decorationBox = { innerTextField ->
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (textFieldValue.text.isEmpty()) {
                                    Text(
                                        text = strings.inputPlaceholder,
                                        color = Color(theme.placeholderColor),
                                        fontSize = theme.fontSize.sp,
                                    )
                                }
                                innerTextField()
                            }
                        },
                    )
                }
            }
            if (slots.composer.emojiPickerContent != null) {
                ChatPressableText(
                    enabled = true,
                    onClick = {
                        showEmojiPicker = !showEmojiPicker
                        if (showEmojiPicker) voiceMode = false
                    },
                    onClickLabel = "Emoji",
                    modifier = Modifier.padding(start = 6.dp),
                ) { _ ->
                    Text("😊", fontSize = 20.sp)
                }
            }
            Spacer(Modifier.width(8.dp))

            if (slots.composerTrailingContent != null) {
                slots.composerTrailingContent.invoke(isSending, ::sendOrStop)
            } else {
                ComposerSendButton(
                    isSending = isSending,
                    canSend = canSend,
                    theme = theme,
                    onClick = ::sendOrStop,
                )
            }
        }
        if (showEmojiPicker && slots.composer.emojiPickerContent != null) {
            Spacer(Modifier.height(8.dp))
            slots.composer.emojiPickerContent.invoke(
                { emoji ->
                    val next = config.maxTextLength?.let { (textFieldValue.text + emoji).take(it) } ?: (textFieldValue.text + emoji)
                    textFieldValue = TextFieldValue(text = next, selection = TextRange(next.length))
                    lastDispatchedDraft = next
                    controller.setDraft(next)
                    callbacks.onTextChanged?.invoke(next)
                },
                { showEmojiPicker = false },
            )
        }
        }
        }
    }
}
