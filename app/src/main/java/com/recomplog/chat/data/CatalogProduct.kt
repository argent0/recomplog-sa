package com.recomplog.chat.data

/** One row from `GET /products` (or the local cache of that catalog). */
data class CatalogProduct(
    val hostId: Long,
    val name: String,
    val kind: String? = null,
    val referenceQuantity: Double? = null,
    val referenceUnit: String? = null,
    val unitKind: String? = null,
    val score: Double? = null,
)

/** A pickable composer chip: session-local def and/or cached host catalog. */
data class ProductHit(
    val name: String,
    val productId: Long? = null,
    val kind: String? = null,
    val referenceQuantity: Double? = null,
    val referenceUnit: String? = null,
    val unitKind: String? = null,
    val fromSession: Boolean = false,
)
