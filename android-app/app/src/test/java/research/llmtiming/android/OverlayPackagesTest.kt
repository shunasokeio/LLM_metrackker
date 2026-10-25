package research.llmtiming.android

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayPackagesTest {
    @Test
    fun keyboardAndSystemUiDoNotCountAsStudyApps() {
        assertTrue(OverlayPackages.isKeyboard("com.google.android.inputmethod.latin"))
        assertTrue(OverlayPackages.isKeyboard("com.samsung.android.honeyboard"))
        assertFalse(OverlayPackages.isKeyboard("com.android.systemui"))
        assertTrue(OverlayPackages.isOverlay("com.google.android.inputmethod.latin"))
        assertTrue(OverlayPackages.isOverlay("com.samsung.android.honeyboard"))
        assertTrue(OverlayPackages.isOverlay("com.android.systemui"))
        assertTrue(OverlayPackages.isOverlay("com.vendor.ime", setOf("com.vendor.ime")))
        assertFalse(OverlayPackages.isOverlay(Allowlist.CHATGPT))
        assertFalse(OverlayPackages.isOverlay("com.android.chrome"))
        assertFalse(OverlayPackages.isOverlay(SocialAllowlist.packages.first()))
    }
}
