package com.recomplog.chat.ui.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.recomplog.chat.R
import com.recomplog.chat.data.DraftSleep
import com.recomplog.chat.data.SleepSend

@Composable
fun EditSleepDialog(
    sample: DraftSleep,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSave: (DraftSleep) -> Unit,
    onDelete: () -> Unit,
) {
    var date by remember(sample.localId) { mutableStateOf(sample.date) }
    var total by remember(sample.localId) { mutableStateOf(sample.totalSleep.orEmpty()) }
    var rem by remember(sample.localId) { mutableStateOf(sample.rem.orEmpty()) }
    var deep by remember(sample.localId) { mutableStateOf(sample.deep.orEmpty()) }
    var awake by remember(sample.localId) { mutableStateOf(sample.awake.orEmpty()) }
    var hr by remember(sample.localId) { mutableStateOf(sample.heartRate?.toString().orEmpty()) }
    var ahi by remember(sample.localId) { mutableStateOf(sample.hypopnea?.toString().orEmpty()) }
    var rr by remember(sample.localId) {
        mutableStateOf(sample.respiratoryRate?.toString().orEmpty())
    }
    var bedtime by remember(sample.localId) { mutableStateOf(sample.bedtime.orEmpty()) }
    var wake by remember(sample.localId) { mutableStateOf(sample.wakeTime.orEmpty()) }
    var tib by remember(sample.localId) { mutableStateOf(sample.timeInBed.orEmpty()) }
    var light by remember(sample.localId) { mutableStateOf(sample.light.orEmpty()) }
    var eff by remember(sample.localId) {
        mutableStateOf(sample.sleepEfficiency?.toString().orEmpty())
    }
    var score by remember(sample.localId) { mutableStateOf(sample.sleepScore?.toString().orEmpty()) }
    var quality by remember(sample.localId) { mutableStateOf(sample.quality?.toString().orEmpty()) }
    var awakenings by remember(sample.localId) {
        mutableStateOf(sample.awakenings?.toString().orEmpty())
    }
    var notes by remember(sample.localId) { mutableStateOf(sample.notes.orEmpty()) }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_edit_sleep_title)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                NumberField(stringResource(R.string.field_date_ymd), date, KeyboardType.Text) { date = it }
                NumberField("total_sleep (min or 7h 1m)", total, KeyboardType.Text) { total = it }
                NumberField("rem", rem, KeyboardType.Text) { rem = it }
                NumberField("deep", deep, KeyboardType.Text) { deep = it }
                NumberField("awake", awake, KeyboardType.Text) { awake = it }
                NumberField("heart_rate", hr) { hr = it }
                NumberField("hypopnea", ahi) { ahi = it }
                NumberField("respiratory_rate", rr) { rr = it }
                NumberField("bedtime", bedtime, KeyboardType.Text) { bedtime = it }
                NumberField("wake_time", wake, KeyboardType.Text) { wake = it }
                NumberField("time_in_bed", tib, KeyboardType.Text) { tib = it }
                NumberField("light", light, KeyboardType.Text) { light = it }
                NumberField("sleep_efficiency", eff) { eff = it }
                NumberField("sleep_score", score) { score = it }
                NumberField("quality", quality) { quality = it }
                NumberField("awakenings", awakenings) { awakenings = it }
                NumberField("notes", notes, KeyboardType.Text) { notes = it }
                val shown = localError ?: errorMessage
                if (shown != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(shown, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    try {
                        localError = null
                        onSave(
                            SleepSend
                                .plan(
                                    date = date,
                                    bedtime = bedtime,
                                    wakeTime = wake,
                                    timeInBed = tib,
                                    totalSleep = total,
                                    rem = rem,
                                    deep = deep,
                                    light = light,
                                    awake = awake,
                                    sleepEfficiency = eff,
                                    sleepScore = score,
                                    quality = quality,
                                    awakenings = awakenings,
                                    heartRate = hr,
                                    hypopnea = ahi,
                                    respiratoryRate = rr,
                                    notes = notes,
                                ).copy(localId = sample.localId, syncTick = sample.syncTick),
                        )
                    } catch (e: IllegalArgumentException) {
                        localError = e.message
                    }
                },
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onDelete) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
            }
        },
    )
}
