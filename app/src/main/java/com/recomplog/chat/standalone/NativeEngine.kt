package com.recomplog.chat.standalone

/**
 * JNI surface for the embedded engine: opens a local SQLite file via
 * recomplog-core's `db::open_db` and runs check/load/reload/status, search,
 * reports and exports through it. Each call returns a JSON object with an
 * `http_code` field, parsed by [com.recomplog.chat.data.EngineJson] and the
 * other `*Fetch` parsers.
 *
 * `handle` is a boxed Rust pointer; the caller owns its lifecycle
 * (`openDb` / `closeDb`) and must serialize calls per handle (a `Mutex` in
 * Rust does this across threads; [EngineClient] does it across coroutines).
 */
object NativeEngine {
    init {
        System.loadLibrary("recomplog_android_bridge")
    }

    external fun openDb(path: String): Long

    external fun closeDb(handle: Long)

    external fun check(
        handle: Long,
        source: String,
    ): String

    external fun load(
        handle: Long,
        source: String,
        dryRun: Boolean,
    ): String

    external fun reload(
        handle: Long,
        source: String,
        dryRun: Boolean,
        pruneMissingTimes: Boolean,
    ): String

    external fun uuidStatus(
        handle: Long,
        uuid: String,
    ): String

    // product search + report parity.

    external fun searchProducts(
        handle: Long,
        query: String,
    ): String

    // FDC reference search. `lang` is a BCP-47-ish tag ("es-AR") or "" for English — unknown/
    // unregistered tags fall back to English on the Rust side, never an error.

    external fun searchFoundation(
        handle: Long,
        query: String,
        limit: Int,
        lang: String,
    ): String

    external fun nutritionDailyMacros(
        handle: Long,
        days: Int,
    ): String

    external fun nutritionDailyExtended(
        handle: Long,
        days: Int,
    ): String

    external fun nutritionDailyMicros(
        handle: Long,
        days: Int,
    ): String

    external fun reportMeasurements(
        handle: Long,
        days: Int,
    ): String

    external fun reportMeasurementMedians(
        handle: Long,
        days: Int,
        window: Int,
    ): String

    external fun reportMeasurementRegression(
        handle: Long,
        days: Int,
    ): String

    // fire-and-forget CSV/TSV/text export, no
    // restore path. `format` is one of "csv" / "tsv" / "text".

    external fun exportFoodLog(
        handle: Long,
        format: String,
        days: Int,
    ): String

    external fun exportBodyLog(
        handle: Long,
        format: String,
        days: Int,
    ): String

    // computed-report export (macros/extended/
    // micros/measurements), same fire-and-forget CSV/TSV/text shape as the
    // log export above. `reportType` is one of "macros" / "extended" /
    // "micros" / "measurements".

    external fun exportNutritionReport(
        handle: Long,
        reportType: String,
        format: String,
        days: Int,
    ): String

    external fun exportMeasurementsReport(
        handle: Long,
        format: String,
        days: Int,
    ): String
}
