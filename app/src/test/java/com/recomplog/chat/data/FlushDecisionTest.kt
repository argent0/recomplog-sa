package com.recomplog.chat.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FlushDecisionTest {
    @Test
    fun notLoadedLoads() {
        val d =
            FlushDecisionLogic.fromCheck(
                CheckResult(httpCode = 200, success = true, uuidState = "not_loaded"),
            )
        assertEquals(FlushDecision.Load, d)
    }

    @Test
    fun unknownLoads() {
        val d =
            FlushDecisionLogic.fromCheck(
                CheckResult(httpCode = 200, success = true, uuidState = "unknown"),
            )
        assertEquals(FlushDecision.Load, d)
    }

    @Test
    fun mutableReloadsWithPrune() {
        val d =
            FlushDecisionLogic.fromCheck(
                CheckResult(httpCode = 200, success = true, uuidState = "mutable"),
            )
        assertEquals(FlushDecision.ReloadPrune, d)
    }

    @Test
    fun staleDoesNotWriteEvenWhenSuccess() {
        val d =
            FlushDecisionLogic.fromCheck(
                CheckResult(
                    httpCode = 200,
                    success = true,
                    uuidState = "stale",
                    mutableUntil = "2026-08-25T00:00:00Z",
                    firstLoadedAt = "2026-08-24T08:00:00Z",
                ),
            )
        val stale = d as FlushDecision.Stale
        assertEquals("2026-08-25T00:00:00Z", stale.mutableUntil)
    }

    @Test
    fun checkerErrorsDoNotWrite() {
        val d =
            FlushDecisionLogic.fromCheck(
                CheckResult(
                    httpCode = 422,
                    success = false,
                    uuidState = "not_loaded",
                    diagnostics =
                        listOf(
                            ServeDiagnostic("error", "unknown_product", "no such product", 12),
                        ),
                ),
            )
        val failed = d as FlushDecision.CheckFailed
        assertTrue(failed.message.contains("no such product"))
    }
}
