package com.recomplog.chat.ui.chat

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.recomplog.chat.R
import com.recomplog.chat.data.LocalSyncTick

@Composable
fun SyncTickIcon(
    tick: LocalSyncTick,
    modifier: Modifier = Modifier,
) {
    when (tick) {
        LocalSyncTick.UNFLUSHED ->
            Icon(
                imageVector = Icons.Default.Schedule,
                contentDescription = stringResource(R.string.sync_unflushed),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = modifier.size(14.dp),
            )
        LocalSyncTick.EDITED ->
            Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = stringResource(R.string.sync_edited),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = modifier.size(14.dp),
            )
        LocalSyncTick.ONE_TICK ->
            Icon(
                imageVector = Icons.Default.Done,
                contentDescription = stringResource(R.string.sync_one_tick),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = modifier.size(14.dp),
            )
        LocalSyncTick.FLUSHED ->
            Row(modifier = modifier) {
                Icon(
                    imageVector = Icons.Default.Done,
                    contentDescription = stringResource(R.string.sync_flushed),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp),
                )
                Icon(
                    imageVector = Icons.Default.Done,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp),
                )
            }
        LocalSyncTick.LOCKED ->
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = stringResource(R.string.sync_locked),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = modifier.size(14.dp),
            )
        LocalSyncTick.ERROR ->
            Icon(
                imageVector = Icons.Default.Error,
                contentDescription = stringResource(R.string.sync_error),
                tint = MaterialTheme.colorScheme.error,
                modifier = modifier.size(14.dp),
            )
    }
}
