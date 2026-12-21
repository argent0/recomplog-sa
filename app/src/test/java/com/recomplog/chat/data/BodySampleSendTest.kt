package com.recomplog.chat.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BodySampleSendTest {
    @Test
    fun scaleRequiresAField() {
        assertThrows(IllegalArgumentException::class.java) {
            ScaleSend.plan("2026-08-25", "", "", "", "", "")
        }
        val s = ScaleSend.plan("2026-08-25", "76.2", "15.1", "", "", "")
        assertEquals(76.2, s.weightKg!!, 0.0)
        assertEquals(15.1, s.bodyFatPct!!, 0.0)
    }

    @Test
    fun sleepNormalizesDurationAndRequiresAField() {
        assertThrows(IllegalArgumentException::class.java) {
            SleepSend.plan(date = "2026-08-25")
        }
        val s = SleepSend.plan(date = "2026-08-25", totalSleep = "421", rem = "114")
        assertEquals("7h 1m", s.totalSleep)
        assertEquals("1h 54m", s.rem)
    }
}
