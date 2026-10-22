'use strict';

const fs = require('fs');
const path = require('path');
const { createLogEvent, toNdjsonLine } = require('./core/schema');

class NdjsonLogger {
  constructor({ logDir, flushIntervalMs, participantId, os }) {
    this.logDir = logDir;
    this.flushIntervalMs = flushIntervalMs;
    this.participantId = participantId;
    this.os = os;
    this.buffer = [];
    this.timer = null;
    this.filePath = path.join(logDir, `events-${new Date().toISOString().slice(0, 10)}.ndjson`);
  }

  start() {
    fs.mkdirSync(this.logDir, { recursive: true });
    this.timer = setInterval(() => this.flush(), this.flushIntervalMs);
    if (this.timer.unref) this.timer.unref();
  }

  enqueue(eventType, browser, timestamp = Date.now()) {
    const event = createLogEvent({
      timestamp,
      eventType,
      participantId: this.participantId,
      os: this.os,
      browser
    });
    this.buffer.push(event);
    if (eventType === 'session_start' || eventType === 'session_end') {
      this.flush();
    }
    return event;
  }

  flush() {
    if (this.buffer.length === 0) return;
    const lines = this.buffer.map((event) => toNdjsonLine(event)).join('\n') + '\n';
    this.buffer = [];
    fs.appendFileSync(this.filePath, lines, { encoding: 'utf8' });
  }

  stop() {
    if (this.timer) {
      clearInterval(this.timer);
      this.timer = null;
    }
    this.flush();
  }
}

module.exports = { NdjsonLogger };
