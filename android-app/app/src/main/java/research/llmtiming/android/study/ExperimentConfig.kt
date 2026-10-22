package research.llmtiming.android.study

/**
 * TEST protocol defaults. Not a real IRB study.
 * Cyberoception metrics from Okoshi et al., CHI 2025.
 */
object ExperimentConfig {
    const val STUDY_ID = "TEST-CYB-001"
    const val STUDY_TITLE = "TEST: Cyberoception + LLM timing + heartbeat counting"
    const val HEARTBEAT_BPM_SIMULATED = 72
    const val HEARTBEAT_TRIAL_MS = 20_000L
    const val HEARTBEAT_REMINDER_MINUTES = 15L
    const val MICRO_USAGE_MAX_MS = 5_000L

    val snsPackages: Set<String> = setOf(
        "com.instagram.android",
        "com.twitter.android",
        "com.x.android",
        "jp.naver.line.android",
        "com.facebook.katana",
        "com.facebook.orca",
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
        "com.snapchat.android",
        "com.whatsapp"
    )
}
