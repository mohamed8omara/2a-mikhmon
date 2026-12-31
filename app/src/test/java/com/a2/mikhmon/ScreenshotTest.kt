package com.a2.mikhmon

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import com.a2.mikhmon.data.CardStyles
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "ar-rEG-w412dp-h915dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenshotTest {

    private fun shoot(view: View, name: String) {
        val density = view.resources.displayMetrics.density
        val w = (412 * density).toInt()
        val h = (915 * density).toInt()
        view.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(0xFFF4F1EB.toInt())
        view.draw(canvas)
        val out = File("/tmp/shots/$name.png")
        out.parentFile?.mkdirs()
        FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("SHOT " + out.absolutePath + " " + w + "x" + h)
    }

    /**
     * Robolectric's native renderer does not draw EditText body text (hints draw fine),
     * so for the screenshot we mirror each value into the hint. Device rendering is unaffected.
     */
    private fun scrollFields(root: View) {
        if (root is android.widget.EditText) {
            // Robolectric's renderer skips EditText body text but draws hints, so the
            // screenshot shows each field's placeholder value instead.
            root.setText("")
            root.scrollTo(0, 0)
        }
        if (root is android.view.ViewGroup) {
            for (i in 0 until root.childCount) scrollFields(root.getChildAt(i))
        }
    }

    @Test
    fun connectScreen() {
        val activity = Robolectric.buildActivity(ConnectActivity::class.java).create().get()
        shadowOf(Looper.getMainLooper()).idle()
        scrollFields(activity.findViewById(android.R.id.content))
        shoot(activity.findViewById(android.R.id.content), "connect")
    }

    @Test
    fun generateScreen() {
        val ctx = RuntimeEnvironment.getApplication()
        val intent = Intent(ctx, GenerateActivity::class.java).putExtra("demo", true)
        val activity = Robolectric.buildActivity(GenerateActivity::class.java, intent).create().get()
        shadowOf(Looper.getMainLooper()).idle()
        scrollFields(activity.findViewById(android.R.id.content))
        shoot(activity.findViewById(android.R.id.content), "generate")
    }

    @Test
    fun usersScreen() {
        val ctx = RuntimeEnvironment.getApplication()
        val intent = Intent(ctx, UsersActivity::class.java).putExtra("demo", true)
        val activity = Robolectric.buildActivity(UsersActivity::class.java, intent).create().get()
        Thread.sleep(900)
        shadowOf(Looper.getMainLooper()).idle()
        scrollFields(activity.findViewById(android.R.id.content))
        shoot(activity.findViewById(android.R.id.content), "users")
    }

    @Test
    fun vouchersScreen() {
        val ctx = RuntimeEnvironment.getApplication()
        val intent = Intent(ctx, VouchersActivity::class.java)
        val activity = Robolectric.buildActivity(VouchersActivity::class.java, intent).create().get()
        shadowOf(Looper.getMainLooper()).idle()
        scrollFields(activity.findViewById(android.R.id.content))
        shoot(activity.findViewById(android.R.id.content), "vouchers")
    }

    @Test
    fun reportsScreen() {
        val ctx = RuntimeEnvironment.getApplication()
        val db = com.a2.mikhmon.data.CardDb(ctx)
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        val cal = java.util.Calendar.getInstance()
        var n = 0
        for (back in 0..6) {
            cal.time = java.util.Date()
            cal.add(java.util.Calendar.DAY_OF_YEAR, -back)
            val day = sdf.format(cal.time)
            val count = 2 + (back % 4)
            for (i in 0 until count) {
                n++
                val code = "SEED$n"
                val pkg = com.a2.mikhmon.data.Packages.all().let { if (i % 2 == 0) it.first() else it.last() }
                // a real card register row first, so the movement section has something true to count
                db.saveBatch(listOf(code), pkg, "الكافيه")
                db.markOpened(code, pkg.bytes, pkg.price, day)
                db.markSold(code, if (i % 3 == 0) "أحمد" else "الكافيه", pkg.price)
                if (i % 3 != 1) db.markUsed(code, pkg)
            }
        }
        val intent = Intent(ctx, ReportsActivity::class.java)
        val activity = Robolectric.buildActivity(ReportsActivity::class.java, intent).create().get()
        shadowOf(Looper.getMainLooper()).idle()
        scrollFields(activity.findViewById(android.R.id.content))
        shoot(activity.findViewById(android.R.id.content), "reports")
    }

    @Test
    fun settingsScreen() {
        val ctx = RuntimeEnvironment.getApplication()
        val intent = Intent(ctx, SettingsActivity::class.java)
        val activity = Robolectric.buildActivity(SettingsActivity::class.java, intent).create().get()
        shadowOf(Looper.getMainLooper()).idle()
        scrollFields(activity.findViewById(android.R.id.content))
        shoot(activity.findViewById(android.R.id.content), "settings")
    }

    @Test
    fun packagesScreen() {
        val ctx = RuntimeEnvironment.getApplication()
        val intent = Intent(ctx, PackagesActivity::class.java)
        val activity = Robolectric.buildActivity(PackagesActivity::class.java, intent).create().get()
        shadowOf(Looper.getMainLooper()).idle()
        scrollFields(activity.findViewById(android.R.id.content))
        shoot(activity.findViewById(android.R.id.content), "packages")
    }

    @Test
    fun cardDesignScreen() {
        val ctx = RuntimeEnvironment.getApplication()
        val intent = Intent(ctx, CardDesignActivity::class.java)
        val activity = Robolectric.buildActivity(CardDesignActivity::class.java, intent).create().get()
        shadowOf(Looper.getMainLooper()).idle()
        shoot(activity.findViewById(android.R.id.content), "carddesign")
        val sv = activity.findViewById<android.widget.ScrollView>(R.id.scroll)
        sv.scrollTo(0, 1450)
        shadowOf(Looper.getMainLooper()).idle()
        shoot(activity.findViewById(android.R.id.content), "carddesign_ticket")
        sv.scrollTo(0, sv.getChildAt(0).height)
        shadowOf(Looper.getMainLooper()).idle()
        shoot(activity.findViewById(android.R.id.content), "carddesign2")
    }

    /** The small-ticket editor with its preset applied: the live preview must match print. */
    @Test
    fun ticketDesignScreen() {
        val ctx = RuntimeEnvironment.getApplication()
        val intent = Intent(ctx, CardDesignActivity::class.java)
        val activity = Robolectric.buildActivity(CardDesignActivity::class.java, intent).create().get()
        shadowOf(Looper.getMainLooper()).idle()
        val root = activity.findViewById<View>(android.R.id.content)
        findLabel(root, "شيتش بيتش")?.performClick()
        shadowOf(Looper.getMainLooper()).idle()
        shoot(root, "carddesign_ticket_preset")
        CardStyles.reset(activity)
    }

    private fun findLabel(v: View, text: String): View? {
        if (v is android.widget.TextView && v.text.toString() == text) return v
        if (v is android.view.ViewGroup) {
            for (i in 0 until v.childCount) {
                val found = findLabel(v.getChildAt(i), text)
                if (found != null) return found
            }
        }
        return null
    }

    @Test
    fun thermalScreen() {
        val ctx = RuntimeEnvironment.getApplication()
        val intent = Intent(ctx, ThermalPrintActivity::class.java)
        val activity = Robolectric.buildActivity(ThermalPrintActivity::class.java, intent).create().get()
        shadowOf(Looper.getMainLooper()).idle()
        shoot(activity.findViewById(android.R.id.content), "thermal")
    }

    @Test
    fun cardPresetsSheet() {
        val ctx = RuntimeEnvironment.getApplication()
        val box = android.widget.LinearLayout(ctx)
        box.orientation = android.widget.LinearLayout.VERTICAL
        box.setBackgroundColor(0xFFF4F1EB.toInt())
        val pad = (16 * ctx.resources.displayMetrics.density).toInt()
        box.setPadding(pad, pad, pad, pad)
        val pkg = com.a2.mikhmon.data.Pkg("p1g", "hs-1g-3h", "1 جيجا / 3 ساعات", 1_000_000_000L, "3h", 10)
        for (preset in com.a2.mikhmon.data.CardPresets.all()) {
            val label = android.widget.TextView(ctx)
            label.text = preset.name
            label.setTextSize(13f)
            label.setTextColor(0xFF101720.toInt())
            label.setTypeface(null, android.graphics.Typeface.BOLD)
            label.setPadding(0, pad / 2, 0, pad / 4)
            box.addView(label)
            val holder = android.widget.FrameLayout(ctx)
            holder.setBackgroundResource(R.drawable.bg_card)
            val p = (8 * ctx.resources.displayMetrics.density).toInt()
            holder.setPadding(p, p, p, p)
            val preview = com.a2.mikhmon.ui.CardPreview(ctx, null)
            preview.pkg = pkg
            preview.style = preset.style
            holder.addView(preview)
            box.addView(holder)
        }
        shoot(box, "presets")
    }

    @Test
    fun cardPresetSmall() {
        val ctx = RuntimeEnvironment.getApplication()
        val box = android.widget.LinearLayout(ctx)
        box.orientation = android.widget.LinearLayout.VERTICAL
        box.setBackgroundColor(0xFFF4F1EB.toInt())
        val pad = (16 * ctx.resources.displayMetrics.density).toInt()
        box.setPadding(pad, pad, pad, pad)
        val pkg = com.a2.mikhmon.data.Pkg("p1g", "hs-1g-3h", "1 جيجا / 3 ساعات", 1_000_000_000L, "3h", 10)
        for (preset in com.a2.mikhmon.data.CardPresets.all().drop(2)) {
            val label = android.widget.TextView(ctx)
            label.text = preset.name
            label.setTextSize(13f)
            label.setTextColor(0xFF101720.toInt())
            label.setTypeface(null, android.graphics.Typeface.BOLD)
            label.setPadding(0, pad / 2, 0, pad / 4)
            box.addView(label)
            val holder = android.widget.FrameLayout(ctx)
            holder.setBackgroundResource(R.drawable.bg_card)
            val p = (8 * ctx.resources.displayMetrics.density).toInt()
            holder.setPadding(p, p, p, p)
            val preview = com.a2.mikhmon.ui.CardPreview(ctx, null)
            preview.pkg = pkg
            preview.style = preset.style
            holder.addView(preview)
            box.addView(holder)
        }
        shoot(box, "presets2")
    }

    @Test
    fun sheetLayouts() {
        val ctx = RuntimeEnvironment.getApplication()
        val pkg = com.a2.mikhmon.data.Pkg("p1g", "hs-1g-3h", "1 جيجا / 3 ساعات", 1_000_000_000L, "3h", 10)
        val sheet = com.a2.mikhmon.ui.VoucherSheet(ctx)
        for (per in listOf(8, 24, 45)) {
            val w = 1190
            val h = 1684
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.drawColor(0xFFFFFFFF.toInt())
            val codes = com.a2.mikhmon.data.CodeGen.batch("", 8, per, com.a2.mikhmon.data.CodeCharset.CLEAN)
            sheet.render(canvas, w.toFloat(), h.toFloat(), codes, pkg, "شبكة 2A", com.a2.mikhmon.data.CardStyle(), per)
            val out = File("/tmp/shots/sheet$per.png")
            out.parentFile?.mkdirs()
            FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test
    fun cafeCard() {
        val ctx = RuntimeEnvironment.getApplication()
        val cafe = com.a2.mikhmon.data.CardPresets.all().first { it.name == "كافيه" }
        val pkg = com.a2.mikhmon.data.Pkg("p1g", "hs-1g-3h", "1 جيجا / 3 ساعات", 1_000_000_000L, "3h", 10)
        val sheet = com.a2.mikhmon.ui.VoucherSheet(ctx)
        val w = 1080
        val h = 380
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(0xFFFFFFFF.toInt())
        val rect = android.graphics.RectF(20f, 20f, w - 20f, h - 20f)
        sheet.drawCard(canvas, rect, "47354132", pkg, "شبكة 2A", cafe.style, 1)
        val out = File("/tmp/shots/cafe_card.png")
        out.parentFile?.mkdirs()
        FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun cafeSheet45() {
        val ctx = RuntimeEnvironment.getApplication()
        val cafe = com.a2.mikhmon.data.CardPresets.all().first { it.name == "كافيه" }
        val pkg = com.a2.mikhmon.data.Pkg("p1g", "hs-1g-3h", "1 جيجا / 3 ساعات", 1_000_000_000L, "3h", 10)
        val sheet = com.a2.mikhmon.ui.VoucherSheet(ctx)
        val w = 1190
        val h = 1684
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(0xFFFFFFFF.toInt())
        val codes = com.a2.mikhmon.data.CodeGen.batch("", 8, 45, com.a2.mikhmon.data.CodeCharset.DIGITS)
        sheet.render(canvas, w.toFloat(), h.toFloat(), codes, pkg, "شبكة 2A", cafe.style, 45)
        val out = File("/tmp/shots/cafe_sheet45.png")
        out.parentFile?.mkdirs()
        FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun ticketCard() {
        val ctx = RuntimeEnvironment.getApplication()
        val ticket = com.a2.mikhmon.data.CardPresets.all().first { it.name == "شيتش بيتش" }
        val pkg = com.a2.mikhmon.data.Pkg("p1g", "hs-1g-3h", "1 جيجا / 3 ساعات", 1_000_000_000L, "3h", 5)
        val sheet = com.a2.mikhmon.ui.VoucherSheet(ctx)
        val w = 1470
        val h = (w * 77f / 183.67f).toInt()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(0xFFFFFFFF.toInt())
        val style = ticket.style.copy(supportPhone = "01114244309", cafeAr = "شيتش بيتش")
        sheet.drawCard(canvas, android.graphics.RectF(0f, 0f, w.toFloat(), h.toFloat()), "75752540", pkg, "شبكة 2A", style, 1)
        val out = File("/tmp/shots/ticket_card.png")
        out.parentFile?.mkdirs()
        FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun ticketSheet30() {
        val ctx = RuntimeEnvironment.getApplication()
        val ticket = com.a2.mikhmon.data.CardPresets.all().first { it.name == "شيتش بيتش" }
        val pkg = com.a2.mikhmon.data.Pkg("p1g", "hs-1g-3h", "1 جيجا / 3 ساعات", 1_000_000_000L, "3h", 5)
        val sheet = com.a2.mikhmon.ui.VoucherSheet(ctx)
        val w = 1190
        val h = 1684
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(0xFFFFFFFF.toInt())
        val codes = com.a2.mikhmon.data.CodeGen.batch("", 8, 30, com.a2.mikhmon.data.CodeCharset.DIGITS)
        sheet.render(canvas, w.toFloat(), h.toFloat(), codes, pkg, "شبكة 2A", ticket.style.copy(supportPhone = "01114244309"), 30)
        val out = File("/tmp/shots/ticket_sheet30.png")
        out.parentFile?.mkdirs()
        FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun cardsScreen() {
        val ctx = RuntimeEnvironment.getApplication()
        com.a2.mikhmon.data.Packages.init(ctx)
        val db = com.a2.mikhmon.data.CardDb(ctx)
        val pkg = com.a2.mikhmon.data.Packages.all().last()
        val codes = com.a2.mikhmon.data.CodeGen.batch("", 8, 9, com.a2.mikhmon.data.CodeCharset.DIGITS)
        db.saveBatch(codes, pkg, "")
        db.markSold(codes[0], "أحمد الموزع", pkg.price)
        db.markSold(codes[1], "أحمد الموزع", pkg.price)
        db.markSold(codes[2], "كافيه النور", pkg.price)
        db.markUsed(codes[0], pkg)
        db.markUsed(codes[3], pkg)
        val intent = Intent(ctx, CardsActivity::class.java)
        val activity = Robolectric.buildActivity(CardsActivity::class.java, intent).create().get()
        shadowOf(Looper.getMainLooper()).idle()
        shoot(activity.findViewById(android.R.id.content), "cards")
    }

    @Test
    fun auditScreen() {
        val ctx = RuntimeEnvironment.getApplication()
        com.a2.mikhmon.data.Packages.init(ctx)
        val db = com.a2.mikhmon.data.CardDb(ctx)
        val pkg = com.a2.mikhmon.data.Packages.all().last()
        val codes = com.a2.mikhmon.data.CodeGen.batch("", 8, 6, com.a2.mikhmon.data.CodeCharset.DIGITS)
        db.saveBatch(codes, pkg, "")
        db.markSold(codes[0], "أحمد الموزع", pkg.price)
        db.markUsed(codes[0], pkg)
        db.markSold(codes[1], "كافيه النور", pkg.price)
        db.resetStatus(codes[2])
        val intent = Intent(ctx, AuditActivity::class.java)
        val activity = Robolectric.buildActivity(AuditActivity::class.java, intent).create().get()
        shadowOf(Looper.getMainLooper()).idle()
        shoot(activity.findViewById(android.R.id.content), "audit")
    }

    @Test
    fun rolesScreen() {
        val ctx = RuntimeEnvironment.getApplication()
        com.a2.mikhmon.data.Roles.addDistributor(ctx, "أحمد الموزع", "1234")
        com.a2.mikhmon.data.Roles.addDistributor(ctx, "كافيه النور", "5678")
        com.a2.mikhmon.data.Roles.setPin(ctx, com.a2.mikhmon.data.Role.OWNER, "9999")
        com.a2.mikhmon.data.Session.set(ctx, com.a2.mikhmon.data.Role.OWNER, "المالك")
        val intent = Intent(ctx, RolesActivity::class.java)
        val activity = Robolectric.buildActivity(RolesActivity::class.java, intent).create().get()
        shadowOf(Looper.getMainLooper()).idle()
        shoot(activity.findViewById(android.R.id.content), "roles")
    }

    @Test
    fun subscriberScreen() {
        val ctx = RuntimeEnvironment.getApplication()
        com.a2.mikhmon.data.Packages.init(ctx)
        val prefs = com.a2.mikhmon.data.SecureStore.prefs(ctx).edit()
        prefs.putString("host", "demo").putBoolean("demo", true).apply()
        val db = com.a2.mikhmon.data.CardDb(ctx)
        val pkg = com.a2.mikhmon.data.Packages.all().last()
        // Codes the demo router knows, so the page shows a real card.
        val codes = listOf("7K4M9QP2", "H3TR8WXD", "9C2YV6NB")
        db.saveBatch(codes, pkg, "")
        db.markUsed(codes[0], pkg)
        val intent = Intent(ctx, SubscriberActivity::class.java).putExtra("code", codes[0])
        val activity = Robolectric.buildActivity(SubscriberActivity::class.java, intent).create().get()
        shadowOf(Looper.getMainLooper()).idle()
        shoot(activity.findViewById(android.R.id.content), "subscriber")
    }

    @Test
    fun lockScreen() {
        val ctx = RuntimeEnvironment.getApplication()
        com.a2.mikhmon.data.Packages.init(ctx)
        com.a2.mikhmon.data.Roles.setPin(ctx, com.a2.mikhmon.data.Role.OWNER, "1234")
        val activity = Robolectric.buildActivity(LockActivity::class.java).create().get()
        shadowOf(Looper.getMainLooper()).idle()
        shoot(activity.findViewById(android.R.id.content), "lock")
        // second shot with two digits typed, to check the filled dots
        tapKey(activity, "1")
        tapKey(activity, "2")
        shadowOf(Looper.getMainLooper()).idle()
        shoot(activity.findViewById(android.R.id.content), "lock_typed")
    }

    private fun tapKey(activity: android.app.Activity, label: String) {
        val queue = ArrayDeque<android.view.View>()
        queue.add(activity.findViewById(android.R.id.content))
        while (queue.isNotEmpty()) {
            val v = queue.removeFirst()
            if (v is android.widget.TextView && v.text?.toString() == label) {
                v.performClick()
                return
            }
            if (v is android.view.ViewGroup) {
                for (i in 0 until v.childCount) queue.add(v.getChildAt(i))
            }
        }
    }

    @Test
    fun hotspotPagesScreen() {
        val ctx = RuntimeEnvironment.getApplication()
        com.a2.mikhmon.data.Packages.init(ctx)
        val activity = Robolectric.buildActivity(HotspotPagesActivity::class.java).create().get()
        shadowOf(Looper.getMainLooper()).idle()
        shoot(activity.findViewById(android.R.id.content), "hotspot_pages")
        val scroll = activity.findViewById<android.view.View>(android.R.id.content)
        findScroll(scroll)?.scrollTo(0, 1100)
        shadowOf(Looper.getMainLooper()).idle()
        shoot(activity.findViewById(android.R.id.content), "hotspot_pages_2")
        findScroll(scroll)?.scrollTo(0, 2200)
        shadowOf(Looper.getMainLooper()).idle()
        shoot(activity.findViewById(android.R.id.content), "hotspot_pages_3")
        findScroll(scroll)?.scrollTo(0, 3300)
        shadowOf(Looper.getMainLooper()).idle()
        shoot(activity.findViewById(android.R.id.content), "hotspot_pages_4")
    }

    private fun findScroll(v: android.view.View): android.widget.ScrollView? {
        if (v is android.widget.ScrollView) return v
        if (v is android.view.ViewGroup) {
            for (i in 0 until v.childCount) {
                val found = findScroll(v.getChildAt(i))
                if (found != null) return found
            }
        }
        return null
    }

    @Test
    fun alertsScreen() {
        val ctx = RuntimeEnvironment.getApplication()
        com.a2.mikhmon.data.Packages.init(ctx)
        val activity = Robolectric.buildActivity(AlertsActivity::class.java).create().get()
        shadowOf(Looper.getMainLooper()).idle()
        shoot(activity.findViewById(android.R.id.content), "alerts")
    }

    @Test
    fun printerLogo() {
        val w = 320
        val h = 120
        val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        canvas.drawColor(android.graphics.Color.WHITE)
        val paint = android.graphics.Paint()
        paint.setColor(android.graphics.Color.BLACK)
        paint.isAntiAlias = true
        paint.textSize = 62f
        paint.isFakeBoldText = true
        canvas.drawText("2A", 24f, 84f, paint)
        paint.textSize = 22f
        paint.isFakeBoldText = false
        canvas.drawText("CAFE", 150f, 84f, paint)

        val esc = com.a2.mikhmon.print.EscPos().init().align(1).image(bmp, 320)
        val bytes = esc.bytes()
        val perRow = (320 + 7) / 8
        val data = com.a2.mikhmon.print.EscPos.raster(bmp, 320)
        println("escpos bytes=" + bytes.size + " data=" + data.size + " expected=" + (perRow * 120))
        // rebuild what the printer would put on paper, so it can be looked at
        val out = android.graphics.Bitmap.createBitmap(perRow * 8, 120, android.graphics.Bitmap.Config.ARGB_8888)
        for (y in 0 until 120) {
            for (x in 0 until perRow * 8) {
                val byteIndex = y * perRow + x / 8
                val bit = (data[byteIndex].toInt() shr (7 - (x % 8))) and 1
                out.setPixel(x, y, if (bit == 1) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
            }
        }
        val file = java.io.File("/tmp/shots/printer_logo.png")
        java.io.FileOutputStream(file).use { out.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        org.junit.Assert.assertEquals(perRow * 120, data.size)
        org.junit.Assert.assertTrue(bytes.size > data.size)
    }

    @Test
    fun updateScreen() {
        val ctx = RuntimeEnvironment.getApplication()
        com.a2.mikhmon.data.Packages.init(ctx)
        // the network call has no place in a screenshot test; only the frame is checked here
        org.junit.Assert.assertEquals(1300, com.a2.mikhmon.data.Updater.versionCode("v0.13.0"))
        org.junit.Assert.assertEquals(1301, com.a2.mikhmon.data.Updater.versionCode("0.13.1"))
        org.junit.Assert.assertTrue(com.a2.mikhmon.data.Updater.versionCode("v0.14.0") > com.a2.mikhmon.data.Updater.versionCode("0.13.9"))
        val activity = Robolectric.buildActivity(UpdateActivity::class.java).create().get()
        activity.showFound(
            com.a2.mikhmon.data.Updater.Release(
                "v0.15.0", "2a-mikhmon v0.15.0",
                "تحديث داخلي: التطبيق بقى يعرف لو فيه نسخة أحدث وينزّلها ويتأكد من توقيعها قبل التثبيت.",
                "https://example.invalid/a2.apk", 1500
            )
        )
        shadowOf(Looper.getMainLooper()).idle()
        shoot(activity.findViewById(android.R.id.content), "update")
    }

    @Test
    fun dashboardScreen() {
        val ctx = RuntimeEnvironment.getApplication()
        val intent = Intent(ctx, DashboardActivity::class.java).putExtra("demo", true)
        val activity = Robolectric.buildActivity(DashboardActivity::class.java, intent).create().get()
        shadowOf(Looper.getMainLooper()).idle()
        shoot(activity.findViewById(android.R.id.content), "dashboard")
    }
}
