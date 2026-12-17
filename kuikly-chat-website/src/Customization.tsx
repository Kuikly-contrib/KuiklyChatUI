import CodeSample from './CodeSample'
import { docs } from './siteLinks'

const ticketCode = `import androidx.compose.runtime.Composable
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.shape.RoundedCornerShape
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.draw.clip
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuiklybase.chat.compose.core.ChatController
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatUser
import com.tencent.kuiklybase.chat.compose.core.MessagePart
import com.tencent.kuiklybase.chat.compose.ui.ChatDefaultMessageBuilders
import com.tencent.kuiklybase.chat.compose.ui.ChatMessageSlots
import com.tencent.kuiklybase.chat.compose.ui.ChatScreen
import com.tencent.kuiklybase.chat.compose.ui.ChatSlots
import com.tencent.kuiklybase.chat.compose.ui.MessageRendererRegistry

// 宿主收到工单数据时调用；同一工单消息使用稳定的消息 ID。
fun showTicket(controller: ChatController, messageId: String, title: String, status: String) {
    controller.upsertExternalMessage(
        ChatMessage(
            id = messageId,
            author = ChatUser(id = "support", name = "客服"),
            parts = listOf(MessagePart.Custom("ticket", mapOf("title" to title, "status" to status))),
        ),
    )
}

@Composable
fun SupportChat(controller: ChatController) {
    val builders = ChatDefaultMessageBuilders.standard().copy(
        customMessageBuilder = { _, part, _, modifier ->
            if (part.type == "ticket") {
                Column(
                    modifier.clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFEAF1FF))
                        .padding(12.dp),
                ) {
                    Text(part.payload["title"].orEmpty())
                    Text(part.payload["status"].orEmpty(), color = Color(0xFF2254D8))
                }
            } else {
                Text("暂不支持该消息类型", modifier = modifier)
            }
        },
    )
    ChatScreen(
        controller = controller,
        slots = ChatSlots(message = ChatMessageSlots(builders = builders)),
        // 让 Custom 消息走 Builder，避免整条消息的默认 renderer 抢先处理。
        rendererRegistry = MessageRendererRegistry.Empty,
    )
}`

export default function Customization() {
  return <>
    <div className="section-heading">
      <h2>给对话加一张业务卡片</h2>
      <p>以客服工单为例：宿主把工单映射成 <code>MessagePart.Custom</code>，用 <code>ChatMessageBuilders</code> 渲染卡片，继续复用消息列表和输入框。</p>
    </div>
    <div className="ticket-workbench">
      <figure className="ticket-example">
        <figcaption>客服对话 · 工单卡片效果示意</figcaption>
        <div className="ticket-messages">
          <p className="ticket-outgoing">能帮我看看发票申请进度吗？</p>
          <p className="ticket-incoming">已经找到你的申请：</p>
          <div className="ticket-card"><strong>发票申请 #2048</strong><span>处理中</span></div>
        </div>
        <p className="ticket-caption">消息类型为 <code>ticket</code>，业务字段 <code>title</code> 和 <code>status</code> 由宿主提供。</p>
      </figure>
      <CodeSample filename="SupportChat.kt" code={ticketCode}/>
    </div>
    <p className="customize-note">用快速接入中的 Controller 渲染 <code>SupportChat(controller)</code>；收到工单后调用 <code>showTicket(controller, "ticket-2048", "发票申请 #2048", "处理中")</code>。<a href={docs.builders}>查看消息渲染 API</a></p>
  </>
}
