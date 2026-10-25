package research.llmtiming.android.study

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import research.llmtiming.android.Allowlist

class PhoneNoiseTest {
    @Test
    fun homeAndSystemUiAreIgnored() {
        assertTrue(PhoneNoise.isHome("com.google.android.apps.nexuslauncher"))
        assertTrue(PhoneNoise.ignore("com.google.android.apps.nexuslauncher"))
        assertTrue(PhoneNoise.ignore("com.android.launcher3"))
        assertTrue(PhoneNoise.ignore("com.sec.android.app.launcher"))
        assertTrue(PhoneNoise.ignore("com.miui.home"))
        assertTrue(PhoneNoise.ignore("com.android.systemui"))
        assertTrue(PhoneNoise.ignore("com.google.android.inputmethod.latin"))
    }

    @Test
    fun studyAndUserAppsAreKept() {
        assertFalse(PhoneNoise.ignore(Allowlist.CHATGPT))
        assertFalse(PhoneNoise.ignore("com.android.chrome"))
        assertFalse(PhoneNoise.ignore("com.instagram.android"))
    }
}
