'use strict';

const http = require('http');
const fs = require('fs');
const path = require('path');
const { hostnameFromUrl } = require('./core/allowlist');

const MAX_BODY = 4096;

function readJson(req) {
  return new Promise((resolve, reject) => {
    const chunks = [];
    let size = 0;
    req.on('data', (chunk) => {
      size += chunk.length;
      if (size > MAX_BODY) {
        reject(new Error('body too large'));
        req.destroy();
        return;
      }
      chunks.push(chunk);
    });
    req.on('end', () => {
      if (chunks.length === 0) {
        resolve({});
        return;
      }
      try {
        resolve(JSON.parse(Buffer.concat(chunks).toString('utf8')));
      } catch (err) {
        reject(err);
      }
    });
    req.on('error', reject);
  });
}

function sendHtml(res, html) {
  res.writeHead(200, {
    'Content-Type': 'text/html; charset=utf-8',
    'Content-Length': Buffer.byteLength(html),
    'Access-Control-Allow-Origin': '*'
  });
  res.end(html);
}

function send(res, status, body) {
  const json = JSON.stringify(body);
  res.writeHead(status, {
    'Content-Type': 'application/json; charset=utf-8',
    'Content-Length': Buffer.byteLength(json),
    'Access-Control-Allow-Origin': '*',
    'Access-Control-Allow-Methods': 'GET, POST, OPTIONS',
    'Access-Control-Allow-Headers': 'Content-Type'
  });
  res.end(json);
}

/**
 * Local-only HTTP API for the browser extension.
 * Binds to 127.0.0.1. Full URLs are reduced to hostnames in memory and never logged.
 */
function startServer({ port, getStatus, onTabState, getSessions }) {
  const server = http.createServer(async (req, res) => {
    if (req.method === 'OPTIONS') {
      res.writeHead(204, {
        'Access-Control-Allow-Origin': '*',
        'Access-Control-Allow-Methods': 'GET, POST, OPTIONS',
        'Access-Control-Allow-Headers': 'Content-Type'
      });
      res.end();
      return;
    }

    const url = new URL(req.url, 'http://127.0.0.1');

    try {
      if (req.method === 'GET' && url.pathname === '/viewer') {
        const html = fs.readFileSync(path.join(__dirname, 'viewer.html'), 'utf8');
        sendHtml(res, html);
        return;
      }

      if (req.method === 'GET' && url.pathname === '/sessions') {
        send(res, 200, getSessions ? getSessions() : { sessions: [], session_count: 0, event_count: 0 });
        return;
      }

      if (req.method === 'GET' && url.pathname === '/status') {
        send(res, 200, getStatus());
        return;
      }

      if (req.method === 'POST' && url.pathname === '/tab-state') {
        const body = await readJson(req);
        const browser = body.browser === 'firefox' ? 'firefox' : body.browser === 'chrome' ? 'chrome' : null;
        if (!browser) {
          send(res, 400, { error: 'browser must be chrome or firefox' });
          return;
        }
        const hostname = hostnameFromUrl(body.url);
        onTabState({
          browser,
          url: hostname ? `https://${hostname}/` : '',
          hostname,
          isWindowFocused: Boolean(body.isWindowFocused),
          timestamp: typeof body.timestamp === 'number' ? body.timestamp : Date.now()
        });
        send(res, 200, { ok: true });
        return;
      }

      send(res, 404, { error: 'not found' });
    } catch {
      send(res, 400, { error: 'bad request' });
    }
  });

  return new Promise((resolve, reject) => {
    server.listen(port, '127.0.0.1', () => resolve(server));
    server.on('error', reject);
  });
}

module.exports = { startServer };
