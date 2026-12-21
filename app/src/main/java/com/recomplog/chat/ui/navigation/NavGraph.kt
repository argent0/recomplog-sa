package com.recomplog.chat.ui.navigation

import android.app.Application
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.recomplog.chat.R
import com.recomplog.chat.data.AppSettings
import com.recomplog.chat.data.DraftRepository
import com.recomplog.chat.data.FoundationHit
import com.recomplog.chat.data.OutboxFlusher
import com.recomplog.chat.data.ProductCatalogRepository
import com.recomplog.chat.data.ReportClient
import com.recomplog.chat.data.SessionRepository
import com.recomplog.chat.data.SettingsRepository
import com.recomplog.chat.standalone.EngineClient
import com.recomplog.chat.ui.help.HelpScreen
import com.recomplog.chat.ui.help.HelpState
import com.recomplog.chat.ui.help.LocalHelpState
import com.recomplog.chat.ui.reports.MeasurementsScreen
import com.recomplog.chat.ui.reports.MeasurementsViewModel
import com.recomplog.chat.ui.reports.MicroDailyReportScreen
import com.recomplog.chat.ui.reports.MicroDailyReportViewModel
import com.recomplog.chat.ui.reports.NutritionDailyReportScreen
import com.recomplog.chat.ui.reports.NutritionDailyReportViewModel
import com.recomplog.chat.ui.reports.NutritionDailySection
import com.recomplog.chat.ui.reports.ReportsHubScreen
import com.recomplog.chat.ui.reports.extendedMacroColumns
import com.recomplog.chat.ui.reports.macroColumns
import com.recomplog.chat.ui.sessions.RclViewScreen
import com.recomplog.chat.ui.sessions.SessionDetailScreen
import com.recomplog.chat.ui.sessions.SessionDetailViewModel
import com.recomplog.chat.ui.sessions.SessionInfoScreen
import com.recomplog.chat.ui.sessions.SessionInfoViewModel
import com.recomplog.chat.ui.sessions.SessionListScreen
import com.recomplog.chat.ui.sessions.SessionListViewModel
import com.recomplog.chat.ui.settings.SettingsScreen
import com.recomplog.chat.ui.settings.SettingsViewModel
import kotlinx.coroutines.launch

private object Routes {
    const val Sessions = "sessions"
    const val Reports = "reports"
    const val ReportsNutritionMacros = "reports/nutrition/macros"
    const val ReportsNutritionExtended = "reports/nutrition/extended"
    const val ReportsNutritionMicros = "reports/nutrition/micros"
    const val ReportsMeasurements = "reports/measurements"
    const val Export = "export"
    const val Help = "help"
    const val Settings = "settings"
    const val SessionDetail = "session/{sessionId}"
    const val SessionInfo = "session/{sessionId}/info"
    const val SessionRcl = "session/{sessionId}/rcl"

    fun sessionDetail(id: String) = "session/$id"

    fun sessionInfo(id: String) = "session/$id/info"

    fun sessionRcl(id: String) = "session/$id/rcl"
}

/** Top-level destinations reachable from the navigation drawer. */
private data class DrawerDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
)

@Composable
private fun drawerDestinations(): List<DrawerDestination> =
    buildList {
        add(DrawerDestination(Routes.Sessions, stringResource(R.string.drawer_sessions), Icons.Default.Forum))
        add(DrawerDestination(Routes.Reports, stringResource(R.string.drawer_reports), Icons.Default.Assessment))
        add(DrawerDestination(Routes.Export, stringResource(R.string.drawer_export), Icons.Default.FileDownload))
        add(DrawerDestination(Routes.Help, stringResource(R.string.drawer_help), Icons.AutoMirrored.Filled.HelpOutline))
        add(DrawerDestination(Routes.Settings, stringResource(R.string.drawer_settings), Icons.Default.Settings))
    }

@Composable
fun RecomplogNavHost(
    sessionRepository: SessionRepository,
    draftRepository: DraftRepository,
    settingsRepository: SettingsRepository,
    productCatalogRepository: ProductCatalogRepository,
    outboxFlusher: OutboxFlusher,
    reportClient: ReportClient,
    engineClient: EngineClient,
    foundationSearch: (suspend (String) -> List<FoundationHit>)? = null,
    /** Export destination, reached from the drawer between Reports and Settings. */
    exportScreen: @Composable (onBack: () -> Unit) -> Unit,
) {
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val application = LocalContext.current.applicationContext as Application
    val currentEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentEntry?.destination?.route

    // Global help-overlay default, provided once here so every screen can
    // seed its own local `?` toggle via LocalHelpState without threading
    // SettingsRepository through each screen's ViewModel factory.
    val settings by
        settingsRepository.settings.collectAsStateWithLifecycle(
            AppSettings(),
        )
    val helpState =
        HelpState(
            enabled = settings.helpEnabled,
            setEnabled = { enabled -> scope.launch { settingsRepository.setHelpEnabled(enabled) } },
        )

    fun openDrawer() {
        scope.launch { drawerState.open() }
    }

    fun navigateFromDrawer(route: String) {
        scope.launch { drawerState.close() }
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    CompositionLocalProvider(LocalHelpState provides helpState) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet {
                    Text(
                        "recomplog",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(16.dp),
                    )
                    HorizontalDivider()
                    drawerDestinations().forEach { dest ->
                        NavigationDrawerItem(
                            label = { Text(dest.label) },
                            icon = { Icon(dest.icon, contentDescription = null) },
                            selected = currentRoute == dest.route,
                            onClick = { navigateFromDrawer(dest.route) },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        )
                    }
                }
            },
        ) {
            NavHost(
                navController = navController,
                startDestination = Routes.Sessions,
            ) {
                composable(Routes.Sessions) {
                    val vm: SessionListViewModel =
                        viewModel(factory = SessionListViewModel.Factory(sessionRepository))
                    SessionListScreen(
                        viewModel = vm,
                        onOpenSession = { id ->
                            navController.navigate(Routes.sessionDetail(id))
                        },
                        onOpenDrawer = { openDrawer() },
                    )
                }
                composable(Routes.Reports) {
                    ReportsHubScreen(
                        onOpenDrawer = { openDrawer() },
                        onOpenMacros = { navController.navigate(Routes.ReportsNutritionMacros) },
                        onOpenExtended = { navController.navigate(Routes.ReportsNutritionExtended) },
                        onOpenMicros = { navController.navigate(Routes.ReportsNutritionMicros) },
                        onOpenMeasurements = { navController.navigate(Routes.ReportsMeasurements) },
                    )
                }
                composable(Routes.ReportsNutritionMacros) {
                    val vm: NutritionDailyReportViewModel =
                        viewModel(
                            factory =
                                NutritionDailyReportViewModel.Factory(
                                    application,
                                    NutritionDailySection.MACROS,
                                    settingsRepository,
                                    reportClient,
                                ),
                        )
                    NutritionDailyReportScreen(
                        title = stringResource(R.string.reports_entry_macros_label),
                        columns = macroColumns,
                        viewModel = vm,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(Routes.ReportsNutritionExtended) {
                    val vm: NutritionDailyReportViewModel =
                        viewModel(
                            factory =
                                NutritionDailyReportViewModel.Factory(
                                    application,
                                    NutritionDailySection.EXTENDED,
                                    settingsRepository,
                                    reportClient,
                                ),
                        )
                    NutritionDailyReportScreen(
                        title = stringResource(R.string.reports_entry_extended_label),
                        columns = extendedMacroColumns,
                        viewModel = vm,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(Routes.ReportsNutritionMicros) {
                    val vm: MicroDailyReportViewModel =
                        viewModel(
                            factory = MicroDailyReportViewModel.Factory(application, settingsRepository, reportClient),
                        )
                    MicroDailyReportScreen(
                        viewModel = vm,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(Routes.ReportsMeasurements) {
                    val vm: MeasurementsViewModel =
                        viewModel(
                            factory = MeasurementsViewModel.Factory(application, settingsRepository, reportClient),
                        )
                    MeasurementsScreen(
                        viewModel = vm,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(Routes.Export) {
                    exportScreen { navController.popBackStack() }
                }
                composable(Routes.Help) {
                    HelpScreen(
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(Routes.Settings) {
                    val vm: SettingsViewModel =
                        viewModel(
                            factory = SettingsViewModel.Factory(settingsRepository),
                        )
                    SettingsScreen(
                        viewModel = vm,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(
                    route = Routes.SessionDetail,
                    arguments =
                        listOf(
                            navArgument("sessionId") { type = NavType.StringType },
                        ),
                ) { entry ->
                    val sessionId = entry.arguments?.getString("sessionId").orEmpty()
                    val vm: SessionDetailViewModel =
                        viewModel(
                            factory =
                                SessionDetailViewModel.Factory(
                                    application,
                                    sessionId,
                                    sessionRepository,
                                    draftRepository,
                                    productCatalogRepository,
                                    settingsRepository,
                                    outboxFlusher,
                                ),
                        )
                    SessionDetailScreen(
                        viewModel = vm,
                        onBack = { navController.popBackStack() },
                        onOpenSession = { id ->
                            navController.navigate(Routes.sessionDetail(id))
                        },
                        onOpenInfo = {
                            navController.navigate(Routes.sessionInfo(sessionId))
                        },
                        foundationSearch = foundationSearch,
                    )
                }
                composable(
                    route = Routes.SessionInfo,
                    arguments = listOf(navArgument("sessionId") { type = NavType.StringType }),
                ) { entry ->
                    val sessionId = entry.arguments?.getString("sessionId").orEmpty()
                    val vm: SessionInfoViewModel =
                        viewModel(
                            factory =
                                SessionInfoViewModel.Factory(
                                    sessionId,
                                    sessionRepository,
                                    draftRepository,
                                    engineClient,
                                ),
                        )
                    SessionInfoScreen(
                        viewModel = vm,
                        onBack = { navController.popBackStack() },
                        onOpenRcl = { navController.navigate(Routes.sessionRcl(sessionId)) },
                    )
                }
                composable(
                    route = Routes.SessionRcl,
                    arguments = listOf(navArgument("sessionId") { type = NavType.StringType }),
                ) { entry ->
                    val sessionId = entry.arguments?.getString("sessionId").orEmpty()
                    val vm: SessionInfoViewModel =
                        viewModel(
                            factory =
                                SessionInfoViewModel.Factory(
                                    sessionId,
                                    sessionRepository,
                                    draftRepository,
                                    engineClient,
                                ),
                        )
                    RclViewScreen(
                        viewModel = vm,
                        onBack = { navController.popBackStack() },
                    )
                }
            }
        }
    }
}
