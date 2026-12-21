package com.recomplog.chat.data

/**
 * Build a local [DraftConsumption] (and optional session-local [DraftProduct])
 * from structured composer fields. Never snapshots catalog macros onto the row.
 */
object ComposerSend {
    data class Plan(
        val consumption: DraftConsumption,
        val newProduct: DraftProduct?,
    )

    fun plan(
        nameRaw: String,
        quantityRaw: String,
        selected: ProductHit?,
        sessionProducts: List<DraftProduct>,
        cache: List<CatalogProduct>,
        unknownUnit: String,
        date: String,
        time: String,
        allowMidnight: Boolean = false,
    ): Plan {
        val name = ProductSearch.stripSurroundingQuotes(nameRaw)
        require(name.isNotEmpty()) { "Product name is required" }
        require('"' !in name && '\n' !in name && '\r' !in name) {
            "Product name must not contain quotes"
        }
        val qty = quantityRaw.trim().replace(',', '.').toDoubleOrNull()
        require(qty != null) { "Quantity must be a number" }
        require(qty > 0.0 && qty.isFinite()) { "Quantity must be greater than zero" }
        require(date.trim().isNotEmpty()) { "Date is required" }
        require(time.trim().isNotEmpty()) { "Time is required" }

        val hit = ProductSearch.resolve(name, selected, sessionProducts, cache)
        val unit =
            if (hit != null) {
                val resolved =
                    UnitAutofill.unitFor(hit) ?: unknownUnit.trim().ifEmpty { null }
                require(resolved != null) { "Product has no unit" }
                resolved
            } else {
                val u = unknownUnit.trim()
                require(u.isNotEmpty()) { "Unit is required" }
                u
            }
        EventTimePolicy.refuseMidnight(time, allowMidnight)

        val newProduct =
            if (hit == null) {
                DraftProduct(
                    name = name,
                    referenceUnit = unit,
                )
            } else {
                null
            }

        val consumption =
            DraftConsumption(
                date = date.trim(),
                time = time.trim(),
                productId = hit?.productId,
                name = name,
                quantity = qty,
                unit = unit,
                allowMidnight = allowMidnight,
            )
        return Plan(consumption = consumption, newProduct = newProduct)
    }
}
