package com.a2.mikhmon.data

import android.content.Context
import com.a2.mikhmon.router.RouterConfig
import com.a2.mikhmon.router.RouterOsClient
import com.a2.mikhmon.util.Fmt
import java.util.Locale

data class ActiveRow(
    val code: String,
    val meta: String,
    val end: String,
    val endCap: String
)

data class Snapshot(
    val routerName: String,
    val subtitle: String,
    val online: Boolean,
    val revenue: Int,
    val deltaText: String?,
    val active: Int,
    val capacity: Int,
    val stock: Int,
    val cpu: Int,
    val mem: Int,
    val rows: List<ActiveRow>,
    val latencyMs: Long
)

object HotspotRepository {

    fun load(ctx: Context, cfg: RouterConfig, capacity: Int): Snapshot {
        val db = CardDb(ctx)
        RouterOsClient(cfg).use { client ->
            client.connect()
            val started = System.currentTimeMillis()
            val identity = client.command("/system/identity/print").firstOrNull().orEmpty()
            val resource = client.command("/system/resource/print").firstOrNull().orEmpty()
            val latency = System.currentTimeMillis() - started

            val users = client.command(
                "/ip/hotspot/user/print",
                "=.proplist=name,uptime,limit-bytes-total,limit-uptime,bytes-in,bytes-out,disabled"
            )
            val active = client.command(
                "/ip/hotspot/active/print",
                "=.proplist=user,address,uptime,bytes-in,bytes-out"
            )

            val today = CardDb.today()
            var stock = 0
            val byName = HashMap<String, Map<String, String>>()
            for (u in users) {
                val name = u["name"] ?: continue
                byName[name] = u
                val used = Fmt.parseSeconds(u["uptime"])
                val disabled = u["disabled"] == "true"
                val limit = Fmt.long(u["limit-bytes-total"])
                if (used == 0L && !disabled) stock++
                if (used > 0 && db.openedAt(name) == null) {
                    db.markOpened(name, limit, CardDb.priceFor(limit), today)
                }
            }

            val revenue = db.revenueOn(today)
            val yesterday = db.revenueOn(CardDb.yesterday())
            val delta = when {
                yesterday <= 0 && revenue <= 0 -> null
                yesterday <= 0 -> "جديد النهارده"
                else -> {
                    val pct = ((revenue - yesterday) * 100.0 / yesterday).toInt()
                    (if (pct >= 0) "+$pct%" else "$pct%") + " عن أمس"
                }
            }

            val rows = active.map { a ->
                val name = a["user"] ?: ""
                val u = byName[name]
                val limitBytes = Fmt.long(u?.get("limit-bytes-total"))
                val usedBytes = Fmt.long(a["bytes-in"]) + Fmt.long(a["bytes-out"])
                val limitUptime = Fmt.parseSeconds(u?.get("limit-uptime"))
                val uptime = Fmt.parseSeconds(a["uptime"])
                val left = if (limitUptime > 0) (limitUptime - uptime).coerceAtLeast(0) else 0
                ActiveRow(
                    code = name,
                    meta = Fmt.packageLabel(limitBytes) + " · " + Fmt.bytes(usedBytes) + " مستهلك",
                    end = if (limitUptime > 0) Fmt.duration(left) else Fmt.bytes((limitBytes - usedBytes).coerceAtLeast(0)),
                    endCap = if (limitUptime > 0) "فاضل" else "فاضل"
                )
            }.sortedBy { it.code }.take(3)

            val totalMem = Fmt.long(resource["total-memory"])
            val freeMem = Fmt.long(resource["free-memory"])
            val memPct = if (totalMem > 0) (((totalMem - freeMem) * 100) / totalMem).toInt() else 0

            return Snapshot(
                routerName = identity["name"] ?: "راوتر",
                subtitle = (resource["version"] ?: "?") + " · شغال " + Fmt.uptimeShort(Fmt.parseSeconds(resource["uptime"])),
                online = true,
                revenue = revenue,
                deltaText = delta,
                active = active.size,
                capacity = capacity,
                stock = stock,
                cpu = Fmt.int(resource["cpu-load"]),
                mem = memPct,
                rows = rows,
                latencyMs = latency
            )
        }
    }

    fun demo(capacity: Int): Snapshot = Snapshot(
        routerName = "كافيه 2A",
        subtitle = "RouterOS 6.49 · شغال 12 يوم",
        online = true,
        revenue = 285,
        deltaText = String.format(Locale.US, "+18%% عن أمس"),
        active = 14,
        capacity = capacity,
        stock = 132,
        cpu = 8,
        mem = 41,
        rows = listOf(
            ActiveRow("7K4M9QP2", "1 جيجا / 3 ساعات · 0.62 جيجا مستهلك", "41 د", "فاضل"),
            ActiveRow("H3TR8WXD", "500 ميجا / ساعتين · 0.31 جيجا مستهلك", "12 د", "فاضل"),
            ActiveRow("9C2YV6NB", "1 جيجا / 3 ساعات · 0.08 جيجا مستهلك", "2:58 س", "فاضل")
        ),
        latencyMs = 38
    )
}
