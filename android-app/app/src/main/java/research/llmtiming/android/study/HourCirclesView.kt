package research.llmtiming.android.study

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import research.llmtiming.android.R

/**
 * Twelve circles, one per hourly slot 10:00–21:00, with the hour below.
 * Fill: blue = morning form, green = 8-item form for the regular prompt,
 * red = extensive-use prompt, grey = nothing answered. An hour with more than
 * one form answered is split into equal slices. The current hour has a ring.
 */
class HourCirclesView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var forms: List<List<MaiaHourForm>> = List(HOURS) { emptyList() }
    private var currentIndex: Int = -1

    private val density = resources.displayMetrics.density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
        color = ContextCompat.getColor(context, R.color.primary_dark)
    }
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 10f * resources.displayMetrics.scaledDensity
        color = ContextCompat.getColor(context, R.color.muted)
    }
    private val oval = RectF()

    fun bind(state: MaiaDayState, currentHour: Int) {
        forms = (1..HOURS).map { slot -> state.formsInHour(slot) }
        currentIndex = MaiaSchedule.stateSlotForHour(currentHour)?.minus(1) ?: -1
        contentDescription = (1..HOURS).joinToString(", ") { slot ->
            val hour = MaiaSchedule.hourOfSlot(slot)
            val names = forms[slot - 1].map { context.getString(nameOf(it)) }
                .ifEmpty { listOf(context.getString(R.string.maia_legend_none)) }
            "$hour:00 " + names.joinToString(" + ")
        }
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val cell = width / HOURS.toFloat()
        val diameter = minOf(cell - 4f * density, 26f * density)
        val height = (diameter + 6f * density + label.textSize + 4f * density).toInt()
        setMeasuredDimension(width, resolveSize(height, heightMeasureSpec))
    }

    override fun onDraw(canvas: Canvas) {
        val cell = width / HOURS.toFloat()
        val diameter = minOf(cell - 4f * density, 26f * density)
        val r = diameter / 2f
        val cy = r + 2f * density
        for (i in 0 until HOURS) {
            val cx = cell * i + cell / 2f
            oval.set(cx - r, cy - r, cx + r, cy + r)
            val parts = forms[i]
            if (parts.isEmpty()) {
                fill.color = ContextCompat.getColor(context, R.color.hour_none)
                canvas.drawCircle(cx, cy, r, fill)
            } else {
                val sweep = 360f / parts.size
                parts.forEachIndexed { k, form ->
                    fill.color = ContextCompat.getColor(context, colorOf(form))
                    canvas.drawArc(oval, -90f + k * sweep, sweep, true, fill)
                }
            }
            if (i == currentIndex) canvas.drawCircle(cx, cy, r + 2f * density, ring)
            canvas.drawText(
                MaiaSchedule.hourOfSlot(i + 1).toString(),
                cx,
                cy + r + 4f * density + label.textSize,
                label
            )
        }
    }

    companion object {
        const val HOURS = MaiaSchedule.STATE_HOUR_COUNT

        fun colorOf(form: MaiaHourForm): Int = when (form) {
            MaiaHourForm.MORNING -> R.color.hour_morning
            MaiaHourForm.HOURLY -> R.color.hour_hourly
            MaiaHourForm.EXTENSIVE -> R.color.hour_extensive
        }

        fun nameOf(form: MaiaHourForm): Int = when (form) {
            MaiaHourForm.MORNING -> R.string.maia_legend_morning
            MaiaHourForm.HOURLY -> R.string.maia_legend_hourly
            MaiaHourForm.EXTENSIVE -> R.string.maia_legend_extensive
        }
    }
}
