package com.recomplog.chat.data

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.util.UUID

class SessionRepository(
    private val dao: SessionDao,
    private val draftRepository: DraftRepository,
) {
    fun observeSessions(): Flow<List<SessionWithCount>> = dao.observeAllWithEntryCount()

    fun observeSession(id: String): Flow<SessionEntity?> = dao.observeById(id)

    suspend fun createSession(title: String?): SessionEntity {
        val now = System.currentTimeMillis()
        val trimmed = title?.trim().orEmpty()
        val session =
            SessionEntity(
                id = UUID.randomUUID().toString(),
                title = if (trimmed.isEmpty()) LocalDate.now().toString() else trimmed,
                tz = deviceTzOffsetString(now),
                hostState = SessionEntity.HOST_STATE_DRAFT,
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
            )
        dao.insert(session)
        draftRepository.ensureOutbox(session.id)
        return session
    }

    /** Rename is local metadata only; UUID stays fixed. */
    suspend fun renameSession(
        id: String,
        title: String,
    ) {
        val trimmed = title.trim()
        require(trimmed.isNotEmpty()) { "title must not be empty" }
        dao.rename(id, trimmed, System.currentTimeMillis())
    }

    suspend fun getById(id: String): SessionEntity? = dao.getById(id)

    suspend fun listByHostState(state: String): List<SessionEntity> = dao.listByHostState(state)

    suspend fun updateHostState(
        id: String,
        hostState: String,
    ) {
        val session = dao.getById(id) ?: return
        dao.update(session.copy(hostState = hostState))
    }

    /**
     * Apply `GET /rcl/status/{uuid}`. Network/unknown: no-op.
     * Does not freeze from a local clock. 404 `not_loaded` only flips
     * [SessionEntity.hostState] (draft rows stay).
     */
    suspend fun applyUuidStatus(
        id: String,
        status: UuidStatusResult,
    ) {
        if (status.httpCode == 0) return
        when (status.state) {
            "stale" ->
                draftRepository.markStale(id, status.firstLoadedAt, status.mutableUntil)
            "not_loaded" -> {
                val session = dao.getById(id) ?: return
                dao.update(
                    session.copy(
                        hostState = SessionEntity.HOST_STATE_DRAFT,
                    ),
                )
            }
            "mutable" -> {
                val session = dao.getById(id) ?: return
                dao.update(
                    session.copy(
                        hostState = SessionEntity.HOST_STATE_LOADED,
                        firstLoadedAt = status.firstLoadedAt ?: session.firstLoadedAt,
                        mutableUntil = status.mutableUntil ?: session.mutableUntil,
                        staleSinceEpochMs = null,
                    ),
                )
            }
        }
    }
}
