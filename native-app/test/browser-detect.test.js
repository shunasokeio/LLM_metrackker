'use strict';

const { describe, it, assert } = require('./harness');
const { detectBrowserFromWindow } = require('../src/core/browser-detect');

const FIXTURES = [
  {
    combo: 'Chrome+macOS',
    expected: 'chrome',
    win: {
      owner: {
        name: 'Google Chrome',
        bundleId: 'com.google.Chrome',
        path: '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome'
      }
    }
  },
  {
    combo: 'Firefox+macOS',
    expected: 'firefox',
    win: {
      owner: {
        name: 'Firefox',
        bundleId: 'org.mozilla.firefox',
        path: '/Applications/Firefox.app/Contents/MacOS/firefox'
      }
    }
  },
  {
    combo: 'Chrome+Windows',
    expected: 'chrome',
    win: {
      owner: {
        name: 'Google Chrome',
        path: 'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe'
      }
    }
  },
  {
    combo: 'Firefox+Windows',
    expected: 'firefox',
    win: {
      owner: {
        name: 'Firefox',
        path: 'C:\\Program Files\\Mozilla Firefox\\firefox.exe'
      }
    }
  }
];

describe('detectBrowserFromWindow — four OS/browser combinations', () => {
  for (const fixture of FIXTURES) {
    it(`identifies ${fixture.combo}`, () => {
      assert.equal(detectBrowserFromWindow(fixture.win), fixture.expected);
    });
  }

  it('does not treat window title as a browser signal', () => {
    const win = {
      title: 'ChatGPT - Google Chrome',
      owner: {
        name: 'Notes',
        path: '/Applications/Notes.app'
      }
    };
    assert.equal(detectBrowserFromWindow(win), null);
  });

  it('does not match Safari or Edge', () => {
    assert.equal(detectBrowserFromWindow({
      owner: { name: 'Safari', bundleId: 'com.apple.Safari', path: '/Applications/Safari.app' }
    }), null);
    assert.equal(detectBrowserFromWindow({
      owner: { name: 'Microsoft Edge', path: 'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe' }
    }), null);
  });
});
