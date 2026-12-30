package com.a2.mikhmon

import android.os.Bundle
import android.os.Handler
import android.os.Looper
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
import com.a2.mikhmon.data.CodeCharset
import com.a2.mikhmon.data.CodeGen
import com.a2.mikhmon.data.Packages
import com.a2.mikhmon.data.Pkg
import com.a2.mikhmon.data.RouterService
import com.a2.mikhmon.data.RouterSession
import com.a2.mikhmon.data.SecureStore
import com.a2.mikhmon.print.LastCodes

class GenerateActivity : AppCompatActivity() {

    private val ui = Handler(Looper.getMainLooper())
    private var demo = false
    private lateinit var service: RouterService

    private lateinit var pkg: Pkg
    private var count = 12
    private var length = 8
    private var charset: CodeCharset = CodeCharset.CLEAN
    private lateinit var charsetRow: LinearLayout
    private var preview: List<String> = emptyList()
    private var writing = false

    private lateinit var pkgRow: LinearLayout
    private lateinit var tvCount: TextView
    private lateinit var etPrefix: EditText
    private lateinit var tvTotal: TextView
    private lateinit var btnWrite: LinearLayout
    private lateinit var btnWriteLabel: TextView
    private lateinit var resultCard: LinearLayout
    private lateinit var resultTitle: TextView
    private lateinit var resultSub: TextView
    private lateinit var resultMark: FrameLayout
    private lateinit var resultIcon: ImageView
    private lateinit var previewViews: List<TextView>
    private lateinit var len6: TextView
    private lateinit var len8: TextView
    private lateinit var len10: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_generate)
        Packages.init(this)
        pkg = Packages.all().last()

        demo = intent.getBooleanExtra("demo", false)
        service = RouterSession.from(
            intent.getStringExtra("host") ?: "",
            intent.getIntExtra("port", 8729),
            intent.getStringExtra("user") ?: "",
            intent.getStringExtra("pass") ?: "",
            intent.getStringExtra("pin"),
            intent.getByteArrayExtra("ca"),
            demo
        )

        pkgRow = findViewById(R.id.pkg_row)
        tvCount = findViewById(R.id.tv_count)
        etPrefix = findViewById(R.id.et_prefix)
        tvTotal = findViewById(R.id.tv_total)
        btnWrite = findViewById(R.id.btn_write)
        btnWriteLabel = findViewById(R.id.btn_write_label)
        resultCard = findViewById(R.id.result_card)
        resultTitle = findViewById(R.id.result_title)
        resultSub = findViewById(R.id.result_sub)
        resultMark = findViewById(R.id.result_mark)
        resultIcon = findViewById(R.id.result_icon)
        previewViews = listOf(
            findViewById(R.id.p1), findViewById(R.id.p2),
            findViewById(R.id.p3), findViewById(R.id.p4)
        )
        charsetRow = findViewById(R.id.charset_row)
        charset = CodeCharset.of(SecureStore.prefs(this).getString("code_charset", null))
        len6 = findViewById(R.id.len6)
        len8 = findViewById(R.id.len8)
        len10 = findViewById(R.id.len10)

        findViewById<TextView>(R.id.pill_demo).visibility = if (demo) View.VISIBLE else View.GONE
        findViewById<TextView>(R.id.tv_sub).text =
            if (demo) "وضع تجريبي · مفيش كتابة على راوتر" else "كتابة مباشرة على الراوتر"

        findViewById<FrameLayout>(R.id.btn_back).setOnClickListener { finish() }
        findViewById<FrameLayout>(R.id.btn_minus).setOnClickListener { changeCount(-1) }
        findViewById<FrameLayout>(R.id.btn_plus).setOnClickListener { changeCount(+1) }
        findViewById<TextView>(R.id.btn_regen).setOnClickListener { regenerate() }
        len6.setOnClickListener { setLength(6) }
        len8.setOnClickListener { setLength(8) }
        len10.setOnClickListener { setLength(10) }
        btnWrite.setOnClickListener { writeBatch() }

        renderCharsets()
        selectPackage(pkg)
        regenerate()
        refreshTotal()
    }

    private fun selectPackage(p: Pkg) {
        pkg = p
        PackageChips.render(this, pkgRow, Packages.all(), p.id, 14) { selectPackage(it) }
        refreshTotal()
    }

    private fun changeCount(delta: Int) {
        count = (count + delta).coerceIn(1, 100)
        tvCount.text = count.toString()
        refreshTotal()
    }

    private fun renderCharsets() {
        charsetRow.removeAllViews()
        for (c in CodeCharset.values()) {
            val tv = TextView(this)
            tv.text = c.label
            tv.textSize = 11.5f
            tv.gravity = android.view.Gravity.CENTER
            tv.setTypeface(null, android.graphics.Typeface.BOLD)
            tv.setPadding(dp(6), dp(9), dp(6), dp(9))
            val on = c == charset
            tv.setBackgroundResource(if (on) R.drawable.bg_chip_on else R.drawable.bg_chip)
            tv.setTextColor(ContextCompat.getColor(this, if (on) android.R.color.white else R.color.ink2))
            tv.setOnClickListener {
                charset = c
                SecureStore.prefs(this).edit().putString("code_charset", c.key).apply()
                renderCharsets()
                regenerate()
            }
            val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            lp.marginEnd = dp(6)
            charsetRow.addView(tv, lp)
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun setLength(value: Int) {
        length = value
        for ((view, v) in listOf(len6 to 6, len8 to 8, len10 to 10)) {
            view.setBackgroundResource(if (v == value) R.drawable.bg_seg_on else android.R.color.transparent)
            view.setTextColor(ContextCompat.getColor(this, if (v == value) R.color.ink else R.color.ink2))
        }
        regenerate()
    }

    private fun refreshTotal() {
        tvTotal.text = "${count * pkg.price} ج.م · $count كارت"
    }

    private fun regenerate() {
        preview = CodeGen.batch(etPrefix.text.toString().trim(), length, 4, charset)
        LastCodes.codes = preview
        previewViews.forEachIndexed { i, tv -> tv.text = preview.getOrElse(i) { "—" } }
    }

    private fun writeBatch() {
        if (writing) return
        val prefix = etPrefix.text.toString().trim()
        val codes = CodeGen.batch(prefix, length, count, charset)
        writing = true
        btnWriteLabel.text = "بيكتب…"
        btnWrite.isEnabled = false
        resultCard.visibility = View.GONE

        Thread {
            var done = 0
            try {
                done = service.createBatch(pkg, codes) { d ->
                    ui.post { btnWriteLabel.text = getString(R.string.writing, d, codes.size) }
                }
                CardDb(this).saveBatch(codes, pkg, "")
                ui.post { onWritten(done) }
            } catch (e: Exception) {
                ui.post { onWriteFailed(done, e.message ?: e.javaClass.simpleName) }
            } finally {
                writing = false
            }
        }.start()
    }

    private fun onWritten(done: Int) {
        btnWrite.isEnabled = true
        btnWriteLabel.text = getString(R.string.write_batch)
        resultCard.visibility = View.VISIBLE
        resultCard.setBackgroundResource(R.drawable.bg_result)
        resultMark.setBackgroundResource(R.drawable.bg_mark)
        resultIcon.setImageResource(R.drawable.ic_check)
        resultTitle.setTextColor(ContextCompat.getColor(this, R.color.ok_text))
        resultSub.setTextColor(ContextCompat.getColor(this, R.color.ok_text2))
        resultTitle.text = "تم · ${getString(R.string.write_done, done)}"
        resultSub.text = "${pkg.label} · ${done * pkg.price} ج.م"
        regenerate()
        Toast.makeText(this, "الدفعة اتسجلت محليًا وعلى الراوتر", Toast.LENGTH_SHORT).show()
    }

    private fun onWriteFailed(done: Int, message: String) {
        btnWrite.isEnabled = true
        btnWriteLabel.text = getString(R.string.write_batch)
        resultCard.visibility = View.VISIBLE
        resultCard.setBackgroundResource(R.drawable.bg_result_err)
        resultMark.setBackgroundResource(R.drawable.bg_mark_err)
        resultIcon.setImageResource(R.drawable.ic_bolt)
        resultTitle.setTextColor(ContextCompat.getColor(this, R.color.danger))
        resultSub.setTextColor(ContextCompat.getColor(this, R.color.danger))
        resultTitle.text = "الكتابة وقفت"
        resultSub.text = getString(R.string.write_fail, done, message)
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            service.close()
        } catch (_: Exception) {
        }
    }
}
