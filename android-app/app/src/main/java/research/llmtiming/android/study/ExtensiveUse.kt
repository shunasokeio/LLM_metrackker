package research.llmtiming.android.study

import research.llmtiming.android.Allowlist
import research.llmtiming.android.SocialAllowlist

/**
 * Extensive use: at least EXTENSIVE_USE_MS of continuous time in LLM or
 * social apps. It sends the 8-item form as that hour's one prompt, in place
 * of the random-time prompt (see MaiaSchedule).
 *
 * Continuous means a run of qualifying apps in the foreground. Moving
 * between two qualifying apps (Instagram → LINE) keeps the run going; home,
 * any other app, or the screen turning off ends it. The keyboard, system UI
 * and this app do not change the foreground app, so they do not end it.
 */
object ExtensiveUse {
    /** Package names checked against Google Play listings; verify on a device with `adb shell pm list packages`. */
    private val extraLlm = setOf(
        "com.microsoft.copilot",
        "ai.perplexity.app.android",
        "com.deepseek.chat",
        "ai.x.grok",
        "com.facebook.stella", // Meta AI
        "com.poe.android",
        "ai.mistral.chat",
        "ai.character.app",
        "com.larus.nova", // Doubao
        "com.moonshot.kimichat"
    )

    private val extraSocial = setOf(
        "com.instagram.lite",
        "com.instagram.barcelona", // Threads
        "com.facebook.lite",
        "com.facebook.mlite", // Messenger Lite
        "com.zhiliaoapp.musically.go", // TikTok Lite
        "com.ss.android.ugc.aweme", // Douyin
        "com.whatsapp.w4b", // WhatsApp Business
        "org.telegram.messenger",
        "com.discord",
        "com.reddit.frontpage",
        "com.pinterest",
        "com.linkedin.android",
        "com.tumblr",
        "xyz.blueskyweb.app",
        "com.bereal.ft",
        "com.kakao.talk",
        "com.tencent.mm", // WeChat
        "com.tencent.mobileqq",
        "com.sina.weibo",
        "com.xingin.xhs" // Xiaohongshu
    )

    fun qualifies(pkg: String?): Boolean {
        if (pkg.isNullOrBlank()) return false
        return Allowlist.contains(pkg) || SocialAllowlist.contains(pkg) ||
            pkg in extraLlm || pkg in extraSocial
    }

    /**
     * When the run may next send a prompt, or null when no run is active:
     * after 5 minutes of the run, with no wait after earlier prompts. If this
     * hour cannot take one (it already had its extensive-use prompt, or it is
     * outside 10:00–21:59), not before the next hour starts.
     */
    fun nextCheckAt(runStartedAt: Long, hourAvailable: Boolean, nextHourStart: Long): Long? {
        if (runStartedAt <= 0L) return null
        val afterRun = runStartedAt + MaiaSchedule.EXTENSIVE_USE_MS
        return if (hourAvailable) afterRun else maxOf(afterRun, nextHourStart)
    }

    fun isDue(now: Long, runStartedAt: Long): Boolean =
        runStartedAt > 0L && now >= runStartedAt + MaiaSchedule.EXTENSIVE_USE_MS
}
