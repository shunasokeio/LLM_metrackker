# LLM Timing Collector (v1)

Privacy-preserving research instrument for **interaction timing** while a consented participant uses ChatGPT, Claude, or Gemini.

**v1 supported setup: macOS + Firefox only.** Chrome and Windows are out of scope for this version.

This document can be attached to an IRB protocol.

---

## Quick start (your machine)

1. `npm run setup`
2. Set `participant_id` in `native-app/config.json`
3. `npm start` — grant **Accessibility** if asked, then quit and reopen
4. Menu bar icon → **Start logging** (starts paused)
5. Firefox → `about:debugging#/runtime/this-firefox` → **Load Temporary Add-on** → `extension/build/firefox/manifest.json`
6. Use ChatGPT / Claude / Gemini in that Firefox window

Temporary add-ons unload when Firefox quits; reload after restart.

---

## What is collected

| Field | When |
|---|---|
| `timestamp` | session start/end; each gated keydown |
| `event_type` | `session_start`, `session_end`, `keydown` |
| `participant_id` | every line (from config) |
| `os` | `macos` |
| `browser` | `firefox` |

```json
{"timestamp": 1700000000123, "event_type": "keydown", "participant_id": "P001", "os": "macos", "browser": "firefox"}
```

Logs: `native-app/data/events-YYYY-MM-DD.ndjson` (flush every 5s; session edges flush immediately).

**Android (sideload APK, Firebase):** see [`android-app/README.md`](android-app/README.md). Same IRB constraint (timing only, never content). Events are `{timestamp, event_type, participant_id, platform: "android", app_package}` with `text_change_event` instead of `keydown`, plus `text_delete_event`, `clipboard_copy`/`clipboard_paste`, and `tap_event`/`scroll_event`. Analyze with `node analysis/derive-android.js`.

## What is never collected

- Which key was pressed (keycode, character, modifiers) — including in debug/dev mode
- DOM, page text, prompts, completions, screenshots, clipboard
- Window titles
- Full URLs on disk (hostname is used in RAM for gating, then dropped)
- Anything while the gate is false (other apps, other sites, Chrome, unfocused Firefox, logging paused)

A global keydown hook is required because the extension has **no content scripts**. The hook is OS-wide; the payload is discarded immediately and a timestamp is written only after gating. **Enter vs Shift+Enter cannot be distinguished** without DOM access.

---

## Gating (collection time)

Persist a keydown timestamp only when **all** are true:

1. **Start logging** is on in the menu bar
2. Foreground app is **Firefox** (`Firefox` / `org.mozilla.firefox` — not window title)
3. The Firefox extension reports an allowlisted hostname: `chatgpt.com`, `claude.ai`, `gemini.google.com`
4. That Firefox window is focused
5. The extension report is less than 15s old

Chrome in the foreground never opens the gate in v1. Switching away from Firefox, leaving an allowlisted tab, pausing, or unfocusing ends the session (`session_end`).

---

## Native app (macOS)

Node.js, not Python. Dependencies live in `native-app/node_modules` (the Node equivalent of a venv). Electron 33 bundles its own Node 20.

```bash
npm run setup
npm start
```

**Accessibility:** System Settings → Privacy & Security → Accessibility → enable **LLM Timing Collector** (or **Electron** when running from source) → quit and reopen. The app checks this at startup. Without it, no timestamps are recorded.

Menu bar: Start/Stop logging, open data folder, open config, setup instructions, quit.

---

## Firefox extension (not for store distribution)

No content scripts. No DOM injection. It only POSTs `{url, isWindowFocused, timestamp, browser: "firefox"}` to `http://127.0.0.1:8765/tab-state`.

Load: `extension/build/firefox/` via **Load Temporary Add-on**.

Permissions: `tabs`, `activeTab`, plus loopback `host_permissions` for `127.0.0.1:8765` / `localhost:8765` so it can talk to the collector — **not** permission to read LLM page content.

The popup shows whether the collector is running, whether logging is started, and whether the gate is recording.

Chrome manifests remain in the repo for a later version; v1 does not build or load them.

---

## Derived features (after collection)

```bash
node analysis/derive.js --input native-app/data --output native-app/data/derived.json --burst-gap-ms 2000
```

| Feature | Definition | Caveat |
|---|---|---|
| Session duration | `session_end - session_start` | Includes idle time inside the gate |
| Prompt frequency proxy | bursts/min (gap under 2s = same burst) | Approximates a new message after a longer gap |
| Prompt length proxy | keydowns per burst | Ignores backspaces/edits |
| Inter-message interval | end of burst *i* → start of burst *i+1* | **Not** response latency — mixes model time, reading, and typing |

---

## v1 test checklist (Firefox + macOS)

```bash
npm test
```

Manual:

- Accessibility granted; tray **Start logging**
- Firefox focused on chatgpt.com / claude.ai / gemini.google.com → popup **Currently recording: yes**; typing writes `keydown` lines
- Switch to another Mac app → `session_end` and no further keydowns
- Firefox on a non-allowlist site → no keydowns
- Chrome on ChatGPT (Firefox in background) → no keydowns
- Logging paused → no lines

---

## Layout

```
native-app/     Electron collector (menu bar)
extension/      Firefox add-on source → build/firefox
android-app/    Android AccessibilityService collector (Firebase)
analysis/       Post-hoc burst metrics (desktop + Android)
```

## IRB risk summary

| Risk | Mitigation |
|---|---|
| Accidental keylogging of passwords | Payload never stored; persist only while Firefox + allowlist + focus + started |
| Page content leakage | No content scripts; titles unused; URLs reduced to hostname in RAM |
| Over-collection | Default paused; allowlist; stale-report timeout; Chrome ignored |
| Identifiability | Study `participant_id` only |
| Misinterpretation | Burst/IMI limits documented above |

Local files only. No remote telemetry.

**Not in v1:** Chrome, Windows, Safari, Edge, DOM inspection, message content.

Android APK (sideload, Firebase) is a separate instrument; see [`android-app/README.md`](android-app/README.md).
