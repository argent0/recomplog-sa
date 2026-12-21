package com.recomplog.chat.standalone

import com.recomplog.chat.data.CheckResult
import com.recomplog.chat.data.EngineJson
import com.recomplog.chat.data.UuidStatusResult
import com.recomplog.chat.data.WriteResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

/**
 * First-run reference-catalog import status.
 * The import itself runs inside `recomplog::db::open_db`'s migration path
 * (foundation foods / INFOODS / BWF seed, vendored into the native library
 * at Rust build time — no separate APK-asset import step). Only meaningful
 * on the very first [EngineClient.openDb][NativeEngine.openDb] call for a
 * fresh install; later opens skip straight past `NotStarted` to `Ready`
 * without ever reporting `Importing` since the seed tables are already
 * populated.
 */
sealed class ImportStatus {
    data object NotStarted : ImportStatus()

    data object Importing : ImportStatus()

    data object Ready : ImportStatus()

    data class Failed(
        val message: String,
    ) : ImportStatus()
}

/**
 * Coroutine-friendly wrapper around [NativeEngine] (in-process JNI calls):
 * opens the engine database lazily, serializes calls, and turns results into
 * `CheckResult` / `WriteResult` / `UuidStatusResult` via [EngineJson].
 */
class EngineClient(
    private val dbPath: String,
) {
    private val openMutex = Mutex()

    @Volatile
    private var handle: Long = 0L

    /** True iff the local DB file did not exist yet when this client was built. */
    private val isFirstRun = !File(dbPath).isFile

    private val _importStatus = MutableStateFlow<ImportStatus>(ImportStatus.NotStarted)
    val importStatus: StateFlow<ImportStatus> = _importStatus.asStateFlow()

    /** Kick off the (possible) first-run import eagerly instead of waiting for the first flush. */
    suspend fun warmUp() {
        runCatching { ensureOpen() }
    }

    private suspend fun ensureOpen(): Long =
        withContext(Dispatchers.IO) {
            handle.takeIf { it != 0L } ?: openMutex.withLock {
                handle.takeIf { it != 0L } ?: run {
                    if (isFirstRun) _importStatus.value = ImportStatus.Importing
                    try {
                        NativeEngine.openDb(dbPath).also {
                            handle = it
                            if (isFirstRun) _importStatus.value = ImportStatus.Ready
                        }
                    } catch (e: Exception) {
                        if (isFirstRun) {
                            _importStatus.value = ImportStatus.Failed(e.message ?: e.javaClass.simpleName)
                        }
                        throw e
                    }
                }
            }
        }

    suspend fun check(source: String): CheckResult =
        withContext(Dispatchers.IO) {
            try {
                val raw = NativeEngine.check(ensureOpen(), source)
                EngineJson.parseCheck(httpCodeOf(raw), raw)
            } catch (e: Exception) {
                CheckResult(httpCode = 0, success = false, error = e.message ?: e.javaClass.simpleName)
            }
        }

    suspend fun load(source: String): WriteResult =
        withContext(Dispatchers.IO) {
            try {
                val raw = NativeEngine.load(ensureOpen(), source, false)
                EngineJson.parseWrite(httpCodeOf(raw), raw)
            } catch (e: Exception) {
                WriteResult(httpCode = 0, success = false, error = e.message ?: e.javaClass.simpleName)
            }
        }

    suspend fun reload(
        source: String,
        pruneMissingTimes: Boolean = true,
    ): WriteResult =
        withContext(Dispatchers.IO) {
            try {
                val raw = NativeEngine.reload(ensureOpen(), source, false, pruneMissingTimes)
                EngineJson.parseWrite(httpCodeOf(raw), raw)
            } catch (e: Exception) {
                WriteResult(httpCode = 0, success = false, error = e.message ?: e.javaClass.simpleName)
            }
        }

    suspend fun uuidStatus(uuid: String): UuidStatusResult =
        withContext(Dispatchers.IO) {
            try {
                val raw = NativeEngine.uuidStatus(ensureOpen(), uuid)
                EngineJson.parseUuidStatus(httpCodeOf(raw), raw)
            } catch (e: Exception) {
                UuidStatusResult(
                    httpCode = 0,
                    success = false,
                    state = "unknown",
                    error = e.message ?: e.javaClass.simpleName,
                )
            }
        }

    // raw JSON passthrough (same `http_code`-embedded
    // shape as check/load/reload/uuidStatus above) — `CatalogClient` / `ReportClient`
    // parse these with the exact functions `ReportModels.kt` / `CatalogFetch.kt`
    // already share with the HTTP path.

    suspend fun searchProducts(query: String): String = call { NativeEngine.searchProducts(ensureOpen(), query) }

    suspend fun searchFoundation(
        query: String,
        limit: Int = 20,
        lang: String = "",
    ): String = call { NativeEngine.searchFoundation(ensureOpen(), query, limit, lang) }

    suspend fun nutritionDailyMacros(days: Int): String = call { NativeEngine.nutritionDailyMacros(ensureOpen(), days) }

    suspend fun nutritionDailyExtended(days: Int): String = call { NativeEngine.nutritionDailyExtended(ensureOpen(), days) }

    suspend fun nutritionDailyMicros(days: Int): String = call { NativeEngine.nutritionDailyMicros(ensureOpen(), days) }

    suspend fun reportMeasurements(days: Int): String = call { NativeEngine.reportMeasurements(ensureOpen(), days) }

    suspend fun reportMeasurementMedians(
        days: Int,
        window: Int,
    ): String = call { NativeEngine.reportMeasurementMedians(ensureOpen(), days, window) }

    suspend fun reportMeasurementRegression(days: Int): String =
        call { NativeEngine.reportMeasurementRegression(ensureOpen(), days) }

    suspend fun exportFoodLog(
        format: String,
        days: Int,
    ): String = call { NativeEngine.exportFoodLog(ensureOpen(), format, days) }

    suspend fun exportBodyLog(
        format: String,
        days: Int,
    ): String = call { NativeEngine.exportBodyLog(ensureOpen(), format, days) }

    suspend fun exportNutritionReport(
        reportType: String,
        format: String,
        days: Int,
    ): String = call { NativeEngine.exportNutritionReport(ensureOpen(), reportType, format, days) }

    suspend fun exportMeasurementsReport(
        format: String,
        days: Int,
    ): String = call { NativeEngine.exportMeasurementsReport(ensureOpen(), format, days) }

    private suspend fun call(block: suspend () -> String): String =
        withContext(Dispatchers.IO) {
            try {
                block()
            } catch (e: Exception) {
                JSONObject()
                    .put("success", false)
                    .put("error", e.message ?: e.javaClass.simpleName)
                    .put("http_code", 0)
                    .toString()
            }
        }
}

internal fun httpCodeOf(raw: String): Int = runCatching { JSONObject(raw).optInt("http_code", 200) }.getOrDefault(0)

/** `error` field from a raw engine response, or a generic "HTTP {code}" fallback. */
internal fun errorMessageOf(
    raw: String,
    httpCode: Int,
): String =
    runCatching { JSONObject(raw).optString("error").ifBlank { null } }
        .getOrNull() ?: "HTTP $httpCode"
