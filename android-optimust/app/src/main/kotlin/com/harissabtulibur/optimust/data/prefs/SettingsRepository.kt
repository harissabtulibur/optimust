package com.harissabtulibur.optimust.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.optimustDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "optimust_settings"
)

enum class OptimizationMode(
    val label: String,
    val summary: String,
    val realBehaviorNote: String
) {
    BALANCED(
        label = "Balanced",
        summary = "Menjaga keseimbangan penggunaan RAM dan performa tablet 4 GB.",
        realBehaviorNote = "Menggunakan interval pemantauan 7 detik saat dashboard dibuka dan ambang peringatan RAM 85%. Tidak membatasi proses sistem."
    ),
    PERFORMANCE(
        label = "Performance",
        summary = "Mengutamakan kelancaran aplikasi aktif dengan polling pemantauan lebih ringan.",
        realBehaviorNote = "Mengurangi beban inspeksi latar belakang Optimust ke interval 10 detik agar aplikasi aktif mendapat fokus CPU. Tidak mengubah clock CPU atau izin sistem tersembunyi."
    ),
    MEMORY_SAVER(
        label = "Memory Saver",
        summary = "Memberikan rekomendasi pengelolaan aplikasi background dan batas multitasking.",
        realBehaviorNote = "Menurunkan ambang peringatan RAM ke 78% dan menyarankan peninjauan aplikasi background yang aktif. Semua penghentian tetap manual oleh pengguna. Tidak menambah kapasitas RAM fisik."
    )
}

enum class ActiveAppLimitOption(val limit: Int?, val label: String) {
    TWO(2, "2 aplikasi"),
    THREE(3, "3 aplikasi"),
    FOUR(4, "4 aplikasi"),
    UNLIMITED(null, "Unlimited")
}

enum class AppThemeMode(val label: String) {
    DARK("Dark Mode (Utama)"),
    SYSTEM("Ikuti Sistem"),
    LIGHT("Light Mode")
}

enum class AppLanguage(val code: String, val label: String) {
    ID("id", "Bahasa Indonesia"),
    EN("en", "English")
}

data class OptimustSettings(
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val optimizationMode: OptimizationMode = OptimizationMode.BALANCED,
    val activeAppLimit: ActiveAppLimitOption = ActiveAppLimitOption.UNLIMITED,
    val ramWarningPercent: Int = 85,
    val chromeThresholdMb: Int = 550,
    val monitorIntervalSeconds: Int = 6, // 5-10 seconds when dashboard is open
    val retentionDays: Int = 14,
    val notifyHighRam: Boolean = true,
    val notifyActiveLimit: Boolean = true,
    val notifyChromeHigh: Boolean = true,
    val notifyStorageLow: Boolean = true,
    val notifySdEvents: Boolean = true,
    val notifyShizukuDisconnect: Boolean = true,
    val notifyThermalWarning: Boolean = true,
    val shizukuAutoConnect: Boolean = true,
    val sdBlockSizeKb: Int = 512, // Small 512 KB streaming buffer for 4 GB RAM
    val sdAutoCleanupPrompt: Boolean = true,
    val benchmarkSampleMb: Int = 64,
    val defaultReportFormat: String = "PDF",
    val language: AppLanguage = AppLanguage.ID
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val OPTIMIZATION_MODE = stringPreferencesKey("optimization_mode")
        val ACTIVE_APP_LIMIT = stringPreferencesKey("active_app_limit")
        val RAM_WARNING_PERCENT = intPreferencesKey("ram_warning_percent")
        val CHROME_THRESHOLD_MB = intPreferencesKey("chrome_threshold_mb")
        val MONITOR_INTERVAL_SEC = intPreferencesKey("monitor_interval_sec")
        val RETENTION_DAYS = intPreferencesKey("retention_days")
        val NOTIFY_HIGH_RAM = booleanPreferencesKey("notify_high_ram")
        val NOTIFY_ACTIVE_LIMIT = booleanPreferencesKey("notify_active_limit")
        val NOTIFY_CHROME_HIGH = booleanPreferencesKey("notify_chrome_high")
        val NOTIFY_STORAGE_LOW = booleanPreferencesKey("notify_storage_low")
        val NOTIFY_SD_EVENTS = booleanPreferencesKey("notify_sd_events")
        val NOTIFY_SHIZUKU_DISCONNECT = booleanPreferencesKey("notify_shizuku_disconnect")
        val NOTIFY_THERMAL = booleanPreferencesKey("notify_thermal")
        val SHIZUKU_AUTO_CONNECT = booleanPreferencesKey("shizuku_auto_connect")
        val SD_BLOCK_SIZE_KB = intPreferencesKey("sd_block_size_kb")
        val SD_AUTO_CLEANUP_PROMPT = booleanPreferencesKey("sd_auto_cleanup_prompt")
        val BENCHMARK_SAMPLE_MB = intPreferencesKey("benchmark_sample_mb")
        val REPORT_FORMAT = stringPreferencesKey("report_format")
        val LANGUAGE = stringPreferencesKey("language")
    }

    val settingsFlow: Flow<OptimustSettings> = context.optimustDataStore.data.map { prefs ->
        OptimustSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let { name ->
                AppThemeMode.entries.firstOrNull { it.name == name }
            } ?: AppThemeMode.DARK,
            optimizationMode = prefs[Keys.OPTIMIZATION_MODE]?.let { name ->
                OptimizationMode.entries.firstOrNull { it.name == name }
            } ?: OptimizationMode.BALANCED,
            activeAppLimit = prefs[Keys.ACTIVE_APP_LIMIT]?.let { name ->
                ActiveAppLimitOption.entries.firstOrNull { it.name == name }
            } ?: ActiveAppLimitOption.UNLIMITED,
            ramWarningPercent = (prefs[Keys.RAM_WARNING_PERCENT] ?: 85).coerceIn(60, 95),
            chromeThresholdMb = (prefs[Keys.CHROME_THRESHOLD_MB] ?: 550).coerceIn(200, 2048),
            monitorIntervalSeconds = (prefs[Keys.MONITOR_INTERVAL_SEC] ?: 6).coerceIn(5, 10),
            retentionDays = (prefs[Keys.RETENTION_DAYS] ?: 14).coerceIn(1, 90),
            notifyHighRam = prefs[Keys.NOTIFY_HIGH_RAM] ?: true,
            notifyActiveLimit = prefs[Keys.NOTIFY_ACTIVE_LIMIT] ?: true,
            notifyChromeHigh = prefs[Keys.NOTIFY_CHROME_HIGH] ?: true,
            notifyStorageLow = prefs[Keys.NOTIFY_STORAGE_LOW] ?: true,
            notifySdEvents = prefs[Keys.NOTIFY_SD_EVENTS] ?: true,
            notifyShizukuDisconnect = prefs[Keys.NOTIFY_SHIZUKU_DISCONNECT] ?: true,
            notifyThermalWarning = prefs[Keys.NOTIFY_THERMAL] ?: true,
            shizukuAutoConnect = prefs[Keys.SHIZUKU_AUTO_CONNECT] ?: true,
            sdBlockSizeKb = (prefs[Keys.SD_BLOCK_SIZE_KB] ?: 512).coerceIn(256, 1024),
            sdAutoCleanupPrompt = prefs[Keys.SD_AUTO_CLEANUP_PROMPT] ?: true,
            benchmarkSampleMb = (prefs[Keys.BENCHMARK_SAMPLE_MB] ?: 64).coerceIn(16, 256),
            defaultReportFormat = prefs[Keys.REPORT_FORMAT] ?: "PDF",
            language = prefs[Keys.LANGUAGE]?.let { name ->
                AppLanguage.entries.firstOrNull { it.name == name }
            } ?: AppLanguage.ID
        )
    }

    suspend fun update(transform: (OptimustSettings) -> OptimustSettings) {
        context.optimustDataStore.edit { prefs ->
            val current = OptimustSettings(
                themeMode = prefs[Keys.THEME_MODE]?.let { n -> AppThemeMode.entries.firstOrNull { it.name == n } } ?: AppThemeMode.DARK,
                optimizationMode = prefs[Keys.OPTIMIZATION_MODE]?.let { n -> OptimizationMode.entries.firstOrNull { it.name == n } } ?: OptimizationMode.BALANCED,
                activeAppLimit = prefs[Keys.ACTIVE_APP_LIMIT]?.let { n -> ActiveAppLimitOption.entries.firstOrNull { it.name == n } } ?: ActiveAppLimitOption.UNLIMITED,
                ramWarningPercent = prefs[Keys.RAM_WARNING_PERCENT] ?: 85,
                chromeThresholdMb = prefs[Keys.CHROME_THRESHOLD_MB] ?: 550,
                monitorIntervalSeconds = prefs[Keys.MONITOR_INTERVAL_SEC] ?: 6,
                retentionDays = prefs[Keys.RETENTION_DAYS] ?: 14,
                notifyHighRam = prefs[Keys.NOTIFY_HIGH_RAM] ?: true,
                notifyActiveLimit = prefs[Keys.NOTIFY_ACTIVE_LIMIT] ?: true,
                notifyChromeHigh = prefs[Keys.NOTIFY_CHROME_HIGH] ?: true,
                notifyStorageLow = prefs[Keys.NOTIFY_STORAGE_LOW] ?: true,
                notifySdEvents = prefs[Keys.NOTIFY_SD_EVENTS] ?: true,
                notifyShizukuDisconnect = prefs[Keys.NOTIFY_SHIZUKU_DISCONNECT] ?: true,
                notifyThermalWarning = prefs[Keys.NOTIFY_THERMAL] ?: true,
                shizukuAutoConnect = prefs[Keys.SHIZUKU_AUTO_CONNECT] ?: true,
                sdBlockSizeKb = prefs[Keys.SD_BLOCK_SIZE_KB] ?: 512,
                sdAutoCleanupPrompt = prefs[Keys.SD_AUTO_CLEANUP_PROMPT] ?: true,
                benchmarkSampleMb = prefs[Keys.BENCHMARK_SAMPLE_MB] ?: 64,
                defaultReportFormat = prefs[Keys.REPORT_FORMAT] ?: "PDF",
                language = prefs[Keys.LANGUAGE]?.let { n -> AppLanguage.entries.firstOrNull { it.name == n } } ?: AppLanguage.ID
            )
            val updated = transform(current)
            prefs[Keys.THEME_MODE] = updated.themeMode.name
            prefs[Keys.OPTIMIZATION_MODE] = updated.optimizationMode.name
            prefs[Keys.ACTIVE_APP_LIMIT] = updated.activeAppLimit.name
            prefs[Keys.RAM_WARNING_PERCENT] = updated.ramWarningPercent.coerceIn(60, 95)
            prefs[Keys.CHROME_THRESHOLD_MB] = updated.chromeThresholdMb.coerceIn(200, 2048)
            prefs[Keys.MONITOR_INTERVAL_SEC] = updated.monitorIntervalSeconds.coerceIn(5, 10)
            prefs[Keys.RETENTION_DAYS] = updated.retentionDays.coerceIn(1, 90)
            prefs[Keys.NOTIFY_HIGH_RAM] = updated.notifyHighRam
            prefs[Keys.NOTIFY_ACTIVE_LIMIT] = updated.notifyActiveLimit
            prefs[Keys.NOTIFY_CHROME_HIGH] = updated.notifyChromeHigh
            prefs[Keys.NOTIFY_STORAGE_LOW] = updated.notifyStorageLow
            prefs[Keys.NOTIFY_SD_EVENTS] = updated.notifySdEvents
            prefs[Keys.NOTIFY_SHIZUKU_DISCONNECT] = updated.notifyShizukuDisconnect
            prefs[Keys.NOTIFY_THERMAL] = updated.notifyThermalWarning
            prefs[Keys.SHIZUKU_AUTO_CONNECT] = updated.shizukuAutoConnect
            prefs[Keys.SD_BLOCK_SIZE_KB] = updated.sdBlockSizeKb.coerceIn(256, 1024)
            prefs[Keys.SD_AUTO_CLEANUP_PROMPT] = updated.sdAutoCleanupPrompt
            prefs[Keys.BENCHMARK_SAMPLE_MB] = updated.benchmarkSampleMb.coerceIn(16, 256)
            prefs[Keys.REPORT_FORMAT] = updated.defaultReportFormat
            prefs[Keys.LANGUAGE] = updated.language.name
        }
    }
}
