package com.a2.mikhmon

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.a2.mikhmon.data.AppLock
import com.a2.mikhmon.data.Packages

/** Asks for the owner PIN when the owner turned on «قفل التطبيق عند الفتح». */
class LockActivity : AppCompatActivity() {

    private lateinit var dots: LinearLayout
    private lateinit var error: TextView
    private val typed = StringBuilder()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Packages.init(this)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.layoutDirection = View.LAYOUT_DIRECTION_RTL
        root.gravity = Gravity.CENTER_HORIZONTAL or Gravity.CENTER_VERTICAL
        root.setBackgroundColor(ContextCompat.getColor(this, R.color.paper))
        root.setPadding(dp(22), dp(24), dp(22), dp(24))
        setContentView(root)

        val mark = LinearLayout(this)
        mark.gravity = Gravity.CENTER
        mark.setBackgroundResource(R.drawable.bg_iconbtn)
        val ic = ImageView(this)
        ic.setImageResource(R.drawable.ic_lock)
        ic.setColorFilter(ContextCompat.getColor(this, R.color.signal))
        mark.addView(ic, LinearLayout.LayoutParams(dp(26), dp(26)))
        root.addView(mark, LinearLayout.LayoutParams(dp(64), dp(64)))

        val title = TextView(this)
        title.text = "التطبيق مقفول"
        title.setTextColor(ContextCompat.getColor(this, R.color.ink))
        title.textSize = 19f
        title.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        title.gravity = Gravity.CENTER
        val tlp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        tlp.topMargin = dp(16)
        root.addView(title, tlp)

        val sub = TextView(this)
        sub.text = "اكتب \u2067PIN\u2069 المالك عشان تدخل"
        sub.setTextColor(ContextCompat.getColor(this, R.color.ink3))
        sub.textSize = 12.5f
        sub.gravity = Gravity.CENTER
        val slp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        slp.topMargin = dp(4)
        root.addView(sub, slp)

        dots = LinearLayout(this)
        dots.orientation = LinearLayout.HORIZONTAL
        dots.gravity = Gravity.CENTER
        val dlp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        dlp.topMargin = dp(22)
        root.addView(dots, dlp)
        paintDots()

        error = TextView(this)
        error.setTextColor(ContextCompat.getColor(this, R.color.signal))
        error.textSize = 12f
        error.gravity = Gravity.CENTER
        error.minHeight = dp(20)
        val elp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        elp.topMargin = dp(8)
        root.addView(error, elp)

        val pad = LinearLayout(this)
        pad.orientation = LinearLayout.VERTICAL
        // Numbers stay left-to-right like every phone dialer.
        pad.layoutDirection = View.LAYOUT_DIRECTION_LTR
        val plp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        plp.topMargin = dp(10)
        root.addView(pad, plp)
        val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("", "0", "⌫"))
        for (r in rows) {
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER
            row.layoutDirection = View.LAYOUT_DIRECTION_LTR
            val rlp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            rlp.topMargin = dp(8)
            pad.addView(row, rlp)
            for (label in r) {
                val key = TextView(this)
                key.text = label
                key.gravity = Gravity.CENTER
                key.textSize = if (label == "⌫") 16f else 20f
                key.typeface = Typeface.MONOSPACE
                key.setTextColor(ContextCompat.getColor(this, if (label.isEmpty()) R.color.paper else R.color.ink))
                if (label.isNotEmpty()) {
                    key.setBackgroundResource(R.drawable.bg_control)
                    key.setOnClickListener { onKey(label) }
                }
                val klp = LinearLayout.LayoutParams(0, dp(54), 1f)
                klp.marginEnd = dp(8)
                klp.marginStart = dp(8)
                row.addView(key, klp)
            }
        }

        val open = TextView(this)
        open.text = "فتح"
        open.gravity = Gravity.CENTER
        open.setTextColor(Color.WHITE)
        open.textSize = 14f
        open.setTypeface(null, Typeface.BOLD)
        open.setBackgroundResource(R.drawable.bg_btn_primary)
        open.setOnClickListener { submit() }
        val olp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(50))
        olp.topMargin = dp(18)
        root.addView(open, olp)

        val hint = TextView(this)
        hint.text = "لو نسيت الـ\u2067PIN\u2069، امسح بيانات التطبيق من إعدادات الأندرويد وأعد الإعداد."
        hint.setTextColor(ContextCompat.getColor(this, R.color.ink3))
        hint.textSize = 11f
        hint.gravity = Gravity.CENTER
        val hlp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        hlp.topMargin = dp(12)
        root.addView(hint, hlp)
    }

    private fun onKey(label: String) {
        if (label == "⌫") {
            if (typed.isNotEmpty()) typed.deleteCharAt(typed.length - 1)
        } else if (typed.length < 10) {
            typed.append(label)
        }
        error.text = ""
        paintDots()
    }

    private fun paintDots() {
        dots.removeAllViews()
        val slots = if (typed.length > 4) typed.length else 4
        for (i in 0 until slots) {
            val dot = View(this)
            dot.setBackgroundResource(if (i < typed.length) R.drawable.bg_dot_ink else R.drawable.bg_dot_empty)
            val lp = LinearLayout.LayoutParams(dp(12), dp(12))
            lp.marginEnd = dp(8)
            dots.addView(dot, lp)
        }
    }

    private fun submit() {
        val pin = typed.toString()
        if (pin.length < 4) {
            error.text = "PIN قصير، ٤ أرقام على الأقل"
            return
        }
        if (AppLock.verify(this, pin)) {
            AppLock.unlock()
            startActivity(Intent(this, ConnectActivity::class.java))
            finish()
        } else {
            typed.setLength(0)
            paintDots()
            error.text = "PIN غلط، جرب تاني"
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
