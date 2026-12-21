package com.recomplog.chat.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.util.UUID

class DraftRepository(
    private val draftDao: DraftDao,
    private val sessionDao: SessionDao,
) {
    /** Ensure an outbox row exists for a newly created session. */
    suspend fun ensureOutbox(sessionId: String) {
        if (draftDao.getOutbox(sessionId) == null) {
            draftDao.insertOutbox(
                OutboxEntity(
                    sessionId = sessionId,
                    dirty = false,
                    updatedAtEpochMs = System.currentTimeMillis(),
                ),
            )
        }
    }

    suspend fun loadDocument(sessionId: String): DraftDocument {
        val session =
            sessionDao.getById(sessionId)
                ?: error("session not found: $sessionId")
        return DraftDocument(
            uuid = session.id,
            tz = session.tz,
            products = draftDao.listProducts(sessionId).map { it.toModel() },
            consumptions = draftDao.listConsumptions(sessionId).map { it.toModel() },
            scale = draftDao.listScale(sessionId).map { it.toModel() },
            sleep = draftDao.listSleep(sessionId).map { it.toModel() },
        )
    }

    fun observeDocument(sessionId: String): Flow<DraftDocument?> =
        combine(
            sessionDao.observeById(sessionId),
            draftDao.observeProducts(sessionId),
            draftDao.observeConsumptions(sessionId),
            draftDao.observeScale(sessionId),
            draftDao.observeSleep(sessionId),
        ) { session, products, consumptions, scale, sleep ->
            session?.let {
                DraftDocument(
                    uuid = it.id,
                    tz = it.tz,
                    products = products.map { p -> p.toModel() },
                    consumptions = consumptions.map { c -> c.toModel() },
                    scale = scale.map { s -> s.toModel() },
                    sleep = sleep.map { s -> s.toModel() },
                )
            }
        }

    fun observeOutbox(sessionId: String): Flow<OutboxEntity?> = draftDao.observeOutbox(sessionId)

    fun observeDirtyOutboxes(): Flow<List<OutboxEntity>> = draftDao.observeDirtyOutboxes()

    suspend fun listDirtyOutboxes(): List<OutboxEntity> = draftDao.listDirtyOutboxes()

    /** Emit canonical `.rcl` for the session (empty body → UUID + TZ only). */
    suspend fun emitSource(sessionId: String): String = RclEmit.emitSource(loadDocument(sessionId))

    suspend fun recordFlushAttempt(
        sessionId: String,
        dirty: Boolean,
        lastError: String?,
        now: Long = System.currentTimeMillis(),
    ) {
        draftDao.updateOutbox(sessionId, dirty, lastError, now, now)
    }

    suspend fun persistFlushSuccess(
        sessionId: String,
        source: String,
        flushedDoc: DraftDocument,
        firstLoadedAt: String?,
        mutableUntil: String?,
        now: Long = System.currentTimeMillis(),
    ) {
        val current = loadDocument(sessionId)
        val merged = mergeFlushedTicks(current, flushedDoc)
        saveMappedDocument(sessionId, merged)
        val stillDirty = RclEmit.emitSource(loadDocument(sessionId)) != source
        val outbox =
            draftDao.getOutbox(sessionId)
                ?: error("outbox missing for $sessionId")
        draftDao.updateOutboxRow(
            outbox.copy(
                dirty = stillDirty,
                lastError = null,
                lastAttemptEpochMs = now,
                updatedAtEpochMs = now,
                lastFlushedSource = source,
                lastFlushedJson = DraftSnapshot.encode(flushedDoc),
            ),
        )
        val session = sessionDao.getById(sessionId) ?: return
        sessionDao.update(
            session.copy(
                hostState = SessionEntity.HOST_STATE_LOADED,
                firstLoadedAt = firstLoadedAt ?: session.firstLoadedAt,
                mutableUntil = mutableUntil ?: session.mutableUntil,
                staleSinceEpochMs = null,
            ),
        )
    }

    suspend fun persistMappedDocument(
        sessionId: String,
        mapped: DraftDocument,
    ) {
        saveMappedDocument(sessionId, mapped)
    }

    suspend fun markStale(
        sessionId: String,
        firstLoadedAt: String?,
        mutableUntil: String?,
        now: Long = System.currentTimeMillis(),
    ) {
        val session = sessionDao.getById(sessionId) ?: return
        val locked = LineTickMapper.lockCommitted(loadDocument(sessionId))
        saveMappedDocument(sessionId, locked)
        sessionDao.update(
            session.copy(
                hostState = SessionEntity.HOST_STATE_STALE,
                firstLoadedAt = firstLoadedAt ?: session.firstLoadedAt,
                mutableUntil = mutableUntil ?: session.mutableUntil,
                staleSinceEpochMs = session.staleSinceEpochMs ?: now,
            ),
        )
        draftDao.updateOutbox(sessionId, dirty = false, lastError = null, lastAttemptEpochMs = now, updatedAtEpochMs = now)
    }

    /**
     * Move uncommitted rows to a new UUID; restore the old chat from the last
     * flush snapshot as read-only. Does not bump the old session's activity.
     */
    suspend fun continueInNewSession(
        oldSessionId: String,
        now: Long = System.currentTimeMillis(),
    ): SessionEntity {
        val old = sessionDao.getById(oldSessionId) ?: error("session not found: $oldSessionId")
        require(old.isFrozen) { "session is not frozen" }
        val current = loadDocument(oldSessionId)
        require(DraftSnapshot.hasUncommitted(current)) { "no uncommitted edits" }
        val snapshot =
            DraftSnapshot.decode(draftDao.getOutbox(oldSessionId)?.lastFlushedJson)
                ?: DraftDocument(uuid = old.id, tz = old.tz)
        val moving =
            DraftSnapshot.uncommittedOf(current).let { doc ->
                doc.copy(
                    products = doc.products.map { it.copy(localId = 0, syncTick = LocalSyncTick.UNFLUSHED, checkError = null) },
                    consumptions =
                        doc.consumptions.map {
                            it.copy(localId = 0, syncTick = LocalSyncTick.UNFLUSHED, checkError = null)
                        },
                    scale = doc.scale.map { it.copy(localId = 0, syncTick = LocalSyncTick.UNFLUSHED, checkError = null) },
                    sleep = doc.sleep.map { it.copy(localId = 0, syncTick = LocalSyncTick.UNFLUSHED, checkError = null) },
                )
            }
        val restored =
            LineTickMapper
                .lockCommitted(
                    snapshot.copy(uuid = old.id, tz = old.tz).let { LineTickMapper.markFlushed(it) },
                ).let { doc ->
                    doc.copy(
                        products = doc.products.map { it.copy(localId = 0) },
                        consumptions = doc.consumptions.map { it.copy(localId = 0) },
                        scale = doc.scale.map { it.copy(localId = 0) },
                        sleep = doc.sleep.map { it.copy(localId = 0) },
                    )
                }
        val newSession =
            SessionEntity(
                id = UUID.randomUUID().toString(),
                title = continuedTitle(old.title),
                tz = old.tz,
                hostState = SessionEntity.HOST_STATE_DRAFT,
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
            )
        sessionDao.insert(newSession)
        ensureOutbox(newSession.id)
        replaceWith(newSession.id, moving)
        replaceWith(old.id, restored)
        draftDao.markDirtyAndTouch(newSession.id, now)
        val outbox = draftDao.getOutbox(old.id)
        if (outbox != null) {
            draftDao.updateOutboxRow(
                outbox.copy(dirty = false, lastError = null, updatedAtEpochMs = outbox.updatedAtEpochMs),
            )
        }
        sessionDao.update(
            old.copy(
                hostState = SessionEntity.HOST_STATE_STALE,
                staleSinceEpochMs = old.staleSinceEpochMs ?: now,
            ),
        )
        return newSession
    }

    suspend fun sweepExpiredStale(
        now: Long,
        retentionDays: Int,
    ): Int {
        val cutoff = now - retentionDays.coerceAtLeast(1) * 86_400_000L
        var removed = 0
        for (session in sessionDao.listByHostState(SessionEntity.HOST_STATE_STALE)) {
            val since = session.staleSinceEpochMs ?: continue
            if (since <= cutoff) {
                sessionDao.deleteById(session.id)
                removed++
            }
        }
        return removed
    }

    private suspend fun replaceWith(
        sessionId: String,
        doc: DraftDocument,
    ) {
        val products =
            doc.products.mapIndexed { i, p ->
                p.copy(localId = 0).toEntity(sessionId, i)
            }
        draftDao.replaceDrafts(
            sessionId,
            products,
            doc.consumptions.map { it.copy(localId = 0).toEntity(sessionId) },
            doc.scale.map { it.copy(localId = 0).toEntity(sessionId) },
            doc.sleep.map { it.copy(localId = 0).toEntity(sessionId) },
        )
    }

    private fun mergeFlushedTicks(
        current: DraftDocument,
        flushed: DraftDocument,
    ): DraftDocument {
        val products = flushed.products.associateBy { it.localId }
        val cons = flushed.consumptions.associateBy { it.localId }
        val scale = flushed.scale.associateBy { it.localId }
        val sleep = flushed.sleep.associateBy { it.localId }
        return current.copy(
            products =
                current.products.map { p ->
                    val f = products[p.localId]
                    if (f != null && p.name == f.name) {
                        p.copy(syncTick = LocalSyncTick.FLUSHED, checkError = null)
                    } else {
                        p
                    }
                },
            consumptions =
                current.consumptions.map { c ->
                    val f = cons[c.localId]
                    if (f != null &&
                        c.date == f.date &&
                        c.time == f.time &&
                        c.name == f.name &&
                        c.quantity == f.quantity &&
                        c.unit == f.unit
                    ) {
                        c.copy(syncTick = LocalSyncTick.FLUSHED, checkError = null)
                    } else {
                        c
                    }
                },
            scale =
                current.scale.map { s ->
                    val f = scale[s.localId]
                    if (f != null && s.date == f.date) {
                        s.copy(syncTick = LocalSyncTick.FLUSHED, checkError = null)
                    } else {
                        s
                    }
                },
            sleep =
                current.sleep.map { s ->
                    val f = sleep[s.localId]
                    if (f != null && s.date == f.date) {
                        s.copy(syncTick = LocalSyncTick.FLUSHED, checkError = null)
                    } else {
                        s
                    }
                },
        )
    }

    private suspend fun saveMappedDocument(
        sessionId: String,
        doc: DraftDocument,
    ) {
        val productRows = draftDao.listProducts(sessionId).associateBy { it.id }
        for (p in doc.products) {
            val existing = productRows[p.localId] ?: continue
            draftDao.updateProduct(p.toEntity(sessionId, existing.sortIndex))
        }
        for (c in doc.consumptions) {
            if (c.localId > 0) draftDao.updateConsumption(c.toEntity(sessionId))
        }
        for (s in doc.scale) {
            if (s.localId > 0) draftDao.updateScale(s.toEntity(sessionId))
        }
        for (s in doc.sleep) {
            if (s.localId > 0) draftDao.updateSleep(s.toEntity(sessionId))
        }
    }

    companion object {
        fun continuedTitle(title: String): String {
            val suffix = " · continued"
            return if (title.endsWith(suffix)) title else title + suffix
        }
    }

    // --- product CRUD ---

    suspend fun addProduct(
        sessionId: String,
        product: DraftProduct,
    ): Long {
        requireMutable(sessionId)
        val sort = draftDao.maxProductSortIndex(sessionId) + 1
        val row =
            product
                .copy(syncTick = LocalSyncTick.UNFLUSHED)
                .toEntity(sessionId, sort)
        val id = draftDao.insertProduct(row)
        afterMutation(sessionId)
        return id
    }

    suspend fun updateProduct(
        sessionId: String,
        product: DraftProduct,
    ) {
        requireMutable(sessionId)
        require(product.localId > 0) { "product.localId required for update" }
        val existing =
            draftDao.listProducts(sessionId).firstOrNull { it.id == product.localId }
                ?: error("product not found: ${product.localId}")
        val tick =
            LocalSyncTick.fromStorage(existing.syncTick).afterLocalMutation()
        draftDao.updateProduct(
            product.copy(syncTick = tick).toEntity(sessionId, existing.sortIndex),
        )
        afterMutation(sessionId)
    }

    suspend fun deleteProduct(
        sessionId: String,
        localId: Long,
    ) {
        requireMutable(sessionId)
        draftDao.deleteProduct(localId)
        afterMutation(sessionId)
    }

    // --- consumption CRUD ---

    suspend fun addConsumption(
        sessionId: String,
        item: DraftConsumption,
    ): Long {
        requireMutable(sessionId)
        EventTimePolicy.refuseMidnight(item.time, item.allowMidnight)
        val row =
            item
                .copy(syncTick = LocalSyncTick.UNFLUSHED)
                .toEntity(sessionId)
        val id = draftDao.insertConsumption(row)
        afterMutation(sessionId)
        return id
    }

    suspend fun updateConsumption(
        sessionId: String,
        item: DraftConsumption,
    ) {
        requireMutable(sessionId)
        require(item.localId > 0) { "consumption.localId required for update" }
        EventTimePolicy.refuseMidnight(item.time, item.allowMidnight)
        val existing =
            draftDao.listConsumptions(sessionId).firstOrNull { it.id == item.localId }
                ?: error("consumption not found: ${item.localId}")
        val tick =
            LocalSyncTick.fromStorage(existing.syncTick).afterLocalMutation()
        draftDao.updateConsumption(item.copy(syncTick = tick).toEntity(sessionId))
        afterMutation(sessionId)
    }

    suspend fun deleteConsumption(
        sessionId: String,
        localId: Long,
    ) {
        requireMutable(sessionId)
        draftDao.deleteConsumption(localId)
        afterMutation(sessionId)
    }

    // --- scale CRUD ---

    suspend fun addScale(
        sessionId: String,
        sample: DraftScale,
    ): Long = upsertScale(sessionId, sample)

    /** Insert or replace the single sample for [sample.date] in this session. */
    suspend fun upsertScale(
        sessionId: String,
        sample: DraftScale,
    ): Long {
        requireMutable(sessionId)
        require(sample.date.isNotBlank()) { "Date is required" }
        require(sample.hasAny()) { "Scale sample needs at least one field" }
        val existing = draftDao.getScaleByDate(sessionId, sample.date.trim())
        return if (existing == null) {
            val id =
                draftDao.insertScale(
                    sample
                        .copy(date = sample.date.trim(), syncTick = LocalSyncTick.UNFLUSHED)
                        .toEntity(sessionId),
                )
            afterMutation(sessionId)
            id
        } else {
            val tick = LocalSyncTick.fromStorage(existing.syncTick).afterLocalMutation()
            draftDao.updateScale(
                sample
                    .copy(
                        localId = existing.id,
                        date = sample.date.trim(),
                        syncTick = tick,
                    ).toEntity(sessionId),
            )
            afterMutation(sessionId)
            existing.id
        }
    }

    suspend fun updateScale(
        sessionId: String,
        sample: DraftScale,
    ) {
        requireMutable(sessionId)
        require(sample.localId > 0) { "scale.localId required for update" }
        require(sample.hasAny()) { "Scale sample needs at least one field" }
        val existing =
            draftDao.listScale(sessionId).firstOrNull { it.id == sample.localId }
                ?: error("scale not found: ${sample.localId}")
        val tick = LocalSyncTick.fromStorage(existing.syncTick).afterLocalMutation()
        val date = sample.date.trim()
        val clash = draftDao.getScaleByDate(sessionId, date)
        require(clash == null || clash.id == sample.localId) {
            "A scale sample already exists for $date"
        }
        draftDao.updateScale(sample.copy(date = date, syncTick = tick).toEntity(sessionId))
        afterMutation(sessionId)
    }

    suspend fun deleteScale(
        sessionId: String,
        localId: Long,
    ) {
        requireMutable(sessionId)
        draftDao.deleteScale(localId)
        afterMutation(sessionId)
    }

    // --- sleep CRUD ---

    suspend fun addSleep(
        sessionId: String,
        sample: DraftSleep,
    ): Long = upsertSleep(sessionId, sample)

    /** Insert or replace the single sample for [sample.date] in this session. */
    suspend fun upsertSleep(
        sessionId: String,
        sample: DraftSleep,
    ): Long {
        requireMutable(sessionId)
        require(sample.date.isNotBlank()) { "Date is required" }
        require(sample.hasAny()) { "Sleep sample needs at least one field" }
        val existing = draftDao.getSleepByDate(sessionId, sample.date.trim())
        return if (existing == null) {
            val id =
                draftDao.insertSleep(
                    sample
                        .copy(date = sample.date.trim(), syncTick = LocalSyncTick.UNFLUSHED)
                        .toEntity(sessionId),
                )
            afterMutation(sessionId)
            id
        } else {
            val tick = LocalSyncTick.fromStorage(existing.syncTick).afterLocalMutation()
            draftDao.updateSleep(
                sample
                    .copy(
                        localId = existing.id,
                        date = sample.date.trim(),
                        syncTick = tick,
                    ).toEntity(sessionId),
            )
            afterMutation(sessionId)
            existing.id
        }
    }

    suspend fun updateSleep(
        sessionId: String,
        sample: DraftSleep,
    ) {
        requireMutable(sessionId)
        require(sample.localId > 0) { "sleep.localId required for update" }
        require(sample.hasAny()) { "Sleep sample needs at least one field" }
        val existing =
            draftDao.listSleep(sessionId).firstOrNull { it.id == sample.localId }
                ?: error("sleep not found: ${sample.localId}")
        val tick = LocalSyncTick.fromStorage(existing.syncTick).afterLocalMutation()
        val date = sample.date.trim()
        val clash = draftDao.getSleepByDate(sessionId, date)
        require(clash == null || clash.id == sample.localId) {
            "A sleep sample already exists for $date"
        }
        draftDao.updateSleep(sample.copy(date = date, syncTick = tick).toEntity(sessionId))
        afterMutation(sessionId)
    }

    suspend fun deleteSleep(
        sessionId: String,
        localId: Long,
    ) {
        requireMutable(sessionId)
        draftDao.deleteSleep(localId)
        afterMutation(sessionId)
    }

    private suspend fun afterMutation(sessionId: String) {
        draftDao.markDirtyAndTouch(sessionId, System.currentTimeMillis())
    }

    private suspend fun requireMutable(sessionId: String) {
        val session = sessionDao.getById(sessionId) ?: return
        require(!session.isFrozen) { "session is frozen" }
    }
}

internal fun DraftProductEntity.toModel(): DraftProduct =
    DraftProduct(
        localId = id,
        productId = productId,
        name = name,
        kind = kind,
        tags =
            if (tagsCsv.isBlank()) {
                emptyList()
            } else {
                tagsCsv.split(',').map { it.trim() }.filter { it.isNotEmpty() }
            },
        referenceQuantity = referenceQuantity,
        referenceUnit = referenceUnit,
        macros =
            DraftMacros(
                energyKcal = energyKcal,
                proteinG = proteinG,
                carbohydratesG = carbohydratesG,
                fatG = fatG,
                fiberG = fiberG,
                sugarsG = sugarsG,
            ),
        fromFoundation = fromFoundation,
        syncTick = LocalSyncTick.fromStorage(syncTick),
        checkError = checkError,
    )

internal fun DraftProduct.toEntity(
    sessionId: String,
    sortIndex: Int,
): DraftProductEntity =
    DraftProductEntity(
        id = localId,
        sessionId = sessionId,
        sortIndex = sortIndex,
        productId = productId,
        name = name,
        kind = kind,
        tagsCsv = tags.joinToString(",") { it.trim() }.trim(),
        referenceQuantity = referenceQuantity,
        referenceUnit = referenceUnit,
        energyKcal = macros.energyKcal,
        proteinG = macros.proteinG,
        carbohydratesG = macros.carbohydratesG,
        fatG = macros.fatG,
        fiberG = macros.fiberG,
        sugarsG = macros.sugarsG,
        fromFoundation = fromFoundation,
        syncTick = syncTick.name,
        checkError = checkError,
    )

internal fun DraftConsumptionEntity.toModel(): DraftConsumption =
    DraftConsumption(
        localId = id,
        date = date,
        time = time,
        productId = productId,
        name = name,
        quantity = quantity,
        unit = unit,
        allowMidnight = allowMidnight,
        syncTick = LocalSyncTick.fromStorage(syncTick),
        checkError = checkError,
    )

internal fun DraftConsumption.toEntity(sessionId: String): DraftConsumptionEntity =
    DraftConsumptionEntity(
        id = localId,
        sessionId = sessionId,
        date = date,
        time = time,
        productId = productId,
        name = name,
        quantity = quantity,
        unit = unit,
        allowMidnight = allowMidnight,
        syncTick = syncTick.name,
        checkError = checkError,
    )

internal fun DraftScaleEntity.toModel(): DraftScale =
    DraftScale(
        localId = id,
        date = date,
        weightKg = weightKg,
        bodyFatPct = bodyFatPct,
        skeletalMusclePct = skeletalMusclePct,
        visceralFatLevel = visceralFatLevel,
        restingMetabolismKcal = restingMetabolismKcal,
        syncTick = LocalSyncTick.fromStorage(syncTick),
        checkError = checkError,
    )

internal fun DraftScale.toEntity(sessionId: String): DraftScaleEntity =
    DraftScaleEntity(
        id = localId,
        sessionId = sessionId,
        date = date,
        weightKg = weightKg,
        bodyFatPct = bodyFatPct,
        skeletalMusclePct = skeletalMusclePct,
        visceralFatLevel = visceralFatLevel,
        restingMetabolismKcal = restingMetabolismKcal,
        syncTick = syncTick.name,
        checkError = checkError,
    )

internal fun DraftSleepEntity.toModel(): DraftSleep =
    DraftSleep(
        localId = id,
        date = date,
        bedtime = bedtime,
        wakeTime = wakeTime,
        timeInBed = timeInBed,
        totalSleep = totalSleep,
        rem = rem,
        deep = deep,
        light = light,
        awake = awake,
        sleepEfficiency = sleepEfficiency,
        sleepScore = sleepScore,
        quality = quality,
        awakenings = awakenings,
        heartRate = heartRate,
        hypopnea = hypopnea,
        respiratoryRate = respiratoryRate,
        notes = notes,
        syncTick = LocalSyncTick.fromStorage(syncTick),
        checkError = checkError,
    )

internal fun DraftSleep.toEntity(sessionId: String): DraftSleepEntity =
    DraftSleepEntity(
        id = localId,
        sessionId = sessionId,
        date = date,
        bedtime = bedtime,
        wakeTime = wakeTime,
        timeInBed = timeInBed,
        totalSleep = totalSleep,
        rem = rem,
        deep = deep,
        light = light,
        awake = awake,
        sleepEfficiency = sleepEfficiency,
        sleepScore = sleepScore,
        quality = quality,
        awakenings = awakenings,
        heartRate = heartRate,
        hypopnea = hypopnea,
        respiratoryRate = respiratoryRate,
        notes = notes,
        syncTick = syncTick.name,
        checkError = checkError,
    )
