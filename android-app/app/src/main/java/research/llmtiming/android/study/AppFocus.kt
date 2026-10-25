package research.llmtiming.android.study

/**
 * One session = study app is the focused window, until a different
 * (non-keyboard) window takes focus.
 *
 * Extra activities inside the same app do not start another session.
 * After the user has focused another app, a later event from the study app
 * is ignored unless UsageStats says it is in the foreground again.
 */
class AppFocus(private val tracked: (String) -> Boolean) {
    var packageName: String? = null
        private set
    var startedAt: Long? = null
        private set

    private var lastFocused: String? = null

    sealed class Change {
        data class Started(val packageName: String, val at: Long) : Change()
        data class Ended(val packageName: String, val at: Long, val durationMs: Long) : Change()
    }

    fun onFocusedWindow(pkg: String, at: Long, usageForeground: Boolean?): List<Change> {
        if (tracked(pkg)) {
            if (packageName == pkg) {
                lastFocused = pkg
                return emptyList()
            }
            val alreadyLeft = packageName == null && lastFocused != null && lastFocused != pkg
            if (alreadyLeft && usageForeground != true) {
                return emptyList()
            }
            val out = mutableListOf<Change>()
            endOpen(at)?.let { out.add(it) }
            packageName = pkg
            startedAt = at
            lastFocused = pkg
            out.add(Change.Started(pkg, at))
            return out
        }
        lastFocused = pkg
        val ended = endOpen(at)
        return if (ended == null) emptyList() else listOf(ended)
    }

    fun endNow(at: Long, nextWindowPkg: String = ""): Change.Ended? {
        lastFocused = nextWindowPkg
        return endOpen(at)
    }

    private fun endOpen(at: Long): Change.Ended? {
        val pkg = packageName ?: return null
        val start = startedAt ?: return null
        packageName = null
        startedAt = null
        val end = at.coerceAtLeast(start)
        return Change.Ended(pkg, end, end - start)
    }
}
