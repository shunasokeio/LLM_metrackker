'use strict';

const { describe, it, assert } = require('./harness');
const http = require('http');
const { startServer } = require('../src/server');

function post(port, body) {
  return new Promise((resolve, reject) => {
    const req = http.request({
      host: '127.0.0.1',
      port,
      path: '/tab-state',
      method: 'POST',
      headers: { 'Content-Type': 'application/json' }
    }, (res) => {
      const chunks = [];
      res.on('data', (c) => chunks.push(c));
      res.on('end', () => resolve({
        status: res.statusCode,
        body: Buffer.concat(chunks).toString('utf8')
      }));
    });
    req.on('error', reject);
    req.end(JSON.stringify(body));
  });
}

describe('local HTTP tab-state', () => {
  it('keeps only hostname in memory and never a path or query', async () => {
    let received = null;
    const server = await startServer({
      port: 0,
      getStatus: () => ({ ok: true }),
      onTabState: (state) => {
        received = state;
      }
    });
    const port = server.address().port;
    await post(port, {
      url: 'https://chatgpt.com/c/secret-thread?foo=bar',
      isWindowFocused: true,
      timestamp: 99,
      browser: 'chrome'
    });
    server.close();
    assert.equal(received.hostname, 'chatgpt.com');
    assert.equal(received.url, 'https://chatgpt.com/');
    assert.equal(String(received.url).includes('secret-thread'), false);
  });
});
