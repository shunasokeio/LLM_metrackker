package research.llmtiming.android.study

import org.junit.Assert.assertEquals
import org.junit.Test
import research.llmtiming.android.Allowlist

class AppFocusTest {
    private fun gpt() = AppFocus { Allowlist.contains(it) }

    @Test
    fun extraChatGptWindowsAreOneSession() {
        val focus = gpt()
        val a = focus.onFocusedWindow(Allowlist.CHATGPT, 1_000, true)
        val b = focus.onFocusedWindow(Allowlist.CHATGPT, 1_200, true)
        val c = focus.onFocusedWindow(Allowlist.CHATGPT, 1_400, true)
        assertEquals(1, a.size)
        assertEquals(emptyList<AppFocus.Change>(), b)
        assertEquals(emptyList<AppFocus.Change>(), c)
        assertEquals(Allowlist.CHATGPT, focus.packageName)
    }

    @Test
    fun otherAppEndsSessionAtThatTime() {
        val focus = gpt()
        focus.onFocusedWindow(Allowlist.CHATGPT, 1_000, true)
        val changes = focus.onFocusedWindow("com.android.chrome", 5_000, false)
        assertEquals(
            listOf(AppFocus.Change.Ended(Allowlist.CHATGPT, 5_000, 4_000)),
            changes
        )
        assertEquals(null, focus.packageName)
    }

    @Test
    fun staleChatGptEventAfterLeaveDoesNotRestart() {
        val focus = gpt()
        focus.onFocusedWindow(Allowlist.CHATGPT, 1_000, true)
        focus.onFocusedWindow("com.android.launcher3", 5_000, false)
        val stale = focus.onFocusedWindow(Allowlist.CHATGPT, 5_100, false)
        assertEquals(emptyList<AppFocus.Change>(), stale)
        assertEquals(null, focus.packageName)
    }

    @Test
    fun endNowThenStaleChatGptDoesNotRestart() {
        val focus = gpt()
        focus.onFocusedWindow(Allowlist.CHATGPT, 1_000, true)
        focus.endNow(5_000, "research.llmtiming.android")
        val stale = focus.onFocusedWindow(Allowlist.CHATGPT, 5_200, false)
        assertEquals(emptyList<AppFocus.Change>(), stale)
        assertEquals(null, focus.packageName)
    }

    @Test
    fun realReturnStartsANewSession() {
        val focus = gpt()
        focus.onFocusedWindow(Allowlist.CHATGPT, 1_000, true)
        focus.onFocusedWindow("com.android.launcher3", 5_000, false)
        val again = focus.onFocusedWindow(Allowlist.CHATGPT, 9_000, true)
        assertEquals(listOf(AppFocus.Change.Started(Allowlist.CHATGPT, 9_000)), again)
    }
}
