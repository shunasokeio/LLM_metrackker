package research.llmtiming.android.study

import research.llmtiming.android.OverlayPackages

/**
 * Which app a phone-wide copy / paste / delete belongs to.
 * Keyboard and system UI keep the previous app; home and this collector clear it.
 */
object PhoneForeground {
    fun next(
        pkg: String,
        current: String?,
        selfPackage: String,
        imePackages: Set<String> = emptySet()
    ): String? {
        if (pkg.isBlank()) return current
        if (pkg == selfPackage) return current
        if (OverlayPackages.isOverlay(pkg, imePackages)) return current
        if (PhoneNoise.isHome(pkg)) return null
        return pkg
    }

    fun attribute(
        eventPkg: String,
        lastAppPkg: String?,
        imePackages: Set<String> = emptySet()
    ): String? {
        if (eventPkg.isBlank()) return lastAppPkg
        if (OverlayPackages.isOverlay(eventPkg, imePackages)) return lastAppPkg
        if (PhoneNoise.isHome(eventPkg)) return lastAppPkg
        return eventPkg
    }
}
