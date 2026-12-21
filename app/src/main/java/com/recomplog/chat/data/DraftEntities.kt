package com.recomplog.chat.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "draft_products",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sessionId")],
)
data class DraftProductEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: String,
    /** Stable emit order for Product: block (Rust emits vec order). */
    val sortIndex: Int,
    val productId: Long? = null,
    val name: String,
    /** `food` / `supplement`, or null. */
    val kind: String? = null,
    /** Comma-separated tags (no commas inside a tag). */
    val tagsCsv: String = "",
    val referenceQuantity: Double? = null,
    val referenceUnit: String? = null,
    val energyKcal: Double? = null,
    val proteinG: Double? = null,
    val carbohydratesG: Double? = null,
    val fatG: Double? = null,
    val fiberG: Double? = null,
    val sugarsG: Double? = null,
    /** `from_foundation:` selector. */
    val fromFoundation: String? = null,
    /** [LocalSyncTick] name; default unflushed. */
    val syncTick: String = LocalSyncTick.UNFLUSHED.name,
    val checkError: String? = null,
)

@Entity(
    tableName = "draft_consumptions",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sessionId")],
)
data class DraftConsumptionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: String,
    val date: String,
    val time: String,
    val productId: Long? = null,
    val name: String,
    val quantity: Double,
    val unit: String,
    val allowMidnight: Boolean = false,
    /** [LocalSyncTick] name; default unflushed. */
    val syncTick: String = LocalSyncTick.UNFLUSHED.name,
    val checkError: String? = null,
)

@Entity(
    tableName = "draft_scale",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sessionId")],
)
data class DraftScaleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: String,
    val date: String,
    val weightKg: Double? = null,
    val bodyFatPct: Double? = null,
    val skeletalMusclePct: Double? = null,
    val visceralFatLevel: Long? = null,
    val restingMetabolismKcal: Long? = null,
    val syncTick: String = LocalSyncTick.UNFLUSHED.name,
    val checkError: String? = null,
)

@Entity(
    tableName = "draft_sleep",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sessionId")],
)
data class DraftSleepEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: String,
    val date: String,
    val bedtime: String? = null,
    val wakeTime: String? = null,
    val timeInBed: String? = null,
    val totalSleep: String? = null,
    val rem: String? = null,
    val deep: String? = null,
    val light: String? = null,
    val awake: String? = null,
    val sleepEfficiency: Double? = null,
    val sleepScore: Long? = null,
    val quality: Long? = null,
    val awakenings: Long? = null,
    val heartRate: Double? = null,
    val hypopnea: Double? = null,
    val respiratoryRate: Double? = null,
    val notes: String? = null,
    val syncTick: String = LocalSyncTick.UNFLUSHED.name,
    val checkError: String? = null,
)

/**
 * Cached host catalog from `GET /products`. Global (not per-session).
 * Search stays available offline.
 */
@Entity(tableName = "product_cache")
data class ProductCacheEntity(
    @PrimaryKey val hostId: Long,
    val name: String,
    val kind: String? = null,
    val referenceQuantity: Double? = null,
    val referenceUnit: String? = null,
    val unitKind: String? = null,
    val cachedAtEpochMs: Long,
)

/** One outbox row per session, drained by the outbox flusher. */
@Entity(
    tableName = "outbox",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class OutboxEntity(
    @PrimaryKey val sessionId: String,
    val dirty: Boolean = false,
    val lastError: String? = null,
    val lastAttemptEpochMs: Long? = null,
    val updatedAtEpochMs: Long,
    /**
     * Canonical `.rcl` from the last successful flush.
     * Used to mark rows [LocalSyncTick.EDITED] vs flushed snapshot.
     */
    val lastFlushedSource: String? = null,
    /** Structured JSON snapshot of the last successful flush ([DraftSnapshot]). */
    val lastFlushedJson: String? = null,
)
