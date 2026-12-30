package com.a2.mikhmon

import android.os.Bundle
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import com.a2.mikhmon.data.AppLock
import com.a2.mikhmon.data.Role
import com.a2.mikhmon.data.Roles
import com.a2.mikhmon.data.SecureStore

class SettingsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        val prefs = SecureStore.prefs(this)
        val network = findViewById<EditText>(R.id.et_network)
        val capacity = findViewById<EditText>(R.id.et_capacity)
        val prefix = findViewById<EditText>(R.id.et_prefix)
        val hide = findViewById<SwitchCompat>(R.id.sw_hide_prices)
        val appLock = findViewById<SwitchCompat>(R.id.sw_app_lock)

        network.setText(prefs.getString("network_name", "شبكة 2A"))
        capacity.setText(prefs.getInt("capacity", 25).toString())
        prefix.setText(prefs.getString("code_prefix", ""))
        hide.isChecked = prefs.getBoolean("hide_prices", false)
        appLock.isChecked = AppLock.enabled(this)
        appLock.setOnCheckedChangeListener { _, on ->
            if (on && !Roles.hasPin(this, Role.OWNER)) {
                // A lock with no PIN would be no lock: ask for one now.
                askOwnerPin { pin ->
                    Roles.setPin(this, Role.OWNER, pin)
                    AppLock.setEnabled(this, true)
                    appLock.isChecked = true
                    Toast.makeText(this, "اتقفل التطبيق بـ PIN المالك", Toast.LENGTH_SHORT).show()
                }
                appLock.isChecked = false
            } else {
                AppLock.setEnabled(this, on)
            }
        }

        findViewById<FrameLayout>(R.id.btn_back).setOnClickListener { finish() }
        findViewById<android.view.View>(R.id.row_subscriber).setOnClickListener {
            startActivity(android.content.Intent(this, SubscriberActivity::class.java))
        }
        findViewById<android.view.View>(R.id.row_update).setOnClickListener {
            startActivity(android.content.Intent(this, UpdateActivity::class.java))
        }
        findViewById<android.view.View>(R.id.row_alerts).setOnClickListener {
            startActivity(android.content.Intent(this, AlertsActivity::class.java))
        }
        findViewById<android.view.View>(R.id.row_hotspot_pages).setOnClickListener {
            startActivity(android.content.Intent(this, HotspotPagesActivity::class.java))
        }
        findViewById<android.view.View>(R.id.row_roles).setOnClickListener {
            startActivity(android.content.Intent(this, RolesActivity::class.java))
        }
        findViewById<android.view.View>(R.id.row_audit).setOnClickListener {
            startActivity(android.content.Intent(this, AuditActivity::class.java))
        }
        findViewById<android.view.View>(R.id.row_cards).setOnClickListener {
            startActivity(android.content.Intent(this, CardsActivity::class.java))
        }
        findViewById<android.view.View>(R.id.row_card_design).setOnClickListener {
            startActivity(android.content.Intent(this, CardDesignActivity::class.java))
        }
        findViewById<android.view.View>(R.id.row_packages).setOnClickListener {
            startActivity(android.content.Intent(this, PackagesActivity::class.java))
        }
        findViewById<android.view.View>(R.id.btn_save).setOnClickListener {
            val cap = capacity.text.toString().toIntOrNull() ?: 25
            prefs.edit()
                .putString("network_name", network.text.toString().trim().ifEmpty { "شبكة 2A" })
                .putInt("capacity", cap.coerceIn(1, 500))
                .putString("code_prefix", prefix.text.toString().trim())
                .putBoolean("hide_prices", hide.isChecked)
                .apply()
            Toast.makeText(this, "اتحفظت الإعدادات", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun askOwnerPin(onPin: (String) -> Unit) {
        val box = android.widget.LinearLayout(this)
        box.orientation = android.widget.LinearLayout.VERTICAL
        box.setPadding(dp(20), dp(8), dp(20), dp(0))
        val input = EditText(this)
        input.hint = "PIN المالك (٤ أرقام)"
        input.inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD
        box.addView(input)
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("PIN المالك")
            .setView(box)
            .setPositiveButton("حفظ") { _, _ ->
                val pin = input.text.toString().trim()
                if (pin.length >= 4) onPin(pin)
                else Toast.makeText(this, "PIN قصير", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
