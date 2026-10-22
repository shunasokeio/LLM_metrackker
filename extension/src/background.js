'use strict';

/**
 * Shared extension logic. No content scripts. No DOM access.
 * Reports tab metadata only — never page text.
 */

if (typeof importScripts === 'function' && typeof browser === 'undefined') {
  importScripts('lib/browser-polyfill.min.js');
}

const COLLECTOR_URL = 'http://127.0.0.1:8765';
const api = typeof browser !== 'undefined' ? browser : chrome;

function thisBrowser() {
  try {
    const idUrl = api.runtime.getURL('');
    if (idUrl.startsWith('moz-extension:')) return 'firefox';
  } catch {
    // ignore
  }
  return 'chrome';
}

async function currentTabState() {
  const windows = await api.windows.getAll({ populate: false });
  const focusedWindow = windows.find((win) => win.focused) || null;
  const isWindowFocused = Boolean(focusedWindow);

  let url = '';
  if (focusedWindow) {
    const tabs = await api.tabs.query({ active: true, windowId: focusedWindow.id });
    if (tabs[0] && tabs[0].url) url = tabs[0].url;
  } else {
    const tabs = await api.tabs.query({ active: true, lastFocusedWindow: true });
    if (tabs[0] && tabs[0].url) url = tabs[0].url;
  }

  return {
    url,
    isWindowFocused,
    timestamp: Date.now(),
    browser: thisBrowser()
  };
}

const ICON_RECORDING = {
  16: 'icons/icon-16.png',
  32: 'icons/icon-32.png',
  48: 'icons/icon-48.png'
};
const ICON_IDLE = {
  16: 'icons/icon-grey-16.png',
  32: 'icons/icon-grey-32.png',
  48: 'icons/icon-grey-48.png'
};

let lastCollecting = null;

async function setCollectingIcon(collecting) {
  if (lastCollecting === collecting) return;
  lastCollecting = collecting;
  const path = collecting ? ICON_RECORDING : ICON_IDLE;
  try {
    await api.action.setIcon({ path });
    await api.action.setTitle({
      title: collecting
        ? 'LLM Timing Collector — recording'
        : 'LLM Timing Collector — not recording'
    });
  } catch {
    // ignore
  }
}

async function refreshIcon() {
  try {
    const res = await fetch(`${COLLECTOR_URL}/status`, { cache: 'no-store' });
    if (!res.ok) throw new Error('bad status');
    const data = await res.json();
    await setCollectingIcon(Boolean(data.gated));
  } catch {
    await setCollectingIcon(false);
  }
}

async function postTabState() {
  const payload = await currentTabState();
  try {
    await fetch(`${COLLECTOR_URL}/tab-state`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload)
    });
  } catch {
    // Collector not running; the popup surfaces this.
  }
  await refreshIcon();
}

api.tabs.onActivated.addListener(() => {
  postTabState();
});

api.tabs.onUpdated.addListener((_tabId, changeInfo) => {
  if (changeInfo.url || changeInfo.status === 'complete') {
    postTabState();
  }
});

api.windows.onFocusChanged.addListener(() => {
  postTabState();
});

if (api.idle && api.idle.onStateChanged) {
  // not requested; skipped
}

postTabState();
refreshIcon();
setInterval(refreshIcon, 1500);
