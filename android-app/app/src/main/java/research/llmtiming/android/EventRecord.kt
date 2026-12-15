package research.llmtiming.android

/**
 * Persistable event. Extra fields (text, view ids, coordinates) are not part
 * of this type and must never be added.
 */
data class EventRecord(
    val timestamp: Long,
    val eventType: String,
    val participantId: String,
    val platform: String = PLATFORM,
    val appPackage: String
) {
    init {
        require(eventType in ALLOWED_TYPES) { "invalid event_type" }
        require(platform == PLATFORM) { "platform must be android" }
        require(participantId.isNotBlank()) { "participant_id required" }
        require(appPackage.isNotBlank()) { "app_package required" }
    }

    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "timestamp" to timestamp,
        "event_type" to eventType,
        "participant_id" to participantId,
        "platform" to platform,
        "app_package" to appPackage
    )

    companion object {
        const val PLATFORM = "android"
        const val SESSION_START = "session_start"
        const val SESSION_END = "session_end"
        const val TEXT_CHANGE = "text_change_event"
        const val TEXT_DELETE = "text_delete_event"
        const val CLIPBOARD_COPY = "clipboard_copy"
        const val CLIPBOARD_PASTE = "clipboard_paste"
        const val TAP = "tap_event"
        const val LONG_PRESS = "long_press"
        const val SCROLL = "scroll_event"
        val ALLOWED_TYPES = setOf(
            SESSION_START,
            SESSION_END,
            TEXT_CHANGE,
            TEXT_DELETE,
            CLIPBOARD_COPY,
            CLIPBOARD_PASTE,
            TAP,
            LONG_PRESS,
            SCROLL
        )
    }
}
