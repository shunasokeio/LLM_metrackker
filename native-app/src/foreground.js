'use strict';

const { detectBrowserFromWindow } = require('./core/browser-detect');

function loadActiveWin() {
  return require('active-win');
}

function startForegroundPoller({ intervalMs, onChange }) {
  let stopped = false;
  let timer = null;
  let activeWinFn = null;

  const tick = async () => {
    if (stopped) return;
    try {
      if (!activeWinFn) activeWinFn = loadActiveWin();
      const win = await activeWinFn({
        accessibilityPermission: false,
        screenRecordingPermission: false
      });
      const owner = win && win.owner
        ? {
          name: win.owner.name,
          path: win.owner.path,
          bundleId: win.owner.bundleId
        }
        : null;
      // Ignore title and url from active-win; titles/URLs can contain page content.
      const browser = detectBrowserFromWindow({ owner });
      onChange({
        browser,
        processName: owner ? owner.name : null,
        processPath: owner ? owner.path : null
      });
    } catch {
      onChange({ browser: null, processName: null, processPath: null });
    }
  };

  tick();
  timer = setInterval(tick, intervalMs);

  return () => {
    stopped = true;
    if (timer) clearInterval(timer);
  };
}

module.exports = { startForegroundPoller, loadActiveWin };
