package research.llmtiming.android.study

import java.util.Locale

/**
 * MAIA-2 items and scoring copied from Mehling et al. (2018).
 * Option labels are Never → Always. Reverse-scored items store
 * Never=5 … Always=0, matching the printed form.
 */
data class MaiaItem(
    val number: Int,
    val text: String,
    val reverseScored: Boolean
)

data class MaiaSection(
    val domain: Int,
    val name: String,
    val items: List<MaiaItem>
)

object Maia2 {
    const val TITLE = "Multidimensional Assessment of Interoceptive Awareness – Version 2"
    const val SHORT_TITLE = "MAIA-2 · SELF-REPORT"
    const val INSTRUCTIONS =
        "Below you will find a list of statements. Please indicate how often each statement applies to you generally in daily life."
    const val INSTRUCTIONS_MOMENTARY =
        "Please indicate how often each statement applies to you at this moment."

    const val OPTION_COUNT = 5

    /** 1 = Never … 5 = Always. Trait and state use the same five points. */
    val optionLabels: List<String> = listOf(
        "Never",
        "Rarely",
        "Occasionally",
        "Often",
        "Always"
    )

    val sections: List<MaiaSection> = listOf(
        MaiaSection(
            1, "Noticing",
            listOf(
                item(1, "When I am tense I notice where the tension is located in my body."),
                item(2, "I notice when I am uncomfortable in my body."),
                item(3, "I notice where in my body I am comfortable."),
                item(4, "I notice changes in my breathing, such as whether it slows down or speeds up.")
            )
        ),
        MaiaSection(
            2, "Not-Distracting",
            listOf(
                item(5, "I ignore physical tension or discomfort until they become more severe.", reverse = true),
                item(6, "I distract myself from sensations of discomfort.", reverse = true),
                item(7, "When I feel pain or discomfort, I try to power through it.", reverse = true),
                item(8, "I try to ignore pain.", reverse = true),
                item(9, "I push feelings of discomfort away by focusing on something.", reverse = true),
                item(
                    10,
                    "When I feel unpleasant body sensations, I occupy myself with something else so I don't have to feel them.",
                    reverse = true
                )
            )
        ),
        MaiaSection(
            3, "Not-Worrying",
            listOf(
                item(11, "When I feel physical pain, I become upset.", reverse = true),
                item(12, "I start to worry that something is wrong if I feel any discomfort.", reverse = true),
                item(13, "I can notice an unpleasant body sensation without worrying about it."),
                item(14, "I can stay calm and not worry when I have feelings of discomfort or pain."),
                item(15, "When I am in discomfort or pain I can't get it out of my mind.", reverse = true)
            )
        ),
        MaiaSection(
            4, "Attention Regulation",
            listOf(
                item(16, "I can pay attention to my breath without being distracted by things happening around me."),
                item(
                    17,
                    "I can maintain awareness of my inner bodily sensations even when there is a lot going on around me."
                ),
                item(18, "When I am in conversation with someone, I can pay attention to my posture."),
                item(19, "I can return awareness to my body if I am distracted."),
                item(20, "I can refocus my attention from thinking to sensing my body."),
                item(21, "I can maintain awareness of my whole body even when a part of me is in pain or discomfort."),
                item(22, "I am able to consciously focus on my body as a whole.")
            )
        ),
        MaiaSection(
            5, "Emotional Awareness",
            listOf(
                item(23, "I notice how my body changes when I am angry."),
                item(24, "When something is wrong in my life I can feel it in my body."),
                item(25, "I notice that my body feels different after a peaceful experience."),
                item(26, "I notice that my breathing becomes free and easy when I feel comfortable."),
                item(27, "I notice how my body changes when I feel happy / joyful.")
            )
        ),
        MaiaSection(
            6, "Self-Regulation",
            listOf(
                item(28, "When I feel overwhelmed I can find a calm place inside."),
                item(29, "When I bring awareness to my body I feel a sense of calm."),
                item(30, "I can use my breath to reduce tension."),
                item(31, "When I am caught up in thoughts, I can calm my mind by focusing on my body/breathing.")
            )
        ),
        MaiaSection(
            7, "Body Listening",
            listOf(
                item(32, "I listen for information from my body about my emotional state."),
                item(33, "When I am upset, I take time to explore how my body feels."),
                item(34, "I listen to my body to inform me about what to do.")
            )
        ),
        MaiaSection(
            8, "Trusting",
            listOf(
                item(35, "I am at home in my body."),
                item(36, "I feel my body is a safe place."),
                item(37, "I trust my body sensations.")
            )
        )
    )

    val items: List<MaiaItem> = sections.flatMap { it.items }

    val focusSections: List<MaiaSection> = sections

    /** Morning trait form: every MAIA-2 item, all eight domains. */
    val traitItems: List<MaiaItem> = items

    /**
     * One momentary item per domain. Not-Distracting and Not-Worrying stay
     * reverse-scored, matching items 6 and 12 on the trait form.
     * The activity shuffles this list each time the form opens.
     */
    val stateItems: List<MaiaItem> = listOf(
        item(3, "At this moment I notice where in my body I am comfortable."),
        item(6, "At this moment I distract myself from sensations of discomfort.", reverse = true),
        item(
            12,
            "At this moment I feel discomfort and start to worry that something is wrong.",
            reverse = true
        ),
        item(
            17,
            "At this moment there is a lot going on around me but I can maintain awareness of my inner bodily sensations."
        ),
        item(27, "At this moment I notice how my body changes when I feel happy or joyful."),
        item(30, "At this moment I can use my breath to reduce tension."),
        item(34, "At this moment I listen to my body to inform me about what to do."),
        item(36, "At this moment I feel my body is a safe place.")
    )

    val momentaryItems: List<MaiaItem> get() = stateItems

    /**
     * Both forms use five points scored 1-5. The trait form is labelled
     * Never … Always; the right-now form is labelled at the ends only,
     * 1 = Not at all … 5 = Very strong, because frequency words do not fit
     * a single moment. Reverse-scored items store 6 - choice on both.
     */
    fun optionValue(index: Int): Int = index + 1

    fun optionScore(item: MaiaItem, neverToAlwaysIndex: Int): Int {
        require(neverToAlwaysIndex in 0 until OPTION_COUNT)
        val score = neverToAlwaysIndex + 1
        return if (item.reverseScored) (OPTION_COUNT + 1) - score else score
    }

    fun optionCaption(item: MaiaItem, neverToAlwaysIndex: Int): String {
        val score = optionScore(item, neverToAlwaysIndex)
        return "$score  ${optionLabels[neverToAlwaysIndex].uppercase()}"
    }

    fun subscaleAverage(section: MaiaSection, scoresByItem: Map<Int, Int>): Double? {
        val values = section.items.mapNotNull { scoresByItem[it.number] }
        if (values.isEmpty()) return null
        return values.sum().toDouble() / values.size
    }

    fun scoreSummary(scoresByItem: Map<Int, Int>): String {
        return buildString {
            append("Each subscale is the average of its items, from 1 to 5. These three domains are scored separately. There is no total score.\n")
            for (section in sections) {
                val avg = subscaleAverage(section, scoresByItem)
                append("\nDOMAIN ${section.domain} ${section.name}: ")
                append(if (avg == null) "—" else String.format(Locale.US, "%.2f", avg))
            }
        }
    }

    private fun item(number: Int, text: String, reverse: Boolean = false) =
        MaiaItem(number, text, reverse)
}
