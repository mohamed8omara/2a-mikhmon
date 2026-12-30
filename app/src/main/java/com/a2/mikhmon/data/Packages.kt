package com.a2.mikhmon.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** A package is the unit the shop sells: data cap, time cap, price, speed. */
data class Pkg(
    val id: String,
    val profile: String,
    val name: String,
    val bytes: Long,
    val uptime: String,
    val price: Int,
    val rateLimit: String = "2M/2M"
) {
    /** "1 جيجا / 3 ساعات" for lists, or just the name when it is custom. */
    val label: String get() = if (name.isNotBlank()) name else "${dataLabel()} / ${timeLabel()}"

    fun dataLabel(): String = when {
        bytes >= 1_000_000_000L -> "${bytes / 1_000_000_000} جيجا"
        bytes >= 1_000_000L -> "${bytes / 1_000_000} ميجا"
        else -> "بدون حد"
    }

    fun timeLabel(): String = when (uptime) {
        "1h" -> "ساعة"
        "2h" -> "ساعتين"
        "3h" -> "3 ساعات"
        "6h" -> "6 ساعات"
        "12h" -> "12 ساعة"
        "1d" -> "يوم"
        "7d" -> "أسبوع"
        "30d" -> "شهر"
        else -> uptime
    }
}

object Packages {

    private const val KEY = "packages_json"

    private fun defaults(): List<Pkg> = listOf(
        Pkg("p500", "hs-500m-2h", "500 ميجا / ساعتين", 500_000_000L, "2h", 5),
        Pkg("p1g", "hs-1g-3h", "1 جيجا / 3 ساعات", 1_000_000_000L, "3h", 10)
    )

    private var list: List<Pkg> = defaults()

    fun init(ctx: Context) {
        val raw = SecureStore.prefs(ctx).getString(KEY, null) ?: return
        try {
            val arr = JSONArray(raw)
            val parsed = ArrayList<Pkg>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                parsed.add(
                    Pkg(
                        id = o.optString("id"),
                        profile = o.optString("profile"),
                        name = o.optString("name"),
                        bytes = o.optLong("bytes"),
                        uptime = o.optString("uptime", "3h"),
                        price = o.optInt("price"),
                        rateLimit = o.optString("rate", "2M/2M")
                    )
                )
            }
            if (parsed.isNotEmpty()) list = parsed
        } catch (_: Exception) {
        }
    }

    fun all(): List<Pkg> = list

    fun save(ctx: Context, items: List<Pkg>) {
        list = items
        val arr = JSONArray()
        for (p in items) {
            arr.put(
                JSONObject()
                    .put("id", p.id)
                    .put("profile", p.profile)
                    .put("name", p.name)
                    .put("bytes", p.bytes)
                    .put("uptime", p.uptime)
                    .put("price", p.price)
                    .put("rate", p.rateLimit)
            )
        }
        SecureStore.prefs(ctx).edit().putString(KEY, arr.toString()).apply()
    }

    fun byId(id: String?): Pkg = list.firstOrNull { it.id == id } ?: list.first()

    fun byBytes(bytes: Long): Pkg? = list.firstOrNull { it.bytes == bytes }

    fun newId(): String = "p" + System.currentTimeMillis().toString().takeLast(6)
}
