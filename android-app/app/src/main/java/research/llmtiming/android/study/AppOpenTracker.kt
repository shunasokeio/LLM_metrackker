package research.llmtiming.android.study

/**
 * One app_open when the active application package changes.
 *
 * Incoming vs outgoing windows are filtered before this tracker runs.
 * Home (null) clears immediately so a later reopen of the same package is
 * a new open.
 */
class AppOpenTracker {
    var openPkg: String? = null
        private set

    data class Opened(val packageName: String, val at: Long)

    fun onResumed(pkg: String, at: Long): Opened? {
        if (pkg == openPkg) return null
        openPkg = pkg
        return Opened(pkg, at)
    }

    fun onHome() {
        openPkg = null
    }
}
