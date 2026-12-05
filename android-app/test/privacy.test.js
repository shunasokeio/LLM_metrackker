'use strict';

const fs = require('fs');
const path = require('path');
const { describe, it, assert } = require('../../native-app/test/harness');

const root = path.join(__dirname, '..');

function read(rel) {
  return fs.readFileSync(path.join(root, rel), 'utf8');
}

describe('android privacy constraints', () => {
  it('never reads AccessibilityEvent text/CharSequence APIs in the service', () => {
    const src = read('app/src/main/java/research/llmtiming/android/TimingAccessibilityService.kt');
    assert.equal(/event\.getText/.test(src), false);
    assert.equal(/event\.getBeforeText/.test(src), false);
    assert.equal(/event\.text\b/.test(src), false);
    assert.equal(/event\.beforeText/.test(src), false);
    assert.equal(/toString\(\s*event/.test(src), false);
    assert.ok(src.includes('Only the event time is used'));
    assert.ok(src.includes('event.eventTime'));
    assert.ok(src.includes('removedCount'));
    assert.ok(src.includes('addedCount'));
    assert.equal(/onKeyEvent/.test(src), false);
    assert.equal(/KeyEvent/.test(src), false);
    assert.equal(/KEYCODE_/.test(src), false);
    assert.equal(/getPrimaryClip/.test(src), false);
    assert.equal(/coerceToText/.test(src), false);
    assert.equal(/getSource/.test(src), false);
    assert.equal(/contentDescription/.test(src), false);
    assert.equal(/scrollX/.test(src), false);
    assert.equal(/scrollY/.test(src), false);
  });

  it('ignores overlay packages and never reads text', () => {
    const src = read('app/src/main/java/research/llmtiming/android/TimingAccessibilityService.kt');
    assert.ok(src.includes('OverlayPackages.isOverlay'));
    assert.ok(src.indexOf('isTypingSignal') < src.indexOf('OverlayPackages.isOverlay'));
    assert.ok(src.includes('appPackage = pkg'));
  });

  it('persists only the five timing fields', () => {
    const src = read('app/src/main/java/research/llmtiming/android/EventRecord.kt');
    assert.ok(src.includes('"timestamp" to timestamp'));
    assert.ok(src.includes('"event_type" to eventType'));
    assert.ok(src.includes('"participant_id" to participantId'));
    assert.ok(src.includes('"platform" to platform'));
    assert.ok(src.includes('"app_package" to appPackage'));
    assert.equal(/"text"/.test(src), false);
    assert.equal(/content/.test(src), false);
  });

  it('uploads under an anonymous auth uid, never email', () => {
    const src = read('app/src/main/java/research/llmtiming/android/sync/FirebaseUploader.kt');
    const rest = read('app/src/main/java/research/llmtiming/android/sync/FirebaseRest.kt');
    const login = read('app/src/main/java/research/llmtiming/android/study/LoginActivity.kt');
    assert.ok(login.includes('signInAnonymous'));
    assert.ok(src.includes('ownedBy(it, tokens.uid)'));
    assert.ok(src.includes('"module" to module'));
    assert.ok(src.includes('"study_id" to'));
    assert.ok(rest.includes('users/$uid/batches/'));
    assert.equal(/"email" to email/.test(rest), false);
    assert.equal(/collection\("study"\)/.test(src), false);
  });

    it('does not request window content in the accessibility metadata', () => {
        const xml = read('app/src/main/res/xml/accessibility_service_config.xml');
        assert.ok(xml.includes('android:canRetrieveWindowContent="false"'));
        assert.ok(xml.includes('android:canRequestFilterKeyEvents="false"'));
        assert.ok(xml.includes('com.openai.chatgpt'));
        assert.ok(xml.includes('com.anthropic.claude'));
        assert.ok(xml.includes('com.google.android.apps.bard'));
        assert.equal(/android:packageNames=/.test(xml), false);
    });
});
