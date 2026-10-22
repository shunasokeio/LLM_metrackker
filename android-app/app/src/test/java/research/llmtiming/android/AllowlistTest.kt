package research.llmtiming.android

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AllowlistTest {
    @Test
    fun acceptsKnownAiPackages() {
        assertTrue(Allowlist.contains("com.openai.chatgpt"))
        assertTrue(Allowlist.contains("com.anthropic.claude"))
        assertTrue(Allowlist.contains("com.google.android.apps.bard"))
    }

    @Test
    fun rejectsEverythingElse() {
        assertFalse(Allowlist.contains(null))
        assertFalse(Allowlist.contains("com.android.chrome"))
        assertFalse(Allowlist.contains("com.google.android.gm"))
        assertFalse(Allowlist.contains("com.openai.chatgpt.extra"))
    }
}
