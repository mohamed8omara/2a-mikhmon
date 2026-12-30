package com.a2.mikhmon

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.a2.mikhmon.data.Role
import com.a2.mikhmon.data.Roles
import com.a2.mikhmon.data.Session

/** Owner, distributor and subscriber roles with local PINs. */
class RolesActivity : AppCompatActivity() {

    private lateinit var content: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_roles)
        Session.init(this)
        content = findViewById(R.id.content)
        findViewById<FrameLayout>(R.id.btn_back).setOnClickListener { finish() }
        render()
    }

    private fun render() {
        content.removeAllViews()
        findViewById<TextView>(R.id.tv_role).text =
            "الدور الحالي: ${Session.role.label} · ${Session.actor}"

        // switch role
        content.addView(sectionLabel("الدور"))
        val switchCard = card()
        val switchRow = LinearLayout(this)
        switchRow.orientation = LinearLayout.HORIZONTAL
        for (role in Role.values()) {
            switchRow.addView(chip(role.label, Session.role == role) { switchTo(role) })
        }
        switchCard.addView(switchRow)
        switchCard.addView(hint("المالك بيصدر ويبيع ويعدّل. الموزع بيبيع ويعيد الطباعة ويشوف مبيعاته بس. المستخدم بيشوف صفحته ومتبقيه بدون أسعار."))
        content.addView(switchCard)

        // owner pin
        content.addView(sectionLabel("PIN المالك"))
        val ownerCard = card()
        ownerCard.addView(settingRow(
            if (Roles.hasPin(this, Role.OWNER)) "تغيير PIN المالك" else "تحديد PIN المالك"
        ) { askPin("PIN المالك") { pin -> Roles.setPin(this, Role.OWNER, pin); render() } })
        if (Roles.hasPin(this, Role.OWNER)) {
            ownerCard.addView(settingRow("إلغاء PIN المالك", danger = true) {
                Roles.clearPin(this, Role.OWNER)
                render()
            })
        }
        content.addView(ownerCard)

        // distributors
        content.addView(sectionLabel("الموزعين"))
        val distCard = card()
        val list = Roles.distributors(this)
        if (list.isEmpty()) {
            distCard.addView(hint("مفيش موزعين. ضيف موزع باسمه وPIN عشان مبيعاته تتحسب لوحده."))
        } else {
            for (d in list) {
                val row = LinearLayout(this)
                row.orientation = LinearLayout.HORIZONTAL
                row.gravity = Gravity.CENTER_VERTICAL
                row.setPadding(0, dp(11), 0, dp(11))
                val name = TextView(this)
                name.text = d.name
                name.setTextColor(ContextCompat.getColor(this, R.color.ink))
                name.textSize = 13.5f
                row.addView(name, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                val del = TextView(this)
                del.text = "حذف"
                del.setTextColor(ContextCompat.getColor(this, R.color.danger))
                del.textSize = 12f
                del.setPadding(dp(10), dp(4), 0, dp(4))
                del.setOnClickListener {
                    Roles.removeDistributor(this, d.name)
                    render()
                }
                row.addView(del)
                distCard.addView(row)
            }
        }
        distCard.addView(settingRow("إضافة موزع") { askDistributor() })
        content.addView(distCard)

        // user pin
        content.addView(sectionLabel("PIN المستخدم"))
        val userCard = card()
        userCard.addView(settingRow(
            if (Roles.hasPin(this, Role.USER)) "تغيير PIN المستخدم" else "تحديد PIN المستخدم"
        ) { askPin("PIN المستخدم") { pin -> Roles.setPin(this, Role.USER, pin); render() } })
        content.addView(userCard)
    }

    private fun switchTo(role: Role) {
        when (role) {
            Role.OWNER -> {
                if (!Roles.hasPin(this, Role.OWNER)) {
                    Session.set(this, Role.OWNER, "المالك")
                    render()
                } else {
                    askPin("PIN المالك") { pin ->
                        if (Roles.check(this, Role.OWNER, pin)) {
                            Session.set(this, Role.OWNER, "المالك")
                            render()
                        } else wrong()
                    }
                }
            }
            Role.USER -> {
                if (!Roles.hasPin(this, Role.USER)) {
                    Session.set(this, Role.USER, "مستخدم")
                    render()
                } else {
                    askPin("PIN المستخدم") { pin ->
                        if (Roles.check(this, Role.USER, pin)) {
                            Session.set(this, Role.USER, "مستخدم")
                            render()
                        } else wrong()
                    }
                }
            }
            Role.DISTRIBUTOR -> {
                val names = Roles.distributors(this)
                if (names.isEmpty()) {
                    Toast.makeText(this, "ضيف موزع الأول", Toast.LENGTH_SHORT).show()
                    return
                }
                val labels = names.map { it.name }.toTypedArray()
                AlertDialog.Builder(this)
                    .setTitle("مين الموزع؟")
                    .setItems(labels) { _, which ->
                        val name = labels[which]
                        askPin("PIN الموزع") { pin ->
                            if (Roles.checkDistributor(this, name, pin)) {
                                Session.set(this, Role.DISTRIBUTOR, name)
                                render()
                            } else wrong()
                        }
                    }
                    .setNegativeButton(R.string.cancel, null)
                    .show()
            }
        }
    }

    private fun wrong() {
        Toast.makeText(this, "PIN غلط", Toast.LENGTH_SHORT).show()
    }

    private fun askPin(title: String, onPin: (String) -> Unit) {
        val input = EditText(this)
        input.hint = "٤ أرقام أو أكتر"
        input.inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD
        val wrap = FrameLayout(this)
        wrap.setPadding(dp(16), dp(8), dp(16), 0)
        wrap.addView(input)
        AlertDialog.Builder(this)
            .setTitle(title)
            .setView(wrap)
            .setPositiveButton(R.string.save) { _, _ ->
                val pin = input.text.toString().trim()
                if (pin.length >= 4) onPin(pin) else Toast.makeText(this, "PIN قصير", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun askDistributor() {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(dp(16), dp(8), dp(16), 0)
        val name = EditText(this)
        name.hint = "اسم الموزع"
        val pin = EditText(this)
        pin.hint = "PIN"
        pin.inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD
        box.addView(name)
        box.addView(pin)
        AlertDialog.Builder(this)
            .setTitle("موزع جديد")
            .setView(box)
            .setPositiveButton(R.string.save) { _, _ ->
                val n = name.text.toString().trim()
                val p = pin.text.toString().trim()
                if (n.isEmpty() || p.length < 4) {
                    Toast.makeText(this, "اكتب الاسم وPIN ٤ أرقام", Toast.LENGTH_SHORT).show()
                } else {
                    Roles.addDistributor(this, n, p)
                    render()
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun card(): LinearLayout {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setBackgroundResource(R.drawable.bg_card)
        box.setPadding(dp(14), dp(10), dp(14), dp(10))
        return box
    }

    private fun chip(text: String, on: Boolean, click: () -> Unit): TextView {
        val tv = TextView(this)
        tv.text = text
        tv.textSize = 12f
        tv.gravity = Gravity.CENTER
        tv.setTypeface(null, Typeface.BOLD)
        tv.setPadding(dp(6), dp(9), dp(6), dp(9))
        tv.setBackgroundResource(if (on) R.drawable.bg_chip_on else R.drawable.bg_chip)
        tv.setTextColor(ContextCompat.getColor(this, if (on) android.R.color.white else R.color.ink2))
        tv.setOnClickListener { click() }
        val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        lp.marginEnd = dp(5)
        tv.layoutParams = lp
        return tv
    }

    private fun settingRow(label: String, danger: Boolean = false, click: () -> Unit): LinearLayout {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(0, dp(12), 0, dp(12))
        val tv = TextView(this)
        tv.text = label
        tv.setTextColor(ContextCompat.getColor(this, if (danger) R.color.danger else R.color.ink))
        tv.textSize = 13.5f
        row.addView(tv, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val arrow = TextView(this)
        arrow.text = "‹"
        arrow.setTextColor(ContextCompat.getColor(this, R.color.ink3))
        arrow.textSize = 16f
        row.addView(arrow)
        row.setOnClickListener { click() }
        return row
    }

    private fun hint(text: String): TextView {
        val tv = TextView(this)
        tv.text = text
        tv.setTextColor(ContextCompat.getColor(this, R.color.ink3))
        tv.textSize = 11.5f
        tv.setPadding(0, dp(8), 0, dp(4))
        return tv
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
