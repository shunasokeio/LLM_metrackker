package research.llmtiming.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EventDisplayTest {
    @Test
    fun eventTypesHaveLocalizedLabelResources() {
        for (type in EventRecord.ALLOWED_TYPES) {
            assertTrue(EventDisplay.eventTitleResource(type) != null)
            assertTrue(EventDisplay.eventDetailResource(type) != R.string.event_detail_other)
        }
        assertEquals(R.string.event_title_text, EventDisplay.eventTitleResource(EventRecord.TEXT_CHANGE))
        assertEquals(R.string.event_title_delete, EventDisplay.eventTitleResource(EventRecord.TEXT_DELETE))
        assertEquals(R.string.event_title_copy, EventDisplay.eventTitleResource(EventRecord.CLIPBOARD_COPY))
        assertEquals(R.string.event_title_paste, EventDisplay.eventTitleResource(EventRecord.CLIPBOARD_PASTE))
        assertEquals(R.string.event_title_tap, EventDisplay.eventTitleResource(EventRecord.TAP))
        assertEquals(R.string.event_title_scroll, EventDisplay.eventTitleResource(EventRecord.SCROLL))
        assertEquals("ChatGPT", Allowlist.displayName(Allowlist.CHATGPT))
        assertEquals("Claude", Allowlist.displayName(Allowlist.CLAUDE))
        assertEquals("Gemini", Allowlist.displayName(Allowlist.GEMINI))
    }

    @Test
    fun storedJsonHasOnlyTheFiveTimingFields() {
        val json = EventLog.toStoredJson(
            EventLog.TimingEvent(
                timestamp = 1_700_000_000_123L,
                eventType = EventRecord.TEXT_CHANGE,
                participantId = "TEST01",
                platform = "android",
                appPackage = Allowlist.CHATGPT
            )
        )
        assertTrue(json.contains("\"timestamp\": 1700000000123"))
        assertTrue(json.contains("\"event_type\": \"text_change_event\""))
        assertTrue(json.contains("\"participant_id\": \"TEST01\""))
        assertTrue(json.contains("\"platform\": \"android\""))
        assertTrue(json.contains("\"app_package\": \"com.openai.chatgpt\""))
        assertFalse(json.contains("text_content"))
        assertFalse(json.contains("before_text"))
    }

    @Test
    fun groupsASessionAndCountsTypingTimestamps() {
        val counts = EventLog.counts(
            listOf(
                EventLog.TimingEvent(0, EventRecord.SESSION_START, "P", "android", Allowlist.CHATGPT),
                EventLog.TimingEvent(1, EventRecord.TEXT_CHANGE, "P", "android", Allowlist.CHATGPT),
                EventLog.TimingEvent(2, EventRecord.TEXT_CHANGE, "P", "android", Allowlist.CHATGPT),
                EventLog.TimingEvent(10, EventRecord.SESSION_END, "P", "android", Allowlist.CHATGPT)
            )
        )
        assertEquals(1, counts.sessionStart)
        assertEquals(1, counts.sessionEnd)
        assertEquals(2, counts.textChange)
        assertEquals(0, counts.textDelete)
        val sessions = EventLog.sessionsNewestFirst(
            listOf(
                EventLog.TimingEvent(0, EventRecord.SESSION_START, "P", "android", Allowlist.CHATGPT),
                EventLog.TimingEvent(1, EventRecord.TEXT_CHANGE, "P", "android", Allowlist.CHATGPT),
                EventLog.TimingEvent(2, EventRecord.TEXT_DELETE, "P", "android", Allowlist.CHATGPT),
                EventLog.TimingEvent(10, EventRecord.SESSION_END, "P", "android", Allowlist.CHATGPT)
            )
        )
        assertEquals(1, sessions.size)
        assertEquals(1, sessions[0].typingCount)
        assertEquals(1, sessions[0].deleteCount)
        assertEquals(10L, sessions[0].durationMs)
    }
}
