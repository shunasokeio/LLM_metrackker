package research.llmtiming.android.study

import android.content.Context
import research.llmtiming.android.Allowlist
import research.llmtiming.android.Prefs
import research.llmtiming.android.SocialAllowlist

/** Offers the current hour's state form after a long LLM or social-app visit. */
object MaiaFollowup {
    fun onSessionEnd(context: Context, packageName: String, durationMs: Long, now: Long = System.currentTimeMillis()) {
        if (durationMs < MaiaSchedule.EXTENSIVE_USE_MS) return
        if (!Allowlist.contains(packageName) && !SocialAllowlist.contains(packageName)) return
        if (!Prefs.hasConsented(context)) return
        val slot = MaiaSchedule.stateSlotForHour(MaiaSchedule.hourOf(now)) ?: -1
        if (slot >= 0) MaiaPrompts.markFollowup(context, slot)
        MaiaNotifier.show(context, slot, extensive = true, now = now)
    }
}
