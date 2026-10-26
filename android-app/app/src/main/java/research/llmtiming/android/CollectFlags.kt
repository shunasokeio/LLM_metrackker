package research.llmtiming.android

import android.content.Context

/**
 * Per-item recording switches for raw events. Master logging must also be on.
 * Derived metrics (prompt frequency, latency, micro-usage, …) are computed later.
 * Defaults are on so a new install records the full event set until an item is turned off.
 */
enum class CollectItem(
    val prefKey: String,
    val titleRes: Int,
    val detailRes: Int,
    val needsAccessibility: Boolean,
    val needsUsageAccess: Boolean
) {
    APP_OPEN(
        "collect_phone_app_open",
        R.string.collect_app_open,
        R.string.collect_app_open_detail,
        needsAccessibility = true,
        needsUsageAccess = false
    ),
    SCREEN(
        "collect_phone_screen",
        R.string.collect_screen,
        R.string.collect_screen_detail,
        needsAccessibility = false,
        needsUsageAccess = false
    ),
    TEXT(
        "collect_text",
        R.string.collect_text,
        R.string.collect_text_detail,
        needsAccessibility = true,
        needsUsageAccess = false
    ),
    COPY_PASTE(
        "collect_phone_copy_paste",
        R.string.collect_copy_paste,
        R.string.collect_copy_paste_detail,
        needsAccessibility = true,
        needsUsageAccess = false
    ),
    CLICKS(
        "collect_clicks",
        R.string.collect_clicks,
        R.string.collect_clicks_detail,
        needsAccessibility = true,
        needsUsageAccess = false
    ),
    SCROLLS(
        "collect_scrolls",
        R.string.collect_scrolls,
        R.string.collect_scrolls_detail,
        needsAccessibility = true,
        needsUsageAccess = false
    )
}

object CollectFlags {
    fun chosen(context: Context, item: CollectItem): Boolean =
        Prefs.isCollectEnabled(context, item)

    fun active(context: Context, item: CollectItem): Boolean =
        Prefs.isLoggingEnabled(context) && Prefs.isCollectEnabled(context, item)
}
