package com.recomplog.chat.data

/** Rank chips for the composer: session defs first, then cached catalog. */
object ProductSearch {
    const val LIMIT = 12

    fun suggest(
        query: String,
        sessionProducts: List<DraftProduct>,
        cache: List<CatalogProduct>,
        hostHits: List<CatalogProduct> = emptyList(),
        limit: Int = LIMIT,
    ): List<ProductHit> {
        val q = query.trim().trim('"')
        val sessionHits =
            sessionProducts
                .filter { q.isEmpty() || it.name.contains(q, ignoreCase = true) }
                .map { it.toHit() }
                .sortedWith(rankByQuery(q))
        if (q.isEmpty()) {
            return sessionHits.take(limit)
        }
        val sessionNames = sessionHits.map { it.name.lowercase() }.toSet()
        val catalogHits =
            if (hostHits.isNotEmpty()) {
                // Host already ranked (`GET /products?q=`); do not re-filter
                // with contains() — fuzzy hits may not include the substring.
                hostHits
                    .filter { it.name.lowercase() !in sessionNames }
                    .map { it.toHit() }
            } else {
                cache
                    .filter { it.name.contains(q, ignoreCase = true) }
                    .filter { it.name.lowercase() !in sessionNames }
                    .map { it.toHit() }
                    .sortedWith(rankByQuery(q))
            }
        return (sessionHits + catalogHits).take(limit)
    }

    private fun rankByQuery(q: String): Comparator<ProductHit> =
        compareBy<ProductHit> {
            when {
                it.name.equals(q, ignoreCase = true) -> 0
                it.name.startsWith(q, ignoreCase = true) -> 1
                else -> 2
            }
        }.thenBy { it.name.lowercase() }

    fun resolve(
        query: String,
        selected: ProductHit?,
        sessionProducts: List<DraftProduct>,
        cache: List<CatalogProduct>,
    ): ProductHit? {
        val q = stripSurroundingQuotes(query)
        if (q.isEmpty()) return null
        if (selected != null && selected.name.equals(q, ignoreCase = true)) {
            return selected
        }
        sessionProducts.firstOrNull { it.name.equals(q, ignoreCase = true) }?.let {
            return it.toHit()
        }
        cache.firstOrNull { it.name.equals(q, ignoreCase = true) }?.let {
            return it.toHit()
        }
        return null
    }

    fun stripSurroundingQuotes(raw: String): String {
        var t = raw.trim()
        if (t.length >= 2 && t.startsWith('"') && t.endsWith('"')) {
            t = t.substring(1, t.length - 1).trim()
        }
        return t
    }
}

internal fun DraftProduct.toHit(): ProductHit =
    ProductHit(
        name = name,
        productId = productId,
        kind = kind,
        referenceQuantity = referenceQuantity,
        referenceUnit = referenceUnit,
        unitKind = null,
        fromSession = true,
    )

internal fun CatalogProduct.toHit(): ProductHit =
    ProductHit(
        name = name,
        productId = hostId,
        kind = kind,
        referenceQuantity = referenceQuantity,
        referenceUnit = referenceUnit,
        unitKind = unitKind,
        fromSession = false,
    )
