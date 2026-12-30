package com.a2.mikhmon.data

import android.content.Context

/**
 * The pages the guest sees on the hotspot: one login page and the pages after it.
 * They are plain HTML with no outside files, so they work on old phones too.
 */
object HotspotPages {

    /** Files RouterOS needs in the hotspot folder, in upload order. */
    val files = listOf("login.html", "status.html", "alogin.html", "logout.html", "error.html")

    fun read(ctx: Context, name: String): String {
        val asset = if (name == "login.html") "hotspot/login.tpl.html" else "hotspot/$name"
        return ctx.assets.open(asset).bufferedReader().use { it.readText() }
    }

    /** login.html with the MD5 helper inlined and the owner's words filled in. */
    fun login(ctx: Context, theme: HotspotTheme = HotspotTheme.load(ctx)): String {
        val tpl = read(ctx, "login.html")
        val md5 = ctx.assets.open("hotspot/md5.js").bufferedReader().use { it.readText() }
        val logo = if (theme.logoImage.isNotBlank()) {
            "<img src=\"${theme.logoImage}\" style=\"max-width:52px;max-height:52px;display:block\" alt=\"\">"
        } else {
            escape(theme.logo) + "<i>.</i>"
        }
        return tpl
            .replace("<!--MD5-->", md5)
            .replace("{{CFG}}", theme.configJson())
            .replace("{{LOGO}}", logo)
            .replace("{{OVERRIDES}}", theme.overrides())
            .replace("{{PAPER}}", "#F4F1EB")
            .replace("{{INK}}", "#101720")
            .replace("{{SIGNAL}}", theme.accent)
            .replace("{{SIGNAL_DARK}}", theme.accentDark)
    }

    fun escape(s: String): String = s
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    fun all(ctx: Context, theme: HotspotTheme = HotspotTheme.load(ctx)): List<Pair<String, String>> =
        files.map { name ->
            name to if (name == "login.html") login(ctx, theme) else themed(read(ctx, name), theme)
        }

    /** The other pages keep their own layout; only the colours follow the theme. */
    fun themed(html: String, theme: HotspotTheme): String = html
        .replace("#F0482B", theme.accent)
        .replace("#C73A20", theme.accentDark)
        .replace("{{CFG}}", theme.configJson())
}
