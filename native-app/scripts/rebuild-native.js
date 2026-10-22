'use strict';

/**
 * Native addons:
 * - uiohook-napi ships N-API prebuilds for macOS/Windows.
 * - active-win on macOS uses a bundled Swift binary (no compile).
 * electron-rebuild is only useful on Windows, and must not fail `npm install`.
 */
const { spawnSync } = require('child_process');

if (process.platform === 'darwin') {
  console.log('macOS: skipping electron-rebuild (uiohook prebuilds + active-win binary).');
  process.exit(0);
}

const result = spawnSync(
  process.platform === 'win32' ? 'npx.cmd' : 'npx',
  ['electron-rebuild', '-f', '-w', 'uiohook-napi,active-win'],
  { stdio: 'inherit', shell: process.platform === 'win32' }
);

if (result.status) {
  console.warn('electron-rebuild failed; continuing with prebuilds if present.');
  process.exit(0);
}
