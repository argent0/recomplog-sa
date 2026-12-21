package com.recomplog.chat.ui.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.recomplog.chat.data.DraftScale
import com.recomplog.chat.data.ScaleSend

@Composable
fun EditScaleDialog(
    sample: DraftScale,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSave: (DraftScale) -> Unit,
    onDelete: () -> Unit,
) {
    var date by remember(sample.localId) { mutableStateOf(sample.date) }
    var weight by remember(sample.localId) { mutableStateOf(sample.weightKg?.toString().orEmpty()) }
    var bf by remember(sample.localId) { mutableStateOf(sample.bodyFatPct?.toString().orEmpty()) }
    var sm by remember(sample.localId) {
        mutableStateOf(sample.skeletalMusclePct?.toString().orEmpty())
    }
    var vf by remember(sample.localId) {
        mutableStateOf(sample.visceralFatLevel?.toString().orEmpty())
    }
    var rmr by remember(sample.localId) {
        mutableStateOf(sample.restingMetabolismKcal?.toString().orEmpty())
    }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_edit_scale_title)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                NumberField(stringResource(R.string.field_date_ymd), date, KeyboardType.Text) { date = it }
                NumberField(stringResource(R.string.field_weight_kg), weight) { weight = it }
                NumberField(stringResource(R.string.field_body_fat_pct), bf) { bf = it }
                NumberField(stringResource(R.string.field_skeletal_muscle_pct), sm) { sm = it }
                NumberField(stringResource(R.string.field_visceral_fat_level), vf) { vf = it }
                NumberField(stringResource(R.string.field_resting_metabolism_kcal), rmr) { rmr = it }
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
                            ScaleSend
                                .plan(date, weight, bf, sm, vf, rmr)
                                .copy(localId = sample.localId, syncTick = sample.syncTick),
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

@Composable
internal fun NumberField(
    label: String,
    value: String,
    keyboard: KeyboardType = KeyboardType.Decimal,
    onChange: (String) -> Unit,
) {
    Spacer(Modifier.height(6.dp))
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        modifier = Modifier.fillMaxWidth(),
    )
}
