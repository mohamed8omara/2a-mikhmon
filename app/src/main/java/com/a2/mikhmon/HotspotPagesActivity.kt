package com.a2.mikhmon

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.util.Base64
import android.view.Gravity
import android.view.View
import android.webkit.WebView
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.ContextCompat
import com.a2.mikhmon.data.HotspotPages
import com.a2.mikhmon.data.HotspotTheme
import com.a2.mikhmon.data.SecureStore
import com.a2.mikhmon.net.FtpUpload
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors

/** Edit the guest login page, see it, and put it on the router from the phone. */
class HotspotPagesActivity : AppCompatActivity() {

    private lateinit var theme: HotspotTheme
    private lateinit var web: WebView
    private val ui = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()

    private lateinit var etTitleAr: EditText
    private lateinit var etTitleEn: EditText
    private lateinit var etSubAr: EditText
    private lateinit var etSubEn: EditText
    private lateinit var etGoAr: EditText
    private lateinit var etGoEn: EditText
    private lateinit var etLogo: EditText
    private lateinit var etWhatsapp: EditText
    private lateinit var etLowMb: EditText
    private lateinit var swCode: SwitchCompat
    private lateinit var swUser: SwitchCompat
    private lateinit var swStatus: SwitchCompat
    private var accentRow: LinearLayout? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        theme = HotspotTheme.load(this)

        val scroll = ScrollView(this)
        scroll.setBackgroundColor(ContextCompat.getColor(this, R.color.paper))
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.layoutDirection = View.LAYOUT_DIRECTION_RTL
        root.setPadding(dp(18), dp(6), dp(18), dp(22))
        scroll.addView(root)
        setContentView(scroll)

        root.addView(header())

        // preview
        val previewCard = LinearLayout(this)
        previewCard.orientation = LinearLayout.VERTICAL
        previewCard.setBackgroundResource(R.drawable.bg_card)
        previewCard.setPadding(dp(8), dp(8), dp(8), dp(8))
        val plp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        plp.topMargin = dp(12)
        root.addView(previewCard, plp)
        web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.setBackgroundColor(ContextCompat.getColor(this, R.color.paper))
        previewCard.addView(web, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(380)))
        reloadPreview()

        root.addView(section("النصوص"))
        val textCard = card()
        etTitleAr = field(textCard, "العنوان · عربي", theme.titleAr)
        etTitleEn = field(textCard, "العنوان · إنجليزي", theme.titleEn)
        etSubAr = field(textCard, "الوصف · عربي", theme.subAr)
        etSubEn = field(textCard, "الوصف · إنجليزي", theme.subEn)
        etGoAr = field(textCard, "نص زر الدخول · عربي", theme.goAr)
        etGoEn = field(textCard, "نص زر الدخول · إنجليزي", theme.goEn)
        root.addView(textCard)

        root.addView(section("الشعار واللون"))
        val lookCard = card()
        etLogo = field(lookCard, "حروف الشعار (لو مفيش صورة)", theme.logo)
        val pick = TextView(this)
        pick.text = if (theme.logoImage.isBlank()) "اختار صورة الشعار من المعرض" else "الشعار: صورة مختارة · اضغط للتغيير"
        pick.setTextColor(ContextCompat.getColor(this, R.color.ink2))
        pick.textSize = 12.5f
        pick.setPadding(0, dp(10), 0, dp(4))
        pick.setOnClickListener { pickImage() }
        lookCard.addView(pick)

        val accents = LinearLayout(this)
        accents.orientation = LinearLayout.HORIZONTAL
        accents.layoutDirection = View.LAYOUT_DIRECTION_LTR
        accents.setPadding(0, dp(10), 0, dp(2))
        lookCard.addView(accents)
        accentRow = accents
        for ((accent, dark, name) in HotspotTheme.accents) {
            val chip = LinearLayout(this)
            chip.orientation = LinearLayout.VERTICAL
            chip.gravity = Gravity.CENTER
            val dot = View(this)
            val gd = android.graphics.drawable.GradientDrawable()
            gd.shape = android.graphics.drawable.GradientDrawable.OVAL
            gd.setColor(Color.parseColor(accent))
            dot.background = gd
            chip.addView(dot, LinearLayout.LayoutParams(dp(34), dp(34)))
            val lab = TextView(this)
            lab.text = name
            lab.textSize = 10.5f
            lab.gravity = Gravity.CENTER
            lab.setTextColor(ContextCompat.getColor(this, R.color.ink3))
            chip.addView(lab)
            val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            lp.topMargin = dp(4)
            chip.setOnClickListener {
                theme = theme.copy(accent = accent, accentDark = dark)
                save()
                reloadPreview()
            }
            accents.addView(chip, lp)
        }
        root.addView(lookCard)

        root.addView(section("تجديد الباقة من صفحة الزبون"))
        val renewCard = card()
        etWhatsapp = field(renewCard, "رقم واتساب الكافيه (بصيغة دولية، مثال 201001234567)", theme.whatsapp)
        etLowMb = field(renewCard, "نبّه الزبون لما فاضل (ميجا)", theme.lowMb.toString())
        val renewNote = TextView(this)
        renewNote.text = "الزبون بيدوس «جدد باقتك» فيتفتح واتساب برسالة فيها كود الكارت والمتبقي. سيب الرقم فاضي لو مش عايز الزرار يظهر."
        renewNote.setTextColor(ContextCompat.getColor(this, R.color.ink3))
        renewNote.textSize = 10.5f
        renewNote.setLineSpacing(dp(2).toFloat(), 1f)
        renewNote.setPadding(0, dp(8), 0, dp(2))
        renewCard.addView(renewNote)
        root.addView(renewCard)

        root.addView(section("الحقول اللي تظهر للمشترك"))
        val fieldsCard = card()
        swCode = toggle(fieldsCard, "كود الكارت", theme.showCode)
        swUser = toggle(fieldsCard, "اسم مستخدم وكلمة سر", theme.showUser)
        swStatus = toggle(fieldsCard, "رابط «المتبقي من باقتي»", theme.showStatus)
        root.addView(fieldsCard)

        val actions = LinearLayout(this)
        actions.orientation = LinearLayout.VERTICAL
        val alp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        alp.topMargin = dp(14)
        root.addView(actions, alp)
        actions.addView(primary("ارفع الصفحات على الراوتر") { upload() }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(50)))
        actions.addView(ghost("معاينة", { reloadPreview() }), topMargin(8))
        actions.addView(ghost("انسخ كود الصفحة", { copyHtml() }), topMargin(8))

        val note = TextView(this)
        note.text = "الرفع بيستخدم FTP على بورت ٢١ بنفس يوزر وباسورد الراوتر، لأن API ميكروتك ما بيقدرش يكتب ملفات. الملفات بتروح لمجلد hotspot، ولو الراوتر عنده flash بتروح flash/hotspot. بعد الرفع لازم تتأكد من الصفحة من تليفون مشترك."
        note.setTextColor(ContextCompat.getColor(this, R.color.ink3))
        note.textSize = 11f
        note.setLineSpacing(dp(2).toFloat(), 1f)
        val nlp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        nlp.topMargin = dp(12)
        root.addView(note, nlp)
    }

    private fun header(): View {
        val head = LinearLayout(this)
        head.orientation = LinearLayout.HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        val back = FrameLayout(this)
        back.setBackgroundResource(R.drawable.bg_iconbtn)
        back.isClickable = true
        val icon = ImageView(this)
        icon.setImageResource(R.drawable.ic_arrow_l)
        icon.setColorFilter(ContextCompat.getColor(this, R.color.ink2))
        back.addView(icon, FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
        back.setOnClickListener { finish() }
        head.addView(back, LinearLayout.LayoutParams(dp(40), dp(40)))
        val titles = LinearLayout(this)
        titles.orientation = LinearLayout.VERTICAL
        val t1 = TextView(this)
        t1.text = "صفحة الدخول"
        t1.setTextColor(ContextCompat.getColor(this, R.color.ink))
        t1.textSize = 16f
        t1.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD))
        val t2 = TextView(this)
        t2.text = "عدّل النصوص والشعار واللون وشوفها قبل الرفع"
        t2.setTextColor(ContextCompat.getColor(this, R.color.ink3))
        t2.textSize = 12f
        titles.addView(t1)
        titles.addView(t2)
        val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        lp.marginStart = dp(12)
        head.addView(titles, lp)
        return head
    }

    private fun section(title: String): TextView {
        val tv = TextView(this)
        tv.text = title
        tv.setTextColor(ContextCompat.getColor(this, R.color.ink2))
        tv.textSize = 12.5f
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD))
        tv.setPadding(0, dp(16), 0, 0)
        return tv
    }

    private fun card(): LinearLayout {
        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        c.setBackgroundResource(R.drawable.bg_card)
        c.setPadding(dp(14), dp(6), dp(14), dp(10))
        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        lp.topMargin = dp(8)
        c.layoutParams = lp
        return c
    }

    private fun field(parent: LinearLayout, label: String, value: String): EditText {
        val lab = TextView(this)
        lab.text = label
        lab.setTextColor(ContextCompat.getColor(this, R.color.ink3))
        lab.textSize = 11f
        lab.setPadding(0, dp(8), 0, dp(4))
        parent.addView(lab)
        val et = EditText(this)
        et.setText(value)
        et.textSize = 13.5f
        et.maxLines = 2
        et.setBackgroundResource(R.drawable.bg_control)
        et.setPadding(dp(10), dp(6), dp(10), dp(6))
        et.setTextColor(ContextCompat.getColor(this, R.color.ink))
        et.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                collect()
            }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        parent.addView(et, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        return et
    }

    private fun toggle(parent: LinearLayout, label: String, on: Boolean): SwitchCompat {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(0, dp(6), 0, dp(6))
        val tv = TextView(this)
        tv.text = label
        tv.setTextColor(ContextCompat.getColor(this, R.color.ink))
        tv.textSize = 13.5f
        row.addView(tv, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val sw = SwitchCompat(this)
        sw.isChecked = on
        sw.setOnCheckedChangeListener { _, _ ->
            collect()
            reloadPreview()
        }
        row.addView(sw)
        parent.addView(row)
        return sw
    }

    private fun primary(label: String, action: () -> Unit): TextView {
        val tv = TextView(this)
        tv.text = label
        tv.gravity = Gravity.CENTER
        tv.setTextColor(Color.WHITE)
        tv.textSize = 14f
        tv.setTypeface(null, Typeface.BOLD)
        tv.setBackgroundResource(R.drawable.bg_btn_primary)
        tv.setOnClickListener { action() }
        return tv
    }

    private fun ghost(label: String, action: () -> Unit): TextView {
        val tv = TextView(this)
        tv.text = label
        tv.gravity = Gravity.CENTER
        tv.setTextColor(ContextCompat.getColor(this, R.color.ink))
        tv.textSize = 13.5f
        tv.setTypeface(null, Typeface.BOLD)
        tv.setBackgroundResource(R.drawable.bg_control)
        tv.setOnClickListener { action() }
        return tv
    }

    private fun topMargin(v: Int): LinearLayout.LayoutParams {
        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(46))
        lp.topMargin = dp(v)
        return lp
    }

    private fun collect() {
        if (!this::etTitleAr.isInitialized) return
        theme = theme.copy(
            titleAr = etTitleAr.text.toString(),
            titleEn = etTitleEn.text.toString(),
            subAr = etSubAr.text.toString(),
            subEn = etSubEn.text.toString(),
            goAr = etGoAr.text.toString(),
            goEn = etGoEn.text.toString(),
            logo = etLogo.text.toString(),
            showCode = swCode.isChecked,
            showUser = swUser.isChecked,
            showStatus = swStatus.isChecked,
            whatsapp = etWhatsapp.text.toString().trim(),
            lowMb = etLowMb.text.toString().toIntOrNull() ?: 100
        )
        save()
    }

    private fun save() {
        HotspotTheme.save(this, theme)
    }

    private fun reloadPreview() {
        val html = HotspotPages.login(this, theme)
        web.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
    }

    private fun copyHtml() {
        val cm = getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        cm.setPrimaryClip(android.content.ClipData.newPlainText("login.html", HotspotPages.login(this, theme)))
        Toast.makeText(this, "اتنسخ كود login.html", Toast.LENGTH_SHORT).show()
    }

    private fun pickImage() {
        val i = Intent(Intent.ACTION_GET_CONTENT)
        i.type = "image/*"
        @Suppress("DEPRECATION")
        startActivityForResult(i, 4711)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != 4711 || resultCode != RESULT_OK) return
        val uri: Uri = data?.data ?: return
        try {
            val src = android.graphics.BitmapFactory.decodeStream(contentResolver.openInputStream(uri))
            val side = 96
            val scaled = android.graphics.Bitmap.createScaledBitmap(src, side, side * src.height / src.width, true)
            val bos = ByteArrayOutputStream()
            scaled.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, bos)
            val b64 = Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP)
            theme = theme.copy(logoImage = "data:image/png;base64,$b64")
            save()
            reloadPreview()
            Toast.makeText(this, "اتحفظ الشعار", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "مش عارف أقرا الصورة دي", Toast.LENGTH_SHORT).show()
        }
    }

    private fun upload() {
        collect()
        val p = SecureStore.prefs(this)
        val host = p.getString("host", "") ?: ""
        val user = p.getString("user", "") ?: ""
        val pass = SecureStore.getSecret(this, "pass") ?: ""
        if (host.isBlank() || host == "demo" || user.isBlank()) {
            Toast.makeText(this, "اربط الراوتر الأول من شاشة الاتصال", Toast.LENGTH_LONG).show()
            return
        }
        val pages = HotspotPages.all(this, theme)
        val kb = pages.sumOf { it.second.toByteArray(Charsets.UTF_8).size } / 1024
        Toast.makeText(this, "بيرفع ${pages.size} ملفات (${kb} كيلو) على $host", Toast.LENGTH_SHORT).show()
        worker.execute {
            var error: String? = null
            var dir = "hotspot"
            val ftp = FtpUpload(host, user, pass)
            try {
                ftp.connect()
                for ((name, body) in pages) {
                    try {
                        ftp.put("$dir/$name", body.toByteArray(Charsets.UTF_8))
                    } catch (e: Exception) {
                        // a router with a flash folder keeps its hotspot pages there
                        if (dir == "hotspot") {
                            dir = "flash/hotspot"
                            ftp.put("$dir/$name", body.toByteArray(Charsets.UTF_8))
                        } else {
                            throw e
                        }
                    }
                }
            } catch (e: Exception) {
                error = e.message ?: e.toString()
            } finally {
                ftp.close()
            }
            val where = dir
            ui.post {
                if (error == null) {
                    Toast.makeText(this, "اترفعت الصفحات في $where", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(this, "الرفع وقف: $error", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
