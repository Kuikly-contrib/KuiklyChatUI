package com.tencent.kuiklybase.chat.session.controller

import com.tencent.kuiklybase.chat.composer.composerSessionBottomInset

internal fun ChatControllerSessionView.sessionBottomInset(): Float =
    composerSessionBottomInset(keyboardHeight, sessionAttr().composerBottomInset, inputHeightDelta)

internal fun ChatControllerSessionView.updateKeyboardLift(height: Float, delta: Float) {
    inputHeightDelta = delta
    keyboardHeight = height
}
