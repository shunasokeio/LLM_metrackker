'use strict';

const { urlMatchesAllowlist } = require('./allowlist');

/**
 * Gating is true only when ALL of:
 *  - participant has started logging (tray)
 *  - OS foreground app is in allowedBrowsers (v1: Firefox only)
 *  - that same browser's last extension report has an allowlisted URL
 *  - that browser window is focused
 *  - the tab-state report is fresh
 *
 * Tab state is tracked per browser so another browser's URL cannot
 * open the gate.
 */
function evaluateGate({
  loggingEnabled,
  foregroundBrowser,
  tabStateByBrowser,
  allowlist,
  allowedBrowsers,
  now,
  staleMs
}) {
  const allowed = (allowedBrowsers && allowedBrowsers.length)
    ? allowedBrowsers
    : ['firefox'];

  if (!loggingEnabled) {
    return { gated: false, reason: 'logging_paused', browser: null };
  }
  if (!foregroundBrowser) {
    return { gated: false, reason: 'foreground_not_browser', browser: null };
  }
  if (!allowed.includes(foregroundBrowser)) {
    return { gated: false, reason: 'browser_out_of_scope', browser: foregroundBrowser };
  }

  const tabState = tabStateByBrowser && tabStateByBrowser[foregroundBrowser];
  if (!tabState) {
    return { gated: false, reason: 'no_tab_state', browser: foregroundBrowser };
  }
  if (typeof tabState.timestamp !== 'number' || now - tabState.timestamp > staleMs) {
    return { gated: false, reason: 'tab_state_stale', browser: foregroundBrowser };
  }
  if (!tabState.isWindowFocused) {
    return { gated: false, reason: 'window_unfocused', browser: foregroundBrowser };
  }
  if (!urlMatchesAllowlist(tabState.url, allowlist)) {
    return { gated: false, reason: 'url_not_allowlisted', browser: foregroundBrowser };
  }

  return { gated: true, reason: 'gated', browser: foregroundBrowser };
}

function applyGateTransition(previousGated, nextGated) {
  if (!previousGated && nextGated) return 'session_start';
  if (previousGated && !nextGated) return 'session_end';
  return null;
}

module.exports = {
  evaluateGate,
  applyGateTransition
};
