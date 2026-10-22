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

function readNdjson(filePath) {
  const text = fs.readFileSync(filePath, 'utf8');
  return text.split('\n').map((line) => line.trim()).filter(Boolean).map((line, index) => {
    try {
      return JSON.parse(line);
    } catch {
      throw new Error(`Invalid JSON on line ${index + 1} of ${filePath}`);
    }
  });
}

function collectInputFiles(inputPath) {
  const stat = fs.statSync(inputPath);
  if (stat.isDirectory()) {
    return fs.readdirSync(inputPath)
      .filter((name) => name.endsWith('.ndjson'))
      .map((name) => path.join(inputPath, name))
      .sort();
  }
  return [inputPath];
}

function pairSessions(events) {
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
        keydowns: []
      });
    } else if (event.event_type === 'keydown') {
      const current = open.get(key);
      if (current) current.keydowns.push(event.timestamp);
    } else if (event.event_type === 'session_end') {
      const current = open.get(key);
      if (!current) continue;
      current.session_end = event.timestamp;
      sessions.push(current);
      open.delete(key);
    }
  }
  return sessions;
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

function deriveSession(session, burstGapMs) {
  const durationMs = session.session_end - session.session_start;
  const durationSec = durationMs / 1000;
  const bursts = burstsFromKeydowns(session.keydowns, burstGapMs);
  const burstLengths = bursts.map((burst) => burst.length);
  const intervals = [];
  for (let i = 1; i < bursts.length; i += 1) {
    intervals.push(bursts[i][0] - bursts[i - 1][bursts[i - 1].length - 1]);
  }

  return {
    participant_id: session.participant_id,
    os: session.os,
    browser: session.browser,
    os_browser: `${session.os}/${session.browser}`,
    session_start: session.session_start,
    session_end: session.session_end,
    session_duration_ms: durationMs,
    keydown_count: session.keydowns.length,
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
    limitations: [
      'Burst length is a keystroke-count proxy and does not account for backspaces or edits.',
      'Enter-to-send vs Shift+Enter newline cannot be distinguished without DOM access.',
      'Inter-message interval conflates model latency, reading time, and user reply latency; it is not a clean response-latency measure.'
    ]
  };
}

function summarizeByOsBrowser(derivedSessions) {
  const groups = {};
  for (const session of derivedSessions) {
    const key = session.os_browser;
    if (!groups[key]) {
      groups[key] = {
        os_browser: key,
        session_count: 0,
        total_duration_ms: 0,
        total_bursts: 0,
        total_keydowns: 0
      };
    }
    groups[key].session_count += 1;
    groups[key].total_duration_ms += session.session_duration_ms;
    groups[key].total_bursts += session.burst_count;
    groups[key].total_keydowns += session.keydown_count;
  }
  return groups;
}

function deriveFromEvents(events, burstGapMs = DEFAULT_BURST_GAP_MS) {
  const sessions = pairSessions(events).map((session) => deriveSession(session, burstGapMs));
  return {
    burst_gap_ms: burstGapMs,
    sessions,
    by_os_browser: summarizeByOsBrowser(sessions)
  };
}

function main() {
  const args = parseArgs(process.argv);
  const input = args.input || path.join(__dirname, '..', 'native-app', 'data');
  if (!fs.existsSync(input)) {
    console.error(`Input not found: ${input}`);
    process.exit(1);
  }
  const files = collectInputFiles(input);
  const events = files.flatMap(readNdjson).sort((a, b) => a.timestamp - b.timestamp);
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
  burstsFromKeydowns,
  deriveSession,
  deriveFromEvents,
  DEFAULT_BURST_GAP_MS
};
