package com.a2.mikhmon

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Base64
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.a2.mikhmon.data.CardStyle
import com.a2.mikhmon.data.CardPresets
import com.a2.mikhmon.data.CardStyles
import com.a2.mikhmon.data.Packages
import com.a2.mikhmon.ui.CardPreview
import java.io.ByteArrayOutputStream

class CardDesignActivity : AppCompatActivity() {

    private lateinit var style: CardStyle
    private lateinit var preview: CardPreview
    private lateinit var content: LinearLayout
    private val refreshers = ArrayList<() -> Unit>()

    private val pickLogo = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { loadLogo(it) }
    }

    private val exportDoc = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) writeDoc(uri, CardStyles.export(style))
    }

    private val importDoc = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) readDoc(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_card_design)
        Packages.init(this)
        CardStyles.ensurePresets(this)
        style = CardStyles.current(this)

        content = findViewById(R.id.content)
        findViewById<FrameLayout>(R.id.btn_back).setOnClickListener { finish() }
        build()
    }

    private fun build() {
        refreshers.clear()
        content.removeAllViews()

        val holder = LinearLayout(this)
        holder.orientation = LinearLayout.VERTICAL
        holder.setBackgroundResource(R.drawable.bg_card)
        holder.setPadding(dp(8), dp(8), dp(8), dp(8))
        preview = CardPreview(this, null)
        preview.pkg = Packages.all().lastOrNull() ?: preview.pkg
        preview.style = style
        holder.addView(preview)
        content.addView(holder)

        val note = TextView(this)
        note.text = "المعاينة بنفس محرك الطباعة، اللي تشوفه هو اللي يطبع."
        note.setTextColor(ContextCompat.getColor(this, R.color.ink3))
        note.textSize = 11.5f
        note.setPadding(0, dp(8), 0, 0)
        content.addView(note)

        // ---- ready designs
        content.addView(sectionLabel("قوالب جاهزة"))
        val presetCard = card()
        val presetRow = LinearLayout(this)
        presetRow.orientation = LinearLayout.HORIZONTAL
        for (preset in CardPresets.all()) {
            val tv = TextView(this)
            tv.text = preset.name
            tv.textSize = 11.5f
            tv.gravity = Gravity.CENTER
            tv.setTypeface(null, Typeface.BOLD)
            tv.setPadding(dp(12), dp(9), dp(12), dp(9))
            tv.setBackgroundResource(R.drawable.bg_chip)
            tv.setTextColor(ContextCompat.getColor(this, R.color.ink2))
            tv.setOnClickListener {
                apply(preset.style, rebuild = true)
                Toast.makeText(this, "تم تطبيق ${preset.name}", Toast.LENGTH_SHORT).show()
            }
            val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            lp.marginEnd = dp(5)
            presetRow.addView(tv, lp)
        }
        // six presets no longer fit on one screen width: scroll them sideways
        val presetScroll = android.widget.HorizontalScrollView(this)
        presetScroll.isHorizontalScrollBarEnabled = false
        presetScroll.addView(presetRow)
        presetCard.addView(presetScroll)
        content.addView(presetCard)

        // ---- the small shop ticket: a full editor, the shop sets it up as it likes
        content.addView(sectionLabel("كارت المكان الصغير (زي كارت الشبكة المطبوع)"))
        val tkData = card()
        tkData.addView(subLabel("اللي يطبع على الكارت"))
        tkData.addView(textField("اسم المكان", style.cafeAr) { apply(style.copy(layout = "ticket", cafeAr = it)) })
        tkData.addView(textField("لافتة رقم الكارت", style.ticketDataLabel) { apply(style.copy(layout = "ticket", ticketDataLabel = it)) })
        tkData.addView(textField("السعر (فاضي = سعر الباقة)", style.ticketPrice) { apply(style.copy(layout = "ticket", ticketPrice = it)) })
        tkData.addView(textField("الباقة بالميجا (فاضي = من الباقة)", style.ticketData) { apply(style.copy(layout = "ticket", ticketData = it)) })
        tkData.addView(textField("سطر التركيب والاستفسار", style.supportLine) { apply(style.copy(layout = "ticket", supportLine = it)) })
        tkData.addView(textField("رقم الاستفسار", style.supportPhone) { apply(style.copy(layout = "ticket", supportPhone = it)) })
        tkData.addView(textField("سطر إضافي (فاضي = مخفي)", style.extraLine) { apply(style.copy(layout = "ticket", extraLine = it)) })
        content.addView(tkData)

        val tkWords = card()
        tkWords.addView(subLabel("لافتات ووحدات"))
        tkWords.addView(textField("لافتة السعر", style.ticketPriceLabel) { apply(style.copy(layout = "ticket", ticketPriceLabel = it)) })
        tkWords.addView(textField("وحدة السعر", style.ticketPriceUnit) { apply(style.copy(layout = "ticket", ticketPriceUnit = it)) })
        tkWords.addView(textField("وحدة الباقة", style.ticketDataUnit) { apply(style.copy(layout = "ticket", ticketDataUnit = it)) })
        content.addView(tkWords)

        val tkLook = card()
        tkLook.addView(subLabel("الخط"))
        tkLook.addView(segmented(
            listOf("sans" to "عادي", "mono" to "أرقام عريضة"),
            { style.ticketFont },
            { apply(style.copy(layout = "ticket", ticketFont = it)) }
        ))
        tkLook.addView(subLabel("حجم اسم المكان"))
        tkLook.addView(segmented(
            listOf("0.8" to "صغير", "1.0" to "عادي", "1.3" to "كبير"),
            { if (style.nameScale >= 1.2f) "1.3" else if (style.nameScale <= 0.9f) "0.8" else "1.0" },
            { apply(style.copy(layout = "ticket", nameScale = it.toFloat())) }
        ))
        tkLook.addView(subLabel("حجم رقم الكارت"))
        tkLook.addView(segmented(
            listOf("0.8" to "صغير", "1.0" to "عادي", "1.3" to "كبير"),
            { if (style.codeScale >= 1.15f) "1.3" else if (style.codeScale <= 0.9f) "0.8" else "1.0" },
            { apply(style.copy(layout = "ticket", codeScale = it.toFloat())) }
        ))
        tkLook.addView(subLabel("المسافات الداخلية"))
        tkLook.addView(segmented(
            listOf("0.75" to "ضيقة", "1.0" to "عادية", "1.3" to "واسعة"),
            { if (style.padScale >= 1.2f) "1.3" else if (style.padScale <= 0.85f) "0.75" else "1.0" },
            { apply(style.copy(layout = "ticket", padScale = it.toFloat())) }
        ))
        tkLook.addView(subLabel("سُمك الإطار"))
        tkLook.addView(segmented(
            listOf("0" to "بدون", "0.6" to "رفيع", "1.0" to "عادي", "2.0" to "سميك"),
            { if (style.borderWidth <= 0.01f) "0" else if (style.borderWidth <= 0.8f) "0.6" else if (style.borderWidth >= 1.6f) "2.0" else "1.0" },
            { apply(style.copy(layout = "ticket", borderWidth = it.toFloat())) }
        ))
        tkLook.addView(subLabel("لون الإطار"))
        tkLook.addView(swatches(
            listOf(0xFF101720L, 0xFFF0482BL, 0xFF1F8A5BL, 0xFFC8912AL, 0xFF7E8A96L),
            { style.borderColor },
            { apply(style.copy(layout = "ticket", borderColor = it)) }
        ))
        tkLook.addView(subLabel("خلفية الكارت"))
        tkLook.addView(swatches(
            listOf(0xFFFFFFFFL, 0xFFF4F1EBL, 0xFFF7F3E3L, 0xFF101720L),
            { style.bg },
            { picked ->
                val nextInk = if (picked == 0xFF101720.toInt()) Color.WHITE else style.ink
                apply(style.copy(layout = "ticket", bg = picked, ink = nextInk))
            }
        ))
        tkLook.addView(subLabel("لون النص"))
        tkLook.addView(swatches(
            listOf(0xFF101720L, 0xFFF0482BL, 0xFF1F8A5BL, 0xFF2A6FDBL, 0xFFFFFFFFL),
            { style.ink },
            { apply(style.copy(layout = "ticket", ink = it)) }
        ))
        content.addView(tkLook)

        val tkOrder = card()
        tkOrder.addView(subLabel("ترتيب العناصر تحت الاسم"))
        tkOrder.addView(segmented(
            listOf(
                "code,support,extra" to "رقم · دعم",
                "support,code,extra" to "دعم · رقم",
                "code,extra,support" to "رقم · إضافي · دعم"
            ),
            { style.order },
            { apply(style.copy(layout = "ticket", order = it)) }
        ))
        tkOrder.addView(subLabel("السعر"))
        tkOrder.addView(segmented(
            listOf("left" to "شمال", "right" to "يمين"),
            { style.priceSide },
            { apply(style.copy(layout = "ticket", priceSide = it)) }
        ))
        tkOrder.addView(subLabel("الباقة"))
        tkOrder.addView(segmented(
            listOf("right" to "يمين", "left" to "شمال"),
            { style.dataSide },
            { apply(style.copy(layout = "ticket", dataSide = it)) }
        ))
        tkOrder.addView(subLabel("مكان اللوجو / الكوباية"))
        tkOrder.addView(segmented(
            listOf("right" to "يمين", "left" to "شمال", "top" to "فوق", "none" to "مخفي"),
            { style.logoPos },
            { apply(style.copy(layout = "ticket", logoPos = it)) }
        ))
        tkOrder.addView(toggleRow("اسم المكان", { style.showName }) { apply(style.copy(layout = "ticket", showName = it)) })
        tkOrder.addView(toggleRow("رقم الكارت", { style.showCode }) { apply(style.copy(layout = "ticket", showCode = it)) })
        tkOrder.addView(toggleRow("السعر", { style.showPrice }) { apply(style.copy(layout = "ticket", showPrice = it)) })
        tkOrder.addView(toggleRow("الباقة", { style.showPackage }) { apply(style.copy(layout = "ticket", showPackage = it)) })
        tkOrder.addView(toggleRow("سطر الدعم والرقم", { style.showSupport }) { apply(style.copy(layout = "ticket", showSupport = it)) })
        tkOrder.addView(toggleRow("السطر الإضافي", { style.showExtra }) { apply(style.copy(layout = "ticket", showExtra = it)) })
        content.addView(tkOrder)

        val sizeNote = TextView(this)
        sizeNote.text = "مقاس الكارت 6.5 × 2.7 سم · 30 كارت في ورقة A4 · المعاينة فوق بنفس مقاس الطباعة"
        sizeNote.setTextColor(ContextCompat.getColor(this, R.color.ink3))
        sizeNote.textSize = 11.5f
        sizeNote.setPadding(0, dp(10), 0, dp(2))
        content.addView(sizeNote)

        // ---- cafe ticket
        content.addView(sectionLabel("قالب الكافيه"))
        val cafeCard = card()
        cafeCard.addView(textField("اسم الكافيه بالعربي", style.cafeAr) { apply(style.copy(layout = "cafe", cafeAr = it)) })
        cafeCard.addView(textField("الاسم الإنجليزي (سكريبت)", style.cafeEn) { apply(style.copy(layout = "cafe", cafeEn = it)) })
        cafeCard.addView(subLabel("لون الشريط"))
        cafeCard.addView(swatches(
            listOf(0xFFF2C230, 0xFFD22B3F, 0xFF101720, 0xFF1F8A5B, 0xFF2A6FDB),
            { style.stripColor },
            { apply(style.copy(layout = "cafe", stripColor = it)) }
        ))
        cafeCard.addView(toggleRow("سطر أيقونات السوشيال", { style.showSocial }) { apply(style.copy(showSocial = it)) })
        cafeCard.addView(toggleRow("سطر السعر الصغير", { style.showPrice }) { apply(style.copy(showPrice = it)) })
        val socialState = TextView(this)
        socialState.setTextColor(ContextCompat.getColor(this, R.color.ink3))
        socialState.textSize = 11.5f
        socialState.setPadding(0, dp(4), 0, 0)
        socialState.text = "الأيقونات: فيسبوك · واتساب · يوتيوب · انستجرام · تيك توك"
        cafeCard.addView(socialState)
        content.addView(cafeCard)

        // ---- logo
        content.addView(sectionLabel("الشعار"))
        val logoCard = card()
        val logoRow = LinearLayout(this)
        logoRow.orientation = LinearLayout.HORIZONTAL
        logoRow.gravity = Gravity.CENTER_VERTICAL
        logoRow.addView(ghostButton("اختيار صورة") { pickLogo.launch("image/*") })
        val remove = ghostButton("إزالة") { apply(style.copy(logo = "")) }
        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(40))
        lp.marginStart = dp(8)
        logoRow.addView(remove, lp)
        logoCard.addView(logoRow)
        val logoState = TextView(this)
        logoState.setTextColor(ContextCompat.getColor(this, R.color.ink3))
        logoState.textSize = 11.5f
        logoState.setPadding(0, dp(6), 0, 0)
        logoCard.addView(logoState)
        refreshers.add { logoState.text = if (style.logo.isBlank()) "مفيش شعار، بنستخدم الشارة النصية" else "الشعار متسجل في التصميم" }
        logoCard.addView(textField("نص الشارة (بدل الشعار)", style.brand) { apply(style.copy(brand = it)) })
        content.addView(logoCard)

        // ---- colours
        content.addView(sectionLabel("الألوان"))
        val colorCard = card()
        colorCard.addView(subLabel("لون السعر والتأكيد"))
        colorCard.addView(swatches(
            listOf(0xFFF0482B, 0xFF101720, 0xFF1F8A5B, 0xFF2A6FDB, 0xFFC8912A),
            { style.accent },
            { apply(style.copy(accent = it)) }
        ))
        colorCard.addView(subLabel("خلفية الكارت"))
        colorCard.addView(swatches(
            listOf(0xFFFFFFFF, 0xFFF4F1EB, 0xFF101720),
            { style.bg },
            { picked ->
                val dark = picked == 0xFF101720.toInt()
                val nextInk = when {
                    dark -> Color.WHITE
                    style.ink == Color.WHITE -> 0xFF101720.toInt()
                    else -> style.ink
                }
                apply(style.copy(bg = picked, ink = nextInk))
            }
        ))
        content.addView(colorCard)

        // ---- code
        content.addView(sectionLabel("الكود"))
        val codeCard = card()
        codeCard.addView(subLabel("حجم الكود"))
        codeCard.addView(segmented(
            listOf("0.8" to "صغير", "1.0" to "عادي", "1.3" to "كبير"),
            { if (style.codeScale >= 1.15f) "1.3" else if (style.codeScale <= 0.9f) "0.8" else "1.0" },
            { apply(style.copy(codeScale = it.toFloat())) }
        ))
        codeCard.addView(subLabel("مكان الـ QR"))
        codeCard.addView(segmented(
            listOf("left" to "شمال", "right" to "يمين", "bottom" to "تحت", "hidden" to "مخفي"),
            { style.qr },
            { apply(style.copy(qr = it)) }
        ))
        content.addView(codeCard)

        // ---- texts
        content.addView(sectionLabel("النصوص"))
        val textCard = card()
        textCard.addView(textField("اسم الشبكة (فاضي = اسم الشبكة الحقيقي)", style.networkText) { apply(style.copy(networkText = it)) })
        textCard.addView(textField("سطر التلميح", style.hintText) { apply(style.copy(hintText = it)) })
        textCard.addView(textField("العملة", style.currency) { apply(style.copy(currency = it)) })
        content.addView(textCard)

        // ---- elements
        content.addView(sectionLabel("العناصر اللي تظهر"))
        val toggleCard = card()
        toggleCard.addView(toggleRow("الباقة", { style.showPackage }) { apply(style.copy(showPackage = it)) })
        toggleCard.addView(toggleRow("السعر", { style.showPrice }) { apply(style.copy(showPrice = it)) })
        toggleCard.addView(toggleRow("اسم الشبكة", { style.showNetwork }) { apply(style.copy(showNetwork = it)) })
        toggleCard.addView(toggleRow("سطر التلميح", { style.showHint }) { apply(style.copy(showHint = it)) })
        toggleCard.addView(toggleRow("رقم تسلسلي", { style.showSerial }) { apply(style.copy(showSerial = it)) })
        toggleCard.addView(toggleRow("إطار متقطع", { style.dashedBorder }) { apply(style.copy(dashedBorder = it)) })
        content.addView(toggleCard)

        // ---- templates
        content.addView(sectionLabel("القوالب"))
        val tplCard = card()
        val saveRow = LinearLayout(this)
        saveRow.orientation = LinearLayout.HORIZONTAL
        saveRow.addView(primarySmall("حفظ كقالب") { askTemplateName() })
        val exportBtn = ghostButton("تصدير") { exportDoc.launch("card-style-2a.json") }
        val importBtn = ghostButton("استيراد") { importDoc.launch(arrayOf("application/json", "text/plain", "*/*")) }
        val lp1 = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(40))
        lp1.marginStart = dp(8)
        saveRow.addView(exportBtn, lp1)
        val lp2 = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(40))
        lp2.marginStart = dp(8)
        saveRow.addView(importBtn, lp2)
        tplCard.addView(saveRow)
        val tplList = LinearLayout(this)
        tplList.orientation = LinearLayout.VERTICAL
        tplList.setPadding(0, dp(4), 0, 0)
        tplCard.addView(tplList)
        refreshers.add { renderTemplates(tplList) }
        content.addView(tplCard)

        val reset = TextView(this)
        reset.text = "رجّع التصميم الافتراضي"
        reset.setTextColor(ContextCompat.getColor(this, R.color.danger))
        reset.textSize = 13f
        reset.gravity = Gravity.CENTER
        reset.setPadding(0, dp(20), 0, dp(8))
        reset.setOnClickListener {
            CardStyles.reset(this)
            apply(CardStyle(), rebuild = true)
        }
        content.addView(reset)

        refreshAll()
    }

    private fun refreshAll() {
        preview.style = style
        refreshers.forEach { it() }
    }

    private fun apply(next: CardStyle, rebuild: Boolean = false) {
        style = next
        CardStyles.save(this, style)
        // A template can set the code alphabet (the cafe card wants digits only).
        if (next.codeCharset.isNotBlank()) {
            com.a2.mikhmon.data.SecureStore.prefs(this).edit().putString("code_charset", next.codeCharset).apply()
        }
        // A preset, a saved template or an import replaces every field, so the whole
        // editor is rebuilt; typing only redraws the preview.
        if (rebuild) build() else refreshAll()
    }

    private fun renderTemplates(box: LinearLayout) {
        box.removeAllViews()
        val list = CardStyles.templates(this)
        if (list.isEmpty()) {
            val empty = TextView(this)
            empty.text = "مفيش قوالب محفوظة"
            empty.setTextColor(ContextCompat.getColor(this, R.color.ink3))
            empty.textSize = 11.5f
            empty.setPadding(0, dp(8), 0, dp(8))
            box.addView(empty)
            return
        }
        for (t in list) {
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL
            row.setPadding(0, dp(10), 0, dp(10))
            val name = TextView(this)
            name.text = t.name
            name.setTextColor(ContextCompat.getColor(this, R.color.ink))
            name.textSize = 13.5f
            row.addView(name, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            val load = TextView(this)
            load.text = "تطبيق"
            load.setTextColor(ContextCompat.getColor(this, R.color.signal))
            load.textSize = 12f
            load.setTypeface(null, Typeface.BOLD)
            load.setPadding(dp(10), dp(4), 0, dp(4))
            load.setOnClickListener {
                apply(t.style, rebuild = true)
                Toast.makeText(this, "تم تطبيق ${t.name}", Toast.LENGTH_SHORT).show()
            }
            row.addView(load)
            val del = TextView(this)
            del.text = "حذف"
            del.setTextColor(ContextCompat.getColor(this, R.color.ink3))
            del.textSize = 12f
            del.setPadding(dp(12), dp(4), 0, dp(4))
            del.setOnClickListener {
                CardStyles.deleteTemplate(this, t.name)
                renderTemplates(box)
            }
            row.addView(del)
            box.addView(row)
        }
    }

    private fun askTemplateName() {
        val input = EditText(this)
        input.hint = "اسم القالب"
        input.setText(if (style.brand.isNotBlank()) style.brand else "قالبي")
        val pad = dp(16)
        val wrap = FrameLayout(this)
        wrap.setPadding(pad, dp(8), pad, 0)
        wrap.addView(input)
        AlertDialog.Builder(this)
            .setTitle("حفظ القالب")
            .setView(wrap)
            .setPositiveButton(R.string.save) { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotEmpty()) {
                    CardStyles.upsertTemplate(this, name, style)
                    refreshAll()
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun loadLogo(uri: Uri) {
        try {
            val input = contentResolver.openInputStream(uri) ?: return
            val raw = BitmapFactory.decodeStream(input)
            input.close()
            if (raw == null) {
                Toast.makeText(this, "الصورة مش مقروءة", Toast.LENGTH_SHORT).show()
                return
            }
            val max = 240
            val scale = minOf(1f, max.toFloat() / maxOf(raw.width, raw.height))
            val scaled = if (scale < 1f) Bitmap.createScaledBitmap(raw, (raw.width * scale).toInt(), (raw.height * scale).toInt(), true) else raw
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.PNG, 100, out)
            val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            apply(style.copy(logo = b64))
        } catch (e: Exception) {
            Toast.makeText(this, "تعذر تحميل الصورة", Toast.LENGTH_SHORT).show()
        }
    }

    private fun writeDoc(uri: Uri, text: String) {
        try {
            contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
            Toast.makeText(this, "تم تصدير التصميم", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "التصدير فشل", Toast.LENGTH_SHORT).show()
        }
    }

    private fun readDoc(uri: Uri) {
        try {
            val text = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: return
            val parsed = CardStyles.import(text)
            if (parsed == null) {
                Toast.makeText(this, "الملف مش تصميم صالح", Toast.LENGTH_SHORT).show()
            } else {
                apply(parsed, rebuild = true)
                Toast.makeText(this, "تم استيراد التصميم", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Toast.makeText(this, "الاستيراد فشل", Toast.LENGTH_SHORT).show()
        }
    }

    // ---------- small builders ----------

    private fun sectionLabel(text: String): TextView {
        val tv = TextView(this)
        tv.text = text
        tv.setTextColor(ContextCompat.getColor(this, R.color.ink2))
        tv.textSize = 12.5f
        tv.setTypeface(null, Typeface.BOLD)
        tv.setPadding(0, dp(16), 0, dp(8))
        return tv
    }

    private fun subLabel(text: String): TextView {
        val tv = TextView(this)
        tv.text = text
        tv.setTextColor(ContextCompat.getColor(this, R.color.ink3))
        tv.textSize = 11.5f
        tv.setPadding(0, dp(6), 0, dp(6))
        return tv
    }

    private fun card(): LinearLayout {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setBackgroundResource(R.drawable.bg_card)
        box.setPadding(dp(14), dp(12), dp(14), dp(12))
        return box
    }

    private fun textField(hint: String, value: String, onChange: (String) -> Unit): View {
        val wrap = LinearLayout(this)
        wrap.orientation = LinearLayout.VERTICAL
        wrap.setPadding(0, dp(6), 0, 0)
        val holder = LinearLayout(this)
        holder.orientation = LinearLayout.HORIZONTAL
        holder.setBackgroundResource(R.drawable.bg_control)
        holder.setPadding(dp(12), 0, dp(12), 0)
        val et = EditText(this)
        et.hint = hint
        et.setText(value)
        et.setTextColor(ContextCompat.getColor(this, R.color.ink))
        et.setHintTextColor(ContextCompat.getColor(this, R.color.ink3))
        et.textSize = 13.5f
        et.background = null
        et.maxLines = 1
        et.importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
        holder.addView(et, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(46)))
        et.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) {
                onChange(s?.toString().orEmpty())
            }
        })
        refreshers.add {
            if (et.text.toString() != valueOf(et.hint.toString())) { /* keep user typing */ }
        }
        wrap.addView(holder)
        return wrap
    }

    private fun valueOf(hint: String) = hint

    private fun segmented(
        options: List<Pair<String, String>>,
        current: () -> String,
        onPick: (String) -> Unit
    ): LinearLayout {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.setBackgroundResource(R.drawable.bg_seg)
        row.setPadding(dp(3), dp(3), dp(3), dp(3))
        val views = ArrayList<TextView>()
        fun paint() {
            val sel = current()
            options.forEachIndexed { i, o ->
                val on = o.first == sel
                views[i].setBackgroundResource(if (on) R.drawable.bg_seg_on else android.R.color.transparent)
                views[i].setTextColor(ContextCompat.getColor(this, if (on) R.color.ink else R.color.ink2))
            }
        }
        for (o in options) {
            val tv = TextView(this)
            tv.text = o.second
            tv.gravity = Gravity.CENTER
            tv.textSize = 12f
            tv.setTypeface(null, Typeface.BOLD)
            tv.setPadding(dp(6), dp(9), dp(6), dp(9))
            tv.setOnClickListener { onPick(o.first); paint() }
            row.addView(tv, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            views.add(tv)
        }
        paint()
        refreshers.add { paint() }
        return row
    }

    private fun swatches(colors: List<Long>, current: () -> Int, onPick: (Int) -> Unit): LinearLayout {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.setPadding(0, dp(4), 0, dp(4))
        val views = ArrayList<View>()
        fun paint() {
            val sel = current()
            views.forEachIndexed { i, v ->
                val ring = if (colors[i].toInt() == sel) 3 else 0
                val bg = GradientDrawable()
                bg.shape = GradientDrawable.OVAL
                bg.setColor(colors[i].toInt())
                bg.setStroke(dp(ring), ContextCompat.getColor(this, R.color.ink))
                v.background = bg
            }
        }
        for (c in colors) {
            val v = View(this)
            val lp = LinearLayout.LayoutParams(dp(34), dp(34))
            lp.marginEnd = dp(10)
            row.addView(v, lp)
            views.add(v)
            v.setOnClickListener { onPick(c.toInt()); paint() }
        }
        paint()
        refreshers.add { paint() }
        return row
    }

    private fun toggleRow(label: String, current: () -> Boolean, onChange: (Boolean) -> Unit): LinearLayout {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(0, dp(6), 0, dp(6))
        val name = TextView(this)
        name.text = label
        name.setTextColor(ContextCompat.getColor(this, R.color.ink))
        name.textSize = 13.5f
        row.addView(name, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val pill = TextView(this)
        pill.textSize = 11.5f
        pill.setTypeface(null, Typeface.BOLD)
        pill.setPadding(dp(12), dp(6), dp(12), dp(6))
        fun paint() {
            val on = current()
            pill.text = if (on) "ظاهر" else "مخفي"
            pill.setBackgroundResource(if (on) R.drawable.bg_chip_on else R.drawable.bg_chip)
            pill.setTextColor(ContextCompat.getColor(this, if (on) android.R.color.white else R.color.ink2))
        }
        pill.setOnClickListener { onChange(!current()); paint() }
        paint()
        refreshers.add { paint() }
        row.addView(pill)
        return row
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
        tv.layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(40))
        return tv
    }

    private fun primarySmall(text: String, click: () -> Unit): TextView {
        val tv = TextView(this)
        tv.text = text
        tv.gravity = Gravity.CENTER
        tv.textSize = 12.5f
        tv.setTypeface(null, Typeface.BOLD)
        tv.setTextColor(Color.WHITE)
        tv.setBackgroundResource(R.drawable.bg_btn_primary)
        tv.setPadding(dp(18), 0, dp(18), 0)
        tv.setOnClickListener { click() }
        tv.layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(40))
        return tv
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
