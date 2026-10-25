package research.llmtiming.android

/**
 * Packages that appear as AccessibilityEvent.packageName while a study app is
 * still in the foreground (keyboard window, system UI). They must not close a
 * session and must not be stored as app_package.
 */
object OverlayPackages {
    val known: Set<String> = setOf(
        "android",
        "com.android.systemui",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.google.android.inputmethod.latin",
        "com.google.android.apps.inputmethod.hindi",
        "com.samsung.android.honeyboard",
        "com.sec.android.inputmethod",
        "com.touchtype.swiftkey",
        "com.microsoft.swiftkey",
        "com.sohu.inputmethod.sogouoem",
        "com.menny.android.anysoftkeyboard"
    )

    fun isKeyboard(packageName: String, imePackages: Set<String> = emptySet()): Boolean {
        if (Allowlist.contains(packageName)) return false
        if (packageName in imePackages) return true
        return packageName.contains("inputmethod") ||
            packageName.contains("honeyboard") ||
            packageName.contains("swiftkey") ||
            packageName.contains("anysoftkeyboard")
    }

    fun isOverlay(packageName: String, imePackages: Set<String> = emptySet()): Boolean {
        if (Allowlist.contains(packageName)) return false
        if (packageName in known) return true
        if (isKeyboard(packageName, imePackages)) return true
        return false
    }
}
