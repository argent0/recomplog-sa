package com.recomplog.chat.ui.composer

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.recomplog.chat.R
import com.recomplog.chat.data.EventTimePolicy
import com.recomplog.chat.data.ProductHit
import com.recomplog.chat.data.UnitAutofill
import com.recomplog.chat.ui.sessions.BodyField
import com.recomplog.chat.ui.sessions.ComposerMode
import com.recomplog.chat.ui.sessions.ComposerUiState

@Composable
fun ComposerBar(
    state: ComposerUiState,
    onQueryChange: (String) -> Unit,
    onSelectProduct: (ProductHit) -> Unit,
    onQuantityChange: (String) -> Unit,
    onUnknownUnitChange: (String) -> Unit,
    onEventTimeClick: () -> Unit,
    onAllowMidnightChange: (Boolean) -> Unit,
    onNewProduct: () -> Unit,
    onBodyField: (BodyField, String) -> Unit,
    onToggleSleepMore: () -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current

    fun send() {
        if (!state.canSend) return
        focusManager.clearFocus()
        onSend()
    }
    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding(),
        tonalElevation = 3.dp,
        shadowElevation = 4.dp,
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            when (state.mode) {
                ComposerMode.MEAL ->
                    MealComposer(
                        state = state,
                        onQueryChange = onQueryChange,
                        onSelectProduct = onSelectProduct,
                        onQuantityChange = onQuantityChange,
                        onUnknownUnitChange = onUnknownUnitChange,
                        onEventTimeClick = onEventTimeClick,
                        onAllowMidnightChange = onAllowMidnightChange,
                        onNewProduct = onNewProduct,
                        onSend = ::send,
                    )
                ComposerMode.SCALE ->
                    ScaleComposer(
                        state = state,
                        onEventTimeClick = onEventTimeClick,
                        onBodyField = onBodyField,
                        onSend = ::send,
                    )
                ComposerMode.SLEEP ->
                    SleepComposer(
                        state = state,
                        onEventTimeClick = onEventTimeClick,
                        onBodyField = onBodyField,
                        onToggleSleepMore = onToggleSleepMore,
                        onSend = ::send,
                    )
            }
            val err = state.sendError ?: state.catalogError
            if (err != null) {
                Text(
                    err,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun MealComposer(
    state: ComposerUiState,
    onQueryChange: (String) -> Unit,
    onSelectProduct: (ProductHit) -> Unit,
    onQuantityChange: (String) -> Unit,
    onUnknownUnitChange: (String) -> Unit,
    onEventTimeClick: () -> Unit,
    onAllowMidnightChange: (Boolean) -> Unit,
    onNewProduct: () -> Unit,
    onSend: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        val productSearchCd = stringResource(R.string.composer_product_search_cd)
        OutlinedTextField(
            value = state.query,
            onValueChange = onQueryChange,
            modifier =
                Modifier
                    .weight(1f)
                    .semantics { contentDescription = productSearchCd },
            label = { Text(stringResource(R.string.composer_product_label)) },
            placeholder = { Text(stringResource(R.string.composer_search_placeholder)) },
            singleLine = true,
            keyboardOptions =
                KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Next,
                ),
        )
        val newProductCd = stringResource(R.string.composer_new_product_cd)
        IconButton(
            onClick = onNewProduct,
            modifier = Modifier.semantics { contentDescription = newProductCd },
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
        }
    }
    if (state.suggestions.isNotEmpty()) {
        Spacer(Modifier.height(4.dp))
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (hit in state.suggestions) {
                val selected = hit.name.equals(state.query.trim(), ignoreCase = true)
                val chipCd = stringResource(R.string.composer_product_chip_cd, hit.name)
                FilterChip(
                    selected = selected,
                    onClick = { onSelectProduct(hit) },
                    label = { Text(hit.name) },
                    modifier =
                        Modifier.semantics {
                            contentDescription = chipCd
                        },
                )
            }
        }
    }
    Spacer(Modifier.height(8.dp))
    val quantityCd = stringResource(R.string.field_quantity)
    val unitCd = stringResource(R.string.field_unit)
    val eventTimeCd = stringResource(R.string.composer_event_time_cd)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = state.quantity,
            onValueChange = onQuantityChange,
            modifier =
                Modifier
                    .weight(1f)
                    .semantics { contentDescription = quantityCd },
            label = { Text(stringResource(R.string.composer_qty_label)) },
            singleLine = true,
            keyboardOptions =
                KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Send,
                ),
            keyboardActions = KeyboardActions(onSend = { onSend() }),
        )
        Text(
            text = state.unit,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.semantics { contentDescription = unitCd },
        )
        AssistChip(
            onClick = onEventTimeClick,
            label = {
                Text(
                    if (state.date.isBlank() || state.time.isBlank()) {
                        stringResource(R.string.composer_time_chip)
                    } else {
                        "${state.date} ${state.time}"
                    },
                )
            },
            leadingIcon = { Icon(Icons.Default.Schedule, contentDescription = null) },
            modifier = Modifier.semantics { contentDescription = eventTimeCd },
        )
        SendButton(enabled = state.canSend, onSend = onSend)
    }
    if (!state.unitLocked) {
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (u in UnitAutofill.UNKNOWN_UNITS) {
                val unitChipCd = stringResource(R.string.composer_unit_chip_cd, u)
                FilterChip(
                    selected = state.unit == u,
                    onClick = { onUnknownUnitChange(u) },
                    label = { Text(u) },
                    modifier = Modifier.semantics { contentDescription = unitChipCd },
                )
            }
        }
    }
    if (EventTimePolicy.isLocalMidnightTime(state.time) || state.allowMidnight) {
        TextButton(onClick = { onAllowMidnightChange(!state.allowMidnight) }) {
            Text(
                if (state.allowMidnight) {
                    stringResource(R.string.composer_midnight_allowed)
                } else {
                    stringResource(R.string.checkbox_allow_midnight)
                },
            )
        }
    }
}

@Composable
private fun ScaleComposer(
    state: ComposerUiState,
    onEventTimeClick: () -> Unit,
    onBodyField: (BodyField, String) -> Unit,
    onSend: () -> Unit,
) {
    DateAndSendRow(
        date = state.date,
        updatingText = if (state.scaleUpdating) stringResource(R.string.composer_updates_existing_scale) else null,
        canSend = state.canSend,
        onEventTimeClick = onEventTimeClick,
        onSend = onSend,
    )
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(220.dp)
                .verticalScroll(rememberScrollState()),
    ) {
        CompactField(stringResource(R.string.field_weight_kg), state.weightKg, BodyField.WEIGHT_KG, onBodyField)
        CompactField(stringResource(R.string.field_body_fat_pct), state.bodyFatPct, BodyField.BODY_FAT, onBodyField)
        CompactField(
            stringResource(R.string.field_skeletal_muscle_pct),
            state.skeletalMusclePct,
            BodyField.MUSCLE,
            onBodyField,
        )
        CompactField(
            stringResource(R.string.field_visceral_fat_level),
            state.visceralFatLevel,
            BodyField.VISCERAL,
            onBodyField,
        )
        CompactField(
            stringResource(R.string.field_resting_metabolism_kcal),
            state.restingMetabolismKcal,
            BodyField.RMR,
            onBodyField,
        )
    }
}

@Composable
private fun SleepComposer(
    state: ComposerUiState,
    onEventTimeClick: () -> Unit,
    onBodyField: (BodyField, String) -> Unit,
    onToggleSleepMore: () -> Unit,
    onSend: () -> Unit,
) {
    DateAndSendRow(
        date = state.date,
        updatingText = if (state.sleepUpdating) stringResource(R.string.composer_updates_existing_sleep) else null,
        canSend = state.canSend,
        onEventTimeClick = onEventTimeClick,
        onSend = onSend,
    )
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(240.dp)
                .verticalScroll(rememberScrollState()),
    ) {
        CompactField(
            stringResource(R.string.field_total_sleep_min),
            state.totalSleep,
            BodyField.TOTAL_SLEEP,
            onBodyField,
            KeyboardType.Text,
        )
        CompactField(stringResource(R.string.field_rem), state.rem, BodyField.REM, onBodyField, KeyboardType.Text)
        CompactField(stringResource(R.string.field_deep), state.deep, BodyField.DEEP, onBodyField, KeyboardType.Text)
        CompactField(stringResource(R.string.field_awake), state.awake, BodyField.AWAKE, onBodyField, KeyboardType.Text)
        CompactField(stringResource(R.string.field_heart_rate), state.heartRate, BodyField.HR, onBodyField)
        CompactField(stringResource(R.string.field_hypopnea), state.hypopnea, BodyField.HYPOPNEA, onBodyField)
        CompactField(stringResource(R.string.field_respiratory_rate), state.respiratoryRate, BodyField.RR, onBodyField)
        TextButton(onClick = onToggleSleepMore) {
            Text(
                if (state.sleepMore) {
                    stringResource(
                        R.string.composer_sleep_less,
                    )
                } else {
                    stringResource(R.string.composer_sleep_more)
                },
            )
        }
        if (state.sleepMore) {
            CompactField(stringResource(R.string.field_bedtime), state.bedtime, BodyField.BEDTIME, onBodyField, KeyboardType.Text)
            CompactField(stringResource(R.string.field_wake_time), state.wakeTime, BodyField.WAKE, onBodyField, KeyboardType.Text)
            CompactField(
                stringResource(R.string.field_time_in_bed),
                state.timeInBed,
                BodyField.TIME_IN_BED,
                onBodyField,
                KeyboardType.Text,
            )
            CompactField(stringResource(R.string.field_light_sleep), state.light, BodyField.LIGHT, onBodyField, KeyboardType.Text)
            CompactField(
                stringResource(R.string.field_sleep_efficiency),
                state.sleepEfficiency,
                BodyField.EFFICIENCY,
                onBodyField,
            )
            CompactField(stringResource(R.string.field_sleep_score), state.sleepScore, BodyField.SCORE, onBodyField)
            CompactField(stringResource(R.string.field_quality), state.quality, BodyField.QUALITY, onBodyField)
            CompactField(stringResource(R.string.field_awakenings), state.awakenings, BodyField.AWAKENINGS, onBodyField)
            CompactField(stringResource(R.string.field_notes), state.notes, BodyField.NOTES, onBodyField, KeyboardType.Text)
        }
    }
}

@Composable
private fun DateAndSendRow(
    date: String,
    updatingText: String?,
    canSend: Boolean,
    onEventTimeClick: () -> Unit,
    onSend: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        val eventDateCd = stringResource(R.string.composer_event_date_cd)
        AssistChip(
            onClick = onEventTimeClick,
            label = { Text(date.ifBlank { stringResource(R.string.composer_date_chip) }) },
            leadingIcon = { Icon(Icons.Default.Schedule, contentDescription = null) },
            modifier = Modifier.semantics { contentDescription = eventDateCd },
        )
        if (updatingText != null) {
            Text(
                updatingText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
        } else {
            Spacer(Modifier.weight(1f))
        }
        SendButton(enabled = canSend, onSend = onSend)
    }
}

@Composable
private fun SendButton(
    enabled: Boolean,
    onSend: () -> Unit,
) {
    val sendCd = stringResource(R.string.composer_send_cd)
    IconButton(
        onClick = onSend,
        enabled = enabled,
        modifier = Modifier.semantics { contentDescription = sendCd },
    ) {
        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
    }
}

@Composable
private fun CompactField(
    label: String,
    value: String,
    field: BodyField,
    onBodyField: (BodyField, String) -> Unit,
    keyboard: KeyboardType = KeyboardType.Decimal,
) {
    Spacer(Modifier.height(4.dp))
    OutlinedTextField(
        value = value,
        onValueChange = { onBodyField(field, it) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        modifier =
            Modifier
                .fillMaxWidth()
                .semantics { contentDescription = label },
    )
}
