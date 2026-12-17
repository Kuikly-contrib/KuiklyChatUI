#!/usr/bin/env node

// Minimal production server for the Vite output. It intentionally uses only
// Node's standard library so a hosting platform can start it with node.

"use strict";

const fs = require("node:fs");
const http = require("node:http");
const path = require("node:path");

const root = path.resolve(__dirname, "..");
const dist = path.join(root, "dist");
const host = process.env.HOST || "0.0.0.0";
const port = Number.parseInt(process.env.PORT || "4173", 10);
const mimeTypes = {
  ".css": "text/css; charset=utf-8",
  ".gif": "image/gif",
  ".html": "text/html; charset=utf-8",
  ".ico": "image/x-icon",
  ".jpeg": "image/jpeg",
  ".jpg": "image/jpeg",
  ".js": "text/javascript; charset=utf-8",
  ".json": "application/json; charset=utf-8",
  ".map": "application/json; charset=utf-8",
  ".md": "text/markdown; charset=utf-8",
  ".png": "image/png",
  ".svg": "image/svg+xml",
  ".txt": "text/plain; charset=utf-8",
  ".webp": "image/webp",
  ".woff2": "font/woff2",
};

function log(event, fields = {}) {
  process.stdout.write(`${JSON.stringify({
    time: new Date().toISOString(),
    component: "kuikly-chat-website",
    event,
    ...fields,
  })}\n`);
}

function respond(res, status, body) {
  res.writeHead(status, {
    "Cache-Control": "no-store",
    "Content-Type": "text/plain; charset=utf-8",
  });
  res.end(body);
}

function sendFile(res, filePath, method, isDemo) {
  fs.stat(filePath, (error, stats) => {
    if (error || !stats.isFile()) {
      respond(res, 404, "Not found");
      return;
    }
    res.writeHead(200, {
      "Cache-Control": isDemo || path.basename(filePath) === "index.html" ? "no-store" : "public, max-age=31536000, immutable",
      "Content-Length": stats.size,
      "Content-Type": mimeTypes[path.extname(filePath).toLowerCase()] || "application/octet-stream",
    });
    if (method === "HEAD") {
      res.end();
      return;
    }
    const stream = fs.createReadStream(filePath);
    stream.on("error", (streamError) => {
      log("stream_error", { message: streamError.message });
      res.destroy();
    });
    stream.pipe(res);
  });
}

const server = http.createServer((req, res) => {
  if (req.method !== "GET" && req.method !== "HEAD") {
    respond(res, 405, "Method not allowed");
    return;
  }
  let pathname;
  try {
    pathname = decodeURIComponent(new URL(req.url || "/", `http://${host}:${port}`).pathname);
  } catch {
    respond(res, 400, "Bad request");
    return;
  }
  if (pathname === "/healthz") {
    res.writeHead(200, { "Cache-Control": "no-store", "Content-Type": "text/plain; charset=utf-8" });
    res.end("ok\n");
    return;
  }
  const relativePath = pathname.replace(/^\/+/, "") || "index.html";
  const isDemo = relativePath.startsWith('demo/runtime/');
  let filePath = path.resolve(dist, relativePath);
  if (filePath !== dist && !filePath.startsWith(`${dist}${path.sep}`)) {
    respond(res, 403, "Forbidden");
    return;
  }
  fs.stat(filePath, (error, stats) => {
    if (error || !stats.isFile()) {
      if (isDemo) {
        respond(res, 404, "Not found");
        return;
      }
      // Vite's history fallback keeps client-side routes refreshable.
      filePath = path.join(dist, "index.html");
    }
    log("request", { method: req.method, path: pathname });
    sendFile(res, filePath, req.method, isDemo);
  });
});

server.on("clientError", (error, socket) => {
  log("client_error", { message: error.message });
  socket.end("HTTP/1.1 400 Bad Request\r\n\r\n");
});

server.listen(port, host, () => {
  log("listening", { host, port, dist });
});
