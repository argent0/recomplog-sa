package com.recomplog.chat.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DraftSnapshotTest {
    @Test
    fun roundTripOmitsLocalIdsAndTicks() {
        val doc =
            DraftDocument(
                uuid = "u",
                tz = "-03",
                consumptions =
                    listOf(
                        DraftConsumption(
                            localId = 9,
                            date = "2026-07-31",
                            time = "13:00",
                            name = "oats",
                            quantity = 80.0,
                            unit = "g",
                            syncTick = LocalSyncTick.EDITED,
                        ),
                    ),
            )
        val json = DraftSnapshot.encode(doc)
        val back = DraftSnapshot.decode(json)!!
        assertEquals("oats", back.consumptions[0].name)
        assertEquals(80.0, back.consumptions[0].quantity, 0.0)
        assertEquals(0L, back.consumptions[0].localId)
        assertEquals(LocalSyncTick.FLUSHED, back.consumptions[0].syncTick)
    }

    @Test
    fun uncommittedFilter() {
        val doc =
            DraftDocument(
                uuid = "u",
                tz = "-03",
                consumptions =
                    listOf(
                        DraftConsumption(
                            localId = 1,
                            date = "2026-07-31",
                            time = "13:00",
                            name = "oats",
                            quantity = 80.0,
                            unit = "g",
                            syncTick = LocalSyncTick.FLUSHED,
                        ),
                        DraftConsumption(
                            localId = 2,
                            date = "2026-07-31",
                            time = "14:00",
                            name = "oats",
                            quantity = 40.0,
                            unit = "g",
                            syncTick = LocalSyncTick.UNFLUSHED,
                        ),
                    ),
            )
        assertTrue(DraftSnapshot.hasUncommitted(doc))
        val moving = DraftSnapshot.uncommittedOf(doc)
        assertEquals(1, moving.consumptions.size)
        assertEquals(2L, moving.consumptions[0].localId)
        assertFalse(DraftSnapshot.hasUncommitted(LineTickMapper.markFlushed(doc)))
    }
}
