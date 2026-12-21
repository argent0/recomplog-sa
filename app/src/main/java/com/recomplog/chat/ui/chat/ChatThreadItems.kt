package com.recomplog.chat.ui.chat

import com.recomplog.chat.data.DraftConsumption
import com.recomplog.chat.data.DraftDocument
import com.recomplog.chat.data.DraftProduct
import com.recomplog.chat.data.DraftScale
import com.recomplog.chat.data.DraftSleep
import com.recomplog.chat.data.LocalSyncTick
import com.recomplog.chat.data.RclEmit

/**
 * Flatten a structured draft into chat rows.
 *
 * Order: product defs first, then event dates. Under each date: scale,
 * sleep, then consumption HH:MM buckets. UUID/TZ are never rows.
 */
sealed class ChatThreadItem {
    abstract val key: String

    data class DateSeparator(
        val date: String,
    ) : ChatThreadItem() {
        override val key: String get() = "date:$date"
    }

    data class TimeSeparator(
        val date: String,
        val time: String,
    ) : ChatThreadItem() {
        override val key: String get() = "time:$date:$time"
    }

    data class ProductCard(
        val product: DraftProduct,
    ) : ChatThreadItem() {
        override val key: String get() = "product:${product.localId}"
        val syncTick: LocalSyncTick get() = product.syncTick
    }

    data class ConsumptionBubble(
        val item: DraftConsumption,
    ) : ChatThreadItem() {
        override val key: String get() = "consumption:${item.localId}"
        val syncTick: LocalSyncTick get() = item.syncTick
    }

    data class ScaleBubble(
        val sample: DraftScale,
    ) : ChatThreadItem() {
        override val key: String get() = "scale:${sample.localId}"
        val syncTick: LocalSyncTick get() = sample.syncTick
    }

    data class SleepBubble(
        val sample: DraftSleep,
    ) : ChatThreadItem() {
        override val key: String get() = "sleep:${sample.localId}"
        val syncTick: LocalSyncTick get() = sample.syncTick
    }
}

object ChatThreadBuilder {
    fun build(doc: DraftDocument): List<ChatThreadItem> {
        val out = ArrayList<ChatThreadItem>()
        for (p in doc.products) {
            out += ChatThreadItem.ProductCard(p)
        }
        val scaleByDate =
            doc.scale.groupBy { it.date }.mapValues { e -> e.value.maxBy { it.localId } }
        val sleepByDate =
            doc.sleep.groupBy { it.date }.mapValues { e -> e.value.maxBy { it.localId } }
        val meals =
            doc.consumptions.sortedWith(
                compareBy({ it.date }, { RclEmit.normalizeTime(it.time) }),
            )
        val dates =
            (scaleByDate.keys + sleepByDate.keys + meals.map { it.date }.toSet())
                .sorted()
        var i = 0
        for (date in dates) {
            out += ChatThreadItem.DateSeparator(date)
            scaleByDate[date]?.let { out += ChatThreadItem.ScaleBubble(it) }
            sleepByDate[date]?.let { out += ChatThreadItem.SleepBubble(it) }
            while (i < meals.size && meals[i].date == date) {
                val time = RclEmit.normalizeTime(meals[i].time)
                out += ChatThreadItem.TimeSeparator(date, time)
                while (
                    i < meals.size &&
                    meals[i].date == date &&
                    RclEmit.normalizeTime(meals[i].time) == time
                ) {
                    out += ChatThreadItem.ConsumptionBubble(meals[i])
                    i++
                }
            }
        }
        return out
    }
}
