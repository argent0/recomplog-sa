package com.recomplog.chat.ui.composer

import org.junit.Assert.assertEquals
import org.junit.Test

class EventTimePickersTest {
    @Test
    fun datePickerUtcMillisRoundTrip() {
        val millis = parseDateUtcMillis("2026-08-25")!!
        assertEquals("2026-08-25", formatDateUtc(millis))
    }

    @Test
    fun parseTimeZeroPads() {
        assertEquals(8, parseTime("8:05")?.hour)
        assertEquals(5, parseTime("8:05")?.minute)
    }
}
