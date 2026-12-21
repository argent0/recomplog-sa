package com.recomplog.chat.ui.sessions

import org.junit.Assert.assertEquals
import org.junit.Test

class QuantitySanitizeTest {
    @Test
    fun sanitizeDropsExtraDotsAndLetters() {
        assertEquals("12.59", sanitizeQuantity("12.5.9"))
        assertEquals("80", sanitizeQuantity("80g"))
        assertEquals("80.5", sanitizeQuantity("80,5"))
    }
}
