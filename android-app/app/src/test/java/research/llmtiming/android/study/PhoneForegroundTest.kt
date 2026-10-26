package research.llmtiming.android.study

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import research.llmtiming.android.Allowlist

class PhoneForegroundTest {
    private val self = "research.llmtiming.android"
    private val ime = setOf("com.google.android.inputmethod.latin")

    @Test
    fun keyboardKeepsPreviousApp() {
        val chrome = PhoneForeground.next("com.android.chrome", null, self, ime)
        assertEquals("com.android.chrome", chrome)
        assertEquals(
            "com.android.chrome",
            PhoneForeground.next("com.google.android.inputmethod.latin", chrome, self, ime)
        )
        assertEquals(
            "com.android.chrome",
            PhoneForeground.attribute("com.google.android.inputmethod.latin", chrome, ime)
        )
    }

    @Test
    fun homeClearsAppButCollectorDoesNot() {
        val gpt = PhoneForeground.next(Allowlist.CHATGPT, null, self, ime)
        assertNull(PhoneForeground.next("com.google.android.apps.nexuslauncher", gpt, self, ime))
        assertEquals(gpt, PhoneForeground.next(self, gpt, self, ime))
    }

    @Test
    fun typingInChromeIsAttributedToChrome() {
        assertEquals(
            "com.android.chrome",
            PhoneForeground.attribute("com.android.chrome", Allowlist.CHATGPT, ime)
        )
    }
}
