package com.recomplog.chat.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionDao {
    @Query("SELECT * FROM sessions ORDER BY updatedAtEpochMs DESC")
    fun observeAll(): Flow<List<SessionEntity>>

    @Query(
        """
        SELECT s.*,
            (SELECT COUNT(*) FROM draft_consumptions c WHERE c.sessionId = s.id) +
            (SELECT COUNT(*) FROM draft_scale sc WHERE sc.sessionId = s.id) +
            (SELECT COUNT(*) FROM draft_sleep sl WHERE sl.sessionId = s.id) AS entryCount
        FROM sessions s
        ORDER BY s.updatedAtEpochMs DESC
        """,
    )
    fun observeAllWithEntryCount(): Flow<List<SessionWithCount>>

    @Query("SELECT * FROM sessions WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<SessionEntity?>

    @Query("SELECT * FROM sessions WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SessionEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(session: SessionEntity)

    @Query(
        """
        UPDATE sessions
        SET title = :title, updatedAtEpochMs = :updatedAtEpochMs
        WHERE id = :id
        """,
    )
    suspend fun rename(
        id: String,
        title: String,
        updatedAtEpochMs: Long,
    )

    @Update
    suspend fun update(session: SessionEntity)

    @Query("SELECT * FROM sessions")
    suspend fun listAll(): List<SessionEntity>

    @Query("SELECT * FROM sessions WHERE hostState = :state")
    suspend fun listByHostState(state: String): List<SessionEntity>

    @Query("DELETE FROM sessions WHERE id = :id")
    suspend fun deleteById(id: String)
}
