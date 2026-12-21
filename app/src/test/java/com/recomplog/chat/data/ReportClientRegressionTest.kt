package com.recomplog.chat.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportClientRegressionTest {
    @Test
    fun parsesFullSeriesWithTrendAndCiBand() {
        val body =
            """
            {
              "success": true,
              "since": "2026-08-28",
              "metrics": {
                "weight_kg": {
                  "dates": ["2026-08-28", "2026-08-29", "2026-08-30"],
                  "values": [80.0, 79.0, 78.0],
                  "reg": [80.0, 79.0, 78.0],
                  "ci_lo": [80.0, 79.0, 78.0],
                  "ci_hi": [80.0, 79.0, 78.0],
                  "r_squared": 1.0
                },
                "body_fat_pct": null,
                "skeletal_muscle_pct": null,
                "visceral_fat_level": null,
                "resting_metabolism_kcal": null
              }
            }
            """.trimIndent()

        val fetch = parseMeasurementRegressionBody(body)
        check(fetch is MeasurementRegressionFetch.Ok)
        val weight = fetch.regression.weightKg
        checkNotNull(weight)
        assertEquals(listOf("2026-08-28", "2026-08-29", "2026-08-30"), weight.dates)
        assertEquals(listOf(80.0, 79.0, 78.0), weight.values)
        assertEquals(listOf(80.0, 79.0, 78.0), weight.reg)
        assertEquals(1.0, weight.rSquared)
        assertNull(fetch.regression.bodyFatPct)
    }

    @Test
    fun parsesLessThanTwoPointsAsNullTrend() {
        val body =
            """
            {
              "success": true,
              "since": "2026-08-28",
              "metrics": {
                "weight_kg": null,
                "body_fat_pct": null,
                "skeletal_muscle_pct": null,
                "visceral_fat_level": null,
                "resting_metabolism_kcal": {
                  "dates": ["2026-09-03"],
                  "values": [1650.0],
                  "reg": [null],
                  "ci_lo": [null],
                  "ci_hi": [null],
                  "r_squared": null
                }
              }
            }
            """.trimIndent()

        val fetch = parseMeasurementRegressionBody(body)
        check(fetch is MeasurementRegressionFetch.Ok)
        val rmr = fetch.regression.restingMetabolismKcal
        checkNotNull(rmr)
        assertEquals(listOf(1650.0), rmr.values)
        assertEquals(listOf<Double?>(null), rmr.reg)
        assertEquals(listOf<Double?>(null), rmr.ciLo)
        assertNull(rmr.rSquared)
    }

    @Test
    fun missingMetricsObjectFails() {
        val fetch = parseMeasurementRegressionBody("""{"success": true}""")
        assertTrue(fetch is MeasurementRegressionFetch.Failed)
    }

    @Test
    fun invalidJsonFails() {
        val fetch = parseMeasurementRegressionBody("not json")
        assertTrue(fetch is MeasurementRegressionFetch.Failed)
    }
}
