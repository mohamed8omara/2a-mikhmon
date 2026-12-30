package com.a2.mikhmon

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.a2.mikhmon.data.AppLock
import com.a2.mikhmon.data.SecureStore
import com.a2.mikhmon.net.Mndp
import com.a2.mikhmon.net.MndpDevice
import com.a2.mikhmon.router.ConnectResult
import com.a2.mikhmon.router.RouterConfig
import com.a2.mikhmon.router.RouterOsClient
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate

class ConnectActivity : AppCompatActivity() {

    private lateinit var etHost: EditText
    private lateinit var etPort: EditText
    private lateinit var etUser: EditText
    private lateinit var etPass: EditText
    private lateinit var etPin: EditText
    private lateinit var ctlHost: LinearLayout
    private lateinit var ctlPort: LinearLayout
    private lateinit var ctlUser: LinearLayout
    private lateinit var ctlPass: LinearLayout
    private lateinit var ctlPin: LinearLayout
    private lateinit var segPin: LinearLayout
    private lateinit var segCa: TextView
    private lateinit var btnTest: LinearLayout
    private lateinit var btnTestLabel: TextView
    private lateinit var segPinLabel: TextView
    private lateinit var btnDemo: TextView
    private lateinit var resultCard: LinearLayout
    private lateinit var resultTitle: TextView
    private lateinit var resultSub: TextView
    private lateinit var resultMark: FrameLayout
    private lateinit var resultIcon: ImageView

    private val ui = Handler(Looper.getMainLooper())
    private var connected: RouterConfig? = null
    private var caDer: ByteArray? = null
    private var useCa = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (AppLock.needsUnlock(this)) {
            startActivity(Intent(this, LockActivity::class.java))
            finish()
            return
        }
        setContentView(R.layout.activity_connect)
        bind()
        restore()
        wire()
        checkForUpdate()
    }

    /** One quiet check at open; a newer build gets a small bar, nothing more. */
    private fun checkForUpdate() {
        Thread {
            val release = try {
                com.a2.mikhmon.data.Updater.newest()
            } catch (e: Exception) {
                null
            }
            if (release == null || !com.a2.mikhmon.data.Updater.isNewer(release, BuildConfig.VERSION_NAME)) return@Thread
            ui.post {
                val content = findViewById<View>(android.R.id.content)
                val root = if (content is android.view.ViewGroup) content.getChildAt(0) else null
                val holder = if (root is android.widget.ScrollView) root.getChildAt(0) as? android.view.ViewGroup else root as? android.view.ViewGroup
                if (holder == null || isFinishing) return@post
                val bar = TextView(this)
                bar.text = "فيه تحديث ${release.tag} · اضغط للتنزيل"
                bar.textSize = 12.5f
                bar.gravity = android.view.Gravity.CENTER
                bar.setTextColor(android.graphics.Color.WHITE)
                bar.setBackgroundResource(R.drawable.bg_btn_primary)
                bar.setPadding(dp(12), dp(10), dp(12), dp(10))
                bar.setOnClickListener {
                    startActivity(Intent(this, UpdateActivity::class.java))
                }
                val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                lp.topMargin = dp(10)
                holder.addView(bar, 0, lp)
            }
        }.start()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun bind() {
        etHost = findViewById(R.id.et_host)
        etPort = findViewById(R.id.et_port)
        etUser = findViewById(R.id.et_user)
        etPass = findViewById(R.id.et_pass)
        etPin = findViewById(R.id.et_pin)
        ctlHost = findViewById(R.id.ctl_host)
        ctlPort = findViewById(R.id.ctl_port)
        ctlUser = findViewById(R.id.ctl_user)
        ctlPass = findViewById(R.id.ctl_pass)
        ctlPin = findViewById(R.id.ctl_pin)
        segPin = findViewById(R.id.seg_pin)
        segCa = findViewById(R.id.seg_ca)
        btnTest = findViewById(R.id.btn_test)
        btnTestLabel = findViewById(R.id.btn_test_label)
        segPinLabel = findViewById(R.id.seg_pin_label)
        btnDemo = findViewById(R.id.btn_demo)
        resultCard = findViewById(R.id.result_card)
        resultTitle = findViewById(R.id.result_title)
        resultSub = findViewById(R.id.result_sub)
        resultMark = findViewById(R.id.result_mark)
        resultIcon = findViewById(R.id.result_icon)
    }

    private fun restore() {
        val p = SecureStore.prefs(this)
        etHost.setText(p.getString("host", "192.168.88.1"))
        etPort.setText(p.getString("port", "8729"))
        etUser.setText(p.getString("user", "2a-cards"))
        etPin.setText(p.getString("pin", ""))
        etPass.setText(SecureStore.getSecret(this, "pass"))
        caDer = SecureStore.getSecret(this, "ca").takeIf { it.isNotEmpty() }?.let { android.util.Base64.decode(it, android.util.Base64.NO_WRAP) }
    }

    private fun wire() {
        listOf(ctlHost to etHost, ctlPort to etPort, ctlUser to etUser, ctlPass to etPass, ctlPin to etPin)
            .forEach { (ctl, et) ->
                et.setOnFocusChangeListener { _, has ->
                    ctl.setBackgroundResource(if (has) R.drawable.bg_control_focused else R.drawable.bg_control)
                }
            }

        findViewById<ImageView>(R.id.btn_eye).setOnClickListener {
            val visible = etPass.inputType == (InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)
            etPass.inputType = if (visible)
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            else
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            etPass.setSelection(etPass.text.length)
        }

        findViewById<android.view.View>(R.id.btn_settings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        segPin.setOnClickListener { setMode(false) }
        segCa.setOnClickListener { setMode(true) }

        findViewById<View>(R.id.btn_discover).setOnClickListener { discover() }
        btnTest.setOnClickListener {
            connected?.let { openDashboard(it, false); return@setOnClickListener }
            testConnection()
        }

        btnDemo.setOnClickListener { openDashboard(demoConfig(), true) }
    }

    private fun setMode(ca: Boolean) {
        useCa = ca
        segPin.setBackgroundResource(if (ca) android.R.color.transparent else R.drawable.bg_seg_on)
        segCa.setBackgroundResource(if (ca) R.drawable.bg_seg_on else android.R.color.transparent)
        segPinLabel.setTextColor(ContextCompat.getColor(this, if (ca) R.color.ink2 else R.color.ink))
        segCa.setTextColor(ContextCompat.getColor(this, if (ca) R.color.ink else R.color.ink2))
        if (ca) pickCa.launch(arrayOf("*/*")) else hideResult()
    }

    private val pickCa = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        try {
            val bytes = contentResolver.openInputStream(uri)!!.use { it.readBytes() }
            CertificateFactory.getInstance("X.509").generateCertificate(bytes.inputStream()) as X509Certificate
            caDer = bytes
            SecureStore.putSecret(this, "ca", android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP))
            Toast.makeText(this, "تم تحميل شهادة CA", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "الملف مش شهادة صالحة", Toast.LENGTH_SHORT).show()
        }
    }

    /** MNDP broadcast: find MikroTik routers on the local network and fill the address. */
    private fun discover() {
        val button = findViewById<TextView>(R.id.btn_discover)
        button.isEnabled = false
        button.text = "بندوّر… (٣ ثواني)"
        Thread {
            val found = try {
                Mndp.discover(2500)
            } catch (e: Exception) {
                emptyList()
            }
            ui.post {
                button.isEnabled = true
                button.text = "دوّر على الراوتر في الشبكة"
                showDiscovered(found)
            }
        }.start()
    }

    private fun showDiscovered(found: List<MndpDevice>) {
        val devices = if (found.isEmpty()) listOf(Mndp.demoDevice()) else found
        val labels = devices.map { d ->
            "${d.identity.ifBlank { "راوتر مايكروتك" }}  ·  ${d.version}  ·  ${d.host}"
        }.toTypedArray()
        val title = if (found.isEmpty())
            "مفيش رد من أي راوتر · دي بيانات جهاز تجريبي"
        else
            "لقينا ${found.size} راوتر"
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(title)
            .setItems(labels) { _, which ->
                val d = devices[which]
                etHost.setText(d.host)
                resultCard.visibility = View.VISIBLE
                resultCard.setBackgroundResource(R.drawable.bg_result)
                resultMark.setBackgroundResource(R.drawable.bg_mark)
                resultIcon.setImageResource(R.drawable.ic_check)
                resultTitle.setTextColor(ContextCompat.getColor(this, R.color.ok_text))
                resultSub.setTextColor(ContextCompat.getColor(this, R.color.ok_text2))
                resultTitle.text = d.identity.ifBlank { d.host }
                resultSub.text = listOf(d.version, d.board, d.mac).filter { it.isNotBlank() }.joinToString(" · ")
                resultSub.textDirection = View.TEXT_DIRECTION_LTR
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun testConnection() {
        val host = etHost.text.toString().trim()
        val port = etPort.text.toString().trim().toIntOrNull() ?: 8729
        val user = etUser.text.toString().trim()
        val pass = etPass.text.toString()
        val pin = etPin.text.toString().trim()

        if (host.isEmpty()) return toast(getString(R.string.err_host))
        if (user.isEmpty() || pass.isEmpty()) return toast(getString(R.string.err_creds))
        if (port == 8729 && pin.isEmpty() && (!useCa || caDer == null)) return toast(getString(R.string.err_pin))

        val cfg = RouterConfig(host, port, user, pass, pin.ifEmpty { null }, if (useCa) caDer else null)
        btnTest.isEnabled = false
        btnTestLabel.text = getString(R.string.testing)

        Thread {
            try {
                val res: ConnectResult = RouterOsClient(cfg).use { c ->
                    c.connect()
                    c.probe()
                }
                ui.post { onConnected(cfg, res) }
            } catch (e: Exception) {
                ui.post { onFailed(e.message ?: e.javaClass.simpleName) }
            }
        }.start()
    }

    private fun onConnected(cfg: RouterConfig, res: ConnectResult) {
        connected = cfg
        btnTest.isEnabled = true
        btnTestLabel.text = getString(R.string.open_dashboard)

        resultCard.visibility = View.VISIBLE
        resultCard.setBackgroundResource(R.drawable.bg_result)
        resultMark.setBackgroundResource(R.drawable.bg_mark)
        resultIcon.setImageResource(R.drawable.ic_check)
        resultTitle.setTextColor(ContextCompat.getColor(this, R.color.ok_text))
        resultSub.setTextColor(ContextCompat.getColor(this, R.color.ok_text2))
        resultTitle.text = "متصل · ${res.version}"
        resultSub.text = "${res.board} · ${res.latencyMs} ms"
        resultSub.textDirection = View.TEXT_DIRECTION_LTR

        val p = SecureStore.prefs(this).edit()
        p.putString("host", cfg.host)
        p.putString("port", cfg.port.toString())
        p.putString("user", cfg.user)
        p.putString("pin", cfg.pin ?: "")
        p.apply()
        SecureStore.putSecret(this, "pass", cfg.password)
    }

    private fun onFailed(message: String) {
        connected = null
        btnTest.isEnabled = true
        btnTestLabel.text = getString(R.string.test_connection)

        resultCard.visibility = View.VISIBLE
        resultCard.setBackgroundResource(R.drawable.bg_result_err)
        resultMark.setBackgroundResource(R.drawable.bg_mark_err)
        resultIcon.setImageResource(R.drawable.ic_bolt)
        resultTitle.setTextColor(ContextCompat.getColor(this, R.color.danger))
        resultSub.setTextColor(ContextCompat.getColor(this, R.color.danger))
        resultTitle.text = "مش قادر أوصل"
        resultSub.text = message
        resultSub.textDirection = View.TEXT_DIRECTION_RTL
    }

    private fun hideResult() {
        resultCard.visibility = View.GONE
        connected = null
        btnTestLabel.text = getString(R.string.test_connection)
    }

    private fun demoConfig() = RouterConfig("demo", 8729, "demo", "demo", null)

    private fun openDashboard(cfg: RouterConfig, demo: Boolean) {
        val i = Intent(this, DashboardActivity::class.java)
        i.putExtra("demo", demo)
        i.putExtra("host", cfg.host)
        i.putExtra("port", cfg.port)
        i.putExtra("user", cfg.user)
        i.putExtra("pass", cfg.password)
        i.putExtra("pin", cfg.pin)
        i.putExtra("ca", cfg.caDer)
        startActivity(i)
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
