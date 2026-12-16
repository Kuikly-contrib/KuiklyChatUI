#!/usr/bin/env node

// Loads the compiled H5 bundle in jsdom and checks that the Kuikly render
// tree is mounted. jsdom lacks matchMedia/fetch, so provide browser-shaped
// stubs; all bundle resources are still loaded from the local HTTP server.

const fs = require("fs");
const path = require("path");
const { JSDOM, VirtualConsole } = require("jsdom");

const root = path.resolve(__dirname, "..");
const origin = process.env.DEMO_ORIGIN || "http://127.0.0.1:8098";
const html = fs.readFileSync(path.join(root, "runtime/app.html"), "utf8");
const page = process.env.DEMO_PAGE || "compose_chat_component_demo";
const errors = [];
const vc = new VirtualConsole();
vc.on("jsdomError", (e) => errors.push(String(e)));

const dom = new JSDOM(html, {
  runScripts: "dangerously",
  resources: "usable",
  url: origin + "/runtime/app.html?use_spa=1&page_name=" + encodeURIComponent(page),
  virtualConsole: vc,
  pretendToBeVisual: true,
});

const w = dom.window;
w.HTMLElement.prototype.scrollTo = w.HTMLElement.prototype.scrollTo || function () {};
w.Element.prototype.scrollTo = w.Element.prototype.scrollTo || function () {};
w.HTMLCanvasElement.prototype.getContext = function () {
  return {
    canvas: this, fillStyle: "", font: "", lineWidth: 1, textAlign: "left", textBaseline: "alphabetic",
    measureText: (text) => ({ width: String(text).length * 8 }),
    fillText() {}, strokeText() {}, clearRect() {}, fillRect() {}, strokeRect() {},
    beginPath() {}, closePath() {}, moveTo() {}, lineTo() {}, arc() {}, fill() {}, stroke() {},
    save() {}, restore() {}, translate() {}, scale() {}, rotate() {}, drawImage() {},
  };
};
w.CanvasRenderingContext2D = w.HTMLCanvasElement.prototype.getContext.call(w.document.createElement("canvas"), "2d").constructor;
w.matchMedia = w.matchMedia || (() => ({
  matches: false, media: "",
  addListener() {}, removeListener() {},
  addEventListener() {}, removeEventListener() {},
}));
w.fetch = (url) => fetch(new URL(url, origin));

setTimeout(() => {
  const rootEl = w.document.getElementById("root");
  const nodes = w.document.querySelectorAll("#root div").length;
  console.log("ROOT_CHILDREN=" + rootEl.children.length);
  console.log("RENDER_NODES=" + nodes);
  console.log("SCRIPTS=" + w.document.scripts.length);
  console.log("GLOBAL_COM=" + typeof w.com);
  console.log("ERRORS=" + errors.length);
  if (errors.length) console.log(errors.slice(0, 3).join("\n").slice(0, 1200));
  const ok = rootEl.children.length > 0 && nodes > 2 && typeof w.com === "object" && !errors.length;
  console.log(ok ? "RUNTIME_OK" : "RUNTIME_FAILED");
  process.exit(ok ? 0 : 1);
}, 4000);
