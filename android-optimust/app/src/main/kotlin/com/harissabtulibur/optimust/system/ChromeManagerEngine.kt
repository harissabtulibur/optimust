package com.harissabtulibur.optimust.system

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.harissabtulibur.optimust.shizuku.ShizukuManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ChromeInspection(
    val isInstalled: Boolean,
    val packageName: String,
    val versionName: String,
    val isStopped: Boolean,
    val memoryMb: Int?,
    val memoryStatusNote: String,
    val thresholdMb: Int,
    val isOverThreshold: Boolean,
    val recommendation: String
)

class ChromeManagerEngine(
    private val context: Context,
    private val shizukuManager: ShizukuManager
) {
    companion object {
        const val CHROME_PACKAGE = "com.android.chrome"
    }

    suspend fun inspectChrome(thresholdMb: Int): ChromeInspection = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val pkgInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(CHROME_PACKAGE, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(CHROME_PACKAGE, 0)
            }
        }.getOrNull()

        if (pkgInfo == null) {
            return@withContext ChromeInspection(
                isInstalled = false,
                packageName = CHROME_PACKAGE,
                versionName = "Tidak terpasang",
                isStopped = true,
                memoryMb = null,
                memoryStatusNote = "Google Chrome tidak ditemukan pada perangkat ini.",
                thresholdMb = thresholdMb,
                isOverThreshold = false,
                recommendation = "Tidak ada tindakan yang diperlukan."
            )
        }

        val appInfo = pkgInfo.applicationInfo
        val isStopped = appInfo != null && (appInfo.flags and ApplicationInfo.FLAG_STOPPED) != 0

        val memKb = if (!isStopped) shizukuManager.getPackageMemoryKb(CHROME_PACKAGE) else null
        val memMb = memKb?.let { (it / 1024.0).toInt() }
        val overThreshold = memMb != null && memMb >= thresholdMb

        val memNote = when {
            isStopped -> "Chrome saat ini dalam status berhenti (Stopped)."
            memMb != null -> "$memMb MB total PSS proses Chrome (diperoleh via Shizuku dumpsys)."
            else -> "Penggunaan memori Chrome tidak tersedia. Android membatasi pembacaan RAM proses aplikasi lain tanpa izin Shizuku aktif."
        }

        val rec = when {
            isStopped -> "Chrome tidak aktif."
            overThreshold -> "Memori Chrome ($memMb MB) melewati ambang $thresholdMb MB. Pertimbangkan menutup tab yang tidak diperlukan di dalam Chrome."
            else -> "Gunakan tombol buka info aplikasi atau tutup tab yang tidak diperlukan secara manual. Optimust tidak menghapus cache, cookies, riwayat, atau sandi Chrome."
        }

        ChromeInspection(
            isInstalled = true,
            packageName = CHROME_PACKAGE,
            versionName = pkgInfo.versionName ?: "Tidak tersedia",
            isStopped = isStopped,
            memoryMb = memMb,
            memoryStatusNote = memNote,
            thresholdMb = thresholdMb,
            isOverThreshold = overThreshold,
            recommendation = rec
        )
    }

    fun openChromeAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", CHROME_PACKAGE, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
