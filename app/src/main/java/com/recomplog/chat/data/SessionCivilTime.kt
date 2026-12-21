package com.recomplog.chat.data

import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset

/**
 * Civil date/time in a session's RCL TZ offset (event time, not storage).
 *
 * Session `tz` is an offset token (`-03`, `+00`, `+05:30`), not a named zone.
 */
object SessionCivilTime {
    data class Civil(
        val date: String,
        val time: String,
    )

    fun now(
        tz: String,
        epochMs: Long = System.currentTimeMillis(),
    ): Civil {
        val odt = OffsetDateTime.ofInstant(Instant.ofEpochMilli(epochMs), parseOffset(tz))
        return Civil(
            date = "%04d-%02d-%02d".format(odt.year, odt.monthValue, odt.dayOfMonth),
            time = "%02d:%02d".format(odt.hour, odt.minute),
        )
    }

    fun parseOffset(tz: String): ZoneOffset {
        val t = tz.trim()
        if (t.isEmpty()) return ZoneOffset.UTC
        return try {
            ZoneOffset.of(normalizeOffsetId(t))
        } catch (_: Exception) {
            ZoneOffset.UTC
        }
    }

    /**
     * `ZoneOffset.of` accepts `+hh`, `+hh:mm`, … — pass through after
     * trimming a stray `UTC` prefix some hosts might echo.
     */
    internal fun normalizeOffsetId(tz: String): String {
        val t = tz.trim()
        val stripped = t.removePrefix("UTC").removePrefix("gmt").trim()
        return stripped.ifEmpty { "+00" }
    }
}
