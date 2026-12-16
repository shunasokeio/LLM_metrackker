package research.llmtiming.android.study

import android.content.Context
import research.llmtiming.android.Prefs

/** One prompt: the hour's regular (random-time) prompt, or its extensive-use prompt. */
data class MaiaPrompt(val slot: Int, val extensive: Boolean)

/** What was answered in an hour, for the hub's circles. */
enum class MaiaHourForm { MORNING, HOURLY, EXTENSIVE }

/**
 * Today's questionnaire state, one slot per hour (see MaiaSchedule).
 *
 * times[slot]: the regular prompt's planned time until it is sent, then the
 * time it was sent (0 = not planned). notified: regular prompt sent.
 * done: regular prompt answered (slot 0: morning form done).
 * extTimes[slot]: when the extensive-use prompt was sent (0 = not sent).
 * extDone: extensive-use prompt answered.
 * morningHours / hourlyState: hours where the morning form / the 8-item form
 * for the regular prompt was answered (circle colours).
 */
data class MaiaDayState(
    val day: Int,
    val times: LongArray,
    val done: Int,
    val notified: Int,
    val stateFilled: Int,
    val extTimes: LongArray = LongArray(MaiaSchedule.SLOT_COUNT),
    val extDone: Int = 0,
    val morningHours: Int = 0,
    val hourlyState: Int = 0
) {
    private fun bit(mask: Int, slot: Int) = slot in 0 until MaiaSchedule.SLOT_COUNT && mask and (1 shl slot) != 0

    fun isDone(slot: Int): Boolean = bit(done, slot)
    fun isNotified(slot: Int): Boolean = bit(notified, slot)
    fun isExtSent(slot: Int): Boolean = extTimes.getOrElse(slot) { 0L } > 0L
    fun isExtDone(slot: Int): Boolean = bit(extDone, slot)
    fun doneCount(): Int = (0 until MaiaSchedule.SLOT_COUNT).count { isDone(it) }
    fun stateDoneCount(): Int = stateFilled
    fun scheduledRemaining(): Int = (0 until MaiaSchedule.SLOT_COUNT).count { !isDone(it) && !isExtDone(it) }
    fun traitDone(): Boolean = isDone(MaiaSchedule.TRAIT_SLOT)

    private fun hourEnd(slot: Int, midnight: Long): Long =
        MaiaSchedule.hourStart(midnight, slot) + MaiaSchedule.HOUR_MS

    private fun inWindow(sentAt: Long, now: Long) =
        sentAt > 0L && now - sentAt in 0 until MaiaSchedule.ANSWER_WINDOW_MS

    /** The prompt was sent, is not answered, and has not expired. */
    fun isOpen(prompt: MaiaPrompt, now: Long): Boolean {
        val s = prompt.slot
        if (s !in 0 until MaiaSchedule.SLOT_COUNT) return false
        return if (prompt.extensive) {
            isExtSent(s) && !isExtDone(s) && inWindow(extTimes[s], now)
        } else {
            isNotified(s) && !isDone(s) && inWindow(times.getOrElse(s) { 0L }, now)
        }
    }

    /** Regular prompts open the morning form until it is done; extensive-use prompts never do. */
    fun opensTrait(prompt: MaiaPrompt): Boolean =
        !prompt.extensive && (MaiaSchedule.isTrait(prompt.slot) || !traitDone())

    /**
     * What the hub button and a stale notification open: the most recent open
     * prompt, else the morning form if it is not done (from 09:00), else null.
     */
    fun nextIncomplete(now: Long = System.currentTimeMillis()): MaiaPrompt? {
        val open = (0 until MaiaSchedule.SLOT_COUNT).flatMap { s ->
            listOf(MaiaPrompt(s, false), MaiaPrompt(s, true))
        }.filter { isOpen(it, now) }
            .maxByOrNull { if (it.extensive) extTimes[it.slot] else times[it.slot] }
        if (open != null) return open
        if (!traitDone() && MaiaSchedule.hourOf(now) >= MaiaSchedule.TRAIT_HOUR) {
            return MaiaPrompt(MaiaSchedule.TRAIT_SLOT, false)
        }
        return null
    }

    /**
     * First hour whose regular prompt has not gone out and that has not ended.
     * An hour whose extensive-use prompt already went out gets no regular one.
     */
    fun nextSlotToPrompt(now: Long): Int? {
        val midnight = MaiaSchedule.midnightMs(now)
        return (0 until MaiaSchedule.SLOT_COUNT).firstOrNull { slot ->
            !isNotified(slot) && !isDone(slot) && !isExtSent(slot) && hourEnd(slot, midnight) > now
        }
    }

    /** The hour (10:00–21:59) has not had its extensive-use prompt yet. */
    fun extensiveAvailable(slot: Int): Boolean =
        slot in 1 until MaiaSchedule.SLOT_COUNT && !isExtSent(slot)

    /**
     * Hourly questionnaires (10:00–21:59) still to come or still answerable
     * today: hours not answered and not ended, whose prompt is still to come
     * or still open. Expired prompts and the morning form are not counted.
     */
    fun hourlyRemaining(now: Long = System.currentTimeMillis()): Int {
        val midnight = MaiaSchedule.midnightMs(now)
        return (1 until MaiaSchedule.SLOT_COUNT).count { slot ->
            when {
                isDone(slot) || isExtDone(slot) -> false
                hourEnd(slot, midnight) <= now -> false
                !isNotified(slot) && !isExtSent(slot) -> true
                else -> isOpen(MaiaPrompt(slot, false), now) || isOpen(MaiaPrompt(slot, true), now)
            }
        }
    }

    /** Forms answered for this hour, in circle order. */
    fun formsInHour(slot: Int): List<MaiaHourForm> = buildList {
        if (bit(morningHours, slot)) add(MaiaHourForm.MORNING)
        if (bit(hourlyState, slot)) add(MaiaHourForm.HOURLY)
        if (isExtDone(slot)) add(MaiaHourForm.EXTENSIVE)
    }
}

object MaiaPrompts {
    private fun slotArray(raw: LongArray) =
        raw.takeIf { it.size == MaiaSchedule.SLOT_COUNT } ?: LongArray(MaiaSchedule.SLOT_COUNT)

    fun state(context: Context, now: Long = System.currentTimeMillis()): MaiaDayState {
        val today = MaiaSchedule.localDayKey(now)
        val storedTimes = Prefs.maiaTimes(context)
        if (Prefs.maiaDay(context) != today || storedTimes.size != MaiaSchedule.SLOT_COUNT) {
            val empty = LongArray(MaiaSchedule.SLOT_COUNT) // planned hour by hour
            Prefs.setMaiaDay(context, today)
            Prefs.setMaiaTimes(context, empty)
            Prefs.setMaiaExtTimes(context, empty)
            Prefs.setMaiaDoneSlots(context, 0)
            Prefs.setMaiaNotifiedSlots(context, 0)
            Prefs.setMaiaFollowupSlots(context, 0)
            Prefs.setMaiaExtDoneSlots(context, 0)
            Prefs.setMaiaMorningHourSlots(context, 0)
            Prefs.setMaiaHourlyStateSlots(context, 0)
            Prefs.setMaiaStateFilled(context, 0)
            return MaiaDayState(today, empty, 0, 0, 0)
        }
        return MaiaDayState(
            day = today,
            times = storedTimes,
            done = Prefs.maiaDoneSlots(context),
            notified = Prefs.maiaNotifiedSlots(context),
            stateFilled = Prefs.maiaStateFilled(context),
            extTimes = slotArray(Prefs.maiaExtTimes(context)),
            extDone = Prefs.maiaExtDoneSlots(context),
            morningHours = Prefs.maiaMorningHourSlots(context),
            hourlyState = Prefs.maiaHourlyStateSlots(context)
        )
    }

    fun setTime(context: Context, slot: Int, at: Long) {
        val times = slotArray(Prefs.maiaTimes(context))
        times[slot] = at
        Prefs.setMaiaTimes(context, times)
    }

    /** A prompt went out now. */
    fun markSent(context: Context, prompt: MaiaPrompt, at: Long) {
        val slot = prompt.slot
        if (slot !in 0 until MaiaSchedule.SLOT_COUNT) return
        if (prompt.extensive) {
            val ext = slotArray(Prefs.maiaExtTimes(context))
            ext[slot] = at
            Prefs.setMaiaExtTimes(context, ext)
        } else {
            setTime(context, slot, at)
            Prefs.setMaiaNotifiedSlots(context, Prefs.maiaNotifiedSlots(context) or (1 shl slot))
        }
        Prefs.setLastMaiaPromptAt(context, at)
    }

    /**
     * A form was submitted for [prompt]. The morning form also completes the
     * morning slot and colours the hour blue: the prompt's hour, or the hour
     * it was answered in when opened from the hub.
     */
    fun markAnswered(context: Context, prompt: MaiaPrompt, trait: Boolean, now: Long) {
        val slot = prompt.slot
        if (slot !in 0 until MaiaSchedule.SLOT_COUNT) return
        if (trait) {
            Prefs.setMaiaDoneSlots(context, Prefs.maiaDoneSlots(context) or 1)
            val hour = if (slot > 0) slot else MaiaSchedule.slotForHour(MaiaSchedule.hourOf(now)) ?: 0
            if (hour > 0) {
                Prefs.setMaiaMorningHourSlots(context, Prefs.maiaMorningHourSlots(context) or (1 shl hour))
            }
        }
        if (prompt.extensive) {
            Prefs.setMaiaExtDoneSlots(context, Prefs.maiaExtDoneSlots(context) or (1 shl slot))
        } else {
            Prefs.setMaiaDoneSlots(context, Prefs.maiaDoneSlots(context) or (1 shl slot))
            if (!trait && slot > 0) {
                Prefs.setMaiaHourlyStateSlots(context, Prefs.maiaHourlyStateSlots(context) or (1 shl slot))
            }
        }
        if (!trait) Prefs.setMaiaStateFilled(context, Prefs.maiaStateFilled(context) + 1)
        val all = (1 shl MaiaSchedule.SLOT_COUNT) - 1
        Prefs.setMaiaCompleted(context, Prefs.maiaDoneSlots(context) and all == all)
    }
}
