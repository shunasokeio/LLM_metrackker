'use strict';

const { describe, it, assert } = require('./harness');
const { buildSessions } = require('../src/core/sessions');

describe('session snapshot for viewer', () => {
  it('keeps clicks and pointer_move inside the session and marks an open session', () => {
    const sessions = buildSessions([
      { event_type: 'session_start', timestamp: 1000, participant_id: 'P1', os: 'macos', browser: 'firefox' },
      { event_type: 'keydown', timestamp: 1100, participant_id: 'P1', os: 'macos', browser: 'firefox' },
      { event_type: 'click', timestamp: 1200, participant_id: 'P1', os: 'macos', browser: 'firefox' },
      { event_type: 'pointer_move', timestamp: 1300, participant_id: 'P1', os: 'macos', browser: 'firefox' },
      { event_type: 'session_end', timestamp: 2000, participant_id: 'P1', os: 'macos', browser: 'firefox' },
      { event_type: 'session_start', timestamp: 3000, participant_id: 'P1', os: 'macos', browser: 'firefox' },
      { event_type: 'keydown', timestamp: 3100, participant_id: 'P1', os: 'macos', browser: 'firefox' }
    ], { now: 4000 });

    assert.equal(sessions.length, 2);
    assert.equal(sessions[0].open, false);
    assert.equal(sessions[0].counts.keydown, 1);
    assert.equal(sessions[0].counts.click, 1);
    assert.equal(sessions[0].counts.pointer_move, 1);
    assert.equal(sessions[0].events.every((e) => !('x' in e) && !('key' in e)), true);
    assert.equal(sessions[1].open, true);
    assert.equal(sessions[1].duration_ms, 1000);
  });
});
