package com.recomplog.chat.data

import org.junit.Assert.assertEquals
import org.junit.Test

class LineTickMapperTest {
    private val doc =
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
                    ),
                ),
            scale = listOf(DraftScale(localId = 2, date = "2026-07-31", weightKg = 76.2)),
        )

    @Test
    fun mapsConsumptionBucketAndScaleDate() {
        val mapped =
            LineTickMapper.apply(
                doc,
                listOf(
                    StatusLine(write = "in_sync", bucket = "Consumption/2026-07-31/13:00"),
                    StatusLine(write = "would_insert", bucket = "Scale/2026-07-31"),
                ),
            )
        assertEquals(LocalSyncTick.FLUSHED, mapped.consumptions[0].syncTick)
        assertEquals(LocalSyncTick.ONE_TICK, mapped.scale[0].syncTick)
    }

    @Test
    fun lockCommittedLeavesUnflushed() {
        val mixed =
            doc.copy(
                consumptions = doc.consumptions.map { it.copy(syncTick = LocalSyncTick.FLUSHED) },
                scale = doc.scale.map { it.copy(syncTick = LocalSyncTick.UNFLUSHED) },
            )
        val locked = LineTickMapper.lockCommitted(mixed)
        assertEquals(LocalSyncTick.LOCKED, locked.consumptions[0].syncTick)
        assertEquals(LocalSyncTick.UNFLUSHED, locked.scale[0].syncTick)
    }
}
