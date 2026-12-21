package com.recomplog.chat.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

class SessionCivilTimeTest {
    private val epoch = Instant.parse("2026-08-25T15:30:00Z").toEpochMilli()

    @Test
    fun usesSessionOffsetNotUtcStorageClock() {
        val minus3 = SessionCivilTime.now("-03", epoch)
        assertEquals("2026-08-25", minus3.date)
        assertEquals("12:30", minus3.time)

        val plus530 = SessionCivilTime.now("+05:30", epoch)
        assertEquals("2026-08-25", plus530.date)
        assertEquals("21:00", plus530.time)

        val utc = SessionCivilTime.now("+00", epoch)
        assertEquals("2026-08-25", utc.date)
        assertEquals("15:30", utc.time)
    }

    @Test
    fun crossesDateLine() {
        val west = SessionCivilTime.now("-12", epoch)
        assertEquals("2026-08-25", west.date)
        assertEquals("03:30", west.time)

        val east = SessionCivilTime.now("+10", Instant.parse("2026-08-25T16:00:00Z").toEpochMilli())
        assertEquals("2026-08-26", east.date)
        assertEquals("02:00", east.time)
    }

    @Test
    fun parsesOffsetTokens() {
        assertEquals(ZoneOffset.ofHours(-3), SessionCivilTime.parseOffset("-03"))
        assertEquals(ZoneOffset.ofHoursMinutes(5, 30), SessionCivilTime.parseOffset("+05:30"))
        assertEquals(ZoneOffset.UTC, SessionCivilTime.parseOffset("+00"))
        assertEquals(ZoneOffset.UTC, SessionCivilTime.parseOffset("not-an-offset"))
    }
}
