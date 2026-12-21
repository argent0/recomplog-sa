package com.recomplog.chat.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class RclEmitTest {
    @Test
    fun emptySessionEmitsUuidAndTzOnly() {
        val doc =
            DraftDocument(
                uuid = "550e8400-e29b-41d4-a716-446655440000",
                tz = "-03",
            )
        assertEquals(readGolden("empty_uuid_tz.rcl"), RclEmit.emitSource(doc))
    }

    @Test
    fun v1EntitiesMatchRustGolden() {
        val doc =
            DraftDocument(
                uuid = "550e8400-e29b-41d4-a716-446655440000",
                tz = "-03",
                products =
                    listOf(
                        DraftProduct(
                            name = "Morixe Instant Oats",
                            kind = "food",
                            tags = listOf("breakfast", "bulk"),
                            referenceQuantity = 100.0,
                            referenceUnit = "g",
                            macros =
                                DraftMacros(
                                    energyKcal = 389.0,
                                    proteinG = 13.5,
                                    carbohydratesG = 67.0,
                                    fatG = 7.0,
                                    fiberG = 10.0,
                                    sugarsG = 1.0,
                                ),
                        ),
                    ),
                consumptions =
                    listOf(
                        DraftConsumption(
                            date = "2026-07-31",
                            time = "13:00",
                            name = "Morixe Instant Oats",
                            quantity = 80.0,
                            unit = "g",
                        ),
                    ),
                scale =
                    listOf(
                        DraftScale(
                            date = "2026-07-31",
                            weightKg = 76.2,
                            bodyFatPct = 15.1,
                        ),
                    ),
                sleep =
                    listOf(
                        DraftSleep(
                            date = "2026-07-31",
                            totalSleep = "7h 30m",
                        ),
                    ),
            )
        assertEquals(readGolden("v1_entities.rcl"), RclEmit.emitSource(doc))
    }

    @Test
    fun idsAndTimeNormalizeMatchRustGolden() {
        val doc =
            DraftDocument(
                uuid = "550e8400-e29b-41d4-a716-446655440000",
                tz = "+00",
                products =
                    listOf(
                        DraftProduct(
                            productId = 42,
                            name = "Whey",
                            kind = "supplement",
                        ),
                    ),
                consumptions =
                    listOf(
                        DraftConsumption(
                            date = "2026-08-01",
                            time = "9:5",
                            productId = 42,
                            name = "Whey",
                            quantity = 30.5,
                            unit = "g",
                        ),
                        DraftConsumption(
                            date = "2026-08-01",
                            time = "09:05",
                            name = "Banana",
                            quantity = 1.0,
                            unit = "unit",
                        ),
                        DraftConsumption(
                            date = "2026-07-31",
                            time = "20:00",
                            name = "Yogurt",
                            quantity = 200.0,
                            unit = "g",
                        ),
                    ),
            )
        assertEquals(readGolden("ids_and_time_normalize.rcl"), RclEmit.emitSource(doc))
    }

    @Test
    fun fromFoundationMatchesRustGolden() {
        val doc =
            DraftDocument(
                uuid = "550e8400-e29b-41d4-a716-446655440000",
                tz = "-03",
                products =
                    listOf(
                        DraftProduct(
                            name = "Store Hummus",
                            tags = listOf("lunch"),
                            fromFoundation = "321358",
                        ),
                    ),
            )
        assertEquals(readGolden("from_foundation.rcl"), RclEmit.emitSource(doc))
    }

    @Test
    fun refusesQuotesInName() {
        val doc =
            DraftDocument(
                uuid = "550e8400-e29b-41d4-a716-446655440000",
                tz = "-03",
                products = listOf(DraftProduct(name = "Oats \"instant\"")),
            )
        val ex =
            assertThrows(IllegalArgumentException::class.java) {
                RclEmit.emitSource(doc)
            }
        assertTrue(ex.message!!.contains("quote") || ex.message!!.contains("newline"))
    }

    @Test
    fun fmtNumMatchesRustWholeAndFractional() {
        assertEquals("389", RclEmit.fmtNum(389.0))
        assertEquals("13.5", RclEmit.fmtNum(13.5))
        assertEquals("76.2", RclEmit.fmtNum(76.2))
        assertEquals("0", RclEmit.fmtNum(0.0))
    }

    @Test
    fun normalizeTimeZeroPads() {
        assertEquals("09:05", RclEmit.normalizeTime("9:5"))
        assertEquals("13:00", RclEmit.normalizeTime("13:00"))
    }

    private fun readGolden(name: String): String {
        val stream =
            javaClass.classLoader!!.getResourceAsStream("rcl_goldens/$name")
                ?: error("missing golden resource rcl_goldens/$name")
        return stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }
}
