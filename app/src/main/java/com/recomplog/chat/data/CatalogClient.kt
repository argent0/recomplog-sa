package com.recomplog.chat.data

import com.recomplog.chat.standalone.EngineClient
import com.recomplog.chat.standalone.errorMessageOf
import com.recomplog.chat.standalone.httpCodeOf

/**
 * Product search through [EngineClient.searchProducts]; parsing
 * (`parseBody`) lives in `CatalogFetch.kt`.
 */
class CatalogClient(
    private val engine: EngineClient,
) {
    suspend fun fetch(query: String): CatalogFetch {
        val raw = engine.searchProducts(query)
        val httpCode = httpCodeOf(raw)
        if (httpCode !in 200..299) {
            return CatalogFetch.Failed(errorMessageOf(raw, httpCode))
        }
        return parseBody(raw)
    }
}
