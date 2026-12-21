package com.recomplog.chat.ui.composer

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.recomplog.chat.R
import com.recomplog.chat.data.DraftMacros
import com.recomplog.chat.data.DraftProduct
import com.recomplog.chat.data.FoundationHit
import com.recomplog.chat.data.UnitAutofill
import com.recomplog.chat.ui.help.HelpPanel
import com.recomplog.chat.ui.help.HelpToggleAction
import com.recomplog.chat.ui.help.LocalHelpState
import kotlinx.coroutines.delay

private const val MANUAL_MODE = "manual"
private const val FDC_MODE = "fdc"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewProductSheet(
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSave: (DraftProduct) -> Unit,
    foundationSearch: (suspend (String) -> List<FoundationHit>)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val help = LocalHelpState.current
    var showHelp by remember(help.enabled) { mutableStateOf(help.enabled) }
    var mode by remember { mutableStateOf(MANUAL_MODE) }
    var name by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf("food") }
    var tags by remember { mutableStateOf("") }
    var refQty by remember { mutableStateOf("100") }
    var refUnit by remember { mutableStateOf(UnitAutofill.MASS) }
    var energy by remember { mutableStateOf("") }
    var protein by remember { mutableStateOf("") }
    var carbs by remember { mutableStateOf("") }
    var fat by remember { mutableStateOf("") }
    var fiber by remember { mutableStateOf("") }
    var sugars by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    var fdcQuery by remember { mutableStateOf("") }
    var fdcHits by remember { mutableStateOf<List<FoundationHit>>(emptyList()) }
    var fdcSelected by remember { mutableStateOf<FoundationHit?>(null) }

    LaunchedEffect(fdcQuery, mode) {
        if (mode != FDC_MODE || foundationSearch == null) return@LaunchedEffect
        val q = fdcQuery.trim()
        if (q.isEmpty()) {
            fdcHits = emptyList()
            return@LaunchedEffect
        }
        delay(250)
        fdcHits = runCatching { foundationSearch(q) }.getOrDefault(emptyList())
    }

    val nameRequired = stringResource(R.string.error_name_required)
    val pickFood = stringResource(R.string.error_pick_food)
    val refQuantityNumber = stringResource(R.string.error_ref_quantity_number)
    val macrosNumber = stringResource(R.string.error_macros_number)
    val sheetCd = stringResource(R.string.new_product_cd)
    val saveProductCd = stringResource(R.string.new_product_save_cd)
    val productNameCd = stringResource(R.string.new_product_name_cd)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = Modifier.semantics { contentDescription = sheetCd },
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.new_product_title), style = MaterialTheme.typography.titleLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    HelpToggleAction(visible = showHelp, onToggle = { showHelp = !showHelp })
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
                    TextButton(
                        onClick = {
                            if (name.isBlank()) {
                                localError = nameRequired
                                return@TextButton
                            }
                            if (mode == FDC_MODE) {
                                val selected = fdcSelected
                                if (selected == null) {
                                    localError = pickFood
                                    return@TextButton
                                }
                                localError = null
                                onSave(
                                    DraftProduct(
                                        name = name.trim(),
                                        kind = kind.trim().ifEmpty { null },
                                        tags =
                                            tags
                                                .split(',')
                                                .map { it.trim() }
                                                .filter { it.isNotEmpty() },
                                        fromFoundation = selected.fdcId.toString(),
                                    ),
                                )
                                return@TextButton
                            }
                            val parsedRefQty =
                                refQty.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
                            if (refQty.isNotBlank() && parsedRefQty == null) {
                                localError = refQuantityNumber
                                return@TextButton
                            }

                            fun optDouble(s: String): Double? {
                                val t = s.trim()
                                if (t.isEmpty()) return null
                                return t.toDoubleOrNull() ?: throw NumberFormatException(t)
                            }
                            val macros =
                                try {
                                    DraftMacros(
                                        energyKcal = optDouble(energy),
                                        proteinG = optDouble(protein),
                                        carbohydratesG = optDouble(carbs),
                                        fatG = optDouble(fat),
                                        fiberG = optDouble(fiber),
                                        sugarsG = optDouble(sugars),
                                    )
                                } catch (_: NumberFormatException) {
                                    localError = macrosNumber
                                    return@TextButton
                                }
                            localError = null
                            onSave(
                                DraftProduct(
                                    name = name.trim(),
                                    kind = kind.trim().ifEmpty { null },
                                    tags =
                                        tags
                                            .split(',')
                                            .map { it.trim() }
                                            .filter { it.isNotEmpty() },
                                    referenceQuantity = parsedRefQty,
                                    referenceUnit = refUnit,
                                    macros = macros,
                                ),
                            )
                        },
                        modifier = Modifier.semantics { contentDescription = saveProductCd },
                    ) {
                        Text(stringResource(R.string.action_save))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            if (foundationSearch != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = mode == MANUAL_MODE,
                        onClick = { mode = MANUAL_MODE },
                        label = { Text(stringResource(R.string.new_product_manual)) },
                    )
                    val fromFdcLabel = stringResource(R.string.new_product_from_fdc)
                    FilterChip(
                        selected = mode == FDC_MODE,
                        onClick = { mode = FDC_MODE },
                        label = { Text(fromFdcLabel) },
                        modifier = Modifier.semantics { contentDescription = fromFdcLabel },
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
            val newProductHelpText =
                if (mode == FDC_MODE) {
                    stringResource(R.string.help_text_new_product_fdc)
                } else {
                    stringResource(R.string.help_text_new_product_manual)
                }
            HelpPanel(
                visible = showHelp,
                text = newProductHelpText,
                onDismiss = { showHelp = false },
                modifier = Modifier.padding(bottom = 8.dp),
            )
            if (mode == FDC_MODE) {
                val fdcSearchCd = stringResource(R.string.new_product_search_fdc_cd)
                OutlinedTextField(
                    value = fdcQuery,
                    onValueChange = {
                        fdcQuery = it
                        fdcSelected = null
                    },
                    label = { Text(stringResource(R.string.new_product_search_fdc_label)) },
                    placeholder = { Text(stringResource(R.string.new_product_search_fdc_hint)) },
                    singleLine = true,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .semantics { contentDescription = fdcSearchCd },
                )
                if (fdcHits.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        for (hit in fdcHits) {
                            val fdcChipCd = stringResource(R.string.new_product_fdc_chip_cd, hit.description)
                            FilterChip(
                                selected = fdcSelected?.fdcId == hit.fdcId,
                                onClick = {
                                    fdcSelected = hit
                                    name = hit.description
                                },
                                label = { Text(hit.description) },
                                modifier =
                                    Modifier.semantics {
                                        contentDescription = fdcChipCd
                                    },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.field_name)) },
                singleLine = true,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = productNameCd },
            )
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.new_product_kind_label), style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Chip label is translated for display; `k` (the stored/emitted
                // RCL `kind` value) stays the literal "food"/"supplement" the
                // Rust core's ProductKind enum parses (src/product_kind.rs).
                for (k in listOf("food", "supplement")) {
                    val chipLabel =
                        if (k ==
                            "food"
                        ) {
                            stringResource(R.string.product_kind_food)
                        } else {
                            stringResource(R.string.product_kind_supplement)
                        }
                    FilterChip(
                        selected = kind == k,
                        onClick = { kind = k },
                        label = { Text(chipLabel) },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = tags,
                onValueChange = { tags = it },
                label = { Text(stringResource(R.string.field_tags)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (mode != FDC_MODE) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = refQty,
                    onValueChange = { refQty = it },
                    label = { Text(stringResource(R.string.field_ref_quantity)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.field_ref_unit), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (u in UnitAutofill.UNKNOWN_UNITS) {
                        FilterChip(
                            selected = refUnit == u,
                            onClick = { refUnit = u },
                            label = { Text(u) },
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.field_classic_macros), style = MaterialTheme.typography.labelLarge)
                MacroField(stringResource(R.string.field_energy_kcal), energy) { energy = it }
                MacroField(stringResource(R.string.field_protein_g), protein) { protein = it }
                MacroField(stringResource(R.string.field_carbohydrates_g), carbs) { carbs = it }
                MacroField(stringResource(R.string.field_fat_g), fat) { fat = it }
                MacroField(stringResource(R.string.field_fiber_g), fiber) { fiber = it }
                MacroField(stringResource(R.string.field_sugars_g), sugars) { sugars = it }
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
    }
}

@Composable
private fun MacroField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
) {
    Spacer(Modifier.height(6.dp))
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
    )
}
