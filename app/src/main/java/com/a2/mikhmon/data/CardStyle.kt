package com.a2.mikhmon.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Everything the shop can change about a printed card: logo, colours, wording,
 * which fields show, where the QR sits and how big the code is. Stored as JSON
 * in the app's private prefs so it survives restarts without a server.
 */
data class CardStyle(
    val logo: String = "",
    val brand: String = "2A",
    val accent: Int = 0xFFF0482B.toInt(),
    val ink: Int = 0xFF101720.toInt(),
    val bg: Int = 0xFFFFFFFF.toInt(),
    val networkText: String = "",
    val hintText: String = "امسح الكود أو اكتبه عند الدخول",
    val currency: String = "ج.م",
    val qr: String = "left",
    val showPackage: Boolean = true,
    val showPrice: Boolean = true,
    val showNetwork: Boolean = true,
    val showHint: Boolean = true,
    val showSerial: Boolean = false,
    val codeScale: Float = 1f,
    val dashedBorder: Boolean = true,
    /** "grid" is the normal card; "cafe" is the horizontal cafe ticket; "ticket" is the
     *  small shop ticket (name, price, code, data amount, support phone). */
    val layout: String = "grid",
    val cafeAr: String = "كافيه الارزاق",
    val cafeEn: String = "Coffee Shop",
    val stripColor: Int = 0xFFF2C230.toInt(),
    val showSocial: Boolean = true,
    val socials: String = "facebook,whatsapp,youtube,instagram,tiktok",
    val codeCharset: String = "clean",
    // ticket layout wording, all editable from the card design screen
    val ticketPriceLabel: String = "سعر الكارت",
    val ticketPriceUnit: String = "جنيه",
    val ticketDataLabel: String = "رقم الكارت",
    val ticketDataUnit: String = "ميجا",
    /** Written on the card when set; blank means "use the package". */
    val ticketPrice: String = "",
    val ticketData: String = "",
    val supportLine: String = "لتركيب السيستم والاستفسار",
    val supportPhone: String = "",
    val extraLine: String = "",
    // ticket look controls, all editable from the card design screen
    val ticketFont: String = "sans",
    val nameScale: Float = 1f,
    val borderColor: Int = 0xFF101720.toInt(),
    val borderWidth: Float = 1f,
    val padScale: Float = 1f,
    val logoPos: String = "right",
    val priceSide: String = "left",
    val dataSide: String = "right",
    val order: String = "code,support,extra",
    val showName: Boolean = true,
    val showCode: Boolean = true,
    val showSupport: Boolean = true,
    val showExtra: Boolean = true
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("logo", logo)
        put("brand", brand)
        put("accent", accent)
        put("ink", ink)
        put("bg", bg)
        put("networkText", networkText)
        put("hintText", hintText)
        put("currency", currency)
        put("qr", qr)
        put("showPackage", showPackage)
        put("showPrice", showPrice)
        put("showNetwork", showNetwork)
        put("showHint", showHint)
        put("showSerial", showSerial)
        put("codeScale", codeScale.toDouble())
        put("dashedBorder", dashedBorder)
        put("layout", layout)
        put("cafeAr", cafeAr)
        put("cafeEn", cafeEn)
        put("stripColor", stripColor)
        put("showSocial", showSocial)
        put("socials", socials)
        put("codeCharset", codeCharset)
        put("ticketPriceLabel", ticketPriceLabel)
        put("ticketPriceUnit", ticketPriceUnit)
        put("ticketDataLabel", ticketDataLabel)
        put("ticketDataUnit", ticketDataUnit)
        put("ticketPrice", ticketPrice)
        put("ticketData", ticketData)
        put("supportLine", supportLine)
        put("supportPhone", supportPhone)
        put("extraLine", extraLine)
        put("ticketFont", ticketFont)
        put("nameScale", nameScale.toDouble())
        put("borderColor", borderColor)
        put("borderWidth", borderWidth.toDouble())
        put("padScale", padScale.toDouble())
        put("logoPos", logoPos)
        put("priceSide", priceSide)
        put("dataSide", dataSide)
        put("order", order)
        put("showName", showName)
        put("showCode", showCode)
        put("showSupport", showSupport)
        put("showExtra", showExtra)
    }

    companion object {
        fun from(o: JSONObject, base: CardStyle = CardStyle()): CardStyle = CardStyle(
            logo = o.optString("logo", base.logo),
            brand = o.optString("brand", base.brand),
            accent = o.optInt("accent", base.accent),
            ink = o.optInt("ink", base.ink),
            bg = o.optInt("bg", base.bg),
            networkText = o.optString("networkText", base.networkText),
            hintText = o.optString("hintText", base.hintText),
            currency = o.optString("currency", base.currency),
            qr = o.optString("qr", base.qr),
            showPackage = o.optBoolean("showPackage", base.showPackage),
            showPrice = o.optBoolean("showPrice", base.showPrice),
            showNetwork = o.optBoolean("showNetwork", base.showNetwork),
            showHint = o.optBoolean("showHint", base.showHint),
            showSerial = o.optBoolean("showSerial", base.showSerial),
            codeScale = o.optDouble("codeScale", base.codeScale.toDouble()).toFloat(),
            dashedBorder = o.optBoolean("dashedBorder", base.dashedBorder),
            layout = o.optString("layout", base.layout),
            cafeAr = o.optString("cafeAr", base.cafeAr),
            cafeEn = o.optString("cafeEn", base.cafeEn),
            stripColor = o.optInt("stripColor", base.stripColor),
            showSocial = o.optBoolean("showSocial", base.showSocial),
            socials = o.optString("socials", base.socials),
            codeCharset = o.optString("codeCharset", base.codeCharset),
            ticketPriceLabel = o.optString("ticketPriceLabel", base.ticketPriceLabel),
            ticketPriceUnit = o.optString("ticketPriceUnit", base.ticketPriceUnit),
            ticketDataLabel = o.optString("ticketDataLabel", base.ticketDataLabel),
            ticketDataUnit = o.optString("ticketDataUnit", base.ticketDataUnit),
            ticketPrice = o.optString("ticketPrice", base.ticketPrice),
            ticketData = o.optString("ticketData", base.ticketData),
            supportLine = o.optString("supportLine", base.supportLine),
            supportPhone = o.optString("supportPhone", base.supportPhone),
            extraLine = o.optString("extraLine", base.extraLine),
            ticketFont = o.optString("ticketFont", base.ticketFont),
            nameScale = o.optDouble("nameScale", base.nameScale.toDouble()).toFloat(),
            borderColor = o.optInt("borderColor", base.borderColor),
            borderWidth = o.optDouble("borderWidth", base.borderWidth.toDouble()).toFloat(),
            padScale = o.optDouble("padScale", base.padScale.toDouble()).toFloat(),
            logoPos = o.optString("logoPos", base.logoPos),
            priceSide = o.optString("priceSide", base.priceSide),
            dataSide = o.optString("dataSide", base.dataSide),
            order = o.optString("order", base.order),
            showName = o.optBoolean("showName", base.showName),
            showCode = o.optBoolean("showCode", base.showCode),
            showSupport = o.optBoolean("showSupport", base.showSupport),
            showExtra = o.optBoolean("showExtra", base.showExtra)
        )
    }
}

/** Saved templates: a named card style the shop can switch back to. */
data class CardTemplate(val name: String, val style: CardStyle)

/** Four ready designs so the shop can pick a look without building one. */
object CardPresets {

    fun all(): List<CardTemplate> = listOf(
        CardTemplate(
            "كلاسيك",
            CardStyle()
        ),
        CardTemplate(
            "عصري",
            CardStyle(
                bg = 0xFFF4F1EB.toInt(),
                accent = 0xFF101720.toInt(),
                qr = "right",
                codeScale = 1.15f,
                dashedBorder = false,
                hintText = "امسح الـ QR أو اكتب الكود"
            )
        ),
        CardTemplate(
            "بسيط جدًا",
            CardStyle(
                accent = 0xFF101720.toInt(),
                showPackage = false,
                showHint = false,
                dashedBorder = false,
                codeScale = 1.25f,
                brand = ""
            )
        ),
        CardTemplate(
            "كافيه",
            CardStyle(
                layout = "cafe",
                qr = "hidden",
                codeScale = 1f,
                dashedBorder = false,
                stripColor = 0xFFF2C230.toInt(),
                accent = 0xFFD22B3F.toInt(),
                showPrice = true,
                showPackage = false,
                showSocial = true,
                codeCharset = "digits",
                cafeAr = "كافيه الارزاق",
                cafeEn = "Coffee Shop"
            )
        ),
        CardTemplate(
            "شيتش بيتش",
            CardStyle(
                layout = "ticket",
                qr = "hidden",
                dashedBorder = false,
                codeScale = 1f,
                codeCharset = "digits",
                cafeAr = "شيتش بيتش",
                cafeEn = "",
                showPrice = true,
                showPackage = true,
                showNetwork = false,
                showHint = false,
                showSocial = false,
                ticketPriceLabel = "سعر الكارت",
                ticketPriceUnit = "جنيه",
                ticketDataLabel = "رقم الكارت",
                ticketDataUnit = "ميجا",
                supportLine = "لتركيب السيستم والاستفسار",
                supportPhone = "",
                extraLine = "",
                ticketFont = "sans",
                borderColor = 0xFF101720.toInt(),
                borderWidth = 1f,
                padScale = 1f,
                logoPos = "right",
                priceSide = "left",
                dataSide = "right",
                order = "code,support,extra"
            )
        ),
        CardTemplate(
            "كارت صغير",
            CardStyle(
                qr = "bottom",
                codeScale = 0.85f,
                showNetwork = false,
                showSerial = true,
                accent = 0xFF1F8A5B.toInt(),
                hintText = ""
            )
        )
    )
}

object CardStyles {

    private const val KEY = "card_style_json"
    private const val TEMPLATES = "card_templates_json"

    fun current(ctx: Context): CardStyle {
        val raw = SecureStore.prefs(ctx).getString(KEY, null) ?: return CardStyle()
        return try {
            CardStyle.from(JSONObject(raw))
        } catch (e: Exception) {
            CardStyle()
        }
    }

    fun save(ctx: Context, style: CardStyle) {
        SecureStore.prefs(ctx).edit().putString(KEY, style.toJson().toString()).apply()
    }

    fun reset(ctx: Context) {
        SecureStore.prefs(ctx).edit().remove(KEY).apply()
    }

    /** Adds the four ready designs the first time the design screen opens. */
    fun ensurePresets(ctx: Context) {
        val existing = templates(ctx)
        if (existing.any { it.name == "كلاسيك" }) return
        saveTemplates(ctx, CardPresets.all() + existing)
    }

    fun templates(ctx: Context): List<CardTemplate> {
        val raw = SecureStore.prefs(ctx).getString(TEMPLATES, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                CardTemplate(o.optString("name"), CardStyle.from(o.getJSONObject("style")))
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun saveTemplates(ctx: Context, list: List<CardTemplate>) {
        val arr = JSONArray()
        for (t in list) {
            arr.put(JSONObject().put("name", t.name).put("style", t.style.toJson()))
        }
        SecureStore.prefs(ctx).edit().putString(TEMPLATES, arr.toString()).apply()
    }

    fun upsertTemplate(ctx: Context, name: String, style: CardStyle) {
        val list = templates(ctx).filter { it.name != name }.toMutableList()
        list.add(CardTemplate(name, style))
        saveTemplates(ctx, list)
    }

    fun deleteTemplate(ctx: Context, name: String) {
        saveTemplates(ctx, templates(ctx).filter { it.name != name })
    }

    /** Whole style as a portable JSON document for export/import between phones. */
    fun export(style: CardStyle): String =
        JSONObject().put("app", "2a-mikhmon").put("kind", "card-style").put("version", 1)
            .put("style", style.toJson()).toString(2)

    fun import(json: String): CardStyle? = try {
        val o = JSONObject(json)
        val s = if (o.has("style")) o.getJSONObject("style") else o
        CardStyle.from(s)
    } catch (e: Exception) {
        null
    }
}
