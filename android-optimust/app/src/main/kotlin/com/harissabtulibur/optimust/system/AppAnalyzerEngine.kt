package com.harissabtulibur.optimust.system

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.AppOpsManager
import android.app.usage.StorageStatsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.os.storage.StorageManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import android.view.inputmethod.InputMethodManager
import com.harissabtulibur.optimust.BuildConfig
import com.harissabtulibur.optimust.shizuku.ShizukuManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

enum class AppProcessStatus(val label: String) {
    FOREGROUND("Foreground"),
    RECENT_BACKGROUND("Background Aktif"),
    INSTALLED("Terpasang / Tidak Aktif"),
    UNAVAILABLE("Status Tidak Tersedia")
}

data class ProtectionReason(
    val isProtected: Boolean,
    val reasons: List<String>
)

data class AnalyzedAppInfo(
    val packageName: String,
    val appName: String,
    val isSystemApp: Boolean,
    val categoryLabel: String,
    val status: AppProcessStatus,
    val memoryKb: Int?,
    val memoryNote: String,
    val appSizeBytes: Long?,
    val lastActiveMillis: Long?,
    val activitySummary: String,
    val protection: ProtectionReason
)

data class ActiveLimitEvaluation(
    val detectedActiveCount: Int,
    val configuredLimit: Int?,
    val isExceeded: Boolean,
    val activeApps: List<AnalyzedAppInfo>,
    val bannerMessage: String?
)

class AppAnalyzerEngine(
    private val context: Context,
    private val shizukuManager: ShizukuManager
) {

    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun openUsageStatsSettings() {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    suspend fun loadInstalledApps(
        manualProtectedPackages: Set<String>,
        includeMemoryViaShizuku: Boolean = false
    ): List<AnalyzedAppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val usageGranted = hasUsageStatsPermission()
        val recentUsage = if (usageGranted) queryRecentUsageMap() else emptyMap()
        val foregroundPkg = recentUsage.maxByOrNull { it.value.lastForegroundMillis }?.let {
            if (System.currentTimeMillis() - it.value.lastForegroundMillis < 20_000L) it.key else null
        }

        val launchers = getLauncherPackages(pm)
        val keyboards = getEnabledKeyboardPackages()
        val accessibilityPkgs = getEnabledAccessibilityPackages()

        val apps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getInstalledApplications(0)
        }

        apps.map { appInfo ->
            val pkg = appInfo.packageName
            val label = pm.getApplicationLabel(appInfo).toString()
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            val isStopped = (appInfo.flags and ApplicationInfo.FLAG_STOPPED) != 0

            val usage = recentUsage[pkg]
            val now = System.currentTimeMillis()
            val status = when {
                !usageGranted -> AppProcessStatus.UNAVAILABLE
                pkg == foregroundPkg || pkg == BuildConfig.APPLICATION_ID -> AppProcessStatus.FOREGROUND
                !isStopped && usage != null && (now - usage.lastUsedMillis) < 15 * 60 * 1000L ->
                    AppProcessStatus.RECENT_BACKGROUND
                else -> AppProcessStatus.INSTALLED
            }

            val protection = evaluateProtection(
                packageName = pkg,
                isSystemApp = isSystem,
                isForeground = status == AppProcessStatus.FOREGROUND,
                launchers = launchers,
                keyboards = keyboards,
                accessibilityPkgs = accessibilityPkgs,
                manualProtected = manualProtectedPackages
            )

            val apkSize = readAppSizeBytes(appInfo, usageGranted)
            val memKb = if (includeMemoryViaShizuku && status != AppProcessStatus.INSTALLED) {
                shizukuManager.getPackageMemoryKb(pkg)
            } else null

            val memNote = when {
                memKb != null -> "${FormatUtils.formatBytes(memKb * 1024L)} (PSS Shizuku)"
                else -> "Tidak tersedia (dibatasi sandbox Android)"
            }

            val activityInfo = when {
                !usageGranted -> "Izin Usage Access belum diberikan"
                status == AppProcessStatus.FOREGROUND -> "Aktif di layar (Foreground)"
                status == AppProcessStatus.RECENT_BACKGROUND -> "Aktif dalam 15 menit terakhir"
                isStopped -> "Dalam kondisi dihentikan (Stopped)"
                else -> "Tidak terdeteksi aktivitas terbaru"
            }

            AnalyzedAppInfo(
                packageName = pkg,
                appName = label,
                isSystemApp = isSystem,
                categoryLabel = mapCategory(appInfo),
                status = status,
                memoryKb = memKb,
                memoryNote = memNote,
                appSizeBytes = apkSize,
                lastActiveMillis = usage?.lastUsedMillis,
                activitySummary = activityInfo,
                protection = protection
            )
        }.sortedWith(
            compareBy<AnalyzedAppInfo> {
                when (it.status) {
                    AppProcessStatus.FOREGROUND -> 0
                    AppProcessStatus.RECENT_BACKGROUND -> 1
                    AppProcessStatus.INSTALLED -> 2
                    AppProcessStatus.UNAVAILABLE -> 3
                }
            }.thenBy { it.appName.lowercase() }
        )
    }

    fun evaluateActiveAppLimit(
        apps: List<AnalyzedAppInfo>,
        limit: Int?
    ): ActiveLimitEvaluation {
        val monitoredActive = apps.filter {
            !it.isSystemApp &&
                !it.protection.isProtected &&
                (it.status == AppProcessStatus.FOREGROUND || it.status == AppProcessStatus.RECENT_BACKGROUND)
        }
        val exceeded = limit != null && monitoredActive.size > limit
        return ActiveLimitEvaluation(
            detectedActiveCount = monitoredActive.size,
            configuredLimit = limit,
            isExceeded = exceeded,
            activeApps = monitoredActive,
            bannerMessage = if (exceeded) {
                "Batas aplikasi aktif telah terlampaui. Silakan pilih aplikasi yang ingin dihentikan atau lanjutkan tanpa perubahan."
            } else null
        )
    }

    internal fun evaluateProtection(
        packageName: String,
        isSystemApp: Boolean,
        isForeground: Boolean,
        launchers: Set<String>,
        keyboards: Set<String>,
        accessibilityPkgs: Set<String>,
        manualProtected: Set<String>
    ): ProtectionReason {
        val reasons = mutableListOf<String>()
        if (packageName == BuildConfig.APPLICATION_ID) reasons += "Optimust sendiri"
        if (packageName in launchers) reasons += "Launcher"
        if (packageName == "com.android.systemui") reasons += "System UI"
        if (packageName in keyboards) reasons += "Keyboard aktif"
        if (packageName in accessibilityPkgs) reasons += "Layanan Aksesibilitas"
        if (packageName == "moe.shizuku.privileged.api") reasons += "Layanan Shizuku"
        if (isSystemApp && isCriticalSystemPackage(packageName)) reasons += "Aplikasi sistem penting"
        if (isForeground) reasons += "Aplikasi sedang di Foreground"
        if (packageName in manualProtected) reasons += "Dilindungi manual oleh pengguna"
        return ProtectionReason(
            isProtected = reasons.isNotEmpty(),
            reasons = reasons
        )
    }

    private fun isCriticalSystemPackage(pkg: String): Boolean {
        return pkg == "android" ||
            pkg.startsWith("com.android.systemui") ||
            pkg.startsWith("com.android.settings") ||
            pkg.startsWith("com.android.phone") ||
            pkg.startsWith("com.android.providers.") ||
            pkg.startsWith("com.samsung.android.lool") ||
            pkg.startsWith("com.sec.android.app.launcher") ||
            pkg.startsWith("com.google.android.gms")
    }

    private fun getLauncherPackages(pm: PackageManager): Set<String> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        return resolved.mapNotNull { it.activityInfo?.packageName }.toSet()
    }

    private fun getEnabledKeyboardPackages(): Set<String> {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        return imm.enabledInputMethodList.mapNotNull { it.packageName }.toSet()
    }

    private fun getEnabledAccessibilityPackages(): Set<String> {
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        val services = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        return services.mapNotNull { it.resolveInfo?.serviceInfo?.packageName }.toSet()
    }

    private data class UsageRecord(
        val lastUsedMillis: Long,
        val lastForegroundMillis: Long
    )

    private fun queryRecentUsageMap(): Map<String, UsageRecord> {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val end = System.currentTimeMillis()
        val start = end - 30L * 60L * 1000L
        val map = mutableMapOf<String, UsageRecord>()

        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end)
        stats?.forEach { s ->
            if (s.lastTimeUsed > 0L) {
                val cur = map[s.packageName]
                map[s.packageName] = UsageRecord(
                    lastUsedMillis = maxOf(cur?.lastUsedMillis ?: 0L, s.lastTimeUsed),
                    lastForegroundMillis = cur?.lastForegroundMillis ?: 0L
                )
            }
        }

        val events = usm.queryEvents(end - 5L * 60L * 1000L, end)
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val isForegroundEvent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
            } else {
                @Suppress("DEPRECATION")
                event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
            }
            if (isForegroundEvent) {
                val cur = map[event.packageName]
                map[event.packageName] = UsageRecord(
                    lastUsedMillis = maxOf(cur?.lastUsedMillis ?: 0L, event.timeStamp),
                    lastForegroundMillis = maxOf(cur?.lastForegroundMillis ?: 0L, event.timeStamp)
                )
            }
        }
        return map
    }

    private fun readAppSizeBytes(appInfo: ApplicationInfo, usageGranted: Boolean): Long? {
        if (usageGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ssm = context.getSystemService(Context.STORAGE_STATS_SERVICE) as StorageStatsManager
            val stats = runCatching {
                ssm.queryStatsForPackage(
                    StorageManager.UUID_DEFAULT,
                    appInfo.packageName,
                    Process.myUserHandle()
                )
            }.getOrNull()
            if (stats != null) {
                return stats.appBytes + stats.dataBytes + stats.cacheBytes
            }
        }
        return runCatching {
            val sourceDir = appInfo.sourceDir ?: return@runCatching null
            val f = File(sourceDir)
            if (f.exists()) f.length() else null
        }.getOrNull()
    }

    private fun mapCategory(appInfo: ApplicationInfo): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            appInfo.category == ApplicationInfo.CATEGORY_ACCESSIBILITY
        ) {
            return "Aksesibilitas"
        }
        return when (appInfo.category) {
            ApplicationInfo.CATEGORY_GAME -> "Game"
            ApplicationInfo.CATEGORY_AUDIO -> "Audio"
            ApplicationInfo.CATEGORY_VIDEO -> "Video"
            ApplicationInfo.CATEGORY_IMAGE -> "Foto & Media"
            ApplicationInfo.CATEGORY_SOCIAL -> "Sosial"
            ApplicationInfo.CATEGORY_NEWS -> "Berita"
            ApplicationInfo.CATEGORY_MAPS -> "Peta & Navigasi"
            ApplicationInfo.CATEGORY_PRODUCTIVITY -> "Produktivitas"
            else -> if ((appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0) "Sistem" else "Utilitas / Lainnya"
        }
    }
}
