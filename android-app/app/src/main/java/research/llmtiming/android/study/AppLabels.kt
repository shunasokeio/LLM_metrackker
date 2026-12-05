package research.llmtiming.android.study

import research.llmtiming.android.Allowlist

object AppLabels {
    fun of(packageName: String): String {
        if (packageName.isBlank()) return "—"
        if (Allowlist.contains(packageName)) return Allowlist.displayName(packageName)
        return when (packageName) {
            "com.instagram.android" -> "Instagram"
            "com.twitter.android", "com.x.android" -> "X"
            "jp.naver.line.android" -> "LINE"
            "com.facebook.katana" -> "Facebook"
            "com.facebook.orca" -> "Messenger"
            "com.zhiliaoapp.musically", "com.ss.android.ugc.trill" -> "TikTok"
            "com.snapchat.android" -> "Snapchat"
            "com.whatsapp" -> "WhatsApp"
            "com.Slack" -> "Slack"
            else -> packageName.substringAfterLast('.').replace('_', ' ')
        }
    }
}
