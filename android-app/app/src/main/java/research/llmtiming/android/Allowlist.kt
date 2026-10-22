package research.llmtiming.android

/**
 * Target AI apps. Package names verified from Google Play URLs
 * (`?id=` is the applicationId). Re-verify on a device with:
 *   adb shell pm list packages | grep -E 'openai|anthropic|bard|gemini'
 */
object Allowlist {
    const val CHATGPT = "com.openai.chatgpt"
    const val CLAUDE = "com.anthropic.claude"
    const val GEMINI = "com.google.android.apps.bard"

    val packages: Set<String> = setOf(CHATGPT, CLAUDE, GEMINI)

    fun contains(packageName: CharSequence?): Boolean {
        if (packageName == null) return false
        return packages.contains(packageName.toString())
    }

    fun displayName(packageName: String): String = when (packageName) {
        CHATGPT -> "ChatGPT"
        CLAUDE -> "Claude"
        GEMINI -> "Gemini"
        else -> packageName
    }
}
