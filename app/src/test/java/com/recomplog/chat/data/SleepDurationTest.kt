package com.recomplog.chat.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class SleepDurationTest {
    @Test
    fun formatsAndParsesMinutes() {
        assertEquals("7h 1m", SleepDuration.formatMinutes(421))
        assertEquals("7h", SleepDuration.formatMinutes(420))
        assertEquals("5m", SleepDuration.formatMinutes(5))
        assertEquals(421, SleepDuration.parseToMinutes("421"))
        assertEquals(421, SleepDuration.parseToMinutes("7h 1m"))
        assertEquals(450, SleepDuration.parseToMinutes("7:30"))
        assertEquals(30, SleepDuration.parseToMinutes("30m"))
        assertEquals("7h 1m", SleepDuration.normalize("421"))
        assertNull(SleepDuration.normalize("  "))
    }

    @Test
    fun rejectsGarbage() {
        assertThrows(IllegalArgumentException::class.java) {
            SleepDuration.parseToMinutes("zzz")
        }
    }
}
