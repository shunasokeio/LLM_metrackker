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
        val ALLOWED_TYPES = setOf(SESSION_START, SESSION_END, TEXT_CHANGE)
    }
}
