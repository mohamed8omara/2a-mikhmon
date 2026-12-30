package com.a2.mikhmon.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.util.Base64
import androidx.core.content.res.ResourcesCompat
import com.a2.mikhmon.R
import com.a2.mikhmon.data.CardStyle
import com.a2.mikhmon.data.Pkg
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

/**
 * Draws the voucher card: 8 per A4 page, or a single card on the design screen
 * and on the thermal roll. The same renderer feeds preview, PDF and printer, so
 * what you see is what prints. Every visual choice comes from CardStyle.
 */
class VoucherSheet(context: Context) {

    private val sans = ResourcesCompat.getFont(context, R.font.plex_sans_semibold)
    private val sansRegular = ResourcesCompat.getFont(context, R.font.plex_sans_medium)
    private val mono = ResourcesCompat.getFont(context, R.font.plex_mono_semibold)

    private val qrCache = HashMap<String, Bitmap>()
    private var logoCacheKey: String? = null
    private var logoCache: Bitmap? = null

    /**
     * Full A4 page. The grid comes from the layout choice: 8 (2x4), 24 (3x8)
     * or 45 (3x15). Small cards switch to a compact design on their own.
     */
    fun render(
        canvas: Canvas,
        width: Float,
        height: Float,
        codes: List<String>,
        pkg: Pkg,
        network: String,
        style: CardStyle = CardStyle(),
        perPage: Int = 8
    ) {
        val scale = width / 595f
        canvas.save()
        canvas.scale(scale, scale)

        val pageW = 595f
        val pageH = 842f
        canvas.drawColor(Color.WHITE)

        val cols: Int
        val rows: Int
        val margin: Float
        val gap: Float
        when (perPage) {
            45 -> { cols = 3; rows = 15; margin = 20f; gap = 4f }
            24 -> { cols = 3; rows = 8; margin = 22f; gap = 6f }
            else -> { cols = 2; rows = 4; margin = 26f; gap = 10f }
        }
        val cardW = (pageW - margin * 2 - gap * (cols - 1)) / cols
        val cardH = (pageH - margin * 2 - gap * (rows - 1)) / rows

        for (i in 0 until cols * rows) {
            val col = i % cols
            val row = i / cols
            val left = margin + col * (cardW + gap)
            val top = margin + row * (cardH + gap)
            val rect = RectF(left, top, left + cardW, top + cardH)
            drawCard(canvas, rect, codes.getOrNull(i) ?: "", pkg, network, style, i + 1)
        }

        canvas.restore()
    }

    /** One card, used by the design preview and the thermal roll. */
    fun drawCard(
        canvas: Canvas,
        rect: RectF,
        code: String,
        pkg: Pkg,
        network: String,
        style: CardStyle,
        serial: Int = 1
    ) {
        if (style.layout == "cafe") {
            drawCafe(canvas, rect, code, pkg, style)
            return
        }

        val compact = rect.height() < 110f
        val pad = if (compact) 4f else 11f
        val radius = if (compact) 4f else 8f

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = style.bg }
        canvas.drawRoundRect(rect, radius, radius, bgPaint)

        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            setStyle(Paint.Style.STROKE)
            color = withAlpha(style.ink, 60)
            strokeWidth = 1f
            if (style.dashedBorder) pathEffect = DashPathEffect(floatArrayOf(4f, 4f), 0f)
        }
        canvas.drawRoundRect(rect, radius, radius, border)

        val qrSize = minOf(rect.height() - pad * 2, if (compact) minOf(rect.height() - pad * 2, 52f) else 104f)
        val qr: RectF? = when (style.qr) {
            "hidden" -> null
            "right" -> RectF(
                rect.right - pad - qrSize,
                rect.top + (rect.height() - qrSize) / 2f,
                rect.right - pad,
                rect.top + (rect.height() + qrSize) / 2f
            )
            "bottom" -> {
                val s = minOf(rect.width() * 0.34f, rect.height() * 0.42f)
                RectF(
                    rect.centerX() - s / 2f,
                    rect.bottom - pad - s,
                    rect.centerX() + s / 2f,
                    rect.bottom - pad
                )
            }
            else -> RectF(
                rect.left + pad,
                rect.top + (rect.height() - qrSize) / 2f,
                rect.left + pad + qrSize,
                rect.top + (rect.height() + qrSize) / 2f
            )
        }

        val area = RectF(rect.left + pad, rect.top + pad, rect.right - pad, rect.bottom - pad)
        when {
            qr == null -> {}
            style.qr == "bottom" -> area.bottom = qr.top - 4f
            style.qr == "right" -> area.right = qr.left - 8f
            else -> area.left = qr.right + 8f
        }

        if (compact) {
            val alignC = if (style.qr == "right") Paint.Align.LEFT else Paint.Align.RIGHT
            val cx = if (alignC == Paint.Align.LEFT) area.left else area.right

            data class CLine(val text: String, val paint: Paint, val gap: Float)

            val codePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = style.ink
                typeface = mono
                textAlign = alignC
                letterSpacing = 0.02f
                textSize = minOf(area.height() * 0.4f, 13f) * style.codeScale.coerceAtMost(1.15f)
            }

            val pkgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(style.ink, 165)
                typeface = sansRegular
                textAlign = alignC
                textSize = minOf(area.height() * 0.2f, 6.5f)
            }

            val pricePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = style.accent
                typeface = mono
                textAlign = alignC
                textSize = minOf(area.height() * 0.18f, 7.5f)
            }

            val lines = ArrayList<CLine>()
            lines.add(CLine(code, codePaint, 0f))
            if (style.showPackage) lines.add(CLine(pkg.label, pkgPaint, 1f))
            if (style.showPrice) lines.add(CLine("${pkg.price} ${style.currency}".trim(), pricePaint, 1f))

            fun lineHeight(paint: Paint): Float {
                val fm = paint.fontMetrics
                return fm.descent - fm.ascent
            }

            fun totalHeight(): Float {
                var sum = 0f
                for (l in lines) sum += l.gap + lineHeight(l.paint)
                return sum
            }

            // Shrink everything a little rather than dropping a line.
            var guard = 0
            while (totalHeight() > area.height() && guard < 40) {
                for (l in lines) if (l.paint.textSize > 3.5f) l.paint.textSize -= 0.25f
                guard++
            }
            // Then fit each line to the available width.
            for (l in lines) {
                var g = 0
                while (l.paint.measureText(l.text) > area.width() && l.paint.textSize > 3.5f && g < 60) {
                    l.paint.textSize -= 0.25f
                    g++
                }
            }
            if (style.showPackage && pkgPaint.measureText(lines[1].text) > area.width()) {
                lines[1] = CLine(shortLabel(pkg), pkgPaint, 1f)
                var g = 0
                while (pkgPaint.measureText(shortLabel(pkg)) > area.width() && pkgPaint.textSize > 3.5f && g < 60) {
                    pkgPaint.textSize -= 0.25f
                    g++
                }
            }

            var y = area.top + (area.height() - totalHeight()) / 2f
            for (l in lines) {
                y += l.gap
                y += -l.paint.fontMetrics.ascent
                canvas.drawText(l.text, cx, y, l.paint)
                y += l.paint.fontMetrics.descent
            }

            if (qr != null && code.isNotEmpty()) {
                val bmp = qrFor(code, 160, style.ink)
                if (bmp != null) canvas.drawBitmap(bmp, null, qr, Paint(Paint.FILTER_BITMAP_FLAG))
            }
            return
        }

        val align = when {
            style.qr == "right" -> Paint.Align.LEFT
            style.qr == "bottom" -> Paint.Align.CENTER
            else -> Paint.Align.RIGHT
        }
        val anchorX = when (align) {
            Paint.Align.LEFT -> area.left
            Paint.Align.CENTER -> area.centerX()
            else -> area.right
        }

        // header: logo (or brand chip) plus network name
        var headerBottom = area.top
        val logo = logoBitmap(style)
        if (logo != null) {
            val h = minOf(20f, area.height() * 0.2f)
            val w = h * logo.width / logo.height
            val lx = if (align == Paint.Align.LEFT) area.left else area.right - w
            canvas.drawBitmap(logo, null, RectF(lx, area.top, lx + w, area.top + h), Paint(Paint.FILTER_BITMAP_FLAG))
            headerBottom = area.top + h
        } else if (style.brand.isNotBlank()) {
            val chipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = style.ink }
            val chipW = 24f
            val cx = if (align == Paint.Align.LEFT) area.left else area.right - chipW
            canvas.drawRoundRect(RectF(cx, area.top, cx + chipW, area.top + 22f), 6f, 6f, chipPaint)
            val brand = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 10f
                typeface = mono
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(style.brand, cx + chipW / 2f, area.top + 15f, brand)
            headerBottom = area.top + 22f
        }

        if (style.showNetwork) {
            val netText = style.networkText.ifBlank { network }
            if (netText.isNotBlank()) {
                val net = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(style.ink, 130)
                    textSize = 8f
                    typeface = sansRegular
                    textAlign = align
                }
                canvas.drawText(netText, anchorX, headerBottom + 12f, net)
                headerBottom += 12f
            }
        }

        if (style.showSerial) {
            val ser = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(style.ink, 110)
                textSize = 7.5f
                typeface = mono
                textAlign = if (align == Paint.Align.RIGHT) Paint.Align.LEFT else Paint.Align.RIGHT
            }
            val sx = if (align == Paint.Align.RIGHT) area.left else area.right
            canvas.drawText(String.format("%03d", serial), sx, area.top + 8f, ser)
        }

        // body: code, package, price stacked and centred in what is left
        data class Line(val text: String, val paint: Paint, val gapAbove: Float)

        val lines = ArrayList<Line>()
        val codeBase = 20f * style.codeScale
        val codePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.ink
            typeface = mono
            textAlign = align
            letterSpacing = 0.04f
            textSize = codeBase
        }
        var size = codeBase
        while (codePaint.measureText(code) > area.width() && size > 9f) {
            size -= 0.5f
            codePaint.textSize = size
        }
        lines.add(Line(code, codePaint, 0f))

        if (style.showPackage) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = style.ink
                textSize = 9.5f
                typeface = sans
                textAlign = align
            }
            lines.add(Line(pkg.label, p, 9f))
        }

        if (style.showPrice) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = style.accent
                textSize = 10.5f
                typeface = mono
                textAlign = align
            }
            lines.add(Line("${pkg.price} ${style.currency}".trim(), p, 7f))
        }

        var total = 0f
        for (l in lines) total += l.gapAbove + l.paint.textSize * 0.78f
        var y = area.top + (area.height() - total) / 2f
        for (l in lines) {
            y += l.gapAbove
            y += l.paint.textSize * 0.78f
            canvas.drawText(l.text, anchorX, y, l.paint)
        }

        if (style.showHint && style.hintText.isNotBlank()) {
            val hint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(style.ink, 130)
                textSize = 7f
                typeface = sansRegular
                textAlign = align
            }
            canvas.drawText(style.hintText, anchorX, area.bottom - 1f, hint)
        }

        if (qr != null && code.isNotEmpty()) {
            val bmp = qrFor(code, 240, style.ink)
            if (bmp != null) {
                canvas.drawBitmap(bmp, null, qr, Paint(Paint.FILTER_BITMAP_FLAG))
            }
        }
    }

    /**
     * The cafe ticket: horizontal, cafe name in Arabic with an English script
     * line, the code as the biggest element, a red diamond saying "رقم الكارت",
     * the logo on the right, social icons on the bottom left and a colour strip
     * along the edges.
     */
    private fun drawCafe(canvas: Canvas, rect: RectF, code: String, pkg: Pkg, style: CardStyle) {
        val h = rect.height()
        val w = rect.width()
        val pad = h * 0.07f
        val radius = h * 0.06f

        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = style.bg }
        canvas.drawRoundRect(rect, radius, radius, bg)
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            setStyle(Paint.Style.STROKE)
            color = withAlpha(style.ink, 70)
            strokeWidth = maxOf(0.6f, h * 0.012f)
        }
        canvas.drawRoundRect(rect, radius, radius, border)

        // colour strip along the top and a thin ink strip along the bottom
        val stripH = maxOf(1.2f, h * 0.05f)
        canvas.save()
        canvas.clipRect(rect)
        val strip = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = style.stripColor }
        canvas.drawRect(rect.left, rect.top, rect.right, rect.top + stripH, strip)
        val inkStrip = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = style.ink }
        canvas.drawRect(rect.left, rect.bottom - stripH * 0.7f, rect.right, rect.bottom, inkStrip)
        canvas.restore()

        val contentTop = rect.top + stripH + pad * 0.35f
        val contentBottom = rect.bottom - stripH - pad * 0.35f
        val contentH = contentBottom - contentTop

        // logo (or a drawn cup) on the right
        val logoW = w * 0.17f
        val logo = logoBitmap(style)
        val logoLeft: Float
        if (logo != null) {
            val lh = contentH * 0.92f
            val lw = lh * logo.width / logo.height
            logoLeft = rect.right - pad - lw
            canvas.drawBitmap(
                logo, null,
                RectF(logoLeft, contentTop + (contentH - lh) / 2f, logoLeft + lw, contentTop + (contentH + lh) / 2f),
                Paint(Paint.FILTER_BITMAP_FLAG)
            )
        } else {
            logoLeft = rect.right - pad - logoW
            drawCup(canvas, logoLeft, contentTop, logoW, contentH, style.ink)
        }

        // red diamond with "رقم / الكارت", sitting between the code and the logo
        val diamondSide = contentH * 0.5f
        val diamondHalf = diamondSide / 2f
        // A rotated square reaches further sideways than its side: 45 degrees.
        val diaExtent = diamondHalf * 1.4142f
        val gap = maxOf(pad * 0.4f, contentH * 0.04f)
        val diamondCx = logoLeft - gap - diaExtent
        val diamondCy = contentTop + contentH * 0.52f

        // cafe name (Arabic, bold) and the English script line, above the code
        val nameRight = diamondCx - diaExtent - gap
        val nameRoom = nameRight - (rect.left + pad)
        var nameSize = contentH * 0.24f
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.ink
            typeface = sans
            textAlign = Paint.Align.RIGHT
            textSize = nameSize
        }
        while (namePaint.measureText(style.cafeAr) > nameRoom * 0.96f && nameSize > contentH * 0.12f) {
            nameSize -= 0.3f
            namePaint.textSize = nameSize
        }
        val nameBaseline = contentTop + nameSize * 1.05f
        canvas.drawText(style.cafeAr, nameRight, nameBaseline, namePaint)

        if (style.cafeEn.isNotBlank()) {
            val enSize = contentH * 0.12f
            val en = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(style.ink, 200)
                typeface = Typeface.create("cursive", Typeface.NORMAL)
                textAlign = Paint.Align.RIGHT
                textSize = enSize
            }
            var es = enSize
            while (en.measureText(style.cafeEn) > nameRoom * 0.8f && es > contentH * 0.09f) {
                es -= 0.2f
                en.textSize = es
            }
            canvas.drawText(style.cafeEn, nameRight, nameBaseline + es * 1.25f, en)
        }

        // code: the biggest element, right aligned against the diamond
        val socialSize = if (style.showSocial) contentH * 0.18f else 0f
        val codeRight = diamondCx - diaExtent - gap
        val codeRoom = codeRight - (rect.left + pad)
        val socialTop = contentBottom - socialSize
        val priceBaseline = if (style.showPrice) socialTop - contentH * 0.05f else socialTop
        val codeBaseline = if (style.showPrice) priceBaseline - contentH * 0.08f else socialTop - contentH * 0.02f
        var codeSize = contentH * 0.3f
        val codePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.ink
            typeface = mono
            textAlign = Paint.Align.RIGHT
            letterSpacing = 0.03f
            textSize = codeSize
        }
        while (codePaint.measureText(code) > codeRoom && codeSize > contentH * 0.14f) {
            codeSize -= 0.3f
            codePaint.textSize = codeSize
        }
        canvas.drawText(code, codeRight, codeBaseline, codePaint)

        canvas.save()
        canvas.rotate(45f, diamondCx, diamondCy)
        val diaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            setStyle(Paint.Style.STROKE)
            color = style.accent
            strokeWidth = maxOf(0.6f, contentH * 0.03f)
        }
        canvas.drawRect(
            diamondCx - diamondHalf, diamondCy - diamondHalf,
            diamondCx + diamondHalf, diamondCy + diamondHalf, diaPaint
        )
        canvas.restore()
        val diaText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.accent
            typeface = sansRegular
            textAlign = Paint.Align.CENTER
            textSize = contentH * 0.12f
        }
        canvas.drawText("رقم", diamondCx, diamondCy - contentH * 0.015f, diaText)
        canvas.drawText("الكارت", diamondCx, diamondCy + contentH * 0.12f, diaText)

        if (style.showPrice) {
            val pricePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = style.accent
                typeface = mono
                textAlign = Paint.Align.LEFT
                textSize = contentH * 0.15f
            }
            canvas.drawText(
                "${pkg.price} ${style.currency}".trim(),
                rect.left + pad,
                contentTop + contentH * 0.16f,
                pricePaint
            )
        }

        if (style.showSocial) {
            drawSocial(canvas, rect.left + pad, contentBottom - socialSize, socialSize, style)
        }
    }

    /** A simple coffee cup, used when no logo image is set. */
    private fun drawCup(canvas: Canvas, left: Float, top: Float, w: Float, h: Float, ink: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            setStyle(Paint.Style.STROKE)
            strokeWidth = maxOf(0.8f, h * 0.055f)
        }
        val bodyTop = top + h * 0.32f
        val bodyH = h * 0.55f
        val bodyW = w * 0.78f
        canvas.drawRoundRect(RectF(left, bodyTop, left + bodyW, bodyTop + bodyH), bodyW * 0.12f, bodyW * 0.12f, paint)
        canvas.drawArc(
            RectF(left + bodyW * 0.82f, bodyTop + bodyH * 0.18f, left + bodyW * 1.2f, bodyTop + bodyH * 0.72f),
            -90f, 180f, false, paint
        )
        val steam = Paint(paint).apply { strokeWidth = maxOf(0.6f, h * 0.035f) }
        canvas.drawLine(left + bodyW * 0.3f, bodyTop - h * 0.1f, left + bodyW * 0.3f, bodyTop - h * 0.02f, steam)
        canvas.drawLine(left + bodyW * 0.55f, bodyTop - h * 0.14f, left + bodyW * 0.55f, bodyTop - h * 0.02f, steam)
    }

    /** Five small brand glyphs drawn with plain shapes. */
    private fun drawSocial(canvas: Canvas, left: Float, top: Float, size: Float, style: CardStyle) {
        val wanted = style.socials.split(",").map { it.trim().lowercase() }.filter { it.isNotBlank() }
        var x = left
        for (name in wanted) {
            val cx = x + size / 2f
            val cy = top + size / 2f
            when (name) {
                "facebook" -> {
                    canvas.drawCircle(cx, cy, size / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1877F2.toInt() })
                    val f = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.WHITE
                        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                        textAlign = Paint.Align.CENTER
                        textSize = size * 0.72f
                    }
                    canvas.drawText("f", cx, cy + size * 0.26f, f)
                }
                "whatsapp" -> {
                    canvas.drawCircle(cx, cy, size / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF25D366.toInt() })
                    val bubble = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.WHITE
                        setStyle(Paint.Style.STROKE)
                        strokeWidth = size * 0.09f
                    }
                    canvas.drawCircle(cx, cy, size * 0.24f, bubble)
                    canvas.drawLine(cx - size * 0.2f, cy + size * 0.22f, cx - size * 0.34f, cy + size * 0.34f, bubble)
                }
                "youtube" -> {
                    val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFF0000.toInt() }
                    canvas.drawRoundRect(
                        RectF(x, top + size * 0.18f, x + size, top + size * 0.82f),
                        size * 0.2f, size * 0.2f, bg
                    )
                    val tri = Path().apply {
                        moveTo(cx - size * 0.12f, top + size * 0.34f)
                        lineTo(cx + size * 0.18f, cy)
                        lineTo(cx - size * 0.12f, top + size * 0.66f)
                        close()
                    }
                    canvas.drawPath(tri, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
                }
                "instagram" -> {
                    val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = 0xFFC13584.toInt()
                        setStyle(Paint.Style.STROKE)
                        strokeWidth = size * 0.09f
                    }
                    canvas.drawRoundRect(
                        RectF(x, top + size * 0.12f, x + size, top + size * 0.88f),
                        size * 0.26f, size * 0.26f, bg
                    )
                    canvas.drawCircle(cx, cy, size * 0.2f, bg)
                    canvas.drawCircle(x + size * 0.76f, top + size * 0.3f, size * 0.05f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFC13584.toInt() })
                }
                "tiktok" -> {
                    canvas.drawRoundRect(
                        RectF(x, top + size * 0.12f, x + size, top + size * 0.88f),
                        size * 0.22f, size * 0.22f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF101720.toInt() }
                    )
                    val note = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.WHITE
                        setStyle(Paint.Style.STROKE)
                        strokeWidth = size * 0.09f
                    }
                    canvas.drawCircle(cx - size * 0.05f, cy + size * 0.14f, size * 0.11f, note)
                    canvas.drawLine(cx + size * 0.06f, cy + size * 0.14f, cx + size * 0.06f, cy - size * 0.2f, note)
                    canvas.drawLine(cx + size * 0.06f, cy - size * 0.2f, cx + size * 0.2f, cy - size * 0.12f, note)
                }
            }
            x += size * 1.2f
        }
    }

    /** "1 جيجا / 3 ساعات" -> "1GB/3h" when the card is too small for the long text. */
    private fun shortLabel(pkg: Pkg): String {
        val data = when {
            pkg.bytes >= 1_000_000_000L -> "${pkg.bytes / 1_000_000_000}GB"
            pkg.bytes >= 1_000_000L -> "${pkg.bytes / 1_000_000}MB"
            else -> ""
        }
        val time = when (pkg.uptime) {
            "1h" -> "1h"
            "2h" -> "2h"
            "3h" -> "3h"
            "6h" -> "6h"
            "12h" -> "12h"
            "1d" -> "1d"
            "7d" -> "7d"
            "30d" -> "30d"
            else -> pkg.uptime
        }
        return listOf(data, time).filter { it.isNotBlank() }.joinToString("/").ifBlank { pkg.label }
    }

    private fun logoBitmap(style: CardStyle): Bitmap? {
        if (style.logo.isBlank()) {
            logoCacheKey = null
            logoCache = null
            return null
        }
        if (logoCacheKey == style.logo) return logoCache
        return try {
            val bytes = Base64.decode(style.logo, Base64.NO_WRAP)
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            logoCacheKey = style.logo
            logoCache = bmp
            bmp
        } catch (e: Exception) {
            null
        }
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))

    private fun qrFor(text: String, size: Int, color: Int): Bitmap? {
        val key = text + size + color
        qrCache[key]?.let { return it }
        return try {
            val hints = mapOf(
                EncodeHintType.MARGIN to 0,
                EncodeHintType.ERROR_CORRECTION to com.google.zxing.qrcode.decoder.ErrorCorrectionLevel.M
            )
            val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints)
            val bmp = Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
            for (x in 0 until matrix.width) {
                for (y in 0 until matrix.height) {
                    bmp.setPixel(x, y, if (matrix.get(x, y)) color else Color.WHITE)
                }
            }
            qrCache[key] = bmp
            bmp
        } catch (e: Exception) {
            null
        }
    }
}
