package com.a2.mikhmon

import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.ContextCompat
import com.a2.mikhmon.alerts.AlertReceiver
import com.a2.mikhmon.alerts.Alerts
import java.util.concurrent.Executors

/** Owner alerts: the router went quiet, or a card is nearly used up. */
class AlertsActivity : AppCompatActivity() {

    private lateinit var sw: SwitchCompat
    private lateinit var result: TextView
    private lateinit var percentRow: LinearLayout
    private lateinit var everyRow: LinearLayout
    private val ui = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val scroll = ScrollView(this)
        scroll.setBackgroundColor(ContextCompat.getColor(this, R.color.paper))
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.layoutDirection = View.LAYOUT_DIRECTION_RTL
        root.setPadding(dp(18), dp(6), dp(18), dp(22))
        scroll.addView(root)
        setContentView(scroll)

        root.addView(header())

        val onCard = card()
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(0, dp(12), 0, dp(12))
        val texts = LinearLayout(this)
        texts.orientation = LinearLayout.VERTICAL
        val t1 = TextView(this)
        t1.text = "شغّل التنبيهات"
        t1.setTextColor(ContextCompat.getColor(this, R.color.ink))
        t1.textSize = 14.5f
        t1.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD))
        val t2 = TextView(this)
        t2.text = "الراوتر وقع · باقة قرّبت تخلص"
        t2.setTextColor(ContextCompat.getColor(this, R.color.ink3))
        t2.textSize = 11.5f
        texts.addView(t1)
        texts.addView(t2)
        row.addView(texts, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        sw = SwitchCompat(this)
        sw.isChecked = Alerts.enabled(this)
        sw.setOnCheckedChangeListener { _, on ->
            Alerts.setEnabled(this, on)
            if (on && Build.VERSION.SDK_INT >= 33) {
                requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 91)
            }
        }
        row.addView(sw)
        onCard.addView(row)
        root.addView(onCard)

        root.addView(section("ينبهني لما الباقة توصل"))
        val pctCard = card()
        percentRow = LinearLayout(this)
        percentRow.orientation = LinearLayout.HORIZONTAL
        percentRow.layoutDirection = View.LAYOUT_DIRECTION_LTR
        percentRow.setPadding(0, dp(12), 0, dp(12))
        pctCard.addView(percentRow)
        for (p in listOf(70, 80, 90)) chip(percentRow, "$p%", Alerts.percent(this) == p) {
            Alerts.setPercent(this, p); paintChips()
        }
        root.addView(pctCard)

        root.addView(section("كل قد إيه يفحص"))
        val everyCard = card()
        everyRow = LinearLayout(this)
        everyRow.orientation = LinearLayout.HORIZONTAL
        everyRow.layoutDirection = View.LAYOUT_DIRECTION_LTR
        everyRow.setPadding(0, dp(12), 0, dp(12))
        everyCard.addView(everyRow)
        for (m in listOf(15, 30, 60)) chip(everyRow, "$m د", Alerts.everyMinutes(this) == m) {
            Alerts.setEvery(this, m); paintChips()
        }
        root.addView(everyCard)

        val check = TextView(this)
        check.text = "افحص دلوقتي"
        check.gravity = Gravity.CENTER
        check.setTextColor(Color.WHITE)
        check.textSize = 14f
        check.setTypeface(null, Typeface.BOLD)
        check.setBackgroundResource(R.drawable.bg_btn_primary)
        check.setOnClickListener { runCheck() }
        val clp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(48))
        clp.topMargin = dp(14)
        root.addView(check, clp)

        result = TextView(this)
        result.text = if (Alerts.lastCheck(this).isBlank()) "لسه مفيش فحص" else "آخر فحص: ${Alerts.lastCheck(this)}"
        result.setTextColor(ContextCompat.getColor(this, R.color.ink2))
        result.textSize = 12.5f
        result.setBackgroundResource(R.drawable.bg_card)
        result.setPadding(dp(14), dp(12), dp(14), dp(12))
        val rlp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        rlp.topMargin = dp(10)
        root.addView(result, rlp)

        val note = TextView(this)
        note.text = "التنبيهات بتشتغل من الموبايل نفسه، مفيش سيرفر. الأندرويد بيسمح بفحص كل ١٥ دقيقة بحد أدنى، والموبايل لازم يقدر يوصل للراوتر (نفس الشبكة أو VPN). لو الموبايل مقفول تمامًا أو الراوتر بعيد، التنبيه ممكن يتأخر."
        note.setTextColor(ContextCompat.getColor(this, R.color.ink3))
        note.textSize = 11f
        note.setLineSpacing(dp(2).toFloat(), 1f)
        val nlp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        nlp.topMargin = dp(12)
        root.addView(note, nlp)
    }

    private fun header(): View {
        val head = LinearLayout(this)
        head.orientation = LinearLayout.HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        val back = FrameLayout(this)
        back.setBackgroundResource(R.drawable.bg_iconbtn)
        back.isClickable = true
        val icon = ImageView(this)
        icon.setImageResource(R.drawable.ic_arrow_l)
        icon.setColorFilter(ContextCompat.getColor(this, R.color.ink2))
        back.addView(icon, FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
        back.setOnClickListener { finish() }
        head.addView(back, LinearLayout.LayoutParams(dp(40), dp(40)))
        val titles = LinearLayout(this)
        titles.orientation = LinearLayout.VERTICAL
        val t1 = TextView(this)
        t1.text = "تنبيهات المالك"
        t1.setTextColor(ContextCompat.getColor(this, R.color.ink))
        t1.textSize = 16f
        t1.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD))
        val t2 = TextView(this)
        t2.text = "الراوتر والباقات من غير ما تسأل"
        t2.setTextColor(ContextCompat.getColor(this, R.color.ink3))
        t2.textSize = 12f
        titles.addView(t1)
        titles.addView(t2)
        val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        lp.marginStart = dp(12)
        head.addView(titles, lp)
        return head
    }

    private fun section(title: String): TextView {
        val tv = TextView(this)
        tv.text = title
        tv.setTextColor(ContextCompat.getColor(this, R.color.ink2))
        tv.textSize = 12.5f
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD))
        tv.setPadding(0, dp(16), 0, 0)
        return tv
    }

    private fun card(): LinearLayout {
        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        c.setBackgroundResource(R.drawable.bg_card)
        c.setPadding(dp(14), 0, dp(14), 0)
        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        lp.topMargin = dp(8)
        c.layoutParams = lp
        return c
    }

    private fun chip(parent: LinearLayout, label: String, on: Boolean, action: () -> Unit) {
        val tv = TextView(this)
        tv.text = label
        tv.gravity = Gravity.CENTER
        tv.textSize = 13f
        tv.setPadding(dp(6), dp(9), dp(6), dp(9))
        tv.setBackgroundResource(if (on) R.drawable.bg_chip_on else R.drawable.bg_chip)
        tv.setTextColor(if (on) Color.WHITE else ContextCompat.getColor(this, R.color.ink2))
        tv.setOnClickListener { action() }
        val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        lp.marginEnd = dp(6)
        parent.addView(tv, lp)
    }

    private fun paintChips() {
        rebuild(percentRow, listOf(70, 80, 90), Alerts.percent(this)) { p ->
            Alerts.setPercent(this, p); paintChips()
        }
        rebuild(everyRow, listOf(15, 30, 60), Alerts.everyMinutes(this)) { m ->
            Alerts.setEvery(this, m); paintChips()
        }
    }

    private fun rebuild(row: LinearLayout, values: List<Int>, selected: Int, action: (Int) -> Unit) {
        row.removeAllViews()
        for (v in values) {
            val label = if (row === everyRow) "$v د" else "$v%"
            chip(row, label, v == selected) { action(v) }
        }
    }

    private fun runCheck() {
        result.text = "بيفحص…"
        worker.execute {
            val text = try {
                AlertReceiver.check(this)
            } catch (e: Exception) {
                "الفحص وقف: ${e.message}"
            }
            Alerts.stamp(this, text)
            ui.post { result.text = "آخر فحص: $text" }
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
