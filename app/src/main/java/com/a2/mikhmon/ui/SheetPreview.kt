package com.a2.mikhmon.ui

import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import android.view.View
import com.a2.mikhmon.data.CardStyle
import com.a2.mikhmon.data.Pkg

/** On-screen preview of one A4 sheet, drawn with the same renderer as the PDF. */
class SheetPreview(context: Context, attrs: AttributeSet?) : View(context, attrs) {

    private val sheet = VoucherSheet(context)
    var codes: List<String> = emptyList()
        set(value) {
            field = value
            invalidate()
        }
    var pkg: Pkg? = null
        set(value) {
            field = value
            invalidate()
        }
    var style: CardStyle = CardStyle()
        set(value) {
            field = value
            invalidate()
        }

    var perPage: Int = 8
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
        val h = (w * 842f / 595f).toInt()
        setMeasuredDimension(w, h)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val p = pkg ?: return
        sheet.render(canvas, width.toFloat(), height.toFloat(), codes, p, network, style, perPage)
    }
}
