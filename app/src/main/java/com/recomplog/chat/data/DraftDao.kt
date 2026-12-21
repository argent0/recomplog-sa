package com.recomplog.chat.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DraftDao {
    // --- products ---

    @Query(
        """
        SELECT * FROM draft_products
        WHERE sessionId = :sessionId
        ORDER BY sortIndex ASC, id ASC
        """,
    )
    suspend fun listProducts(sessionId: String): List<DraftProductEntity>

    @Query(
        """
        SELECT * FROM draft_products
        WHERE sessionId = :sessionId
        ORDER BY sortIndex ASC, id ASC
        """,
    )
    fun observeProducts(sessionId: String): Flow<List<DraftProductEntity>>

    @Insert
    suspend fun insertProduct(row: DraftProductEntity): Long

    @Update
    suspend fun updateProduct(row: DraftProductEntity)

    @Query("DELETE FROM draft_products WHERE id = :id")
    suspend fun deleteProduct(id: Long)

    @Query("DELETE FROM draft_products WHERE sessionId = :sessionId")
    suspend fun deleteProductsForSession(sessionId: String)

    @Query(
        """
        SELECT COALESCE(MAX(sortIndex), -1) FROM draft_products
        WHERE sessionId = :sessionId
        """,
    )
    suspend fun maxProductSortIndex(sessionId: String): Int

    // --- consumptions ---

    @Query("SELECT * FROM draft_consumptions WHERE sessionId = :sessionId ORDER BY id ASC")
    suspend fun listConsumptions(sessionId: String): List<DraftConsumptionEntity>

    @Query("SELECT * FROM draft_consumptions WHERE sessionId = :sessionId ORDER BY id ASC")
    fun observeConsumptions(sessionId: String): Flow<List<DraftConsumptionEntity>>

    @Insert
    suspend fun insertConsumption(row: DraftConsumptionEntity): Long

    @Update
    suspend fun updateConsumption(row: DraftConsumptionEntity)

    @Query("DELETE FROM draft_consumptions WHERE id = :id")
    suspend fun deleteConsumption(id: Long)

    @Query("DELETE FROM draft_consumptions WHERE sessionId = :sessionId")
    suspend fun deleteConsumptionsForSession(sessionId: String)

    // --- scale ---

    @Query("SELECT * FROM draft_scale WHERE sessionId = :sessionId ORDER BY date ASC, id ASC")
    suspend fun listScale(sessionId: String): List<DraftScaleEntity>

    @Query("SELECT * FROM draft_scale WHERE sessionId = :sessionId ORDER BY date ASC, id ASC")
    fun observeScale(sessionId: String): Flow<List<DraftScaleEntity>>

    @Insert
    suspend fun insertScale(row: DraftScaleEntity): Long

    @Update
    suspend fun updateScale(row: DraftScaleEntity)

    @Query("DELETE FROM draft_scale WHERE id = :id")
    suspend fun deleteScale(id: Long)

    @Query("DELETE FROM draft_scale WHERE sessionId = :sessionId")
    suspend fun deleteScaleForSession(sessionId: String)

    @Query(
        """
        SELECT * FROM draft_scale
        WHERE sessionId = :sessionId AND date = :date
        ORDER BY id DESC LIMIT 1
        """,
    )
    suspend fun getScaleByDate(
        sessionId: String,
        date: String,
    ): DraftScaleEntity?

    // --- sleep ---

    @Query("SELECT * FROM draft_sleep WHERE sessionId = :sessionId ORDER BY date ASC, id ASC")
    suspend fun listSleep(sessionId: String): List<DraftSleepEntity>

    @Query("SELECT * FROM draft_sleep WHERE sessionId = :sessionId ORDER BY date ASC, id ASC")
    fun observeSleep(sessionId: String): Flow<List<DraftSleepEntity>>

    @Insert
    suspend fun insertSleep(row: DraftSleepEntity): Long

    @Update
    suspend fun updateSleep(row: DraftSleepEntity)

    @Query("DELETE FROM draft_sleep WHERE id = :id")
    suspend fun deleteSleep(id: Long)

    @Query("DELETE FROM draft_sleep WHERE sessionId = :sessionId")
    suspend fun deleteSleepForSession(sessionId: String)

    @Query(
        """
        SELECT * FROM draft_sleep
        WHERE sessionId = :sessionId AND date = :date
        ORDER BY id DESC LIMIT 1
        """,
    )
    suspend fun getSleepByDate(
        sessionId: String,
        date: String,
    ): DraftSleepEntity?

    // --- outbox ---

    @Query("SELECT * FROM outbox WHERE sessionId = :sessionId LIMIT 1")
    suspend fun getOutbox(sessionId: String): OutboxEntity?

    @Query("SELECT * FROM outbox WHERE sessionId = :sessionId LIMIT 1")
    fun observeOutbox(sessionId: String): Flow<OutboxEntity?>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOutbox(row: OutboxEntity)

    @Update
    suspend fun updateOutboxRow(row: OutboxEntity)

    @Query("SELECT * FROM outbox WHERE dirty = 1")
    fun observeDirtyOutboxes(): Flow<List<OutboxEntity>>

    @Query("SELECT * FROM outbox WHERE dirty = 1")
    suspend fun listDirtyOutboxes(): List<OutboxEntity>

    @Query(
        """
        UPDATE outbox
        SET dirty = :dirty,
            lastError = :lastError,
            lastAttemptEpochMs = :lastAttemptEpochMs,
            updatedAtEpochMs = :updatedAtEpochMs
        WHERE sessionId = :sessionId
        """,
    )
    suspend fun updateOutbox(
        sessionId: String,
        dirty: Boolean,
        lastError: String?,
        lastAttemptEpochMs: Long?,
        updatedAtEpochMs: Long,
    )

    @Query(
        """
        UPDATE outbox
        SET dirty = 1, updatedAtEpochMs = :updatedAtEpochMs
        WHERE sessionId = :sessionId
        """,
    )
    suspend fun markOutboxDirty(
        sessionId: String,
        updatedAtEpochMs: Long,
    )

    @Query(
        """
        UPDATE sessions
        SET updatedAtEpochMs = :updatedAtEpochMs
        WHERE id = :sessionId
        """,
    )
    suspend fun touchSession(
        sessionId: String,
        updatedAtEpochMs: Long,
    )

    @Transaction
    suspend fun markDirtyAndTouch(
        sessionId: String,
        now: Long,
    ) {
        markOutboxDirty(sessionId, now)
        touchSession(sessionId, now)
    }

    @Transaction
    suspend fun replaceDrafts(
        sessionId: String,
        products: List<DraftProductEntity>,
        consumptions: List<DraftConsumptionEntity>,
        scale: List<DraftScaleEntity>,
        sleep: List<DraftSleepEntity>,
    ) {
        deleteProductsForSession(sessionId)
        deleteConsumptionsForSession(sessionId)
        deleteScaleForSession(sessionId)
        deleteSleepForSession(sessionId)
        for (row in products) {
            insertProduct(row)
        }
        for (row in consumptions) {
            insertConsumption(row)
        }
        for (row in scale) {
            insertScale(row)
        }
        for (row in sleep) {
            insertSleep(row)
        }
    }
}
