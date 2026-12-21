package com.recomplog.chat.data

/** Parse composer strings into a [DraftScale]. */
object ScaleSend {
    fun plan(
        date: String,
        weightKg: String,
        bodyFatPct: String,
        skeletalMusclePct: String,
        visceralFatLevel: String,
        restingMetabolismKcal: String,
    ): DraftScale {
        require(date.trim().isNotEmpty()) { "Date is required" }
        val sample =
            DraftScale(
                date = date.trim(),
                weightKg = optDouble(weightKg, "weight_kg"),
                bodyFatPct = optDouble(bodyFatPct, "body_fat_pct"),
                skeletalMusclePct = optDouble(skeletalMusclePct, "skeletal_muscle_pct"),
                visceralFatLevel = optLong(visceralFatLevel, "visceral_fat_level"),
                restingMetabolismKcal = optLong(restingMetabolismKcal, "resting_metabolism_kcal"),
            )
        require(sample.hasAny()) { "Scale sample needs at least one field" }
        return sample
    }
}

/** Parse composer strings into a [DraftSleep]. */
object SleepSend {
    fun plan(
        date: String,
        bedtime: String = "",
        wakeTime: String = "",
        timeInBed: String = "",
        totalSleep: String = "",
        rem: String = "",
        deep: String = "",
        light: String = "",
        awake: String = "",
        sleepEfficiency: String = "",
        sleepScore: String = "",
        quality: String = "",
        awakenings: String = "",
        heartRate: String = "",
        hypopnea: String = "",
        respiratoryRate: String = "",
        notes: String = "",
    ): DraftSleep {
        require(date.trim().isNotEmpty()) { "Date is required" }
        val sample =
            DraftSleep(
                date = date.trim(),
                bedtime = bedtime.trim().ifEmpty { null },
                wakeTime = wakeTime.trim().ifEmpty { null },
                timeInBed = SleepDuration.normalize(timeInBed),
                totalSleep = SleepDuration.normalize(totalSleep),
                rem = SleepDuration.normalize(rem),
                deep = SleepDuration.normalize(deep),
                light = SleepDuration.normalize(light),
                awake = SleepDuration.normalize(awake),
                sleepEfficiency = optDouble(sleepEfficiency, "sleep_efficiency"),
                sleepScore = optLong(sleepScore, "sleep_score"),
                quality = optLong(quality, "quality"),
                awakenings = optLong(awakenings, "awakenings"),
                heartRate = optDouble(heartRate, "heart_rate"),
                hypopnea = optDouble(hypopnea, "hypopnea"),
                respiratoryRate = optDouble(respiratoryRate, "respiratory_rate"),
                notes = notes.trim().ifEmpty { null },
            )
        require(sample.hasAny()) { "Sleep sample needs at least one field" }
        return sample
    }
}

internal fun optDouble(
    raw: String,
    field: String,
): Double? {
    val t = raw.trim()
    if (t.isEmpty()) return null
    return t.replace(',', '.').toDoubleOrNull()
        ?: throw IllegalArgumentException("$field must be a number")
}

internal fun optLong(
    raw: String,
    field: String,
): Long? {
    val t = raw.trim()
    if (t.isEmpty()) return null
    val d = t.replace(',', '.').toDoubleOrNull()
    require(d != null && d % 1.0 == 0.0) { "$field must be a whole number" }
    return d.toLong()
}
