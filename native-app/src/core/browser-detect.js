'use strict';

const CHROME_NAMES = new Set([
  'google chrome',
  'chrome',
  'chromium',
  'google chrome canary',
  'google chrome beta',
  'google chrome dev',
  'google chrome for testing'
]);

const FIREFOX_NAMES = new Set([
  'firefox',
  'firefox developer edition',
  'firefox nightly',
  'nightly',
  'mozilla firefox'
]);

const CHROME_EXES = new Set([
  'chrome',
  'chrome.exe',
  'google chrome',
  'chromium',
  'chromium.exe',
  'google chrome for testing'
]);

const FIREFOX_EXES = new Set([
  'firefox',
  'firefox.exe',
  'firefox-bin'
]);

function basename(filePath) {
  if (!filePath) return '';
  const normalized = String(filePath).replace(/\\/g, '/');
  const parts = normalized.split('/');
  return (parts[parts.length - 1] || '').toLowerCase();
}

function isChromeBundle(bundleId) {
  if (!bundleId) return false;
  const id = bundleId.toLowerCase();
  // Main Chrome app, not renderer helpers as a standalone product name.
  return id === 'com.google.chrome'
    || id === 'com.google.chrome.canary'
    || id === 'com.google.chrome.beta'
    || id === 'com.google.chrome.dev'
    || id === 'org.chromium.chromium';
}

function isFirefoxBundle(bundleId) {
  if (!bundleId) return false;
  const id = bundleId.toLowerCase();
  return id === 'org.mozilla.firefox'
    || id === 'org.mozilla.firefoxdeveloperedition'
    || id === 'org.mozilla.nightly'
    || id === 'org.mozilla.firefox-esr';
}

function isChrome({ name, bundleId, exe }) {
  if (isChromeBundle(bundleId)) return true;
  if (CHROME_EXES.has(exe)) return true;
  if (CHROME_NAMES.has(name)) return true;
  return false;
}

function isFirefox({ name, bundleId, exe }) {
  if (isFirefoxBundle(bundleId)) return true;
  if (FIREFOX_EXES.has(exe)) return true;
  if (FIREFOX_NAMES.has(name)) return true;
  return false;
}

/**
 * Map an active-win result to 'chrome' | 'firefox' | null.
 * Never inspects window title (titles can contain page content).
 */
function detectBrowserFromWindow(win) {
  if (!win || !win.owner) return null;
  const name = String(win.owner.name || '').toLowerCase().trim();
  const bundleId = String(win.owner.bundleId || '');
  const exe = basename(win.owner.path);

  if (isChrome({ name, bundleId, exe })) return 'chrome';
  if (isFirefox({ name, bundleId, exe })) return 'firefox';
  return null;
}

function currentOs() {
  if (process.platform === 'darwin') return 'macos';
  if (process.platform === 'win32') return 'windows';
  return process.platform;
}

module.exports = {
  detectBrowserFromWindow,
  currentOs,
  basename
};
