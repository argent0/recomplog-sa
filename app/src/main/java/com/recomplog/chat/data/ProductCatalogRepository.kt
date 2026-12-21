package com.recomplog.chat.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ProductCatalogRepository(
    private val dao: ProductCacheDao,
    private val client: CatalogClient,
) {
    fun observeCache(): Flow<List<CatalogProduct>> = dao.observeAll().map { rows -> rows.map { it.toModel() } }

    suspend fun listCache(): List<CatalogProduct> = dao.listAll().map { it.toModel() }

    /**
     * Search the engine and merge into the cache. Failures leave existing rows so
     * offline search still works.
     */
    suspend fun refresh(query: String): CatalogFetch {
        val result = client.fetch(query)
        if (result is CatalogFetch.Ok) {
            val now = System.currentTimeMillis()
            dao.upsertAll(result.products.map { it.toEntity(now) })
        }
        return result
    }
}

internal fun ProductCacheEntity.toModel(): CatalogProduct =
    CatalogProduct(
        hostId = hostId,
        name = name,
        kind = kind,
        referenceQuantity = referenceQuantity,
        referenceUnit = referenceUnit,
        unitKind = unitKind,
    )

internal fun CatalogProduct.toEntity(cachedAtEpochMs: Long): ProductCacheEntity =
    ProductCacheEntity(
        hostId = hostId,
        name = name,
        kind = kind,
        referenceQuantity = referenceQuantity,
        referenceUnit = referenceUnit,
        unitKind = unitKind,
        cachedAtEpochMs = cachedAtEpochMs,
    )
