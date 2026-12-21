package com.recomplog.chat.data

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.recomplog.chat.standalone.EngineClient
import com.recomplog.chat.standalone.errorMessageOf
import com.recomplog.chat.standalone.httpCodeOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

enum class ExportLogType { FOOD, BODY }

enum class ExportFormat(
    val wire: String,
    val mimeType: String,
) {
    CSV("csv", "text/csv"),
    TSV("tsv", "text/tab-separated-values"),
    TEXT("text", "text/plain"),
}

sealed class ExportResult {
    data class Ok(
        val uri: Uri,
        val filename: String,
        val mimeType: String,
        val count: Int,
        val since: String,
        val until: String,
    ) : ExportResult()

    data class Failed(
        val message: String,
    ) : ExportResult()
}

/**
 * fire-and-forget log export (food log / body
 * log) to CSV/TSV/text — no import/restore path. Runs `recomplog export
 * log`'s Rust logic through the embedded engine ([EngineClient.exportFoodLog]
 * / [EngineClient.exportBodyLog]), writes the returned text under
 * `cacheDir/exports/`, and hands back a `content://` URI (via
 * [FileProvider], declared in `AndroidManifest.xml`) ready for Android's
 * share sheet.
 */
class ExportClient(
    private val context: Context,
    private val engine: EngineClient,
) {
    suspend fun export(
        logType: ExportLogType,
        format: ExportFormat,
        days: Int,
    ): ExportResult =
        withContext(Dispatchers.IO) {
            val raw =
                when (logType) {
                    ExportLogType.FOOD -> engine.exportFoodLog(format.wire, days)
                    ExportLogType.BODY -> engine.exportBodyLog(format.wire, days)
                }
            toResult(raw, format)
        }

    /**
     * same fire-and-forget shape as [export],
     * for the computed Reports-hub reports (macros/extended/micros period
     * summaries, body measurements) instead of raw log rows.
     */
    suspend fun exportReport(
        reportType: ExportReportType,
        format: ExportFormat,
        days: Int,
    ): ExportResult =
        withContext(Dispatchers.IO) {
            val raw =
                if (reportType == ExportReportType.MEASUREMENTS) {
                    engine.exportMeasurementsReport(format.wire, days)
                } else {
                    engine.exportNutritionReport(reportType.wire, format.wire, days)
                }
            toResult(raw, format)
        }

    private fun toResult(
        raw: String,
        format: ExportFormat,
    ): ExportResult {
        val httpCode = httpCodeOf(raw)
        if (httpCode !in 200..299) return ExportResult.Failed(errorMessageOf(raw, httpCode))

        val json = JSONObject(raw)
        val filename = json.optString("filename").ifBlank { "export.${format.wire}" }
        val content = json.optString("content")
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, filename)
        file.writeText(content)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

        return ExportResult.Ok(
            uri = uri,
            filename = filename,
            mimeType = format.mimeType,
            count = json.optInt("count", 0),
            since = json.optString("since"),
            until = json.optString("until"),
        )
    }
}
