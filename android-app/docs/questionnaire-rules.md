# Questionnaire rules (MAIA-2)

What the Android app does, read from the code. Each rule links to the line
that implements it and names the unit test that covers it, if there is one.
Times are the phone's local time.

## A. Forms

A1. There are two forms:
- the **morning form**: the full MAIA-2, 37 items, scale 1 Never … 5 Always
- the **8-item form**: one item per domain, scale 1 Not at all … 5 Very strong

A2. Each form has one attention check at a random position: "Often" on the
morning form, "3" on the 8-item form. Item order is shuffled each time.
[Maia2Activity.kt:132](../app/src/main/java/research/llmtiming/android/study/Maia2Activity.kt#L132),
[:341](../app/src/main/java/research/llmtiming/android/study/Maia2Activity.kt#L341)

## B. One prompt per hour

B1. The day has 13 one-hour slots: 09:00–09:59 (morning form) and 10:00–21:59
(12 hourly slots). Nothing is sent before 09:00 or after 21:59. A new day
starts at local midnight with nothing sent and nothing done.
[MaiaPrompts.kt:126](../app/src/main/java/research/llmtiming/android/study/MaiaPrompts.kt#L126)
— test `MaiaScheduleTest.slotsAreTheHoursNineToTwentyOne`

B2. **Each slot gets at most one regular prompt, at a random time within its
hour.** An hour can also get one extensive-use prompt (D), so at most two
prompts in an hour.
[MaiaSchedule.kt:53](../app/src/main/java/research/llmtiming/android/study/MaiaSchedule.kt#L53)
— test `randomTimeStaysInItsHourAndThirtyMinutesAfterTheLastPrompt`, `randomTimesAreSpreadOverTheHour`

B3. **A regular prompt comes at least 30 minutes after the previous prompt**
of either kind. (Extensive-use prompts do not wait; see D3.) The next hour's
random time is chosen only after the previous prompt has gone out, starting no
earlier than 30 minutes after it. The previous prompt is at
most in the hour before, so at least half of each hour is always left to
choose from. Example: a prompt at
10:58 means the 11:00 hour's prompt comes between 11:28 and 11:59.
[MaiaScheduler.kt:31](../app/src/main/java/research/llmtiming/android/study/MaiaScheduler.kt#L31),
[MaiaSchedule.kt:28](../app/src/main/java/research/llmtiming/android/study/MaiaSchedule.kt#L28)
— same test as B2

B4. **A prompt can be answered for 30 minutes**, then its notification
disappears and it can no longer be opened. A new prompt replaces any earlier
notification, so there is never more than one questionnaire notification.
[MaiaNotifier.kt:60](../app/src/main/java/research/llmtiming/android/study/MaiaNotifier.kt#L60),
[MaiaPrompts.kt:52](../app/src/main/java/research/llmtiming/android/study/MaiaPrompts.kt#L52)
— test `aPromptIsOpenForThirtyMinutesThenExpires`

B5. If the phone missed the planned time (off, or the app was not running) but
the hour has not ended, the prompt is sent as soon as the app runs again. An
hour that ended without its prompt is skipped; it is never sent later.
[MaiaScheduler.kt:21](../app/src/main/java/research/llmtiming/android/study/MaiaScheduler.kt#L21),
[MaiaPrompts.kt:86](../app/src/main/java/research/llmtiming/android/study/MaiaPrompts.kt#L86)
— test `hoursThatEndedAreSkippedNotCaughtUpLater`

B6. There is no snooze.

## C. Which form a prompt opens

C1. The 09:00 prompt opens the morning form.

C2. **Until the morning form is done, each regular hourly prompt opens the
morning form; after that, the 8-item form.** Ignoring the morning prompt does
not stop later prompts.
[MaiaPrompts.kt:63](../app/src/main/java/research/llmtiming/android/study/MaiaPrompts.kt#L63)
— tests `regularPromptOpensTheMorningFormUntilItIsDone…`, `ignoredMorningPromptDoesNotStopLaterHours`

C3. An extensive-use prompt (D) always opens the 8-item form.

## D. Extensive-use prompt

D1. Qualifying apps: ChatGPT, Claude, Gemini, Instagram, X, LINE, Facebook,
Messenger, TikTok, Snapchat, WhatsApp, Slack, plus:
- other AI apps: Copilot, Perplexity, DeepSeek, Grok, Meta AI, Poe, Le Chat,
  Character.AI, Doubao, Kimi
- other social apps: Threads, the Lite versions of Instagram, Facebook,
  Messenger and TikTok, Douyin, WhatsApp Business, Telegram, Discord, Reddit,
  Pinterest, LinkedIn, Tumblr, Bluesky, BeReal, KakaoTalk, WeChat, QQ, Weibo,
  Xiaohongshu

YouTube and browsers do not count.
[ExtensiveUse.kt:54](../app/src/main/java/research/llmtiming/android/study/ExtensiveUse.kt#L54)
— tests `requestedLlmAndSocialAppsQualify`, `otherAppsHomeAndNothingDoNotQualify`

D2. A **run** starts when a qualifying app comes to the front. Switching to
another qualifying app keeps it going. Home, any other app, screen off or
pausing recording ends it. The keyboard, notification shade and this app do
not end it.
[TimingAccessibilityService.kt:461](../app/src/main/java/research/llmtiming/android/TimingAccessibilityService.kt#L461),
[:470](../app/src/main/java/research/llmtiming/android/TimingAccessibilityService.kt#L470),
[:504](../app/src/main/java/research/llmtiming/android/TimingAccessibilityService.kt#L504)

D3. **The extensive-use prompt has priority.** After 5 minutes of a run, the
8-item form is sent if all of these hold:
- it is 10:00–21:59
- this hour has not had an extensive-use prompt yet
- recording is on

**There is no wait after an earlier prompt**: it fires even if the hour's
regular prompt went out a minute before. If this hour already had its
extensive-use prompt, the app waits for the next hour. A timer fires it on time even without
any screen activity.
[MaiaFollowup.kt:20](../app/src/main/java/research/llmtiming/android/study/MaiaFollowup.kt#L20),
[ExtensiveUse.kt:66](../app/src/main/java/research/llmtiming/android/study/ExtensiveUse.kt#L66),
[TimingAccessibilityService.kt:476](../app/src/main/java/research/llmtiming/android/TimingAccessibilityService.kt#L476)
— tests `fiveMinutesOfContinuousUseIsDue`, `noWaitAfterEarlierPromptsButOncePerHour`

D4. **If the extensive-use prompt comes first, that hour's regular prompt is
not sent.** If the regular prompt came first, the extensive-use prompt can
still come later in the same hour, with no wait. Its notification then replaces
the regular one; the regular prompt stays answerable from the hub until it
expires. So an hour
has: nothing, one regular prompt, one extensive-use prompt, or a regular
prompt followed by an extensive-use prompt. Never more than one of each kind.
[MaiaPrompts.kt:86](../app/src/main/java/research/llmtiming/android/study/MaiaPrompts.kt#L86),
[MaiaPrompts.kt:94](../app/src/main/java/research/llmtiming/android/study/MaiaPrompts.kt#L94)
— tests `extensiveFirstReplacesTheRegularPrompt`, `extensiveIsStillAllowedOnceAfterTheRegularPrompt`

D5. After an extensive-use prompt, the next one needs a new 5-minute run.
[TimingAccessibilityService.kt:499](../app/src/main/java/research/llmtiming/android/TimingAccessibilityService.kt#L499)

## E. Answering and opening

E1. Tapping a notification opens its prompt if it is still open (B4).
Otherwise it opens whatever is open now. If nothing is open, the app says
"Nothing due right now" and closes; it never falls back to another form.
[Maia2Activity.kt:101](../app/src/main/java/research/llmtiming/android/study/Maia2Activity.kt#L101)

E2. The hub's button opens the open prompt, if there is one. Otherwise it opens
the morning form if that is not done (from 09:00). Otherwise it is disabled.
[MaiaPrompts.kt:70](../app/src/main/java/research/llmtiming/android/study/MaiaPrompts.kt#L70)

E3. Submitting a prompt's form completes that prompt. Submitting the morning
form, from any prompt or the hub, also completes the morning form.
[MaiaPrompts.kt:182](../app/src/main/java/research/llmtiming/android/study/MaiaPrompts.kt#L182),
[Maia2Activity.kt:306](../app/src/main/java/research/llmtiming/android/study/Maia2Activity.kt#L306)

## F. Counting

F1. **"Hourly questionnaires left today"** (status notification and hub)
counts the hours 10:00–21:59 that are not over and have no answered form, and
whose prompt is still to come or still open. Answering either kind of prompt
counts the hour as done. It does not count expired prompts, ended hours, or
the morning form. Example: at 14:30, with the 14:00 prompt open and 13:00
missed, it is 8.
[MaiaPrompts.kt:102](../app/src/main/java/research/llmtiming/android/study/MaiaPrompts.kt#L102)
— test `counterCountsHoursStillToComeOrOpen`

F2. The status notification refreshes when a prompt is sent, on each alarm,
after each submission, and with each hourly upload (which also covers
midnight).
[UploadWorker.kt:15](../app/src/main/java/research/llmtiming/android/sync/UploadWorker.kt#L15)

F3. Lab fields in Firestore:
- `state_filled`: 8-item forms submitted today
- `scheduled_remaining`: morning and hourly slots with nothing answered today,
  **including ended hours**, so it differs from F1

[StudySync.kt:21](../app/src/main/java/research/llmtiming/android/study/StudySync.kt#L21)

F4. Every prompt sent is logged as `maia2 / prompt`. Its note gives the hour
(`slot`), `source=hour` or `source=extensive`, and `form=trait` or `form=state`.
Extensive-use prompts also give the app and the run length. Answers are logged
per item, with the same slot and source.
[MaiaScheduler.kt:47](../app/src/main/java/research/llmtiming/android/study/MaiaScheduler.kt#L47)

F5. **Hub circles.** Twelve circles, one per hour 10:00–21:00, show what was
answered in that hour:
- blue: the morning form
- green: the 8-item form, from the regular prompt
- red: the 8-item form, from an extensive-use prompt
- grey: nothing

An hour with two forms (for example green then red) is split into halves. The
current hour has a ring. The morning form answered in the 09:00 hour has no
circle, because the circles start at 10:00. A morning form opened from the hub
colours the hour it was answered in.
[MaiaPrompts.kt:115](../app/src/main/java/research/llmtiming/android/study/MaiaPrompts.kt#L115),
[HourCirclesView.kt:60](../app/src/main/java/research/llmtiming/android/study/HourCirclesView.kt#L60)
— test `circlesShowEveryFormAnsweredInTheHour`

F6. The always-on status notification shows "Study recording is on" (or "off")
and "Hourly questionnaires left today: N" (F1).

## G. Limits to know

G1. If the phone does not allow exact alarms, Android may deliver a prompt
later than planned. If that is after the hour ends, the hour is skipped (B5).

G2. A run (D2) starts only when an app comes to the front. If recording starts
while a qualifying app is already open, that visit counts only after the next
app switch.

G3. The 09:00 hour takes no extensive-use prompt; that hour is for the morning
form.
