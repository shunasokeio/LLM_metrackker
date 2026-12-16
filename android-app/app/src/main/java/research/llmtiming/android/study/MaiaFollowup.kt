package research.llmtiming.android.study

import android.content.Context
import research.llmtiming.android.Prefs

/**
 * Extensive-use prompt: the 8-item form, at most once per hour (10:00–21:59).
 * It is sent as soon as a run reaches 5 minutes, whether or not the hour's
 * regular prompt already went out and however recently it did. If it comes
 * first, the hour's regular prompt is not sent.
 */
object MaiaFollowup {
    /** True when the current hour can still take an extensive-use prompt. */
    fun hourAvailable(context: Context, now: Long = System.currentTimeMillis()): Boolean {
        val slot = MaiaSchedule.stateSlotForHour(MaiaSchedule.hourOf(now)) ?: return false
        return MaiaPrompts.state(context, now).extensiveAvailable(slot)
    }

    /** Returns true if a prompt was sent. */
    fun onExtensiveUse(
        context: Context,
        packageName: String,
        runMs: Long,
        now: Long = System.currentTimeMillis()
    ): Boolean {
        if (!Prefs.hasConsented(context)) return false
        if (!ExtensiveUse.isDue(now, now - runMs)) return false
        if (!hourAvailable(context, now)) return false
        val slot = MaiaSchedule.stateSlotForHour(MaiaSchedule.hourOf(now)) ?: return false
        MaiaScheduler.send(context, MaiaPrompt(slot, extensive = true), now, packageName, runMs)
        MaiaScheduler.ensure(context, now) // skips this hour's regular prompt if not sent yet
        return true
    }
}
