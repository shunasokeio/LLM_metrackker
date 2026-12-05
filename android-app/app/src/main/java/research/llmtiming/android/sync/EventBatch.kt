package research.llmtiming.android.sync

/**
 * One Firestore document holds many timing events.
 * A document is at most [MAX_EVENTS] events and about [MAX_BYTES] of payload,
 * under the 1 MiB Firestore document limit.
 */
object EventBatch {
    const val MAX_EVENTS = 400
    const val MAX_BYTES = 700_000
    const val NOTE_MAX = 500

    private val MODULES = setOf("llm", "phone", "sns", "maia2", "system")

    fun sanitize(raw: Map<String, Any?>): Map<String, Any>? {
        val eventType = raw["event_type"] as? String ?: return null
        if (eventType.isEmpty() || eventType.length >= 40) return null
        val module = raw["module"] as? String ?: return null
        if (module !in MODULES) return null
        val timestamp = (raw["timestamp"] as? Number)?.toLong() ?: return null
        val event = linkedMapOf<String, Any>(
            "timestamp" to timestamp,
            "module" to module,
            "event_type" to eventType,
            "app_package" to (raw["app_package"] as? String ?: "")
        )
        longField(raw["n_real"])?.let { event["n_real"] = it }
        longField(raw["n_report"])?.let { event["n_report"] = it }
        longField(raw["duration_ms"])?.let { event["duration_ms"] = it }
        val note = raw["note"] as? String ?: ""
        if (note.isNotEmpty()) event["note"] = note.take(NOTE_MAX)
        return event
    }

    fun document(
        participantId: String,
        studyId: String,
        platform: String,
        uploadedAt: Long,
        events: List<Map<String, Any>>
    ): Map<String, Any> = linkedMapOf(
        "participant_id" to participantId,
        "study_id" to studyId,
        "platform" to platform,
        "uploaded_at" to uploadedAt,
        "events" to events
    )

    fun chunks(
        events: List<Map<String, Any>>,
        maxEvents: Int = MAX_EVENTS,
        maxBytes: Int = MAX_BYTES
    ): List<List<Map<String, Any>>> {
        if (events.isEmpty()) return emptyList()
        val out = mutableListOf<List<Map<String, Any>>>()
        var current = mutableListOf<Map<String, Any>>()
        var bytes = 0
        for (event in events) {
            val cost = estimate(event)
            val full = current.isNotEmpty() && (current.size >= maxEvents || bytes + cost > maxBytes)
            if (full) {
                out.add(current)
                current = mutableListOf()
                bytes = 0
            }
            current.add(event)
            bytes += cost
        }
        if (current.isNotEmpty()) out.add(current)
        return out
    }

    private fun longField(value: Any?): Long? = (value as? Number)?.toLong()

    private fun estimate(event: Map<String, Any>): Int {
        var bytes = 32
        for ((key, value) in event) {
            bytes += key.length + 8
            bytes += when (value) {
                is String -> value.length
                is Number -> 8
                else -> 8
            }
        }
        return bytes
    }
}
