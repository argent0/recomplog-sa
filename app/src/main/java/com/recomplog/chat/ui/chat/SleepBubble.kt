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
import androidx.compose.material.icons.filled.Bedtime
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
import com.recomplog.chat.data.DraftSleep
import com.recomplog.chat.data.RclEmit
import com.recomplog.chat.ui.theme.SleepContainerDark
import com.recomplog.chat.ui.theme.SleepContainerLight
import com.recomplog.chat.ui.theme.SleepOnContainerDark
import com.recomplog.chat.ui.theme.SleepOnContainerLight

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SleepBubble(
    sample: DraftSleep,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = isSystemInDarkTheme()
    val container = if (dark) SleepContainerDark else SleepContainerLight
    val onContainer = if (dark) SleepOnContainerDark else SleepOnContainerLight
    val sleepLabel = stringResource(R.string.chat_sleep_label)
    val cd = stringResource(R.string.chat_cd_sleep, sample.date)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.End,
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp, 16.dp, 4.dp, 16.dp),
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
                        Icons.Filled.Bedtime,
                        contentDescription = null,
                        tint = onContainer,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(sleepLabel, style = MaterialTheme.typography.titleSmall, color = onContainer)
                    SyncTickIcon(sample.syncTick)
                }
                Text(
                    text = sleepSummary(sample),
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
internal fun sleepSummary(s: DraftSleep): String {
    val parts = mutableListOf<String>()
    s.totalSleep?.let { parts += it }
    s.rem?.let { parts += "rem $it" }
    s.deep?.let { parts += "deep $it" }
    s.awake?.let { parts += "awake $it" }
    s.heartRate?.let { parts += "HR ${RclEmit.fmtNum(it)}" }
    s.hypopnea?.let { parts += "AHI $it" }
    s.respiratoryRate?.let { parts += "RR $it" }
    s.bedtime?.let { parts += "in $it" }
    s.wakeTime?.let { parts += "out $it" }
    s.notes?.let { parts += it }
    return parts.joinToString(" · ").ifEmpty { stringResource(R.string.chat_empty_sample) }
}
