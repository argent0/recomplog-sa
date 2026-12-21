package com.recomplog.chat.ui.sessions

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.recomplog.chat.R
import com.recomplog.chat.data.DraftConsumption
import com.recomplog.chat.data.DraftProduct
import com.recomplog.chat.data.DraftScale
import com.recomplog.chat.data.DraftSleep
import com.recomplog.chat.data.FoundationHit
import com.recomplog.chat.data.SessionInfoFormat
import com.recomplog.chat.ui.chat.ChatThread
import com.recomplog.chat.ui.chat.EditConsumptionDialog
import com.recomplog.chat.ui.chat.EditProductDialog
import com.recomplog.chat.ui.chat.EditScaleDialog
import com.recomplog.chat.ui.chat.EditSleepDialog
import com.recomplog.chat.ui.composer.ComposerBar
import com.recomplog.chat.ui.composer.EventTimePickerStep
import com.recomplog.chat.ui.composer.EventTimePickers
import com.recomplog.chat.ui.composer.NewProductSheet
import com.recomplog.chat.ui.help.HelpPanel
import com.recomplog.chat.ui.help.HelpToggleAction
import com.recomplog.chat.ui.help.LocalHelpState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionDetailScreen(
    viewModel: SessionDetailViewModel,
    onBack: () -> Unit,
    onOpenSession: (String) -> Unit = {},
    onOpenInfo: () -> Unit = {},
    foundationSearch: (suspend (String) -> List<FoundationHit>)? = null,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var editingConsumption by remember { mutableStateOf<DraftConsumption?>(null) }
    var editingProduct by remember { mutableStateOf<DraftProduct?>(null) }
    var editingScale by remember { mutableStateOf<DraftScale?>(null) }
    var editingSleep by remember { mutableStateOf<DraftSleep?>(null) }
    var showMenu by remember { mutableStateOf(false) }
    var showNewProduct by remember { mutableStateOf(false) }
    var showComposer by remember { mutableStateOf(false) }
    var timePickerStep by remember { mutableStateOf(EventTimePickerStep.Hidden) }
    var pendingDate by remember { mutableStateOf<String?>(null) }
    val help = LocalHelpState.current
    var showHelp by remember(help.enabled) { mutableStateOf(help.enabled) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val baseTitle = state.session?.title ?: stringResource(R.string.session_detail_default_title)
                    val title =
                        when {
                            state.frozen -> stringResource(R.string.session_title_frozen, baseTitle)
                            state.outboxDirty -> stringResource(R.string.session_title_not_synced, baseTitle)
                            else -> baseTitle
                        }
                    Text(title)
                },
                navigationIcon = {
                    val backCd = stringResource(R.string.cd_back)
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = backCd,
                        )
                    }
                },
                actions = {
                    if (!state.frozen) {
                        for (mode in ComposerMode.entries) {
                            val modeLabel = mode.label()
                            val modeCd = stringResource(R.string.session_mode_cd, modeLabel)
                            IconButton(
                                onClick = {
                                    viewModel.onModeChange(mode)
                                    showComposer = true
                                },
                                modifier =
                                    Modifier.semantics { contentDescription = modeCd },
                            ) {
                                Icon(mode.icon, contentDescription = modeLabel)
                            }
                        }
                    }
                    HelpToggleAction(visible = showHelp, onToggle = { showHelp = !showHelp })
                    val sessionMenuCd = stringResource(R.string.session_menu_cd)
                    IconButton(onClick = { showMenu = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = sessionMenuCd)
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.session_info_menu_item)) },
                            onClick = {
                                showMenu = false
                                onOpenInfo()
                            },
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding),
        ) {
            val helpText = stringResource(R.string.help_text_session_detail)
            HelpPanel(
                visible = showHelp,
                text = helpText,
                onDismiss = { showHelp = false },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            val until = state.mutableUntil
            if (!until.isNullOrBlank() && !state.frozen) {
                Text(
                    stringResource(R.string.session_mutable_until, until),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            if (state.frozen) {
                val frozenText =
                    state.mutableUntil?.let { stringResource(R.string.session_frozen_with_mutable, it) }
                        ?: stringResource(R.string.session_frozen_label)
                Text(
                    frozenText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
                if (state.hasUncommitted) {
                    Button(
                        onClick = { viewModel.continueInNewSession(onOpenSession) },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                    ) {
                        Text(stringResource(R.string.session_continue_new))
                    }
                }
            }
            if (!state.outboxError.isNullOrBlank()) {
                Text(
                    state.outboxError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
                TextButton(onClick = viewModel::retryFlush) {
                    Text(stringResource(R.string.session_retry_flush))
                }
            }
            val emptySubtitleTemplate = stringResource(R.string.session_empty_subtitle)
            ChatThread(
                items = state.threadItems,
                emptySubtitle =
                    state.session?.let {
                        emptySubtitleTemplate.format(it.tz, SessionInfoFormat.hostLabel(it.hostState))
                    },
                onLongPressConsumption = {
                    if (!state.frozen) {
                        viewModel.clearEditError()
                        editingConsumption = it
                    }
                },
                onLongPressProduct = {
                    if (!state.frozen) {
                        viewModel.clearEditError()
                        editingProduct = it
                    }
                },
                onLongPressScale = {
                    if (!state.frozen) {
                        viewModel.clearEditError()
                        editingScale = it
                    }
                },
                onLongPressSleep = {
                    if (!state.frozen) {
                        viewModel.clearEditError()
                        editingSleep = it
                    }
                },
                modifier = Modifier.weight(1f),
            )
        }
    }

    if (showComposer && !state.frozen) {
        val composerSheetCd = stringResource(R.string.composer_sheet_cd)
        ModalBottomSheet(
            onDismissRequest = { showComposer = false },
            sheetState = rememberModalBottomSheetState(),
            modifier = Modifier.semantics { contentDescription = composerSheetCd },
        ) {
            val composerHelpText =
                when (state.composer.mode) {
                    ComposerMode.MEAL -> stringResource(R.string.help_text_composer_meal)
                    ComposerMode.SCALE -> stringResource(R.string.help_text_composer_scale)
                    ComposerMode.SLEEP -> stringResource(R.string.help_text_composer_sleep)
                }
            HelpPanel(
                visible = showHelp,
                text = composerHelpText,
                onDismiss = { showHelp = false },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            ComposerBar(
                state = state.composer,
                onQueryChange = viewModel::onQueryChange,
                onSelectProduct = viewModel::onSelectProduct,
                onQuantityChange = viewModel::onQuantityChange,
                onUnknownUnitChange = viewModel::onUnknownUnitChange,
                onEventTimeClick = {
                    timePickerStep =
                        if (state.composer.mode == ComposerMode.MEAL) {
                            EventTimePickerStep.Date
                        } else {
                            EventTimePickerStep.DateOnly
                        }
                },
                onAllowMidnightChange = viewModel::onAllowMidnightChange,
                onNewProduct = { showNewProduct = true },
                onBodyField = viewModel::onBodyField,
                onToggleSleepMore = viewModel::onToggleSleepMore,
                onSend = viewModel::send,
            )
        }
    }

    EventTimePickers(
        step = timePickerStep,
        date = state.composer.date,
        time = state.composer.time,
        onDismiss = {
            timePickerStep = EventTimePickerStep.Hidden
            pendingDate = null
        },
        onDatePicked = { picked ->
            if (timePickerStep == EventTimePickerStep.DateOnly) {
                viewModel.onEventTimeChange(picked, state.composer.time)
                timePickerStep = EventTimePickerStep.Hidden
                pendingDate = null
            } else {
                pendingDate = picked
                timePickerStep = EventTimePickerStep.Time
            }
        },
        onTimePicked = { pickedTime ->
            val date = pendingDate ?: state.composer.date
            viewModel.onEventTimeChange(date, pickedTime)
            timePickerStep = EventTimePickerStep.Hidden
            pendingDate = null
        },
    )

    if (showNewProduct) {
        NewProductSheet(
            errorMessage = state.composer.sendError,
            onDismiss = { showNewProduct = false },
            onSave = { product ->
                viewModel.addProduct(product) { showNewProduct = false }
            },
            foundationSearch = foundationSearch,
        )
    }

    editingConsumption?.let { item ->
        EditConsumptionDialog(
            item = item,
            errorMessage = state.editError,
            onDismiss = {
                editingConsumption = null
                viewModel.clearEditError()
            },
            onSave = { updated ->
                viewModel.updateConsumption(updated) {
                    editingConsumption = null
                }
            },
            onDelete = {
                viewModel.deleteConsumption(item.localId) {
                    editingConsumption = null
                }
            },
        )
    }

    editingScale?.let { sample ->
        EditScaleDialog(
            sample = sample,
            errorMessage = state.editError,
            onDismiss = {
                editingScale = null
                viewModel.clearEditError()
            },
            onSave = { updated ->
                viewModel.updateScale(updated) { editingScale = null }
            },
            onDelete = {
                viewModel.deleteScale(sample.localId) { editingScale = null }
            },
        )
    }

    editingSleep?.let { sample ->
        EditSleepDialog(
            sample = sample,
            errorMessage = state.editError,
            onDismiss = {
                editingSleep = null
                viewModel.clearEditError()
            },
            onSave = { updated ->
                viewModel.updateSleep(updated) { editingSleep = null }
            },
            onDelete = {
                viewModel.deleteSleep(sample.localId) { editingSleep = null }
            },
        )
    }

    editingProduct?.let { product ->
        EditProductDialog(
            product = product,
            errorMessage = state.editError,
            onDismiss = {
                editingProduct = null
                viewModel.clearEditError()
            },
            onSave = { updated ->
                viewModel.updateProduct(updated) {
                    editingProduct = null
                }
            },
            onDelete = {
                viewModel.deleteProduct(product.localId) {
                    editingProduct = null
                }
            },
        )
    }
}
