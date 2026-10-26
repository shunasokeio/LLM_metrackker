package research.llmtiming.android.study

import android.content.Context
import research.llmtiming.android.OverlayPackages

/**
 * UsageStats still powers screen/unlock sampling. app_open is written by the
 * accessibility service when a package comes to focus. The next app_open is
 * the previous session's end — no app_close row.
 */
object UsageRecorder {
    @Suppress("UNUSED_PARAMETER")
    fun ingest(context: Context) {
        // no-op
    }
}

/** Home screen, IME, and system UI — not study phone-use apps. */
internal object PhoneNoise {
    private val homes = setOf(
        "com.miui.home",
        "com.sonymobile.home",
        "com.bbk.launcher2",
        "com.vivo.launcher"
    )

    fun ignore(pkg: String): Boolean {
        if (pkg.isBlank()) return true
        if (pkg == "android" || pkg == "com.android.systemui") return true
        if (pkg.contains("permissioncontroller")) return true
        if (OverlayPackages.isOverlay(pkg)) return true
        return isHome(pkg)
    }

    fun isHome(pkg: String): Boolean =
        pkg.contains("launcher", ignoreCase = true) || pkg in homes
}
