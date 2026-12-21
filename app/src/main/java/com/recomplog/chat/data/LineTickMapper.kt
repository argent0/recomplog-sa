package com.recomplog.chat.data

/**
 * Map host `/rcl/check` (or status) lines onto Room draft rows.
 *
 * Primary key is origin **bucket** + emit order inside the bucket, not source
 * line numbers. Checker diagnostics still attach via [ServeDiagnostic.line]
 * against a freshly emitted source.
 */
object LineTickMapper {
    fun apply(
        doc: DraftDocument,
        lines: List<StatusLine>,
        diagnostics: List<ServeDiagnostic> = emptyList(),
        source: String? = null,
    ): DraftDocument {
        val consTicks = HashMap<Long, LocalSyncTick>()
        val scaleTicks = HashMap<Long, LocalSyncTick>()
        val sleepTicks = HashMap<Long, LocalSyncTick>()
        val productTicks = HashMap<Long, LocalSyncTick>()
        val consErr = HashMap<Long, String>()
        val scaleErr = HashMap<Long, String>()
        val sleepErr = HashMap<Long, String>()
        val productErr = HashMap<Long, String>()

        val consumptions = doc.consumptions.toMutableList()
        val usedCons = mutableSetOf<Long>()
        val usedScale = mutableSetOf<Long>()
        val usedSleep = mutableSetOf<Long>()
        val usedProducts = mutableSetOf<Long>()

        for (line in lines) {
            val tick = LocalSyncTick.fromHostWrite(line.write)
            val bucket = line.bucket.orEmpty()
            when {
                bucket.startsWith("Consumption/") -> {
                    val rest = bucket.removePrefix("Consumption/")
                    val date = rest.substringBefore('/')
                    val time = rest.substringAfter('/', missingDelimiterValue = "")
                    val match =
                        consumptions.firstOrNull { c ->
                            c.localId !in usedCons &&
                                c.date == date &&
                                RclEmit.normalizeTime(c.time) == RclEmit.normalizeTime(time)
                        }
                    if (match != null) {
                        usedCons += match.localId
                        consTicks[match.localId] = tick
                    }
                }
                bucket.startsWith("Scale/") -> {
                    val date = bucket.removePrefix("Scale/")
                    val match = doc.scale.firstOrNull { it.localId !in usedScale && it.date == date }
                    if (match != null) {
                        usedScale += match.localId
                        scaleTicks[match.localId] = tick
                    }
                }
                bucket.startsWith("Sleep/") -> {
                    val date = bucket.removePrefix("Sleep/")
                    val match = doc.sleep.firstOrNull { it.localId !in usedSleep && it.date == date }
                    if (match != null) {
                        usedSleep += match.localId
                        sleepTicks[match.localId] = tick
                    }
                }
                else -> {
                    val match =
                        if (line.productId != null) {
                            doc.products.firstOrNull {
                                it.localId !in usedProducts && it.productId == line.productId
                            }
                        } else {
                            doc.products.firstOrNull { it.localId !in usedProducts }
                        }
                    if (match != null) {
                        usedProducts += match.localId
                        productTicks[match.localId] = tick
                    }
                }
            }
        }

        if (source != null) {
            val sourceLines = source.split('\n')
            for (diag in diagnostics) {
                if (!diag.severity.equals("error", true)) continue
                val lineNo = diag.line ?: continue
                val text = sourceLines.getOrNull(lineNo - 1) ?: continue
                attachError(doc, text, diag.message, consErr, scaleErr, sleepErr, productErr)
            }
        }

        return doc.copy(
            products =
                doc.products.map { p ->
                    p.copy(
                        syncTick = productTicks[p.localId] ?: p.syncTick,
                        checkError = productErr[p.localId],
                    )
                },
            consumptions =
                doc.consumptions.map { c ->
                    c.copy(
                        syncTick = consTicks[c.localId] ?: c.syncTick,
                        checkError = consErr[c.localId],
                    )
                },
            scale =
                doc.scale.map { s ->
                    s.copy(
                        syncTick = scaleTicks[s.localId] ?: s.syncTick,
                        checkError = scaleErr[s.localId],
                    )
                },
            sleep =
                doc.sleep.map { s ->
                    s.copy(
                        syncTick = sleepTicks[s.localId] ?: s.syncTick,
                        checkError = sleepErr[s.localId],
                    )
                },
        )
    }

    fun lockCommitted(doc: DraftDocument): DraftDocument =
        doc.copy(
            products = doc.products.map { if (it.syncTick.isUncommitted()) it else it.copy(syncTick = LocalSyncTick.LOCKED) },
            consumptions =
                doc.consumptions.map {
                    if (it.syncTick.isUncommitted()) it else it.copy(syncTick = LocalSyncTick.LOCKED)
                },
            scale = doc.scale.map { if (it.syncTick.isUncommitted()) it else it.copy(syncTick = LocalSyncTick.LOCKED) },
            sleep = doc.sleep.map { if (it.syncTick.isUncommitted()) it else it.copy(syncTick = LocalSyncTick.LOCKED) },
        )

    fun markFlushed(doc: DraftDocument): DraftDocument =
        doc.copy(
            products = doc.products.map { it.copy(syncTick = LocalSyncTick.FLUSHED, checkError = null) },
            consumptions = doc.consumptions.map { it.copy(syncTick = LocalSyncTick.FLUSHED, checkError = null) },
            scale = doc.scale.map { it.copy(syncTick = LocalSyncTick.FLUSHED, checkError = null) },
            sleep = doc.sleep.map { it.copy(syncTick = LocalSyncTick.FLUSHED, checkError = null) },
        )

    private fun attachError(
        doc: DraftDocument,
        text: String,
        message: String,
        consErr: MutableMap<Long, String>,
        scaleErr: MutableMap<Long, String>,
        sleepErr: MutableMap<Long, String>,
        productErr: MutableMap<Long, String>,
    ) {
        for (p in doc.products) {
            if (text.contains("\"${p.name}\"")) {
                productErr[p.localId] = message
                return
            }
        }
        for (c in doc.consumptions) {
            if (text.contains("\"${c.name}\"")) {
                consErr[c.localId] = message
                return
            }
        }
        if (text.contains("weight_kg") || text.contains("Scale")) {
            doc.scale.firstOrNull()?.let { scaleErr[it.localId] = message }
            return
        }
        if (text.contains("Sleep") || text.contains("total_sleep") || text.contains("bedtime")) {
            doc.sleep.firstOrNull()?.let { sleepErr[it.localId] = message }
        }
    }
}
