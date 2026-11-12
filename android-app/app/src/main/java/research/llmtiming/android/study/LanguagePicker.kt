package research.llmtiming.android.study

import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import research.llmtiming.android.R

object LanguagePicker {
    private val languageTags = arrayOf("", "en", "zh-CN", "ja")

    fun show(activity: AppCompatActivity) {
        val current = AppCompatDelegate.getApplicationLocales().toLanguageTags()
        val selected = languageTags.indexOf(current).takeIf { it >= 0 } ?: 0
        AlertDialog.Builder(activity)
            .setTitle(R.string.language_title)
            .setSingleChoiceItems(R.array.language_options, selected) { dialog, index ->
                dialog.dismiss()
                if (index != selected) {
                    AppCompatDelegate.setApplicationLocales(
                        LocaleListCompat.forLanguageTags(languageTags[index])
                    )
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
