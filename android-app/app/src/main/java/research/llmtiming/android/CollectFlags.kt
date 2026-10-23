package research.llmtiming.android

import android.content.Context

/**
 * Per-item recording switches. Master logging must also be on.
 * Defaults are on so a new install matches the full protocol until the
 * participant turns an item off.
 */
enum class CollectItem(
    val prefKey: String,
    val titleRes: Int,
    val detailRes: Int,
    val needsAccessibility: Boolean,
    val needsUsageAccess: Boolean
) {
    PHONE_SCREEN(
        "collect_phone_screen",
        R.string.collect_phone_screen,
        R.string.collect_phone_screen_detail,
        needsAccessibility = false,
        needsUsageAccess = true
    ),
    PHONE_MICRO(
        "collect_phone_micro",
        R.string.collect_phone_micro,
        R.string.collect_phone_micro_detail,
        needsAccessibility = false,
        needsUsageAccess = true
    ),
    PHONE_TOP_APP(
        "collect_phone_top_app",
        R.string.collect_phone_top_app,
        R.string.collect_phone_top_app_detail,
        needsAccessibility = false,
        needsUsageAccess = true
    ),
    PHONE_TYPO(
        "collect_phone_typo",
        R.string.collect_phone_typo,
        R.string.collect_phone_typo_detail,
        needsAccessibility = true,
        needsUsageAccess = false
    ),
    PHONE_COPY_PASTE(
        "collect_phone_copy_paste",
        R.string.collect_phone_copy_paste,
        R.string.collect_phone_copy_paste_detail,
        needsAccessibility = true,
        needsUsageAccess = false
    ),
    AI_SESSION(
        "collect_ai_session",
        R.string.collect_ai_session,
        R.string.collect_ai_session_detail,
        needsAccessibility = true,
        needsUsageAccess = false
    ),
    AI_PROMPT_FREQ(
        "collect_ai_prompt_freq",
        R.string.collect_ai_prompt_freq,
        R.string.collect_ai_prompt_freq_detail,
        needsAccessibility = true,
        needsUsageAccess = false
    ),
    AI_PROMPT_LEN(
        "collect_ai_prompt_len",
        R.string.collect_ai_prompt_len,
        R.string.collect_ai_prompt_len_detail,
        needsAccessibility = true,
        needsUsageAccess = false
    ),
    AI_LATENCY(
        "collect_ai_latency",
        R.string.collect_ai_latency,
        R.string.collect_ai_latency_detail,
        needsAccessibility = true,
        needsUsageAccess = false
    ),
    SNS_SESSION(
        "collect_sns_session",
        R.string.collect_sns_session,
        R.string.collect_sns_session_detail,
        needsAccessibility = false,
        needsUsageAccess = true
    ),
    SNS_TAPS(
        "collect_sns_taps",
        R.string.collect_sns_taps,
        R.string.collect_sns_taps_detail,
        needsAccessibility = true,
        needsUsageAccess = false
    ),
    SNS_SCROLLS(
        "collect_sns_scrolls",
        R.string.collect_sns_scrolls,
        R.string.collect_sns_scrolls_detail,
        needsAccessibility = true,
        needsUsageAccess = false
    )
}

object CollectFlags {
    fun chosen(context: Context, item: CollectItem): Boolean =
        Prefs.isCollectEnabled(context, item)

    fun active(context: Context, item: CollectItem): Boolean =
        Prefs.isLoggingEnabled(context) && Prefs.isCollectEnabled(context, item)

    fun trackLlmForeground(context: Context): Boolean =
        active(context, CollectItem.AI_SESSION) ||
            active(context, CollectItem.AI_PROMPT_FREQ) ||
            active(context, CollectItem.AI_PROMPT_LEN) ||
            active(context, CollectItem.AI_LATENCY) ||
            active(context, CollectItem.PHONE_TYPO) ||
            active(context, CollectItem.PHONE_COPY_PASTE)

    fun trackSnsForeground(context: Context): Boolean =
        active(context, CollectItem.SNS_SESSION) ||
            active(context, CollectItem.SNS_TAPS) ||
            active(context, CollectItem.SNS_SCROLLS) ||
            active(context, CollectItem.PHONE_COPY_PASTE)

    fun llmTyping(context: Context): Boolean =
        active(context, CollectItem.AI_PROMPT_FREQ) ||
            active(context, CollectItem.AI_PROMPT_LEN) ||
            active(context, CollectItem.AI_LATENCY)
}
