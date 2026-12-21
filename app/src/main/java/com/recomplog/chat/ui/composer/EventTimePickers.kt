package com.recomplog.chat.ui.composer

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.recomplog.chat.R
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

enum class EventTimePickerStep {
    Hidden,
    Date,
    Time,
    DateOnly,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventTimePickers(
    step: EventTimePickerStep,
    date: String,
    time: String,
    onDismiss: () -> Unit,
    onDatePicked: (String) -> Unit,
    onTimePicked: (String) -> Unit,
) {
    val datePickerCd = stringResource(R.string.picker_date_cd)
    val timePickerCd = stringResource(R.string.picker_time_cd)
    if (step == EventTimePickerStep.Date || step == EventTimePickerStep.DateOnly) {
        val initialMillis =
            parseDateUtcMillis(date) ?: System.currentTimeMillis()
        val state =
            rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = onDismiss,
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = state.selectedDateMillis ?: return@TextButton
                        onDatePicked(formatDateUtc(millis))
                    },
                ) {
                    Text(
                        if (step ==
                            EventTimePickerStep.DateOnly
                        ) {
                            stringResource(R.string.action_ok)
                        } else {
                            stringResource(R.string.picker_next)
                        },
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
            },
        ) {
            DatePicker(
                state = state,
                modifier = Modifier.semantics { contentDescription = datePickerCd },
            )
        }
    }
    if (step == EventTimePickerStep.Time) {
        val parsed = parseTime(time) ?: LocalTime.of(12, 0)
        val state =
            rememberTimePickerState(
                initialHour = parsed.hour,
                initialMinute = parsed.minute,
                is24Hour = true,
            )
        AlertDialog(
            onDismissRequest = onDismiss,
            confirmButton = {
                TextButton(
                    onClick = {
                        onTimePicked("%02d:%02d".format(state.hour, state.minute))
                    },
                ) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
            },
            title = { Text(stringResource(R.string.picker_event_time_title)) },
            text = {
                TimePicker(
                    state = state,
                    modifier = Modifier.semantics { contentDescription = timePickerCd },
                )
            },
        )
    }
}

internal fun parseDateUtcMillis(date: String): Long? =
    runCatching {
        LocalDate
            .parse(date.trim())
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
    }.getOrNull()

internal fun formatDateUtc(millis: Long): String =
    Instant
        .ofEpochMilli(millis)
        .atOffset(ZoneOffset.UTC)
        .toLocalDate()
        .toString()

internal fun parseTime(time: String): LocalTime? =
    runCatching {
        val parts = time.trim().split(':', limit = 2)
        LocalTime.of(parts[0].toInt(), parts[1].toInt())
    }.getOrNull()
