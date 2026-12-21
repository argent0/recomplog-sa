package com.recomplog.chat.data

/**
 * In-memory session document mirroring `rcl::DraftDocument`.
 * Structured draft is the phone source of truth; serialize with [RclEmit].
 */
data class DraftDocument(
    val uuid: String,
    /** Offset as written in the file (`-03`, `+00`, `-03:00`). */
    val tz: String,
    val products: List<DraftProduct> = emptyList(),
    val consumptions: List<DraftConsumption> = emptyList(),
    val scale: List<DraftScale> = emptyList(),
    val sleep: List<DraftSleep> = emptyList(),
)

/** `Product:` def (v1: name/kind/tags/ref/classic macros). */
data class DraftProduct(
    val localId: Long = 0,
    val productId: Long? = null,
    val name: String,
    val kind: String? = null,
    val tags: List<String> = emptyList(),
    val referenceQuantity: Double? = null,
    val referenceUnit: String? = null,
    val macros: DraftMacros = DraftMacros(),
    /**
     * `from_foundation: <fdc_id|query>`. Holds
     * the fdc_id chosen from FDC reference search; mutually exclusive with
     * [referenceQuantity]/[referenceUnit]/[macros] (matches `check.rs`'s
     * `foundation_with_nutrition` rule).
     */
    val fromFoundation: String? = null,
    val syncTick: LocalSyncTick = LocalSyncTick.UNFLUSHED,
    val checkError: String? = null,
)

/** Classic six macros emitted under `Macro:` (matches `rcl::emit_source`). */
data class DraftMacros(
    val energyKcal: Double? = null,
    val proteinG: Double? = null,
    val carbohydratesG: Double? = null,
    val fatG: Double? = null,
    val fiberG: Double? = null,
    val sugarsG: Double? = null,
) {
    fun hasAny(): Boolean =
        energyKcal != null ||
            proteinG != null ||
            carbohydratesG != null ||
            fatG != null ||
            fiberG != null ||
            sugarsG != null
}

/** One consumption line under `Consumption:` / date / time. */
data class DraftConsumption(
    val localId: Long = 0,
    val date: String,
    /** `HH:MM` preferred; emit zero-pads when parseable. */
    val time: String,
    val productId: Long? = null,
    val name: String,
    val quantity: Double,
    val unit: String,
    /**
     * Explicit allow for event time `00:00` (discouraged; same as CLI
     * `--allow-midnight`). RCL emit has no flag — host check still refuses
     * unless a future flush path handles it.
     */
    val allowMidnight: Boolean = false,
    val syncTick: LocalSyncTick = LocalSyncTick.UNFLUSHED,
    val checkError: String? = null,
)

/** One `Scale:` date sample. */
data class DraftScale(
    val localId: Long = 0,
    val date: String,
    val weightKg: Double? = null,
    val bodyFatPct: Double? = null,
    val skeletalMusclePct: Double? = null,
    val visceralFatLevel: Long? = null,
    val restingMetabolismKcal: Long? = null,
    val syncTick: LocalSyncTick = LocalSyncTick.UNFLUSHED,
    val checkError: String? = null,
) {
    fun hasAny(): Boolean =
        weightKg != null ||
            bodyFatPct != null ||
            skeletalMusclePct != null ||
            visceralFatLevel != null ||
            restingMetabolismKcal != null
}

/** One `Sleep:` date sample. */
data class DraftSleep(
    val localId: Long = 0,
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
    val syncTick: LocalSyncTick = LocalSyncTick.UNFLUSHED,
    val checkError: String? = null,
) {
    fun hasAny(): Boolean =
        !bedtime.isNullOrBlank() ||
            !wakeTime.isNullOrBlank() ||
            !timeInBed.isNullOrBlank() ||
            !totalSleep.isNullOrBlank() ||
            !rem.isNullOrBlank() ||
            !deep.isNullOrBlank() ||
            !light.isNullOrBlank() ||
            !awake.isNullOrBlank() ||
            sleepEfficiency != null ||
            sleepScore != null ||
            quality != null ||
            awakenings != null ||
            heartRate != null ||
            hypopnea != null ||
            respiratoryRate != null ||
            !notes.isNullOrBlank()
}
