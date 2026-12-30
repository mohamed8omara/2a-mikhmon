package com.a2.mikhmon.router

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.Closeable
import java.net.InetSocketAddress
import java.net.Socket
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.X509TrustManager

class RouterOsException(message: String) : Exception(message)

data class RouterConfig(
    val host: String,
    val port: Int,
    val user: String,
    val password: String,
    val pin: String? = null,
    val caDer: ByteArray? = null
)

data class ConnectResult(
    val identity: String,
    val version: String,
    val board: String,
    val latencyMs: Long
)

/**
 * Minimal RouterOS API client (the same wire protocol WinBox and Mikhmon use):
 * length-prefixed words grouped into sentences, terminated by a zero-length word.
 * Works over plain TCP (8728) or TLS with certificate pinning (8729).
 */
class RouterOsClient(private val cfg: RouterConfig) : Closeable {

    private lateinit var socket: Socket
    private lateinit var input: BufferedInputStream
    private lateinit var output: BufferedOutputStream

    fun connect(timeoutMs: Int = 7000) {
        val raw = Socket()
        raw.tcpNoDelay = true
        raw.connect(InetSocketAddress(cfg.host, cfg.port), timeoutMs)
        raw.soTimeout = 9000

        socket = if (cfg.port == 8729) {
            val pin = cfg.pin?.let { normalizePin(it) }
            val trust: X509TrustManager = when {
                !pin.isNullOrEmpty() -> PinnedTrust(pin)
                cfg.caDer != null -> CaTrust(cfg.caDer)
                else -> throw RouterOsException("محتاج بصمة شهادة أو ملف CA عشان نتصل على 8729")
            }
            val ctx = SSLContext.getInstance("TLS")
            ctx.init(null, arrayOf(trust), SecureRandom())
            val factory = ctx.socketFactory as SSLSocketFactory
            val ssl = factory.createSocket(raw, cfg.host, cfg.port, true) as SSLSocket
            ssl.soTimeout = 9000
            ssl.startHandshake()
            ssl
        } else {
            raw
        }
        input = BufferedInputStream(socket.getInputStream())
        output = BufferedOutputStream(socket.getOutputStream())
        login()
    }

    private fun login() {
        // Modern RouterOS (6.43+) accepts a plain login sentence.
        val plain = send(listOf("/login", "=name=${cfg.user}", "=password=${cfg.password}"))
        if (plain.any { it.containsKey("trap") }) {
            // Older versions answer with a challenge instead.
            val first = send(listOf("/login", "=name=${cfg.user}"))
            val challenge = first.firstOrNull()?.get("ret")
            if (challenge != null && challenge.length >= 32) {
                // The router sends the challenge as hex; MD5 needs the raw 16 bytes.
                val challengeBytes = ByteArray(challenge.length / 2)
                for (i in challengeBytes.indices) {
                    val hi = Character.digit(challenge[i * 2], 16)
                    val lo = Character.digit(challenge[i * 2 + 1], 16)
                    if (hi < 0 || lo < 0) throw RouterOsException("challenge غير مفهوم من الراوتر")
                    challengeBytes[i] = ((hi shl 4) or lo).toByte()
                }
                val md5 = MessageDigest.getInstance("MD5")
                md5.update(byteArrayOf(0))
                md5.update(cfg.password.toByteArray(Charsets.UTF_8))
                md5.update(challengeBytes)
                val response = md5.digest().joinToString("") { "%02x".format(it) }
                val second = send(listOf("/login", "=name=${cfg.user}", "=response=00$response"))
                if (second.any { it.containsKey("trap") }) {
                    throw RouterOsException("المستخدم أو كلمة المرور غلط")
                }
            } else {
                val msg = plain.firstOrNull { it.containsKey("trap") }?.get("message") ?: "فشل تسجيل الدخول"
                throw RouterOsException(msg)
            }
        }
    }

    fun probe(): ConnectResult {
        val started = System.currentTimeMillis()
        val id = command("/system/identity/print").firstOrNull().orEmpty()
        val res = command("/system/resource/print").firstOrNull().orEmpty()
        val latency = System.currentTimeMillis() - started
        return ConnectResult(
            identity = id["name"] ?: "راوتر",
            version = res["version"] ?: "?",
            board = res["board-name"] ?: "",
            latencyMs = latency
        )
    }

    fun command(vararg words: String): List<Map<String, String>> = send(words.toList())

    private fun send(words: List<String>): List<Map<String, String>> {
        writeSentence(words)
        val rows = ArrayList<Map<String, String>>()
        while (true) {
            val sentence = readSentence() ?: throw RouterOsException("الراوتر قطع الاتصال")
            when {
                sentence.containsKey("re") -> rows.add(sentence)
                sentence.containsKey("done") -> return rows
                sentence.containsKey("trap") -> {
                    val msg = sentence["message"] ?: "خطأ من الراوتر"
                    throw RouterOsException(msg)
                }
                sentence.containsKey("fatal") -> throw RouterOsException(sentence["message"] ?: "خطأ فادح من الراوتر")
            }
        }
    }

    private fun writeSentence(words: List<String>) {
        for (w in words) writeWord(w)
        output.write(0)
        output.flush()
    }

    private fun writeWord(value: String) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        val len = bytes.size
        when {
            len < 0x80 -> output.write(len)
            len < 0x4000 -> {
                output.write(0x80 or (len shr 8))
                output.write(len and 0xFF)
            }
            len < 0x200000 -> {
                output.write(0xC0 or (len shr 16))
                output.write((len shr 8) and 0xFF)
                output.write(len and 0xFF)
            }
            len < 0x10000000 -> {
                output.write(0xE0 or (len shr 24))
                output.write((len shr 16) and 0xFF)
                output.write((len shr 8) and 0xFF)
                output.write(len and 0xFF)
            }
            else -> {
                output.write(0xF0)
                output.write((len shr 24) and 0xFF)
                output.write((len shr 16) and 0xFF)
                output.write((len shr 8) and 0xFF)
                output.write(len and 0xFF)
            }
        }
        output.write(bytes)
    }

    /** Returns null when the sentence ends (zero-length word). */
    private fun readWord(): String? {
        val first = input.read()
        if (first < 0) throw RouterOsException("الراوتر قطع الاتصال")
        val len = when {
            first and 0x80 == 0x00 -> first
            first and 0xC0 == 0x80 -> ((first and 0x3F) shl 8) or input.read()
            first and 0xE0 == 0xC0 -> ((first and 0x1F) shl 16) or (input.read() shl 8) or input.read()
            first and 0xF0 == 0xE0 -> ((first and 0x0F) shl 24) or (input.read() shl 16) or (input.read() shl 8) or input.read()
            else -> throw RouterOsException("رد غير مفهوم من الراوتر")
        }
        if (len == 0) return null
        val buf = ByteArray(len)
        var off = 0
        while (off < len) {
            val r = input.read(buf, off, len - off)
            if (r < 0) throw RouterOsException("الراوتر قطع الاتصال")
            off += r
        }
        return String(buf, Charsets.UTF_8)
    }

    private fun readSentence(): Map<String, String>? {
        val map = LinkedHashMap<String, String>()
        while (true) {
            val w = readWord() ?: return map
            when {
                w == "!re" -> map["re"] = ""
                w == "!done" -> map["done"] = ""
                w == "!trap" -> map["trap"] = ""
                w == "!fatal" -> map["fatal"] = ""
                w.startsWith("=") -> {
                    val i = w.indexOf('=', 1)
                    if (i > 0) map[w.substring(1, i)] = w.substring(i + 1) else map[w.substring(1)] = ""
                }
            }
        }
    }

    override fun close() {
        try {
            socket.close()
        } catch (_: Exception) {
        }
    }

    private class PinnedTrust(private val expected: String) : X509TrustManager {
        override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {
            throw CertificateException("client certs not used")
        }

        override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
            val leaf = chain?.firstOrNull() ?: throw CertificateException("مفيش شهادة من الراوتر")
            val digest = MessageDigest.getInstance("SHA-256").digest(leaf.encoded)
            val actual = digest.joinToString("") { "%02x".format(it) }
            if (actual != expected) {
                throw CertificateException("بصمة الشهادة مش مطابقة")
            }
        }

        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
    }

    private class CaTrust(private val der: ByteArray) : X509TrustManager {
        private val ca: X509Certificate =
            java.security.cert.CertificateFactory.getInstance("X.509")
                .generateCertificate(der.inputStream()) as X509Certificate

        override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {
            throw CertificateException("client certs not used")
        }

        override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
            val leaf = chain?.firstOrNull() ?: throw CertificateException("مفيش شهادة من الراوتر")
            try {
                leaf.verify(ca.publicKey)
            } catch (e: Exception) {
                throw CertificateException("الشهادة مش موقعة من الـCA اللي اخترته")
            }
        }

        override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf(ca)
    }

    companion object {
        fun normalizePin(value: String): String =
            value.lowercase().replace(":", "").replace(" ", "").trim()
    }
}
