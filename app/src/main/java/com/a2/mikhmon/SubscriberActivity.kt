package com.a2.mikhmon

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.a2.mikhmon.data.CardDb
import com.a2.mikhmon.data.Packages
import com.a2.mikhmon.data.RouterSession
import com.a2.mikhmon.data.RouterService
import com.a2.mikhmon.data.SecureStore
import com.a2.mikhmon.data.SubscriberDetail
import com.a2.mikhmon.print.LastCodes
import com.a2.mikhmon.util.Fmt
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.util.concurrent.Executors

/** What a subscriber asks at the counter: how much is left, and is it working. */
class SubscriberActivity : AppCompatActivity() {

    private lateinit var content: LinearLayout
    private lateinit var etCode: EditText
    private val ui = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private var detail: SubscriberDetail? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_subscriber)
        Packages.init(this)
        content = findViewById(R.id.content)
        findViewById<FrameLayout>(R.id.btn_back).setOnClickListener { finish() }
        build()
        intent.getStringExtra("code")?.let { etCode.setText(it); lookup() }
    }

    private fun build() {
        content.removeAllViews()

        val searchCard = LinearLayout(this)
        searchCard.orientation = LinearLayout.VERTICAL
        searchCard.setBackgroundResource(R.drawable.bg_card)
        searchCard.setPadding(dp(14), dp(12), dp(14), dp(12))
        val holder = LinearLayout(this)
        holder.orientation = LinearLayout.HORIZONTAL
        holder.gravity = Gravity.CENTER_VERTICAL
        holder.setBackgroundResource(R.drawable.bg_control)
        holder.setPadding(dp(12), 0, dp(12), 0)
        etCode = EditText(this)
        etCode.hint = "كود الكارت"
        etCode.textSize = 15f
        etCode.typeface = Typeface.MONOSPACE
        etCode.background = null
        etCode.maxLines = 1
        holder.addView(etCode, LinearLayout.LayoutParams(0, dp(48), 1f))
        val go = TextView(this)
        go.text = "بحث"
        go.setTextColor(Color.WHITE)
        go.textSize = 13f
        go.setTypeface(null, Typeface.BOLD)
        go.gravity = Gravity.CENTER
        go.setBackgroundResource(R.drawable.bg_btn_primary)
        go.setPadding(dp(16), dp(8), dp(16), dp(8))
        go.setOnClickListener { lookup() }
        holder.addView(go)
        searchCard.addView(holder)

        val recent = CardDb(this).cards(5).map { it.code }
        if (recent.isNotEmpty()) {
            val chips = LinearLayout(this)
            chips.orientation = LinearLayout.HORIZONTAL
            chips.setPadding(0, dp(8), 0, 0)
            for (code in recent) {
                val tv = TextView(this)
                tv.text = code
                tv.textSize = 11.5f
                tv.typeface = Typeface.MONOSPACE
                tv.gravity = Gravity.CENTER
                tv.setBackgroundResource(R.drawable.bg_chip)
                tv.setTextColor(ContextCompat.getColor(this, R.color.ink2))
                tv.setPadding(dp(8), dp(7), dp(8), dp(7))
                tv.setOnClickListener {
                    etCode.setText(code)
                    lookup()
                }
                val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                lp.marginEnd = dp(5)
                chips.addView(tv, lp)
            }
            searchCard.addView(chips)
        }
        content.addView(searchCard)

        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        lp.topMargin = dp(12)
        content.addView(box, lp)
    }

    private fun lookup() {
        val code = etCode.text.toString().trim().uppercase()
        if (code.isEmpty()) {
            Toast.makeText(this, "اكتب كود الكارت", Toast.LENGTH_SHORT).show()
            return
        }
        val p = SecureStore.prefs(this)
        val demo = p.getBoolean("demo", false) || p.getString("host", "192.168.88.1") == "demo"
        val service: RouterService = RouterSession.from(
            p.getString("host", "192.168.88.1") ?: "",
            p.getInt("port", 8729),
            p.getString("user", "") ?: "",
            SecureStore.getSecret(this, "pass"),
            p.getString("pin", ""),
            null,
            demo
        )
        if (demo) {
            // Demo data is in memory: show it right away.
            val local = try {
                service.subscriber(code)
            } catch (e: Exception) {
                null
            }
            show(code, local)
            return
        }
        worker.execute {
            val result = try {
                service.subscriber(code)
            } catch (e: Exception) {
                null
            } finally {
                try {
                    service.close()
                } catch (_: Exception) {
                }
            }
            ui.post { show(code, result) }
        }
    }

    private fun show(code: String, d: SubscriberDetail?) {
        detail = d
        // replace everything below the search card
        while (content.childCount > 1) content.removeViewAt(content.childCount - 1)
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        lp.topMargin = dp(12)
        content.addView(box, lp)

        if (d == null) {
            // The router has nothing: fall back to the register on this phone,
            // which still knows the card was sold and to which package.
            val local = try {
                CardDb(this).cards(400).firstOrNull { it.code == code }
            } catch (e: Exception) {
                null
            }
            val miss = TextView(this)
            miss.text = if (local == null) {
                "مفيش كارت بالكود ده على الراوتر (أو مفيش اتصال حالي)."
            } else {
                val pkg = Packages.all().firstOrNull { it.id == local.pkgId }
                "الكارت ${local.code} متسجل هنا: ${pkg?.name ?: local.pkgId} · ${local.status().label}" +
                    (if (local.price > 0) " · ${local.price} ج.م" else "") +
                    "\nمش ظاهر على الراوتر دلوقتي (اتصال مقطوع، أو الكارت لسه ما اتعملش عليه)."
            }
            miss.setTextColor(ContextCompat.getColor(this, R.color.ink3))
            miss.textSize = 12.5f
            miss.setBackgroundResource(R.drawable.bg_card)
            miss.setPadding(dp(14), dp(14), dp(14), dp(14))
            box.addView(miss)
            addQr(box, code)
            return
        }

        val leftBytes = (d.limitBytes - d.usedBytes).coerceAtLeast(0)
        val hero = LinearLayout(this)
        hero.orientation = LinearLayout.VERTICAL
        hero.setBackgroundResource(R.drawable.bg_hero)
        hero.setPadding(dp(16), dp(14), dp(16), dp(14))
        val codeRow = LinearLayout(this)
        codeRow.orientation = LinearLayout.HORIZONTAL
        codeRow.gravity = Gravity.CENTER_VERTICAL
        val codeTv = TextView(this)
        codeTv.text = d.code
        codeTv.setTextColor(Color.WHITE)
        codeTv.textSize = 18f
        codeTv.typeface = Typeface.MONOSPACE
        codeRow.addView(codeTv, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val pill = TextView(this)
        pill.text = when {
            d.disabled -> "موقوف"
            d.online -> "متصل الآن"
            else -> "متاح"
        }
        pill.textSize = 11f
        pill.setTypeface(null, Typeface.BOLD)
        pill.setPadding(dp(10), dp(5), dp(10), dp(5))
        pill.setBackgroundResource(if (d.online) R.drawable.bg_pill_ok else R.drawable.bg_pill_muted)
        pill.setTextColor(ContextCompat.getColor(this, if (d.online) R.color.ok_text else R.color.ink3))
        codeRow.addView(pill)
        hero.addView(codeRow)

        val left = TextView(this)
        left.text = if (d.limitBytes > 0) Fmt.bytes(leftBytes) else "بدون حد"
        left.setTextColor(Color.WHITE)
        left.textSize = 30f
        left.typeface = Typeface.MONOSPACE
        left.setPadding(0, dp(8), 0, 0)
        hero.addView(left)

        val leftLabel = TextView(this)
        leftLabel.text = "فاضل من الباقة · استُخدم ${Fmt.bytes(d.usedBytes)}"
        leftLabel.setTextColor(0xFFB9C2CC.toInt())
        leftLabel.textSize = 12f
        hero.addView(leftLabel)

        val time = TextView(this)
        time.text = if (d.uptimeLeftSec > 0) {
            "فاضل وقت: ${(d.uptimeLeftSec / 60)} دقيقة"
        } else {
            "الوقت لسه ما بدأش"
        }
        time.setTextColor(Color.WHITE)
        time.textSize = 13f
        time.setPadding(0, dp(8), 0, 0)
        hero.addView(time)
        box.addView(hero)

        // devices
        val devicesCard = LinearLayout(this)
        devicesCard.orientation = LinearLayout.VERTICAL
        devicesCard.setBackgroundResource(R.drawable.bg_card)
        devicesCard.setPadding(dp(14), dp(8), dp(14), dp(8))
        val lp2 = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        lp2.topMargin = dp(12)
        box.addView(devicesCard, lp2)
        val title = TextView(this)
        title.text = "الأجهزة المتصلة (${d.devices.size})"
        title.setTextColor(ContextCompat.getColor(this, R.color.ink))
        title.textSize = 13.5f
        title.setTypeface(null, Typeface.BOLD)
        title.setPadding(0, dp(8), 0, dp(4))
        devicesCard.addView(title)
        if (d.devices.isEmpty()) {
            val none = TextView(this)
            none.text = "مفيش أجهزة متصلة بالكارت دلوقتي"
            none.setTextColor(ContextCompat.getColor(this, R.color.ink3))
            none.textSize = 12f
            none.setPadding(0, dp(4), 0, dp(10))
            devicesCard.addView(none)
        }
        for (dev in d.devices) {
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.setPadding(0, dp(9), 0, dp(9))
            val ip = TextView(this)
            ip.text = dev.address
            ip.setTextColor(ContextCompat.getColor(this, R.color.ink))
            ip.textSize = 13f
            ip.typeface = Typeface.MONOSPACE
            row.addView(ip, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            val mac = TextView(this)
            mac.text = dev.mac
            mac.setTextColor(ContextCompat.getColor(this, R.color.ink3))
            mac.textSize = 11f
            mac.typeface = Typeface.MONOSPACE
            row.addView(mac)
            devicesCard.addView(row)
        }

        addQr(box, code)
    }

    private fun addQr(parent: LinearLayout, code: String) {
        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.gravity = Gravity.CENTER_HORIZONTAL
        card.setBackgroundResource(R.drawable.bg_card)
        card.setPadding(dp(14), dp(14), dp(14), dp(14))
        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        lp.topMargin = dp(12)
        parent.addView(card, lp)

        val title = TextView(this)
        title.text = "QR الكارت"
        title.setTextColor(ContextCompat.getColor(this, R.color.ink2))
        title.textSize = 12.5f
        title.setTypeface(null, Typeface.BOLD)
        card.addView(title)

        val iv = ImageView(this)
        iv.setImageBitmap(qr(code, 520))
        val ilp = LinearLayout.LayoutParams(dp(190), dp(190))
        ilp.topMargin = dp(10)
        card.addView(iv, ilp)

        val note = TextView(this)
        note.text = "امسح الكود للدخول على الشبكة · $code"
        note.setTextColor(ContextCompat.getColor(this, R.color.ink3))
        note.textSize = 11.5f
        note.setPadding(0, dp(8), 0, 0)
        card.addView(note)

        val print = TextView(this)
        print.text = "طباعة الكارت حرارية"
        print.gravity = Gravity.CENTER
        print.setTextColor(Color.WHITE)
        print.textSize = 13f
        print.setTypeface(null, Typeface.BOLD)
        print.setBackgroundResource(R.drawable.bg_btn_primary)
        print.setPadding(dp(16), dp(12), dp(16), dp(12))
        print.setOnClickListener {
            LastCodes.codes = listOf(code)
            startActivity(android.content.Intent(this, ThermalPrintActivity::class.java))
        }
        val plp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        plp.topMargin = dp(12)
        card.addView(print, plp)
    }

    private fun qr(text: String, size: Int): Bitmap {
        val hints = mapOf(
            EncodeHintType.MARGIN to 0,
            EncodeHintType.ERROR_CORRECTION to com.google.zxing.qrcode.decoder.ErrorCorrectionLevel.M
        )
        val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints)
        val bmp = Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
        for (x in 0 until matrix.width) {
            for (y in 0 until matrix.height) {
                bmp.setPixel(x, y, if (matrix.get(x, y)) 0xFF101720.toInt() else Color.WHITE)
            }
        }
        return bmp
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
