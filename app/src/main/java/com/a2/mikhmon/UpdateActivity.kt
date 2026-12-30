package com.a2.mikhmon

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.a2.mikhmon.data.Packages
import com.a2.mikhmon.data.Updater
import java.util.concurrent.Executors

/** Shows the installed version and offers the newest build from the releases list. */
class UpdateActivity : AppCompatActivity() {

    private lateinit var status: TextView
    private lateinit var notes: TextView
    private lateinit var download: TextView
    private val ui = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private var latest: Updater.Release? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Packages.init(this)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.layoutDirection = View.LAYOUT_DIRECTION_RTL
        root.setBackgroundColor(ContextCompat.getColor(this, R.color.paper))
        root.setPadding(dp(18), dp(6), dp(18), dp(22))
        setContentView(root)

        root.addView(header())

        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.setBackgroundResource(R.drawable.bg_card)
        card.setPadding(dp(16), dp(14), dp(16), dp(14))
        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        lp.topMargin = dp(14)
        root.addView(card, lp)

        val current = TextView(this)
        current.text = "النسخة اللي عندك: ${BuildConfig.VERSION_NAME}"
        current.setTextColor(ContextCompat.getColor(this, R.color.ink))
        current.textSize = 14f
        current.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD))
        card.addView(current)

        status = TextView(this)
        status.text = "بيدوّر على تحديث…"
        status.setTextColor(ContextCompat.getColor(this, R.color.ink3))
        status.textSize = 12.5f
        status.setPadding(0, dp(8), 0, 0)
        card.addView(status)

        notes = TextView(this)
        notes.setTextColor(ContextCompat.getColor(this, R.color.ink2))
        notes.textSize = 12f
        notes.setLineSpacing(dp(3).toFloat(), 1f)
        notes.setPadding(0, dp(10), 0, 0)
        notes.visibility = View.GONE
        card.addView(notes)

        download = TextView(this)
        download.text = "نزّل التحديث"
        download.gravity = Gravity.CENTER
        download.setTextColor(Color.WHITE)
        download.textSize = 14f
        download.setTypeface(null, Typeface.BOLD)
        download.setBackgroundResource(R.drawable.bg_btn_primary)
        download.visibility = View.GONE
        download.setOnClickListener { fetchAndInstall() }
        val dlp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(48))
        dlp.topMargin = dp(14)
        card.addView(download, dlp)

        val again = TextView(this)
        again.text = "افحص تاني"
        again.gravity = Gravity.CENTER
        again.setTextColor(ContextCompat.getColor(this, R.color.ink))
        again.textSize = 13.5f
        again.setTypeface(null, Typeface.BOLD)
        again.setBackgroundResource(R.drawable.bg_control)
        again.setOnClickListener { check() }
        val alp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(46))
        alp.topMargin = dp(10)
        root.addView(again, alp)

        val note = TextView(this)
        note.text = "التحديث بيتنزّل من صفحة إصدارات المشروع على GitHub جوه التطبيق، وقبل التثبيت بيتأكد إن توقيع الملف نفس توقيع النسخة اللي عندك. لو التوقيع مختلف بيوقف ويمسح الملف. الأندرويد هيسأل أول مرة تسمح للتطبيق بتثبيت تحديثات."
        note.setTextColor(ContextCompat.getColor(this, R.color.ink3))
        note.textSize = 11f
        note.setLineSpacing(dp(2).toFloat(), 1f)
        val nlp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        nlp.topMargin = dp(12)
        root.addView(note, nlp)

        check()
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
        t1.text = "تحديث التطبيق"
        t1.setTextColor(ContextCompat.getColor(this, R.color.ink))
        t1.textSize = 16f
        t1.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD))
        val t2 = TextView(this)
        t2.text = "آخر نسخة منشورة"
        t2.setTextColor(ContextCompat.getColor(this, R.color.ink3))
        t2.textSize = 12f
        titles.addView(t1)
        titles.addView(t2)
        val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        lp.marginStart = dp(12)
        head.addView(titles, lp)
        return head
    }

    private fun fetchAndInstall() {
        val release = latest ?: return
        download.isEnabled = false
        status.setTextColor(ContextCompat.getColor(this, R.color.ink3))
        status.text = "بنزّل ${release.tag}… 0%"
        worker.execute {
            val file = java.io.File(cacheDir, "updates/a2-hotspot-${release.tag}.apk")
            try {
                Updater.download(release.apkUrl, file) { pct ->
                    ui.post { status.text = "بنزّل ${release.tag}… $pct%" }
                }
                if (!Updater.sameSignature(this, file)) {
                    file.delete()
                    ui.post {
                        download.isEnabled = true
                        status.setTextColor(ContextCompat.getColor(this, R.color.signal))
                        status.text = "التنزيل اتوقف: توقيع الملف مختلف عن توقيع التطبيق، مش هينفع يتثبت فوقه."
                    }
                    return@execute
                }
                ui.post {
                    status.setTextColor(ContextCompat.getColor(this, R.color.ok_text))
                    status.text = "الملف اتأكد توقيعه. فتح شاشة التثبيت…"
                    install(file)
                }
            } catch (e: Exception) {
                ui.post {
                    download.isEnabled = true
                    status.setTextColor(ContextCompat.getColor(this, R.color.signal))
                    status.text = "التنزيل فشل: ${e.message}"
                }
            }
        }
    }

    private fun install(file: java.io.File) {
        try {
            val uri = androidx.core.content.FileProvider.getUriForFile(
                this, "$packageName.files", file
            )
            val i = Intent(Intent.ACTION_VIEW)
            i.setDataAndType(uri, "application/vnd.android.package-archive")
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(i)
        } catch (e: Exception) {
            Toast.makeText(this, "مش عارف أفتح شاشة التثبيت: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun check() {
        status.text = "بيدوّر على تحديث…"
        download.visibility = View.GONE
        notes.visibility = View.GONE
        worker.execute {
            val found = try {
                Updater.newest()
            } catch (e: Exception) {
                null
            }
            ui.post { showFound(found) }
        }
    }

    /** Kept separate so a test can show the found-a-newer-build state without the network. */
    internal fun showFound(found: Updater.Release?) {
                latest = found
                when {
                    found == null -> {
                        status.text = "مش عارف أوصل لصفحة الإصدارات. اتأكد من النت وجرب تاني."
                        status.setTextColor(ContextCompat.getColor(this, R.color.signal))
                    }
                    Updater.isNewer(found, BuildConfig.VERSION_NAME) -> {
                        status.text = "فيه نسخة أحدث: ${found.tag}"
                        status.setTextColor(ContextCompat.getColor(this, R.color.ok_text))
                        notes.text = found.notes.take(600)
                        notes.visibility = View.VISIBLE
                        download.visibility = View.VISIBLE
                    }
                    else -> {
                        status.text = "عندك آخر نسخة (${found.tag} هي الأحدث)"
                        status.setTextColor(ContextCompat.getColor(this, R.color.ok_text))
                    }
                }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
