'use strict';

const path = require('path');
const fs = require('fs');

const DEFAULTS = {
  participant_id: '',
  http_port: 8765,
  poll_interval_ms: 1000,
  flush_interval_ms: 5000,
  tab_state_stale_ms: 15000,
  url_allowlist: ['chatgpt.com', 'claude.ai', 'gemini.google.com'],
  allowed_browsers: ['firefox'],
  collect_clicks: true,
  collect_pointer_move: true,
  pointer_move_min_interval_ms: 500,
  log_dir: './data'
};

function configPath() {
  return path.join(__dirname, '..', 'config.json');
}

function examplePath() {
  return path.join(__dirname, '..', 'config.example.json');
}

function loadConfig() {
  const dest = configPath();
  if (!fs.existsSync(dest)) {
    fs.copyFileSync(examplePath(), dest);
  }
  const raw = JSON.parse(fs.readFileSync(dest, 'utf8'));
  const config = { ...DEFAULTS, ...raw };
  if (!Array.isArray(config.url_allowlist) || config.url_allowlist.length === 0) {
    config.url_allowlist = DEFAULTS.url_allowlist;
  }
  if (!Array.isArray(config.allowed_browsers) || config.allowed_browsers.length === 0) {
    config.allowed_browsers = DEFAULTS.allowed_browsers;
  }
  const logDir = path.isAbsolute(config.log_dir)
    ? config.log_dir
    : path.join(__dirname, '..', config.log_dir);
  config.log_dir = logDir;
  config.config_path = dest;
  return config;
}

function saveParticipantId(participantId) {
  const dest = configPath();
  const current = fs.existsSync(dest)
    ? JSON.parse(fs.readFileSync(dest, 'utf8'))
    : JSON.parse(fs.readFileSync(examplePath(), 'utf8'));
  current.participant_id = participantId;
  fs.writeFileSync(dest, JSON.stringify(current, null, 2) + '\n');
}

module.exports = {
  loadConfig,
  saveParticipantId,
  configPath,
  DEFAULTS
};
