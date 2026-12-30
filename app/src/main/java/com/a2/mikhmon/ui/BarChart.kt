package com.a2.mikhmon.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.res.ResourcesCompat
import com.a2.mikhmon.R

/** Seven rounded bars, newest on the right, with the day under each. */
class BarChart(context: Context, attrs: AttributeSet?) : View(context, attrs) {

    var values: List<Int> = emptyList()
        set(value) {
            field = value
            invalidate()
        }
    var labels: List<String> = emptyList()
        set(value) {
            field = value
            invalidate()
        }

    private val mono = ResourcesCompat.getFont(context, R.font.plex_mono_semibold)
    private val sans = ResourcesCompat.getFont(context, R.font.plex_sans_medium)
    private val ink = Color.parseColor("#101720")
    private val ink3 = Color.parseColor("#7E8A96")
    private val signal = Color.parseColor("#F0482B")
    private val track = Color.parseColor("#EDE8DE")

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (values.isEmpty()) return
        val labelH = 18f * resources.displayMetrics.density
        val chartH = height - labelH
        val gap = 10f * resources.displayMetrics.density
        val barW = (width - gap * (values.size - 1) - 8f) / values.size
        val startX = 4f
        val max = values.maxOrNull()?.coerceAtLeast(1) ?: 1

        for (i in values.indices) {
            val v = values[i]
            val left = startX + i * (barW + gap)
            val h = (chartH * v / max.toFloat()).coerceAtLeast(if (v > 0) 6f else 3f)
            val top = chartH - h

            paint.color = track
            canvas.drawRoundRect(RectF(left, 0f, left + barW, chartH), barW / 3f, barW / 3f, paint)

            paint.color = if (i == values.lastIndex) signal else ink
            if (v > 0) {
                canvas.drawRoundRect(RectF(left, top, left + barW, chartH), barW / 3f, barW / 3f, paint)
            }

            paint.color = ink3
            paint.textSize = 8f * resources.displayMetrics.scaledDensity
            paint.typeface = sans
            paint.textAlign = Paint.Align.CENTER
            val label = labels.getOrElse(i) { "" }
            canvas.drawText(label, left + barW / 2f, height - 2f, paint)
        }
    }
}
