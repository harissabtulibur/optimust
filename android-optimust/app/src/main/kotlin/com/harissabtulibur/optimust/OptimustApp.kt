package com.harissabtulibur.optimust

import android.app.Application
import com.harissabtulibur.optimust.data.local.OptimustDatabase
import com.harissabtulibur.optimust.data.prefs.SettingsRepository
import com.harissabtulibur.optimust.shizuku.ShizukuManager
import com.harissabtulibur.optimust.system.AppAnalyzerEngine
import com.harissabtulibur.optimust.system.ChromeManagerEngine
import com.harissabtulibur.optimust.system.RamMonitorEngine
import com.harissabtulibur.optimust.system.SdCardCheckerEngine
import com.harissabtulibur.optimust.system.StorageBenchmarkEngine
import com.harissabtulibur.optimust.system.StorageCenterEngine
import com.harissabtulibur.optimust.system.StorageCleanerEngine
import com.harissabtulibur.optimust.system.SystemInfoEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class OptimustApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: OptimustDatabase
        private set
    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var shizukuManager: ShizukuManager
        private set
    lateinit var ramEngine: RamMonitorEngine
        private set
    lateinit var systemInfoEngine: SystemInfoEngine
        private set
    lateinit var appAnalyzerEngine: AppAnalyzerEngine
        private set
    lateinit var chromeManagerEngine: ChromeManagerEngine
        private set
    lateinit var storageCenterEngine: StorageCenterEngine
        private set
    lateinit var sdCardCheckerEngine: SdCardCheckerEngine
        private set
    lateinit var storageBenchmarkEngine: StorageBenchmarkEngine
        private set
    lateinit var storageCleanerEngine: StorageCleanerEngine
        private set

    override fun onCreate() {
        super.onCreate()
        database = OptimustDatabase.getInstance(this)
        settingsRepository = SettingsRepository(this)
        shizukuManager = ShizukuManager(this)
        ramEngine = RamMonitorEngine(this)
        systemInfoEngine = SystemInfoEngine(this, ramEngine)
        appAnalyzerEngine = AppAnalyzerEngine(this, shizukuManager)
        chromeManagerEngine = ChromeManagerEngine(this, shizukuManager)
        storageCenterEngine = StorageCenterEngine(this)
        sdCardCheckerEngine = SdCardCheckerEngine(this)
        storageBenchmarkEngine = StorageBenchmarkEngine(this)
        storageCleanerEngine = StorageCleanerEngine(this)

        // Run lightweight retention pruning on launch so Room stays compact on 4 GB RAM devices
        appScope.launch {
            val settings = settingsRepository.settingsFlow.first()
            database.pruneOlderThanDays(settings.retentionDays)
        }
    }
}
