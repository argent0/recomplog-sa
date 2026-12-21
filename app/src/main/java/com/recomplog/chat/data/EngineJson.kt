package com.recomplog.chat.data

import org.json.JSONArray
import org.json.JSONObject

data class ServeDiagnostic(
    val severity: String,
    val code: String,
    val message: String,
    val line: Int? = null,
)

data class StatusLine(
    val write: String,
    val bucket: String? = null,
    val consumedAt: String? = null,
    val line: Int? = null,
    val productId: Long? = null,
)

data class CheckResult(
    val httpCode: Int,
    val success: Boolean,
    val uuid: String? = null,
    val uuidState: String = "unknown",
    val firstLoadedAt: String? = null,
    val mutableUntil: String? = null,
    val diagnostics: List<ServeDiagnostic> = emptyList(),
    val lines: List<StatusLine> = emptyList(),
    val error: String? = null,
)

data class WriteResult(
    val httpCode: Int,
    val success: Boolean,
    val mode: String? = null,
    val uuid: String? = null,
    val firstLoadedAt: String? = null,
    val mutableUntil: String? = null,
    val diagnostics: List<ServeDiagnostic> = emptyList(),
    val error: String? = null,
) {
    fun diagnosticCode(): String? = diagnostics.firstOrNull { it.severity.equals("error", true) }?.code
}

data class UuidStatusResult(
    val httpCode: Int,
    val success: Boolean,
    val state: String,
    val firstLoadedAt: String? = null,
    val mutableUntil: String? = null,
    val error: String? = null,
)

sealed class FlushDecision {
    data object Load : FlushDecision()

    data object ReloadPrune : FlushDecision()

    data class Stale(
        val mutableUntil: String?,
        val firstLoadedAt: String?,
    ) : FlushDecision()

    data class CheckFailed(
        val diagnostics: List<ServeDiagnostic>,
        val message: String,
    ) : FlushDecision()
}

object FlushDecisionLogic {
    fun fromCheck(result: CheckResult): FlushDecision {
        if (result.uuidState == "stale") {
            return FlushDecision.Stale(result.mutableUntil, result.firstLoadedAt)
        }
        val errors = result.diagnostics.filter { it.severity.equals("error", true) }
        if (!result.success || result.httpCode == 422 || errors.isNotEmpty()) {
            val message =
                errors.firstOrNull()?.message
                    ?: result.error
                    ?: "check failed (HTTP ${result.httpCode})"
            return FlushDecision.CheckFailed(result.diagnostics, message)
        }
        return when (result.uuidState) {
            "mutable" -> FlushDecision.ReloadPrune
            else -> FlushDecision.Load
        }
    }
}

/**
 * Parsers for the engine's JSON results (`rust-bridge/src/mirror.rs`).
 * Pure functions, so JVM tests can feed fixtures without the native library.
 */
object EngineJson {
    fun parseCheck(
        httpCode: Int,
        body: String,
    ): CheckResult {
        val json = runCatching { JSONObject(body) }.getOrNull()
        if (json == null) {
            return CheckResult(
                httpCode = httpCode,
                success = false,
                error = if (body.isBlank()) "empty body" else "invalid JSON",
            )
        }
        val status = json.optJSONObject("status")
        val uuidStateObj = status?.optJSONObject("uuid_state")
        val state = uuidStateObj?.optString("state")?.ifBlank { null } ?: "unknown"
        return CheckResult(
            httpCode = httpCode,
            success = json.optBoolean("success", httpCode in 200..299),
            uuid = json.optStringOrNull("uuid"),
            uuidState = state,
            firstLoadedAt = uuidStateObj?.optStringOrNull("first_loaded_at"),
            mutableUntil = uuidStateObj?.optStringOrNull("mutable_until"),
            diagnostics =
                parseDiagnostics(json.optJSONArray("diagnostics")) +
                    parseDiagnostics(status?.optJSONArray("check_diagnostics")) +
                    parseDiagnostics(status?.optJSONArray("origin_diagnostics")),
            lines = parseLines(status?.optJSONArray("lines")),
            error = json.optStringOrNull("error"),
        )
    }

    fun parseWrite(
        httpCode: Int,
        body: String,
    ): WriteResult {
        val json = runCatching { JSONObject(body) }.getOrNull()
        if (json == null) {
            return WriteResult(
                httpCode = httpCode,
                success = false,
                error = if (body.isBlank()) "empty body" else "invalid JSON",
            )
        }
        return WriteResult(
            httpCode = httpCode,
            success = json.optBoolean("success", httpCode in 200..299),
            mode = json.optStringOrNull("mode"),
            uuid = json.optStringOrNull("uuid"),
            firstLoadedAt = json.optStringOrNull("first_loaded_at"),
            mutableUntil = json.optStringOrNull("mutable_until"),
            diagnostics = parseDiagnostics(json.optJSONArray("diagnostics")),
            error = json.optStringOrNull("error"),
        )
    }

    fun parseUuidStatus(
        httpCode: Int,
        body: String,
    ): UuidStatusResult {
        val json = runCatching { JSONObject(body) }.getOrNull()
        if (json == null) {
            return UuidStatusResult(
                httpCode = httpCode,
                success = false,
                state = "unknown",
                error = "invalid JSON",
            )
        }
        val state = json.optStringOrNull("state") ?: "unknown"
        return UuidStatusResult(
            httpCode = httpCode,
            success = json.optBoolean("success", httpCode == 200),
            state = state,
            firstLoadedAt = json.optStringOrNull("first_loaded_at"),
            mutableUntil = json.optStringOrNull("mutable_until"),
            error = json.optStringOrNull("error"),
        )
    }

    private fun parseDiagnostics(arr: JSONArray?): List<ServeDiagnostic> {
        if (arr == null) return emptyList()
        val out = ArrayList<ServeDiagnostic>(arr.length())
        for (i in 0 until arr.length()) {
            val row = arr.optJSONObject(i) ?: continue
            val span = row.optJSONObject("span")
            out +=
                ServeDiagnostic(
                    severity = row.optString("severity", "error"),
                    code = row.optString("code"),
                    message = row.optString("message"),
                    line = span?.optIntOrNull("line"),
                )
        }
        return out
    }

    private fun parseLines(arr: JSONArray?): List<StatusLine> {
        if (arr == null) return emptyList()
        val out = ArrayList<StatusLine>(arr.length())
        for (i in 0 until arr.length()) {
            val row = arr.optJSONObject(i) ?: continue
            val span = row.optJSONObject("span")
            val productId = row.optLong("product_id", Long.MIN_VALUE)
            out +=
                StatusLine(
                    write = row.optString("write"),
                    bucket = row.optStringOrNull("bucket"),
                    consumedAt = row.optStringOrNull("consumed_at"),
                    line = span?.optIntOrNull("line"),
                    productId = productId.takeIf { it != Long.MIN_VALUE },
                )
        }
        return out
    }

    private fun JSONObject.optStringOrNull(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key).trim().ifEmpty { null }
    }

    private fun JSONObject.optIntOrNull(key: String): Int? {
        if (!has(key) || isNull(key)) return null
        return optInt(key)
    }
}
