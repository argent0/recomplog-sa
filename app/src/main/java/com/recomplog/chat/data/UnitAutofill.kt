package com.recomplog.chat.data

/**
 * A product has one unit kind. Composer autofills the consumption unit from
 * catalog `reference_unit` / `unit_kind` — never a g/ml/unit picker when known.
 *
 * Canonical kinds match host `nutrition_units::UnitKind`: mass → `g`,
 * volume → `ml`, package → `unit`.
 */
object UnitAutofill {
    const val MASS = "g"
    const val VOLUME = "ml"
    const val PACKAGE = "unit"

    val UNKNOWN_UNITS: List<String> = listOf(MASS, VOLUME, PACKAGE)

    fun unitFor(
        referenceUnit: String?,
        unitKind: String?,
    ): String? {
        val ru = referenceUnit?.trim()?.takeIf { it.isNotEmpty() }
        if (ru != null) return ru
        return when (unitKind?.trim()?.lowercase()) {
            "mass" -> MASS
            "volume" -> VOLUME
            "package" -> PACKAGE
            else -> null
        }
    }

    fun unitFor(hit: ProductHit): String? = unitFor(hit.referenceUnit, hit.unitKind)

    fun unitFor(product: DraftProduct): String? = unitFor(product.referenceUnit, null)

    fun unitFor(product: CatalogProduct): String? = unitFor(product.referenceUnit, product.unitKind)

    fun isKnown(
        referenceUnit: String?,
        unitKind: String?,
    ): Boolean = unitFor(referenceUnit, unitKind) != null
}
