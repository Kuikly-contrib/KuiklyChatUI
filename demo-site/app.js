(function () {
  "use strict";

  const DATA = window.KUIKLY_DEMO_DATA;
  const $ = (id) => document.getElementById(id);
  const STATUS_LABEL = { ready: "已实现", partial: "部分实现", gap: "宿主扩展 / 未实现" };
  const SOURCE_LABEL = { flyer: "Flyer Chat", genai: "Gen AI Chat UI", toolkit: "AI Toolkit" };
  const CODE_HINT = "kuiklychat-core/.../ChatTextRenderConfig.kt";

  function escapeHtml(value) {
    return String(value)
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;")
      .replace(/'/g, '&#39;');
  }

  function inlineMarkup(escaped) {
    return escaped
      .replace(/\*\*(.+?)\*\*/g, "<strong>$1</strong>")
      .replace(/`([^`]+)`/g, "<code>$1</code>");
  }

  function renderMarkdown(source) {
    const lines = escapeHtml(source).split(/\r?\n/);
    const out = [];
    let inCode = false;
    let code = [];
    let list = [];

    function flushList() {
      if (!list.length) return;
      out.push("<ul>" + list.map((item) => "<li>" + inlineMarkup(item) + "</li>").join("") + "</ul>");
      list = [];
    }

    for (const line of lines) {
      if (line.trim().startsWith("```")) {
        flushList();
        if (inCode) {
          out.push("<pre><code>" + code.join("\n") + "</code></pre>");
          code = [];
        }
        inCode = !inCode;
        continue;
      }
      if (inCode) {
        code.push(line);
        continue;
      }
      const listMatch = line.match(/^\s*[-*]\s+(.*)$/);
      if (listMatch) {
        list.push(listMatch[1]);
        continue;
      }
      flushList();
      const heading = line.match(/^(#{1,3})\s+(.*)$/);
      if (heading) {
        out.push("<strong>" + inlineMarkup(heading[2]) + "</strong><br>");
      } else {
        out.push(inlineMarkup(line) + "<br>");
      }
    }
    flushList();
    if (inCode && code.length) out.push("<pre><code>" + code.join("\n") + "</code></pre>");
    return out.join("").replace(/(?:<br>)+$/, "");
  }

  function renderCounts() {
    const counts = { ready: 0, partial: 0, gap: 0 };
    DATA.capabilities.forEach((item) => { counts[item.status] += 1; });
    Object.keys(counts).forEach((key) => { $("count-" + key).textContent = String(counts[key]); });
  }

  function renderEvidence() {
    $("evidence-grid").innerHTML = DATA.evidence.map((item) =>
      '<article class="evidence-item"><strong>' + escapeHtml(item.area) + "</strong>" +
      "<code>" + escapeHtml(item.file) + "</code><p>" + escapeHtml(item.note) + "</p></article>"
    ).join("");
  }

  function renderMatrix() {
    const source = $("source-filter").value;
    const status = $("status-filter").value;
    const items = DATA.capabilities.filter((item) =>
      (source === "all" || item.sources.indexOf(source) !== -1) &&
      (status === "all" || item.status === status)
    );
    $("matrix-list").innerHTML = items.map((item) => {
      const refs = item.sources.map((key) => SOURCE_LABEL[key]).join(" · ");
      const evidence = item.evidence.map((path) => "<li>" + escapeHtml(path) + "</li>").join("");
      return '<details class="capability"><summary>' +
        '<span class="cap-source">' + escapeHtml(refs) + "</span>" +
        '<span class="cap-name">' + escapeHtml(item.name) + "</span>" +
        '<span class="cap-our">' + escapeHtml(item.our) + "</span>" +
        '<span class="cap-status ' + item.status + '"><i class="dot ' + item.status + '"></i>' + STATUS_LABEL[item.status] + "</span>" +
        '<span class="cap-chevron" aria-hidden="true">›</span></summary>' +
        '<div class="cap-detail"><p>' + escapeHtml(item.detail) + "</p>" +
        "<h4>源码位置</h4><ul>" + evidence + "</ul></div></details>";
    }).join("");
    $("empty-filter").hidden = items.length > 0;
  }

  $("source-filter").addEventListener("change", renderMatrix);
  $("status-filter").addEventListener("change", renderMatrix);
  document.querySelectorAll("[data-filter]").forEach((link) => {
    link.addEventListener("click", () => {
      $("source-filter").value = link.getAttribute("data-filter");
      $("status-filter").value = "all";
      renderMatrix();
    });
  });

  renderCounts();
  renderEvidence();
  renderMatrix();

  const RUNTIME_PAGES = {
    compose_im_demo: {
      title: "ComposeImDemoPage",
      detail: "独立消息状态。直接进入项目群，试试引用回复、回应、编辑、置顶和撤回。",
      source: "shared/src/commonMain/.../ComposeImDemoPage.kt"
    },
    compose_chat_component_demo: {
      title: "ComposeChatComponentDemoPage",
      detail: "ChatController + ChatScreen；ChatTextRenderConfig 设为 RENDER_EACH_UPDATE。",
      source: "shared/src/commonMain/.../ComposeChatComponentDemoPage.kt"
    },
    chat_component_demo: {
      title: "ChatComponentDemoPage",
      detail: "Kuikly DSL 的 ChatControllerSession 与脚本 Markdown 回复，作为双 DSL 对照。",
      source: "shared/src/commonMain/.../ChatComponentDemoPage.kt"
    },
    agent_card_demo: {
      title: "AgentCardDemoPage",
      detail: "AgentCard 富卡片与工具调用时间线，由同一套共享消息模型驱动。",
      source: "shared/src/commonMain/.../AgentCardDemoPage.kt"
    },
    router: {
      title: "RouterPage",
      detail: "KSP 生成的页面路由入口，可跳转到编译产物内注册的页面。",
      source: "shared/build/generated/ksp/js/jsMain/kotlin/KuiklyCoreEntry.kt"
    }
  };

  const runtimeFrame = $("runtime-frame");
  const runtimeLog = $("event-log");

  function runtimeUrl(page) {
    return "runtime/app.html?use_spa=1&page_name=" + encodeURIComponent(page);
  }

  function setRuntimePage(page) {
    const meta = RUNTIME_PAGES[page];
    if (!meta) return;
    runtimeFrame.src = runtimeUrl(page);
    $("runtime-fullscreen").href = runtimeUrl(page);
    $("runtime-page-name").textContent = page;
    $("event-title").textContent = meta.title;
    $("event-detail").textContent = meta.detail;
    $("event-source").textContent = meta.source;
    $("reload-runtime").textContent = "重新加载产物";
    const entry = document.createElement("li");
    const span = document.createElement("span");
    span.textContent = "page_name=" + page;
    entry.append(span);
    runtimeLog.prepend(entry);
    while (runtimeLog.children.length > 7) runtimeLog.lastElementChild.remove();
  }

  $("scenario-list").addEventListener("click", (event) => {
    const button = event.target.closest("[data-runtime-page]");
    if (!button) return;
    document.querySelectorAll("[data-runtime-page]").forEach((item) => {
      const active = item === button;
      item.classList.toggle("active", active);
      item.setAttribute("aria-pressed", String(active));
    });
    setRuntimePage(button.getAttribute("data-runtime-page"));
  });

  $("reload-runtime").addEventListener("click", () => {
    setRuntimePage($("runtime-page-name").textContent.trim());
  });

})();
