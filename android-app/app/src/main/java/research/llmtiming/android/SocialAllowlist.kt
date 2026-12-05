package research.llmtiming.android

/**
 * Social apps whose tap/scroll/copy/paste timing may be logged.
 * Never stores post text, messages, or media.
 */
object SocialAllowlist {
    val packages: Set<String> = setOf(
        "com.instagram.android",
        "com.twitter.android",
        "com.x.android",
        "jp.naver.line.android",
        "com.facebook.katana",
        "com.facebook.orca",
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
        "com.snapchat.android",
        "com.whatsapp",
        "com.Slack"
    )

    fun contains(packageName: CharSequence?): Boolean {
        if (packageName == null) return false
        return packages.contains(packageName.toString())
    }
}
