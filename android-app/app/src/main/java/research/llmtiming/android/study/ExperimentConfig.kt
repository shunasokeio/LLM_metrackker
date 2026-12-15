package research.llmtiming.android.study

import research.llmtiming.android.SocialAllowlist

/**
 * TEST protocol defaults. Not a real IRB study.
 * Cyberoception metrics from Okoshi et al., CHI 2025.
 */
object ExperimentConfig {
    const val STUDY_ID = "pilot2"
    const val MIN_SDK = 26
    const val STUDY_TITLE = "TEST: Cyberoception + LLM timing"
    const val MICRO_USAGE_MAX_MS = 5_000L

    val snsPackages: Set<String> get() = SocialAllowlist.packages
}
