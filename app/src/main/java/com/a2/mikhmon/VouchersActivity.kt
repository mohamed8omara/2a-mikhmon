package com.a2.mikhmon

import android.content.Context
import android.graphics.Canvas
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.a2.mikhmon.data.CardStyles
import com.a2.mikhmon.data.CodeGen
import com.a2.mikhmon.data.Packages
import com.a2.mikhmon.data.Pkg
import com.a2.mikhmon.data.SecureStore
import com.a2.mikhmon.ui.SheetPreview
import com.a2.mikhmon.ui.VoucherSheet
import java.io.FileOutputStream

class VouchersActivity : AppCompatActivity() {

    private lateinit var pkg: Pkg
    private var pages = 1
    private var perPage = 8
    private var codes: List<String> = emptyList()
    private lateinit var preview: SheetPreview
    private lateinit var tvInfo: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_vouchers)
        Packages.init(this)
        pkg = Packages.all().last()

        preview = findViewById(R.id.preview)
        tvInfo = findViewById(R.id.tv_info)

        findViewById<FrameLayout>(R.id.btn_back).setOnClickListener { finish() }
        perPage = SecureStore.prefs(this).getInt("per_page", 8)
        findViewById<View>(R.id.per8).setOnClickListener { setPerPage(8) }
        findViewById<View>(R.id.per30).setOnClickListener { setPerPage(30) }
        findViewById<View>(R.id.per24).setOnClickListener { setPerPage(24) }
        findViewById<View>(R.id.per45).setOnClickListener { setPerPage(45) }
        findViewById<View>(R.id.pages1).setOnClickListener { setPages(1) }
        findViewById<View>(R.id.pages2).setOnClickListener { setPages(2) }
        findViewById<View>(R.id.pages3).setOnClickListener { setPages(3) }
        findViewById<View>(R.id.btn_thermal).setOnClickListener {
            startActivity(android.content.Intent(this, ThermalPrintActivity::class.java))
        }
        findViewById<View>(R.id.btn_design).setOnClickListener {
            startActivity(android.content.Intent(this, CardDesignActivity::class.java))
        }
        findViewById<View>(R.id.btn_regen).setOnClickListener { regenerate() }
        findViewById<View>(R.id.btn_print).setOnClickListener { print() }

        select(pkg)
        setPerPage(perPage)
        setPages(1)
    }

    private fun setPerPage(value: Int) {
        perPage = value
        SecureStore.prefs(this).edit().putInt("per_page", value).apply()
        for ((id, v) in listOf(R.id.per8 to 8, R.id.per30 to 30, R.id.per24 to 24, R.id.per45 to 45)) {
            val tv = findViewById<TextView>(id)
            tv.setBackgroundResource(if (v == value) R.drawable.bg_seg_on else android.R.color.transparent)
            tv.setTextColor(ContextCompat.getColor(this, if (v == value) R.color.ink else R.color.ink2))
        }
        regenerate()
    }

    private fun select(p: Pkg) {
        pkg = p
        PackageChips.render(this, findViewById(R.id.pkg_row), Packages.all(), p.id, 12) { select(it) }
        regenerate()
    }

    private fun setPages(value: Int) {
        pages = value
        for ((id, v) in listOf(R.id.pages1 to 1, R.id.pages2 to 2, R.id.pages3 to 3)) {
            val tv = findViewById<TextView>(id)
            tv.setBackgroundResource(if (v == value) R.drawable.bg_seg_on else android.R.color.transparent)
            tv.setTextColor(ContextCompat.getColor(this, if (v == value) R.color.ink else R.color.ink2))
        }
        regenerate()
    }

    private fun regenerate() {
        val prefix = SecureStore.prefs(this).getString("code_prefix", "").orEmpty()
        codes = CodeGen.batch(prefix, 8, perPage * pages)
        preview.pkg = pkg
        preview.style = CardStyles.current(this)
        preview.network = SecureStore.prefs(this).getString("network_name", "شبكة 2A") ?: "شبكة 2A"
        preview.codes = codes
        preview.perPage = perPage
        tvInfo.text = "${codes.size} كارت · ${codes.size * pkg.price} ج.م · ${pkg.label}"
    }

    private fun print() {
        val service = getSystemService(Context.PRINT_SERVICE) as PrintManager
        val jobName = "2A vouchers"
        val sheet = VoucherSheet(this)
        val currentCodes = codes
        val currentPkg = pkg
        val network = preview.network

        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(jobName)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(pages)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pagesToWrite: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                val doc = PdfDocument()
                for (p in 0 until pages) {
                    val pageInfo = PdfDocument.PageInfo.Builder(595, 842, p + 1).create()
                    val page = doc.startPage(pageInfo)
                    val chunk = currentCodes.drop(p * perPage).take(perPage)
                    sheet.render(page.canvas, 595f, 842f, chunk, currentPkg, network, CardStyles.current(this@VouchersActivity), perPage)
                    doc.finishPage(page)
                }
                try {
                    FileOutputStream(destination.fileDescriptor).use { doc.writeTo(it) }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                } finally {
                    doc.close()
                }
            }
        }

        val attrs = PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .build()
        service.print(jobName, adapter, attrs)
    }
}
