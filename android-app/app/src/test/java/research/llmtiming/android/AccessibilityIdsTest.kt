package research.llmtiming.android

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessibilityIdsTest {
    private val pkg = "research.llmtiming.android"
    private val cls = "research.llmtiming.android.TimingAccessibilityService"

    @Test
    fun matchesStockFlattenedName() {
        assertTrue(
            AccessibilityIds.matches(
                "$pkg/$cls:com.google.android.marvin.talkback/.TalkBackService",
                pkg,
                cls
            )
        )
    }

    @Test
    fun matchesMiuiShortComponentName() {
        assertTrue(
            AccessibilityIds.matches(
                "$pkg/.TimingAccessibilityService",
                pkg,
                cls
            )
        )
        assertTrue(
            AccessibilityIds.matches(
                "com.miui.securitycenter/.Foo;$pkg/.TimingAccessibilityService",
                pkg,
                cls
            )
        )
    }

    @Test
    fun emptyOrUnrelatedIsOff() {
        assertFalse(AccessibilityIds.matches(null, pkg, cls))
        assertFalse(AccessibilityIds.matches("", pkg, cls))
        assertFalse(
            AccessibilityIds.matches(
                "com.google.android.marvin.talkback/.TalkBackService",
                pkg,
                cls
            )
        )
    }
}
