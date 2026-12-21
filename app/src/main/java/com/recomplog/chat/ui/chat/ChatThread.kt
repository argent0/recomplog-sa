package com.recomplog.chat.ui.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.recomplog.chat.R
import com.recomplog.chat.data.DraftConsumption
import com.recomplog.chat.data.DraftProduct
import com.recomplog.chat.data.DraftScale
import com.recomplog.chat.data.DraftSleep

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatThread(
    items: List<ChatThreadItem>,
    emptySubtitle: String?,
    onLongPressConsumption: (DraftConsumption) -> Unit,
    onLongPressProduct: (DraftProduct) -> Unit,
    modifier: Modifier = Modifier,
    onLongPressScale: (DraftScale) -> Unit = {},
    onLongPressSleep: (DraftSleep) -> Unit = {},
) {
    if (items.isEmpty()) {
        Column(
            modifier =
                modifier
                    .fillMaxSize()
                    .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.chat_empty_title), style = MaterialTheme.typography.titleMedium)
            if (emptySubtitle != null) {
                Text(
                    emptySubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            Text(
                stringResource(R.string.chat_empty_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 16.dp),
            )
        }
        return
    }

    val listState = rememberLazyListState()
    LaunchedEffect(items.size) {
        if (items.isNotEmpty()) {
            listState.animateScrollToItem(items.lastIndex)
        }
    }

    // Collapse into sticky date sections; products stay above the timeline.
    val sections = rememberThreadSections(items)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(bottom = 24.dp, top = 8.dp),
    ) {
        items(sections.leadingProducts, key = { it.key }) { row ->
            val card = row as ChatThreadItem.ProductCard
            ProductCard(
                product = card.product,
                onLongPress = { onLongPressProduct(card.product) },
            )
        }
        for (section in sections.dateSections) {
            stickyHeader(key = "sticky:${section.date}") {
                DateSeparatorChip(section.date)
            }
            items(section.rows, key = { it.key }) { row ->
                when (row) {
                    is ChatThreadItem.TimeSeparator -> TimeSeparatorLabel(row.time)
                    is ChatThreadItem.ConsumptionBubble ->
                        ConsumptionBubble(
                            item = row.item,
                            onLongPress = { onLongPressConsumption(row.item) },
                        )
                    is ChatThreadItem.ProductCard ->
                        ProductCard(
                            product = row.product,
                            onLongPress = { onLongPressProduct(row.product) },
                        )
                    is ChatThreadItem.ScaleBubble ->
                        ScaleBubble(
                            sample = row.sample,
                            onLongPress = { onLongPressScale(row.sample) },
                        )
                    is ChatThreadItem.SleepBubble ->
                        SleepBubble(
                            sample = row.sample,
                            onLongPress = { onLongPressSleep(row.sample) },
                        )
                    is ChatThreadItem.DateSeparator -> Unit
                }
            }
        }
    }
}

private data class DateSection(
    val date: String,
    val rows: List<ChatThreadItem>,
)

private data class ThreadSections(
    val leadingProducts: List<ChatThreadItem>,
    val dateSections: List<DateSection>,
)

@Composable
private fun rememberThreadSections(items: List<ChatThreadItem>): ThreadSections =
    androidx.compose.runtime.remember(items) {
        val leading = mutableListOf<ChatThreadItem>()
        val sections = mutableListOf<DateSection>()
        var currentDate: String? = null
        var currentRows: MutableList<ChatThreadItem>? = null
        for (item in items) {
            when (item) {
                is ChatThreadItem.ProductCard -> {
                    if (currentDate == null) {
                        leading += item
                    } else {
                        currentRows!!.add(item)
                    }
                }
                is ChatThreadItem.DateSeparator -> {
                    currentDate = item.date
                    currentRows = mutableListOf()
                    sections += DateSection(item.date, currentRows)
                }
                else -> {
                    currentRows?.add(item)
                }
            }
        }
        ThreadSections(leading, sections)
    }
