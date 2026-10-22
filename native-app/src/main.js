'use strict';

const { app, dialog, shell, systemPreferences, BrowserWindow } = require('electron');
const fs = require('fs');

const { loadConfig, configPath } = require('./config');
const { startServer } = require('./server');
const { startForegroundPoller } = require('./foreground');
const { startInputHook } = require('./keyhook');
const { NdjsonLogger } = require('./logger');
const { evaluateGate, applyGateTransition } = require('./core/gate');
const { currentOs } = require('./core/browser-detect');
const {
  checkAccessibility,
  requestAccessibilityPrompt,
  accessibilitySettingsUrl,
  macosInstructions,
  electronAppPathFromExec
} = require('./permissions');
const { snapshotFromLogDir } = require('./core/sessions');
const { createTray, openPath } = require('./tray');

let trayHandle = null;
let stopHook = null;
let stopPoller = null;
let server = null;
let logger = null;
let hookReady = false;
let viewerWindow = null;

const state = {
  loggingEnabled: false,
  foregroundBrowser: null,
  processName: null,
  tabStateByBrowser: {
    chrome: null,
    firefox: null
  },
  gated: false,
  gateReason: 'logging_paused',
  gatedBrowser: null
};

function statusPayload(config, permission) {
  return {
    collector: 'ok',
    loggingEnabled: state.loggingEnabled,
    gated: state.gated,
    reason: state.gateReason,
    os: currentOs(),
    foregroundBrowser: state.foregroundBrowser,
    accessibilityGranted: permission.granted,
    participant_id: config.participant_id || null,
    hookReady
  };
}

function refreshGate(config) {
  const result = evaluateGate({
    loggingEnabled: state.loggingEnabled,
    foregroundBrowser: state.foregroundBrowser,
    tabStateByBrowser: state.tabStateByBrowser,
    allowlist: config.url_allowlist,
    allowedBrowsers: config.allowed_browsers,
    now: Date.now(),
    staleMs: config.tab_state_stale_ms
  });

  const transition = applyGateTransition(state.gated, result.gated);
  const browser = result.browser || state.gatedBrowser;
  if (transition && browser && logger) {
    logger.enqueue(transition, browser);
  }

  state.gated = result.gated;
  state.gateReason = result.reason;
  state.gatedBrowser = result.gated ? result.browser : null;

  if (trayHandle) trayHandle.rebuild();
}

function statusLine() {
  if (!state.loggingEnabled) return 'Logging: paused';
  if (state.gated) return `Recording: ${currentOs()}/${state.gatedBrowser}`;
  return `Idle: ${state.gateReason}`;
}

async function ensureParticipantId(config) {
  const id = String(config.participant_id || '').trim();
  if (id && id !== 'UNSET') return id;

  const prompt = await dialog.showMessageBox({
    type: 'warning',
    title: 'Participant ID required',
    message: 'Set participant_id in the config file, save, then start this app again.',
    detail: `Config path:\n${configPath()}`,
    buttons: ['Open config', 'Quit'],
    defaultId: 0,
    cancelId: 1
  });
  if (prompt.response === 0) {
    await openPath(configPath());
  }
  app.quit();
  return null;
}

async function showPermissionSetup(permission) {
  if (!permission.required) return true;

  const appPath = electronAppPathFromExec(process.execPath);
  requestAccessibilityPrompt(systemPreferences);

  while (!systemPreferences.isTrustedAccessibilityClient(false)) {
    const result = await dialog.showMessageBox({
      type: 'warning',
      title: 'Accessibility permission required',
      message: 'macOS has not granted Accessibility yet.',
      detail: macosInstructions(appPath),
      buttons: ["I've turned it on — Check again", 'Open System Settings', 'Quit'],
      defaultId: 0,
      cancelId: 2
    });
    if (result.response === 2) return false;
    if (result.response === 1) {
      await shell.openExternal(accessibilitySettingsUrl());
    }
    requestAccessibilityPrompt(systemPreferences);
  }
  return true;
}

function showSetupDialog() {
  dialog.showMessageBox({
    type: 'info',
    title: 'Setup instructions',
    message: 'LLM Timing Collector (v1: macOS + Firefox)',
    detail: macosInstructions(electronAppPathFromExec(process.execPath)),
    buttons: ['OK']
  });
}

function openViewer(port) {
  if (viewerWindow && !viewerWindow.isDestroyed()) {
    viewerWindow.show();
    viewerWindow.focus();
    return;
  }
  if (process.platform === 'darwin' && app.dock) app.dock.show();
  viewerWindow = new BrowserWindow({
    width: 980,
    height: 680,
    title: 'LLM Timing Collector — Sessions',
    webPreferences: {
      nodeIntegration: false,
      contextIsolation: true
    }
  });
  viewerWindow.loadURL(`http://127.0.0.1:${port}/viewer`);
  viewerWindow.on('closed', () => {
    viewerWindow = null;
    if (process.platform === 'darwin' && app.dock) app.dock.hide();
  });
}

async function startHookIfPossible(config) {
  if (hookReady) return;
  try {
    const { uIOhook } = require('uiohook-napi');
    const record = (eventType) => (timestamp) => {
      if (!state.gated || !state.gatedBrowser || !logger) return;
      logger.enqueue(eventType, state.gatedBrowser, timestamp);
    };
    stopHook = startInputHook(uIOhook, {
      onKeydown: record('keydown'),
      onClick: config.collect_clicks ? record('click') : null,
      onPointerMove: config.collect_pointer_move ? record('pointer_move') : null,
      pointerMoveMinIntervalMs: config.pointer_move_min_interval_ms
    });
    hookReady = true;
  } catch (err) {
    hookReady = false;
    dialog.showErrorBox(
      'Input hook failed to start',
      'The timestamp-only input hook could not start.\n\n'
        + macosInstructions(electronAppPathFromExec(process.execPath))
        + '\n\n' + String(err && err.message ? err.message : err)
    );
  }
}

app.whenReady().then(async () => {
  app.setName('LLM Timing Collector');

  if (process.platform !== 'darwin') {
    await dialog.showMessageBox({
      type: 'error',
      title: 'macOS required',
      message: 'v1 supports macOS + Firefox only.',
      detail: 'Chrome and Windows collection are deferred.',
      buttons: ['Quit']
    });
    app.quit();
    return;
  }

  const config = loadConfig();
  const participantId = await ensureParticipantId(config);
  if (!participantId) return;
  config.participant_id = participantId;

  const permission = checkAccessibility(systemPreferences);
  const ok = await showPermissionSetup(permission);
  if (!ok) {
    app.quit();
    return;
  }

  fs.mkdirSync(config.log_dir, { recursive: true });

  logger = new NdjsonLogger({
    logDir: config.log_dir,
    flushIntervalMs: config.flush_interval_ms,
    participantId: config.participant_id,
    os: currentOs()
  });
  logger.start();

  server = await startServer({
    port: config.http_port,
    getStatus: () => statusPayload(config, checkAccessibility(systemPreferences)),
    getSessions: () => {
      if (logger) logger.flush();
      return snapshotFromLogDir(config.log_dir);
    },
    onTabState: (tabState) => {
      state.tabStateByBrowser[tabState.browser] = {
        url: tabState.url,
        isWindowFocused: tabState.isWindowFocused,
        timestamp: tabState.timestamp
      };
      refreshGate(config);
    }
  });

  stopPoller = startForegroundPoller({
    intervalMs: config.poll_interval_ms,
    onChange: ({ browser, processName }) => {
      state.foregroundBrowser = browser;
      state.processName = processName;
      refreshGate(config);
    }
  });

  await startHookIfPossible(config);

  trayHandle = createTray({
    getStatusText: statusLine,
    isLoggingEnabled: () => state.loggingEnabled,
    isCollecting: () => state.gated,
    onToggleLogging: () => {
      state.loggingEnabled = !state.loggingEnabled;
      refreshGate(config);
    },
    onOpenViewer: () => openViewer(config.http_port),
    onOpenDataFolder: () => openPath(config.log_dir),
    onOpenConfig: () => openPath(config.config_path),
    onShowSetup: showSetupDialog,
    onQuit: () => app.quit()
  });

  await dialog.showMessageBox({
    type: 'info',
    title: 'Ready',
    message: 'Collector is running in the menu bar / system tray.',
    detail: 'Logging is paused until you choose Start logging. Key identity is never recorded. Logs are written only while Firefox is focused on ChatGPT, Claude, or Gemini.',
    buttons: ['OK']
  });

  if (process.platform === 'darwin' && app.dock) {
    app.dock.hide();
  }
});

app.on('before-quit', () => {
  if (state.gated && state.gatedBrowser && logger) {
    logger.enqueue('session_end', state.gatedBrowser);
  }
  if (stopHook) stopHook();
  if (stopPoller) stopPoller();
  if (logger) logger.stop();
  if (server) server.close();
});

app.on('window-all-closed', () => {
  // Tray-only app: keep running with no windows.
});
