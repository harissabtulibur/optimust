package com.harissabtulibur.optimust.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.harissabtulibur.optimust.OptimustApp
import com.harissabtulibur.optimust.data.local.BenchmarkResultEntity
import com.harissabtulibur.optimust.data.local.ChromeAlertEntity
import com.harissabtulibur.optimust.data.local.ErrorLogEntity
import com.harissabtulibur.optimust.data.local.ForceStopLogEntity
import com.harissabtulibur.optimust.data.local.NotificationItemEntity
import com.harissabtulibur.optimust.data.local.OptimizationModeLogEntity
import com.harissabtulibur.optimust.data.local.ProtectedAppEntity
import com.harissabtulibur.optimust.data.local.RamSnapshotEntity
import com.harissabtulibur.optimust.data.local.SdCheckResultEntity
import com.harissabtulibur.optimust.data.local.StorageDiagnosticEntity
import com.harissabtulibur.optimust.data.prefs.ActiveAppLimitOption
import com.harissabtulibur.optimust.data.prefs.AppLanguage
import com.harissabtulibur.optimust.data.prefs.AppThemeMode
import com.harissabtulibur.optimust.data.prefs.OptimizationMode
import com.harissabtulibur.optimust.data.prefs.OptimustSettings
import com.harissabtulibur.optimust.shizuku.ShizukuStatus
import com.harissabtulibur.optimust.system.ActiveLimitEvaluation
import com.harissabtulibur.optimust.system.AnalyzedAppInfo
import com.harissabtulibur.optimust.system.AppProcessStatus
import com.harissabtulibur.optimust.system.BenchmarkOutput
import com.harissabtulibur.optimust.system.ChromeInspection
import com.harissabtulibur.optimust.system.CleanableFileItem
import com.harissabtulibur.optimust.system.CleanerScanResult
import com.harissabtulibur.optimust.system.CpuSample
import com.harissabtulibur.optimust.system.DeviceHardwareInfo
import com.harissabtulibur.optimust.system.DiagnosticFinding
import com.harissabtulibur.optimust.system.FormatUtils
import com.harissabtulibur.optimust.system.LocalNotificationHelper
import com.harissabtulibur.optimust.system.MemoryMapSegment
import com.harissabtulibur.optimust.system.RamTelemetry
import com.harissabtulibur.optimust.system.SdMetadataCheckResult
import com.harissabtulibur.optimust.system.SdReadWriteMode
import com.harissabtulibur.optimust.system.SdReadWriteProgress
import com.harissabtulibur.optimust.system.SdReadWriteResult
import com.harissabtulibur.optimust.system.StorageVolumeReport
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.OutputStream

class OptimustViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as OptimustApp
    private val dao = app.database.dao()

    val settings: StateFlow<OptimustSettings> = app.settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, OptimustSettings())

    val shizukuStatus: StateFlow<ShizukuStatus> = app.shizukuManager.status

    val ramHistory = dao.observeRamSnapshots(120)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val chromeAlerts = dao.observeChromeAlerts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val forceStopLogs = dao.observeForceStopLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val modeLogs = dao.observeOptimizationModeLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val sdCheckHistory = dao.observeSdCheckResults()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val benchmarkHistory = dao.observeBenchmarkResults()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val diagnosticHistory = dao.observeStorageDiagnostics()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val notifications = dao.observeNotifications()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val manualProtectedApps = dao.observeProtectedApps()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val errorLogs = dao.observeErrorLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _ramTelemetry = MutableStateFlow<RamTelemetry?>(null)
    val ramTelemetry: StateFlow<RamTelemetry?> = _ramTelemetry.asStateFlow()

    private val _cpuSample = MutableStateFlow(CpuSample(null, "Memuat sampel CPU..."))
    val cpuSample: StateFlow<CpuSample> = _cpuSample.asStateFlow()

    private val _liveChartSamples = MutableStateFlow<List<Pair<Float, Float?>>>(emptyList())
    val liveChartSamples: StateFlow<List<Pair<Float, Float?>>> = _liveChartSamples.asStateFlow()

    private val _memoryMap = MutableStateFlow<List<MemoryMapSegment>>(emptyList())
    val memoryMap: StateFlow<List<MemoryMapSegment>> = _memoryMap.asStateFlow()

    private val _systemInfo = MutableStateFlow<DeviceHardwareInfo?>(null)
    val systemInfo: StateFlow<DeviceHardwareInfo?> = _systemInfo.asStateFlow()

    private val _volumes = MutableStateFlow<List<StorageVolumeReport>>(emptyList())
    val volumes: StateFlow<List<StorageVolumeReport>> = _volumes.asStateFlow()

    private val _diagnostics = MutableStateFlow<List<DiagnosticFinding>>(emptyList())
    val diagnostics: StateFlow<List<DiagnosticFinding>> = _diagnostics.asStateFlow()

    private val _apps = MutableStateFlow<List<AnalyzedAppInfo>>(emptyList())
    val apps: StateFlow<List<AnalyzedAppInfo>> = _apps.asStateFlow()

    private val _appsLoading = MutableStateFlow(false)
    val appsLoading: StateFlow<Boolean> = _appsLoading.asStateFlow()

    private val _activeLimitEvaluation = MutableStateFlow<ActiveLimitEvaluation?>(null)
    val activeLimitEvaluation: StateFlow<ActiveLimitEvaluation?> = _activeLimitEvaluation.asStateFlow()

    private val _activeLimitDismissed = MutableStateFlow(false)
    val activeLimitDismissed: StateFlow<Boolean> = _activeLimitDismissed.asStateFlow()

    private val _chromeInspection = MutableStateFlow<ChromeInspection?>(null)
    val chromeInspection: StateFlow<ChromeInspection?> = _chromeInspection.asStateFlow()

    private val _forceStopFeedback = MutableStateFlow<String?>(null)
    val forceStopFeedback: StateFlow<String?> = _forceStopFeedback.asStateFlow()

    // SD Card Checker State
    private val _sdMetadataResult = MutableStateFlow<SdMetadataCheckResult?>(null)
    val sdMetadataResult: StateFlow<SdMetadataCheckResult?> = _sdMetadataResult.asStateFlow()

    private val _sdSafUri = MutableStateFlow<Uri?>(null)
    val sdSafUri: StateFlow<Uri?> = _sdSafUri.asStateFlow()

    val sdReadWriteProgress: StateFlow<SdReadWriteProgress> = app.sdCardCheckerEngine.progress

    private val _sdReadWriteResult = MutableStateFlow<SdReadWriteResult?>(null)
    val sdReadWriteResult: StateFlow<SdReadWriteResult?> = _sdReadWriteResult.asStateFlow()

    private val _sdActionMessage = MutableStateFlow<String?>(null)
    val sdActionMessage: StateFlow<String?> = _sdActionMessage.asStateFlow()

    // Benchmark State
    private val _benchmarkRunning = MutableStateFlow(false)
    val benchmarkRunning: StateFlow<Boolean> = _benchmarkRunning.asStateFlow()

    private val _benchmarkResult = MutableStateFlow<BenchmarkOutput?>(null)
    val benchmarkResult: StateFlow<BenchmarkOutput?> = _benchmarkResult.asStateFlow()

    private val _benchmarkError = MutableStateFlow<String?>(null)
    val benchmarkError: StateFlow<String?> = _benchmarkError.asStateFlow()

    // Cleaner State
    private val _cleanerScanning = MutableStateFlow(false)
    val cleanerScanning: StateFlow<Boolean> = _cleanerScanning.asStateFlow()

    private val _cleanerResult = MutableStateFlow<CleanerScanResult?>(null)
    val cleanerResult: StateFlow<CleanerScanResult?> = _cleanerResult.asStateFlow()

    private val _cleanerMessage = MutableStateFlow<String?>(null)
    val cleanerMessage: StateFlow<String?> = _cleanerMessage.asStateFlow()

    private var dashboardPollingJob: Job? = null
    private var lastAlertRamTime = 0L
    private var lastAlertLimitTime = 0L

    init {
        app.shizukuManager.initialize { disconnectReason ->
            viewModelScope.launch {
                val s = settings.value
                logError("Shizuku", disconnectReason, "Binder/Service disconnected")
                if (s.notifyShizukuDisconnect) {
                    pushNotification(
                        category = "Shizuku",
                        title = "Koneksi Shizuku Terputus",
                        message = disconnectReason,
                        severity = "WARNING"
                    )
                }
            }
        }
        refreshStaticOverview()
    }

    override fun onCleared() {
        super.onCleared()
        dashboardPollingJob?.cancel()
        app.shizukuManager.release()
    }

    /**
     * Strictly runs ONLY while Dashboard (or RAM Monitor) is visible AND Activity is RESUMED.
     * Prevents background polling drain on 4 GB RAM tablets.
     */
    fun setMonitoringActive(active: Boolean) {
        if (!active) {
            dashboardPollingJob?.cancel()
            dashboardPollingJob = null
            return
        }
        if (dashboardPollingJob?.isActive == true) return

        dashboardPollingJob = viewModelScope.launch {
            while (isActive) {
                sampleDashboardMetrics()
                val intervalMs = (settings.value.monitorIntervalSeconds.coerceIn(5, 10)) * 1000L
                delay(intervalMs)
            }
        }
    }

    fun refreshStaticOverview() {
        viewModelScope.launch {
            sampleDashboardMetrics()
            _systemInfo.value = runCatching { app.systemInfoEngine.collectSystemInfo() }
                .onFailure { logError("SystemInfo", "Gagal membaca sebagian info perangkat.", it.stackTraceToString()) }
                .getOrNull()
            refreshStorageVolumes()
            refreshApps(includeMemory = false)
        }
    }

    suspend fun sampleDashboardMetrics() {
        val ram = runCatching { app.ramEngine.readRamTelemetry() }.getOrNull()
        val cpu = runCatching { app.ramEngine.sampleCpuUsage() }
            .getOrElse { CpuSample(null, "Gagal membaca CPU: ${it.localizedMessage}") }

        if (ram != null) {
            _ramTelemetry.value = ram
            _cpuSample.value = cpu

            val nextSamples = (_liveChartSamples.value + (ram.usedPercent to cpu.usagePercent)).takeLast(30)
            _liveChartSamples.value = nextSamples

            dao.insertRamSnapshot(
                RamSnapshotEntity(
                    timestampMillis = System.currentTimeMillis(),
                    totalBytes = ram.totalBytes,
                    availableBytes = ram.availableBytes,
                    usedBytes = ram.usedBytes,
                    cachedBytes = ram.cachedBytes,
                    swapTotalBytes = ram.swapTotalBytes,
                    swapUsedBytes = ram.swapUsedBytes,
                    lowMemoryFlag = ram.lowMemory
                )
            )

            val s = settings.value
            val effectiveThreshold = if (s.optimizationMode == OptimizationMode.MEMORY_SAVER) {
                minOf(s.ramWarningPercent, 78)
            } else {
                s.ramWarningPercent
            }

            if (s.notifyHighRam && ram.usedPercent >= effectiveThreshold) {
                val now = System.currentTimeMillis()
                if (now - lastAlertRamTime > 120_000L) {
                    lastAlertRamTime = now
                    pushNotification(
                        category = "RAM",
                        title = "Penggunaan RAM Tinggi (${ram.usedPercent.toInt()}%)",
                        message = "RAM terpakai ${FormatUtils.formatBytes(ram.usedBytes)} dari ${FormatUtils.formatBytes(ram.totalBytes)}.",
                        severity = "WARNING"
                    )
                }
            }

            val fgBytes = _apps.value
                .filter { it.status == AppProcessStatus.FOREGROUND && it.memoryKb != null }
                .sumOf { (it.memoryKb ?: 0) * 1024L }
                .takeIf { it > 0L }
            val bgBytes = _apps.value
                .filter { it.status == AppProcessStatus.RECENT_BACKGROUND && it.memoryKb != null }
                .sumOf { (it.memoryKb ?: 0) * 1024L }
                .takeIf { it > 0L }

            _memoryMap.value = app.ramEngine.buildMemoryMap(ram, fgBytes, bgBytes)
        }
    }

    fun refreshSystemInfo() {
        viewModelScope.launch {
            _systemInfo.value = runCatching { app.systemInfoEngine.collectSystemInfo() }
                .onFailure { logError("SystemInfo", "Gagal menyegarkan informasi sistem.", it.stackTraceToString()) }
                .getOrNull()
        }
    }

    fun buildSystemReportText(): String {
        val info = _systemInfo.value ?: return "Data sistem belum tersedia."
        return app.systemInfoEngine.formatAsPlainText(info)
    }

    fun exportSystemReportPdf(outputStream: OutputStream): Boolean {
        val info = _systemInfo.value ?: return false
        return runCatching {
            app.systemInfoEngine.writePdfReport(info, outputStream)
            true
        }.onFailure {
            logErrorAsync("SystemReport", "Gagal membuat laporan PDF.", it.stackTraceToString())
        }.getOrDefault(false)
    }

    fun refreshApps(includeMemory: Boolean = false) {
        viewModelScope.launch {
            _appsLoading.value = true
            runCatching {
                val protectedSet = manualProtectedApps.value.map { it.packageName }.toSet()
                val loaded = app.appAnalyzerEngine.loadInstalledApps(
                    manualProtectedPackages = protectedSet,
                    includeMemoryViaShizuku = includeMemory && shizukuStatus.value is ShizukuStatus.Connected
                )
                _apps.value = loaded

                val limitEval = app.appAnalyzerEngine.evaluateActiveAppLimit(
                    apps = loaded,
                    limit = settings.value.activeAppLimit.limit
                )
                _activeLimitEvaluation.value = limitEval
                if (limitEval.isExceeded && settings.value.notifyActiveLimit) {
                    val now = System.currentTimeMillis()
                    if (now - lastAlertLimitTime > 120_000L) {
                        lastAlertLimitTime = now
                        _activeLimitDismissed.value = false
                        pushNotification(
                            category = "ActiveAppLimit",
                            title = "Batas Aplikasi Aktif Terlampaui",
                            message = limitEval.bannerMessage ?: "",
                            severity = "WARNING"
                        )
                    }
                }
            }.onFailure {
                logError("AppAnalyzer", "Gagal memindai daftar aplikasi.", it.stackTraceToString())
            }
            _appsLoading.value = false
        }
    }

    fun dismissActiveLimitBannerKeepRunning() {
        _activeLimitDismissed.value = true
    }

    fun toggleManualProtection(appInfo: AnalyzedAppInfo, protect: Boolean) {
        viewModelScope.launch {
            if (protect) {
                dao.protectApp(
                    ProtectedAppEntity(
                        packageName = appInfo.packageName,
                        appLabel = appInfo.appName,
                        addedTimestampMillis = System.currentTimeMillis()
                    )
                )
            } else {
                dao.unprotectApp(appInfo.packageName)
            }
            refreshApps(includeMemory = false)
        }
    }

    fun forceStopSelectedApps(targets: List<AnalyzedAppInfo>) {
        viewModelScope.launch {
            if (targets.isEmpty()) return@launch
            val results = mutableListOf<String>()
            for (target in targets) {
                if (target.protection.isProtected) {
                    val msg = "${target.appName}: Dilindungi (${target.protection.reasons.joinToString(", ")})"
                    results += msg
                    dao.insertForceStopLog(
                        ForceStopLogEntity(
                            timestampMillis = System.currentTimeMillis(),
                            packageName = target.packageName,
                            appLabel = target.appName,
                            success = false,
                            detailMessage = msg
                        )
                    )
                    continue
                }
                val res = app.shizukuManager.forceStopPackage(target.packageName)
                val ok = res.isSuccess
                val detail = if (ok) {
                    "Berhasil dihentikan via Shizuku"
                } else {
                    res.exceptionOrNull()?.localizedMessage ?: "Gagal menghentikan aplikasi"
                }
                results += "${target.appName}: $detail"
                dao.insertForceStopLog(
                    ForceStopLogEntity(
                        timestampMillis = System.currentTimeMillis(),
                        packageName = target.packageName,
                        appLabel = target.appName,
                        success = ok,
                        detailMessage = detail
                    )
                )
                if (!ok) {
                    logError("ForceClose", detail, res.exceptionOrNull()?.stackTraceToString() ?: detail)
                }
            }
            _forceStopFeedback.value = results.joinToString("\n")
            refreshApps(includeMemory = false)
        }
    }

    fun clearForceStopFeedback() {
        _forceStopFeedback.value = null
    }

    fun inspectChrome() {
        viewModelScope.launch {
            val threshold = settings.value.chromeThresholdMb
            val result = app.chromeManagerEngine.inspectChrome(threshold)
            _chromeInspection.value = result
            if (result.isOverThreshold) {
                val msg = "Memori Chrome (${result.memoryMb} MB) melewati ambang $threshold MB."
                dao.insertChromeAlert(
                    ChromeAlertEntity(
                        timestampMillis = System.currentTimeMillis(),
                        memoryMb = result.memoryMb,
                        thresholdMb = threshold,
                        message = msg
                    )
                )
                if (settings.value.notifyChromeHigh) {
                    pushNotification("Chrome", "Peringatan Memori Chrome", msg, "WARNING")
                }
            }
        }
    }

    fun openChromeAppInfo() = app.chromeManagerEngine.openChromeAppSettings()

    fun forceStopChromeManually() {
        viewModelScope.launch {
            val res = app.shizukuManager.forceStopPackage("com.android.chrome")
            val ok = res.isSuccess
            val detail = if (ok) {
                "Google Chrome dihentikan secara manual oleh pengguna melalui Shizuku."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Gagal menghentikan Chrome."
            }
            dao.insertForceStopLog(
                ForceStopLogEntity(
                    timestampMillis = System.currentTimeMillis(),
                    packageName = "com.android.chrome",
                    appLabel = "Google Chrome",
                    success = ok,
                    detailMessage = detail
                )
            )
            _forceStopFeedback.value = detail
            inspectChrome()
        }
    }

    fun hasUsageAccess(): Boolean = app.appAnalyzerEngine.hasUsageStatsPermission()
    fun openUsageAccessSettings() = app.appAnalyzerEngine.openUsageStatsSettings()

    fun refreshShizuku() = app.shizukuManager.refreshState()
    fun requestShizukuPermission() = app.shizukuManager.requestPermission()

    fun refreshStorageVolumes() {
        viewModelScope.launch {
            val vols = runCatching { app.storageCenterEngine.inspectAllVolumes() }
                .onFailure { logError("StorageCenter", "Gagal membaca daftar volume.", it.stackTraceToString()) }
                .getOrDefault(emptyList())
            _volumes.value = vols

            val diags = app.storageCenterEngine.runDiagnostics(vols)
            _diagnostics.value = diags
            diags.filter { it.severity != "INFO" }.forEach { finding ->
                dao.insertStorageDiagnostic(
                    StorageDiagnosticEntity(
                        timestampMillis = System.currentTimeMillis(),
                        volumeLabel = finding.volumeLabel,
                        severity = finding.severity,
                        code = finding.code,
                        message = finding.message
                    )
                )
            }
        }
    }

    fun setSdSafUri(uri: Uri?) {
        _sdSafUri.value = uri
    }

    fun runSdOptionAMetadataCheck(volume: StorageVolumeReport?) {
        viewModelScope.launch {
            val result = app.sdCardCheckerEngine.runQuickMetadataCheck(volume, _sdSafUri.value)
            _sdMetadataResult.value = result
            dao.insertSdCheckResult(
                SdCheckResultEntity(
                    timestampMillis = System.currentTimeMillis(),
                    volumeLabel = result.volumeLabel,
                    checkOption = "OPTION_A_METADATA",
                    testMode = "METADATA_ONLY",
                    status = result.status.label,
                    reportedBytes = result.reportedTotalBytes ?: 0L,
                    testedBytes = 0L,
                    writtenBytes = 0L,
                    readBytes = 0L,
                    verifiedBytes = 0L,
                    blocksPassed = 0,
                    blocksFailed = 0,
                    dataMismatchCount = 0,
                    writeSpeedMbPerSec = 0.0,
                    readSpeedMbPerSec = 0.0,
                    durationMillis = 0L,
                    summaryNote = result.findings.joinToString(" | ")
                )
            )
        }
    }

    fun runSdOptionBReadWriteTest(
        userConfirmedConsent: Boolean,
        volume: StorageVolumeReport,
        mode: SdReadWriteMode,
        approvedMaxBytes: Long
    ) {
        val safUri = _sdSafUri.value
        if (safUri == null) {
            _sdActionMessage.value = "Pilih folder root kartu SD melalui izin SAF terlebih dahulu."
            return
        }
        viewModelScope.launch {
            _sdActionMessage.value = null
            _sdReadWriteResult.value = null
            val res = app.sdCardCheckerEngine.runRealCapacityTest(
                userConfirmedConsent = userConfirmedConsent,
                safRootUri = safUri,
                volume = volume,
                mode = mode,
                approvedMaxBytes = approvedMaxBytes
            )
            res.onSuccess { report ->
                _sdReadWriteResult.value = report
                dao.insertSdCheckResult(
                    SdCheckResultEntity(
                        timestampMillis = System.currentTimeMillis(),
                        volumeLabel = report.volumeLabel,
                        checkOption = "OPTION_B_READ_WRITE",
                        testMode = report.mode.label,
                        status = report.status.label,
                        reportedBytes = report.reportedTotalBytes,
                        testedBytes = report.testedTargetBytes,
                        writtenBytes = report.writtenBytes,
                        readBytes = report.readBytes,
                        verifiedBytes = report.verifiedBytes,
                        blocksPassed = report.blocksPassed,
                        blocksFailed = report.blocksFailed,
                        dataMismatchCount = report.dataMismatchCount,
                        writeSpeedMbPerSec = report.writeSpeedMbPerSec,
                        readSpeedMbPerSec = report.readSpeedMbPerSec,
                        durationMillis = report.durationMillis,
                        summaryNote = report.conclusion
                    )
                )
                if (settings.value.notifySdEvents) {
                    pushNotification(
                        category = "SdChecker",
                        title = "Hasil SD Card Checker: ${report.status.label}",
                        message = report.conclusion,
                        severity = if (report.status.name == "FAIL") "ERROR" else "INFO"
                    )
                }
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Tes baca-tulis kartu SD gagal."
                _sdActionMessage.value = msg
                logError("SdCardChecker", msg, err.stackTraceToString())
            }
        }
    }

    fun pauseSdTest() = app.sdCardCheckerEngine.requestPause()
    fun resumeSdTest() = app.sdCardCheckerEngine.requestResume()
    fun cancelSdTest() = app.sdCardCheckerEngine.requestCancel()

    fun cleanupSdTestFilesApproved() {
        val current = _sdReadWriteResult.value ?: return
        viewModelScope.launch {
            val (deleted, skipped) = app.sdCardCheckerEngine.cleanupVerifiedTestFiles(
                safRootUri = current.safRootUri,
                fileUris = current.createdTestFiles
            )
            _sdActionMessage.value =
                "Pembersihan selesai: $deleted file tes milik Optimust dihapus, $skipped dilewati karena tidak teridentifikasi sebagai file tes Optimust."
            _sdReadWriteResult.value = current.copy(createdTestFiles = emptyList())
        }
    }

    fun runInternalBenchmark() {
        viewModelScope.launch {
            _benchmarkRunning.value = true
            _benchmarkError.value = null
            val res = app.storageBenchmarkEngine.benchmarkInternalAppStorage(settings.value.benchmarkSampleMb)
            res.onSuccess { out ->
                _benchmarkResult.value = out
                saveBenchmark(out)
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Benchmark internal gagal."
                _benchmarkError.value = msg
                logError("Benchmark", msg, err.stackTraceToString())
            }
            _benchmarkRunning.value = false
        }
    }

    fun runSafBenchmark(uri: Uri, label: String, mediaType: String) {
        viewModelScope.launch {
            _benchmarkRunning.value = true
            _benchmarkError.value = null
            val res = app.storageBenchmarkEngine.benchmarkSafVolume(
                safTreeUri = uri,
                volumeLabel = label,
                mediaType = mediaType,
                sampleMb = settings.value.benchmarkSampleMb
            )
            res.onSuccess { out ->
                _benchmarkResult.value = out
                saveBenchmark(out)
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Benchmark SAF gagal."
                _benchmarkError.value = msg
                logError("Benchmark", msg, err.stackTraceToString())
            }
            _benchmarkRunning.value = false
        }
    }

    private suspend fun saveBenchmark(out: BenchmarkOutput) {
        dao.insertBenchmarkResult(
            BenchmarkResultEntity(
                timestampMillis = System.currentTimeMillis(),
                volumeLabel = out.volumeLabel,
                mediaType = out.mediaType,
                seqWriteMbPerSec = out.seqWriteMbPerSec,
                seqReadMbPerSec = out.seqReadMbPerSec,
                randomReadMbPerSec = out.randomReadMbPerSec,
                randomWriteMbPerSec = out.randomWriteMbPerSec,
                sampleSizeMb = out.sampleSizeMb,
                note = out.note
            )
        )
    }

    fun scanCleanerDirectory(uri: Uri) {
        viewModelScope.launch {
            _cleanerScanning.value = true
            _cleanerMessage.value = null
            val res = app.storageCleanerEngine.scanSafDirectory(uri)
            res.onSuccess {
                _cleanerResult.value = it
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Gagal memindai folder."
                _cleanerMessage.value = msg
                logError("StorageCleaner", msg, err.stackTraceToString())
            }
            _cleanerScanning.value = false
        }
    }

    fun deleteApprovedCleanerFiles(items: List<CleanableFileItem>, rescanUri: Uri?) {
        viewModelScope.launch {
            val (deleted, failed) = app.storageCleanerEngine.deleteUserApprovedFiles(items)
            _cleanerMessage.value = "$deleted file dihapus atas persetujuan Anda. $failed gagal dihapus."
            if (rescanUri != null) {
                scanCleanerDirectory(rescanUri)
            }
        }
    }

    fun setOptimizationMode(mode: OptimizationMode) {
        viewModelScope.launch {
            app.settingsRepository.update { it.copy(optimizationMode = mode) }
            dao.insertOptimizationModeLog(
                OptimizationModeLogEntity(
                    timestampMillis = System.currentTimeMillis(),
                    modeName = mode.label,
                    note = mode.realBehaviorNote
                )
            )
        }
    }

    fun updateSettings(transform: (OptimustSettings) -> OptimustSettings) {
        viewModelScope.launch {
            app.settingsRepository.update(transform)
            val updated = app.settingsRepository.settingsFlow.first()
            app.database.pruneOlderThanDays(updated.retentionDays)
        }
    }

    fun markNotificationRead(id: Long) {
        viewModelScope.launch { dao.markNotificationRead(id) }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch { dao.markAllNotificationsRead() }
    }

    fun clearNotifications() {
        viewModelScope.launch { dao.clearNotifications() }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            dao.clearAllRamSnapshots()
            dao.clearAllChromeAlerts()
            dao.clearAllForceStopLogs()
            dao.clearAllSdCheckResults()
            dao.clearAllBenchmarkResults()
            dao.clearAllStorageDiagnostics()
            dao.clearAllErrorLogs()
        }
    }

    private suspend fun pushNotification(
        category: String,
        title: String,
        message: String,
        severity: String
    ) {
        dao.insertNotification(
            NotificationItemEntity(
                timestampMillis = System.currentTimeMillis(),
                category = category,
                title = title,
                message = message,
                severity = severity
            )
        )
        LocalNotificationHelper.postIfAllowed(
            context = app,
            id = (System.currentTimeMillis() % Int.MAX_VALUE).toInt(),
            title = title,
            message = message
        )
    }

    private fun logErrorAsync(module: String, userMessage: String, technicalDetail: String) {
        viewModelScope.launch {
            logError(module, userMessage, technicalDetail)
        }
    }

    private suspend fun logError(module: String, userMessage: String, technicalDetail: String) {
        dao.insertErrorLog(
            ErrorLogEntity(
                timestampMillis = System.currentTimeMillis(),
                module = module,
                userMessage = userMessage,
                technicalDetail = technicalDetail.take(1500)
            )
        )
    }
}
