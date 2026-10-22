package research.llmtiming.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class EventRecordTest {
    @Test
    fun firestorePayloadHasOnlyTimingFields() {
        val record = EventRecord(
            timestamp = 1_700_000_000_123L,
            eventType = EventRecord.TEXT_CHANGE,
            participantId = "P001",
            appPackage = Allowlist.CHATGPT
        )
        val map = record.toFirestoreMap()
        assertEquals(
            setOf("timestamp", "event_type", "participant_id", "platform", "app_package"),
            map.keys
        )
        assertEquals("android", map["platform"])
        assertEquals("text_change_event", map["event_type"])
        assertFalse(map.containsKey("text"))
        assertFalse(map.containsKey("content"))
        assertFalse(map.containsKey("view_id"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnknownEventType() {
        EventRecord(
            timestamp = 1L,
            eventType = "typed_character",
            participantId = "P001",
            appPackage = Allowlist.CLAUDE
        )
    }
}
