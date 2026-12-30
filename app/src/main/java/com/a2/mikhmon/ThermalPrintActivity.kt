package com.a2.mikhmon

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.a2.mikhmon.data.CardStyles
import com.a2.mikhmon.data.Packages
import com.a2.mikhmon.data.Pkg
import com.a2.mikhmon.data.SecureStore
import com.a2.mikhmon.print.EscPos
import com.a2.mikhmon.print.LastCodes
import com.a2.mikhmon.print.ThermalPrinter
import com.a2.mikhmon.ui.CardPreview
import java.util.concurrent.Executors

class ThermalPrintActivity : AppCompatActivity() {

    private lateinit var pkg: Pkg
    private lateinit var network: String
    private var copies = 1
    private var selected: BluetoothDevice? = null
    private lateinit var content: LinearLayout
    private lateinit var status: TextView
    private lateinit var copiesLabel: TextView
    private lateinit var printerList: LinearLayout
    private lateinit var printButton: TextView
    private val ui = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()

    private val askPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) refreshPrinters() else setStatus("من غير صلاحية البلوتوث مش هينفع نطبع", true)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_thermal)
        Packages.init(this)
        pkg = Packages.all().lastOrNull() ?: Pkg("p1g", "hs-1g-3h", "1 جيجا / 3 ساعات", 1_000_000_000L, "3h", 10)
        network = SecureStore.prefs(this).getString("network_name", "شبكة 2A") ?: "شبكة 2A"

        content = findViewById(R.id.content)
        findViewById<FrameLayout>(R.id.btn_back).setOnClickListener { finish() }
        build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !ThermalPrinter.hasPermission(this)) {
            askPermission.launch(Manifest.permission.BLUETOOTH_CONNECT)
        }
    }

    private fun build() {
        content.removeAllViews()

        val holder = LinearLayout(this)
        holder.orientation = LinearLayout.VERTICAL
        holder.setBackgroundResource(R.drawable.bg_card)
        holder.setPadding(dp(8), dp(8), dp(8), dp(8))
        val preview = CardPreview(this, null)
        preview.pkg = pkg
        preview.network = network
        preview.style = CardStyles.current(this)
        holder.addView(preview)
        content.addView(holder)

        val copiesRow = LinearLayout(this)
        copiesRow.orientation = LinearLayout.HORIZONTAL
        copiesRow.gravity = Gravity.CENTER_VERTICAL
        copiesRow.setBackgroundResource(R.drawable.bg_card)
        copiesRow.setPadding(dp(14), dp(10), dp(14), dp(10))
        val copiesTitle = TextView(this)
        copiesTitle.text = "عدد الكروت"
        copiesTitle.setTextColor(ContextCompat.getColor(this, R.color.ink))
        copiesTitle.textSize = 14f
        copiesRow.addView(copiesTitle, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        copiesRow.addView(stepButton("−") { changeCopies(-1) })
        copiesLabel = TextView(this)
        copiesLabel.text = "1"
        copiesLabel.setTextColor(ContextCompat.getColor(this, R.color.ink))
        copiesLabel.textSize = 15f
        copiesLabel.gravity = Gravity.CENTER
        copiesLabel.typeface = Typeface.MONOSPACE
        val lp = LinearLayout.LayoutParams(dp(46), dp(40))
        copiesRow.addView(copiesLabel, lp)
        copiesRow.addView(stepButton("+") { changeCopies(1) })
        val rowLp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        rowLp.topMargin = dp(12)
        content.addView(copiesRow, rowLp)

        content.addView(sectionLabel("الطابعة"))
        val printersCard = LinearLayout(this)
        printersCard.orientation = LinearLayout.VERTICAL
        printersCard.setBackgroundResource(R.drawable.bg_card)
        printersCard.setPadding(dp(14), dp(6), dp(14), dp(6))
        printerList = LinearLayout(this)
        printerList.orientation = LinearLayout.VERTICAL
        printersCard.addView(printerList)
        content.addView(printersCard)

        val btRow = LinearLayout(this)
        btRow.orientation = LinearLayout.HORIZONTAL
        btRow.setPadding(0, dp(10), 0, 0)
        btRow.addView(ghostButton("إعدادات البلوتوث") {
            startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        })
        btRow.addView(ghostButton("تحديث القائمة") { refreshPrinters() })
        content.addView(btRow)

        printButton = TextView(this)
        printButton.text = "اطبع على الطابعة"
        printButton.gravity = Gravity.CENTER
        printButton.setTextColor(Color.WHITE)
        printButton.textSize = 15f
        printButton.setTypeface(null, Typeface.BOLD)
        printButton.setBackgroundResource(R.drawable.bg_btn_primary)
        printButton.setOnClickListener { printNow() }
        val btnLp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(54))
        btnLp.topMargin = dp(16)
        content.addView(printButton, btnLp)

        status = TextView(this)
        status.text = "اختار طابعة مربوطة من القائمة"
        status.setTextColor(ContextCompat.getColor(this, R.color.ink3))
        status.textSize = 12f
        status.gravity = Gravity.CENTER
        status.setPadding(0, dp(10), 0, 0)
        content.addView(status)

        val note = TextView(this)
        note.text = "ملاحظة صريحة: كتير من طابعات 58mm الرخيصة مفيهاش صفحة ترميز عربي، فالكود والسعر والـ QR هيطلعوا صح والنص العربي ممكن يطلع رموز. لو الطابعة بتدعم UTF-8 أو CP1256 هتطلع عربي كامل. الحل المضمون: كود لاتيني + QR."
        note.setTextColor(ContextCompat.getColor(this, R.color.ink3))
        note.textSize = 11.5f
        note.setPadding(0, dp(14), 0, 0)
        content.addView(note)

        refreshPrinters()
    }

    private fun refreshPrinters() {
        printerList.removeAllViews()
        if (!ThermalPrinter.hasPermission(this)) {
            printerList.addView(infoLine("محتاجين صلاحية البلوتوث عشان نقدر نشوف الطابعات المربوطة."))
            setStatus("محتاجين صلاحية البلوتوث", false)
            return
        }
        val devices = ThermalPrinter.bondedPrinters(this)
        if (devices.isEmpty()) {
            printerList.addView(
                infoLine("مفيش طابعات مربوطة. اربط الطابعة من إعدادات البلوتوث الأول، وبعدين ارجع هنا.")
            )
            setStatus("مفيش طابعة مربوطة", false)
            return
        }
        if (selected == null || devices.none { it.address == selected?.address }) selected = devices.first()
        for (d in devices) printerList.addView(printerRow(d))
        setStatus("جاهزين للطباعة على ${selected?.name ?: selected?.address}", false)
    }

    private fun printerRow(d: BluetoothDevice): View {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(0, dp(12), 0, dp(12))
        val on = d.address == selected?.address
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        val name = TextView(this)
        name.text = d.name ?: "طابعة غير معروفة"
        name.setTextColor(ContextCompat.getColor(this, R.color.ink))
        name.textSize = 13.5f
        name.setTypeface(null, Typeface.BOLD)
        col.addView(name)
        val addr = TextView(this)
        addr.text = d.address
        addr.setTextColor(ContextCompat.getColor(this, R.color.ink3))
        addr.textSize = 11f
        addr.typeface = Typeface.MONOSPACE
        col.addView(addr)
        row.addView(col, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val mark = TextView(this)
        mark.text = if (on) "مختارة" else "اختار"
        mark.textSize = 11.5f
        mark.setTypeface(null, Typeface.BOLD)
        mark.setPadding(dp(12), dp(6), dp(12), dp(6))
        mark.setBackgroundResource(if (on) R.drawable.bg_chip_on else R.drawable.bg_chip)
        mark.setTextColor(ContextCompat.getColor(this, if (on) android.R.color.white else R.color.ink2))
        row.addView(mark)
        row.setOnClickListener {
            selected = d
            refreshPrinters()
        }
        return row
    }

    private fun changeCopies(delta: Int) {
        copies = (copies + delta).coerceIn(1, 50)
        copiesLabel.text = copies.toString()
    }

    private fun printNow() {
        val device = selected
        if (device == null) {
            setStatus("اختار طابعة الأول", true)
            return
        }
        if (!ThermalPrinter.isBluetoothOn(this)) {
            setStatus("البلوتوث مقفول. افتحه من الإعدادات", true)
            return
        }
        val code = LastCodes.peek()
        val style = CardStyles.current(this)
        val data = EscPos.card(code, pkg, network, style.currency, copies, logoBitmap(style.logo))
        printButton.isEnabled = false
        setStatus("جاري الإرسال للطابعة…", false)
        worker.execute {
            val result = ThermalPrinter.print(device, data)
            ui.post {
                printButton.isEnabled = true
                result.fold(
                    onSuccess = { setStatus("اتبعت $copies كارت للطابعة", false) },
                    onFailure = { setStatus("الطباعة فشلت: ${it.message ?: it.javaClass.simpleName}", true) }
                )
            }
        }
    }

    /** The café logo the owner picked in card design, ready for the printer. */
    private fun logoBitmap(base64: String): android.graphics.Bitmap? {
        if (base64.isBlank()) return null
        return try {
            val bytes = android.util.Base64.decode(base64, android.util.Base64.NO_WRAP)
            android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (e: Exception) {
            null
        }
    }

    private fun setStatus(text: String, error: Boolean) {
        status.text = text
        status.setTextColor(ContextCompat.getColor(this, if (error) R.color.danger else R.color.ink3))
    }

    private fun infoLine(text: String): TextView {
        val tv = TextView(this)
        tv.text = text
        tv.setTextColor(ContextCompat.getColor(this, R.color.ink3))
        tv.textSize = 12f
        tv.setPadding(0, dp(12), 0, dp(12))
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

    private fun stepButton(label: String, click: () -> Unit): TextView {
        val tv = TextView(this)
        tv.text = label
        tv.gravity = Gravity.CENTER
        tv.textSize = 16f
        tv.setTextColor(ContextCompat.getColor(this, R.color.ink))
        tv.setBackgroundResource(R.drawable.bg_chip)
        tv.layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
        tv.setOnClickListener { click() }
        return tv
    }

    private fun ghostButton(text: String, click: () -> Unit): TextView {
        val tv = TextView(this)
        tv.text = text
        tv.gravity = Gravity.CENTER
        tv.textSize = 12.5f
        tv.setTypeface(null, Typeface.BOLD)
        tv.setTextColor(ContextCompat.getColor(this, R.color.ink))
        tv.setBackgroundResource(R.drawable.bg_btn_ghost)
        tv.setPadding(dp(16), 0, dp(16), 0)
        tv.setOnClickListener { click() }
        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(40))
        lp.marginEnd = dp(8)
        tv.layoutParams = lp
        return tv
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
