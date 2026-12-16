package research.llmtiming.android

import android.content.Context
import android.content.SharedPreferences

object Prefs {
    private const val NAME = "llm_timing_prefs"
    private const val KEY_PARTICIPANT = "participant_id"
    private const val KEY_PARTICIPANT_LOCKED = "participant_id_locked"
    private const val KEY_STUDY_CODE = "study_code"
    private const val KEY_LOGGING = "logging_enabled"
    private const val KEY_LOGGING_DISABLED_AT = "logging_disabled_at_ms"
    private const val KEY_PROFILE_STUDY = "profile_study_id_synced"
    private const val KEY_CONSENT = "test_consent"
    private const val KEY_USAGE_CURSOR = "usage_event_cursor_ms"
    private const val KEY_USAGE_INGEST_AT = "usage_ingest_at_ms"
    private const val KEY_RESET_AFTER = "reset_after_ms"
    private const val KEY_MAIA_DONE = "maia2_completed"
    private const val KEY_MAIA_SUMMARY = "maia2_summary"
    private const val KEY_MAIA_DAY = "maia2_day"
    private const val KEY_MAIA_TIMES = "maia2_times"
    private const val KEY_MAIA_DONE_SLOTS = "maia2_done_slots"
    private const val KEY_MAIA_NOTIFIED_SLOTS = "maia2_notified_slots"
    private const val KEY_MAIA_FOLLOWUP_SLOTS = "maia2_followup_slots"
    private const val KEY_MAIA_STATE_FILLED = "maia2_state_filled"
    private const val KEY_INSTALL_ID = "install_id"
    private const val KEY_MAIA_LAST_PROMPT_AT = "maia_last_prompt_at"
    private const val KEY_MAIA_EXT_TIMES = "maia2_ext_times"
    private const val KEY_MAIA_EXT_DONE_SLOTS = "maia2_ext_done_slots"
    private const val KEY_MAIA_MORNING_HOURS = "maia2_morning_hour_slots"
    private const val KEY_MAIA_HOURLY_STATE_SLOTS = "maia2_hourly_state_slots"
    private const val KEY_SEEN_ANNOUNCEMENTS = "seen_announcements"
    private const val KEY_AUTH_UID = "auth_uid"
    private const val KEY_AUTH_EMAIL = "auth_email"
    private const val KEY_AUTH_ID_TOKEN = "auth_id_token"
    private const val KEY_AUTH_REFRESH = "auth_refresh_token"
    private const val KEY_AUTH_EXPIRY = "auth_expiry_ms"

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

    fun bindSignedInUser(context: Context, uid: String) {
        require(uid.isNotBlank()) { "uid required" }
        prefs(context).edit()
            .putString(KEY_PARTICIPANT, uid)
            .putBoolean(KEY_PARTICIPANT_LOCKED, true)
            .apply()
    }

    fun studyCode(context: Context): String =
        prefs(context).getString(KEY_STUDY_CODE, "") ?: ""

    fun studyId(context: Context): String {
        val typed = studyCode(context).trim()
        return typed.ifBlank { research.llmtiming.android.study.ExperimentConfig.STUDY_ID }
    }

    fun ensureStudyId(context: Context): String {
        val id = studyId(context).take(79)
        if (studyCode(context) != id) setStudyCode(context, id)
        return id
    }

    fun setStudyCode(context: Context, code: String) {
        prefs(context).edit().putString(KEY_STUDY_CODE, code.trim()).apply()
    }

    fun isLoggingEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_LOGGING, false)

    fun setLoggingEnabled(context: Context, enabled: Boolean) {
        val edit = prefs(context).edit().putBoolean(KEY_LOGGING, enabled)
        if (enabled) edit.remove(KEY_LOGGING_DISABLED_AT)
        else if (isLoggingEnabled(context)) edit.putLong(KEY_LOGGING_DISABLED_AT, System.currentTimeMillis())
        edit.apply()
    }

    fun loggingDisabledAt(context: Context): Long =
        prefs(context).getLong(KEY_LOGGING_DISABLED_AT, 0L)

    fun setLoggingDisabledAt(context: Context, timestamp: Long) {
        prefs(context).edit().putLong(KEY_LOGGING_DISABLED_AT, timestamp).apply()
    }

    fun syncedStudyId(context: Context): String =
        prefs(context).getString(KEY_PROFILE_STUDY, "") ?: ""

    fun setSyncedStudyId(context: Context, studyId: String) {
        prefs(context).edit().putString(KEY_PROFILE_STUDY, studyId).apply()
    }

    fun isCollectEnabled(context: Context, item: CollectItem): Boolean =
        prefs(context).getBoolean(item.prefKey, true)

    fun setCollectEnabled(context: Context, item: CollectItem, enabled: Boolean) {
        prefs(context).edit().putBoolean(item.prefKey, enabled).apply()
    }

    fun hasConsented(context: Context): Boolean =
        prefs(context).getBoolean(KEY_CONSENT, false)

    fun setConsented(context: Context, consented: Boolean) {
        prefs(context).edit().putBoolean(KEY_CONSENT, consented).apply()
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

    fun resetAfterMs(context: Context): Long =
        prefs(context).getLong(KEY_RESET_AFTER, 0L)

    fun setResetAfterMs(context: Context, timestamp: Long) {
        prefs(context).edit().putLong(KEY_RESET_AFTER, timestamp).apply()
    }

    fun hasMaiaCompleted(context: Context): Boolean =
        prefs(context).getBoolean(KEY_MAIA_DONE, false)

    fun setMaiaCompleted(context: Context, completed: Boolean) {
        prefs(context).edit().putBoolean(KEY_MAIA_DONE, completed).apply()
    }

    fun maiaSummary(context: Context): String =
        prefs(context).getString(KEY_MAIA_SUMMARY, "") ?: ""

    fun setMaiaSummary(context: Context, summary: String) {
        prefs(context).edit().putString(KEY_MAIA_SUMMARY, summary).apply()
    }

    fun maiaDay(context: Context): Int =
        prefs(context).getInt(KEY_MAIA_DAY, 0)

    fun setMaiaDay(context: Context, day: Int) {
        prefs(context).edit().putInt(KEY_MAIA_DAY, day).apply()
    }

    fun maiaTimes(context: Context): LongArray {
        val raw = prefs(context).getString(KEY_MAIA_TIMES, "") ?: ""
        if (raw.isBlank()) return LongArray(0)
        return raw.split(',').mapNotNull { it.toLongOrNull() }.toLongArray()
    }

    fun setMaiaTimes(context: Context, times: LongArray) {
        prefs(context).edit().putString(KEY_MAIA_TIMES, times.joinToString(",")).apply()
    }

    fun maiaDoneSlots(context: Context): Int =
        prefs(context).getInt(KEY_MAIA_DONE_SLOTS, 0)

    fun setMaiaDoneSlots(context: Context, mask: Int) {
        prefs(context).edit().putInt(KEY_MAIA_DONE_SLOTS, mask).apply()
    }

    fun maiaNotifiedSlots(context: Context): Int =
        prefs(context).getInt(KEY_MAIA_NOTIFIED_SLOTS, 0)

    fun setMaiaNotifiedSlots(context: Context, mask: Int) {
        prefs(context).edit().putInt(KEY_MAIA_NOTIFIED_SLOTS, mask).apply()
    }

    fun maiaFollowupSlots(context: Context): Int =
        prefs(context).getInt(KEY_MAIA_FOLLOWUP_SLOTS, 0)

    fun setMaiaFollowupSlots(context: Context, mask: Int) {
        prefs(context).edit().putInt(KEY_MAIA_FOLLOWUP_SLOTS, mask).apply()
    }

    /** Per hour: when the extensive-use prompt was sent (0 = not sent). */
    fun maiaExtTimes(context: Context): LongArray {
        val raw = prefs(context).getString(KEY_MAIA_EXT_TIMES, "") ?: ""
        if (raw.isBlank()) return LongArray(0)
        return raw.split(',').mapNotNull { it.toLongOrNull() }.toLongArray()
    }

    fun setMaiaExtTimes(context: Context, times: LongArray) {
        prefs(context).edit().putString(KEY_MAIA_EXT_TIMES, times.joinToString(",")).apply()
    }

    /** Hours whose extensive-use prompt was answered (red circle). */
    fun maiaExtDoneSlots(context: Context): Int = prefs(context).getInt(KEY_MAIA_EXT_DONE_SLOTS, 0)

    fun setMaiaExtDoneSlots(context: Context, mask: Int) {
        prefs(context).edit().putInt(KEY_MAIA_EXT_DONE_SLOTS, mask).apply()
    }

    /** Hours in which the morning form was answered (blue circle). */
    fun maiaMorningHourSlots(context: Context): Int = prefs(context).getInt(KEY_MAIA_MORNING_HOURS, 0)

    fun setMaiaMorningHourSlots(context: Context, mask: Int) {
        prefs(context).edit().putInt(KEY_MAIA_MORNING_HOURS, mask).apply()
    }

    /** Hours whose regular prompt was answered with the 8-item form (green circle). */
    fun maiaHourlyStateSlots(context: Context): Int = prefs(context).getInt(KEY_MAIA_HOURLY_STATE_SLOTS, 0)

    fun setMaiaHourlyStateSlots(context: Context, mask: Int) {
        prefs(context).edit().putInt(KEY_MAIA_HOURLY_STATE_SLOTS, mask).apply()
    }

    fun maiaStateFilled(context: Context): Int =
        prefs(context).getInt(KEY_MAIA_STATE_FILLED, 0)

    fun setMaiaStateFilled(context: Context, count: Int) {
        prefs(context).edit().putInt(KEY_MAIA_STATE_FILLED, count).apply()
    }

    fun installId(context: Context): String {
        val existing = prefs(context).getString(KEY_INSTALL_ID, "").orEmpty()
        if (existing.isNotBlank()) return existing
        val created = java.util.UUID.randomUUID().toString()
        prefs(context).edit().putString(KEY_INSTALL_ID, created).apply()
        return created
    }

    /** When the last questionnaire prompt of any kind went out (kept across days). */
    fun lastMaiaPromptAt(context: Context): Long =
        prefs(context).getLong(KEY_MAIA_LAST_PROMPT_AT, 0L)

    fun setLastMaiaPromptAt(context: Context, at: Long) {
        prefs(context).edit().putLong(KEY_MAIA_LAST_PROMPT_AT, at).apply()
    }

    fun seenAnnouncements(context: Context): Set<String> {
        val raw = prefs(context).getString(KEY_SEEN_ANNOUNCEMENTS, "").orEmpty()
        if (raw.isBlank()) return emptySet()
        return raw.split('\n').toSet()
    }

    fun markAnnouncementSeen(context: Context, id: String) {
        val next = seenAnnouncements(context) + id
        prefs(context).edit().putString(KEY_SEEN_ANNOUNCEMENTS, next.joinToString("\n")).apply()
    }

    fun authUid(context: Context): String =
        prefs(context).getString(KEY_AUTH_UID, "") ?: ""

    fun authEmail(context: Context): String =
        prefs(context).getString(KEY_AUTH_EMAIL, "") ?: ""

    fun authIdToken(context: Context): String =
        prefs(context).getString(KEY_AUTH_ID_TOKEN, "") ?: ""

    fun authRefreshToken(context: Context): String =
        prefs(context).getString(KEY_AUTH_REFRESH, "") ?: ""

    fun authExpiryMs(context: Context): Long =
        prefs(context).getLong(KEY_AUTH_EXPIRY, 0L)

    fun saveAuth(
        context: Context,
        uid: String,
        email: String,
        idToken: String,
        refreshToken: String,
        expiryMs: Long
    ) {
        prefs(context).edit()
            .putString(KEY_AUTH_UID, uid)
            .putString(KEY_AUTH_EMAIL, email)
            .putString(KEY_AUTH_ID_TOKEN, idToken)
            .putString(KEY_AUTH_REFRESH, refreshToken)
            .putLong(KEY_AUTH_EXPIRY, expiryMs)
            .apply()
        bindSignedInUser(context, uid)
    }

    fun clearAuth(context: Context) {
        prefs(context).edit()
            .remove(KEY_AUTH_UID)
            .remove(KEY_AUTH_EMAIL)
            .remove(KEY_AUTH_ID_TOKEN)
            .remove(KEY_AUTH_REFRESH)
            .remove(KEY_AUTH_EXPIRY)
            .apply()
    }
}
