package com.recomplog.chat.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineJsonTest {
    @Test
    fun parseCheckNotLoaded() {
        val body =
            """
            {
              "success": true,
              "uuid": "550e8400-e29b-41d4-a716-446655440000",
              "status": {
                "uuid_state": { "state": "not_loaded" },
                "lines": [
                  {
                    "write": "not_loaded",
                    "bucket": "Consumption/2026-07-31/13:00",
                    "span": { "line": 8, "column": 1, "end_line": 8, "end_column": 20 }
                  }
                ]
              }
            }
            """.trimIndent()
        val r = EngineJson.parseCheck(200, body)
        assertTrue(r.success)
        assertEquals("not_loaded", r.uuidState)
        assertEquals("not_loaded", r.lines[0].write)
        assertEquals("Consumption/2026-07-31/13:00", r.lines[0].bucket)
    }

    @Test
    fun parseWriteLoad() {
        val body =
            """
            {
              "success": true,
              "mode": "load",
              "uuid": "550e8400-e29b-41d4-a716-446655440000",
              "first_loaded_at": "2026-08-24T12:00:00Z",
              "mutable_until": "2026-08-25T04:00:00Z"
            }
            """.trimIndent()
        val r = EngineJson.parseWrite(200, body)
        assertTrue(r.success)
        assertEquals("load", r.mode)
        assertEquals("2026-08-25T04:00:00Z", r.mutableUntil)
    }

    @Test
    fun parseWriteWindowExpired() {
        val body =
            """
            {
              "success": false,
              "diagnostics": [
                { "severity": "error", "code": "uuid_window_expired", "message": "window closed" }
              ]
            }
            """.trimIndent()
        val r = EngineJson.parseWrite(409, body)
        assertFalse(r.success)
        assertEquals("uuid_window_expired", r.diagnosticCode())
    }

    @Test
    fun parseUuidStatusStale() {
        val body =
            """
            {
              "success": true,
              "state": "stale",
              "first_loaded_at": "2026-08-24T08:00:00Z",
              "mutable_until": "2026-08-25T00:00:00Z"
            }
            """.trimIndent()
        val r = EngineJson.parseUuidStatus(200, body)
        assertEquals("stale", r.state)
        assertEquals("2026-08-25T00:00:00Z", r.mutableUntil)
    }
}
