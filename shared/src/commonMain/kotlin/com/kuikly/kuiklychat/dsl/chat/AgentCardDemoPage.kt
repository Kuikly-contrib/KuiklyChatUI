package com.kuikly.kuiklychat.dsl.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.kuikly.kuiklychat.base.BridgeModule
import com.kuikly.kuiklychat.module.KRSseModule
import com.tencent.kuikly.compose.ComposeContainer
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.border
import com.tencent.kuikly.compose.foundation.clickable
import com.tencent.kuikly.compose.foundation.layout.Arrangement
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.Row
import com.tencent.kuikly.compose.foundation.layout.RowScope
import com.tencent.kuikly.compose.foundation.layout.Spacer
import com.tencent.kuikly.compose.foundation.layout.fillMaxSize
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.height
import com.tencent.kuikly.compose.foundation.layout.heightIn
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.layout.width
import com.tencent.kuikly.compose.foundation.shape.RoundedCornerShape
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.setContent
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.draw.clip
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.platform.LocalConfiguration
import com.tencent.kuikly.compose.ui.text.font.FontWeight
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import com.tencent.kuikly.core.annotations.Page
import com.tencent.kuikly.core.module.Module
import com.tencent.kuikly.core.nvi.serialization.json.JSONArray
import com.tencent.kuikly.core.nvi.serialization.json.JSONObject
import com.tencent.kuiklybase.chat.compose.core.ChatController
import com.tencent.kuiklybase.chat.compose.core.ChatConversationDirectory
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatMessageSender
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.chat.compose.core.ChatUser
import com.tencent.kuiklybase.chat.compose.core.MessagePart
import com.tencent.kuiklybase.chat.compose.core.chatByteCacheExternalModules
import com.tencent.kuiklybase.chat.compose.core.showConversation
import com.tencent.kuiklybase.chat.compose.ui.ChatComposerStyle
import com.tencent.kuiklybase.chat.compose.ui.ChatDefaultMessageBuilders
import com.tencent.kuiklybase.chat.compose.ui.ChatMessageLayoutStyle
import com.tencent.kuiklybase.chat.compose.ui.ChatMessageSlots
import com.tencent.kuiklybase.chat.compose.ui.ChatScreen
import com.tencent.kuiklybase.chat.compose.ui.ChatScreenConfig
import com.tencent.kuiklybase.chat.compose.ui.ChatSlots
import com.tencent.kuiklybase.chat.compose.ui.collectChatState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

/** Compose DSL demo: protocol updates become A2UI card parts and render incrementally. */
@Page("agent_card_demo", supportInLocal = true)
internal class AgentCardDemoPage : ComposeContainer() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var kimiApiKey: String = ""
    private var kimiModel: String = "kimi-k2.6"

    /** Debug: when set, every reply replays this text/JSONL instead of calling Kimi. */
    private var replayJsonl: String = ""

    /** Action JSON waiting to be sent as the next Kimi prompt (set by a card tap). */
    private var pendingActionPrompt: String? = null

    private val controller = ChatController(
        currentUser = ChatUser(id = "me", name = "我"),
        scope = scope,
        sender = ChatMessageSender { message ->
            val prompt = pendingActionPrompt ?: message.text
            pendingActionPrompt = null
            if (replayJsonl.isNotEmpty()) {
                replayA2uiEvents(message, replayJsonl)
            } else {
                agentCardDemoEvents(
                    message = message,
                    apiKey = kimiApiKey,
                    model = kimiModel,
                    prompt = prompt,
                    history = kimiHistory(currentMessages(), message.id),
                )
            }
        },
    )

    private var conversationDirectory: ChatConversationDirectory? = null

    private fun currentMessages(): List<ChatMessage> = controller.state.messages

    private val cardActions = AgentCardDemoActions(controller) { label, prompt ->
        pendingActionPrompt = prompt
        controller.sendText(label).also { sent -> if (!sent) pendingActionPrompt = null }
    }

    override fun createExternalModules(): Map<String, Module> =
        super.createExternalModules().orEmpty() +
            chatByteCacheExternalModules() +
            (BridgeModule.MODULE_NAME to BridgeModule()) +
            (KRSseModule.MODULE_NAME to KRSseModule())

    override fun willInit() {
        super.willInit()
        kimiApiKey = pageData.params.optString("kimiApiKey")
        kimiModel = pageData.params.optString("kimiModel").ifEmpty { "kimi-k2.6" }
        replayJsonl = pageData.params.optString("replayJsonl")

        setContent {
            AgentCardDemoContent(
                controller = controller,
                actions = cardActions,
                onPersist = { conversationDirectory?.remember(currentMessages()) },
            )
        }
    }

    override fun created() {
        super.created()
        val directory = ChatConversationDirectory(
            store = demoChatConversationStore(key = "a2ui_demo_conversations"),
        )
        conversationDirectory = directory
        directory.reload()
        val restored = directory.messagesFor(directory.activeConversationId)
        if (restored.isNotEmpty()) {
            controller.showConversation(restored)
        }
    }

    override fun pageDidDisappear() {
        super.pageDidDisappear()
        cardActions.flushStates()
        conversationDirectory?.remember(currentMessages())
    }

    override fun pageWillDestroy() {
        cardActions.flushStates()
        conversationDirectory?.remember(currentMessages())
        controller.dispose()
        scope.cancel()
        super.pageWillDestroy()
    }
}

@Composable
private fun AgentCardDemoContent(
    controller: ChatController,
    actions: AgentCardDemoActions,
    onPersist: () -> Unit,
) {
    val chatState = controller.collectChatState()
    var wasSending by remember { mutableStateOf(false) }
    LaunchedEffect(chatState.isSending) {
        if (wasSending && !chatState.isSending) {
            actions.flushStates()
            onPersist()
        }
        wasSending = chatState.isSending
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(AGENT_CARD_DEMO_THEME.backgroundColor)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(AGENT_CARD_DEMO_THEME.composerColor))
                .padding(top = LocalConfiguration.current.statusBarHeight.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(Modifier.width(4.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "A2UI Demo",
                        color = Color(AGENT_CARD_DEMO_THEME.incomingTextColor),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Compose DSL · Agent Card",
                        color = Color(AGENT_CARD_DEMO_THEME.inkSoftColor),
                        fontSize = 11.sp,
                    )
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(Color(AGENT_CARD_DEMO_THEME.borderColor)),
            )
        }
        ChatScreen(
            controller = controller,
            modifier = Modifier.weight(1f),
            theme = AGENT_CARD_DEMO_THEME,
            config = ChatScreenConfig(
                composerStyle = ChatComposerStyle.AGENT_CARD,
                messageLayoutStyle = ChatMessageLayoutStyle.AGENT_ASSISTANT,
                showDateSeparators = true,
                showTime = true,
            ),
            slots = ChatSlots(
                message = ChatMessageSlots(
                    builders = ChatDefaultMessageBuilders.standard().copy(
                        customMessageBuilder = { message, part, _, modifier ->
                            if (part.type == A2UI_PART_TYPE) {
                                A2uiComposeCard(
                                    message = message,
                                    part = part,
                                    actions = actions,
                                    modifier = modifier,
                                )
                            }
                        },
                    ),
                ),
            ),
            conversationKey = "agent-card-demo",
        )
    }
}

private data class A2uiSurfaceModel(
    val components: Map<String, JSONObject>,
    val dataModel: JSONObject,
)

@Composable
private fun A2uiComposeCard(
    message: ChatMessage,
    part: MessagePart.Custom,
    actions: AgentCardDemoActions,
    modifier: Modifier = Modifier,
) {
    val rawJsonl = part.payload[A2UI_JSONL_KEY].orEmpty()
    val savedState = part.payload[A2UI_STATE_KEY].orEmpty()
    val surfaceId = a2uiSurfaceOf(part)
    val effectiveJsonl = remember(rawJsonl, savedState) { a2uiReplayJsonl(rawJsonl, savedState) }
    val surface = remember(effectiveJsonl) { parseA2uiSurface(effectiveJsonl) }
    val shape = RoundedCornerShape(12.dp)

    if (surface.components.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .clip(shape)
                .background(Color(0xFFFFFFFF))
                .border(1.dp, Color(0xFFDCE5E2), shape)
                .padding(14.dp),
        ) {
            Text(
                text = "Agent Card ($surfaceId)",
                color = Color(AGENT_CARD_DEMO_THEME.incomingTextColor),
                fontSize = 14.sp,
            )
        }
        return
    }

    val rootId = if (surface.components.containsKey("root")) "root" else surface.components.keys.first()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color(0xFFFFFFFF))
            .border(1.dp, Color(0xFFDCE5E2), shape)
            .padding(14.dp),
    ) {
        A2uiNode(
            componentId = rootId,
            surface = surface,
            scopeItem = null,
            messageId = message.id,
            surfaceId = surfaceId,
            actions = actions,
        )
    }
}

@Composable
private fun A2uiNode(
    componentId: String,
    surface: A2uiSurfaceModel,
    scopeItem: JSONObject?,
    messageId: String,
    surfaceId: String,
    actions: AgentCardDemoActions,
    modifier: Modifier = Modifier,
) {
    val comp = surface.components[componentId] ?: return
    when (comp.optString("component")) {
        "Card" -> {
            val childId = comp.optString("child")
            if (childId.isNotEmpty()) {
                A2uiNode(childId, surface, scopeItem, messageId, surfaceId, actions, modifier)
            }
        }
        "Column", "List" -> {
            Column(
                modifier = modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                A2uiChildren(comp.opt("children"), surface, scopeItem, messageId, surfaceId, actions)
            }
        }
        "Row" -> {
            Row(
                modifier = modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                A2uiChildren(comp.opt("children"), surface, scopeItem, messageId, surfaceId, actions, rowScope = this)
            }
        }
        "Divider" -> {
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(Color(0xFFE2E8F0)),
            )
        }
        "Text" -> {
            val text = resolveA2uiString(comp.opt("text"), surface.dataModel, scopeItem)
            if (text.isNotEmpty()) {
                val variant = comp.optString("variant")
                val (fontSize, fontWeight, color) = when (variant) {
                    "h1" -> Triple(20.sp, FontWeight.Bold, Color(AGENT_CARD_DEMO_THEME.incomingTextColor))
                    "h2" -> Triple(18.sp, FontWeight.Bold, Color(AGENT_CARD_DEMO_THEME.incomingTextColor))
                    "h3" -> Triple(16.sp, FontWeight.SemiBold, Color(AGENT_CARD_DEMO_THEME.incomingTextColor))
                    "h4", "h5" -> Triple(15.sp, FontWeight.SemiBold, Color(AGENT_CARD_DEMO_THEME.incomingTextColor))
                    "caption" -> Triple(12.sp, FontWeight.Normal, Color(0xFF64748B))
                    else -> Triple(14.sp, FontWeight.Normal, Color(AGENT_CARD_DEMO_THEME.incomingTextColor))
                }
                Text(
                    text = text,
                    color = color,
                    fontSize = fontSize,
                    fontWeight = fontWeight,
                    modifier = modifier,
                )
            }
        }
        "Button" -> {
            val childId = comp.optString("child")
            val childText = surface.components[childId]?.let {
                resolveA2uiString(it.opt("text"), surface.dataModel, scopeItem)
            }.orEmpty()
            val actionObj = comp.optJSONObject("action")
            val contextLabel = actionObj?.optJSONObject("event")?.optJSONObject("context")?.optString("label").orEmpty()
            val label = childText.ifEmpty { comp.optString("label") }.ifEmpty { contextLabel }.ifEmpty { "操作" }
            val variant = comp.optString("variant")
            val isPrimary = variant == "primary"
            val chipShape = RoundedCornerShape(8.dp)
            Box(
                modifier = modifier
                    .clip(chipShape)
                    .background(Color(if (isPrimary) 0xFF176B5B else 0xFFE8F1EE))
                    .then(
                        if (variant == "borderless") Modifier
                        else Modifier.border(1.dp, Color(0xFF176B5B), chipShape)
                    )
                    .clickable {
                        if (actionObj != null) {
                            val resolved = resolveA2uiJson(actionObj, surface.dataModel, scopeItem)
                            actions.handle(messageId, surfaceId, resolved.toString())
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
            ) {
                Text(
                    text = label,
                    color = Color(if (isPrimary) 0xFFFFFFFF else 0xFF176B5B),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
        "Tabs" -> {
            val tabs = comp.optJSONArray("tabs") ?: return
            if (tabs.length() == 0) return
            var selectedIndex by remember(componentId, tabs.length()) { mutableIntStateOf(0) }
            Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (i in 0 until tabs.length()) {
                        val tab = tabs.optJSONObject(i) ?: continue
                        val title = tab.optString("title").ifEmpty { "Tab ${i + 1}" }
                        val selected = i == selectedIndex
                        val tabShape = RoundedCornerShape(8.dp)
                        Box(
                            modifier = Modifier
                                .clip(tabShape)
                                .background(Color(if (selected) 0xFF176B5B else 0xFFF1F5F9))
                                .clickable { selectedIndex = i }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = title,
                                color = Color(if (selected) 0xFFFFFFFF else 0xFF334155),
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                    }
                }
                val activeTab = tabs.optJSONObject(selectedIndex)
                val activeChild = activeTab?.optString("child").orEmpty()
                if (activeChild.isNotEmpty()) {
                    A2uiNode(activeChild, surface, scopeItem, messageId, surfaceId, actions)
                }
            }
        }
        "Modal" -> {
            var expanded by remember(componentId) { mutableStateOf(false) }
            val triggerId = comp.optString("trigger")
            val contentId = comp.optString("content")
            val triggerLabel = surface.components[triggerId]?.let { triggerComp ->
                val childId = triggerComp.optString("child")
                surface.components[childId]?.let {
                    resolveA2uiString(it.opt("text"), surface.dataModel, scopeItem)
                } ?: triggerComp.optString("label")
            }.orEmpty().ifEmpty { "查看详情" }
            Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val chipShape = RoundedCornerShape(8.dp)
                Box(
                    modifier = Modifier
                        .clip(chipShape)
                        .background(Color(0xFFF1F5F9))
                        .clickable { expanded = !expanded }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = if (expanded) "$triggerLabel ▲" else "$triggerLabel ▼",
                        color = Color(0xFF176B5B),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
                if (expanded && contentId.isNotEmpty()) {
                    A2uiNode(contentId, surface, scopeItem, messageId, surfaceId, actions)
                }
            }
        }
        "CheckBox", "ChoicePicker", "Slider", "TextField", "DateTimeInput" -> {
            val label = comp.optString("label")
            val value = resolveA2uiString(comp.opt("value"), surface.dataModel, scopeItem)
            val display = listOf(label, value).filter { it.isNotEmpty() }.joinToString("：")
            if (display.isNotEmpty()) {
                Text(
                    text = display,
                    color = Color(AGENT_CARD_DEMO_THEME.incomingTextColor),
                    fontSize = 13.sp,
                    modifier = modifier,
                )
            }
        }
    }
}

@Composable
private fun A2uiChildren(
    children: Any?,
    surface: A2uiSurfaceModel,
    scopeItem: JSONObject?,
    messageId: String,
    surfaceId: String,
    actions: AgentCardDemoActions,
    rowScope: RowScope? = null,
) {
    when (children) {
        is JSONArray -> {
            for (i in 0 until children.length()) {
                val childId = children.optString(i).orEmpty()
                if (childId.isEmpty()) continue
                val childComp = surface.components[childId]
                val hasFlex = rowScope != null && childComp?.optJSONObject("styles")?.optDouble("flex", 0.0)?.let { it > 0.0 } == true
                val childMod = if (hasFlex && rowScope != null) with(rowScope) { Modifier.weight(1f) } else Modifier
                A2uiNode(childId, surface, scopeItem, messageId, surfaceId, actions, childMod)
            }
        }
        is JSONObject -> {
            val templateId = children.optString("componentId")
            val path = children.optString("path")
            if (templateId.isNotEmpty() && path.isNotEmpty()) {
                val array = resolveA2uiPath(path, surface.dataModel, scopeItem) as? JSONArray ?: return
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    A2uiNode(templateId, surface, item, messageId, surfaceId, actions)
                }
            }
        }
    }
}

private fun parseA2uiSurface(jsonl: String): A2uiSurfaceModel {
    val components = linkedMapOf<String, JSONObject>()
    jsonl.lineSequence().forEach { rawLine ->
        val line = rawLine.trim()
        if (line.isEmpty()) return@forEach
        val obj = runCatching { JSONObject(line) }.getOrNull() ?: return@forEach
        val update = obj.optJSONObject("updateComponents") ?: return@forEach
        val list = update.optJSONArray("components") ?: return@forEach
        for (i in 0 until list.length()) {
            val comp = list.optJSONObject(i) ?: continue
            val id = comp.optString("id")
            if (id.isNotEmpty()) components[id] = comp
        }
    }
    return A2uiSurfaceModel(components = components, dataModel = foldA2uiDataModel(jsonl))
}

private fun resolveA2uiPath(path: String, dataModel: JSONObject, scopeItem: JSONObject?): Any? {
    val clean = path.trim('/')
    if (clean.isEmpty()) return if (path.startsWith("/")) dataModel else scopeItem ?: dataModel
    val segments = clean.split('/').filter { it.isNotEmpty() }
    val root: Any? = if (!path.startsWith("/") && scopeItem != null) scopeItem else dataModel
    var node: Any? = root
    for (segment in segments) {
        node = when (node) {
            is JSONObject -> node.opt(segment)
            is JSONArray -> segment.toIntOrNull()?.let { node.opt(it) }
            else -> return null
        }
    }
    return node
}

private fun resolveA2uiString(raw: Any?, dataModel: JSONObject, scopeItem: JSONObject?): String {
    if (raw == null) return ""
    if (raw is JSONObject && raw.has("path")) {
        val resolved = resolveA2uiPath(raw.optString("path"), dataModel, scopeItem) ?: return ""
        return when (resolved) {
            is JSONArray -> (0 until resolved.length()).mapNotNull { resolved.opt(it)?.toString() }.joinToString("、")
            else -> resolved.toString()
        }
    }
    return raw.toString()
}

private fun resolveA2uiJson(source: JSONObject, dataModel: JSONObject, scopeItem: JSONObject?): JSONObject {
    val result = JSONObject()
    val keys = source.keys()
    while (keys.hasNext()) {
        val key = keys.next()
        val value = source.opt(key)
        result.put(
            key,
            when {
                value is JSONObject && value.has("path") ->
                    resolveA2uiPath(value.optString("path"), dataModel, scopeItem) ?: value
                value is JSONObject -> resolveA2uiJson(value, dataModel, scopeItem)
                else -> value
            },
        )
    }
    return result
}

private val AGENT_CARD_DEMO_THEME: ChatTheme = ChatTheme.Default.copy(
    backgroundColor = 0xFFF4F7F6,
    outgoingBubbleColor = 0xFF176B5B,
    incomingTextColor = 0xFF24313A,
    accentColor = 0xFF176B5B,
    systemBackgroundColor = 0xFFE8F1EE,
    fontSize = 16f,
    bubbleRadius = 12f,
)
