package com.a2.mikhmon.alerts

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.a2.mikhmon.util.Fmt
import com.a2.mikhmon.data.RouterSession
import com.a2.mikhmon.data.SecureStore

/** Runs on the alarm: asks the router what is going on, and speaks up if needed. */
class AlertReceiver : BroadcastReceiver() {

    override fun onReceive(ctx: Context, intent: Intent?) {
        if (!Alerts.enabled(ctx)) return
        val pending = goAsync()
        Thread {
            var text = ""
            try {
                text = check(ctx)
            } catch (e: Exception) {
                text = "الفحص وقف: ${e.message}"
            } finally {
                Alerts.stamp(ctx, text)
                pending.finish()
            }
        }.start()
    }

    companion object {

        /** Returns a one-line summary of what the check found. */
        fun check(ctx: Context): String {
            val p = SecureStore.prefs(ctx)
            val host = p.getString("host", "") ?: ""
            val demo = p.getBoolean("demo", false) || host == "demo" || host.isBlank()
            if (demo) {
                // Nothing real to watch; say so instead of inventing numbers.
                return "مفيش راوتر متصل، التنبيهات محتاجة اتصال حقيقي"
            }
            val service = RouterSession.from(
                host, p.getInt("port", 8729), p.getString("user", "") ?: "",
                SecureStore.getSecret(ctx, "pass"), p.getString("pin", ""), null, false
            )
            val cards = try {
                service.listCards()
            } catch (e: Exception) {
                val day = com.a2.mikhmon.data.CardDb.today()
                if (!Alerts.alreadySent(ctx, "down:$day")) {
                    Alerts.notify(ctx, 101, "الراوتر مش راد",
                        "$host مش بيرد على الاتصال. الكروت مش هتتأثر، بس مش هتقدر تبيع أو تتابع لحد ما يرجع.")
                    Alerts.remember(ctx, "down:$day")
                }
                service.close()
                return "الراوتر مش راد ($host)"
            }
            val pct = Alerts.percent(ctx)
            val day = com.a2.mikhmon.data.CardDb.today()
            var warned = 0
            for (c in cards) {
                if (c.limitBytes <= 0 || c.disabled) continue
                val usedPct = (c.usedBytes * 100 / c.limitBytes).toInt()
                if (usedPct >= pct && usedPct < 100) {
                    val key = "near:${c.code}:$day"
                    if (!Alerts.alreadySent(ctx, key)) {
                        val left = (c.limitBytes - c.usedBytes).coerceAtLeast(0)
                        Alerts.notify(ctx, 200 + (c.code.hashCode() and 0xFFFF),
                            "باقة قرّبت تخلص · ${c.code}",
                            "فاضل ${Fmt.bytes(left)} من ${Fmt.bytes(c.limitBytes)} (${usedPct}%).")
                        Alerts.remember(ctx, key)
                        warned++
                    }
                }
            }
            service.close()
            val stamp = java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(java.util.Date())
            return if (warned > 0) {
                "$stamp · $warned تنبيهات اتبعتت"
            } else {
                "$stamp · كله تمام (${cards.size} كارت)"
            }
        }
    }
}
