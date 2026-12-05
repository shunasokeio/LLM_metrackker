package research.llmtiming.android.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class EventBatchTest {
    @Test
    fun keepsTimingFieldsAndDropsAnythingElse() {
        val event = EventBatch.sanitize(
            mapOf(
                "timestamp" to 10L,
                "module" to "llm",
                "event_type" to "text_change_event",
                "participant_id" to "uid",
                "study_id" to "TEST-CYB-001",
                "platform" to "android",
                "app_package" to "com.openai.chatgpt",
                "text" to "secret",
                "note" to ""
            )
        )
        assertEquals(
            setOf("timestamp", "module", "event_type", "app_package"),
            event?.keys
        )
        assertFalse(event!!.containsKey("text"))
        assertFalse(event.containsKey("participant_id"))
    }

    @Test
    fun rejectsUnknownModuleAndLongEventType() {
        assertNull(EventBatch.sanitize(mapOf("timestamp" to 1L, "module" to "mail", "event_type" to "tap")))
        assertNull(
            EventBatch.sanitize(
                mapOf("timestamp" to 1L, "module" to "llm", "event_type" to "x".repeat(40))
            )
        )
    }

    @Test
    fun oneDocumentUntilTheCapThenAnother() {
        val events = List(5) { index ->
            mapOf("timestamp" to index.toLong(), "module" to "phone", "event_type" to "screen_on", "app_package" to "")
        }
        val chunks = EventBatch.chunks(events, maxEvents = 2, maxBytes = 700_000)
        assertEquals(3, chunks.size)
        assertEquals(listOf(2, 2, 1), chunks.map { it.size })
    }

    @Test
    fun documentCarriesTheListNotOneFieldPerEvent() {
        val event = mapOf("timestamp" to 1L, "module" to "system", "event_type" to "consent_accepted", "app_package" to "")
        val document = EventBatch.document("uid", "TEST-CYB-001", "android", 9L, listOf(event))
        assertEquals(1, (document["events"] as List<*>).size)
        assertEquals("uid", document["participant_id"])
    }
}
