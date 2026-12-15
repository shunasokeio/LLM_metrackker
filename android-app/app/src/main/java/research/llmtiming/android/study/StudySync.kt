package research.llmtiming.android.study

import android.content.Context
import android.provider.Settings
import androidx.appcompat.app.AlertDialog
import research.llmtiming.android.Prefs
import research.llmtiming.android.R
import research.llmtiming.android.sync.FirebaseRest

/** Device link and questionnaire progress written onto users/{uid} for the lab console. */
object StudySync {
    fun profileFields(context: Context): Map<String, Any> {
        val deviceId = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID).orEmpty()
        val day = MaiaPrompts.state(context)
        return mapOf(
            "study_id" to Prefs.ensureStudyId(context),
            "device_id" to deviceId,
            "install_id" to Prefs.installId(context),
            "updated_at" to System.currentTimeMillis(),
            "logging_on" to Prefs.isLoggingEnabled(context),
            "scheduled_remaining" to day.scheduledRemaining(),
            "state_filled" to day.stateFilled,
            "trait_done" to day.traitDone()
        )
    }

    suspend fun push(context: Context) {
        val tokens = AuthSession.validTokens(context) ?: return
        FirebaseRest.from(context).patchProfile(tokens, profileFields(context))
    }

    suspend fun showAnnouncements(activity: androidx.appcompat.app.AppCompatActivity) {
        val tokens = AuthSession.validTokens(activity) ?: return
        val notes = try {
            FirebaseRest.from(activity).listAnnouncements(tokens)
        } catch (_: Exception) {
            return
        }
        val unseen = notes.filter { (id, _) -> id !in Prefs.seenAnnouncements(activity) }
        if (unseen.isEmpty() || activity.isFinishing) return
        val message = unseen.joinToString("\n\n") { it.second }
        unseen.forEach { (id, _) -> Prefs.markAnnouncementSeen(activity, id) }
        activity.runOnUiThread {
            if (activity.isFinishing) return@runOnUiThread
            AlertDialog.Builder(activity)
                .setTitle(R.string.announcement_title)
                .setMessage(message)
                .setPositiveButton(android.R.string.ok, null)
                .show()
        }
    }
}
