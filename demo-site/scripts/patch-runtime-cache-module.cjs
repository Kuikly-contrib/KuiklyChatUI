#!/usr/bin/env node

// Adds a Web KRChatByteCacheModule bridge to the compiled h5App.js host entry.
// ComposeChatComponentDemoPage registers chatByteCacheExternalModules() on the
// Kotlin side; the H5 delegator currently registers only HRBridgeModule,
// HRCacheModule and KRRouterModule. This minimal browser bridge provides the
// native module lookup and no-op byte cache methods for the static demo. The
// object follows KuiklyRenderBaseModule's shape: call(), _call(), un()/gd()
// for kuiklyRenderContext, and an onDestroy() hook.

const fs = require("fs");
const path = require("path");

const file = path.resolve(__dirname, "../runtime/h5App.js");
const source = fs.readFileSync(file, "utf8");
const quote = String.fromCharCode(34);
const needle = "t.moduleExport(" + quote + "KRRouterModule" + quote + ",Lt)";

if (source.includes("KRChatByteCacheModule")) {
  console.log("KRChatByteCacheModule bridge already present");
  process.exit(0);
}
if (!source.includes(needle)) {
  throw new Error("Could not find the compiled registerExternalModule point");
}

const bridge = [
  ",t.moduleExport(" + quote + "KRChatByteCacheModule" + quote + ",function(){",
  "var m=function(){};m.prototype.call=function(method,params,callback){",
  "if(method===" + quote + "configure" + quote + "){",
  "try{var raw=params;var o=typeof raw==="+quote+"string"+quote+"?JSON.parse(raw):raw;",
  "if(o&&o.namespace)window.__kuiklyChatCacheNamespace=o.namespace}catch(e){}return true}",
  "if(method===" + quote + "contains" + quote + ")return false;",
  "return null};m.prototype._call=function(method,params,callback){return this.call(method,params,callback)};",
  "m.prototype.un=function(context){this.kuiklyRenderContext=context};",
  "m.prototype.gd=function(){return this.kuiklyRenderContext};m.prototype.onDestroy=function(){};",
  "return new m})"
].join("");

fs.writeFileSync(file, source.replace(needle, needle + bridge));
console.log("Added KRChatByteCacheModule bridge to runtime/h5App.js");
