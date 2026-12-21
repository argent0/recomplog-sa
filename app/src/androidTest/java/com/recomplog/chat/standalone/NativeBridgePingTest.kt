package com.recomplog.chat.standalone

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Device test: proves the cargo-ndk built
 * `.so` loads and a real value crosses the JNI boundary on a device.
 */
@RunWith(AndroidJUnit4::class)
class NativeBridgePingTest {
    @Test
    fun pingReturnsValueFromRust() {
        val value = NativeBridge.ping()
        Log.i("NativeBridgePingTest", "NativeBridge.ping() -> $value")
        assertEquals("pong from rust", value)
    }
}
