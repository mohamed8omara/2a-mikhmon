package com.a2.mikhmon.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View

/** Thin rounded progress line used on the tiles. Fills from the right in RTL. */
class Bar(context: Context, attrs: AttributeSet?) : View(context, attrs) {

    var pct: Int = 0
        set(value) {
            field = value.coerceIn(0, 100)
            invalidate()
        }

    var fillColor: Int = 0xFF101720.toInt()
    var trackColor: Int = 0xFFEDE8DE.toInt()
    var fillFromEnd: Boolean = true

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        val h = height.toFloat()
        val w = width.toFloat()
        val r = h / 2f
        paint.color = trackColor
        canvas.drawRoundRect(0f, 0f, w, h, r, r, paint)
        if (pct > 0) {
            paint.color = fillColor
            val fw = w * pct / 100f
            if (fillFromEnd) {
                canvas.drawRoundRect(w - fw, 0f, w, h, r, r, paint)
            } else {
                canvas.drawRoundRect(0f, 0f, fw, h, r, r, paint)
            }
        }
    }
}
