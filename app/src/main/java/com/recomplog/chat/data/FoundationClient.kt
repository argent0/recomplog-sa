package com.recomplog.chat.data

import com.recomplog.chat.standalone.EngineClient
import com.recomplog.chat.standalone.errorMessageOf
import com.recomplog.chat.standalone.httpCodeOf
import java.util.Locale

/**
 * USDA FDC reference-food search through [EngineClient.searchFoundation];
 * parsing (`parseFoundationBody`) lives in `FoundationFetch.kt`.
 *
 * Passes the device's current language tag
 * ([Locale.toLanguageTag]) down to the engine so a query matches — and a hit
 * displays as — a vendored translation when one is registered
 * (recomplog-core's `FOUNDATION_I18N`) for that language; unregistered
 * languages (including English) get the English data.
 */
class FoundationClient(
    private val engine: EngineClient,
) {
    suspend fun fetch(query: String): FoundationFetch {
        val raw = engine.searchFoundation(query, lang = Locale.getDefault().toLanguageTag())
        val httpCode = httpCodeOf(raw)
        if (httpCode !in 200..299) {
            return FoundationFetch.Failed(errorMessageOf(raw, httpCode))
        }
        return parseFoundationBody(raw)
    }
}
