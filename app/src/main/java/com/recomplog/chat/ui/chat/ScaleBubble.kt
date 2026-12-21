package com.recomplog.chat.ui.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.recomplog.chat.R
import com.recomplog.chat.data.DraftScale
import com.recomplog.chat.data.RclEmit
import com.recomplog.chat.ui.theme.ScaleContainerDark
import com.recomplog.chat.ui.theme.ScaleContainerLight
import com.recomplog.chat.ui.theme.ScaleOnContainerDark
import com.recomplog.chat.ui.theme.ScaleOnContainerLight

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ScaleBubble(
    sample: DraftScale,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = isSystemInDarkTheme()
    val container = if (dark) ScaleContainerDark else ScaleContainerLight
    val onContainer = if (dark) ScaleOnContainerDark else ScaleOnContainerLight
    val scaleLabel = stringResource(R.string.chat_scale_label)
    val cd = stringResource(R.string.chat_cd_scale, sample.date)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.End,
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp),
            color = container,
            modifier =
                Modifier
                    .widthIn(max = 320.dp)
                    .semantics { contentDescription = cd }
                    .combinedClickable(onClick = {}, onLongClick = onLongPress),
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        Icons.Filled.MonitorWeight,
                        contentDescription = null,
                        tint = onContainer,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(scaleLabel, style = MaterialTheme.typography.titleSmall, color = onContainer)
                    SyncTickIcon(sample.syncTick)
                }
                Text(
                    text = scaleSummary(sample),
                    style = MaterialTheme.typography.bodyMedium,
                    color = onContainer.copy(alpha = 0.9f),
                    modifier = Modifier.padding(top = 4.dp),
                )
                sample.checkError?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
internal fun scaleSummary(s: DraftScale): String {
    val parts = mutableListOf<String>()
    s.weightKg?.let { parts += "${RclEmit.fmtNum(it)} kg" }
    s.bodyFatPct?.let { parts += "${RclEmit.fmtNum(it)}% fat" }
    s.skeletalMusclePct?.let { parts += "${RclEmit.fmtNum(it)}% muscle" }
    s.visceralFatLevel?.let { parts += "VF $it" }
    s.restingMetabolismKcal?.let { parts += "$it kcal" }
    return parts.joinToString(" · ").ifEmpty { stringResource(R.string.chat_empty_sample) }
}
