'use strict';

const { describe, it, assert } = require('./harness');
const { evaluateGate, applyGateTransition } = require('../src/core/gate');
const { urlMatchesAllowlist, hostnameFromUrl } = require('../src/core/allowlist');

const ALLOWLIST = ['chatgpt.com', 'claude.ai', 'gemini.google.com'];
const NOW = 1_700_000_000_000;

function tab(url, overrides = {}) {
  return {
    url,
    isWindowFocused: true,
    timestamp: NOW,
    ...overrides
  };
}

function gate(partial) {
  return evaluateGate({
    loggingEnabled: true,
    foregroundBrowser: 'firefox',
    tabStateByBrowser: { chrome: null, firefox: tab('https://chatgpt.com/') },
    allowlist: ALLOWLIST,
    allowedBrowsers: ['firefox'],
    now: NOW,
    staleMs: 15000,
    ...partial
  });
}

describe('allowlist', () => {
  it('matches study hosts including subdomains', () => {
    assert.equal(urlMatchesAllowlist('https://chatgpt.com/c/abc', ALLOWLIST), true);
    assert.equal(urlMatchesAllowlist('https://www.claude.ai/', ALLOWLIST), true);
    assert.equal(urlMatchesAllowlist('https://gemini.google.com/app', ALLOWLIST), true);
  });

  it('rejects other sites and non-http pages', () => {
    assert.equal(urlMatchesAllowlist('https://github.com/', ALLOWLIST), false);
    assert.equal(urlMatchesAllowlist('chrome://extensions', ALLOWLIST), false);
    assert.equal(urlMatchesAllowlist('about:addons', ALLOWLIST), false);
  });

  it('strips URL down to hostname', () => {
    assert.equal(hostnameFromUrl('https://chatgpt.com/c/secret-thread-id'), 'chatgpt.com');
  });
});

describe('gating — v1 macOS + Firefox', () => {
  it('opens the gate for Firefox+allowlisted+focused', () => {
    const result = gate({});
    assert.equal(result.gated, true);
    assert.equal(result.browser, 'firefox');
  });

  it('does not gate Chrome even on an allowlisted tab', () => {
    const result = gate({
      foregroundBrowser: 'chrome',
      tabStateByBrowser: { chrome: tab('https://chatgpt.com/'), firefox: null }
    });
    assert.equal(result.gated, false);
    assert.equal(result.reason, 'browser_out_of_scope');
  });

  it('does not use Chrome\'s tab URL when Firefox is foreground', () => {
    const result = gate({
      tabStateByBrowser: {
        chrome: tab('https://chatgpt.com/'),
        firefox: tab('https://news.ycombinator.com/')
      }
    });
    assert.equal(result.gated, false);
    assert.equal(result.reason, 'url_not_allowlisted');
  });

  it('stays closed when logging is paused', () => {
    assert.equal(gate({ loggingEnabled: false }).gated, false);
  });

  it('stays closed when foreground is not Firefox', () => {
    assert.equal(gate({ foregroundBrowser: null }).reason, 'foreground_not_browser');
  });

  it('stays closed when the Firefox window is unfocused', () => {
    const result = gate({
      tabStateByBrowser: { chrome: null, firefox: tab('https://chatgpt.com/', { isWindowFocused: false }) }
    });
    assert.equal(result.reason, 'window_unfocused');
  });

  it('stays closed when tab state is stale', () => {
    const result = gate({
      tabStateByBrowser: { chrome: null, firefox: tab('https://chatgpt.com/', { timestamp: NOW - 20000 }) }
    });
    assert.equal(result.reason, 'tab_state_stale');
  });

  it('emits session_start / session_end on gate edges', () => {
    assert.equal(applyGateTransition(false, true), 'session_start');
    assert.equal(applyGateTransition(true, false), 'session_end');
    assert.equal(applyGateTransition(true, true), null);
  });
});
