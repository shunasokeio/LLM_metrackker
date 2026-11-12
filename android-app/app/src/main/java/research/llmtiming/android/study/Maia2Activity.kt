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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!AuthSession.requireUserOrLogin(this)) return
        binding = ActivityMaiaBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.labelMaiaTitle.setText(R.string.maia_full_title)
        binding.labelMaiaInstructions.setText(R.string.maia_form_instructions)
        renderForm()
        binding.buttonMaiaSubmit.setOnClickListener { onSubmit() }
        binding.buttonMaiaDone.setOnClickListener { finish() }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyIntent(intent)
    }

    private fun applyIntent(intent: android.content.Intent) {
        val requested = intent.getIntExtra(MaiaNotifier.EXTRA_SLOT, -1)
        val today = MaiaPrompts.state(this)
        slot = if (requested in 0 until MaiaSchedule.SLOT_COUNT && !today.isDone(requested)) {
            requested
        } else {
            today.nextIncomplete().takeIf { it >= 0 } ?: 0
        }
        brief = !MaiaSchedule.isFullForm(slot)
        binding.labelMaiaTitle.text = Maia2.TITLE
        binding.labelMaiaInstructions.text =
            if (brief) Maia2.INSTRUCTIONS_MOMENTARY else Maia2.INSTRUCTIONS
        binding.blockForm.visibility = View.VISIBLE
        binding.blockResults.visibility = View.GONE
        renderForm()
    }

    private fun formItems(): List<MaiaItem> =
        if (brief) Maia2.momentaryItems else Maia2.items

    private fun renderForm() {
        binding.containerQuestions.removeAllViews()
        groups.clear()
        val domains = resources.getStringArray(R.array.maia_domains)
        for (section in Maia2.sections) {
            val header = layoutInflater.inflate(
                R.layout.item_maia_section,
                binding.containerQuestions,
                false
            ) as TextView
            header.text = getString(R.string.maia_domain, section.domain, domains[section.domain - 1])
            binding.containerQuestions.addView(header)
            for (item in section.items) {
                binding.containerQuestions.addView(questionRow(item))
            }
        }
    }

    private fun questionRow(item: MaiaItem): View {
        val row = layoutInflater.inflate(R.layout.item_maia_question, binding.containerQuestions, false)
        val question = resources.getStringArray(R.array.maia_questions)[item.number - 1]
        row.findViewById<TextView>(R.id.labelMaiaQuestion).text =
            getString(R.string.maia_item, item.number, question)
        val group = row.findViewById<RadioGroup>(R.id.groupMaiaOptions)
        val options = resources.getStringArray(R.array.maia_options)
        for (index in options.indices) {
            val button = RadioButton(this).apply {
                id = View.generateViewId()
                text = getString(R.string.maia_option, Maia2.optionScore(item, index), options[index])
                tag = index
                minHeight = (48 * resources.displayMetrics.density).toInt()
            }
            group.addView(button)
        }
        groups[item.number] = group
        return row
    }

    private fun onSubmit() {
        val items = formItems()
        val answers = linkedMapOf<Int, Int>()
        val missing = mutableListOf<Int>()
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
        val form = if (brief) "brief" else "full"
        for (item in items) {
            val score = scoresByItem[item.number] ?: continue
            StudyLog.record(
                this,
                module = "maia2",
                eventType = "item",
                nReal = item.number.toLong(),
                nReport = score.toLong(),
                note = "slot=$slot form=$form" + if (item.reverseScored) " reverse" else "",
                timestamp = ts
            )
        }
        val summary = Maia2.sections.joinToString(";") { section ->
            val avg = Maia2.subscaleAverage(section, scoresByItem) ?: return@joinToString ""
            "${section.name}=${"%.2f".format(avg)}"
        }
        StudyLog.record(
            this,
            module = "maia2",
            eventType = "completed",
            note = "slot=$slot form=$form;$summary",
            timestamp = ts
        )
        Prefs.setMaiaCompleted(this, true)
        Prefs.setMaiaSummary(this, localizedScoreSummary(scoresByItem))
        UploadScheduler.enqueueNow(this)
        Toast.makeText(this, getString(R.string.maia_saved, pid.ifBlank { "—" }), Toast.LENGTH_SHORT).show()
    }

    private fun localizedScoreSummary(scoresByItem: Map<Int, Int>): String {
        val domains = resources.getStringArray(R.array.maia_domains)
        return buildString {
            append(getString(R.string.maia_score_explanation))
            for (section in Maia2.sections) {
                val average = Maia2.subscaleAverage(section, scoresByItem)
                append('\n')
                append(getString(R.string.maia_domain, section.domain, domains[section.domain - 1]))
                append(": ")
                append(average?.let { String.format(Locale.US, "%.2f", it) } ?: getString(R.string.hub_duration_none))
            }
        }
    }
}
