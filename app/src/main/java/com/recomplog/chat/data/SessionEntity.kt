package com.recomplog.chat.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.PrimaryKey

/** Local chat session metadata. One session = one RCL document (UUID + TZ). */
@Entity(tableName = "sessions")
data class SessionEntity(
    @PrimaryKey val id: String,
    val title: String,
    /** Device offset at create, RCL style (e.g. `-03`, `+05:30`). */
    val tz: String,
    /** Host flush state: [HOST_STATE_DRAFT], [HOST_STATE_LOADED], [HOST_STATE_STALE]. */
    val hostState: String = HOST_STATE_DRAFT,
    val firstLoadedAt: String? = null,
    val mutableUntil: String? = null,
    val staleSinceEpochMs: Long? = null,
    val createdAtEpochMs: Long,
    /** Bumped on create/rename; drives newest-activity-first list order. */
    val updatedAtEpochMs: Long,
) {
    val isFrozen: Boolean get() = hostState == HOST_STATE_STALE

    companion object {
        const val HOST_STATE_DRAFT = "draft"
        const val HOST_STATE_LOADED = "loaded"
        const val HOST_STATE_STALE = "stale"
    }
}

/** [SessionEntity] plus its total logged entries (consumptions + scale + sleep
 * rows), for the session list row — a single query avoids one count query per
 * session. */
data class SessionWithCount(
    @Embedded val session: SessionEntity,
    val entryCount: Int,
)
