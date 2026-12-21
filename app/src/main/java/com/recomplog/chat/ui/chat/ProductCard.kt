package com.recomplog.chat.ui.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.recomplog.chat.data.DraftMacros
import com.recomplog.chat.data.DraftProduct
import com.recomplog.chat.data.RclEmit

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun ProductCard(
    product: DraftProduct,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .combinedClickable(
                    onClick = {},
                    onLongClick = onLongPress,
                ),
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface,
            ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                SyncTickIcon(product.syncTick)
            }
            product.checkError?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            product.kind?.let { kind ->
                Text(
                    text = kind,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            if (product.tags.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    for (tag in product.tags) {
                        AssistChip(
                            onClick = {},
                            label = { Text(tag) },
                            enabled = false,
                        )
                    }
                }
            }
            refLabel(product)?.let { ref ->
                Text(
                    text = ref,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            if (product.macros.hasAny()) {
                Text(
                    text = macrosSummary(product.macros),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

private fun refLabel(p: DraftProduct): String? =
    when {
        p.referenceQuantity != null && p.referenceUnit != null ->
            "ref ${RclEmit.fmtNum(p.referenceQuantity)} ${p.referenceUnit}"
        p.referenceQuantity != null -> "ref ${RclEmit.fmtNum(p.referenceQuantity)}"
        p.referenceUnit != null -> "ref ${p.referenceUnit}"
        else -> null
    }

private fun macrosSummary(m: DraftMacros): String {
    val parts = mutableListOf<String>()
    m.energyKcal?.let { parts += "${RclEmit.fmtNum(it)} kcal" }
    m.proteinG?.let { parts += "P ${RclEmit.fmtNum(it)}g" }
    m.carbohydratesG?.let { parts += "C ${RclEmit.fmtNum(it)}g" }
    m.fatG?.let { parts += "F ${RclEmit.fmtNum(it)}g" }
    m.fiberG?.let { parts += "Fi ${RclEmit.fmtNum(it)}g" }
    m.sugarsG?.let { parts += "S ${RclEmit.fmtNum(it)}g" }
    return parts.joinToString(" · ")
}
