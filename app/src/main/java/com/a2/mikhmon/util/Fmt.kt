package com.a2.mikhmon.util

import java.util.Locale

object Fmt {

    /** RouterOS durations look like "1w2d03:04:05", "3h4m5s" or "00:10:00". */
    fun parseSeconds(value: String?): Long {
        if (value.isNullOrBlank()) return 0
        var v = value.trim()
        var total = 0L
        val clockIdx = v.indexOf(':')
        if (clockIdx >= 0) {
            val prefix = v.substring(0, clockIdx)
            v = v.substring(clockIdx)
            Regex("(\\d+)w").find(prefix)?.let { total += it.groupValues[1].toLong() * 604800 }
            Regex("(\\d+)d").find(prefix)?.let { total += it.groupValues[1].toLong() * 86400 }
            val p = v.split(":")
            if (p.size >= 3) {
                total += (p[0].toLongOrNull() ?: 0) * 3600
                total += (p[1].toLongOrNull() ?: 0) * 60
                total += (p[2].toLongOrNull() ?: 0)
            } else if (p.size == 2) {
                total += (p[0].toLongOrNull() ?: 0) * 60
                total += (p[1].toLongOrNull() ?: 0)
            }
            return total
        }
        Regex("(\\d+)([wdhms])").findAll(v).forEach { m ->
            val n = m.groupValues[1].toLongOrNull() ?: 0
            total += when (m.groupValues[2]) {
                "w" -> n * 604800
                "d" -> n * 86400
                "h" -> n * 3600
                "m" -> n * 60
                else -> n
            }
        }
        return total
    }

    fun duration(seconds: Long): String {
        if (seconds <= 0) return "0 د"
        val d = seconds / 86400
        val h = (seconds % 86400) / 3600
        val m = (seconds % 3600) / 60
        return when {
            d > 0 -> "$d يوم"
            h > 0 -> "$h:${String.format(Locale.US, "%02d", m)} س"
            else -> "$m د"
        }
    }

    fun uptimeShort(seconds: Long): String {
        val d = seconds / 86400
        val h = (seconds % 86400) / 3600
        return if (d > 0) "$d يوم" else "$h س"
    }

    fun bytes(value: Long): String {
        val gb = value / 1_000_000_000.0
        if (gb >= 0.95) return String.format(Locale.US, "%.2f جيجا", gb)
        val mb = value / 1_000_000.0
        return String.format(Locale.US, "%.0f ميجا", mb)
    }

    fun packageLabel(limitBytes: Long): String = when (limitBytes) {
        500_000_000L -> "500 ميجا / ساعتين"
        1_000_000_000L -> "1 جيجا / 3 ساعات"
        0L -> "بدون حد"
        else -> bytes(limitBytes)
    }

    fun int(value: String?, def: Int = 0): Int = value?.toIntOrNull() ?: def

    fun long(value: String?): Long = value?.toLongOrNull() ?: 0
}
