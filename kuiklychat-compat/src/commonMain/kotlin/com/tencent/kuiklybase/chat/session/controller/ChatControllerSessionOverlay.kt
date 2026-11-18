package com.tencent.kuiklybase.chat.session.controller

import com.tencent.kuikly.core.base.Color
import com.tencent.kuikly.core.base.ViewContainer
import com.tencent.kuikly.core.views.Text
import com.tencent.kuikly.core.views.View

internal fun ChatControllerSessionView.centeredOverlay(
    container: ViewContainer<*, *>,
    label: String,
) {
    val theme = sessionAttr().theme
    container.View {
        attr {
            positionAbsolute()
            top(0f)
            left(0f)
            right(0f)
            bottom(0f)
            allCenter()
        }
        Text {
            attr {
                text(label)
                fontSize(theme.fontSize)
                color(Color(theme.placeholderColor))
            }
        }
    }
}
