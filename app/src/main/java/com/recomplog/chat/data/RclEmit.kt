package com.recomplog.chat.data

import kotlin.math.abs

/**
 * Canonical `.rcl` text from a structured draft.
 *
 * Must match `rcl::emit_source` byte-for-byte for the v1 entity set
 * (UUID, TZ, Product, Consumption, Scale, Sleep).
 */
object RclEmit {
    fun emitSource(doc: DraftDocument): String {
        validateName(doc.uuid, "UUID")
        require(doc.uuid.trim().isNotEmpty()) { "UUID is empty" }
        require(doc.tz.trim().isNotEmpty()) { "TZ is empty" }
        for (p in doc.products) {
            validateQuotedName(p.name)
        }
        for (c in doc.consumptions) {
            validateQuotedName(c.name)
            validateUnit(c.unit)
        }

        val out = StringBuilder()
        out.appendLine("UUID ${doc.uuid.trim()}")
        out.appendLine("TZ ${doc.tz.trim()}")

        if (doc.products.isNotEmpty()) {
            out.appendLine()
            out.appendLine("Product:")
            for (p in doc.products) {
                emitProduct(out, p)
            }
        }

        if (doc.consumptions.isNotEmpty()) {
            out.appendLine()
            out.appendLine("Consumption:")
            emitConsumptions(out, doc.consumptions)
        }

        if (doc.scale.isNotEmpty()) {
            out.appendLine()
            out.appendLine("Scale:")
            emitScale(out, doc.scale)
        }

        if (doc.sleep.isNotEmpty()) {
            out.appendLine()
            out.appendLine("Sleep:")
            emitSleep(out, doc.sleep)
        }

        return out.toString()
    }

    private fun emitProduct(
        out: StringBuilder,
        p: DraftProduct,
    ) {
        if (p.productId != null) {
            out.appendLine("  id ${p.productId} \"${p.name}\":")
        } else {
            out.appendLine("  \"${p.name}\":")
        }
        p.kind?.let { out.appendLine("    kind: $it") }
        p.fromFoundation?.let { out.appendLine("    from_foundation: $it") }
        if (p.tags.isNotEmpty()) {
            out.appendLine("    tags: ${p.tags.joinToString(", ")}")
        }
        if (p.fromFoundation != null) return
        when {
            p.referenceQuantity != null && p.referenceUnit != null ->
                out.appendLine("    ref: ${fmtNum(p.referenceQuantity)} ${p.referenceUnit}")
            p.referenceQuantity != null ->
                out.appendLine("    ref: ${fmtNum(p.referenceQuantity)}")
            p.referenceUnit != null ->
                out.appendLine("    ref: ${p.referenceUnit}")
        }
        if (p.macros.hasAny()) {
            out.appendLine("    Macro:")
            writeMacro(out, "energy_kcal", p.macros.energyKcal)
            writeMacro(out, "protein_g", p.macros.proteinG)
            writeMacro(out, "carbohydrates_g", p.macros.carbohydratesG)
            writeMacro(out, "fat_g", p.macros.fatG)
            writeMacro(out, "fiber_g", p.macros.fiberG)
            writeMacro(out, "sugars_g", p.macros.sugarsG)
        }
    }

    private fun writeMacro(
        out: StringBuilder,
        key: String,
        v: Double?,
    ) {
        if (v != null) {
            out.appendLine("      $key: ${fmtNum(v)}")
        }
    }

    private fun emitConsumptions(
        out: StringBuilder,
        items: List<DraftConsumption>,
    ) {
        // Match Rust: sort by raw date then raw time string (not normalized).
        val rows = items.sortedWith(compareBy({ it.date }, { it.time }))
        var i = 0
        while (i < rows.size) {
            val date = rows[i].date
            out.appendLine("  $date:")
            while (i < rows.size && rows[i].date == date) {
                val time = normalizeTime(rows[i].time)
                out.appendLine("    $time:")
                while (
                    i < rows.size &&
                    rows[i].date == date &&
                    normalizeTime(rows[i].time) == time
                ) {
                    val c = rows[i]
                    if (c.productId != null) {
                        out.appendLine(
                            "      id ${c.productId} \"${c.name}\" ${fmtNum(c.quantity)} ${c.unit}",
                        )
                    } else {
                        out.appendLine(
                            "      \"${c.name}\" ${fmtNum(c.quantity)} ${c.unit}",
                        )
                    }
                    i++
                }
            }
        }
    }

    private fun emitScale(
        out: StringBuilder,
        samples: List<DraftScale>,
    ) {
        for (s in samples.sortedBy { it.date }) {
            out.appendLine("  ${s.date}:")
            writeOptF64(out, "weight_kg", s.weightKg)
            writeOptF64(out, "body_fat_pct", s.bodyFatPct)
            writeOptF64(out, "skeletal_muscle_pct", s.skeletalMusclePct)
            writeOptI64(out, "visceral_fat_level", s.visceralFatLevel)
            writeOptI64(out, "resting_metabolism_kcal", s.restingMetabolismKcal)
        }
    }

    private fun emitSleep(
        out: StringBuilder,
        samples: List<DraftSleep>,
    ) {
        for (s in samples.sortedBy { it.date }) {
            out.appendLine("  ${s.date}:")
            writeOptStr(out, "bedtime", s.bedtime)
            writeOptStr(out, "wake_time", s.wakeTime)
            writeOptStr(out, "time_in_bed", s.timeInBed)
            writeOptStr(out, "total_sleep", s.totalSleep)
            writeOptStr(out, "rem", s.rem)
            writeOptStr(out, "deep", s.deep)
            writeOptStr(out, "light", s.light)
            writeOptStr(out, "awake", s.awake)
            writeOptF64(out, "sleep_efficiency", s.sleepEfficiency)
            writeOptI64(out, "sleep_score", s.sleepScore)
            writeOptI64(out, "quality", s.quality)
            writeOptI64(out, "awakenings", s.awakenings)
            writeOptF64(out, "heart_rate", s.heartRate)
            writeOptF64(out, "hypopnea", s.hypopnea)
            writeOptF64(out, "respiratory_rate", s.respiratoryRate)
            writeOptStr(out, "notes", s.notes)
        }
    }

    private fun writeOptF64(
        out: StringBuilder,
        key: String,
        v: Double?,
    ) {
        if (v != null) {
            out.appendLine("    $key: ${fmtNum(v)}")
        }
    }

    private fun writeOptI64(
        out: StringBuilder,
        key: String,
        v: Long?,
    ) {
        if (v != null) {
            out.appendLine("    $key: $v")
        }
    }

    private fun writeOptStr(
        out: StringBuilder,
        key: String,
        v: String?,
    ) {
        if (v != null) {
            out.appendLine("    $key: $v")
        }
    }

    /** Match `rcl::emit::fmt_num` (ASCII decimals; locale-independent). */
    internal fun fmtNum(v: Double): String =
        if (v.isFinite() && v % 1.0 == 0.0 && abs(v) < 1e15) {
            v.toLong().toString()
        } else {
            // Rust `format!("{v}")` for finite non-integers; Kotlin/JVM toString
            // matches for the values we emit in goldens (13.5, 76.2, 30.5, …).
            v.toString()
        }

    /** Match `rcl::emit::normalize_time`. */
    internal fun normalizeTime(t: String): String {
        val trimmed = t.trim()
        val parts = trimmed.split(':', limit = 2)
        if (parts.size == 2) {
            val h = parts[0].toIntOrNull()
            val m = parts[1].toIntOrNull()
            if (h != null && m != null) {
                return "%02d:%02d".format(java.util.Locale.US, h, m)
            }
        }
        return trimmed
    }

    private fun validateQuotedName(name: String) {
        require(name.isNotEmpty()) { "product name is empty" }
        require('"' !in name && '\n' !in name && '\r' !in name) {
            "product name \"$name\" contains a quote or newline"
        }
    }

    private fun validateName(
        s: String,
        what: String,
    ) {
        require('\n' !in s && '\r' !in s) { "$what contains a newline" }
    }

    private fun validateUnit(unit: String) {
        require(unit.isNotEmpty()) { "unit is empty" }
        require(
            unit.all { ch ->
                ch in 'a'..'z' || ch in 'A'..'Z' || ch in '0'..'9' || ch == '-' || ch == '_'
            },
        ) {
            "invalid unit \"$unit\""
        }
    }
}
