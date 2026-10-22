'use strict';

const fs = require('fs');
const path = require('path');

const DEFAULT_BURST_GAP_MS = 2000;

function readNdjsonDir(logDir) {
  if (!fs.existsSync(logDir)) return [];
  const files = fs.readdirSync(logDir).filter((name) => name.endsWith('.ndjson')).sort();
  const events = [];
  for (const file of files) {
    const text = fs.readFileSync(path.join(logDir, file), 'utf8');
    text.split('\n').forEach((line, index) => {
      const trimmed = line.trim();
      if (!trimmed) return;
      try {
        events.push(JSON.parse(trimmed));
      } catch {
        throw new Error(`Invalid JSON in ${file} line ${index + 1}`);
      }
    });
  }
  return events.sort((a, b) => a.timestamp - b.timestamp);
}

function burstsFromKeydowns(timestamps, gapMs) {
  const sorted = [...timestamps].sort((a, b) => a - b);
  if (sorted.length === 0) return [];
  const bursts = [];
  let current = [sorted[0]];
  for (let i = 1; i < sorted.length; i += 1) {
    if (sorted[i] - sorted[i - 1] < gapMs) current.push(sorted[i]);
    else {
      bursts.push(current);
      current = [sorted[i]];
    }
  }
  bursts.push(current);
  return bursts;
}

function countByType(events) {
  const counts = { keydown: 0, click: 0, pointer_move: 0 };
  for (const event of events) {
    if (counts[event.event_type] !== undefined) counts[event.event_type] += 1;
  }
  return counts;
}

function buildSessions(events, { now = Date.now(), burstGapMs = DEFAULT_BURST_GAP_MS } = {}) {
  const sessions = [];
  const open = new Map();
  const keyOf = (event) => `${event.participant_id}|${event.os}|${event.browser}`;

  for (const event of events) {
    const key = keyOf(event);
    if (event.event_type === 'session_start') {
      open.set(key, {
        participant_id: event.participant_id,
        os: event.os,
        browser: event.browser,
        session_start: event.timestamp,
        events: []
      });
    } else if (event.event_type === 'session_end') {
      const current = open.get(key);
      if (!current) continue;
      current.session_end = event.timestamp;
      current.open = false;
      sessions.push(current);
      open.delete(key);
    } else {
      const current = open.get(key);
      if (current) current.events.push({ event_type: event.event_type, timestamp: event.timestamp });
    }
  }

  for (const current of open.values()) {
    current.session_end = now;
    current.open = true;
    sessions.push(current);
  }

  return sessions.map((session, index) => {
    const counts = countByType(session.events);
    const keydowns = session.events.filter((e) => e.event_type === 'keydown').map((e) => e.timestamp);
    const bursts = burstsFromKeydowns(keydowns, burstGapMs);
    const durationMs = Math.max(0, session.session_end - session.session_start);
    return {
      id: index + 1,
      participant_id: session.participant_id,
      os: session.os,
      browser: session.browser,
      os_browser: `${session.os}/${session.browser}`,
      session_start: session.session_start,
      session_end: session.session_end,
      open: Boolean(session.open),
      duration_ms: durationMs,
      counts,
      event_count: session.events.length,
      burst_count: bursts.length,
      burst_lengths: bursts.map((burst) => burst.length),
      bursts: bursts.map((burst) => ({ start: burst[0], end: burst[burst.length - 1], count: burst.length })),
      events: session.events
    };
  });
}

function snapshotFromLogDir(logDir, options) {
  const events = readNdjsonDir(logDir);
  const sessions = buildSessions(events, options);
  return {
    generated_at: Date.now(),
    event_count: events.length,
    session_count: sessions.length,
    sessions
  };
}

module.exports = {
  readNdjsonDir,
  buildSessions,
  burstsFromKeydowns,
  snapshotFromLogDir,
  DEFAULT_BURST_GAP_MS
};
