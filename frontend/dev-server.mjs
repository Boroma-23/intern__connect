// Zero-dependency static server for frontend/ with same-origin API proxying.
import http from 'node:http';
import https from 'node:https';
import { createReadStream, promises as fs } from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)));
const PORT = Number(process.env.PORT || 3000);
const API_TARGET = new URL(process.env.API_TARGET || 'http://127.0.0.1:8080');
if (!['http:', 'https:'].includes(API_TARGET.protocol)) throw new Error('API_TARGET must use HTTP or HTTPS.');

const MIME = {
  '.html': 'text/html; charset=utf-8', '.css': 'text/css; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8', '.mjs': 'text/javascript; charset=utf-8',
  '.json': 'application/json; charset=utf-8', '.svg': 'image/svg+xml',
  '.png': 'image/png', '.jpg': 'image/jpeg', '.jpeg': 'image/jpeg',
  '.webp': 'image/webp', '.ico': 'image/x-icon', '.woff2': 'font/woff2'
};

function proxy(req, res) {
  const transport = API_TARGET.protocol === 'https:' ? https : http;
  const upstream = transport.request({
    hostname: API_TARGET.hostname, port: API_TARGET.port, path: req.url,
    method: req.method,
    headers: { ...req.headers, host: API_TARGET.host,
      'x-forwarded-for': req.socket.remoteAddress || '',
      'x-forwarded-host': req.headers.host || '' }
  }, (up) => {
    res.writeHead(up.statusCode || 502, up.headers);
    up.on('error', () => res.destroy());
    up.pipe(res);
  });
  upstream.setTimeout(30_000, () => upstream.destroy(new Error('API upstream timed out')));
  upstream.on('error', () => {
    if (res.destroyed) return;
    if (!res.headersSent) res.writeHead(503, { 'Content-Type': 'application/json; charset=utf-8' });
    res.end(JSON.stringify({ success: false, errorCode: 'BACKEND_UNAVAILABLE',
      message: 'The API server is not reachable. Start Spring Boot on ' + API_TARGET.origin + '.' }));
  });
  req.on('aborted', () => upstream.destroy());
  res.on('close', () => { if (!res.writableEnded) upstream.destroy(); });
  req.pipe(upstream);
}

async function serveStatic(req, res) {
  let pathname;
  try {
    pathname = decodeURIComponent(new URL(req.url, 'http://localhost').pathname);
  } catch {
    res.writeHead(400, { 'Content-Type': 'text/plain; charset=utf-8' }).end('Bad request');
    return;
  }
  const candidate = path.resolve(ROOT, '.' + pathname);
  const relative = path.relative(ROOT, candidate);
  if (relative === '..' || relative.startsWith('..' + path.sep) || path.isAbsolute(relative)
      || path.basename(candidate) === 'dev-server.mjs') {
    res.writeHead(403).end('Forbidden');
    return;
  }
  try {
    const realRoot = await fs.realpath(ROOT);
    let realFile = await fs.realpath(candidate);
    let relReal = path.relative(realRoot, realFile);
    if (relReal === '..' || relReal.startsWith('..' + path.sep) || path.isAbsolute(relReal)) {
      res.writeHead(403).end('Forbidden');
      return;
    }
    let stat = await fs.stat(realFile);
    if (stat.isDirectory()) {
      realFile = await fs.realpath(path.join(realFile, 'index.html'));
      relReal = path.relative(realRoot, realFile);
      if (relReal === '..' || relReal.startsWith('..' + path.sep) || path.isAbsolute(relReal)) {
        res.writeHead(403).end('Forbidden');
        return;
      }
      stat = await fs.stat(realFile);
    }
    if (!stat.isFile()) {
      res.writeHead(404).end('Not found');
      return;
    }
    res.writeHead(200, {
      'Content-Type': MIME[path.extname(realFile).toLowerCase()] || 'application/octet-stream',
      'Content-Length': stat.size, 'Cache-Control': 'no-cache',
      'X-Content-Type-Options': 'nosniff',
      'Referrer-Policy': 'strict-origin-when-cross-origin'
    });
    const stream = createReadStream(realFile);
    stream.on('error', () => { if (!res.headersSent) res.writeHead(500); res.end(); });
    stream.pipe(res);
  } catch {
    res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' }).end('Not found');
  }
}

http.createServer((req, res) => {
  if (req.url?.startsWith('/api/') || req.url?.startsWith('/actuator/')) return proxy(req, res);
  return serveStatic(req, res);
}).listen(PORT, '0.0.0.0', () => {
  console.log(`[internconnect] frontend on http://localhost:${PORT} -> API ${API_TARGET.origin}`);
});
