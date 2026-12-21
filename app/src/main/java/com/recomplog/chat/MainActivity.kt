package com.recomplog.chat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.recomplog.chat.data.FoundationFetch
import com.recomplog.chat.standalone.ImportStatus
import com.recomplog.chat.ui.export.ExportScreen
import com.recomplog.chat.ui.export.ExportViewModel
import com.recomplog.chat.ui.navigation.RecomplogNavHost
import com.recomplog.chat.ui.theme.RecomplogTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as RecomplogApp
        setContent {
            RecomplogTheme {
                val scope = rememberCoroutineScope()
                val importStatus by app.engineClient.importStatus.collectAsState()
                Column(Modifier.fillMaxSize()) {
                    ImportBanner(
                        status = importStatus,
                        onRetry = { scope.launch { app.engineClient.warmUp() } },
                    )
                    Box(Modifier.weight(1f)) {
                        RecomplogNavHost(
                            sessionRepository = app.sessionRepository,
                            draftRepository = app.draftRepository,
                            settingsRepository = app.settingsRepository,
                            productCatalogRepository = app.productCatalogRepository,
                            outboxFlusher = app.outboxFlusher,
                            reportClient = app.reportClient,
                            engineClient = app.engineClient,
                            foundationSearch = { query ->
                                when (val result = app.foundationClient.fetch(query)) {
                                    is FoundationFetch.Ok -> result.foods
                                    is FoundationFetch.Failed -> emptyList()
                                }
                            },
                            exportScreen = { onBack ->
                                val vm: ExportViewModel =
                                    viewModel(factory = ExportViewModel.Factory(app.exportClient))
                                ExportScreen(vm, onBack)
                            },
                        )
                    }
                }
            }
        }
    }
}

/**
 * First-run reference-catalog import banner.
 * Silent once the import has finished (or on a non-first launch, where
 * [ImportStatus] never leaves [ImportStatus.NotStarted]).
 */
@Composable
private fun ImportBanner(
    status: ImportStatus,
    onRetry: () -> Unit,
) {
    when (status) {
        is ImportStatus.Importing ->
            Surface(color = MaterialTheme.colorScheme.surfaceVariant) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(
                        stringResource(R.string.import_banner_setting_up),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    LinearProgressIndicator(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                    )
                }
            }
        is ImportStatus.Failed ->
            Surface(color = MaterialTheme.colorScheme.errorContainer) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(
                        stringResource(R.string.import_banner_failed, status.message),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    TextButton(onClick = onRetry) {
                        Text(stringResource(R.string.action_retry))
                    }
                }
            }
        ImportStatus.NotStarted, ImportStatus.Ready -> Unit
    }
}
