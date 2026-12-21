package com.recomplog.chat.data

import org.json.JSONArray
import org.json.JSONObject

sealed class CatalogFetch {
    data class Ok(
        val products: List<CatalogProduct>,
    ) : CatalogFetch()

    data class Failed(
        val message: String,
    ) : CatalogFetch()
}

/**
 * Parses the engine's product-search result (`NativeEngine.searchProducts`):
 * `{"products": [...]}`.
 */
fun parseBody(body: String): CatalogFetch {
    val json =
        runCatching { JSONObject(body) }.getOrNull()
            ?: return CatalogFetch.Failed("invalid JSON")
    val arr: JSONArray =
        json.optJSONArray("products")
            ?: return CatalogFetch.Failed("missing products")
    val out = ArrayList<CatalogProduct>(arr.length())
    for (i in 0 until arr.length()) {
        val row = arr.optJSONObject(i) ?: continue
        val id = row.optLong("id", Long.MIN_VALUE)
        val name = row.optString("name").trim()
        if (id == Long.MIN_VALUE || name.isEmpty()) continue
        out +=
            CatalogProduct(
                hostId = id,
                name = name,
                kind = row.optStringOrNull("kind"),
                referenceQuantity = row.optDoubleOrNull("reference_quantity"),
                referenceUnit = row.optStringOrNull("reference_unit"),
                unitKind = row.optStringOrNull("unit_kind"),
                score = row.optDoubleOrNull("score"),
            )
    }
    return CatalogFetch.Ok(out)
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
