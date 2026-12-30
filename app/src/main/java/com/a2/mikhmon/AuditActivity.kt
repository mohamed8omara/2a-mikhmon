package com.a2.mikhmon

import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.a2.mikhmon.data.AuditEntry
import com.a2.mikhmon.data.CardDb

/** Read-only trail of everything that moved a card or a design. */
class AuditActivity : AppCompatActivity() {

    private lateinit var db: CardDb
    private lateinit var content: LinearLayout
    private var filter: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_audit)
        db = CardDb(this)
        content = findViewById(R.id.content)
        findViewById<FrameLayout>(R.id.btn_back).setOnClickListener { finish() }
        render()
    }

    private fun render() {
        content.removeAllViews()
        val all = db.audit()
        val actions = all.map { it.action }.distinct()

        val chips = LinearLayout(this)
        chips.orientation = LinearLayout.HORIZONTAL
        val options = listOf<Pair<String, String?>>("الكل (${all.size})" to null) +
            actions.map { a -> (AuditEntry("", "", a, "", "").actionLabel + " (" + all.count { it.action == a } + ")") to a }
        for ((label, key) in options) {
            val tv = TextView(this)
            tv.text = label
            tv.textSize = 11.5f
            tv.gravity = Gravity.CENTER
            tv.setTypeface(null, Typeface.BOLD)
            tv.setPadding(dp(4), dp(9), dp(4), dp(9))
            val on = filter == key
            tv.setBackgroundResource(if (on) R.drawable.bg_chip_on else R.drawable.bg_chip)
            tv.setTextColor(ContextCompat.getColor(this, if (on) android.R.color.white else R.color.ink2))
            tv.setOnClickListener {
                filter = key
                render()
            }
            val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            lp.marginEnd = dp(5)
            chips.addView(tv, lp)
        }
        content.addView(chips)

        val shown = all.filter { filter == null || it.action == filter }
        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.setBackgroundResource(R.drawable.bg_card)
        card.setPadding(dp(14), dp(4), dp(14), dp(4))
        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        lp.topMargin = dp(12)
        content.addView(card, lp)

        if (shown.isEmpty()) {
            val empty = TextView(this)
            empty.text = "السجل فاضي لسه. أول ما تصدر أو تبيع كارت هيظهر هنا."
            empty.setTextColor(ContextCompat.getColor(this, R.color.ink3))
            empty.textSize = 12f
            empty.setPadding(0, dp(14), 0, dp(14))
            card.addView(empty)
            return
        }

        for (e in shown) {
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL
            row.setPadding(0, dp(11), 0, dp(11))

            val col = LinearLayout(this)
            col.orientation = LinearLayout.VERTICAL
            row.addView(col, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

            val title = TextView(this)
            title.text = "${e.actionLabel} · ${e.target}"
            title.setTextColor(ContextCompat.getColor(this, R.color.ink))
            title.textSize = 13.5f
            title.setTypeface(null, Typeface.BOLD)
            col.addView(title)

            val sub = TextView(this)
            sub.text = listOf(e.actor, e.detail, e.at).filter { it.isNotBlank() }.joinToString(" · ")
            sub.setTextColor(ContextCompat.getColor(this, R.color.ink3))
            sub.textSize = 11f
            sub.setPadding(0, dp(2), 0, 0)
            col.addView(sub)
            card.addView(row)
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
