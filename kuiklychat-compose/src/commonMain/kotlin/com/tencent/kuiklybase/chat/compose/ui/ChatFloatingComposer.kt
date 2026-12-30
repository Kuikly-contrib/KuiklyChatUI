package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.tencent.kuikly.compose.extension.keyboardHeightChange
import com.tencent.kuikly.compose.extension.setProp
import com.tencent.kuikly.compose.foundation.Canvas
import com.tencent.kuikly.compose.foundation.LiquidGlassStyle
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.clickable
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.Row
import com.tencent.kuikly.compose.foundation.layout.Spacer
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.height
import com.tencent.kuikly.compose.foundation.layout.heightIn
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.layout.size
import com.tencent.kuikly.compose.foundation.shape.CircleShape
import com.tencent.kuikly.compose.foundation.shape.RoundedCornerShape
import com.tencent.kuikly.compose.foundation.text.BasicTextField
import com.tencent.kuikly.compose.foundation.text.KeyboardActions
import com.tencent.kuikly.compose.foundation.text.KeyboardOptions
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.draw.clip
import com.tencent.kuikly.compose.ui.focus.FocusRequester
import com.tencent.kuikly.compose.ui.focus.focusRequester
import com.tencent.kuikly.compose.ui.geometry.Offset
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.graphics.SolidColor
import com.tencent.kuikly.compose.ui.graphics.StrokeCap
import com.tencent.kuikly.compose.ui.platform.LocalFocusManager
import com.tencent.kuikly.compose.ui.platform.LocalSoftwareKeyboardController
import com.tencent.kuikly.compose.ui.semantics.contentDescription
import com.tencent.kuikly.compose.ui.semantics.semantics
import com.tencent.kuikly.compose.ui.text.TextStyle
import com.tencent.kuikly.compose.ui.text.input.ImeAction
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import com.tencent.kuikly.core.base.BoxShadow
import com.tencent.kuiklybase.chat.compose.core.ChatController
import com.tencent.kuiklybase.chat.compose.core.ChatIntent
import com.tencent.kuiklybase.chat.compose.core.ChatStrings
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.chat.compose.core.MessagePart
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private val FLOATING_ACTION_SIZE = 44.dp
private val FLOATING_VERTICAL_PADDING = 8.dp
private val FLOATING_BOTTOM_GAP = 4.dp
private val FLOATING_KEYBOARD_CLEARANCE = 10.dp

/**
 * Single-row floating capsule composer for Compose [ChatScreen]:
 * `+` attachment trigger, vertically centered growing input, circular `↑` / stop action,
 * and soft floating shadow.
 */
@Composable
internal fun ChatFloatingComposer(
    controller: ChatController,
    theme: ChatTheme,
    strings: ChatStrings,
    config: ChatScreenConfig,
    slots: ChatSlots,
    callbacks: ChatCallbacks,
    keyboardVisible: Boolean,
    onKeyboardHeightChange: (Float) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val focusRequester = remember(controller) { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(controller, config.autofocus) {
        if (config.autofocus) focusRequester.requestFocus()
    }

    var isPickingAttachment by remember(controller) { mutableStateOf(false) }
    var showAttachmentSheet by remember(controller) { mutableStateOf(false) }
    val state = controller.collectChatState()
    val input = state.draftText
    val pendingAttachments = state.draftAttachments
    val isSending = state.isSending
    val canSend = (input.isNotBlank() || pendingAttachments.isNotEmpty()) && !isSending
    val sessionError = state.error

    val attachmentRequest = callbacks.onAttachmentRequest
    val commandPick = callbacks.pickAttachmentsFromCommand
    val commandTiles = callbacks.attachmentCommandTiles.ifEmpty {
        ChatAttachmentCommandTile.entries.toList()
    }
    val hasAttachments = commandPick != null || attachmentRequest != null

    fun submitOrStop() {
        if (isSending) {
            controller.dispatch(ChatIntent.StopGeneration)
            return
        }
        val trimmed = input.trim()
        if (trimmed.isEmpty() && pendingAttachments.isEmpty()) return
        if (controller.sendMessage(trimmed, pendingAttachments)) {
            controller.clearDraft()
            callbacks.onTextChanged?.invoke("")
            keyboardController?.hide()
            focusManager.clearFocus()
            onKeyboardHeightChange(0f)
        }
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

    val bottomPadding = if (keyboardVisible) {
        FLOATING_KEYBOARD_CLEARANCE
    } else {
        (config.composerBottomInsetDp.coerceIn(0f, 48f) + FLOATING_BOTTOM_GAP.value).dp
    }
    val shadowValue = remember {
        BoxShadow(0f, 3f, 12f, com.tencent.kuikly.core.base.Color(0x18000000)).toString()
    }
    val cardShape = RoundedCornerShape(16.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = bottomPadding),
    ) {
        if (sessionError != null) {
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
        slots.composerHeaderContent?.invoke()
        if (slots.composerHeaderContent != null) {
            Spacer(Modifier.height(8.dp))
        }
        val glassEnabled = config.enableLiquidGlass && isChatLiquidGlassSupported()
        val cardSurface = if (glassEnabled) Color.Transparent else Color(theme.composerColor)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (glassEnabled) Modifier else Modifier.setProp("boxShadow", shadowValue))
                .clip(cardShape)
                .background(cardSurface, cardShape)
                .chatLiquidGlass(
                    style = LiquidGlassStyle.REGULAR,
                    interactive = false,
                    enable = glassEnabled,
                ),
        ) {
            if (slots.pendingAttachmentsContent != null) {
                slots.pendingAttachmentsContent.invoke(pendingAttachments) { attachmentId ->
                    controller.setDraftAttachments(pendingAttachments.filterNot { it.id == attachmentId })
                }
            } else if (pendingAttachments.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                ChatComposerAttachmentPreviewStrip(
                    attachments = pendingAttachments,
                    theme = theme,
                    strings = strings,
                    onRemove = { attachmentId ->
                        controller.setDraftAttachments(pendingAttachments.filterNot { it.id == attachmentId })
                    },
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = FLOATING_VERTICAL_PADDING),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (hasAttachments) {
                    Box(
                        modifier = Modifier
                            .size(FLOATING_ACTION_SIZE)
                            .clip(CircleShape)
                            .clickable(enabled = !isSending && !isPickingAttachment) {
                                keyboardController?.hide()
                                focusManager.clearFocus()
                                onKeyboardHeightChange(0f)
                                if (commandPick != null) {
                                    showAttachmentSheet = true
                                } else {
                                    pickDirectly()
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "+",
                            fontSize = 24.sp,
                            color = Color(theme.incomingTextColor),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = FLOATING_ACTION_SIZE, max = 72.dp)
                        .padding(horizontal = 8.dp)
                        .clickable {
                            focusRequester.requestFocus()
                            keyboardController?.show()
                        },
                    contentAlignment = Alignment.CenterStart,
                ) {
                    BasicTextField(
                        value = input,
                        onValueChange = { value ->
                            val safe = config.maxTextLength?.let { value.take(it) } ?: value
                            controller.setDraft(safe)
                            callbacks.onTextChanged?.invoke(safe)
                        },
                        maxLines = 3,
                        textStyle = TextStyle(
                            color = Color(theme.incomingTextColor),
                            fontSize = theme.fontSize.sp,
                        ),
                        cursorBrush = SolidColor(Color(theme.accentColor)),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { submitOrStop() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .keyboardHeightChange { onKeyboardHeightChange(it.height) },
                        decorationBox = { innerTextField ->
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (input.isEmpty()) {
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
                val buttonColor = Color(
                    if (isSending || canSend) theme.accentColor else theme.borderColor,
                )
                Box(
                    modifier = Modifier
                        .size(FLOATING_ACTION_SIZE)
                        .clip(CircleShape)
                        .background(buttonColor)
                        .clickable(enabled = isSending || canSend) { submitOrStop() }
                        .semantics { contentDescription = if (isSending) strings.stop else strings.send },
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSending) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(Color.White, RoundedCornerShape(2.dp)),
                        )
                    } else {
                        val arrowColor = if (canSend) Color.White else Color(theme.placeholderColor)
                        FloatingArrowUpMark(color = arrowColor)
                    }
                }
            }
        }
        if (commandPick != null) {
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

@Composable
private fun FloatingArrowUpMark(color: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val scale = minOf(size.width, size.height) / 24f
        val stroke = 2f * scale
        drawLine(
            color = color,
            start = Offset(5f * scale, 12f * scale),
            end = Offset(12f * scale, 5f * scale),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(12f * scale, 5f * scale),
            end = Offset(19f * scale, 12f * scale),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(12f * scale, 19f * scale),
            end = Offset(12f * scale, 5f * scale),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}
