package com.a2.mikhmon.data

import android.content.Context
import org.json.JSONObject

/**
 * What the owner can change on the guest login page: the words, the logo and
 * the accent colour, plus which fields the guest sees. Stored on the phone.
 */
data class HotspotTheme(
    val titleAr: String = "ادخل على الشبكة",
    val titleEn: String = "Connect to the network",
    val subAr: String = "اكتب كود الكارت اللي اشتريته، أو بيانات حسابك.",
    val subEn: String = "Enter the card code you bought, or your account details.",
    val goAr: String = "دخول",
    val goEn: String = "Connect",
    val statusAr: String = "المتبقي من باقتي",
    val statusEn: String = "What is left on my plan",
    val logo: String = "2A",
    val logoImage: String = "",
    val accent: String = "#F0482B",
    val accentDark: String = "#C73A20",
    val showCode: Boolean = true,
    val showUser: Boolean = true,
    val showStatus: Boolean = true,
    val whatsapp: String = "",
    val lowMb: Int = 100
) {

    fun modes(): List<String> {
        val list = ArrayList<String>()
        if (showCode) list.add("code")
        if (showUser) list.add("user")
        return if (list.isEmpty()) listOf("code") else list
    }

    fun configJson(): String {
        val o = JSONObject()
        o.put("titleAr", titleAr).put("titleEn", titleEn)
        o.put("subAr", subAr).put("subEn", subEn)
        o.put("goAr", goAr).put("goEn", goEn)
        o.put("statusAr", statusAr).put("statusEn", statusEn)
        o.put("logo", logo).put("logoImage", logoImage)
        o.put("status", showStatus)
        o.put("whatsapp", whatsapp).put("lowMb", lowMb)
        val m = org.json.JSONArray()
        for (x in modes()) m.put(x)
        o.put("modes", m)
        return o.toString()
    }

    fun overrides(): String = """
<style>
html,body{background:#F4F1EB;}
.brand{background:#101720;color:#fff;}
.brand i{color:$accent;}
.tab.on{color:#101720;border-bottom:2px solid $accent;}
input.inp:focus{border-color:$accent;}
.btn{background:$accent;}
.btn:active{background:$accentDark;}
.foot a{border-bottom:1px solid $accent;}
</style>
"""

    companion object {
        private const val KEY = "hotspot_theme"

        fun load(ctx: Context): HotspotTheme {
            val raw = SecureStore.prefs(ctx).getString(KEY, null) ?: return HotspotTheme()
            return try {
                val o = JSONObject(raw)
                HotspotTheme(
                    titleAr = o.optString("titleAr", "ادخل على الشبكة"),
                    titleEn = o.optString("titleEn", "Connect to the network"),
                    subAr = o.optString("subAr", ""),
                    subEn = o.optString("subEn", ""),
                    goAr = o.optString("goAr", "دخول"),
                    goEn = o.optString("goEn", "Connect"),
                    statusAr = o.optString("statusAr", "المتبقي من باقتي"),
                    statusEn = o.optString("statusEn", "What is left on my plan"),
                    logo = o.optString("logo", "2A"),
                    logoImage = o.optString("logoImage", ""),
                    accent = o.optString("accent", "#F0482B"),
                    accentDark = o.optString("accentDark", "#C73A20"),
                    showCode = o.optBoolean("showCode", true),
                    showUser = o.optBoolean("showUser", true),
                    showStatus = o.optBoolean("showStatus", true),
                    whatsapp = o.optString("whatsapp", ""),
                    lowMb = o.optInt("lowMb", 100)
                )
            } catch (e: Exception) {
                HotspotTheme()
            }
        }

        fun save(ctx: Context, t: HotspotTheme) {
            val o = JSONObject()
            o.put("titleAr", t.titleAr).put("titleEn", t.titleEn)
            o.put("subAr", t.subAr).put("subEn", t.subEn)
            o.put("goAr", t.goAr).put("goEn", t.goEn)
            o.put("statusAr", t.statusAr).put("statusEn", t.statusEn)
            o.put("logo", t.logo).put("logoImage", t.logoImage)
            o.put("accent", t.accent).put("accentDark", t.accentDark)
            o.put("showCode", t.showCode).put("showUser", t.showUser).put("showStatus", t.showStatus)
            o.put("whatsapp", t.whatsapp).put("lowMb", t.lowMb)
            SecureStore.prefs(ctx).edit().putString(KEY, o.toString()).apply()
        }

        /** Accent colours offered in the editor, with their pressed shade. */
        val accents = listOf(
            Triple("#F0482B", "#C73A20", "برتقالي"),
            Triple("#0C7A56", "#0A5C41", "أخضر"),
            Triple("#1F5FA8", "#17497F", "أزرق"),
            Triple("#101720", "#000000", "أسود")
        )
    }
}
