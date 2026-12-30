package com.a2.mikhmon.alerts

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.a2.mikhmon.R
import com.a2.mikhmon.data.SecureStore

/**
 * Owner alerts while the app is closed: the router is not answering, or a
 * subscriber is close to the end of the plan. Everything runs on this phone,
 * so there is no server and no account.
 */
object Alerts {

    const val CHANNEL = "a2_alerts"
    private const val KEY_ON = "alerts_on"
    private const val KEY_PCT = "alerts_pct"
    private const val KEY_MIN = "alerts_min"
    private const val KEY_LAST = "alerts_last"
    private const val KEY_SEEN = "alerts_seen"
    private const val REQ = 3301

    fun enabled(ctx: Context): Boolean = SecureStore.prefs(ctx).getBoolean(KEY_ON, false)
    fun percent(ctx: Context): Int = SecureStore.prefs(ctx).getInt(KEY_PCT, 80)
    fun everyMinutes(ctx: Context): Int = SecureStore.prefs(ctx).getInt(KEY_MIN, 15)
    fun lastCheck(ctx: Context): String = SecureStore.prefs(ctx).getString(KEY_LAST, "") ?: ""

    fun setEnabled(ctx: Context, on: Boolean) {
        SecureStore.prefs(ctx).edit().putBoolean(KEY_ON, on).apply()
        if (on) schedule(ctx) else cancel(ctx)
    }

    fun setPercent(ctx: Context, pct: Int) {
        SecureStore.prefs(ctx).edit().putInt(KEY_PCT, pct.coerceIn(50, 99)).apply()
    }

    fun setEvery(ctx: Context, minutes: Int) {
        SecureStore.prefs(ctx).edit().putInt(KEY_MIN, minutes.coerceIn(15, 240)).apply()
        if (enabled(ctx)) schedule(ctx)
    }

    fun stamp(ctx: Context, text: String) {
        SecureStore.prefs(ctx).edit().putString(KEY_LAST, text).apply()
    }

    /** One alert per card per day, so the phone does not nag. */
    fun alreadySent(ctx: Context, key: String): Boolean =
        (SecureStore.prefs(ctx).getString(KEY_SEEN, "") ?: "").split("|").contains(key)

    fun remember(ctx: Context, key: String) {
        val p = SecureStore.prefs(ctx)
        val old = (p.getString(KEY_SEEN, "") ?: "").split("|").filter { it.isNotBlank() }.toMutableList()
        old.add(key)
        val keep = if (old.size > 40) old.subList(old.size - 40, old.size) else old
        p.edit().putString(KEY_SEEN, keep.joinToString("|")).apply()
    }

    fun schedule(ctx: Context) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val every = everyMinutes(ctx) * 60_000L
        val pi = pending(ctx)
        am.setInexactRepeating(AlarmManager.ELAPSED_REALTIME_WAKEUP,
            android.os.SystemClock.elapsedRealtime() + every, every, pi)
    }

    fun cancel(ctx: Context) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(pending(ctx))
    }

    private fun pending(ctx: Context): PendingIntent {
        val i = Intent(ctx, AlertReceiver::class.java)
        var flags = PendingIntent.FLAG_UPDATE_CURRENT
        if (Build.VERSION.SDK_INT >= 23) flags = flags or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(ctx, REQ, i, flags)
    }

    fun channel(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL) != null) return
        val ch = NotificationChannel(CHANNEL, "تنبيهات الشبكة", NotificationManager.IMPORTANCE_DEFAULT)
        ch.description = "الراوتر وقع، أو باقة مشترك قرّبت تخلص"
        nm.createNotificationChannel(ch)
    }

    fun notify(ctx: Context, id: Int, title: String, body: String) {
        channel(ctx)
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val open = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)
        var flags = PendingIntent.FLAG_UPDATE_CURRENT
        if (Build.VERSION.SDK_INT >= 23) flags = flags or PendingIntent.FLAG_IMMUTABLE
        val pi = PendingIntent.getActivity(ctx, id, open, flags)
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_signal)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        nm.notify(id, n)
    }
}
