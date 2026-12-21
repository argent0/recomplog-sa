package com.recomplog.chat.data

import com.recomplog.chat.standalone.EngineClient
import com.recomplog.chat.standalone.errorMessageOf
import com.recomplog.chat.standalone.httpCodeOf

/**
 * Nutrition and measurement reports through [EngineClient]'s report
 * methods; parsing (`parseDailyBody` etc.) lives in `ReportModels.kt`.
 */
class ReportClient(
    private val engine: EngineClient,
) {
    suspend fun fetchMacros(days: Int): NutritionDailyFetch = daily(engine.nutritionDailyMacros(days))

    suspend fun fetchExtended(days: Int): NutritionDailyFetch = daily(engine.nutritionDailyExtended(days))

    suspend fun fetchMicros(days: Int): MicroDailyFetch {
        val raw = engine.nutritionDailyMicros(days)
        val httpCode = httpCodeOf(raw)
        if (httpCode !in 200..299) return MicroDailyFetch.Failed(errorMessageOf(raw, httpCode))
        return parseMicroBody(raw)
    }

    suspend fun fetchMeasurements(days: Int): MeasurementsFetch {
        val raw = engine.reportMeasurements(days)
        val httpCode = httpCodeOf(raw)
        if (httpCode !in 200..299) return MeasurementsFetch.Failed(errorMessageOf(raw, httpCode))
        return parseMeasurementsBody(raw)
    }

    suspend fun fetchMeasurementMedians(
        days: Int,
        window: Int,
    ): MeasurementMediansFetch {
        val raw = engine.reportMeasurementMedians(days, window)
        val httpCode = httpCodeOf(raw)
        if (httpCode !in 200..299) return MeasurementMediansFetch.Failed(errorMessageOf(raw, httpCode))
        return parseMediansBody(raw)
    }

    suspend fun fetchMeasurementRegression(days: Int): MeasurementRegressionFetch {
        val raw = engine.reportMeasurementRegression(days)
        val httpCode = httpCodeOf(raw)
        if (httpCode !in 200..299) return MeasurementRegressionFetch.Failed(errorMessageOf(raw, httpCode))
        return parseMeasurementRegressionBody(raw)
    }

    /** Reports screen Share button — reuses the same engine calls [ExportClient] uses, forced to `text`. */
    suspend fun shareText(
        reportType: ExportReportType,
        days: Int,
    ): ReportShareFetch {
        val raw =
            if (reportType == ExportReportType.MEASUREMENTS) {
                engine.exportMeasurementsReport(ExportFormat.TEXT.wire, days)
            } else {
                engine.exportNutritionReport(reportType.wire, ExportFormat.TEXT.wire, days)
            }
        val httpCode = httpCodeOf(raw)
        if (httpCode !in 200..299) return ReportShareFetch.Failed(errorMessageOf(raw, httpCode))
        return parseShareBody(raw)
    }

    private fun daily(raw: String): NutritionDailyFetch {
        val httpCode = httpCodeOf(raw)
        if (httpCode !in 200..299) return NutritionDailyFetch.Failed(errorMessageOf(raw, httpCode))
        return parseDailyBody(raw)
    }
}
