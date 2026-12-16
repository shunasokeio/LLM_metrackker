package research.llmtiming.android

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenTouchTest {
    @Test
    fun touchWithNothingAfterIsAPlainTap() {
        assertTrue(ScreenTouch.isPlainTap(10_000L, 0L, 9_000L, 5_000L, 0L))
    }

    @Test
    fun clickScrollTypingOrWindowChangeExplainTheTouch() {
        assertFalse(ScreenTouch.isPlainTap(10_000L, 10_120L)) // button click on finger up
        assertFalse(ScreenTouch.isPlainTap(10_000L, 0L, 10_080L)) // scroll
        assertFalse(ScreenTouch.isPlainTap(10_000L, 0L, 0L, 10_060L)) // keyboard typing
        assertFalse(ScreenTouch.isPlainTap(10_000L, 0L, 0L, 0L, 10_300L)) // app switch
        assertFalse(ScreenTouch.isPlainTap(10_000L, 9_980L)) // within the lead margin
    }

    @Test
    fun noTouchIsNoTap() {
        assertFalse(ScreenTouch.isPlainTap(0L))
    }
}
