package com.harissabtulibur.optimust

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.harissabtulibur.optimust.ui.OptimustRoute
import com.harissabtulibur.optimust.ui.OptimustTheme
import com.harissabtulibur.optimust.ui.OptimustViewModel
import com.harissabtulibur.optimust.ui.screens.AboutOptimustScreen
import com.harissabtulibur.optimust.ui.screens.AppAnalyzerScreen
import com.harissabtulibur.optimust.ui.screens.ChromeManagerScreen
import com.harissabtulibur.optimust.ui.screens.DashboardScreen
import com.harissabtulibur.optimust.ui.screens.ForceCloseManagerScreen
import com.harissabtulibur.optimust.ui.screens.HistoryScreen
import com.harissabtulibur.optimust.ui.screens.MemoryMapScreen
import com.harissabtulibur.optimust.ui.screens.NotificationCenterScreen
import com.harissabtulibur.optimust.ui.screens.RamMonitorScreen
import com.harissabtulibur.optimust.ui.screens.SdCardCheckerScreen
import com.harissabtulibur.optimust.ui.screens.SettingsScreen
import com.harissabtulibur.optimust.ui.screens.SmartProtectionScreen
import com.harissabtulibur.optimust.ui.screens.StorageBenchmarkScreen
import com.harissabtulibur.optimust.ui.screens.StorageCenterScreen
import com.harissabtulibur.optimust.ui.screens.StorageCleanerScreen
import com.harissabtulibur.optimust.ui.screens.SystemInformationScreen
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: OptimustViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            OptimustTheme(themeMode = settings.themeMode) {
                OptimustRootShell(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OptimustRootShell(viewModel: OptimustViewModel) {
    var currentRoute by rememberSaveable { mutableStateOf(OptimustRoute.DASHBOARD) }
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val shizukuStatus by viewModel.shizukuStatus.collectAsStateWithLifecycle()
    val ram by viewModel.ramTelemetry.collectAsStateWithLifecycle()
    val cpu by viewModel.cpuSample.collectAsStateWithLifecycle()
    val chartSamples by viewModel.liveChartSamples.collectAsStateWithLifecycle()
    val memoryMap by viewModel.memoryMap.collectAsStateWithLifecycle()
    val systemInfo by viewModel.systemInfo.collectAsStateWithLifecycle()
    val volumes by viewModel.volumes.collectAsStateWithLifecycle()
    val diagnostics by viewModel.diagnostics.collectAsStateWithLifecycle()
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    val appsLoading by viewModel.appsLoading.collectAsStateWithLifecycle()
    val activeLimitEval by viewModel.activeLimitEvaluation.collectAsStateWithLifecycle()
    val activeLimitDismissed by viewModel.activeLimitDismissed.collectAsStateWithLifecycle()
    val chromeInspection by viewModel.chromeInspection.collectAsStateWithLifecycle()
    val forceStopFeedback by viewModel.forceStopFeedback.collectAsStateWithLifecycle()
    val sdMetadataResult by viewModel.sdMetadataResult.collectAsStateWithLifecycle()
    val sdSafUri by viewModel.sdSafUri.collectAsStateWithLifecycle()
    val sdProgress by viewModel.sdReadWriteProgress.collectAsStateWithLifecycle()
    val sdResult by viewModel.sdReadWriteResult.collectAsStateWithLifecycle()
    val sdActionMsg by viewModel.sdActionMessage.collectAsStateWithLifecycle()
    val benchRunning by viewModel.benchmarkRunning.collectAsStateWithLifecycle()
    val benchResult by viewModel.benchmarkResult.collectAsStateWithLifecycle()
    val benchError by viewModel.benchmarkError.collectAsStateWithLifecycle()
    val cleanerScanning by viewModel.cleanerScanning.collectAsStateWithLifecycle()
    val cleanerResult by viewModel.cleanerResult.collectAsStateWithLifecycle()
    val cleanerMsg by viewModel.cleanerMessage.collectAsStateWithLifecycle()

    val ramHistory by viewModel.ramHistory.collectAsStateWithLifecycle()
    val chromeAlerts by viewModel.chromeAlerts.collectAsStateWithLifecycle()
    val forceStopLogs by viewModel.forceStopLogs.collectAsStateWithLifecycle()
    val modeLogs by viewModel.modeLogs.collectAsStateWithLifecycle()
    val sdHistory by viewModel.sdCheckHistory.collectAsStateWithLifecycle()
    val benchHistory by viewModel.benchmarkHistory.collectAsStateWithLifecycle()
    val diagHistory by viewModel.diagnosticHistory.collectAsStateWithLifecycle()
    val errorLogs by viewModel.errorLogs.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()

    // Lifecycle-aware polling: ONLY poll when Dashboard or RAM Monitor is visible AND Activity is RESUMED
    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by rememberSaveable { mutableStateOf(true) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) isResumed = true
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) isResumed = false
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(currentRoute, isResumed) {
        val shouldPoll = isResumed &&
            (currentRoute == OptimustRoute.DASHBOARD || currentRoute == OptimustRoute.RAM_MONITOR)
        viewModel.setMonitoringActive(shouldPoll)
    }

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type == KeyEventType.KeyDown && keyEvent.isCtrlPressed) {
                    val idx = when (keyEvent.key) {
                        Key.One -> 0
                        Key.Two -> 1
                        Key.Three -> 2
                        Key.Four -> 3
                        Key.Five -> 4
                        Key.Six -> 5
                        Key.Seven -> 6
                        Key.Eight -> 7
                        Key.Nine -> 8
                        else -> null
                    }
                    if (idx != null && idx < OptimustRoute.entries.size) {
                        currentRoute = OptimustRoute.entries[idx]
                        return@onPreviewKeyEvent true
                    }
                }
                false
            }
    ) {
        val isTabletExpanded = maxWidth >= 840.dp

        val drawerContent: @Composable () -> Unit = {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 12.dp, horizontal = 8.dp)
            ) {
                Text(
                    text = "OPTIMUST",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
                Text(
                    text = "v${BuildConfig.VERSION_NAME} · ${BuildConfig.DEVELOPER_NAME}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                OptimustRoute.entries.forEach { route ->
                    NavigationDrawerItem(
                        selected = currentRoute == route,
                        onClick = {
                            currentRoute = route
                            if (!isTabletExpanded) {
                                scope.launch { drawerState.close() }
                            }
                        },
                        icon = { Icon(route.icon, contentDescription = route.title) },
                        label = { Text(route.title, maxLines = 1) },
                        modifier = Modifier.padding(vertical = 1.dp)
                    )
                }
            }
        }

        val pageBody: @Composable () -> Unit = {
            Scaffold(
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        navigationIcon = {
                            if (!isTabletExpanded) {
                                IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                    Icon(Icons.Outlined.Menu, contentDescription = "Menu Navigasi")
                                }
                            }
                        },
                        title = {
                            Row {
                                Text(currentRoute.title, style = MaterialTheme.typography.titleLarge)
                                Spacer(modifier = Modifier.width(12.dp))
                            }
                        }
                    )
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    when (currentRoute) {
                        OptimustRoute.DASHBOARD -> DashboardScreen(
                            ram = ram,
                            cpu = cpu,
                            systemInfo = systemInfo,
                            volumes = volumes,
                            apps = apps,
                            chartSamples = chartSamples,
                            shizukuStatus = shizukuStatus,
                            settings = settings,
                            activeLimitEval = activeLimitEval,
                            activeLimitDismissed = activeLimitDismissed,
                            onSelectMode = viewModel::setOptimizationMode,
                            onRequestShizuku = viewModel::requestShizukuPermission,
                            onRefreshShizuku = viewModel::refreshShizuku,
                            onOpenForceClose = { currentRoute = OptimustRoute.FORCE_CLOSE },
                            onKeepAllAppsRunning = viewModel::dismissActiveLimitBannerKeepRunning
                        )
                        OptimustRoute.RAM_MONITOR -> RamMonitorScreen(
                            ram = ram,
                            chartSamples = chartSamples,
                            ramHistory = ramHistory
                        )
                        OptimustRoute.MEMORY_MAP -> MemoryMapScreen(
                            ram = ram,
                            segments = memoryMap
                        )
                        OptimustRoute.APP_ANALYZER -> AppAnalyzerScreen(
                            apps = apps,
                            isLoading = appsLoading,
                            hasUsageAccess = viewModel.hasUsageAccess(),
                            settings = settings,
                            activeLimitEval = activeLimitEval,
                            activeLimitDismissed = activeLimitDismissed,
                            onRequestUsageAccess = viewModel::openUsageAccessSettings,
                            onRefreshApps = viewModel::refreshApps,
                            onChangeActiveLimit = { opt ->
                                viewModel.updateSettings { it.copy(activeAppLimit = opt) }
                                viewModel.refreshApps(false)
                            },
                            onOpenForceClose = { currentRoute = OptimustRoute.FORCE_CLOSE },
                            onKeepAllAppsRunning = viewModel::dismissActiveLimitBannerKeepRunning
                        )
                        OptimustRoute.FORCE_CLOSE -> ForceCloseManagerScreen(
                            apps = apps,
                            shizukuStatus = shizukuStatus,
                            feedback = forceStopFeedback,
                            onForceStop = viewModel::forceStopSelectedApps,
                            onDismissFeedback = viewModel::clearForceStopFeedback,
                            onRequestShizuku = viewModel::requestShizukuPermission
                        )
                        OptimustRoute.CHROME_MANAGER -> ChromeManagerScreen(
                            inspection = chromeInspection,
                            alerts = chromeAlerts,
                            thresholdMb = settings.chromeThresholdMb,
                            shizukuStatus = shizukuStatus,
                            onThresholdChange = { mb -> viewModel.updateSettings { it.copy(chromeThresholdMb = mb) } },
                            onInspect = viewModel::inspectChrome,
                            onOpenChromeSettings = viewModel::openChromeAppInfo,
                            onForceStopChrome = viewModel::forceStopChromeManually
                        )
                        OptimustRoute.SMART_PROTECTION -> SmartProtectionScreen(
                            apps = apps,
                            onToggleManualProtect = viewModel::toggleManualProtection
                        )
                        OptimustRoute.SYSTEM_INFO -> SystemInformationScreen(
                            info = systemInfo,
                            reportTextProvider = viewModel::buildSystemReportText,
                            onWritePdf = viewModel::exportSystemReportPdf,
                            onRefresh = viewModel::refreshSystemInfo
                        )
                        OptimustRoute.STORAGE_CENTER -> StorageCenterScreen(
                            volumes = volumes,
                            diagnostics = diagnostics,
                            onRefresh = viewModel::refreshStorageVolumes
                        )
                        OptimustRoute.SD_CHECKER -> SdCardCheckerScreen(
                            volumes = volumes,
                            metadataResult = sdMetadataResult,
                            safUri = sdSafUri,
                            progress = sdProgress,
                            rwResult = sdResult,
                            actionMessage = sdActionMsg,
                            onSetSafUri = viewModel::setSdSafUri,
                            onRunOptionA = viewModel::runSdOptionAMetadataCheck,
                            onRunOptionB = viewModel::runSdOptionBReadWriteTest,
                            onPause = viewModel::pauseSdTest,
                            onResume = viewModel::resumeSdTest,
                            onCancel = viewModel::cancelSdTest,
                            onApproveCleanup = viewModel::cleanupSdTestFilesApproved
                        )
                        OptimustRoute.STORAGE_BENCHMARK -> StorageBenchmarkScreen(
                            volumes = volumes,
                            isRunning = benchRunning,
                            latestResult = benchResult,
                            errorMessage = benchError,
                            sampleMb = settings.benchmarkSampleMb,
                            onRunInternal = viewModel::runInternalBenchmark,
                            onRunSaf = viewModel::runSafBenchmark
                        )
                        OptimustRoute.STORAGE_CLEANER -> StorageCleanerScreen(
                            isScanning = cleanerScanning,
                            scanResult = cleanerResult,
                            message = cleanerMsg,
                            onScanDirectory = viewModel::scanCleanerDirectory,
                            onDeleteApproved = viewModel::deleteApprovedCleanerFiles
                        )
                        OptimustRoute.HISTORY -> HistoryScreen(
                            ramHistory = ramHistory,
                            chromeAlerts = chromeAlerts,
                            forceStopLogs = forceStopLogs,
                            modeLogs = modeLogs,
                            sdHistory = sdHistory,
                            benchmarkHistory = benchHistory,
                            diagnostics = diagHistory,
                            errorLogs = errorLogs,
                            retentionDays = settings.retentionDays,
                            onClearAll = viewModel::clearAllHistory
                        )
                        OptimustRoute.NOTIFICATIONS -> NotificationCenterScreen(
                            notifications = notifications,
                            onMarkRead = viewModel::markNotificationRead,
                            onMarkAllRead = viewModel::markAllNotificationsRead,
                            onClearAll = viewModel::clearNotifications
                        )
                        OptimustRoute.SETTINGS -> SettingsScreen(
                            settings = settings,
                            onUpdateSettings = viewModel::updateSettings,
                            onOpenSmartProtection = { currentRoute = OptimustRoute.SMART_PROTECTION }
                        )
                        OptimustRoute.ABOUT -> AboutOptimustScreen(
                            systemInfo = systemInfo,
                            ram = ram,
                            shizukuStatus = shizukuStatus
                        )
                    }
                }
            }
        }

        if (isTabletExpanded) {
            PermanentNavigationDrawer(
                drawerContent = {
                    PermanentDrawerSheet(
                        modifier = Modifier.width(268.dp),
                        drawerContainerColor = MaterialTheme.colorScheme.surface
                    ) {
                        drawerContent()
                    }
                },
                content = pageBody
            )
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        modifier = Modifier.width(280.dp),
                        drawerContainerColor = MaterialTheme.colorScheme.surface
                    ) {
                        drawerContent()
                    }
                },
                content = pageBody
            )
        }
    }
}
