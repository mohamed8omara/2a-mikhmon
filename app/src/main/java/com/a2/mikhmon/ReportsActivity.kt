package com.a2.mikhmon

import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.a2.mikhmon.data.CardDb
import com.a2.mikhmon.data.CardStatus
import com.a2.mikhmon.data.Packages
import com.a2.mikhmon.ui.BarChart
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class ReportsActivity : AppCompatActivity() {

    private lateinit var db: CardDb
    private var period = 1 // 0 today, 1 week, 2 month, 3 all

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_reports)
        Packages.init(this)
        db = CardDb(this)

        findViewById<FrameLayout>(R.id.btn_back).setOnClickListener { finish() }
        findViewById<View>(R.id.per_today).setOnClickListener { setPeriod(0) }
        findViewById<View>(R.id.per_week).setOnClickListener { setPeriod(1) }
        findViewById<View>(R.id.per_month).setOnClickListener { setPeriod(2) }
        findViewById<View>(R.id.per_all).setOnClickListener { setPeriod(3) }
        setPeriod(1)
    }

    private fun setPeriod(value: Int) {
        period = value
        val ids = listOf(R.id.per_today to 0, R.id.per_week to 1, R.id.per_month to 2, R.id.per_all to 3)
        for ((id, v) in ids) {
            val tv = findViewById<TextView>(id)
            tv.setBackgroundResource(if (v == value) R.drawable.bg_seg_on else android.R.color.transparent)
            tv.setTextColor(ContextCompat.getColor(this, if (v == value) R.color.ink else R.color.ink2))
        }
        render()
    }

    private fun dayString(offsetDays: Int): String {
        val c = Calendar.getInstance()
        c.add(Calendar.DAY_OF_YEAR, -offsetDays)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.time)
    }

    private fun render() {
        val today = dayString(0)
        val since = when (period) {
            0 -> today
            1 -> dayString(6)
            2 -> {
                val c = Calendar.getInstance()
                c.set(Calendar.DAY_OF_MONTH, 1)
                SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.time)
            }
            else -> "2000-01-01"
        }

        findViewById<TextView>(R.id.tv_rev_label).text = when (period) {
            0 -> "إيراد النهارده"
            1 -> "إيراد آخر 7 أيام"
            2 -> "إيراد الشهر"
            else -> "إيراد الكل"
        }

        val sales = db.sales(since)
        val revenue = sales.sumOf { it.second }
        findViewById<TextView>(R.id.tv_revenue).text = revenue.toString()
        findViewById<TextView>(R.id.tv_cards).text = "${sales.size} كارت متباع · متوسط ${if (sales.isEmpty()) 0 else revenue / sales.size} ج.م"

        // last 7 days chart
        val days = (6 downTo 0).map { dayString(it) }
        val values = days.map { d -> sales.filter { it.first == d }.sumOf { it.second } }
        val labels = days.map { d ->
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val date: Date = sdf.parse(d) ?: Date()
            SimpleDateFormat("EE", Locale("ar", "EG")).format(date)
        }
        val chart = findViewById<BarChart>(R.id.chart)
        chart.labels = labels
        chart.values = values

        // per package
        val list = findViewById<LinearLayout>(R.id.pkg_list)
        list.removeAllViews()
        for (p in Packages.all()) {
            val rows = sales.filter { it.second == p.price }
            if (rows.isEmpty() && period != 3) continue
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = android.view.Gravity.CENTER_VERTICAL
            row.setPadding(0, dp(12), 0, dp(12))

            val name = TextView(this)
            name.text = p.label
            name.setTextColor(ContextCompat.getColor(this, R.color.ink))
            name.textSize = 13.5f
            name.setTypeface(null, android.graphics.Typeface.BOLD)
            val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            row.addView(name, lp)

            val count = TextView(this)
            count.text = "${rows.size} كارت"
            count.setTextColor(ContextCompat.getColor(this, R.color.ink3))
            count.textSize = 11.5f
            row.addView(count)

            val amount = TextView(this)
            amount.text = "  ·  ${rows.sumOf { it.second }} ج.م"
            amount.setTextColor(ContextCompat.getColor(this, R.color.signal))
            amount.textSize = 12.5f
            amount.setPadding(dp(8), 0, 0, 0)
            row.addView(amount)

            list.addView(row)

            val divider = View(this)
            divider.setBackgroundColor(ContextCompat.getColor(this, R.color.line))
            list.addView(divider, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)))
        }
        movement(since, list.parent as LinearLayout)

        if (list.childCount == 0) {
            val empty = TextView(this)
            empty.text = "لسه مفيش مبيعات في الفترة دي"
            empty.setTextColor(ContextCompat.getColor(this, R.color.ink3))
            empty.textSize = 12.5f
            empty.setPadding(0, dp(14), 0, dp(14))
            list.addView(empty)
        }
    }

    /** How the cards themselves moved: issued, sold, used, finished, and who sold what. */
    private fun movement(since: String, parent: LinearLayout) {
        val rows = db.cards(2000)
        val inPeriod = rows.filter { it.createdAt.take(10) >= since }
        val sold = rows.filter { (it.soldAt ?: "").take(10) >= since && !it.soldAt.isNullOrBlank() }
        val used = rows.filter { (it.firstUsedAt ?: "").take(10) >= since && !it.firstUsedAt.isNullOrBlank() }
        val expired = rows.count { it.status() == CardStatus.EXPIRED }

        val title = TextView(this)
        title.text = "حركة الكروت"
        title.setTextColor(ContextCompat.getColor(this, R.color.ink2))
        title.textSize = 12.5f
        title.setTypeface(null, android.graphics.Typeface.BOLD)
        title.setPadding(0, dp(18), 0, 0)
        parent.addView(title)

        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.setBackgroundResource(R.drawable.bg_card)
        card.setPadding(dp(14), dp(4), dp(14), dp(4))
        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        lp.topMargin = dp(8)
        parent.addView(card, lp)

        val lines = listOf(
            "كروت اتطبعتها في الفترة" to inPeriod.size,
            "كروت اتباعت" to sold.size,
            "كروت اتفتحت أول مرة" to used.size,
            "كروت منتهية (إجمالي)" to expired,
            "كروت لسه ما اتباعتش (إجمالي)" to rows.count { it.status() == CardStatus.NEW }
        )
        for ((label, value) in lines) {
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.setPadding(0, dp(11), 0, dp(11))
            val name = TextView(this)
            name.text = label
            name.setTextColor(ContextCompat.getColor(this, R.color.ink))
            name.textSize = 13f
            row.addView(name, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            val num = TextView(this)
            num.text = value.toString()
            num.setTextColor(ContextCompat.getColor(this, R.color.ink))
            num.textSize = 13.5f
            num.typeface = android.graphics.Typeface.MONOSPACE
            num.setTypeface(null, android.graphics.Typeface.BOLD)
            row.addView(num)
            card.addView(row)
            val divider = View(this)
            divider.setBackgroundColor(ContextCompat.getColor(this, R.color.line))
            card.addView(divider, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)))
        }

        // who sold, when the shop has distributors
        val bySeller = sold.groupBy { it.soldBy?.ifBlank { "المالك" } ?: "المالك" }
        if (bySeller.isNotEmpty()) {
            val t2 = TextView(this)
            t2.text = "مبيعات كل موزع"
            t2.setTextColor(ContextCompat.getColor(this, R.color.ink2))
            t2.textSize = 12.5f
            t2.setTypeface(null, android.graphics.Typeface.BOLD)
            t2.setPadding(0, dp(18), 0, 0)
            parent.addView(t2)
            val card2 = LinearLayout(this)
            card2.orientation = LinearLayout.VERTICAL
            card2.setBackgroundResource(R.drawable.bg_card)
            card2.setPadding(dp(14), dp(4), dp(14), dp(4))
            val lp2 = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            lp2.topMargin = dp(8)
            parent.addView(card2, lp2)
            for ((seller, list2) in bySeller.entries.sortedByDescending { it.value.size }) {
                val row = LinearLayout(this)
                row.orientation = LinearLayout.HORIZONTAL
                row.setPadding(0, dp(11), 0, dp(11))
                val name = TextView(this)
                name.text = seller
                name.setTextColor(ContextCompat.getColor(this, R.color.ink))
                name.textSize = 13f
                row.addView(name, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                val info = TextView(this)
                info.text = "${list2.size} كارت · ${list2.sumOf { it.price }} ج.م"
                info.setTextColor(ContextCompat.getColor(this, R.color.ink3))
                info.textSize = 11.5f
                row.addView(info)
                card2.addView(row)
                val divider = View(this)
                divider.setBackgroundColor(ContextCompat.getColor(this, R.color.line))
                card2.addView(divider, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)))
            }
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
