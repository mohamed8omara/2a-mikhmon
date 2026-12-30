package com.a2.mikhmon.print

import android.graphics.Bitmap
import android.graphics.Color
import com.a2.mikhmon.data.Pkg
import java.io.ByteArrayOutputStream

/**
 * ESC/POS commands for a 58mm thermal roll (32 characters at font A).
 * Everything here is plain bytes: no library, no vendor SDK.
 */
class EscPos {

    private val out = ByteArrayOutputStream()

    fun raw(vararg bytes: Int): EscPos {
        for (b in bytes) out.write(b and 0xFF)
        return this
    }

    fun init(): EscPos = raw(0x1B, 0x40)

    /** 0 left, 1 center, 2 right */
    fun align(mode: Int): EscPos = raw(0x1B, 0x61, mode)

    fun bold(on: Boolean): EscPos = raw(0x1B, 0x45, if (on) 1 else 0)

    fun size(w: Int, h: Int): EscPos = raw(0x1D, 0x21, ((w.coerceIn(0, 7) shl 4) or h.coerceIn(0, 7)))

    fun text(value: String): EscPos {
        out.write(value.toByteArray(Charsets.UTF_8))
        return this
    }

    fun line(value: String = ""): EscPos = text(value).feed()

    fun feed(lines: Int = 1): EscPos = raw(0x1B, 0x64, lines.coerceIn(0, 255))

    fun divider(width: Int = 32): EscPos = line("-".repeat(width))

    /** QR: model 2, module size 4-8, error correction M. */
    fun qr(data: String, moduleSize: Int = 6): EscPos {
        val bytes = data.toByteArray(Charsets.UTF_8)
        raw(0x1D, 0x28, 0x6B, 0x04, 0x00, 0x31, 0x41, 0x32, 0x00)
        raw(0x1D, 0x28, 0x6B, 0x03, 0x00, 0x31, 0x43, moduleSize.coerceIn(1, 16))
        raw(0x1D, 0x28, 0x6B, 0x03, 0x00, 0x31, 0x45, 0x31)
        val len = bytes.size + 3
        raw(0x1D, 0x28, 0x6B, len and 0xFF, (len shr 8) and 0xFF, 0x31, 0x50, 0x30)
        out.write(bytes)
        raw(0x1D, 0x28, 0x6B, 0x03, 0x00, 0x31, 0x51, 0x30)
        return this
    }

    /** GS v 0 raster: the shop logo as black dots, no vendor SDK. */
    fun image(bmp: Bitmap, maxWidth: Int = 384, threshold: Int = 170): EscPos {
        val w = if (bmp.width > maxWidth) maxWidth else bmp.width
        if (w <= 0) return this
        val h = (bmp.height.toFloat() * w / bmp.width).toInt().coerceAtLeast(1)
        val perRow = (w + 7) / 8
        raw(0x1D, 0x76, 0x30, 0x00, perRow and 0xFF, (perRow shr 8) and 0xFF, h and 0xFF, (h shr 8) and 0xFF)
        out.write(raster(bmp, maxWidth, threshold))
        return this
    }

    fun cut(): EscPos = raw(0x1D, 0x56, 0x42, 0x00)

    fun bytes(): ByteArray = out.toByteArray()

    companion object {

        /** Width in dots the logo is printed at, after scaling. */
        fun rasterWidth(bmp: Bitmap, maxWidth: Int): Int = if (bmp.width > maxWidth) maxWidth else bmp.width

        fun rasterHeight(bmp: Bitmap, maxWidth: Int): Int {
            val w = rasterWidth(bmp, maxWidth)
            return (bmp.height.toFloat() * w / bmp.width).toInt().coerceAtLeast(1)
        }

        /** 1 bit per dot, rows padded to whole bytes: exactly what GS v 0 wants. */
        fun raster(bmp: Bitmap, maxWidth: Int = 384, threshold: Int = 170): ByteArray {
            val w = rasterWidth(bmp, maxWidth)
            val h = rasterHeight(bmp, maxWidth)
            if (w <= 0) return ByteArray(0)
            val scaled = if (bmp.width == w && bmp.height == h) bmp else Bitmap.createScaledBitmap(bmp, w, h, true)
            val perRow = (w + 7) / 8
            val data = ByteArray(perRow * h)
            var index = 0
            for (y in 0 until h) {
                var bit = 0
                var b = 0
                for (i in 0 until perRow * 8) {
                    var black = false
                    if (i < w) {
                        val c = scaled.getPixel(i, y)
                        val lum = (Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114) / 1000
                        black = lum < threshold && Color.alpha(c) > 40
                    }
                    b = b shl 1
                    if (black) b = b or 1
                    bit++
                    if (bit == 8) {
                        data[index++] = b.toByte()
                        b = 0
                        bit = 0
                    }
                }
            }
            return data
        }

        /**
         * One card on a 58mm roll: network, code, package, price and the QR.
         * Arabic may not be in the printer's code page; the caller is told.
         */
        fun card(
            code: String,
            pkg: Pkg,
            network: String,
            currency: String = "ج.م",
            copies: Int = 1,
            logo: Bitmap? = null
        ): ByteArray {
            val b = EscPos()
            repeat(copies.coerceIn(1, 50)) {
                b.init()
                b.align(1)
                if (logo != null) {
                    b.image(logo, 320)
                    b.feed(1)
                }
                if (network.isNotBlank()) b.size(0, 0).bold(false).line(network)
                b.size(1, 1).bold(true).line(code)
                b.size(0, 0).bold(false).line(pkg.label)
                b.line("${pkg.price} $currency")
                b.feed(1)
                b.align(1).qr(code, 6)
                b.feed(2)
                b.cut()
            }
            return b.bytes()
        }
    }
}
