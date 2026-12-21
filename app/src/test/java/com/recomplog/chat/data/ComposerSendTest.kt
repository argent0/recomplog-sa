package com.recomplog.chat.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ComposerSendTest {
    private val session = listOf(DraftProduct(name = "House Yogurt", referenceUnit = "g"))
    private val cache =
        listOf(
            CatalogProduct(
                hostId = 9,
                name = "Morixe Instant Oats",
                referenceUnit = "g",
                unitKind = "mass",
            ),
            CatalogProduct(
                hostId = 4,
                name = "Milk",
                unitKind = "volume",
            ),
        )

    @Test
    fun knownCatalogAutofillsUnitWithoutQuotes() {
        val plan =
            ComposerSend.plan(
                nameRaw = "Morixe Instant Oats",
                quantityRaw = "80",
                selected = null,
                sessionProducts = session,
                cache = cache,
                unknownUnit = "unit",
                date = "2026-08-25",
                time = "13:05",
            )
        assertEquals("Morixe Instant Oats", plan.consumption.name)
        assertEquals(80.0, plan.consumption.quantity, 0.0)
        assertEquals("g", plan.consumption.unit)
        assertEquals(9L, plan.consumption.productId)
        assertNull(plan.newProduct)
        assertEquals("2026-08-25", plan.consumption.date)
        assertEquals("13:05", plan.consumption.time)
    }

    @Test
    fun stripsQuotesOnSend() {
        val plan =
            ComposerSend.plan(
                nameRaw = "\"Morixe Instant Oats\"",
                quantityRaw = "80",
                selected = null,
                sessionProducts = session,
                cache = cache,
                unknownUnit = "g",
                date = "2026-08-25",
                time = "13:05",
            )
        assertEquals("Morixe Instant Oats", plan.consumption.name)
        assertNull(plan.newProduct)
    }

    @Test
    fun unitKindFillsWhenReferenceUnitMissing() {
        val plan =
            ComposerSend.plan(
                nameRaw = "Milk",
                quantityRaw = "250",
                selected = null,
                sessionProducts = emptyList(),
                cache = cache,
                unknownUnit = "g",
                date = "2026-08-25",
                time = "08:00",
            )
        assertEquals("ml", plan.consumption.unit)
        assertNull(plan.newProduct)
    }

    @Test
    fun unknownNameCreatesSessionLocalProduct() {
        val plan =
            ComposerSend.plan(
                nameRaw = "Mystery Bar",
                quantityRaw = "1",
                selected = null,
                sessionProducts = session,
                cache = cache,
                unknownUnit = "unit",
                date = "2026-08-25",
                time = "21:00",
            )
        assertNotNull(plan.newProduct)
        assertEquals("Mystery Bar", plan.newProduct!!.name)
        assertEquals("unit", plan.newProduct.referenceUnit)
        assertEquals("Mystery Bar", plan.consumption.name)
        assertEquals("unit", plan.consumption.unit)
        assertNull(plan.consumption.productId)
        assertTrue(!plan.newProduct.macros.hasAny())
    }

    @Test
    fun refusesMidnightWithoutAllow() {
        assertThrows(IllegalArgumentException::class.java) {
            ComposerSend.plan(
                nameRaw = "Oats",
                quantityRaw = "80",
                selected = null,
                sessionProducts = session,
                cache = cache,
                unknownUnit = "g",
                date = "2026-08-25",
                time = "00:00",
            )
        }
    }

    @Test
    fun usesEventDateTimeNotSendClock() {
        val plan =
            ComposerSend.plan(
                nameRaw = "House Yogurt",
                quantityRaw = "150",
                selected = null,
                sessionProducts = session,
                cache = cache,
                unknownUnit = "g",
                date = "2026-01-02",
                time = "04:15",
            )
        assertEquals("2026-01-02", plan.consumption.date)
        assertEquals("04:15", plan.consumption.time)
    }
}
