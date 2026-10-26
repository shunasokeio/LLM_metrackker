package research.llmtiming.android

import android.content.Context
import android.content.SharedPreferences

object Prefs {
    private const val NAME = "llm_timing_prefs"
    private const val KEY_PARTICIPANT = "participant_id"
    private const val KEY_PARTICIPANT_LOCKED = "participant_id_locked"
    private const val KEY_STUDY_CODE = "study_code"
    private const val KEY_LOGGING = "logging_enabled"
    private const val KEY_CONSENT = "test_consent"
    private const val KEY_USAGE_CURSOR = "usage_event_cursor_ms"
    private const val KEY_USAGE_INGEST_AT = "usage_ingest_at_ms"
    private const val KEY_RESET_AFTER = "reset_after_ms"
    private const val KEY_MAIA_DONE = "maia2_completed"
    private const val KEY_MAIA_SUMMARY = "maia2_summary"
    private const val KEY_AUTH_UID = "auth_uid"
    private const val KEY_AUTH_EMAIL = "auth_email"
    private const val KEY_AUTH_ID_TOKEN = "auth_id_token"
    private const val KEY_AUTH_REFRESH = "auth_refresh_token"
    private const val KEY_AUTH_EXPIRY = "auth_expiry_ms"
    private const val KEY_OFFLINE_TEST = "offline_test_mode"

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

    fun studyId(context: Context): String =
        research.llmtiming.android.study.ExperimentConfig.STUDY_ID

    fun ensureStudyId(context: Context): String {
        val id = studyId(context)
        if (studyCode(context) != id) setStudyCode(context, id)
        return id
    }

    fun setStudyCode(context: Context, code: String) {
        prefs(context).edit().putString(KEY_STUDY_CODE, code.trim()).apply()
    }

    fun isLoggingEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_LOGGING, false)

    fun setLoggingEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_LOGGING, enabled).apply()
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

    fun isOfflineTestMode(context: Context): Boolean =
        BuildConfig.DEBUG && prefs(context).getBoolean(KEY_OFFLINE_TEST, false)

    fun startOfflineTest(context: Context) {
        require(BuildConfig.DEBUG) { "Offline test mode is only available in debug builds" }
        clearAuth(context)
        prefs(context).edit()
            .putBoolean(KEY_OFFLINE_TEST, true)
            .putString(KEY_PARTICIPANT, "LOCAL-TEST")
            .putBoolean(KEY_PARTICIPANT_LOCKED, true)
            .putBoolean(KEY_LOGGING, false)
            .apply()
    }

    fun stopOfflineTest(context: Context) {
        prefs(context).edit().remove(KEY_OFFLINE_TEST).apply()
    }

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
            .putBoolean(KEY_OFFLINE_TEST, false)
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
