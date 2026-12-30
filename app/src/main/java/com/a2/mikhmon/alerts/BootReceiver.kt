package com.a2.mikhmon.alerts

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** A phone restart drops the alarm, so put the check back on its feet. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        if (Alerts.enabled(ctx)) Alerts.schedule(ctx)
    }
}
