'use strict';

function macosInstructions(electronAppPath) {
  const appPath = electronAppPath || 'native-app/node_modules/electron/dist/Electron.app';
  return [
    'This collector needs Accessibility to record keydown timestamps (not which keys).',
    '',
    'Skip AEServer — that is Apple, not this app.',
    '',
    'Because you start the collector from Cursor, macOS often requires TWO toggles:',
    '',
    '1. Cursor — if it is already in the Accessibility list, turn it ON.',
    '   Cursor is the parent app. This is required in addition to Electron, not instead of it.',
    '',
    '2. Electron — the collector itself. It may not appear until you add it:',
    '   • Click +  (unlock / password first if needed)',
    '   • Press Command-Shift-G and paste this exact path:',
    `     ${appPath}`,
    '   • Open it and turn the toggle ON',
    '',
    'Then click “I’ve turned it on — Check again”.',
    'If it still fails: Quit the collector, run npm start again, and retry.',
    '',
    'Without this, no timestamps can be recorded.'
  ].join('\n');
}

const WINDOWS_NOTE = [
  'Windows does not prompt for a key-hook permission.',
  'Some antivirus products flag global keyboard hooks.',
  'If the collector fails to start, add an allow-list exception for this app.',
  'The hook records timestamps only — never which key was pressed.'
].join('\n');

function electronAppPathFromExec(execPath) {
  const marker = '.app/';
  const index = execPath.lastIndexOf(marker);
  if (index === -1) return execPath;
  return execPath.slice(0, index + 4);
}

function checkAccessibility(systemPreferences) {
  if (process.platform !== 'darwin') {
    return { required: false, granted: true, instructions: WINDOWS_NOTE };
  }
  const granted = systemPreferences.isTrustedAccessibilityClient(false);
  return {
    required: true,
    granted,
    instructions: macosInstructions()
  };
}

function requestAccessibilityPrompt(systemPreferences) {
  if (process.platform !== 'darwin') return;
  systemPreferences.isTrustedAccessibilityClient(true);
}

function accessibilitySettingsUrl() {
  return 'x-apple.systempreferences:com.apple.preference.security?Privacy_Accessibility';
}

module.exports = {
  checkAccessibility,
  requestAccessibilityPrompt,
  accessibilitySettingsUrl,
  macosInstructions,
  electronAppPathFromExec,
  WINDOWS_NOTE
};
