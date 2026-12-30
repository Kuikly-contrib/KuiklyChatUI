package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.tencent.kuikly.compose.extension.keyboardHeightChange
import com.tencent.kuikly.compose.foundation.LiquidGlassStyle
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.border
import com.tencent.kuikly.compose.foundation.clickable
import com.tencent.kuikly.compose.foundation.interaction.MutableInteractionSource
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.Spacer
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.height
import com.tencent.kuikly.compose.foundation.layout.heightIn
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.text.BasicTextField
import com.tencent.kuikly.compose.foundation.text.KeyboardActions
import com.tencent.kuikly.compose.foundation.text.KeyboardOptions
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.draw.clip
import com.tencent.kuikly.compose.ui.draw.shadow
import com.tencent.kuikly.compose.ui.focus.FocusRequester
import com.tencent.kuikly.compose.ui.focus.focusRequester
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.graphics.SolidColor
import com.tencent.kuikly.compose.ui.layout.boundsInRoot
import com.tencent.kuikly.compose.ui.layout.onGloballyPositioned
import com.tencent.kuikly.compose.ui.platform.LocalFocusManager
import com.tencent.kuikly.compose.ui.platform.LocalSoftwareKeyboardController
import com.tencent.kuikly.compose.ui.text.TextStyle
import com.tencent.kuikly.compose.ui.text.input.ImeAction
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import com.tencent.kuiklybase.chat.compose.core.ChatController
import com.tencent.kuiklybase.chat.compose.core.ChatIntent
import com.tencent.kuiklybase.chat.compose.core.ChatStrings
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private val AGENT_BOTTOM_GAP = 4.dp
private val AGENT_KEYBOARD_CLEARANCE = 10.dp

/**
 * Agent-oriented two-row rounded card composer for Compose [ChatScreen] and custom host layouts.
 *
 * Adapts to Kuikly native iOS 26+ liquid glass when [ChatScreenConfig.enableLiquidGlass] is true.
 */
@Composable
public fun ChatAgentComposer(
    controller: ChatController,
    theme: ChatTheme = ChatTheme.Default,
    strings: ChatStrings = ChatStrings.Default,
    config: ChatScreenConfig = ChatScreenConfig.Default,
    slots: ChatSlots = ChatSlots.Default,
    callbacks: ChatCallbacks = ChatCallbacks.Empty,
    keyboardVisible: Boolean = false,
    onKeyboardHeightChange: (Float) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val focusRequester = remember(controller) { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(controller, config.autofocus) {
        if (config.autofocus) focusRequester.requestFocus()
    }

    var localKeyboardVisible by remember { mutableStateOf(keyboardVisible) }
    LaunchedEffect(keyboardVisible) { localKeyboardVisible = keyboardVisible }
    var isPickingAttachment by remember(controller) { mutableStateOf(false) }
    var showAttachmentSheet by remember(controller) { mutableStateOf(false) }

    val state = controller.collectChatState()
    val input = state.draftText
    val pendingAttachments = state.draftAttachments
    val isSubmitting = state.isSubmitting
    val isGenerating = config.isExternalGenerating || state.isSending
    // Keep typing, attachments, and toolbar controls responsive while Agent output streams;
    // only explicit composerInputEnabled=false locks the composer and dismisses the keyboard.
    val inputEnabled = config.composerInputEnabled
    val canSend = (input.isNotBlank() || pendingAttachments.isNotEmpty()) &&
        inputEnabled &&
        !isSubmitting &&
        config.composerAllowSubmit
    val rawError = state.error
    val errorAlreadyOnBubble = rawError != null && config.suppressErrorBannerWhenShownOnBubble &&
        state.messages.any { msg ->
            msg.outgoing &&
                msg.status == com.tencent.kuiklybase.chat.compose.core.MessageStatus.FAILED &&
                (msg.metadata["error"] == rawError.message || msg.metadata.values.any { it == rawError.message })
        }
    val sessionError = if (errorAlreadyOnBubble) null else rawError

    val attachmentRequest = callbacks.onAttachmentRequest
    val commandPick = callbacks.pickAttachmentsFromCommand
    val commandTiles = callbacks.attachmentCommandTiles.ifEmpty {
        ChatAttachmentCommandTile.entries.toList()
    }
    val hasAttachments = commandPick != null || attachmentRequest != null

    fun notifyKeyboardHeight(height: Float) {
        localKeyboardVisible = height > 0.5f
        onKeyboardHeightChange(height)
    }

    LaunchedEffect(config.composerInputEnabled) {
        if (!config.composerInputEnabled) {
            keyboardController?.hide()
            focusManager.clearFocus()
            notifyKeyboardHeight(0f)
            showAttachmentSheet = false
        }
    }

    fun submitDraft() {
        val trimmed = input.trim()
        if (!config.composerAllowSubmit || !inputEnabled || isSubmitting) return
        if (trimmed.isEmpty() && pendingAttachments.isEmpty()) return
        if (controller.sendMessage(trimmed, pendingAttachments)) {
            controller.clearDraft()
            callbacks.onTextChanged?.invoke("")
            keyboardController?.hide()
            focusManager.clearFocus()
            notifyKeyboardHeight(0f)
        }
    }

    fun stopActiveRun() {
        val externalStop = callbacks.onStopGeneration
        if (externalStop != null) externalStop() else controller.dispatch(ChatIntent.StopGeneration)
    }

    fun pickDirectly() {
        val request = attachmentRequest ?: return
        scope.launch {
            isPickingAttachment = true
            try {
                val picked = request()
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

    val bottomPadding = if (localKeyboardVisible) {
        AGENT_KEYBOARD_CLEARANCE
    } else {
        (config.composerBottomInsetDp.coerceIn(0f, 48f) + AGENT_BOTTOM_GAP.value).dp
    }
    val glassEnabled = config.enableLiquidGlass && isChatLiquidGlassSupported()
    val cardSurface = when {
        glassEnabled -> Color.Transparent
        inputEnabled -> Color(theme.composerColor)
        else -> Color(theme.chipBackgroundColor)
    }
    val inputFontSize = maxOf(15f, theme.fontSize).sp
    val capsuleInteraction = remember { MutableInteractionSource() }
    val inputInteraction = remember { MutableInteractionSource() }
    val focusInput: () -> Unit = {
        focusRequester.requestFocus()
        keyboardController?.show()
    }
    val placeholderText = resolveAgentComposerPlaceholder(
        isSending = isSubmitting,
        config = config,
        strings = strings,
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { coordinates ->
                callbacks.onComposerTopChanged?.invoke(coordinates.boundsInRoot().top)
            }
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
    ) {
        if (sessionError != null) {
            if (slots.errorBannerContent != null) {
                slots.errorBannerContent.invoke(sessionError.message)
            } else {
                Text(
                    text = "${strings.failed}: ${sessionError.message}",
                    color = Color(theme.errorColor),
                    fontSize = theme.smallFontSize.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { controller.dispatch(ChatIntent.ClearError) }
                        .padding(bottom = 8.dp),
                )
            }
        }
        slots.composerHeaderContent?.invoke()
        if (slots.composerHeaderContent != null) {
            Spacer(Modifier.height(8.dp))
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (glassEnabled) Modifier else Modifier.shadow(if (inputEnabled) 6.dp else 2.dp, AGENT_CARD_SHAPE))
                .clip(AGENT_CARD_SHAPE)
                .background(cardSurface, AGENT_CARD_SHAPE)
                .then(if (glassEnabled) Modifier else Modifier.border(1.dp, Color(theme.borderColor), AGENT_CARD_SHAPE))
                .chatLiquidGlass(style = LiquidGlassStyle.REGULAR, interactive = false, enable = glassEnabled)
                .clickable(
                    interactionSource = capsuleInteraction,
                    indication = null,
                    enabled = inputEnabled,
                    onClick = focusInput,
                ),
        ) {
            slots.composerAboveContent?.invoke()
            if (slots.pendingAttachmentsContent != null) {
                slots.pendingAttachmentsContent.invoke(pendingAttachments) { attachmentId ->
                    if (inputEnabled) {
                        controller.setDraftAttachments(pendingAttachments.filterNot { it.id == attachmentId })
                    }
                }
            } else if (pendingAttachments.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                ChatComposerAttachmentPreviewStrip(
                    attachments = pendingAttachments,
                    theme = theme,
                    strings = strings,
                    onRemove = { attachmentId ->
                        if (inputEnabled) {
                            controller.setDraftAttachments(pendingAttachments.filterNot { it.id == attachmentId })
                        }
                    },
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 42.dp, max = 104.dp)
                    .clickable(
                        interactionSource = inputInteraction,
                        indication = null,
                        enabled = inputEnabled,
                        onClick = focusInput,
                    )
                    .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
                contentAlignment = Alignment.TopStart,
            ) {
                BasicTextField(
                    value = input,
                    onValueChange = { value ->
                        if (!inputEnabled) return@BasicTextField
                        val safe = config.maxTextLength?.let { value.take(it) } ?: value
                        controller.setDraft(safe)
                        callbacks.onTextChanged?.invoke(safe)
                    },
                    enabled = inputEnabled,
                    readOnly = !inputEnabled,
                    maxLines = config.maxLines.coerceAtLeast(3),
                    textStyle = TextStyle(
                        color = Color(if (inputEnabled) theme.incomingTextColor else theme.placeholderColor),
                        fontSize = inputFontSize,
                    ),
                    cursorBrush = SolidColor(if (inputEnabled) Color(theme.accentColor) else Color.Transparent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { submitDraft() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .keyboardHeightChange { notifyKeyboardHeight(it.height) },
                    decorationBox = { innerTextField ->
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopStart) {
                            if (input.isEmpty()) {
                                Text(
                                    text = placeholderText,
                                    color = Color(theme.placeholderColor),
                                    fontSize = inputFontSize,
                                    maxLines = 2,
                                )
                            }
                            innerTextField()
                        }
                    },
                )
            }
            AgentComposerToolbar(
                hasAttachments = hasAttachments,
                inputEnabled = inputEnabled,
                isPickingAttachment = isPickingAttachment,
                canSend = canSend,
                isGenerating = isGenerating,
                isSending = isSubmitting,
                theme = theme,
                strings = strings,
                slots = slots,
                glassEnabled = glassEnabled,
                onPickClick = {
                    if (inputEnabled && !isPickingAttachment) {
                        keyboardController?.hide()
                        focusManager.clearFocus()
                        notifyKeyboardHeight(0f)
                        if (commandPick != null) showAttachmentSheet = true else pickDirectly()
                    }
                },
                onSend = ::submitDraft,
                onStop = ::stopActiveRun,
            )
        }
        if (commandPick != null) {
            if (slots.attachmentSheetContent != null) {
                slots.attachmentSheetContent.invoke(
                    showAttachmentSheet,
                    commandTiles,
                    { tile ->
                        showAttachmentSheet = false
                        pickFromCommand(tile)
                    },
                    { showAttachmentSheet = false },
                )
            } else {
                ChatAttachmentCommandSheet(
                    visible = showAttachmentSheet,
                    tiles = commandTiles,
                    theme = theme,
                    strings = strings,
                    onDismiss = { showAttachmentSheet = false },
                    onPickTile = { tile -> pickFromCommand(tile) },
                )
            }
        }
    }
}

internal fun resolveAgentComposerPlaceholder(
    isSending: Boolean,
    config: ChatScreenConfig,
    strings: ChatStrings,
): String = when {
    isSending -> config.composerPlaceholderWhenSending ?: strings.sending
    config.isExternalGenerating -> config.composerPlaceholderWhenGenerating ?: strings.inputPlaceholder
    else -> strings.inputPlaceholder
}
