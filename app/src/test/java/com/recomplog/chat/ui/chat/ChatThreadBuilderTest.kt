package com.recomplog.chat.ui.chat

import com.recomplog.chat.data.DraftConsumption
import com.recomplog.chat.data.DraftDocument
import com.recomplog.chat.data.DraftMacros
import com.recomplog.chat.data.DraftProduct
import com.recomplog.chat.data.DraftScale
import com.recomplog.chat.data.DraftSleep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatThreadBuilderTest {
    @Test
    fun buildsProductCardsThenEventTimeSeparators() {
        val doc =
            DraftDocument(
                uuid = "550e8400-e29b-41d4-a716-446655440000",
                tz = "-03",
                products =
                    listOf(
                        DraftProduct(
                            localId = 1,
                            name = "Oats",
                            kind = "food",
                            tags = listOf("breakfast"),
                            referenceQuantity = 100.0,
                            referenceUnit = "g",
                            macros = DraftMacros(energyKcal = 389.0),
                        ),
                    ),
                consumptions =
                    listOf(
                        DraftConsumption(
                            localId = 10,
                            date = "2026-08-01",
                            time = "8:15",
                            name = "Oats",
                            quantity = 40.0,
                            unit = "g",
                        ),
                        DraftConsumption(
                            localId = 11,
                            date = "2026-07-31",
                            time = "20:30",
                            name = "Oats",
                            quantity = 80.0,
                            unit = "g",
                        ),
                        DraftConsumption(
                            localId = 12,
                            date = "2026-07-31",
                            time = "13:00",
                            name = "Oats",
                            quantity = 50.0,
                            unit = "g",
                        ),
                        DraftConsumption(
                            localId = 13,
                            date = "2026-07-31",
                            time = "13:0",
                            name = "Hummus",
                            quantity = 30.0,
                            unit = "g",
                        ),
                    ),
            )

        val items = ChatThreadBuilder.build(doc)
        // UUID/TZ must never appear as thread items.
        assertTrue(items.none { it.key.startsWith("uuid") || it.key.startsWith("tz") })

        assertTrue(items[0] is ChatThreadItem.ProductCard)
        assertEquals("Oats", (items[0] as ChatThreadItem.ProductCard).product.name)

        // Event-time order: 2026-07-31 before 2026-08-01; 13:00 before 20:30.
        val kinds = items.drop(1).map { it::class.simpleName to describe(it) }
        // Sorted by date, then normalizeTime(time) (see ChatThreadBuilder — sorting on the
        // raw time string let "13:0" and "13:00" disagree on order vs. bucket, producing a
        // duplicate TimeSeparator key). Within one normalized bucket, order falls back to
        // the input list order (sortedWith is stable): localId 12 ("13:00", Oats) precedes
        // localId 13 ("13:0", Hummus) here, not the raw-string order.
        assertEquals(
            listOf(
                "DateSeparator" to "2026-07-31",
                "TimeSeparator" to "13:00",
                "ConsumptionBubble" to "Oats",
                "ConsumptionBubble" to "Hummus",
                "TimeSeparator" to "20:30",
                "ConsumptionBubble" to "Oats",
                "DateSeparator" to "2026-08-01",
                "TimeSeparator" to "08:15",
                "ConsumptionBubble" to "Oats",
            ),
            kinds,
        )
    }

    @Test
    fun scaleAndSleepSitAfterDateBeforeMeals() {
        val doc =
            DraftDocument(
                uuid = "550e8400-e29b-41d4-a716-446655440000",
                tz = "-03",
                consumptions =
                    listOf(
                        DraftConsumption(
                            localId = 1,
                            date = "2026-08-01",
                            time = "13:00",
                            name = "Oats",
                            quantity = 80.0,
                            unit = "g",
                        ),
                    ),
                scale = listOf(DraftScale(localId = 2, date = "2026-08-01", weightKg = 76.2)),
                sleep = listOf(DraftSleep(localId = 3, date = "2026-08-01", totalSleep = "7h 1m")),
            )
        val kinds = ChatThreadBuilder.build(doc).map { it::class.simpleName to describe(it) }
        assertEquals(
            listOf(
                "DateSeparator" to "2026-08-01",
                "ScaleBubble" to "scale 2026-08-01",
                "SleepBubble" to "sleep 2026-08-01",
                "TimeSeparator" to "13:00",
                "ConsumptionBubble" to "Oats",
            ),
            kinds,
        )
    }

    @Test
    fun dateWithOnlyScaleStillHasSeparator() {
        val doc =
            DraftDocument(
                uuid = "550e8400-e29b-41d4-a716-446655440000",
                tz = "-03",
                scale = listOf(DraftScale(localId = 1, date = "2026-07-31", weightKg = 70.0)),
            )
        val items = ChatThreadBuilder.build(doc)
        assertEquals(2, items.size)
        assertTrue(items[0] is ChatThreadItem.DateSeparator)
        assertTrue(items[1] is ChatThreadItem.ScaleBubble)
    }

    @Test
    fun emptyDocumentYieldsNoItems() {
        val doc =
            DraftDocument(
                uuid = "550e8400-e29b-41d4-a716-446655440000",
                tz = "-03",
            )
        assertTrue(ChatThreadBuilder.build(doc).isEmpty())
    }

    private fun describe(item: ChatThreadItem): String =
        when (item) {
            is ChatThreadItem.DateSeparator -> item.date
            is ChatThreadItem.TimeSeparator -> item.time
            is ChatThreadItem.ConsumptionBubble -> item.item.name
            is ChatThreadItem.ProductCard -> item.product.name
            is ChatThreadItem.ScaleBubble -> "scale ${item.sample.date}"
            is ChatThreadItem.SleepBubble -> "sleep ${item.sample.date}"
        }
}
