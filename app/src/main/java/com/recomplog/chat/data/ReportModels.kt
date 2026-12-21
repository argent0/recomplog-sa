package com.recomplog.chat.data

import org.json.JSONArray
import org.json.JSONObject

/** One calendar day of macro/extended-macro totals (`report/nutrition-daily/macros|extended`). */
data class MacroTotals(
    val energyKcal: Double? = null,
    val proteinG: Double? = null,
    val carbohydratesG: Double? = null,
    val fatG: Double? = null,
    val fiberG: Double? = null,
    val sugarsG: Double? = null,
    val saturatedFatG: Double? = null,
    val transFatG: Double? = null,
    val monounsaturatedFatG: Double? = null,
    val polyunsaturatedFatG: Double? = null,
    val cholesterolMg: Double? = null,
    val addedSugarsG: Double? = null,
)

data class NutritionDayEntry(
    val date: String,
    val totalConsumedItems: Long,
    val totals: MacroTotals,
    val issues: List<String>,
)

/** One micronutrient/supplement cell — a tagged nutrient or an untagged custom. */
data class MicroCell(
    val key: String,
    val name: String,
    val unit: String,
    val totalAmount: Double,
)

data class MicroDayEntry(
    val date: String,
    val totalConsumedItems: Long,
    val cells: List<MicroCell>,
    val issues: List<String>,
)

sealed class NutritionDailyFetch {
    data class Ok(
        val days: List<NutritionDayEntry>,
    ) : NutritionDailyFetch()

    data class Failed(
        val message: String,
    ) : NutritionDailyFetch()
}

sealed class MicroDailyFetch {
    data class Ok(
        val days: List<MicroDayEntry>,
    ) : MicroDailyFetch()

    data class Failed(
        val message: String,
    ) : MicroDailyFetch()
}

/** Common shape of one body-composition row, raw or median — shared rendering in the UI layer. */
interface MeasurementLike {
    val id: Long
    val date: String
    val weightKg: Double?
    val bodyFatPct: Double?
    val skeletalMusclePct: Double?
    val visceralFatLevel: Long?
    val restingMetabolismKcal: Long?
}

/** One `measurements` row (`report/measurements`) — a single logged body-composition entry. */
data class BodyMeasurement(
    override val id: Long,
    override val date: String,
    override val weightKg: Double? = null,
    override val bodyFatPct: Double? = null,
    override val skeletalMusclePct: Double? = null,
    override val visceralFatLevel: Long? = null,
    override val restingMetabolismKcal: Long? = null,
) : MeasurementLike

sealed class MeasurementsFetch {
    data class Ok(
        val measurements: List<BodyMeasurement>,
    ) : MeasurementsFetch()

    data class Failed(
        val message: String,
    ) : MeasurementsFetch()
}

/**
 * One `report/measurements/medians` row — the median of each field over its trailing
 * `window`-day calendar window (same shape as `body measurement medians`). [n] is how many
 * daily samples fed that window (fields with sparser coverage are still medianed over
 * whichever samples have them; [n] is the window's day count, not a per-field count).
 */
data class MeasurementMedian(
    override val id: Long,
    override val date: String,
    override val weightKg: Double? = null,
    override val bodyFatPct: Double? = null,
    override val skeletalMusclePct: Double? = null,
    override val visceralFatLevel: Long? = null,
    override val restingMetabolismKcal: Long? = null,
    val n: Long,
) : MeasurementLike

sealed class MeasurementMediansFetch {
    data class Ok(
        val medians: List<MeasurementMedian>,
    ) : MeasurementMediansFetch()

    data class Failed(
        val message: String,
    ) : MeasurementMediansFetch()
}

/**
 * One body-composition field's non-null `(date, value)` series with OLS regression + 95% CI
 * at each point (`report/measurements/regression`) — mirrors `report html`'s trend charts.
 * `dates` is chronologically ascending (oldest first), unlike [BodyMeasurement]/[MeasurementMedian]
 * lists which are newest-first: a trend chart reads left-to-right in time. `reg`/`ciLo`/`ciHi`/
 * [rSquared] are all null when fewer than 2 points have data — [dates]/[values] are still
 * populated so the observed points alone can still be plotted.
 */
data class RegressionSeries(
    val dates: List<String>,
    val values: List<Double>,
    val reg: List<Double?>,
    val ciLo: List<Double?>,
    val ciHi: List<Double?>,
    val rSquared: Double?,
)

/** `report/measurements/regression` response, one [RegressionSeries] per body-composition field. */
data class MeasurementRegression(
    val weightKg: RegressionSeries?,
    val bodyFatPct: RegressionSeries?,
    val skeletalMusclePct: RegressionSeries?,
    val visceralFatLevel: RegressionSeries?,
    val restingMetabolismKcal: RegressionSeries?,
)

sealed class MeasurementRegressionFetch {
    data class Ok(
        val regression: MeasurementRegression,
    ) : MeasurementRegressionFetch()

    data class Failed(
        val message: String,
    ) : MeasurementRegressionFetch()
}

/**
 * Which computed report to export/share — shared by the Export screen and
 * the Reports screens' Share button, which pass the same `report_type`
 * values to `EngineClient.exportNutritionReport` / `exportMeasurementsReport`.
 */
enum class ExportReportType(
    val wire: String,
) {
    MACROS("macros"),
    EXTENDED("extended"),
    MICROS("micros"),
    MEASUREMENTS("measurements"),
}

/** One Reports-screen Share tap's plain-text result (`GET /report/share`, always `format=text`). */
sealed class ReportShareFetch {
    data class Ok(
        val content: String,
    ) : ReportShareFetch()

    data class Failed(
        val message: String,
    ) : ReportShareFetch()
}

/**
 * Parsing for the engine's daily nutrition (macros, extended, micros) and
 * measurement report results.
 */
fun parseDailyBody(body: String): NutritionDailyFetch {
    val json =
        runCatching { JSONObject(body) }.getOrNull()
            ?: return NutritionDailyFetch.Failed("invalid JSON")
    val report =
        json.optJSONObject("report")
            ?: return NutritionDailyFetch.Failed("missing report")
    val daysArr = report.optJSONArray("days") ?: JSONArray()
    val days = ArrayList<NutritionDayEntry>(daysArr.length())
    for (i in 0 until daysArr.length()) {
        val row = daysArr.optJSONObject(i) ?: continue
        val date = row.optString("date")
        if (date.isEmpty()) continue
        val totals = row.optJSONObject("totals") ?: JSONObject()
        days +=
            NutritionDayEntry(
                date = date,
                totalConsumedItems = row.optLong("total_consumed_items", 0),
                totals =
                    MacroTotals(
                        energyKcal = totals.optDoubleOrNull("energy_kcal"),
                        proteinG = totals.optDoubleOrNull("protein_g"),
                        carbohydratesG = totals.optDoubleOrNull("carbohydrates_g"),
                        fatG = totals.optDoubleOrNull("fat_g"),
                        fiberG = totals.optDoubleOrNull("fiber_g"),
                        sugarsG = totals.optDoubleOrNull("sugars_g"),
                        saturatedFatG = totals.optDoubleOrNull("saturated_fat_g"),
                        transFatG = totals.optDoubleOrNull("trans_fat_g"),
                        monounsaturatedFatG = totals.optDoubleOrNull("monounsaturated_fat_g"),
                        polyunsaturatedFatG = totals.optDoubleOrNull("polyunsaturated_fat_g"),
                        cholesterolMg = totals.optDoubleOrNull("cholesterol_mg"),
                        addedSugarsG = totals.optDoubleOrNull("added_sugars_g"),
                    ),
                issues = row.optStringList("issues"),
            )
    }
    return NutritionDailyFetch.Ok(days)
}

fun parseMicroBody(body: String): MicroDailyFetch {
    val json =
        runCatching { JSONObject(body) }.getOrNull()
            ?: return MicroDailyFetch.Failed("invalid JSON")
    val report =
        json.optJSONObject("report")
            ?: return MicroDailyFetch.Failed("missing report")
    val daysArr = report.optJSONArray("days") ?: JSONArray()
    val days = ArrayList<MicroDayEntry>(daysArr.length())
    for (i in 0 until daysArr.length()) {
        val row = daysArr.optJSONObject(i) ?: continue
        val date = row.optString("date")
        if (date.isEmpty()) continue
        val cells = ArrayList<MicroCell>()
        val micros = row.optJSONObject("micronutrients")
        micros?.keys()?.forEach { tag ->
            val cell = micros.optJSONObject(tag) ?: return@forEach
            cells += microCellFrom(tag, cell)
        }
        val untagged = row.optJSONArray("untagged") ?: JSONArray()
        for (j in 0 until untagged.length()) {
            val cell = untagged.optJSONObject(j) ?: continue
            cells += microCellFrom(cell.optString("name", "?"), cell)
        }
        cells.sortBy { it.name.lowercase() }
        days +=
            MicroDayEntry(
                date = date,
                totalConsumedItems = row.optLong("total_consumed_items", 0),
                cells = cells,
                issues = row.optStringList("issues"),
            )
    }
    return MicroDailyFetch.Ok(days)
}

fun parseMeasurementsBody(body: String): MeasurementsFetch {
    val json =
        runCatching { JSONObject(body) }.getOrNull()
            ?: return MeasurementsFetch.Failed("invalid JSON")
    val arr =
        json.optJSONArray("measurements")
            ?: return MeasurementsFetch.Failed("missing measurements")
    val out = ArrayList<BodyMeasurement>(arr.length())
    for (i in 0 until arr.length()) {
        val row = arr.optJSONObject(i) ?: continue
        val id = row.optLong("id", Long.MIN_VALUE)
        val date = row.optString("date")
        if (id == Long.MIN_VALUE || date.isEmpty()) continue
        out +=
            BodyMeasurement(
                id = id,
                date = date,
                weightKg = row.optDoubleOrNull("weight_kg"),
                bodyFatPct = row.optDoubleOrNull("body_fat_pct"),
                skeletalMusclePct = row.optDoubleOrNull("skeletal_muscle_pct"),
                visceralFatLevel = row.optLongOrNull("visceral_fat_level"),
                restingMetabolismKcal = row.optLongOrNull("resting_metabolism_kcal"),
            )
    }
    return MeasurementsFetch.Ok(out)
}

fun parseMediansBody(body: String): MeasurementMediansFetch {
    val json =
        runCatching { JSONObject(body) }.getOrNull()
            ?: return MeasurementMediansFetch.Failed("invalid JSON")
    val arr =
        json.optJSONArray("medians")
            ?: return MeasurementMediansFetch.Failed("missing medians")
    val out = ArrayList<MeasurementMedian>(arr.length())
    for (i in 0 until arr.length()) {
        val row = arr.optJSONObject(i) ?: continue
        val id = row.optLong("id", Long.MIN_VALUE)
        val date = row.optString("date")
        if (id == Long.MIN_VALUE || date.isEmpty()) continue
        out +=
            MeasurementMedian(
                id = id,
                date = date,
                weightKg = row.optDoubleOrNull("weight_kg"),
                bodyFatPct = row.optDoubleOrNull("body_fat_pct"),
                skeletalMusclePct = row.optDoubleOrNull("skeletal_muscle_pct"),
                visceralFatLevel = row.optLongOrNull("visceral_fat_level"),
                restingMetabolismKcal = row.optLongOrNull("resting_metabolism_kcal"),
                n = row.optLong("n", 0),
            )
    }
    return MeasurementMediansFetch.Ok(out)
}

fun parseMeasurementRegressionBody(body: String): MeasurementRegressionFetch {
    val json =
        runCatching { JSONObject(body) }.getOrNull()
            ?: return MeasurementRegressionFetch.Failed("invalid JSON")
    val metrics =
        json.optJSONObject("metrics")
            ?: return MeasurementRegressionFetch.Failed("missing metrics")
    return MeasurementRegressionFetch.Ok(
        MeasurementRegression(
            weightKg = parseRegressionSeries(metrics.optJSONObject("weight_kg")),
            bodyFatPct = parseRegressionSeries(metrics.optJSONObject("body_fat_pct")),
            skeletalMusclePct = parseRegressionSeries(metrics.optJSONObject("skeletal_muscle_pct")),
            visceralFatLevel = parseRegressionSeries(metrics.optJSONObject("visceral_fat_level")),
            restingMetabolismKcal = parseRegressionSeries(metrics.optJSONObject("resting_metabolism_kcal")),
        ),
    )
}

/** Parsing for the engine's export-report calls. */
fun parseShareBody(body: String): ReportShareFetch {
    val json =
        runCatching { JSONObject(body) }.getOrNull()
            ?: return ReportShareFetch.Failed("invalid JSON")
    if (!json.has("content")) return ReportShareFetch.Failed("missing content")
    return ReportShareFetch.Ok(json.optString("content"))
}

private fun parseRegressionSeries(json: JSONObject?): RegressionSeries? {
    if (json == null) return null
    val dates = json.optStringList("dates")
    val values = json.optJSONArray("values") ?: JSONArray()
    val reg = json.optJSONArray("reg") ?: JSONArray()
    val ciLo = json.optJSONArray("ci_lo") ?: JSONArray()
    val ciHi = json.optJSONArray("ci_hi") ?: JSONArray()
    return RegressionSeries(
        dates = dates,
        values = (0 until values.length()).map { values.optDouble(it) },
        reg = (0 until reg.length()).map { reg.optDoubleOrNull(it) },
        ciLo = (0 until ciLo.length()).map { ciLo.optDoubleOrNull(it) },
        ciHi = (0 until ciHi.length()).map { ciHi.optDoubleOrNull(it) },
        rSquared = json.optDoubleOrNull("r_squared"),
    )
}

private fun microCellFrom(
    key: String,
    cell: JSONObject,
): MicroCell =
    MicroCell(
        key = key,
        name = cell.optString("name", key),
        unit = cell.optString("unit", ""),
        totalAmount = cell.optDouble("total_amount", 0.0),
    )

private fun JSONObject.optDoubleOrNull(key: String): Double? {
    if (!has(key) || isNull(key)) return null
    val v = optDouble(key, Double.NaN)
    return v.takeIf { it.isFinite() }
}

private fun JSONObject.optLongOrNull(key: String): Long? {
    if (!has(key) || isNull(key)) return null
    return optLong(key)
}

private fun JSONArray.optDoubleOrNull(index: Int): Double? {
    if (isNull(index)) return null
    val v = optDouble(index, Double.NaN)
    return v.takeIf { it.isFinite() }
}

private fun JSONObject.optStringList(key: String): List<String> {
    val arr = optJSONArray(key) ?: return emptyList()
    val out = ArrayList<String>(arr.length())
    for (i in 0 until arr.length()) {
        val s = arr.optString(i, "")
        if (s.isNotEmpty()) out += s
    }
    return out
}
