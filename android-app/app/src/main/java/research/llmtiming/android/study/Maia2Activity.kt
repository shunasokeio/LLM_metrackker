package research.llmtiming.android.study

import android.os.Bundle
import android.view.View
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import research.llmtiming.android.Prefs
import research.llmtiming.android.R
import research.llmtiming.android.databinding.ActivityMaiaBinding
import research.llmtiming.android.sync.UploadScheduler
import java.util.Locale

class Maia2Activity : AppCompatActivity() {
    private lateinit var binding: ActivityMaiaBinding
    private val groups = mutableMapOf<Int, RadioGroup>()
    private var slot: Int = 0
    private var brief: Boolean = false
    private var extensive: Boolean = false
    private var stateOrder: IntArray? = null
    private var displayItems: List<MaiaItem?>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!AuthSession.requireUserOrLogin(this)) return
        binding = ActivityMaiaBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.buttonLanguage.setOnClickListener { LanguagePicker.show(this) }
        binding.buttonMaiaSubmit.setOnClickListener { onSubmit() }
        binding.buttonMaiaDone.setOnClickListener { finish() }
        if (savedInstanceState != null) {
            stateOrder = savedInstanceState.getIntArray(ORDER_STATE)
            displayItems = decodeOrder(savedInstanceState.getIntArray(ORDER_STATE))
        }
        if (!applyIntent(intent)) return
        if (savedInstanceState != null) restoreAnswers(savedInstanceState)
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        stateOrder = null
        displayItems = null
        applyIntent(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt(SLOT_STATE, slot)
        outState.putBoolean(EXTENSIVE_STATE, extensive)
        displayItems?.let { outState.putIntArray(ORDER_STATE, encodeOrder(it)) }
        outState.putBoolean(SUBMITTED_STATE, binding.blockResults.visibility == View.VISIBLE)
        outState.putIntegerArrayList(ANSWERS_STATE, ArrayList(formItems().map { item ->
            val group = groups[item.number]
            val checked = group?.findViewById<RadioButton>(group.checkedRadioButtonId)
            checked?.tag as? Int ?: -1
        }))
        super.onSaveInstanceState(outState)
    }

    private fun restoreAnswers(state: Bundle) {
        displayItems = decodeOrder(state.getIntArray(ORDER_STATE))
        val previousSlot = state.getInt(SLOT_STATE, slot)
        val previousExtensive = state.getBoolean(EXTENSIVE_STATE, extensive)
        if (previousSlot != slot || previousExtensive != extensive) {
            slot = previousSlot
            extensive = previousExtensive
            brief = !MaiaPrompts.state(this).opensTrait(MaiaPrompt(slot, extensive))
            binding.labelMaiaTitle.setText(if (brief) R.string.maia_brief_title else R.string.maia_full_title)
            binding.labelMaiaInstructions.setText(
                if (brief) R.string.maia_brief_instructions else R.string.maia_form_instructions
            )
            renderForm()
        }
        val answers = state.getIntegerArrayList(ANSWERS_STATE).orEmpty()
        formItems().forEachIndexed { index, item ->
            val option = answers.getOrNull(index) ?: -1
            val group = groups[item.number]
            if (option in 0 until Maia2.OPTION_COUNT && group != null) {
                (group.getChildAt(option) as RadioButton).isChecked = true
            }
        }
        if (state.getBoolean(SUBMITTED_STATE)) {
            val scores = formItems().mapNotNull { item ->
                val option = answers.getOrNull(formItems().indexOf(item)) ?: return@mapNotNull null
                if (option !in 0 until Maia2.OPTION_COUNT) return@mapNotNull null
                item.number to Maia2.optionScore(item, option)
            }.toMap()
            binding.blockForm.visibility = View.GONE
            binding.blockResults.visibility = View.VISIBLE
            binding.labelMaiaResults.text = localizedScoreSummary(scores)
        }
    }

    /**
     * Opens the prompt the notification belongs to if it is still open;
     * otherwise whatever is open now (see MaiaDayState.nextIncomplete).
     * With nothing open, says so and closes instead of falling back to a form.
     */
    private fun applyIntent(intent: android.content.Intent): Boolean {
        val requested = MaiaPrompt(
            intent.getIntExtra(MaiaNotifier.EXTRA_SLOT, -1),
            intent.getBooleanExtra(MaiaNotifier.EXTRA_EXTENSIVE, false)
        )
        val now = System.currentTimeMillis()
        val today = MaiaPrompts.state(this, now)
        val pick = if (today.isOpen(requested, now)) requested else today.nextIncomplete(now)
        if (pick == null) {
            Toast.makeText(this, R.string.maia_today_done, Toast.LENGTH_LONG).show()
            finish()
            return false
        }
        slot = pick.slot
        extensive = pick.extensive
        brief = !today.opensTrait(pick)
        if (displayItems == null) {
            displayItems = shuffledForm()
        }
        binding.labelMaiaTitle.setText(if (brief) R.string.maia_brief_title else R.string.maia_full_title)
        binding.labelMaiaInstructions.setText(
            if (brief) R.string.maia_brief_instructions else R.string.maia_form_instructions
        )
        binding.blockForm.visibility = View.VISIBLE
        binding.blockResults.visibility = View.GONE
        renderForm()
        return true
    }

    private fun formItems(): List<MaiaItem> =
        (displayItems ?: shuffledForm()).filterNotNull()

    private fun shuffledForm(): List<MaiaItem?> {
        val source = if (brief) Maia2.stateItems else Maia2.traitItems
        val mixed = source.shuffled().map<MaiaItem, MaiaItem?> { it }.toMutableList()
        mixed.add((0..mixed.size).random(), null)
        return mixed
    }

    private fun encodeOrder(items: List<MaiaItem?>): IntArray =
        items.map { it?.number ?: ATTENTION_NUMBER }.toIntArray()

    private fun decodeOrder(order: IntArray?): List<MaiaItem?>? {
        if (order == null) return null
        val byNumber = (Maia2.traitItems + Maia2.stateItems).associateBy { it.number }
        return order.map { number ->
            if (number == ATTENTION_NUMBER) null
            else byNumber[number] ?: return null
        }
    }

    private fun renderForm() {
        binding.containerQuestions.removeAllViews()
        groups.clear()
        val domains = resources.getStringArray(R.array.maia_domains)
        for (item in displayItems ?: shuffledForm()) {
            if (item == null) {
                binding.containerQuestions.addView(attentionRow())
                continue
            }
            val section = Maia2.sections.first { section -> section.items.any { it.number == item.number } }
            val header = layoutInflater.inflate(
                R.layout.item_maia_section,
                binding.containerQuestions,
                false
            ) as TextView
            header.text = domains[section.domain - 1]
            binding.containerQuestions.addView(header)
            binding.containerQuestions.addView(questionRow(item))
        }
    }

    private fun attentionRow(): View {
        val row = layoutInflater.inflate(R.layout.item_maia_question, binding.containerQuestions, false)
        row.findViewById<TextView>(R.id.labelMaiaQuestion).text =
            getString(if (brief) R.string.maia_attention_state else R.string.maia_attention)
        val group = row.findViewById<RadioGroup>(R.id.groupMaiaOptions)
        addOptions(group)
        groups[ATTENTION_NUMBER] = group
        return row
    }

    private fun questionRow(item: MaiaItem): View {
        val row = layoutInflater.inflate(R.layout.item_maia_question, binding.containerQuestions, false)
        val question = if (brief) {
            val index = Maia2.stateItems.indexOfFirst { it.number == item.number }
            resources.getStringArray(R.array.maia_state_questions)[index]
        } else {
            resources.getStringArray(R.array.maia_questions)[item.number - 1]
        }
        row.findViewById<TextView>(R.id.labelMaiaQuestion).text =
            getString(R.string.maia_item, item.number, question)
        val group = row.findViewById<RadioGroup>(R.id.groupMaiaOptions)
        addOptions(group)
        groups[item.number] = group
        return row
    }

    /**
     * Trait form: 1 Never … 5 Always. State form: 0 Not at all … 5 Very strong,
     * with only the two ends labelled.
     */
    private fun addOptions(group: RadioGroup) {
        val labels = resources.getStringArray(
            if (brief) R.array.maia_state_options else R.array.maia_options
        )
        for (index in labels.indices) {
            val value = Maia2.optionValue(index)
            val button = RadioButton(this).apply {
                id = View.generateViewId()
                text = if (labels[index].isBlank()) {
                    value.toString()
                } else {
                    getString(R.string.maia_option, value, labels[index])
                }
                tag = index
                minHeight = (48 * resources.displayMetrics.density).toInt()
            }
            group.addView(button)
        }
    }

    private fun onSubmit() {
        val items = formItems()
        val answers = linkedMapOf<Int, Int>()
        val missing = mutableListOf<Int>()
        val attention = groups[ATTENTION_NUMBER]
        if (attention != null && attention.checkedRadioButtonId == View.NO_ID) {
            missing += ATTENTION_NUMBER
        }
        for (item in items) {
            val group = groups[item.number] ?: continue
            val checkedId = group.checkedRadioButtonId
            if (checkedId == View.NO_ID) {
                missing += item.number
                continue
            }
            val index = group.findViewById<RadioButton>(checkedId).tag as Int
            answers[item.number] = Maia2.optionScore(item, index)
        }
        if (missing.isNotEmpty()) {
            binding.labelMaiaError.visibility = View.VISIBLE
            binding.labelMaiaError.text = getString(
                R.string.maia_incomplete,
                missing.size,
                missing.joinToString(", ")
            )
            Toast.makeText(
                this,
                if (brief) R.string.maia_incomplete_brief_toast else R.string.maia_incomplete_toast,
                Toast.LENGTH_LONG
            ).show()
            return
        }
        binding.labelMaiaError.visibility = View.GONE
        save(answers, items)
        binding.blockForm.visibility = View.GONE
        binding.blockResults.visibility = View.VISIBLE
        binding.labelMaiaResults.text = localizedScoreSummary(answers)
    }

    private fun save(scoresByItem: Map<Int, Int>, items: List<MaiaItem>) {
        val pid = Prefs.participantId(this)
        val ts = System.currentTimeMillis()
        val form = if (brief) "state" else "trait"
        val source = if (extensive) "extensive" else "hour"
        for (item in items) {
            val score = scoresByItem[item.number] ?: continue
            StudyLog.record(
                this,
                module = "maia2",
                eventType = "item",
                nReal = item.number.toLong(),
                nReport = score.toLong(),
                note = "slot=$slot form=$form source=$source" +
                    if (item.reverseScored) " reverse" else "",
                timestamp = ts
            )
        }
        val summary = Maia2.sections.joinToString(";") { section ->
            val avg = Maia2.subscaleAverage(section, scoresByItem) ?: return@joinToString ""
            "${section.name}=${"%.2f".format(avg)}"
        }
        val attentionGroup = groups[ATTENTION_NUMBER]
        val attentionIndex = attentionGroup?.findViewById<RadioButton>(
            attentionGroup.checkedRadioButtonId
        )?.tag as? Int
        // Trait asks for "Often" (value 4); the right-now form asks for "3".
        val attentionPass = attentionIndex == if (brief) ATTENTION_EXPECTED_STATE else ATTENTION_EXPECTED
        StudyLog.record(
            this,
            module = "maia2",
            eventType = "completed",
            note = "slot=$slot form=$form source=$source attention=" +
                (if (attentionPass) "pass" else "fail") + ";$summary",
            timestamp = ts
        )
        StudyLog.record(
            this,
            module = "maia2",
            eventType = "attention",
            nReport = attentionIndex?.let { Maia2.optionValue(it) }?.toLong(),
            note = "slot=$slot form=$form source=$source attention=" + if (attentionPass) "pass" else "fail",
            timestamp = ts
        )
        MaiaPrompts.markAnswered(this, MaiaPrompt(slot, extensive), trait = !brief, now = ts)
        MaiaNotifier.cancel(this)
        Prefs.setMaiaSummary(this, localizedScoreSummary(scoresByItem))
        MaiaScheduler.ensure(this)
        TrackingNotifier.update(this)
        UploadScheduler.enqueueNow(this)
        Toast.makeText(this, getString(R.string.maia_saved, pid.ifBlank { "—" }), Toast.LENGTH_SHORT).show()
    }

    private fun localizedScoreSummary(scoresByItem: Map<Int, Int>): String {
        val domains = resources.getStringArray(R.array.maia_domains)
        return buildString {
            append(
                getString(
                    if (brief) R.string.maia_score_explanation_state else R.string.maia_score_explanation
                )
            )
            for (section in Maia2.sections) {
                if (Maia2.subscaleAverage(section, scoresByItem) == null) continue
                val average = Maia2.subscaleAverage(section, scoresByItem)
                append('\n')
                append(getString(R.string.maia_domain, section.domain, domains[section.domain - 1]))
                append(": ")
                append(average?.let { String.format(Locale.US, "%.2f", it) } ?: getString(R.string.hub_duration_none))
            }
        }
    }

    companion object {
        private const val SLOT_STATE = "maia_slot_state"
        private const val EXTENSIVE_STATE = "maia_extensive_state"
        private const val ANSWERS_STATE = "maia_answers_state"
        private const val SUBMITTED_STATE = "maia_submitted_state"
        private const val ORDER_STATE = "maia_order_state"
        private const val ATTENTION_NUMBER = -1
        private const val ATTENTION_EXPECTED = 3
        private const val ATTENTION_EXPECTED_STATE = 2
    }
}
