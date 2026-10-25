package research.llmtiming.android.study

/**
 * One open per package until a different app (or home) takes the screen.
 * Extra activities and duplicate RESUMED + MOVE_TO_FOREGROUND events
 * for the same package do not start another open.
 */
class AppOpenTracker {
    var openPkg: String? = null
        private set

    sealed class Change {
        data class Opened(val packageName: String, val at: Long) : Change()
        data class Closed(val packageName: String, val at: Long) : Change()
    }

    fun onResumed(pkg: String, at: Long): List<Change> {
        if (pkg == openPkg) return emptyList()
        val out = mutableListOf<Change>()
        openPkg?.let { out.add(Change.Closed(it, at)) }
        openPkg = pkg
        out.add(Change.Opened(pkg, at))
        return out
    }

    fun onLeft(at: Long): List<Change> {
        val pkg = openPkg ?: return emptyList()
        openPkg = null
        return listOf(Change.Closed(pkg, at))
    }
}