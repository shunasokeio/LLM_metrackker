'use strict';

const path = require('path');
const { Tray, Menu, nativeImage, shell } = require('electron');

function loadPng(name) {
  const image = nativeImage.createFromPath(path.join(__dirname, '..', 'assets', name));
  if (process.platform === 'darwin') {
    // Colored idle/recording states. Template images cannot show grey vs blue.
    image.setTemplateImage(false);
  }
  return image.isEmpty() ? nativeImage.createEmpty() : image;
}

function createTray({
  getStatusText,
  isLoggingEnabled,
  isCollecting,
  onToggleLogging,
  onOpenViewer,
  onOpenDataFolder,
  onOpenConfig,
  onShowSetup,
  onQuit
}) {
  const idleIcon = loadPng('trayIdle.png');
  const recordingIcon = loadPng('trayRecording.png');
  const tray = new Tray(idleIcon);
  tray.setToolTip('LLM Timing Collector — not recording');

  const rebuild = () => {
    const logging = isLoggingEnabled();
    const collecting = Boolean(isCollecting && isCollecting());
    tray.setImage(collecting ? recordingIcon : idleIcon);
    tray.setToolTip(collecting
      ? 'LLM Timing Collector — recording'
      : 'LLM Timing Collector — not recording');
    const menu = Menu.buildFromTemplate([
      { label: 'LLM Timing Collector', enabled: false },
      { label: getStatusText(), enabled: false },
      { type: 'separator' },
      {
        label: logging ? 'Stop logging' : 'Start logging',
        click: () => {
          onToggleLogging();
          rebuild();
        }
      },
      { type: 'separator' },
      { label: 'View sessions', click: onOpenViewer },
      { label: 'Open data folder', click: onOpenDataFolder },
      { label: 'Open config file', click: onOpenConfig },
      { label: 'Setup instructions', click: onShowSetup },
      { type: 'separator' },
      { label: 'Quit', click: onQuit }
    ]);
    tray.setContextMenu(menu);
  };

  rebuild();
  return { tray, rebuild };
}

function openPath(targetPath) {
  return shell.openPath(targetPath);
}

module.exports = { createTray, openPath };
