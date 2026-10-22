package research.llmtiming.android

import android.content.Context
import android.content.SharedPreferences

object Prefs {
    private const val NAME = "llm_timing_prefs"
    private const val KEY_PARTICIPANT = "participant_id"
    private const val KEY_PARTICIPANT_LOCKED = "participant_id_locked"
    private const val KEY_LOGGING = "logging_enabled"
    private const val KEY_CONSENT = "test_consent"
    private const val KEY_REMINDERS = "heartbeat_reminders"
    private const val KEY_USAGE_CURSOR = "usage_event_cursor_ms"
    private const val KEY_USAGE_INGEST_AT = "usage_ingest_at_ms"

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun participantId(context: Context): String =
        prefs(context).getString(KEY_PARTICIPANT, "") ?: ""

    fun isParticipantLocked(context: Context): Boolean =
        prefs(context).getBoolean(KEY_PARTICIPANT_LOCKED, false)

    fun setParticipantId(context: Context, id: String) {
        require(!isParticipantLocked(context)) { "participant_id is locked" }
        val trimmed = id.trim()
        require(trimmed.isNotEmpty()) { "participant_id required" }
        prefs(context).edit()
            .putString(KEY_PARTICIPANT, trimmed)
            .putBoolean(KEY_PARTICIPANT_LOCKED, true)
            .apply()
    }

    fun isLoggingEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_LOGGING, false)

    fun setLoggingEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_LOGGING, enabled).apply()
    }

    fun hasConsented(context: Context): Boolean =
        prefs(context).getBoolean(KEY_CONSENT, false)

    fun setConsented(context: Context, consented: Boolean) {
        prefs(context).edit().putBoolean(KEY_CONSENT, consented).apply()
    }

    fun remindersEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_REMINDERS, true)

    fun setRemindersEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_REMINDERS, enabled).apply()
    }

    fun lastUsageEventMs(context: Context): Long =
        prefs(context).getLong(KEY_USAGE_CURSOR, 0L)

    fun setLastUsageEventMs(context: Context, timestamp: Long) {
        prefs(context).edit().putLong(KEY_USAGE_CURSOR, timestamp).apply()
    }

    fun lastUsageIngestAt(context: Context): Long =
        prefs(context).getLong(KEY_USAGE_INGEST_AT, 0L)

    fun setLastUsageIngestAt(context: Context, timestamp: Long) {
        prefs(context).edit().putLong(KEY_USAGE_INGEST_AT, timestamp).apply()
    }
}
