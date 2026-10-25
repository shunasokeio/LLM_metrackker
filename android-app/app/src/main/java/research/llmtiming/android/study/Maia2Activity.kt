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

class Maia2Activity : AppCompatActivity() {
    private lateinit var binding: ActivityMaiaBinding
    private val groups = mutableMapOf<Int, RadioGroup>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMaiaBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.labelMaiaTitle.text = Maia2.TITLE
        binding.labelMaiaInstructions.text = Maia2.INSTRUCTIONS
        renderForm()
        binding.buttonMaiaSubmit.setOnClickListener { onSubmit() }
        binding.buttonMaiaDone.setOnClickListener { finish() }
    }

    private fun renderForm() {
        binding.containerQuestions.removeAllViews()
        groups.clear()
        for (section in Maia2.sections) {
            val header = layoutInflater.inflate(
                R.layout.item_maia_section,
                binding.containerQuestions,
                false
            ) as TextView
            header.text = getString(R.string.maia_domain, section.domain, section.name)
            binding.containerQuestions.addView(header)
            for (item in section.items) {
                binding.containerQuestions.addView(questionRow(item))
            }
        }
    }

    private fun questionRow(item: MaiaItem): View {
        val row = layoutInflater.inflate(R.layout.item_maia_question, binding.containerQuestions, false)
        row.findViewById<TextView>(R.id.labelMaiaQuestion).text =
            getString(R.string.maia_item, item.number, item.text)
        val group = row.findViewById<RadioGroup>(R.id.groupMaiaOptions)
        for (index in Maia2.optionLabels.indices) {
            val button = RadioButton(this).apply {
                id = View.generateViewId()
                text = Maia2.optionCaption(item, index)
                tag = index
                minHeight = (48 * resources.displayMetrics.density).toInt()
            }
            group.addView(button)
        }
        groups[item.number] = group
        return row
    }

    private fun onSubmit() {
        val answers = linkedMapOf<Int, Int>()
        val missing = mutableListOf<Int>()
        for (item in Maia2.items) {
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
            Toast.makeText(this, R.string.maia_incomplete_toast, Toast.LENGTH_LONG).show()
            return
        }
        binding.labelMaiaError.visibility = View.GONE
        save(answers)
        binding.blockForm.visibility = View.GONE
        binding.blockResults.visibility = View.VISIBLE
        binding.labelMaiaResults.text = Maia2.scoreSummary(answers)
    }

    private fun save(scoresByItem: Map<Int, Int>) {
        val pid = Prefs.participantId(this)
        val ts = System.currentTimeMillis()
        for (item in Maia2.items) {
            val score = scoresByItem[item.number] ?: continue
            StudyLog.record(
                this,
                module = "maia2",
                eventType = "item",
                nReal = item.number.toLong(),
                nReport = score.toLong(),
                note = if (item.reverseScored) "reverse" else "",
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
            note = summary,
            timestamp = ts
        )
        Prefs.setMaiaCompleted(this, true)
        Prefs.setMaiaSummary(this, Maia2.scoreSummary(scoresByItem))
        UploadScheduler.enqueueNow(this)
        Toast.makeText(this, getString(R.string.maia_saved, pid.ifBlank { "—" }), Toast.LENGTH_SHORT).show()
    }
}
