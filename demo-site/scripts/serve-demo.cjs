#!/usr/bin/env node

// Concurrent static server for the demo site and the compiled Kotlin/JS bundle.
// Python's SimpleHTTPRequestHandler can stall when a browser holds a keep-alive
// connection while the 3.5 MB nativevue2.js bundle is being fetched; Node's
// streaming server serves those requests independently.

"use strict";

const fs = require("fs");
const http = require("http");
const path = require("path");

const root = path.resolve(__dirname, "..");
const host = process.env.DEMO_HOST || "127.0.0.1";
const port = Number(process.env.DEMO_PORT || 8099);
const mimeTypes = {
  ".css": "text/css; charset=utf-8",
  ".html": "text/html; charset=utf-8",
  ".ico": "image/x-icon",
  ".js": "text/javascript; charset=utf-8",
  ".json": "application/json; charset=utf-8",
  ".map": "application/json; charset=utf-8",
  ".md": "text/markdown; charset=utf-8",
  ".png": "image/png",
  ".svg": "image/svg+xml",
  ".txt": "text/plain; charset=utf-8",
};

function log(event, fields) {
  process.stdout.write(JSON.stringify({
    time: new Date().toISOString(),
    component: "demo-site",
    event,
    ...fields,
  }) + "\n");
}

function respond(res, status, body) {
  res.writeHead(status, { "Content-Type": "text/plain; charset=utf-8", "Cache-Control": "no-store" });
  res.end(body);
}

function sendFile(res, filePath, method) {
  fs.stat(filePath, (error, stats) => {
    const target = !error && stats.isDirectory() ? path.join(filePath, "index.html") : filePath;
    fs.stat(target, (fileError, fileStats) => {
      if (fileError || !fileStats.isFile()) {
        respond(res, 404, "File not found");
        return;
      }
      res.writeHead(200, {
        "Content-Type": mimeTypes[path.extname(target).toLowerCase()] || "application/octet-stream",
        "Content-Length": fileStats.size,
        "Cache-Control": "no-store",
      });
      if (method === "HEAD") {
        res.end();
        return;
      }
      const stream = fs.createReadStream(target);
      stream.on("error", (streamError) => {
        log("stream_error", { path: path.relative(root, target), message: streamError.message });
        res.destroy();
      });
      stream.pipe(res);
    });
  });
}

const server = http.createServer((req, res) => {
  if (req.method !== "GET" && req.method !== "HEAD") {
    respond(res, 405, "Method not allowed");
    return;
  }
  let pathname;
  try {
    pathname = decodeURIComponent(new URL(req.url, `http://${host}:${port}`).pathname);
  } catch (error) {
    respond(res, 400, "Bad request");
    return;
  }
  const filePath = path.resolve(root, pathname.replace(/^\/+/, "") || "index.html");
  if (filePath !== root && !filePath.startsWith(root + path.sep)) {
    respond(res, 403, "Forbidden");
    return;
  }
  log("request", { method: req.method, path: path.relative(root, filePath) });
  sendFile(res, filePath, req.method);
});

server.on("clientError", (error, socket) => {
  log("client_error", { message: error.message });
  socket.end("HTTP/1.1 400 Bad Request\r\n\r\n");
});

server.listen(port, host, () => log("listening", { host, port, root }));
