'use strict';

const { describe, it, assert } = require('../native-app/test/harness');
const { pairSessions, burstsFromTimestamps, deriveFromEvents } = require('./derive-android');

describe('android derived timing features', () => {
  it('pairs session_start/end and ignores text_change_event outside a session', () => {
    const sessions = pairSessions([
      { event_type: 'text_change_event', timestamp: 1, participant_id: 'P1', platform: 'android', app_package: 'com.openai.chatgpt' },
      { event_type: 'session_start', timestamp: 10, participant_id: 'P1', platform: 'android', app_package: 'com.openai.chatgpt' },
      { event_type: 'text_change_event', timestamp: 11, participant_id: 'P1', platform: 'android', app_package: 'com.openai.chatgpt' },
      { event_type: 'session_end', timestamp: 20, participant_id: 'P1', platform: 'android', app_package: 'com.openai.chatgpt' }
    ]);
    assert.equal(sessions.length, 1);
    assert.deepEqual(sessions[0].text_change_events, [11]);
    assert.equal(sessions[0].session_end - sessions[0].session_start, 10);
  });

  it('starts a new burst after a gap of 2s', () => {
    const bursts = burstsFromTimestamps([0, 100, 2500, 2600], 2000);
    assert.equal(bursts.length, 2);
    assert.deepEqual(bursts[0], [0, 100]);
    assert.deepEqual(bursts[1], [2500, 2600]);
  });

  it('tags sessions by app package and documents the IMI caveat', () => {
    const result = deriveFromEvents([
      { event_type: 'session_start', timestamp: 0, participant_id: 'P1', platform: 'android', app_package: 'com.openai.chatgpt' },
      { event_type: 'text_change_event', timestamp: 100, participant_id: 'P1', platform: 'android', app_package: 'com.openai.chatgpt' },
      { event_type: 'text_change_event', timestamp: 200, participant_id: 'P1', platform: 'android', app_package: 'com.openai.chatgpt' },
      { event_type: 'text_change_event', timestamp: 3000, participant_id: 'P1', platform: 'android', app_package: 'com.openai.chatgpt' },
      { event_type: 'session_end', timestamp: 10000, participant_id: 'P1', platform: 'android', app_package: 'com.openai.chatgpt' },
      { event_type: 'session_start', timestamp: 0, participant_id: 'P1', platform: 'android', app_package: 'com.anthropic.claude' },
      { event_type: 'text_change_event', timestamp: 50, participant_id: 'P1', platform: 'android', app_package: 'com.anthropic.claude' },
      { event_type: 'session_end', timestamp: 5000, participant_id: 'P1', platform: 'android', app_package: 'com.anthropic.claude' }
    ]);

    assert.equal(result.sessions.length, 2);
    assert.ok(result.by_app_package['com.openai.chatgpt']);
    assert.ok(result.by_app_package['com.anthropic.claude']);
    const gpt = result.sessions.find((s) => s.app_package === 'com.openai.chatgpt');
    assert.equal(gpt.burst_count, 2);
    assert.equal(gpt.prompt_length_proxy[0], 2);
    assert.equal(gpt.inter_message_interval_ms[0], 2800);
    assert.ok(gpt.limitations.some((line) => line.includes('not a clean response-latency')));
  });
});
