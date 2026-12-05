'use strict';

const { describe, it, assert } = require('../native-app/test/harness');
const { pairSessions, burstsFromTimestamps, deriveFromEvents, flattenExport } = require('./derive-android');

describe('android derived timing features', () => {
  it('ends an app_open session when the next app comes to focus', () => {
    const sessions = pairSessions([
      { event_type: 'app_open', timestamp: 10, participant_id: 'P1', platform: 'android', app_package: 'com.openai.chatgpt' },
      { event_type: 'text_change_event', timestamp: 11, participant_id: 'P1', platform: 'android', app_package: 'com.openai.chatgpt' },
      { event_type: 'app_open', timestamp: 20, participant_id: 'P1', platform: 'android', app_package: 'com.android.chrome' }
    ]);
    assert.equal(sessions.length, 1);
    assert.equal(sessions[0].app_package, 'com.openai.chatgpt');
    assert.deepEqual(sessions[0].text_change_events, [11]);
    assert.equal(sessions[0].session_end - sessions[0].session_start, 10);
  });

  it('pairs session_start/end and ignores text_change_event outside a session', () => {
    const sessions = pairSessions([
      { event_type: 'text_change_event', timestamp: 1, participant_id: 'P1', platform: 'android', app_package: 'com.openai.chatgpt' },
      { event_type: 'session_start', timestamp: 10, participant_id: 'P1', platform: 'android', app_package: 'com.openai.chatgpt' },
      { event_type: 'text_change_event', timestamp: 11, participant_id: 'P1', platform: 'android', app_package: 'com.openai.chatgpt' },
      { event_type: 'session_end', timestamp: 20, participant_id: 'P1', platform: 'android', app_package: 'com.openai.chatgpt' }
    ]);
    assert.equal(sessions.length, 1);
    assert.deepEqual(sessions[0].text_change_events, [11]);
    assert.deepEqual(sessions[0].text_delete_events, []);
    assert.equal(sessions[0].session_end - sessions[0].session_start, 10);
  });

  it('counts backspace events separately from typing timestamps', () => {
    const result = deriveFromEvents([
      { event_type: 'session_start', timestamp: 0, participant_id: 'P1', platform: 'android', app_package: 'com.openai.chatgpt' },
      { event_type: 'text_change_event', timestamp: 100, participant_id: 'P1', platform: 'android', app_package: 'com.openai.chatgpt' },
      { event_type: 'text_delete_event', timestamp: 150, participant_id: 'P1', platform: 'android', app_package: 'com.openai.chatgpt' },
      { event_type: 'text_change_event', timestamp: 200, participant_id: 'P1', platform: 'android', app_package: 'com.openai.chatgpt' },
      { event_type: 'session_end', timestamp: 1000, participant_id: 'P1', platform: 'android', app_package: 'com.openai.chatgpt' }
    ]);
    const gpt = result.sessions[0];
    assert.equal(gpt.text_change_count, 2);
    assert.equal(gpt.text_delete_count, 1);
    assert.equal(gpt.burst_count, 1);
    assert.equal(result.by_app_package['com.openai.chatgpt'].total_text_deletes, 1);
  });

  it('measures reply wait from last scroll after send tap', () => {
    const result = deriveFromEvents([
      { event_type: 'session_start', timestamp: 0, participant_id: 'P1', platform: 'android', app_package: 'com.openai.chatgpt' },
      { event_type: 'text_change_event', timestamp: 100, participant_id: 'P1', platform: 'android', app_package: 'com.openai.chatgpt' },
      { event_type: 'text_change_event', timestamp: 200, participant_id: 'P1', platform: 'android', app_package: 'com.openai.chatgpt' },
      { event_type: 'tap_event', timestamp: 800, participant_id: 'P1', platform: 'android', app_package: 'com.openai.chatgpt' },
      { event_type: 'scroll_event', timestamp: 1500, participant_id: 'P1', platform: 'android', app_package: 'com.openai.chatgpt' },
      { event_type: 'text_change_event', timestamp: 4000, participant_id: 'P1', platform: 'android', app_package: 'com.openai.chatgpt' },
      { event_type: 'session_end', timestamp: 5000, participant_id: 'P1', platform: 'android', app_package: 'com.openai.chatgpt' }
    ]);
    const gpt = result.sessions[0];
    assert.equal(gpt.tap_count, 1);
    assert.equal(gpt.scroll_count, 1);
    assert.equal(gpt.user_response_latency_ms[0], 2500);
    assert.equal(gpt.user_response_latency_ms_median, 2500);
    assert.ok(gpt.limitations.some((line) => line.includes('not model API latency')));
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

  it('expands an hourly batch document into individual events', () => {
    const events = flattenExport([
      {
        participant_id: 'uid-1',
        study_id: 'TEST-CYB-001',
        platform: 'android',
        uploaded_at: 50,
        events: [
          { timestamp: 10, module: 'llm', event_type: 'session_start', app_package: 'com.openai.chatgpt' },
          { timestamp: 11, module: 'llm', event_type: 'text_change_event', app_package: 'com.openai.chatgpt' }
        ]
      },
      { timestamp: 12, event_type: 'session_end', participant_id: 'uid-1', platform: 'android', app_package: 'com.openai.chatgpt' }
    ]);
    assert.equal(events.length, 3);
    assert.equal(events[0].participant_id, 'uid-1');
    assert.equal(events[0].study_id, 'TEST-CYB-001');
    assert.equal(events[1].event_type, 'text_change_event');
    assert.equal(events[2].event_type, 'session_end');
  });
});
