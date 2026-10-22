'use strict';

const ALLOWED_EVENT_TYPES = new Set([
  'session_start',
  'session_end',
  'keydown',
  'click',
  'pointer_move'
]);
const ALLOWED_BROWSERS = new Set(['chrome', 'firefox']);
const ALLOWED_OS = new Set(['macos', 'windows']);

/**
 * Build a persistable event. Extra fields (URLs, keycodes, titles) are dropped.
 * This is the only shape written to disk.
 */
function createLogEvent({ timestamp, eventType, participantId, os, browser }) {
  if (!ALLOWED_EVENT_TYPES.has(eventType)) {
    throw new Error(`Invalid event_type: ${eventType}`);
  }
  if (!ALLOWED_OS.has(os)) {
    throw new Error(`Invalid os: ${os}`);
  }
  if (!ALLOWED_BROWSERS.has(browser)) {
    throw new Error(`Invalid browser: ${browser}`);
  }
  if (typeof timestamp !== 'number' || !Number.isFinite(timestamp)) {
    throw new Error('timestamp must be a finite number');
  }
  if (!participantId || typeof participantId !== 'string') {
    throw new Error('participant_id is required');
  }

  return {
    timestamp,
    event_type: eventType,
    participant_id: participantId,
    os,
    browser
  };
}

function toNdjsonLine(event) {
  return JSON.stringify({
    timestamp: event.timestamp,
    event_type: event.event_type,
    participant_id: event.participant_id,
    os: event.os,
    browser: event.browser
  });
}

module.exports = {
  createLogEvent,
  toNdjsonLine,
  ALLOWED_EVENT_TYPES
};
