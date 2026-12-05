'use strict';

const { describe, it, assert } = require('../native-app/test/harness');
const { decodeFirestoreValue, plainDocument, pageLimit, nextPhase, queryBody } = require('./export-firestore');

describe('firestore export paging', () => {
  it('decodes a timing event and keeps the document name', () => {
    const doc = plainDocument({
      name: 'projects/interoception2026/databases/(default)/documents/users/abc/events/e1',
      fields: {
        timestamp: { integerValue: '1700000000123' },
        event_type: { stringValue: 'text_change_event' },
        module: { stringValue: 'llm' }
      }
    });
    assert.equal(doc.timestamp, 1700000000123);
    assert.equal(doc.event_type, 'text_change_event');
    assert.equal(doc._id, 'e1');
  });

  it('decodes a batch document list', () => {
    const value = decodeFirestoreValue({
      arrayValue: {
        values: [
          { mapValue: { fields: { event_type: { stringValue: 'tap_event' }, timestamp: { integerValue: '5' } } } }
        ]
      }
    });
    assert.equal(value.length, 1);
    assert.equal(value[0].event_type, 'tap_event');
    assert.equal(value[0].timestamp, 5);
  });

  it('keeps each page inside the remaining daily budget', () => {
    assert.equal(pageLimit(40000), 250);
    assert.equal(pageLimit(80), 80);
    assert.equal(pageLimit(0), 0);
  });

  it('walks events, then batches, then user profiles', () => {
    assert.equal(nextPhase('events'), 'batches');
    assert.equal(nextPhase('batches'), 'users');
    assert.equal(nextPhase('users'), 'done');
    const body = queryBody('events', 'projects/p/databases/(default)/documents/users/u/events/e', 250);
    assert.equal(body.structuredQuery.from[0].allDescendants, true);
    assert.equal(body.structuredQuery.startAt.before, false);
    assert.equal(body.structuredQuery.limit, 250);
  });
});
