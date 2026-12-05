'use strict';

const fs = require('fs');
const path = require('path');

const DEFAULT_BURST_GAP_MS = 2000;

function parseArgs(argv) {
  const args = {
    input: null,
    output: null,
    burstGapMs: DEFAULT_BURST_GAP_MS
  };
  for (let i = 2; i < argv.length; i += 1) {
    const key = argv[i];
    const val = argv[i + 1];
    if (key === '--input') args.input = val;
    if (key === '--output') args.output = val;
    if (key === '--burst-gap-ms') args.burstGapMs = Number(val);
  }
  return args;
}

function readEventsFile(filePath) {
  const text = fs.readFileSync(filePath, 'utf8').trim();
  if (!text) return [];
  if (filePath.endsWith('.ndjson') || text.includes('\n{')) {
    return text.split('\n').map((line) => line.trim()).filter(Boolean).map((line, index) => {
      try {
        return JSON.parse(line);
      } catch {
        throw new Error(`Invalid JSON on line ${index + 1} of ${filePath}`);
      }
    });
  }
  const parsed = JSON.parse(text);
  return flattenExport(parsed);
}

function expandDoc(doc) {
  if (!doc || typeof doc !== 'object' || Array.isArray(doc)) return [];
  if (Array.isArray(doc.events)) {
    return doc.events.flatMap((child) => expandDoc(child).map((event) => ({
      participant_id: doc.participant_id,
      study_id: doc.study_id,
      platform: doc.platform || 'android',
      ...event
    })));
  }
  if (doc.event_type) return [doc];
  return [];
}

function flattenExport(parsed) {
  if (Array.isArray(parsed)) return parsed.flatMap(expandDoc);
  if (parsed && typeof parsed === 'object') {
    const direct = expandDoc(parsed);
    if (direct.length) return direct;
    const out = [];
    for (const value of Object.values(parsed)) {
      if (Array.isArray(value)) out.push(...value.flatMap(expandDoc));
      else out.push(...expandDoc(value));
    }
    return out;
  }
  return [];
}

function collectInputFiles(inputPath) {
  const stat = fs.statSync(inputPath);
  if (stat.isDirectory()) {
    return fs.readdirSync(inputPath)
      .filter((name) => name.endsWith('.ndjson') || name.endsWith('.json'))
      .map((name) => path.join(inputPath, name))
      .sort();
  }
  return [inputPath];
}

function pairSessions(events) {
  const sessions = [];
  const open = new Map();
  const keyOf = (event) => `${event.participant_id}|${event.app_package || event.platform}`;

  for (const event of events) {
    const key = keyOf(event);
    if (event.event_type === 'app_open') {
      for (const current of open.values()) {
        current.session_end = event.timestamp;
        sessions.push(current);
      }
      open.clear();
      open.set(key, {
        participant_id: event.participant_id,
        platform: event.platform || 'android',
        app_package: event.app_package,
        session_start: event.timestamp,
        text_change_events: [],
        text_delete_events: [],
        clipboard_copy_events: [],
        clipboard_paste_events: [],
        tap_events: [],
        scroll_events: []
      });
    } else if (event.event_type === 'session_start') {
      open.set(key, {
        participant_id: event.participant_id,
        platform: event.platform || 'android',
        app_package: event.app_package,
        session_start: event.timestamp,
        text_change_events: [],
        text_delete_events: [],
        clipboard_copy_events: [],
        clipboard_paste_events: [],
        tap_events: [],
        scroll_events: []
      });
    } else if (event.event_type === 'text_change_event') {
      const current = open.get(key);
      if (current) current.text_change_events.push(event.timestamp);
    } else if (event.event_type === 'text_delete_event') {
      const current = open.get(key);
      if (current) current.text_delete_events.push(event.timestamp);
    } else if (event.event_type === 'clipboard_copy') {
      const current = open.get(key);
      if (current) current.clipboard_copy_events.push(event.timestamp);
    } else if (event.event_type === 'clipboard_paste') {
      const current = open.get(key);
      if (current) current.clipboard_paste_events.push(event.timestamp);
    } else if (event.event_type === 'tap_event') {
      const current = open.get(key);
      if (current) current.tap_events.push(event.timestamp);
    } else if (event.event_type === 'scroll_event') {
      const current = open.get(key);
      if (current) current.scroll_events.push(event.timestamp);
    } else if (event.event_type === 'session_end' || event.event_type === 'app_close') {
      const current = open.get(key);
      if (!current) continue;
      current.session_end = event.timestamp;
      sessions.push(current);
      open.delete(key);
    }
  }
  return sessions;
}

function burstsFromTimestamps(timestamps, gapMs) {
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

function userResponseLatencies(session, burstGapMs) {
  const events = [];
  (session.text_change_events || []).forEach((t) => events.push({ t, kind: 'burst' }));
  (session.clipboard_paste_events || []).forEach((t) => events.push({ t, kind: 'burst' }));
  (session.tap_events || []).forEach((t) => events.push({ t, kind: 'tap' }));
  (session.scroll_events || []).forEach((t) => events.push({ t, kind: 'scroll' }));
  events.sort((a, b) => a.t - b.t);
  const samples = [];
  let burstEnd = null;
  const taps = [];
  const scrolls = [];
  function closeIfNext(nextT) {
    if (burstEnd == null) return;
    const tap = [...taps].reverse().find((x) => x > burstEnd && x < nextT);
    const after = tap != null ? tap : burstEnd;
    const scroll = [...scrolls].reverse().find((x) => x > after && x < nextT);
    if (scroll != null) samples.push({ waitMs: nextT - scroll, via: 'scroll' });
    else if (tap != null) samples.push({ waitMs: nextT - tap, via: 'tap' });
  }
  for (const event of events) {
    if (event.kind === 'burst') {
      if (burstEnd != null && event.t - burstEnd >= burstGapMs) {
        closeIfNext(event.t);
        taps.length = 0;
        scrolls.length = 0;
      }
      burstEnd = event.t;
    } else if (event.kind === 'tap') {
      if (burstEnd != null) taps.push(event.t);
    } else if (event.kind === 'scroll') {
      if (burstEnd != null) scrolls.push(event.t);
    }
  }
  return samples;
}

function deriveSession(session, burstGapMs) {
  const durationMs = session.session_end - session.session_start;
  const durationSec = durationMs / 1000;
  const bursts = burstsFromTimestamps(session.text_change_events, burstGapMs);
  const burstLengths = bursts.map((burst) => burst.length);
  const intervals = [];
  for (let i = 1; i < bursts.length; i += 1) {
    intervals.push(bursts[i][0] - bursts[i - 1][bursts[i - 1].length - 1]);
  }
  const latencies = userResponseLatencies(session, burstGapMs);
  const latencyMs = latencies.map((sample) => sample.waitMs);
  const latencyMedian = latencyMs.length ? latencyMs.slice().sort((a, b) => a - b)[Math.floor(latencyMs.length / 2)] : null;

  return {
    participant_id: session.participant_id,
    platform: session.platform,
    app_package: session.app_package,
    session_start: session.session_start,
    session_end: session.session_end,
    session_duration_ms: durationMs,
    text_change_count: session.text_change_events.length,
    text_delete_count: (session.text_delete_events || []).length,
    clipboard_copy_count: (session.clipboard_copy_events || []).length,
    clipboard_paste_count: (session.clipboard_paste_events || []).length,
    tap_count: (session.tap_events || []).length,
    scroll_count: (session.scroll_events || []).length,
    burst_count: bursts.length,
    prompt_frequency_proxy_per_min: durationSec > 0 ? (bursts.length / durationSec) * 60 : 0,
    prompt_length_proxy: burstLengths,
    prompt_length_proxy_mean: burstLengths.length
      ? burstLengths.reduce((a, b) => a + b, 0) / burstLengths.length
      : 0,
    inter_message_interval_ms: intervals,
    inter_message_interval_ms_mean: intervals.length
      ? intervals.reduce((a, b) => a + b, 0) / intervals.length
      : null,
    user_response_latency_ms: latencyMs,
    user_response_latency_ms_median: latencyMedian,
    limitations: [
      'Burst length is a text-change-event-count proxy, not character count. Backspace is a separate text_delete_event count, not Levenshtein typo detection.',
      'Android TYPE_VIEW_TEXT_CHANGED is not 1:1 with keystrokes; some editors batch or skip events.',
      'Inter-message interval conflates model latency, reading time, and user reply latency; it is not a clean response-latency measure.',
      'User-response latency is time from last scroll after a send tap (or the tap if no scroll) to the next typing burst. It is not model API latency.'
    ]
  };
}

function summarizeByApp(derivedSessions) {
  const groups = {};
  for (const session of derivedSessions) {
    const key = session.app_package;
    if (!groups[key]) {
      groups[key] = {
        app_package: key,
        session_count: 0,
        total_duration_ms: 0,
        total_bursts: 0,
        total_text_changes: 0,
        total_text_deletes: 0,
        total_taps: 0,
        total_scrolls: 0,
        total_copies: 0,
        total_pastes: 0
      };
    }
    groups[key].session_count += 1;
    groups[key].total_duration_ms += session.session_duration_ms;
    groups[key].total_bursts += session.burst_count;
    groups[key].total_text_changes += session.text_change_count;
    groups[key].total_text_deletes += session.text_delete_count;
    groups[key].total_taps += session.tap_count;
    groups[key].total_scrolls += session.scroll_count;
    groups[key].total_copies += session.clipboard_copy_count;
    groups[key].total_pastes += session.clipboard_paste_count;
  }
  return groups;
}

function deriveFromEvents(events, burstGapMs = DEFAULT_BURST_GAP_MS) {
  const sessions = pairSessions(events).map((session) => deriveSession(session, burstGapMs));
  return {
    burst_gap_ms: burstGapMs,
    sessions,
    by_app_package: summarizeByApp(sessions)
  };
}

function main() {
  const args = parseArgs(process.argv);
  const input = args.input;
  if (!input || !fs.existsSync(input)) {
    console.error('Usage: node analysis/derive-android.js --input <export.json|dir> [--output out.json] [--burst-gap-ms 2000]');
    process.exit(1);
  }
  const files = collectInputFiles(input);
  const events = files.flatMap(readEventsFile).sort((a, b) => a.timestamp - b.timestamp);
  const result = deriveFromEvents(events, args.burstGapMs);
  const json = JSON.stringify(result, null, 2);
  if (args.output) {
    fs.mkdirSync(path.dirname(args.output), { recursive: true });
    fs.writeFileSync(args.output, json + '\n');
    console.log(`Wrote ${args.output}`);
  } else {
    process.stdout.write(json + '\n');
  }
}

if (require.main === module) {
  main();
}

module.exports = {
  pairSessions,
  burstsFromTimestamps,
  userResponseLatencies,
  deriveSession,
  deriveFromEvents,
  flattenExport,
  DEFAULT_BURST_GAP_MS
};
