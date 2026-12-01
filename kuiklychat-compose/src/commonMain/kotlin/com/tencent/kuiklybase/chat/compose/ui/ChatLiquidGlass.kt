package com.tencent.kuiklybase.chat.compose.ui

import com.tencent.kuikly.compose.foundation.LiquidGlassStyle
import com.tencent.kuikly.compose.foundation.liquidGlass
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.core.utils.PlatformUtils

/**
 * Returns true when the current runtime supports Kuikly native liquid glass (iOS 26+ with Kuikly 2.5+).
 */
public fun isChatLiquidGlassSupported(): Boolean = PlatformUtils.isLiquidGlassSupported()

/**
 * Applies Kuikly's native iOS liquid glass effect when [enable] is true and the runtime supports it.
 *
 * Callers must avoid nesting [chatLiquidGlass] and should use a transparent background fill when
 * glass is active so the native system visual effect renders cleanly. On non-iOS platforms and
 * older iOS versions, this modifier is a no-op and the caller's normal surface is preserved.
 */
public fun Modifier.chatLiquidGlass(
    style: LiquidGlassStyle = LiquidGlassStyle.REGULAR,
    tintColor: Color? = null,
    interactive: Boolean = true,
    enable: Boolean = false,
): Modifier = if (!enable || !PlatformUtils.isLiquidGlassSupported()) {
    this
} else {
    liquidGlass(
        style = style,
        tintColor = tintColor,
        interactive = interactive,
        enable = true,
    )
}
