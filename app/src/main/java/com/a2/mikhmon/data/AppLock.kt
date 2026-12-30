package com.a2.mikhmon.data

import android.content.Context

/**
 * Optional lock at app open. Off by default: nothing is enforced until the
 * owner turns it on in Settings, and turning it off drops the lock at once.
 */
object AppLock {

    /** True while this process has been opened with the PIN. */
    private var unlocked = false

    fun enabled(ctx: Context): Boolean = SecureStore.prefs(ctx).getBoolean("app_lock", false)

    fun setEnabled(ctx: Context, on: Boolean) {
        SecureStore.prefs(ctx).edit().putBoolean("app_lock", on).apply()
        unlocked = !on
    }

    /** Lock asks for the owner PIN only when it is on and an owner PIN exists. */
    fun needsUnlock(ctx: Context): Boolean =
        enabled(ctx) && !unlocked && Roles.hasPin(ctx, Role.OWNER)

    fun verify(ctx: Context, pin: String): Boolean =
        Roles.hasPin(ctx, Role.OWNER) && Roles.check(ctx, Role.OWNER, pin)

    fun unlock() {
        unlocked = true
    }

    /** Called when the app leaves the foreground, so the next open asks again. */
    fun lock() {
        unlocked = false
    }
}
