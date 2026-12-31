package com.a2.mikhmon.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import com.a2.mikhmon.data.CardStyle
import com.a2.mikhmon.data.Pkg

/** One card drawn at screen size, used by the design screen. */
class CardPreview(context: Context, attrs: AttributeSet?) : View(context, attrs) {

    private val sheet = VoucherSheet(context)

    var style: CardStyle = CardStyle()
        set(value) {
            field = value
            requestLayout()
            invalidate()
        }

    var pkg: Pkg = Pkg("preview", "hs-preview", "1 جيجا / 3 ساعات", 1_000_000_000L, "3h", 10)
        set(value) {
            field = value
            invalidate()
        }

    var code: String = "Y4CVWREY"
        set(value) {
            field = value
            invalidate()
        }

    var network: String = "شبكة 2A"
        set(value) {
            field = value
            invalidate()
        }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val (cw, ch) = cardSize()
        setMeasuredDimension(w, (w * (ch / cw)).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        // Draw in the same units as the A4 sheet so the preview matches print.
        val (cw, ch) = cardSize()
        val scale = width / cw
        canvas.save()
        canvas.scale(scale, scale)
        val rect = RectF(0f, 0f, cw, height / scale)
        sheet.drawCard(canvas, rect, code, pkg, network, style, 1)
        canvas.restore()
    }

    /** The ticket keeps the print proportions of the small card, 30 per A4 sheet. */
    private fun cardSize(): Pair<Float, Float> =
        if (style.layout == "ticket") TICKET_W to TICKET_H else CARD_W to CARD_H

    private companion object {
        const val CARD_W = 266.5f
        const val CARD_H = 190f
        // 3 columns on a 595pt wide A4 page with 18pt margins and 4pt gaps
        const val TICKET_W = 183.67f
        const val TICKET_H = 77f
    }
}
