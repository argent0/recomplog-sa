package com.recomplog.chat.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UnitAutofillTest {
    @Test
    fun prefersReferenceUnitOverKind() {
        assertEquals("g", UnitAutofill.unitFor("g", "volume"))
        assertEquals("ml", UnitAutofill.unitFor("ml", "mass"))
        assertEquals("unit", UnitAutofill.unitFor("unit", null))
    }

    @Test
    fun fillsCanonicalFromUnitKindWhenRefMissing() {
        assertEquals("g", UnitAutofill.unitFor(null, "mass"))
        assertEquals("ml", UnitAutofill.unitFor(null, "volume"))
        assertEquals("unit", UnitAutofill.unitFor(null, "package"))
        assertEquals("g", UnitAutofill.unitFor("  ", "MASS"))
    }

    @Test
    fun unknownWhenNeitherPresent() {
        assertNull(UnitAutofill.unitFor(null, null))
        assertNull(UnitAutofill.unitFor("", "count"))
        assertFalse(UnitAutofill.isKnown(null, null))
        assertTrue(UnitAutofill.isKnown("g", null))
    }

    @Test
    fun productHitUsesCatalogFields() {
        val hit =
            ProductHit(
                name = "Oats",
                referenceUnit = "g",
                unitKind = "mass",
            )
        assertEquals("g", UnitAutofill.unitFor(hit))
    }
}
