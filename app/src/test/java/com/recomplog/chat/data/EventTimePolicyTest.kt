package com.recomplog.chat.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class EventTimePolicyTest {
    @Test
    fun detectsMidnightVariants() {
        assertTrue(EventTimePolicy.isLocalMidnightTime("00:00"))
        assertTrue(EventTimePolicy.isLocalMidnightTime("0:00"))
        assertTrue(EventTimePolicy.isLocalMidnightTime(" 00:00 "))
        assertFalse(EventTimePolicy.isLocalMidnightTime("00:01"))
        assertFalse(EventTimePolicy.isLocalMidnightTime("13:00"))
    }

    @Test
    fun refusesWithoutAllow() {
        assertThrows(IllegalArgumentException::class.java) {
            EventTimePolicy.refuseMidnight("00:00", allowMidnight = false)
        }
    }

    @Test
    fun allowsWithExplicitFlag() {
        EventTimePolicy.refuseMidnight("00:00", allowMidnight = true)
        EventTimePolicy.refuseMidnight("13:00", allowMidnight = false)
    }
}
