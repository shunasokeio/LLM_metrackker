'use strict';

const { describe, it, assert } = require('../native-app/test/harness');
const { pairSessions, burstsFromKeydowns, deriveFromEvents } = require('./derive');

describe('derived timing features', () => {
  it('pairs session_start/end and ignores keydowns outside a session', () => {
    const sessions = pairSessions([
      { event_type: 'keydown', timestamp: 1, participant_id: 'P1', os: 'macos', browser: 'chrome' },
      { event_type: 'session_start', timestamp: 10, participant_id: 'P1', os: 'macos', browser: 'chrome' },
      { event_type: 'keydown', timestamp: 11, participant_id: 'P1', os: 'macos', browser: 'chrome' },
      { event_type: 'session_end', timestamp: 20, participant_id: 'P1', os: 'macos', browser: 'chrome' }
    ]);
    assert.equal(sessions.length, 1);
    assert.deepEqual(sessions[0].keydowns, [11]);
    assert.equal(sessions[0].session_end - sessions[0].session_start, 10);
  });

  it('starts a new burst after a gap of 2s', () => {
    const bursts = burstsFromKeydowns([0, 100, 2500, 2600], 2000);
    assert.equal(bursts.length, 2);
    assert.deepEqual(bursts[0], [0, 100]);
    assert.deepEqual(bursts[1], [2500, 2600]);
  });

  it('tags sessions by os/browser combination', () => {
    const result = deriveFromEvents([
      { event_type: 'session_start', timestamp: 0, participant_id: 'P1', os: 'macos', browser: 'chrome' },
      { event_type: 'keydown', timestamp: 100, participant_id: 'P1', os: 'macos', browser: 'chrome' },
      { event_type: 'keydown', timestamp: 200, participant_id: 'P1', os: 'macos', browser: 'chrome' },
      { event_type: 'keydown', timestamp: 3000, participant_id: 'P1', os: 'macos', browser: 'chrome' },
      { event_type: 'session_end', timestamp: 10000, participant_id: 'P1', os: 'macos', browser: 'chrome' },
      { event_type: 'session_start', timestamp: 0, participant_id: 'P1', os: 'windows', browser: 'firefox' },
      { event_type: 'keydown', timestamp: 50, participant_id: 'P1', os: 'windows', browser: 'firefox' },
      { event_type: 'session_end', timestamp: 5000, participant_id: 'P1', os: 'windows', browser: 'firefox' }
    ]);

    assert.equal(result.sessions.length, 2);
    assert.ok(result.by_os_browser['macos/chrome']);
    assert.ok(result.by_os_browser['windows/firefox']);
    const macChrome = result.sessions.find((s) => s.os_browser === 'macos/chrome');
    assert.equal(macChrome.burst_count, 2);
    assert.equal(macChrome.prompt_length_proxy[0], 2);
    assert.equal(macChrome.inter_message_interval_ms[0], 2800);
  });
});
