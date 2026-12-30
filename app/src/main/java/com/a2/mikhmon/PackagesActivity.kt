package com.a2.mikhmon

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
import com.a2.mikhmon.data.Packages
import com.a2.mikhmon.data.Pkg

class PackagesActivity : AppCompatActivity() {

    private val times = listOf(
        "1h" to "ساعة",
        "2h" to "ساعتين",
        "3h" to "3 ساعات",
        "6h" to "6 ساعات",
        "12h" to "12 ساعة",
        "1d" to "يوم",
        "7d" to "أسبوع",
        "30d" to "شهر"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_packages)
        Packages.init(this)

        findViewById<FrameLayout>(R.id.btn_back).setOnClickListener { finish() }
        findViewById<View>(R.id.btn_add).setOnClickListener { edit(null) }
        render()
    }

    private fun render() {
        val list = findViewById<LinearLayout>(R.id.list)
        list.removeAllViews()
        val items = Packages.all()
        if (items.isEmpty()) {
            val empty = TextView(this)
            empty.text = "مفيش باقات. ضيف باقة الأول."
            empty.setTextColor(ContextCompat.getColor(this, R.color.ink3))
            empty.textSize = 12.5f
            empty.setPadding(0, dp(16), 0, dp(16))
            list.addView(empty)
            return
        }
        items.forEachIndexed { index, pkg ->
            if (index > 0) {
                val divider = View(this)
                divider.setBackgroundColor(ContextCompat.getColor(this, R.color.line))
                list.addView(divider, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)))
            }
            list.addView(row(pkg))
        }
    }

    private fun row(pkg: Pkg): View {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(0, dp(13), 0, dp(13))

        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        row.addView(col, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val name = TextView(this)
        name.text = pkg.label
        name.setTextColor(ContextCompat.getColor(this, R.color.ink))
        name.textSize = 14.5f
        name.setTypeface(null, android.graphics.Typeface.BOLD)
        col.addView(name)

        val meta = TextView(this)
        meta.text = "${pkg.dataLabel()} · ${pkg.timeLabel()} · ${pkg.rateLimit}"
        meta.setTextColor(ContextCompat.getColor(this, R.color.ink3))
        meta.textSize = 11.5f
        meta.setPadding(0, dp(2), 0, 0)
        col.addView(meta)

        val price = TextView(this)
        price.text = "${pkg.price} ج.م"
        price.setTextColor(ContextCompat.getColor(this, R.color.signal))
        price.textSize = 14f
        price.typeface = android.graphics.Typeface.MONOSPACE
        row.addView(price)

        row.setOnClickListener { edit(pkg) }
        return row
    }

    private fun edit(existing: Pkg?) {
        val view = LayoutInflater.from(this).inflate(R.layout.dialog_package, null)
        val name = view.findViewById<EditText>(R.id.p_name)
        val price = view.findViewById<EditText>(R.id.p_price)
        val gb = view.findViewById<EditText>(R.id.p_gb)
        val rate = view.findViewById<EditText>(R.id.p_rate)
        val timesRow = view.findViewById<LinearLayout>(R.id.p_times)
        val delete = view.findViewById<TextView>(R.id.p_delete)

        var selectedTime = existing?.uptime ?: "3h"

        name.setText(existing?.name.orEmpty())
        price.setText((existing?.price ?: 10).toString())
        gb.setText(((existing?.bytes ?: 1_000_000_000L) / 1_000_000_000.0).toString())
        rate.setText(existing?.rateLimit ?: "2M/2M")
        delete.visibility = if (existing == null) View.GONE else View.VISIBLE

        val chips = ArrayList<TextView>()
        for ((key, label) in times) {
            val tv = TextView(this)
            tv.text = label
            tv.textSize = 11.5f
            tv.gravity = Gravity.CENTER
            tv.setPadding(dp(10), dp(8), dp(10), dp(8))
            tv.setBackgroundResource(R.drawable.bg_chip)
            tv.setTextColor(ContextCompat.getColor(this, R.color.ink2))
            tv.typeface = android.graphics.Typeface.DEFAULT_BOLD
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            )
            lp.marginEnd = dp(6)
            timesRow.addView(tv, lp)
            chips.add(tv)
            tv.setOnClickListener {
                selectedTime = key
                paintChips(chips, selectedTime)
            }
        }
        paintChips(chips, selectedTime)

        val dialog = AlertDialog.Builder(this)
            .setView(view)
            .setPositiveButton(R.string.save, null)
            .setNegativeButton(R.string.cancel, null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val p = price.text.toString().toIntOrNull() ?: 0
                val g = gb.text.toString().toDoubleOrNull() ?: 0.0
                if (p <= 0 || g <= 0) {
                    Toast.makeText(this, "اكتب سعر وبيانات صح", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                val bytes = (g * 1_000_000_000L).toLong()
                val id = existing?.id ?: Packages.newId()
                val profile = existing?.profile ?: ("hs-" + (bytes / 1_000_000) + "m-" + selectedTime)
                val updated = Pkg(
                    id = id,
                    profile = profile,
                    name = name.text.toString().trim().ifEmpty { "${g} جيجا" },
                    bytes = bytes,
                    uptime = selectedTime,
                    price = p,
                    rateLimit = rate.text.toString().trim().ifEmpty { "2M/2M" }
                )
                val list = Packages.all().toMutableList()
                val idx = list.indexOfFirst { it.id == id }
                if (idx >= 0) list[idx] = updated else list.add(updated)
                Packages.save(this, list)
                render()
                dialog.dismiss()
            }
        }

        delete.setOnClickListener {
            val list = Packages.all().filter { it.id != existing?.id }
            Packages.save(this, list)
            render()
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun paintChips(chips: List<TextView>, selected: String) {
        val keys = times.map { it.first }
        chips.forEachIndexed { i, tv ->
            val on = keys[i] == selected
            tv.setBackgroundResource(if (on) R.drawable.bg_chip_on else R.drawable.bg_chip)
            tv.setTextColor(ContextCompat.getColor(this, if (on) android.R.color.white else R.color.ink2))
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
