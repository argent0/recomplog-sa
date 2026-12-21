package com.recomplog.chat.data

import org.junit.Assert.assertTrue
import org.junit.Test

class TzFormatTest {
    @Test
    fun deviceOffsetMatchesRclGrammar() {
        val tz = deviceTzOffsetString()
        assertTrue(
            "expected RCL TZ token, got '$tz'",
            tz.matches(Regex("""[+-]\d{2}(:\d{2})?""")),
        )
    }
}
