'use strict';

const { describe, it, assert } = require('./harness');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { createLogEvent, toNdjsonLine } = require('../src/core/schema');
const { NdjsonLogger } = require('../src/logger');
const { startInputHook } = require('../src/keyhook');

describe('privacy: log schema', () => {
  it('persists only timestamp, event_type, participant_id, os, browser', () => {
    const event = createLogEvent({
      timestamp: 123,
      eventType: 'keydown',
      participantId: 'P001',
      os: 'macos',
      browser: 'chrome'
    });
    const parsed = JSON.parse(toNdjsonLine(event));
    assert.deepEqual(Object.keys(parsed).sort(), [
      'browser',
      'event_type',
      'os',
      'participant_id',
      'timestamp'
    ]);
  });

  it('allows click and pointer_move without extra fields', () => {
    for (const eventType of ['click', 'pointer_move']) {
      const parsed = JSON.parse(toNdjsonLine(createLogEvent({
        timestamp: 1,
        eventType,
        participantId: 'P001',
        os: 'macos',
        browser: 'firefox'
      })));
      assert.equal(parsed.event_type, eventType);
      assert.equal('x' in parsed, false);
      assert.equal('y' in parsed, false);
      assert.equal('button' in parsed, false);
    }
  });

  it('rejects unknown event types and extra browser labels', () => {
    assert.throws(() => createLogEvent({
      timestamp: 1, eventType: 'keychar', participantId: 'P001', os: 'macos', browser: 'chrome'
    }));
    assert.throws(() => createLogEvent({
      timestamp: 1, eventType: 'keydown', participantId: 'P001', os: 'linux', browser: 'chrome'
    }));
  });

  it('logger cannot persist a keycode field', () => {
    const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'llm-log-'));
    const logger = new NdjsonLogger({
      logDir: dir,
      flushIntervalMs: 60_000,
      participantId: 'P001',
      os: 'windows'
    });
    logger.start();
    logger.enqueue('keydown', 'firefox', 42);
    logger.stop();
    const files = fs.readdirSync(dir);
    const body = fs.readFileSync(path.join(dir, files[0]), 'utf8');
    const row = JSON.parse(body.trim());
    assert.equal(row.event_type, 'keydown');
    assert.equal('keycode' in row, false);
    assert.equal('key' in row, false);
    assert.equal('url' in row, false);
  });
});

describe('privacy: input hook discards the event object', () => {
  it('forwards only timestamps and never reads payload fields', () => {
    const received = { keydown: [], click: [], pointer_move: [] };
    const fakeHook = {
      started: false,
      handlers: {},
      on(eventName, handler) {
        this.handlers[eventName] = handler;
      },
      start() {
        this.started = true;
      },
      stop() {
        this.started = false;
      }
    };

    const stop = startInputHook(fakeHook, {
      onKeydown: (ts) => received.keydown.push(ts),
      onClick: (ts) => received.click.push(ts),
      onPointerMove: (ts) => received.pointer_move.push(ts),
      pointerMoveMinIntervalMs: 500
    });
    assert.equal(fakeHook.started, true);

    fakeHook.handlers.keydown({ keycode: 65, keychar: 'A' });
    fakeHook.handlers.mousedown({ x: 12, y: 34, button: 1 });
    fakeHook.handlers.mousemove({ x: 12, y: 34 });
    fakeHook.handlers.mousemove({ x: 99, y: 88 });

    assert.equal(received.keydown.length, 1);
    assert.equal(received.click.length, 1);
    assert.equal(received.pointer_move.length, 1);
    assert.equal(typeof received.keydown[0], 'number');
    assert.notEqual(received.click[0], 12);

    const src = fs.readFileSync(path.join(__dirname, '..', 'src', 'keyhook.js'), 'utf8');
    assert.equal(src.includes('keycode'), false);
    assert.equal(src.includes('keychar'), false);
    assert.equal(/\bevent\.x\b/.test(src), false);
    assert.equal(/\bevent\.y\b/.test(src), false);
    stop();
  });
});
