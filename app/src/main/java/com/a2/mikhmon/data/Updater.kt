package com.a2.mikhmon.data

import org.json.JSONArray

/**
 * Looks for a newer build on the project's GitHub releases.
 *
 * The list endpoint is used on purpose: every build is published as a
 * pre-release, and /releases/latest ignores pre-releases, so it would always
 * answer "nothing newer".
 */
object Updater {

    private const val LIST = "https://api.github.com/repos/mohamed8omara/2a-mikhmon/releases?per_page=20"

    data class Release(val tag: String, val name: String, val notes: String, val apkUrl: String, val code: Int)

    fun versionCode(text: String): Int {
        val clean = text.trim().removePrefix("v").removePrefix("V")
        val parts = clean.split(".", "-")
        val major = parts.getOrNull(0)?.toIntOrNull() ?: return 0
        val minor = parts.getOrNull(1)?.toIntOrNull() ?: 0
        val patch = parts.getOrNull(2)?.toIntOrNull() ?: 0
        return major * 10_000 + minor * 100 + patch
    }

    /** Blocking: call it off the main thread. Returns the newest release, or null. */
    fun newest(): Release? {
        val conn = java.net.URL(LIST).openConnection() as java.net.HttpURLConnection
        conn.connectTimeout = 8000
        conn.readTimeout = 8000
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        conn.setRequestProperty("User-Agent", "a2-hotspot-android")
        try {
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val arr = JSONArray(body)
            var best: Release? = null
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                if (o.optBoolean("draft", false)) continue
                val tag = o.optString("tag_name", "")
                val assets = o.optJSONArray("assets")
                var apk = ""
                if (assets != null) {
                    for (j in 0 until assets.length()) {
                        val a = assets.getJSONObject(j)
                        val n = a.optString("name", "")
                        if (n.endsWith(".apk")) {
                            apk = a.optString("browser_download_url", "")
                            break
                        }
                    }
                }
                if (apk.isBlank()) continue
                val release = Release(
                    tag = tag,
                    name = o.optString("name", tag),
                    notes = o.optString("body", ""),
                    apkUrl = apk,
                    code = versionCode(tag)
                )
                if (best == null || release.code > best!!.code) best = release
            }
            return best
        } finally {
            conn.disconnect()
        }
    }

    /** Downloads the APK into the app cache. Blocking: call it off the main thread. */
    fun download(url: String, dest: java.io.File, onProgress: (Int) -> Unit = {}): java.io.File {
        dest.parentFile?.mkdirs()
        val conn = java.net.URL(url).openConnection() as java.net.HttpURLConnection
        conn.connectTimeout = 10000
        conn.readTimeout = 20000
        conn.setRequestProperty("User-Agent", "a2-hotspot-android")
        conn.instanceFollowRedirects = true
        try {
            if (conn.responseCode !in 200..299) throw java.io.IOException("HTTP ${conn.responseCode}")
            val total = conn.contentLength
            conn.inputStream.use { input ->
                java.io.FileOutputStream(dest).use { out ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    var last = -1
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        done += n
                        if (total > 0) {
                            val pct = (done * 100 / total).toInt()
                            if (pct != last) {
                                last = pct
                                onProgress(pct)
                            }
                        }
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
        return dest
    }

    /**
     * An update must be signed by the same key as the installed app, otherwise
     * Android would refuse it anyway and the download is not ours to install.
     */
    fun sameSignature(ctx: android.content.Context, file: java.io.File): Boolean {
        val pm = ctx.packageManager
        val archive = pm.getPackageArchiveInfo(file.absolutePath, android.content.pm.PackageManager.GET_SIGNATURES)
            ?: return false
        val theirs = archive.signatures ?: return false
        val mine = try {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(ctx.packageName, android.content.pm.PackageManager.GET_SIGNATURES).signatures
        } catch (e: Exception) {
            null
        } ?: return false
        if (theirs.size != mine.size) return false
        for (i in theirs.indices) {
            if (!theirs[i].toCharsString().equals(mine[i].toCharsString())) return false
        }
        return true
    }

    /** True when [release] is newer than what is installed. */
    fun isNewer(release: Release?, installedVersion: String): Boolean =
        release != null && release.code > versionCode(installedVersion)
}
