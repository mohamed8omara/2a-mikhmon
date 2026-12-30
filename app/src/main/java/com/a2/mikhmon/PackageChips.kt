package com.a2.mikhmon

import android.app.Activity
import android.graphics.Typeface
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.Space
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.a2.mikhmon.data.Pkg

/**
 * Package chips used by generate and vouchers. Chips are built from the user's
 * package list, so adding a package in Settings shows up here.
 */
object PackageChips {

    fun render(
        activity: Activity,
        row: LinearLayout,
        items: List<Pkg>,
        selectedId: String?,
        paddingDp: Int,
        onPick: (Pkg) -> Unit
    ) {
        row.removeAllViews()
        if (items.isEmpty()) return
        items.forEachIndexed { index, pkg ->
            if (index > 0) {
                val gap = Space(activity)
                row.addView(gap, LinearLayout.LayoutParams(dp(activity, 10), 1))
            }
            row.addView(chip(activity, pkg, pkg.id == selectedId, paddingDp) { onPick(pkg) },
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
    }

    private fun chip(
        activity: Activity,
        pkg: Pkg,
        on: Boolean,
        paddingDp: Int,
        click: () -> Unit
    ): LinearLayout {
        val box = LinearLayout(activity)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(dp(activity, paddingDp), dp(activity, paddingDp), dp(activity, paddingDp), dp(activity, paddingDp))
        box.setBackgroundResource(if (on) R.drawable.bg_pkg_on else R.drawable.bg_pkg)
        box.isClickable = true
        box.isFocusable = true
        box.setOnClickListener { click() }

        val name = TextView(activity)
        name.text = pkg.label
        name.setTextColor(ContextCompat.getColor(activity, R.color.ink))
        name.textSize = 13.5f
        name.typeface = Typeface.DEFAULT_BOLD
        box.addView(name)

        val price = TextView(activity)
        price.text = "${pkg.price} ج.م · ${pkg.dataLabel()}"
        price.setTextColor(ContextCompat.getColor(activity, R.color.ink3))
        price.textSize = 11.5f
        price.typeface = Typeface.MONOSPACE
        price.setPadding(0, dp(activity, 3), 0, 0)
        box.addView(price)
        return box
    }

    private fun dp(activity: Activity, v: Int) = (v * activity.resources.displayMetrics.density).toInt()
}
