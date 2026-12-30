package com.a2.mikhmon.data

import android.content.Context
import java.security.MessageDigest

/**
 * Local roles: owner, distributor, subscriber. PINs live only on this phone,
 * hashed, so the app works with no server. The store is keyed per role, which
 * leaves room for a router-per-cafe scope later without changing callers.
 */
enum class Role(val key: String, val label: String) {
    OWNER("owner", "مالك"),
    DISTRIBUTOR("distributor", "موزع"),
    USER("user", "مستخدم");

    companion object {
        fun of(key: String?): Role = values().firstOrNull { it.key == key } ?: OWNER
    }
}

data class Distributor(val name: String, val pinHash: String)

object Roles {

    private const val SALT = "a2-hotspot-roles"

    private fun hash(pin: String): String =
        MessageDigest.getInstance("SHA-256").digest((SALT + pin).toByteArray())
            .joinToString("") { "%02x".format(it) }

    fun hasPin(ctx: Context, role: Role): Boolean =
        SecureStore.prefs(ctx).getString("pin_${role.key}", null)?.isNotBlank() == true

    fun setPin(ctx: Context, role: Role, pin: String) {
        SecureStore.prefs(ctx).edit().putString("pin_${role.key}", hash(pin)).apply()
    }

    fun clearPin(ctx: Context, role: Role) {
        SecureStore.prefs(ctx).edit().remove("pin_${role.key}").apply()
    }

    fun check(ctx: Context, role: Role, pin: String): Boolean {
        val stored = SecureStore.prefs(ctx).getString("pin_${role.key}", null) ?: return true
        return stored == hash(pin)
    }

    fun distributors(ctx: Context): List<Distributor> {
        val raw = SecureStore.prefs(ctx).getString("distributors", null) ?: return emptyList()
        return try {
            val arr = org.json.JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Distributor(o.optString("name"), o.optString("pin"))
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun saveDistributors(ctx: Context, list: List<Distributor>) {
        val arr = org.json.JSONArray()
        for (d in list) arr.put(org.json.JSONObject().put("name", d.name).put("pin", d.pinHash))
        SecureStore.prefs(ctx).edit().putString("distributors", arr.toString()).apply()
    }

    fun addDistributor(ctx: Context, name: String, pin: String) {
        val list = distributors(ctx).filter { it.name != name }.toMutableList()
        list.add(Distributor(name, hash(pin)))
        saveDistributors(ctx, list)
    }

    fun removeDistributor(ctx: Context, name: String) {
        saveDistributors(ctx, distributors(ctx).filter { it.name != name })
    }

    fun checkDistributor(ctx: Context, name: String, pin: String): Boolean =
        distributors(ctx).any { it.name == name && it.pinHash == hash(pin) }
}

/** Who is using the app right now. */
object Session {

    var role: Role = Role.OWNER
    var actor: String = "المالك"

    fun init(ctx: Context) {
        val p = SecureStore.prefs(ctx)
        role = Role.of(p.getString("session_role", Role.OWNER.key))
        actor = p.getString("session_actor", "المالك") ?: "المالك"
        // Nobody has set a PIN yet: the phone belongs to the owner.
        if (!Roles.hasPin(ctx, Role.OWNER) && Roles.distributors(ctx).isEmpty()) {
            role = Role.OWNER
            actor = "المالك"
        }
    }

    fun set(ctx: Context, role: Role, actor: String) {
        this.role = role
        this.actor = actor
        SecureStore.prefs(ctx).edit()
            .putString("session_role", role.key)
            .putString("session_actor", actor)
            .apply()
    }

    val isOwner: Boolean get() = role == Role.OWNER
    val canIssue: Boolean get() = role == Role.OWNER
    val canSell: Boolean get() = role == Role.OWNER || role == Role.DISTRIBUTOR
    val seesMoney: Boolean get() = role != Role.USER
    val canManage: Boolean get() = role == Role.OWNER
}
