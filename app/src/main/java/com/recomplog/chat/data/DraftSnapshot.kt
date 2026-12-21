package com.recomplog.chat.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Structured JSON of a flushed [DraftDocument]. Used to restore a frozen chat
 * without parsing `.rcl` (the phone has no second RCL dialect).
 */
object DraftSnapshot {
    fun encode(doc: DraftDocument): String {
        val root = JSONObject()
        root.put(
            "products",
            JSONArray().also { arr ->
                for (p in doc.products) {
                    arr.put(
                        JSONObject()
                            .put("name", p.name)
                            .putNullable("productId", p.productId)
                            .putNullable("kind", p.kind)
                            .put("tags", JSONArray(p.tags))
                            .putNullable("referenceQuantity", p.referenceQuantity)
                            .putNullable("referenceUnit", p.referenceUnit)
                            .put("macros", macrosJson(p.macros))
                            .putNullable("fromFoundation", p.fromFoundation),
                    )
                }
            },
        )
        root.put(
            "consumptions",
            JSONArray().also { arr ->
                for (c in doc.consumptions) {
                    arr.put(
                        JSONObject()
                            .put("date", c.date)
                            .put("time", c.time)
                            .putNullable("productId", c.productId)
                            .put("name", c.name)
                            .put("quantity", c.quantity)
                            .put("unit", c.unit)
                            .put("allowMidnight", c.allowMidnight),
                    )
                }
            },
        )
        root.put(
            "scale",
            JSONArray().also { arr ->
                for (s in doc.scale) {
                    arr.put(
                        JSONObject()
                            .put("date", s.date)
                            .putNullable("weightKg", s.weightKg)
                            .putNullable("bodyFatPct", s.bodyFatPct)
                            .putNullable("skeletalMusclePct", s.skeletalMusclePct)
                            .putNullable("visceralFatLevel", s.visceralFatLevel)
                            .putNullable("restingMetabolismKcal", s.restingMetabolismKcal),
                    )
                }
            },
        )
        root.put(
            "sleep",
            JSONArray().also { arr ->
                for (s in doc.sleep) {
                    arr.put(
                        JSONObject()
                            .put("date", s.date)
                            .putNullable("bedtime", s.bedtime)
                            .putNullable("wakeTime", s.wakeTime)
                            .putNullable("timeInBed", s.timeInBed)
                            .putNullable("totalSleep", s.totalSleep)
                            .putNullable("rem", s.rem)
                            .putNullable("deep", s.deep)
                            .putNullable("light", s.light)
                            .putNullable("awake", s.awake)
                            .putNullable("sleepEfficiency", s.sleepEfficiency)
                            .putNullable("sleepScore", s.sleepScore)
                            .putNullable("quality", s.quality)
                            .putNullable("awakenings", s.awakenings)
                            .putNullable("heartRate", s.heartRate)
                            .putNullable("hypopnea", s.hypopnea)
                            .putNullable("respiratoryRate", s.respiratoryRate)
                            .putNullable("notes", s.notes),
                    )
                }
            },
        )
        return root.toString()
    }

    fun decode(json: String?): DraftDocument? {
        if (json.isNullOrBlank()) return null
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
        return DraftDocument(
            uuid = "",
            tz = "",
            products = parseProducts(root.optJSONArray("products")),
            consumptions = parseConsumptions(root.optJSONArray("consumptions")),
            scale = parseScale(root.optJSONArray("scale")),
            sleep = parseSleep(root.optJSONArray("sleep")),
        )
    }

    fun hasUncommitted(current: DraftDocument): Boolean =
        current.products.any { it.syncTick.isUncommitted() } ||
            current.consumptions.any { it.syncTick.isUncommitted() } ||
            current.scale.any { it.syncTick.isUncommitted() } ||
            current.sleep.any { it.syncTick.isUncommitted() }

    fun uncommittedOf(current: DraftDocument): DraftDocument =
        current.copy(
            products = current.products.filter { it.syncTick.isUncommitted() },
            consumptions = current.consumptions.filter { it.syncTick.isUncommitted() },
            scale = current.scale.filter { it.syncTick.isUncommitted() },
            sleep = current.sleep.filter { it.syncTick.isUncommitted() },
        )

    private fun macrosJson(m: DraftMacros): JSONObject =
        JSONObject()
            .putNullable("energyKcal", m.energyKcal)
            .putNullable("proteinG", m.proteinG)
            .putNullable("carbohydratesG", m.carbohydratesG)
            .putNullable("fatG", m.fatG)
            .putNullable("fiberG", m.fiberG)
            .putNullable("sugarsG", m.sugarsG)

    private fun parseProducts(arr: JSONArray?): List<DraftProduct> {
        if (arr == null) return emptyList()
        val out = ArrayList<DraftProduct>(arr.length())
        for (i in 0 until arr.length()) {
            val row = arr.optJSONObject(i) ?: continue
            val macros = row.optJSONObject("macros")
            val tagsArr = row.optJSONArray("tags")
            val tags = mutableListOf<String>()
            if (tagsArr != null) {
                for (t in 0 until tagsArr.length()) {
                    tags += tagsArr.optString(t)
                }
            }
            out +=
                DraftProduct(
                    name = row.optString("name"),
                    productId = row.optLongOrNull("productId"),
                    kind = row.optStringOrNull("kind"),
                    tags = tags,
                    referenceQuantity = row.optDoubleOrNull("referenceQuantity"),
                    referenceUnit = row.optStringOrNull("referenceUnit"),
                    macros =
                        DraftMacros(
                            energyKcal = macros?.optDoubleOrNull("energyKcal"),
                            proteinG = macros?.optDoubleOrNull("proteinG"),
                            carbohydratesG = macros?.optDoubleOrNull("carbohydratesG"),
                            fatG = macros?.optDoubleOrNull("fatG"),
                            fiberG = macros?.optDoubleOrNull("fiberG"),
                            sugarsG = macros?.optDoubleOrNull("sugarsG"),
                        ),
                    fromFoundation = row.optStringOrNull("fromFoundation"),
                    syncTick = LocalSyncTick.FLUSHED,
                )
        }
        return out
    }

    private fun parseConsumptions(arr: JSONArray?): List<DraftConsumption> {
        if (arr == null) return emptyList()
        val out = ArrayList<DraftConsumption>(arr.length())
        for (i in 0 until arr.length()) {
            val row = arr.optJSONObject(i) ?: continue
            out +=
                DraftConsumption(
                    date = row.optString("date"),
                    time = row.optString("time"),
                    productId = row.optLongOrNull("productId"),
                    name = row.optString("name"),
                    quantity = row.optDouble("quantity"),
                    unit = row.optString("unit"),
                    allowMidnight = row.optBoolean("allowMidnight", false),
                    syncTick = LocalSyncTick.FLUSHED,
                )
        }
        return out
    }

    private fun parseScale(arr: JSONArray?): List<DraftScale> {
        if (arr == null) return emptyList()
        val out = ArrayList<DraftScale>(arr.length())
        for (i in 0 until arr.length()) {
            val row = arr.optJSONObject(i) ?: continue
            out +=
                DraftScale(
                    date = row.optString("date"),
                    weightKg = row.optDoubleOrNull("weightKg"),
                    bodyFatPct = row.optDoubleOrNull("bodyFatPct"),
                    skeletalMusclePct = row.optDoubleOrNull("skeletalMusclePct"),
                    visceralFatLevel = row.optLongOrNull("visceralFatLevel"),
                    restingMetabolismKcal = row.optLongOrNull("restingMetabolismKcal"),
                    syncTick = LocalSyncTick.FLUSHED,
                )
        }
        return out
    }

    private fun parseSleep(arr: JSONArray?): List<DraftSleep> {
        if (arr == null) return emptyList()
        val out = ArrayList<DraftSleep>(arr.length())
        for (i in 0 until arr.length()) {
            val row = arr.optJSONObject(i) ?: continue
            out +=
                DraftSleep(
                    date = row.optString("date"),
                    bedtime = row.optStringOrNull("bedtime"),
                    wakeTime = row.optStringOrNull("wakeTime"),
                    timeInBed = row.optStringOrNull("timeInBed"),
                    totalSleep = row.optStringOrNull("totalSleep"),
                    rem = row.optStringOrNull("rem"),
                    deep = row.optStringOrNull("deep"),
                    light = row.optStringOrNull("light"),
                    awake = row.optStringOrNull("awake"),
                    sleepEfficiency = row.optDoubleOrNull("sleepEfficiency"),
                    sleepScore = row.optLongOrNull("sleepScore"),
                    quality = row.optLongOrNull("quality"),
                    awakenings = row.optLongOrNull("awakenings"),
                    heartRate = row.optDoubleOrNull("heartRate"),
                    hypopnea = row.optDoubleOrNull("hypopnea"),
                    respiratoryRate = row.optDoubleOrNull("respiratoryRate"),
                    notes = row.optStringOrNull("notes"),
                    syncTick = LocalSyncTick.FLUSHED,
                )
        }
        return out
    }

    private fun JSONObject.putNullable(
        key: String,
        value: Any?,
    ): JSONObject {
        if (value != null) put(key, value)
        return this
    }

    private fun JSONObject.optStringOrNull(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key).trim().ifEmpty { null }
    }

    private fun JSONObject.optDoubleOrNull(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        val v = optDouble(key, Double.NaN)
        return v.takeIf { it.isFinite() }
    }

    private fun JSONObject.optLongOrNull(key: String): Long? {
        if (!has(key) || isNull(key)) return null
        return optLong(key)
    }
}
