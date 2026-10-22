package research.llmtiming.android.study

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PhoneUsageLiveTest {
    @Before
    fun reset() {
        PhoneUsageLive.reset()
    }

    @Test
    fun countsLockAndUnlockAndIgnoresBounce() {
        val t0 = 1_000_000L
        assertTrue(PhoneUsageLive.record(PhoneUsageLive.SCREEN_ON, t0))
        assertFalse(PhoneUsageLive.record(PhoneUsageLive.SCREEN_ON, t0 + 200))
        assertTrue(PhoneUsageLive.record(PhoneUsageLive.UNLOCK, t0 + 1_000))
        assertEquals(1, PhoneUsageLive.count(PhoneUsageLive.SCREEN_ON, t0, t0 + 5_000))
        assertEquals(1, PhoneUsageLive.count(PhoneUsageLive.UNLOCK, t0, t0 + 5_000))
        assertTrue(PhoneUsageLive.record(PhoneUsageLive.SCREEN_OFF, t0 + 3_000))
        assertEquals(1, PhoneUsageLive.briefScreenCount(t0, t0 + 5_000))
        PhoneUsageLive.reset()
        assertTrue(PhoneUsageLive.record(PhoneUsageLive.SCREEN_ON, t0))
        assertTrue(PhoneUsageLive.record(PhoneUsageLive.SCREEN_OFF, t0 + 8_000))
        assertEquals(0, PhoneUsageLive.briefScreenCount(t0, t0 + 10_000))
    }
}

class UsageEventKindTest {
    @Test
    fun resumeIncludesLegacyAndModernTypes() {
        assertTrue(UsageEventKind.isResume(23))
        assertTrue(UsageEventKind.isResume(1))
        assertTrue(UsageEventKind.isPause(24))
        assertTrue(UsageEventKind.isPause(2))
        assertTrue(UsageEventKind.isScreenOn(15))
        assertTrue(UsageEventKind.isUnlock(18))
        assertFalse(UsageEventKind.isResume(15))
        assertFalse(UsageEventKind.isPause(18))
    }
}
