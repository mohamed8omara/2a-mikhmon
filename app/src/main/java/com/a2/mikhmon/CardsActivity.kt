package com.a2.mikhmon

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.a2.mikhmon.data.CardDb
import com.a2.mikhmon.data.CardRow
import com.a2.mikhmon.data.CardStatus
import com.a2.mikhmon.data.Packages
import com.a2.mikhmon.data.Pkg
import com.a2.mikhmon.data.Session
import com.a2.mikhmon.print.LastCodes

/**
 * The card register: every printed card with its state, plus who sold it.
 * The router stays the source of truth for limits; this screen tracks the money.
 */
class CardsActivity : AppCompatActivity() {

    private lateinit var db: CardDb
    private lateinit var content: LinearLayout
    private var filter: CardStatus? = null
    private var cards: List<CardRow> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_cards)
        Packages.init(this)
        Session.init(this)
        db = CardDb(this)
        content = findViewById(R.id.content)
        findViewById<FrameLayout>(R.id.btn_back).setOnClickListener { finish() }
        render()
    }

    private fun render() {
        content.removeAllViews()
        cards = db.cards()
        // A distributor sees only what he sold; a subscriber sees no prices.
        if (Session.role == com.a2.mikhmon.data.Role.DISTRIBUTOR) {
            cards = cards.filter { it.soldBy == Session.actor }
        }
        val now = System.currentTimeMillis()
        val counts = CardStatus.values().associateWith { s -> cards.count { it.status(now) == s } }

        findViewById<TextView>(R.id.tv_sub).text =
            "${cards.size} كارت · ${counts[CardStatus.NEW] ?: 0} جديد · ${counts[CardStatus.SOLD] ?: 0} متباع"

        // money summary
        if (!Session.seesMoney) {
            val note = TextView(this)
            note.text = "أنت داخل كمستخدم، الأسعار مش ظاهرة."
            note.setTextColor(ContextCompat.getColor(this, R.color.ink3))
            note.textSize = 12f
            note.setBackgroundResource(R.drawable.bg_card)
            note.setPadding(dp(14), dp(12), dp(14), dp(12))
            content.addView(note)
            content.addView(cardList())
            return
        }
        val issued = cards.sumOf { it.price }
        val sold = cards.filter { it.status(now) != CardStatus.NEW }.sumOf { it.price }
        val used = cards.filter { it.status(now) == CardStatus.USED || it.status(now) == CardStatus.EXPIRED }
            .sumOf { it.price }

        val summary = LinearLayout(this)
        summary.orientation = LinearLayout.VERTICAL
        summary.setBackgroundResource(R.drawable.bg_card)
        summary.setPadding(dp(14), dp(12), dp(14), dp(12))
        summary.addView(statRow("قيمة الكروت المطبوعة", "$issued ج.م"))
        summary.addView(statRow("اللي خرج من الكافيه (متباع)", "$sold ج.م"))
        summary.addView(statRow("اللي استخدمه العملاء", "$used ج.م"))
        content.addView(summary)

        // status filter chips
        val chips = LinearLayout(this)
        chips.orientation = LinearLayout.HORIZONTAL
        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        lp.topMargin = dp(12)
        content.addView(chips, lp)
        val options = listOf<Pair<String, CardStatus?>>(
            "الكل (${cards.size})" to null
        ) + CardStatus.values().map { "${it.label} (${counts[it] ?: 0})" to it }
        for ((label, status) in options) {
            val tv = TextView(this)
            tv.text = label
            tv.textSize = 11.5f
            tv.gravity = Gravity.CENTER
            tv.setTypeface(null, Typeface.BOLD)
            tv.setPadding(dp(4), dp(9), dp(4), dp(9))
            val on = filter == status
            tv.setBackgroundResource(if (on) R.drawable.bg_chip_on else R.drawable.bg_chip)
            tv.setTextColor(ContextCompat.getColor(this, if (on) android.R.color.white else R.color.ink2))
            tv.setOnClickListener {
                filter = status
                render()
            }
            val clp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            clp.marginEnd = dp(5)
            chips.addView(tv, clp)
        }

        // sellers breakdown
        val bySeller = cards.filter { it.status(now) != CardStatus.NEW }
            .groupBy { it.soldBy?.ifBlank { "الكافيه" } ?: "الكافيه" }
        if (bySeller.isNotEmpty()) {
            content.addView(sectionLabel("مبيعات الموزعين"))
            val box = LinearLayout(this)
            box.orientation = LinearLayout.VERTICAL
            box.setBackgroundResource(R.drawable.bg_card)
            box.setPadding(dp(14), dp(6), dp(14), dp(6))
            for ((seller, rows) in bySeller) {
                val row = LinearLayout(this)
                row.orientation = LinearLayout.HORIZONTAL
                row.gravity = Gravity.CENTER_VERTICAL
                row.setPadding(0, dp(11), 0, dp(11))
                val name = TextView(this)
                name.text = seller
                name.setTextColor(ContextCompat.getColor(this, R.color.ink))
                name.textSize = 13.5f
                row.addView(name, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                val value = TextView(this)
                value.text = "${rows.size} كارت · ${rows.sumOf { it.price }} ج.م"
                value.setTextColor(ContextCompat.getColor(this, R.color.signal))
                value.textSize = 12.5f
                value.typeface = Typeface.MONOSPACE
                row.addView(value)
                box.addView(row)
            }
            content.addView(box)
        }

        // the cards themselves
        content.addView(sectionLabel(if (filter == null) "كل الكروت" else "كروت: ${filter?.label}"))
        val list = LinearLayout(this)
        list.orientation = LinearLayout.VERTICAL
        list.setBackgroundResource(R.drawable.bg_card)
        list.setPadding(dp(14), dp(4), dp(14), dp(4))
        val shown = cards.filter { filter == null || it.status(now) == filter }
        if (shown.isEmpty()) {
            val empty = TextView(this)
            empty.text = "مفيش كروت في الحالة دي"
            empty.setTextColor(ContextCompat.getColor(this, R.color.ink3))
            empty.textSize = 12f
            empty.setPadding(0, dp(14), 0, dp(14))
            list.addView(empty)
        }
        for (row in shown.take(60)) list.addView(cardRow(row, now))
        content.addView(list)
        if (shown.size > 60) {
            val more = TextView(this)
            more.text = "بيظهر أول ٦٠ كارت من ${shown.size}"
            more.setTextColor(ContextCompat.getColor(this, R.color.ink3))
            more.textSize = 11f
            more.gravity = Gravity.CENTER
            more.setPadding(0, dp(10), 0, 0)
            content.addView(more)
        }
    }

    private fun cardList(): LinearLayout {
        val list = LinearLayout(this)
        list.orientation = LinearLayout.VERTICAL
        list.setBackgroundResource(R.drawable.bg_card)
        list.setPadding(dp(14), dp(4), dp(14), dp(4))
        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        lp.topMargin = dp(12)
        list.layoutParams = lp
        val now = System.currentTimeMillis()
        for (row in cards.take(60)) list.addView(cardRow(row, now))
        return list
    }

    private fun cardRow(row: CardRow, now: Long): View {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.HORIZONTAL
        box.gravity = Gravity.CENTER_VERTICAL
        box.setPadding(0, dp(11), 0, dp(11))

        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        box.addView(col, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val code = TextView(this)
        code.text = row.code
        code.setTextColor(ContextCompat.getColor(this, R.color.ink))
        code.textSize = 14.5f
        code.typeface = Typeface.MONOSPACE
        col.addView(code)

        val pkg = Packages.all().firstOrNull { it.id == row.pkgId }
        val meta = TextView(this)
        meta.text = listOfNotNull(
            pkg?.label,
            "${row.price} ج.م",
            row.soldBy?.takeIf { it.isNotBlank() },
            row.firstUsedAt?.let { "استُخدم $it" }
        ).joinToString(" · ")
        meta.setTextColor(ContextCompat.getColor(this, R.color.ink3))
        meta.textSize = 11f
        meta.setPadding(0, dp(2), 0, 0)
        col.addView(meta)

        val status = row.status(now)
        val pill = TextView(this)
        pill.text = status.label
        pill.textSize = 11f
        pill.setTypeface(null, Typeface.BOLD)
        pill.setPadding(dp(10), dp(5), dp(10), dp(5))
        pill.setBackgroundResource(
            when (status) {
                CardStatus.NEW -> R.drawable.bg_chip
                CardStatus.SOLD -> R.drawable.bg_pill_ok
                CardStatus.USED -> R.drawable.bg_pill_signal
                CardStatus.EXPIRED -> R.drawable.bg_pill_muted
            }
        )
        pill.setTextColor(
            ContextCompat.getColor(
                this,
                when (status) {
                    CardStatus.NEW -> R.color.ink2
                    CardStatus.SOLD -> R.color.ok_text
                    CardStatus.USED -> R.color.signal
                    CardStatus.EXPIRED -> R.color.ink3
                }
            )
        )
        box.addView(pill)

        box.setOnClickListener { actions(row) }
        return box
    }

    private fun actions(row: CardRow) {
        if (!Session.canSell) {
            Toast.makeText(this, "مش مسموح لك تغيّر حالة كارت", Toast.LENGTH_SHORT).show()
            return
        }
        val pkg = Packages.all().firstOrNull { it.id == row.pkgId } ?: Packages.all().lastOrNull()
        val options = arrayOf("علّم كمتباع", "علّم كمستخدم", "إعادة طباعة", "رجّع جديد")
        AlertDialog.Builder(this)
            .setTitle(row.code)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> askSeller(row)
                    1 -> {
                        if (pkg == null) {
                            Toast.makeText(this, "ضيف باقة الأول", Toast.LENGTH_SHORT).show()
                        } else {
                            db.markUsed(row.code, pkg)
                            render()
                        }
                    }
                    2 -> {
                        LastCodes.codes = listOf(row.code)
                        startActivity(android.content.Intent(this, ThermalPrintActivity::class.java))
                    }
                    else -> {
                        db.resetStatus(row.code)
                        render()
                    }
                }
            }
            .show()
    }

    private fun askSeller(row: CardRow) {
        val input = EditText(this)
        input.hint = "اسم الموزع أو الكافيه"
        input.setText(row.soldBy ?: "")
        val wrap = FrameLayout(this)
        wrap.setPadding(dp(16), dp(8), dp(16), 0)
        wrap.addView(input)
        AlertDialog.Builder(this)
            .setTitle("مين اللي خد الكارت؟")
            .setView(wrap)
            .setPositiveButton(R.string.save) { _, _ ->
                db.markSold(row.code, input.text.toString().trim(), row.price)
                render()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun statRow(label: String, value: String): LinearLayout {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(0, dp(7), 0, dp(7))
        val l = TextView(this)
        l.text = label
        l.setTextColor(ContextCompat.getColor(this, R.color.ink2))
        l.textSize = 12.5f
        row.addView(l, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val v = TextView(this)
        v.text = value
        v.setTextColor(ContextCompat.getColor(this, R.color.ink))
        v.textSize = 13.5f
        v.typeface = Typeface.MONOSPACE
        row.addView(v)
        return row
    }

    private fun sectionLabel(text: String): TextView {
        val tv = TextView(this)
        tv.text = text
        tv.setTextColor(ContextCompat.getColor(this, R.color.ink2))
        tv.textSize = 12.5f
        tv.setTypeface(null, Typeface.BOLD)
        tv.setPadding(0, dp(16), 0, dp(8))
        return tv
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
