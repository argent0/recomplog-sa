package com.recomplog.chat.data

import org.json.JSONArray
import org.json.JSONObject

/** One bundled FDC reference food hit. */
data class FoundationHit(
    val fdcId: Long,
    val description: String,
    val category: String?,
    val score: Double?,
)

sealed class FoundationFetch {
    data class Ok(
        val foods: List<FoundationHit>,
    ) : FoundationFetch()

    data class Failed(
        val message: String,
    ) : FoundationFetch()
}

/**
 * Parses the engine's foundation-search result
 * (`NativeEngine.searchFoundation`): `{"foods": [...]}`. Mirrors
 * `CatalogFetch.kt`'s `parseBody`.
 */
fun parseFoundationBody(body: String): FoundationFetch {
    val json =
        runCatching { JSONObject(body) }.getOrNull()
            ?: return FoundationFetch.Failed("invalid JSON")
    val arr: JSONArray =
        json.optJSONArray("foods")
            ?: return FoundationFetch.Failed("missing foods")
    val out = ArrayList<FoundationHit>(arr.length())
    for (i in 0 until arr.length()) {
        val row = arr.optJSONObject(i) ?: continue
        val fdcId = row.optLong("fdc_id", Long.MIN_VALUE)
        val description = row.optString("description").trim()
        if (fdcId == Long.MIN_VALUE || description.isEmpty()) continue
        out +=
            FoundationHit(
                fdcId = fdcId,
                description = description,
                category = row.optStringOrNull("category"),
                score = row.optDoubleOrNull("score"),
            )
    }
    return FoundationFetch.Ok(out)
}

private fun JSONObject.optStringOrNull(key: String): String? {
    if (!has(key) || isNull(key)) return null
    return optString(key).trim().ifEmpty { null }
}

private fun JSONObject.optDoubleOrNull(key: String): Double? {
    if (!has(key) || isNull(key)) return null
    val v = optDouble(key, Double.NaN)
    return v.takeIf { it.isFinite() }
}
