package com.recomplog.chat.data

import com.recomplog.chat.R
import org.junit.Assert.assertEquals
import org.junit.Test

class SessionInfoFormatTest {
    @Test
    fun windowDashWhenMissing() {
        assertEquals("—", SessionInfoFormat.windowOrDash(null))
        assertEquals("—", SessionInfoFormat.windowOrDash("  "))
        assertEquals("2026-08-26T08:25:14Z", SessionInfoFormat.windowOrDash("2026-08-26T08:25:14Z"))
    }

    @Test
    fun hostLabels() {
        // hostLabel() itself is @Composable (resolves a localized string) --
        // exercised on-device/in screenshots, not here. This checks the
        // plain (non-Composable) resource-id mapping it wraps.
        assertEquals(R.string.session_state_draft, SessionInfoFormat.hostLabelRes(SessionEntity.HOST_STATE_DRAFT))
        assertEquals(R.string.session_state_loaded, SessionInfoFormat.hostLabelRes(SessionEntity.HOST_STATE_LOADED))
        assertEquals(R.string.session_state_stale, SessionInfoFormat.hostLabelRes(SessionEntity.HOST_STATE_STALE))
    }
}
