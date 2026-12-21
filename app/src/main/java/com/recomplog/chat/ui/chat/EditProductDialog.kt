package com.recomplog.chat.ui.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.unit.dp
import com.recomplog.chat.R
import com.recomplog.chat.data.DraftMacros
import com.recomplog.chat.data.DraftProduct

@Composable
fun EditProductDialog(
    product: DraftProduct,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSave: (DraftProduct) -> Unit,
    onDelete: () -> Unit,
) {
    var name by remember(product.localId) { mutableStateOf(product.name) }
    var kind by remember(product.localId) { mutableStateOf(product.kind.orEmpty()) }
    var tags by remember(product.localId) {
        mutableStateOf(product.tags.joinToString(", "))
    }
    var refQty by remember(product.localId) {
        mutableStateOf(product.referenceQuantity?.toString().orEmpty())
    }
    var refUnit by remember(product.localId) {
        mutableStateOf(product.referenceUnit.orEmpty())
    }
    var energy by remember(product.localId) {
        mutableStateOf(
            product.macros.energyKcal
                ?.toString()
                .orEmpty(),
        )
    }
    var protein by remember(product.localId) {
        mutableStateOf(
            product.macros.proteinG
                ?.toString()
                .orEmpty(),
        )
    }
    var carbs by remember(product.localId) {
        mutableStateOf(
            product.macros.carbohydratesG
                ?.toString()
                .orEmpty(),
        )
    }
    var fat by remember(product.localId) {
        mutableStateOf(
            product.macros.fatG
                ?.toString()
                .orEmpty(),
        )
    }
    var fiber by remember(product.localId) {
        mutableStateOf(
            product.macros.fiberG
                ?.toString()
                .orEmpty(),
        )
    }
    var sugars by remember(product.localId) {
        mutableStateOf(
            product.macros.sugarsG
                ?.toString()
                .orEmpty(),
        )
    }
    var localError by remember { mutableStateOf<String?>(null) }
    val nameRequired = stringResource(R.string.error_name_required)
    val refQuantityNumber = stringResource(R.string.error_ref_quantity_number)
    val macrosNumber = stringResource(R.string.error_macros_number)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_edit_product_title)) },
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
                    value = kind,
                    onValueChange = { kind = it },
                    label = { Text(stringResource(R.string.field_kind_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = tags,
                    onValueChange = { tags = it },
                    label = { Text(stringResource(R.string.field_tags)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = refQty,
                    onValueChange = { refQty = it },
                    label = { Text(stringResource(R.string.field_ref_quantity)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = refUnit,
                    onValueChange = { refUnit = it },
                    label = { Text(stringResource(R.string.field_ref_unit)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.field_classic_macros), style = MaterialTheme.typography.labelLarge)
                MacroField(stringResource(R.string.field_energy_kcal), energy) { energy = it }
                MacroField(stringResource(R.string.field_protein_g), protein) { protein = it }
                MacroField(stringResource(R.string.field_carbohydrates_g), carbs) { carbs = it }
                MacroField(stringResource(R.string.field_fat_g), fat) { fat = it }
                MacroField(stringResource(R.string.field_fiber_g), fiber) { fiber = it }
                MacroField(stringResource(R.string.field_sugars_g), sugars) { sugars = it }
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
                    if (name.isBlank()) {
                        localError = nameRequired
                        return@TextButton
                    }
                    val parsedRefQty = refQty.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
                    if (refQty.isNotBlank() && parsedRefQty == null) {
                        localError = refQuantityNumber
                        return@TextButton
                    }

                    fun optDouble(s: String): Double? {
                        val t = s.trim()
                        if (t.isEmpty()) return null
                        return t.toDoubleOrNull()
                            ?: throw NumberFormatException(t)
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
                        product.copy(
                            name = name.trim(),
                            kind = kind.trim().ifEmpty { null },
                            tags =
                                tags
                                    .split(',')
                                    .map { it.trim() }
                                    .filter { it.isNotEmpty() },
                            referenceQuantity = parsedRefQty,
                            referenceUnit = refUnit.trim().ifEmpty { null },
                            macros = macros,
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
        modifier = Modifier.fillMaxWidth(),
    )
}
