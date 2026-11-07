package research.llmtiming.android

/**
 * MIUI and some OEMs store ENABLED_ACCESSIBILITY_SERVICES as
 * `pkg/.Class` (short) instead of `pkg/pkg.Class`, and may split on
 * ';' not ':'. Matching only flattenToString() misses those phones.
 */
object AccessibilityIds {
    fun matches(enabledList: String?, packageName: String, className: String): Boolean {
        if (enabledList.isNullOrBlank() || packageName.isBlank() || className.isBlank()) {
            return false
        }
        val shortClass = className.substringAfterLast('.')
        val tokens = enabledList.split(':', ';', ',', '\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        return tokens.any { token ->
            val lower = token.lowercase()
            val pkg = packageName.lowercase()
            val full = className.lowercase()
            val short = shortClass.lowercase()
            lower == "$pkg/$full" ||
                lower == "$pkg/.$short" ||
                lower == "$pkg/$short" ||
                (lower.contains(pkg) && (lower.contains(full) || lower.contains(short)))
        }
    }
}
