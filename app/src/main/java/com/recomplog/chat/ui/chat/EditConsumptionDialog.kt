package com.recomplog.chat.ui.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.recomplog.chat.R
import com.recomplog.chat.data.DraftConsumption
import com.recomplog.chat.data.EventTimePolicy

@Composable
fun EditConsumptionDialog(
    item: DraftConsumption,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSave: (DraftConsumption) -> Unit,
    onDelete: () -> Unit,
) {
    var name by remember(item.localId) { mutableStateOf(item.name) }
    var date by remember(item.localId) { mutableStateOf(item.date) }
    var time by remember(item.localId) { mutableStateOf(item.time) }
    var quantity by remember(item.localId) { mutableStateOf(item.quantity.toString()) }
    var unit by remember(item.localId) { mutableStateOf(item.unit) }
    var allowMidnight by remember(item.localId) { mutableStateOf(item.allowMidnight) }
    var localError by remember { mutableStateOf<String?>(null) }
    val nameRequired = stringResource(R.string.error_name_required)
    val dateTimeRequired = stringResource(R.string.error_date_time_required)
    val quantityNumber = stringResource(R.string.error_quantity_number)
    val unitRequired = stringResource(R.string.error_unit_required)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_edit_consumption_title)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.field_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = date,
                    onValueChange = { date = it },
                    label = { Text(stringResource(R.string.field_date_ymd)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = time,
                    onValueChange = { time = it },
                    label = { Text(stringResource(R.string.field_time_hm)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = quantity,
                    onValueChange = { quantity = it },
                    label = { Text(stringResource(R.string.field_quantity)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = unit,
                    onValueChange = { unit = it },
                    label = { Text(stringResource(R.string.field_unit)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (EventTimePolicy.isLocalMidnightTime(time) || allowMidnight) {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = allowMidnight,
                            onCheckedChange = { allowMidnight = it },
                        )
                        Text(
                            stringResource(R.string.checkbox_allow_midnight),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                val shown = localError ?: errorMessage
                if (shown != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        shown,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val qty = quantity.trim().toDoubleOrNull()
                    if (name.isBlank()) {
                        localError = nameRequired
                        return@TextButton
                    }
                    if (date.isBlank() || time.isBlank()) {
                        localError = dateTimeRequired
                        return@TextButton
                    }
                    if (qty == null) {
                        localError = quantityNumber
                        return@TextButton
                    }
                    if (unit.isBlank()) {
                        localError = unitRequired
                        return@TextButton
                    }
                    localError = null
                    onSave(
                        item.copy(
                            name = name.trim(),
                            date = date.trim(),
                            time = time.trim(),
                            quantity = qty,
                            unit = unit.trim(),
                            allowMidnight = allowMidnight,
                        ),
                    )
                },
            ) {
                Text(stringResource(R.string.action_save))
            }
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
