package com.recomplog.chat.data

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.recomplog.chat.standalone.EngineClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Commits dirty session drafts to the embedded engine ([EngineClient]) with a
 * check -> load / reload decision flow. Entirely local: no network.
 */
class OutboxFlusher(
    private val scope: CoroutineScope,
    private val sessionRepository: SessionRepository,
    private val drafts: DraftRepository,
    private val settingsRepository: SettingsRepository,
    private val engine: EngineClient,
    private val debounceMs: Long = 1_500,
) {
    private val mutex = Mutex()
    private val debounceJobs = HashMap<String, Job>()
    private val inflight = HashSet<String>()

    fun start() {
        scope.launch {
            ProcessLifecycleOwner.get().lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                sweepNow()
                drafts
                    .observeDirtyOutboxes()
                    .map { rows -> rows.associate { it.sessionId to it.updatedAtEpochMs } }
                    .distinctUntilChanged()
                    .collect { ids ->
                        for (id in ids.keys) schedule(id)
                    }
            }
        }
    }

    fun schedule(sessionId: String) {
        debounceJobs.remove(sessionId)?.cancel()
        debounceJobs[sessionId] =
            scope.launch {
                delay(debounceMs)
                flushSession(sessionId)
            }
    }

    fun retry(sessionId: String) {
        debounceJobs.remove(sessionId)?.cancel()
        scope.launch { flushSession(sessionId) }
    }

    fun sweepNow() {
        scope.launch {
            val settings = settingsRepository.settings.first()
            drafts.sweepExpiredStale(System.currentTimeMillis(), settings.frozenRetentionDays)
            refreshLoadedStatuses()
            for (row in drafts.listDirtyOutboxes()) {
                flushSession(row.sessionId)
            }
        }
    }

    private suspend fun refreshLoadedStatuses() {
        for (session in sessionRepository.listByHostState(SessionEntity.HOST_STATE_LOADED)) {
            val status = engine.uuidStatus(session.id)
            if (status.httpCode == 0) continue
            when (status.state) {
                "stale" -> drafts.markStale(session.id, status.firstLoadedAt, status.mutableUntil)
                "not_loaded" ->
                    sessionRepository.updateHostState(session.id, SessionEntity.HOST_STATE_DRAFT)
            }
        }
    }

    private suspend fun flushSession(sessionId: String) {
        mutex.withLock {
            if (!inflight.add(sessionId)) return
        }
        try {
            flushSessionUnlocked(sessionId)
        } finally {
            mutex.withLock { inflight.remove(sessionId) }
        }
    }

    private suspend fun flushSessionUnlocked(sessionId: String) {
        val session = sessionRepository.getById(sessionId) ?: return
        if (session.isFrozen) return
        val outbox = drafts.observeOutbox(sessionId).first() ?: return
        if (!outbox.dirty) return

        val doc = drafts.loadDocument(sessionId)
        val source = RclEmit.emitSource(doc)
        val check = engine.check(source)
        when (val decision = FlushDecisionLogic.fromCheck(check)) {
            is FlushDecision.CheckFailed -> {
                val mapped = LineTickMapper.apply(doc, check.lines, decision.diagnostics, source)
                drafts.persistMappedDocument(sessionId, mapped)
                drafts.recordFlushAttempt(sessionId, dirty = true, lastError = decision.message)
            }
            is FlushDecision.Stale -> {
                drafts.markStale(sessionId, decision.firstLoadedAt, decision.mutableUntil)
            }
            FlushDecision.Load -> {
                var write = engine.load(source)
                if (!write.success && write.diagnosticCode() == "uuid_already_loaded") {
                    write = engine.reload(source, true)
                }
                handleWrite(sessionId, doc, source, write)
            }
            FlushDecision.ReloadPrune -> {
                val write = engine.reload(source, true)
                handleWrite(sessionId, doc, source, write)
            }
        }
    }

    private suspend fun handleWrite(
        sessionId: String,
        flushedDoc: DraftDocument,
        source: String,
        write: WriteResult,
    ) {
        if (write.success) {
            drafts.persistFlushSuccess(
                sessionId,
                source,
                flushedDoc,
                write.firstLoadedAt,
                write.mutableUntil,
            )
            val still = drafts.observeOutbox(sessionId).first()
            if (still?.dirty == true) {
                schedule(sessionId)
            }
            return
        }
        if (write.httpCode == 409 && write.diagnosticCode() == "uuid_window_expired") {
            drafts.markStale(sessionId, write.firstLoadedAt, write.mutableUntil)
            return
        }
        val message =
            write.diagnostics.firstOrNull { it.severity.equals("error", true) }?.message
                ?: write.error
                ?: "flush failed (HTTP ${write.httpCode})"
        drafts.recordFlushAttempt(sessionId, dirty = true, lastError = message)
    }
}
