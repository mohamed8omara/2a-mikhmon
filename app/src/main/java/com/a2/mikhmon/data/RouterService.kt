package com.a2.mikhmon.data

import com.a2.mikhmon.router.RouterConfig
import com.a2.mikhmon.router.RouterOsClient
import com.a2.mikhmon.util.Fmt
import java.util.Locale

/** One subscriber as the router sees it right now. */
data class SubscriberDetail(
    val code: String,
    val profile: String,
    val limitBytes: Long,
    val usedBytes: Long,
    val uptimeLeftSec: Long,
    val disabled: Boolean,
    val online: Boolean,
    val devices: List<SubDevice>
)

data class SubDevice(val address: String, val mac: String, val uptime: String)

/** What the card screens need from a router, real or simulated. */
interface RouterService : AutoCloseable {
    fun subscriber(code: String): SubscriberDetail?
    fun listCards(): List<CardItem>
    fun createBatch(pkg: Pkg, codes: List<String>, onProgress: (done: Int) -> Unit): Int
    fun setDisabled(code: String, disabled: Boolean)
    fun remove(code: String)
    fun extend(code: String, currentLimit: Long, addBytes: Long)
    fun isDemo(): Boolean
}

class RealRouterService(private val cfg: RouterConfig) : RouterService {

    private val client = RouterOsClient(cfg)

    private fun ensureConnected() {
        if (!connected) {
            client.connect()
            connected = true
        }
    }

    private var connected = false

    private fun ensureProfile(pkg: Pkg) {
        val found = client.command("/ip/hotspot/user/profile/print", "?name=${pkg.profile}")
        if (found.isEmpty()) {
            client.command(
                "/ip/hotspot/user/profile/add",
                "=name=${pkg.profile}",
                "=rate-limit=2M/2M",
                "=shared-users=1"
            )
        }
    }

    override fun listCards(): List<CardItem> {
        ensureConnected()
        val rows = client.command(
            "/ip/hotspot/user/print",
            "=.proplist=name,uptime,limit-bytes-total,bytes-in,bytes-out,disabled"
        )
        return rows.mapNotNull { r ->
            val name = r["name"] ?: return@mapNotNull null
            val limit = Fmt.long(r["limit-bytes-total"])
            CardItem(
                code = name,
                pkg = Packages.byBytes(limit),
                usedBytes = Fmt.long(r["bytes-in"]) + Fmt.long(r["bytes-out"]),
                limitBytes = limit,
                disabled = r["disabled"] == "true"
            )
        }.sortedBy { it.code }
    }

    override fun createBatch(pkg: Pkg, codes: List<String>, onProgress: (Int) -> Unit): Int {
        ensureConnected()
        ensureProfile(pkg)
        var done = 0
        for (code in codes) {
            client.command(
                "/ip/hotspot/user/add",
                "=name=$code",
                "=password=$code",
                "=profile=${pkg.profile}",
                "=limit-bytes-total=${pkg.bytes}",
                "=limit-uptime=${pkg.uptime}",
                "=comment=2A"
            )
            done++
            onProgress(done)
        }
        return done
    }

    override fun setDisabled(code: String, disabled: Boolean) {
        ensureConnected()
        val verb = if (disabled) "disable" else "enable"
        client.command("/ip/hotspot/user/$verb", "=numbers=$code")
    }

    override fun remove(code: String) {
        ensureConnected()
        client.command("/ip/hotspot/user/remove", "=numbers=$code")
    }

    override fun extend(code: String, currentLimit: Long, addBytes: Long) {
        ensureConnected()
        client.command("/ip/hotspot/user/set", "=numbers=$code", "=limit-bytes-total=${currentLimit + addBytes}")
    }

    override fun subscriber(code: String): SubscriberDetail? {
        ensureConnected()
        val row = client.command("/ip/hotspot/user/print", "?name=$code").firstOrNull() ?: return null
        val profile = row["profile"] ?: ""
        val limitBytes = row["limit-bytes-total"]?.toLongOrNull() ?: 0L
        val used = (row["bytes-in"]?.toLongOrNull() ?: 0L) + (row["bytes-out"]?.toLongOrNull() ?: 0L)
        val limitUp = parseTime(row["limit-uptime"] ?: "")
        val up = parseTime(row["uptime"] ?: "")
        val left = if (limitUp > 0) (limitUp - up).coerceAtLeast(0) else 0
        val devices = try {
            client.command("/ip/hotspot/active/print", "?user=$code").map {
                SubDevice(it["address"] ?: "", it["mac-address"] ?: "", it["uptime"] ?: "")
            }
        } catch (e: Exception) {
            emptyList()
        }
        return SubscriberDetail(
            code = code,
            profile = profile,
            limitBytes = limitBytes,
            usedBytes = used,
            uptimeLeftSec = left,
            disabled = row["disabled"] == "true",
            online = devices.isNotEmpty(),
            devices = devices
        )
    }

    override fun isDemo() = false

    override fun close() {
        if (connected) client.close()
    }
}

/** Stand-in router so the whole flow can be used and screenshotted without hardware. */
class DemoRouterService : RouterService {

    private val cards = ArrayList<CardItem>()

    init {
        cards.add(CardItem("7K4M9QP2", Packages.all()[1], 620_000_000, 1_000_000_000, false))
        cards.add(CardItem("H3TR8WXD", Packages.all()[0], 310_000_000, 500_000_000, false))
        cards.add(CardItem("9C2YV6NB", Packages.all()[1], 80_000_000, 1_000_000_000, false))
        cards.add(CardItem("P7XW2MKD", Packages.all()[0], 0, 500_000_000, false))
        cards.add(CardItem("Q4NB6TRZ", Packages.all()[1], 0, 1_000_000_000, false))
        cards.add(CardItem("M2JK8YWF", Packages.all()[0], 500_000_000, 500_000_000, false))
        cards.add(CardItem("R9TD3XPN", Packages.all()[1], 1_000_000_000, 1_000_000_000, true))
    }

    override fun listCards(): List<CardItem> = cards.sortedBy { it.code }

    override fun createBatch(pkg: Pkg, codes: List<String>, onProgress: (Int) -> Unit): Int {
        var done = 0
        for (code in codes) {
            cards.add(CardItem(code, pkg, 0, pkg.bytes, false))
            done++
            onProgress(done)
            try {
                Thread.sleep(40)
            } catch (_: InterruptedException) {
            }
        }
        return done
    }

    override fun setDisabled(code: String, disabled: Boolean) {
        val i = cards.indexOfFirst { it.code == code }
        if (i >= 0) cards[i] = cards[i].copy(disabled = disabled)
    }

    override fun remove(code: String) {
        cards.removeAll { it.code == code }
    }

    override fun extend(code: String, currentLimit: Long, addBytes: Long) {
        val i = cards.indexOfFirst { it.code == code }
        if (i >= 0) cards[i] = cards[i].copy(limitBytes = currentLimit + addBytes)
    }

    override fun subscriber(code: String): SubscriberDetail? {
        val card = cards.firstOrNull { it.code == code } ?: return null
        val used = card.usedBytes.coerceAtLeast(if (card.state == CardState.NEW) 0L else 320_000_000L)
        return SubscriberDetail(
            code = code,
            profile = card.pkg?.profile ?: "hs-demo",
            limitBytes = card.limitBytes,
            usedBytes = used,
            uptimeLeftSec = if (card.state == CardState.NEW) 0L else 5_400L,
            disabled = card.disabled,
            online = card.state == CardState.USED,
            devices = if (card.state == CardState.USED) {
                listOf(SubDevice("192.168.88.24", "A4:2B:8C:11:22:33", "41m"))
            } else {
                emptyList()
            }
        )
    }

    override fun isDemo() = true

    override fun close() {}
}

/** RouterOS prints times as 1h30m5s. */
fun parseTime(value: String): Long {
    var total = 0L
    var num = StringBuilder()
    for (ch in value) {
        if (ch.isDigit()) {
            num.append(ch)
        } else {
            val n = num.toString().toLongOrNull() ?: 0L
            when (ch) {
                'w' -> total += n * 604_800L
                'd' -> total += n * 86_400L
                'h' -> total += n * 3_600L
                'm' -> total += n * 60L
                's' -> total += n
            }
            num = StringBuilder()
        }
    }
    return total
}

object RouterSession {
    fun from(host: String, port: Int, user: String, pass: String, pin: String?, ca: ByteArray?, demo: Boolean): RouterService =
        if (demo) DemoRouterService() else RealRouterService(RouterConfig(host, port, user, pass, pin, ca))

    fun label(card: CardItem): String {
        val pkg = card.pkg
        if (pkg != null) return pkg.label
        return Fmt.packageLabel(card.limitBytes)
    }

    fun remaining(card: CardItem): String {
        val left = (card.limitBytes - card.usedBytes).coerceAtLeast(0)
        return String.format(Locale.US, "%s", Fmt.bytes(left))
    }

    /** Value and unit split so RTL keeps the number readable. */
    fun remainingParts(card: CardItem): Pair<String, String> {
        val left = (card.limitBytes - card.usedBytes).coerceAtLeast(0)
        return if (left >= 950_000_000L) {
            String.format(Locale.US, "%.2f", left / 1_000_000_000.0) to "جيجا فاضل"
        } else {
            (left / 1_000_000L).toString() to "ميجا فاضل"
        }
    }
}
