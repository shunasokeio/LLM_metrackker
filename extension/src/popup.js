'use strict';

const COLLECTOR_URL = 'http://127.0.0.1:8765/status';

function setText(id, text) {
  const el = document.getElementById(id);
  if (el) el.textContent = text;
}

async function refresh() {
  try {
    const res = await fetch(COLLECTOR_URL, { cache: 'no-store' });
    if (!res.ok) throw new Error('bad status');
    const data = await res.json();
    setText('collector', 'Collector: running');
    setText('logging', `Logging: ${data.loggingEnabled ? 'started' : 'paused (use tray menu)'}`);
    setText('recording', `Currently recording: ${data.gated ? 'yes' : 'no'}`);
    const bits = [
      data.os || 'os?',
      data.foregroundBrowser || 'foreground not Chrome/Firefox',
      data.reason || ''
    ].filter(Boolean);
    setText('context', `Context: ${bits.join(' · ')}`);
  } catch {
    setText('collector', 'Collector: not running');
    setText('logging', 'Logging: unavailable');
    setText('recording', 'Currently recording: no');
    setText('context', 'Context: start the native app, then reload this popup');
  }
}

refresh();
setInterval(refresh, 1500);
