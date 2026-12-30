package com.a2.mikhmon

import com.a2.mikhmon.data.Packages
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.a2.mikhmon.data.ActiveRow
import com.a2.mikhmon.data.HotspotRepository
import com.a2.mikhmon.data.SecureStore
import com.a2.mikhmon.data.Snapshot
import com.a2.mikhmon.router.RouterConfig
import com.a2.mikhmon.ui.Bar

class DashboardActivity : AppCompatActivity() {

    private val ui = Handler(Looper.getMainLooper())
    private var demo = false
    private lateinit var cfg: RouterConfig
    private var capacity = 25

    private lateinit var tvName: TextView
    private lateinit var tvSub: TextView
    private lateinit var tvStatus: TextView
    private lateinit var pill: LinearLayout
    private lateinit var tvRevenue: TextView
    private lateinit var tvDelta: TextView
    private lateinit var tvActive: TextView
    private lateinit var tvActiveCap: TextView
    private lateinit var tvStock: TextView
    private lateinit var tvCpu: TextView
    private lateinit var tvMem: TextView
    private lateinit var barActive: Bar
    private lateinit var barStock: Bar
    private lateinit var barCpu: Bar
    private lateinit var barMem: Bar
    private lateinit var list: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_dashboard)
        Packages.init(this)

        demo = intent.getBooleanExtra("demo", false)
        capacity = SecureStore.prefs(this).getInt("capacity", 25)
        cfg = RouterConfig(
            host = intent.getStringExtra("host") ?: "",
            port = intent.getIntExtra("port", 8729),
            user = intent.getStringExtra("user") ?: "",
            password = intent.getStringExtra("pass") ?: "",
            pin = intent.getStringExtra("pin"),
            caDer = intent.getByteArrayExtra("ca")
        )

        tvName = findViewById(R.id.tv_router_name)
        tvSub = findViewById(R.id.tv_router_sub)
        tvStatus = findViewById(R.id.tv_status)
        pill = findViewById(R.id.pill_status)
        tvRevenue = findViewById(R.id.tv_revenue)
        tvDelta = findViewById(R.id.tv_delta)
        tvActive = findViewById(R.id.tv_active)
        tvActiveCap = findViewById(R.id.tv_active_cap)
        tvStock = findViewById(R.id.tv_stock)
        tvCpu = findViewById(R.id.tv_cpu)
        tvMem = findViewById(R.id.tv_mem)
        barActive = findViewById(R.id.bar_active)
        barStock = findViewById(R.id.bar_stock)
        barCpu = findViewById(R.id.bar_cpu)
        barMem = findViewById(R.id.bar_mem)
        barActive.fillColor = ContextCompat.getColor(this, R.color.ink)
        barStock.fillColor = ContextCompat.getColor(this, R.color.ink)
        barCpu.fillColor = ContextCompat.getColor(this, R.color.ink)
        barMem.fillColor = ContextCompat.getColor(this, R.color.signal)
        list = findViewById(R.id.list_active)

        navComingSoon()
        findViewById<View>(R.id.q_generate).setOnClickListener { open(GenerateActivity::class.java) }
        findViewById<View>(R.id.q_users).setOnClickListener { open(UsersActivity::class.java) }
        findViewById<View>(R.id.q_vouchers).setOnClickListener { open(VouchersActivity::class.java) }
        findViewById<View>(R.id.q_reports).setOnClickListener { open(ReportsActivity::class.java) }

        if (demo) bind(HotspotRepository.demo(capacity)) else load()
    }

    private fun open(cls: Class<*>) {
        val i = Intent(this, cls)
        i.putExtra("demo", demo)
        i.putExtra("host", cfg.host)
        i.putExtra("port", cfg.port)
        i.putExtra("user", cfg.user)
        i.putExtra("pass", cfg.password)
        i.putExtra("pin", cfg.pin)
        i.putExtra("ca", cfg.caDer)
        startActivity(i)
    }

    private fun navComingSoon() {
        findViewById<View>(R.id.nav_settings).setOnClickListener { open(SettingsActivity::class.java) }
        findViewById<View>(R.id.nav_users).setOnClickListener { open(UsersActivity::class.java) }
        findViewById<View>(R.id.nav_cards).setOnClickListener { open(UsersActivity::class.java) }
        findViewById<View>(R.id.nav_reports).setOnClickListener { open(ReportsActivity::class.java) }
    }

    private fun load() {
        tvSub.text = "بيقرا من الراوتر…"
        Thread {
            try {
                val snap = HotspotRepository.load(this, cfg, capacity)
                ui.post { bind(snap) }
            } catch (e: Exception) {
                ui.post { onError(e.message ?: e.javaClass.simpleName) }
            }
        }.start()
    }

    private fun onError(message: String) {
        tvName.text = cfg.host
        tvSub.text = message
        tvStatus.text = "مفصول"
        pill.setBackgroundResource(R.drawable.bg_pill_signal)
        tvStatus.setTextColor(ContextCompat.getColor(this, R.color.signal2))
        Toast.makeText(this, getString(R.string.refresh_failed, message), Toast.LENGTH_LONG).show()
    }

    private fun bind(s: Snapshot) {
        tvName.text = s.routerName
        tvSub.text = s.subtitle
        tvStatus.text = if (s.online) getString(R.string.connected) else "مفصول"

        tvRevenue.text = s.revenue.toString()
        if (s.deltaText != null) {
            tvDelta.visibility = View.VISIBLE
            tvDelta.text = s.deltaText
        } else {
            tvDelta.visibility = View.GONE
        }

        tvActive.text = s.active.toString()
        tvActiveCap.text = "من ${s.capacity}"
        tvStock.text = s.stock.toString()
        tvCpu.text = s.cpu.toString()
        tvMem.text = s.mem.toString()

        barActive.pct = if (s.capacity > 0) s.active * 100 / s.capacity else 0
        barStock.pct = if (s.stock + s.active > 0) s.stock * 100 / (s.stock + s.active) else 0
        barCpu.pct = s.cpu
        barMem.pct = s.mem

        list.removeAllViews()
        if (s.rows.isEmpty()) {
            val tv = TextView(this)
            tv.text = "مفيش حد متصل دلوقتي"
            tv.setTextColor(ContextCompat.getColor(this, R.color.ink3))
            tv.textSize = 12.5f
            tv.setPadding(0, dp(14), 0, dp(14))
            list.addView(tv)
            return
        }
        s.rows.forEachIndexed { index, row ->
            if (index > 0) {
                val divider = View(this)
                divider.setBackgroundColor(ContextCompat.getColor(this, R.color.line))
                list.addView(divider, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)))
            }
            list.addView(rowView(row))
        }
    }

    private fun rowView(row: ActiveRow): View {
        val v = LayoutInflater.from(this).inflate(R.layout.item_active, list, false)
        v.findViewById<TextView>(R.id.row_code).text = row.code
        v.findViewById<TextView>(R.id.row_meta).text = row.meta
        v.findViewById<TextView>(R.id.row_end).text = row.end
        v.findViewById<TextView>(R.id.row_end_cap).text = row.endCap
        return v
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
