# LLM Timing Collector — Android MVP

The interface follows the device language in English, Simplified Chinese, and
Japanese. On Android 13 or later, the language can also be selected in system
Settings → Apps → LLM Timing Collector → App language.
Use the **Language** button on the login screen or hub to choose Follow system,
English, Simplified Chinese, or Japanese. The choice is saved across restarts.
Event field names and event-type codes remain in English so exports have a stable schema. The MAIA-2
translations are working translations and should be reviewed before using them
for a study protocol.

Privacy-preserving research instrument for **interaction timing** while a consented participant uses the ChatGPT, Claude, or Gemini Android apps.

This is the mobile counterpart of the desktop (macOS + Firefox) collector. Attach this document to the same IRB protocol. The privacy rule is identical: **timestamps and event type only — never content.**

The app is distributed as a **sideloaded APK**. It is not intended for Play Store submission.

---

## What is collected

Firestore documents at `users/{uid}/events/{auto_id}`. Every row has `module` (`llm`, `phone`, `sns`, `maia2`, or `system`) and `participant_id` = Firebase user id.

| Field | Value |
|---|---|
| `timestamp` | Wall-clock ms |
| `module` | Which collector wrote the row |
| `event_type` | e.g. `text_change_event`, `screen_on`, `tap`, `item` |
| `participant_id` | Firebase user id |
| `platform` | always `"android"` |
| `app_package` | Foreground app when known; empty otherwise |
| `n_real` / `n_report` / `duration_ms` / `note` | Optional (MAIA item number/score, session length, source tag) |

```json
{
  "timestamp": 1700000000123,
  "module": "llm",
  "event_type": "text_change_event",
  "participant_id": "FIREBASE_UID",
  "platform": "android",
  "app_package": "com.openai.chatgpt"
}
```

Events are written first to a local Room queue. About once an hour, and when you tap Upload now, the phone writes **one** Firestore document at `users/{uid}/batches/{id}` containing the queued events (split only if that document would pass 400 events or ~700 KB). The profile document is written at sign-in, and again only if the study id in the app changes. After the queue is empty, the hourly job does not call Firestore. If logging has been off for a day, it also stops retrying the profile. Offline periods stay in the local queue until the next upload.

## What is never collected

- Typed characters, prompts, completions, or any `CharSequence` from accessibility events (`getText()`, `getBeforeText()`, or event stringification)
- Which key was pressed (keycode, character). Key filtering is off (`canRequestFilterKeyEvents=false`), so other keys are never delivered. Backspace is inferred only from integer `removedCount` / `addedCount` on `TYPE_VIEW_TEXT_CHANGED` (removed > 0 and added == 0) and stored as `text_delete_event`
- Clipboard contents (`getPrimaryClip` is never called). Copy is a clipboard-changed callback while a study app is in front; paste is that callback plus `addedCount > 0` within 20s
- Tap coordinates, view IDs, content descriptions, or scroll offsets. `tap_event` / `scroll_event` are timestamps only
- Screenshots, view hierarchy, view IDs, window titles
- Accessibility events from any app outside the package allowlist (the handler reads `packageName` first and returns; non-allowlisted window-state is used only to emit `session_end`. Typed-text fields are never read. Service metadata sets `canRetrieveWindowContent=false`. `packageNames` is omitted so the OS still delivers the window-state event when the user leaves a target app; without that, `session_end` would not fire until screen-off.)
- Anything while the in-app **Start logging** toggle is off, even if the OS accessibility permission remains granted

`TYPE_VIEW_TEXT_CHANGED` includes text by default. The handler reads **only** `event.getEventTime()` plus integer `removedCount`/`addedCount`. A source comment on that line exists specifically to stop a future edit from storing content.

---

## Target packages (verify before a study wave)

| App | Application ID | How verified |
|---|---|---|
| ChatGPT | `com.openai.chatgpt` | Google Play `?id=` ([store listing](https://play.google.com/store/apps/details?id=com.openai.chatgpt)) |
| Claude | `com.anthropic.claude` | Google Play `?id=` ([store listing](https://play.google.com/store/apps/details?id=com.anthropic.claude)) |
| Gemini | `com.google.android.apps.bard` | Google Play `?id=` (the Gemini Android app still uses the former Bard ID) |

This environment had no participant device attached, so packages were **not** confirmed with `adb` here. Before locking a protocol, install the three apps on a study phone and run:

```bash
adb shell pm list packages | grep -E 'openai|anthropic|bard|gemini'
```

If a vendor build uses a different ID, update `Allowlist.kt` (and the comment list in `res/xml/accessibility_service_config.xml`) together. Do not broaden the filter to catch “similar” packages.

The accessibility metadata does **not** set `android:packageNames` to those IDs. If it did, Android would not notify the service when the user opened the launcher or another non-study app, and `session_end` on background would not work. The allowlist in `onAccessibilityEvent` is the privacy gate.

---

## Participant setup

Logging starts **paused**. Accessibility cannot be granted by a runtime dialog.

### 1. Install the debug APK (sideload)

Android Studio → Open `android-app/` → replace `app/google-services.json` with the lab Firebase file → **Build > Build Bundle(s) / APK(s) > Build APK(s)**. Or:

```bash
cd android-app
# create local.properties with sdk.dir=/path/to/Android/sdk
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

On the phone: allow install from the transfer app, then open **LLM Timing Collector**.

### 2. Participant ID

Enter the study ID once and tap **Save participant ID**. The field locks after the first save so it cannot be overwritten by accident.

### 3. Enable the accessibility service

Tap **Open Accessibility settings**. Android opens system Settings; the app cannot flip the switch itself.

Then:

1. If you see categories, tap **Installed apps** (Samsung: **Installed apps** / **Downloaded apps**).
2. Tap **LLM Timing Collector**.
3. Turn the service **On**.
4. Read the system warning, tap **Allow**.
5. Return to the app. Status should read **Accessibility service: enabled**.

![Step 1: Accessibility list — tap Installed apps](docs/android-a11y-settings-list.png)

![Step 2: Turn the service on, then Allow](docs/android-a11y-service-toggle.png)

OEM skins rename these screens. The in-app instruction text matches the Pixel/stock flow; on Samsung look under Settings → Accessibility → Installed apps.

### 4. Exclude from battery optimization

Tap **Allow unrestricted battery** and choose **Allow** / **Don’t optimize**.

![Step 3: Allow unrestricted battery](docs/android-battery-exclusion.png)

Without this, Xiaomi/MIUI, Samsung, and Huawei skins often kill accessibility services with no error in our UI.

**Samsung extra step:** Settings → Battery → Background usage limits → Never sleeping apps → add **LLM Timing Collector**.

**Xiaomi extra step:** enable Autostart for this app; set Battery saver to no restrictions.

The home screen warns if battery optimization is still enabled for this app.

### 5. Start logging

Flip **Start logging** on. Status **Logging: Active** means both the OS service is on and the in-app toggle is on.

Participants can pause with the same toggle **without** revoking the accessibility permission. While paused, the service still receives OS events but records nothing.

If the OS kills the service, the start/stop preference is kept. Re-enable the accessibility service (step 3) to resume; the app will not silently stay off with no explanation — status becomes **Logging: Not enabled (accessibility service is off …)**.

---

## Firebase

1. Copy `app/google-services.json.example` to `app/google-services.json` and replace it with the lab project file from Firebase Console (Android app ID `research.llmtiming.android`).
2. Enable **Email/Password** Authentication (Anonymous is not used).
3. Deploy `firestore.rules` from this folder.

User profiles are `users/{uid}` (`email`, `created_at`, `study_id`). New uploads are create-only batch documents at `users/{uid}/batches/{batchId}`: `participant_id`, `study_id`, `platform`, `uploaded_at`, and an `events` list of the same timing fields as before (`timestamp`, `module`, `event_type`, `app_package`, and optional scores, duration, `note`). Older builds still write one document per event at `users/{uid}/events/{eventId}`. Deploy `firestore.rules` before installing a build that writes batches. Sign-in and upload use HTTPS to Identity Toolkit and Firestore (no Google Play services). Lab exports use the Firebase Admin / Console path (bypasses client rules). `analysis/derive-android.js` expands a batch document back into individual events.

Do not commit a real `google-services.json`.

---

## Build APKs with GitHub Actions

Once the workflow is on the default branch, open **Actions → Build Android
APKs → Run workflow** in GitHub. The optional `version_name` and `version_code`
inputs apply to both APKs; leave them blank to use the Gradle defaults. Increase
`version_code` for releases that update an installed build. Download the debug
and signed release APKs from the run's **Artifacts** section.

In **Settings → Secrets and variables → Actions**, configure:

| Name | Type | Value |
|---|---|---|
| `ANDROID_KEYSTORE_BASE64` | Secret | Base64 of the release keystore file |
| `ANDROID_KEYSTORE_PASSWORD` | Secret | Keystore password, without surrounding quotes |
| `ANDROID_KEY_ALIAS` | Variable | Alias of the release key |
| `ANDROID_KEY_PASSWORD` | Secret | Required only if the key password differs from the keystore password |
| `ANDROID_GOOGLE_SERVICES_JSON` | Secret | Optional: contents of the lab's `google-services.json`. Without it, both builds use the example config and won't connect to the lab Firebase project. |

Use the same release key as previous releases so Android can install updates
over them. To encode the keystore on Windows, run
`[Convert]::ToBase64String([IO.File]::ReadAllBytes("C:\path\to\release.jks"))`
in PowerShell. On macOS or Linux, run `base64 < release.jks`. Keep the keystore
and its Base64 value out of Git.

---

## Derived features (off-device)

Same definitions as the desktop tool. Compute on a Firebase export, not on the phone.

```bash
node analysis/derive-android.js --input path/to/export.json --output derived-android.json --burst-gap-ms 2000
```

Input may be a JSON array, NDJSON, or a directory of those files.

| Feature | Definition | Caveat |
|---|---|---|
| Session duration | `session_end - session_start` per `app_package` (also UsageStats foreground time for SNS/phone) | Includes idle time in the foregrounded app |
| Prompt frequency proxy | bursts/min (gap under 2s = same burst) | `text_change_event` is not 1:1 with keystrokes; some editors batch events |
| Prompt length proxy | text-change-event count within a burst | Not character count; backspaces are `text_delete_event`, not subtracted from burst length |
| Typo proxy | `text_delete_event` count (backspace/delete) | Not Levenshtein; autocorrect replacements are not counted |
| Copy / paste | `clipboard_copy` / `clipboard_paste` | Clip text is never read; paste needs a clipboard-changed callback in the last 20s |
| User response latency | last scroll after a send tap (or the tap) → next typing burst | **Not** model API latency; send is inferred from a tap after typing |
| Inter-message interval | end of burst *i* → start of burst *i+1* | Mixes model time, reading, and typing; prefer the latency proxy above |
| SNS taps / scrolls | `tap` / `scroll` in the local study log | Counts only; no coordinates or feed content |

---

## OEM test matrix (required before a study wave)

Background killing differs by skin more than any likely code bug. Test **at least**:

| Device | What to confirm |
|---|---|
| Stock Android / Pixel | Accessibility stays on overnight; sessions continue after screen off/on; uploads after airplane mode |
| Samsung One UI **or** Xiaomi/MIUI | Same, **and** after “Put unused apps to sleep” defaults; confirm the extra battery steps above |

Procedure on each device: enable service + battery exclusion + Start logging → use ChatGPT for ~30s of typing → Home → lock 10 minutes → reopen ChatGPT → confirm `session_start` / `text_change_event` / `session_end` in Firestore (or pending count then **Upload queued events now**). Repeat with logging paused: **zero** new documents.

This workspace could not run that matrix (no Android SDK / `adb` / participant phones).

---

## Layout

```
android-app/                 Android Studio project (debug APK)
  app/src/main/.../TimingAccessibilityService.kt
  firestore.rules
  docs/                      Setup screenshots for IRB
analysis/derive-android.js   Off-device burst / IMI metrics
```

## IRB risk summary

| Risk | Mitigation |
|---|---|
| Accidental capture of typed text | Never call `getText()` / CharSequence APIs; Room/Firestore schema has no text field; rules reject extra keys on each document. A batch document's event list is built only from those timing fields before upload |
| Events from banking / messaging apps | `packageNames` metadata + `Allowlist.contains` before any other handling |
| Over-collection | Default logging off; in-app pause independent of the OS grant |
| Silent data loss | Battery-optimization warning; restore start/stop preference if the service is killed |
| Identifiability | Study `participant_id` only; anonymous Firebase Auth |
| Misinterpretation | Burst/IMI limits documented above |

**Not in this MVP:** Play Store, content capture, view trees, screenshots, non-allowlisted apps, on-device derived metrics.
