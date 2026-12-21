package com.recomplog.chat.data

import org.junit.Assert.assertEquals
import org.junit.Test

class LocalSyncTickTest {
    @Test
    fun mutationPromotesFlushedToEdited() {
        assertEquals(LocalSyncTick.EDITED, LocalSyncTick.FLUSHED.afterLocalMutation())
        assertEquals(LocalSyncTick.EDITED, LocalSyncTick.ONE_TICK.afterLocalMutation())
        assertEquals(LocalSyncTick.EDITED, LocalSyncTick.LOCKED.afterLocalMutation())
        assertEquals(LocalSyncTick.UNFLUSHED, LocalSyncTick.UNFLUSHED.afterLocalMutation())
        assertEquals(LocalSyncTick.EDITED, LocalSyncTick.EDITED.afterLocalMutation())
        assertEquals(LocalSyncTick.UNFLUSHED, LocalSyncTick.ERROR.afterLocalMutation())
    }

    @Test
    fun fromStorageDefaultsToUnflushed() {
        assertEquals(LocalSyncTick.UNFLUSHED, LocalSyncTick.fromStorage(null))
        assertEquals(LocalSyncTick.UNFLUSHED, LocalSyncTick.fromStorage("nope"))
        assertEquals(LocalSyncTick.EDITED, LocalSyncTick.fromStorage("EDITED"))
        assertEquals(LocalSyncTick.FLUSHED, LocalSyncTick.fromStorage("FLUSHED"))
        assertEquals(LocalSyncTick.LOCKED, LocalSyncTick.fromStorage("LOCKED"))
        assertEquals(LocalSyncTick.ONE_TICK, LocalSyncTick.fromHostWrite("would_insert"))
        assertEquals(LocalSyncTick.FLUSHED, LocalSyncTick.fromHostWrite("in_sync"))
        assertEquals(LocalSyncTick.LOCKED, LocalSyncTick.fromHostWrite("window_closed"))
    }
}
