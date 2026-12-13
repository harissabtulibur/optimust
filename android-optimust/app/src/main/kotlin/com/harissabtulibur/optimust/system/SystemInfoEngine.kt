package com.harissabtulibur.optimust.system

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.hardware.display.DisplayManager
import android.opengl.GLES20
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.util.DisplayMetrics
import android.view.Display
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLContext
import kotlin.math.sqrt

data class DeviceHardwareInfo(
    val manufacturer: String,
    val model: String,
    val deviceCodename: String,
    val board: String,
    val brand: String,
    val hardware: String,
    val buildFingerprintSummary: String,
    val cpuModel: String,
    val cpuArchitecture: String,
    val cpuCores: Int,
    val cpuFrequenciesMhz: String,
    val cpuUsageText: String,
    val gpuVendor: String,
    val gpuRenderer: String,
    val openGlEsVersion: String,
    val vulkanSupport: String,
    val gpuDriverInfo: String,
    val totalRam: String,
    val availableRam: String,
    val usedRam: String,
    val zramInfo: String,
    val swapInfo: String,
    val memoryPressure: String,
    val androidVersion: String,
    val apiLevel: Int,
    val securityPatch: String,
    val buildNumber: String,
    val kernelVersion: String,
    val oneUiVersion: String,
    val batteryLevelPercent: Int?,
    val chargingStatus: String,
    val batteryTempCelsius: Float?,
    val batteryVoltageMv: Int?,
    val thermalStatus: String,
    val screenResolution: String,
    val pixelDensityDpi: Int,
    val refreshRateHz: String,
    val displaySizeInches: String
)

class SystemInfoEngine(
    private val context: Context,
    private val ramEngine: RamMonitorEngine
) {

    suspend fun collectSystemInfo(): DeviceHardwareInfo = withContext(Dispatchers.IO) {
        val ram = ramEngine.readRamTelemetry()
        val cpuSample = ramEngine.sampleCpuUsage()
        val gpu = readGpuInfo()
        val battery = readBatteryInfo()
        val display = readDisplayInfo()

        DeviceHardwareInfo(
            manufacturer = Build.MANUFACTURER.ifBlank { "Tidak tersedia" },
            model = Build.MODEL.ifBlank { "Tidak tersedia" },
            deviceCodename = Build.DEVICE.ifBlank { "Tidak tersedia" },
            board = Build.BOARD.ifBlank { "Tidak tersedia" },
            brand = Build.BRAND.ifBlank { "Tidak tersedia" },
            hardware = Build.HARDWARE.ifBlank { "Tidak tersedia" },
            buildFingerprintSummary = "${Build.TYPE} / ${Build.TAGS}".ifBlank { "Tidak tersedia" },
            cpuModel = readCpuHardwareName(),
            cpuArchitecture = Build.SUPPORTED_ABIS.joinToString(", ").ifBlank { "Tidak tersedia" },
            cpuCores = Runtime.getRuntime().availableProcessors(),
            cpuFrequenciesMhz = readCpuFrequencies(),
            cpuUsageText = cpuSample.usagePercent?.let { "${String.format(Locale.US, "%.1f", it)}%" }
                ?: cpuSample.statusNote,
            gpuVendor = gpu.vendor,
            gpuRenderer = gpu.renderer,
            openGlEsVersion = gpu.glVersion,
            vulkanSupport = readVulkanSupport(),
            gpuDriverInfo = gpu.driverInfo,
            totalRam = FormatUtils.formatBytes(ram.totalBytes),
            availableRam = FormatUtils.formatBytes(ram.availableBytes),
            usedRam = FormatUtils.formatBytes(ram.usedBytes),
            zramInfo = ram.zramDiskSizeBytes?.let { FormatUtils.formatBytes(it) } ?: "Tidak tersedia",
            swapInfo = ram.swapTotalBytes?.let { total ->
                val used = ram.swapUsedBytes ?: 0L
                "${FormatUtils.formatBytes(used)} / ${FormatUtils.formatBytes(total)}"
            } ?: "Tidak tersedia",
            memoryPressure = ram.memoryPressureLabel,
            androidVersion = Build.VERSION.RELEASE.ifBlank { "Tidak tersedia" },
            apiLevel = Build.VERSION.SDK_INT,
            securityPatch = Build.VERSION.SECURITY_PATCH.ifBlank { "Tidak tersedia" },
            buildNumber = Build.DISPLAY.ifBlank { "Tidak tersedia" },
            kernelVersion = readKernelVersion(),
            oneUiVersion = readOneUiVersion(),
            batteryLevelPercent = battery.level,
            chargingStatus = battery.chargingStatus,
            batteryTempCelsius = battery.tempCelsius,
            batteryVoltageMv = battery.voltageMv,
            thermalStatus = readThermalStatus(),
            screenResolution = display.resolution,
            pixelDensityDpi = display.dpi,
            refreshRateHz = display.refreshRate,
            displaySizeInches = display.sizeInches
        )
    }

    fun formatAsPlainText(info: DeviceHardwareInfo): String {
        val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
        return buildString {
            appendLine("OPTIMUST SYSTEM REPORT (v1.0.0)")
            appendLine("Generated: $dateStr")
            appendLine("Developer: harissabtulibur")
            appendLine("========================================")
            appendLine()
            appendLine("[PERANGKAT]")
            appendLine("Manufacturer : ${info.manufacturer}")
            appendLine("Model        : ${info.model}")
            appendLine("Codename     : ${info.deviceCodename}")
            appendLine("Board        : ${info.board}")
            appendLine("Brand        : ${info.brand}")
            appendLine("Hardware     : ${info.hardware}")
            appendLine("Build Type   : ${info.buildFingerprintSummary}")
            appendLine()
            appendLine("[CPU]")
            appendLine("Processor    : ${info.cpuModel}")
            appendLine("Architecture : ${info.cpuArchitecture}")
            appendLine("Cores        : ${info.cpuCores}")
            appendLine("Frequencies  : ${info.cpuFrequenciesMhz}")
            appendLine("CPU Usage    : ${info.cpuUsageText}")
            appendLine()
            appendLine("[GPU]")
            appendLine("Vendor       : ${info.gpuVendor}")
            appendLine("Renderer     : ${info.gpuRenderer}")
            appendLine("OpenGL ES    : ${info.openGlEsVersion}")
            appendLine("Vulkan       : ${info.vulkanSupport}")
            appendLine("Driver Info  : ${info.gpuDriverInfo}")
            appendLine()
            appendLine("[RAM]")
            appendLine("Total RAM    : ${info.totalRam}")
            appendLine("Used RAM     : ${info.usedRam}")
            appendLine("Available    : ${info.availableRam}")
            appendLine("zRAM         : ${info.zramInfo}")
            appendLine("Swap         : ${info.swapInfo}")
            appendLine("Pressure     : ${info.memoryPressure}")
            appendLine()
            appendLine("[ANDROID]")
            appendLine("Android      : ${info.androidVersion} (API ${info.apiLevel})")
            appendLine("Security     : ${info.securityPatch}")
            appendLine("Build Number : ${info.buildNumber}")
            appendLine("Kernel       : ${info.kernelVersion}")
            appendLine("One UI       : ${info.oneUiVersion}")
            appendLine()
            appendLine("[BATERAI & THERMAL]")
            appendLine("Battery      : ${info.batteryLevelPercent?.let { "$it%" } ?: "Tidak tersedia"}")
            appendLine("Status       : ${info.chargingStatus}")
            appendLine("Temperature  : ${info.batteryTempCelsius?.let { String.format(Locale.US, "%.1f °C", it) } ?: "Tidak tersedia"}")
            appendLine("Voltage      : ${info.batteryVoltageMv?.let { "$it mV" } ?: "Tidak tersedia"}")
            appendLine("Thermal      : ${info.thermalStatus}")
            appendLine()
            appendLine("[DISPLAY]")
            appendLine("Resolution   : ${info.screenResolution}")
            appendLine("Density      : ${info.pixelDensityDpi} dpi")
            appendLine("Refresh Rate : ${info.refreshRateHz}")
            appendLine("Screen Size  : ${info.displaySizeInches}")
        }
    }

    fun writePdfReport(info: DeviceHardwareInfo, outputStream: OutputStream) {
        val textLines = formatAsPlainText(info).lines()
        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val paint = Paint().apply {
            color = Color.BLACK
            textSize = 10.5f
            isAntiAlias = true
        }
        val titlePaint = Paint().apply {
            color = Color.rgb(15, 23, 42)
            textSize = 14f
            isFakeBoldText = true
            isAntiAlias = true
        }

        var pageNum = 1
        var y = 48f
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas: Canvas = page.canvas
        canvas.drawText("Optimust System Information Report", 40f, y, titlePaint)
        y += 24f

        for (line in textLines) {
            if (y > pageHeight - 40f) {
                pdf.finishPage(page)
                pageNum++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = 48f
            }
            canvas.drawText(line, 40f, y, paint)
            y += 15f
        }
        pdf.finishPage(page)
        pdf.writeTo(outputStream)
        pdf.close()
    }

    private fun readCpuHardwareName(): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val socModel = Build.SOC_MODEL
            val socMan = Build.SOC_MANUFACTURER
            if (!socModel.isNullOrBlank() && socModel != Build.UNKNOWN) {
                return listOf(socMan, socModel).filter { !it.isNullOrBlank() && it != Build.UNKNOWN }
                    .joinToString(" ")
            }
        }
        val fromProc = runCatching {
            val f = File("/proc/cpuinfo")
            if (!f.canRead()) return@runCatching null
            f.readLines().firstOrNull {
                it.startsWith("Hardware", ignoreCase = true) ||
                    it.startsWith("model name", ignoreCase = true)
            }?.substringAfter(':')?.trim()
        }.getOrNull()
        return fromProc?.takeIf { it.isNotBlank() } ?: "Tidak tersedia"
    }

    private fun readCpuFrequencies(): String {
        val cores = Runtime.getRuntime().availableProcessors().coerceIn(1, 16)
        val freqs = (0 until cores).mapNotNull { idx ->
            runCatching {
                val cur = File("/sys/devices/system/cpu/cpu$idx/cpufreq/scaling_cur_freq")
                if (cur.canRead()) {
                    val khz = cur.readText().trim().toLongOrNull()
                    if (khz != null) "C$idx: ${khz / 1000} MHz" else null
                } else null
            }.getOrNull()
        }
        return if (freqs.isNotEmpty()) freqs.joinToString(" · ") else "Tidak tersedia"
    }

    private data class GpuInfo(
        val vendor: String,
        val renderer: String,
        val glVersion: String,
        val driverInfo: String
    )

    private fun readGpuInfo(): GpuInfo {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val configGlEs = am.deviceConfigurationInfo.glEsVersion

        return runCatching {
            val egl = EGLContext.getEGL() as EGL10
            val display = egl.eglGetDisplay(EGL10.EGL_DEFAULT_DISPLAY)
            val version = IntArray(2)
            egl.eglInitialize(display, version)

            val configSpec = intArrayOf(
                EGL10.EGL_RENDERABLE_TYPE, 4,
                EGL10.EGL_RED_SIZE, 8,
                EGL10.EGL_GREEN_SIZE, 8,
                EGL10.EGL_BLUE_SIZE, 8,
                EGL10.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfig = IntArray(1)
            egl.eglChooseConfig(display, configSpec, configs, 1, numConfig)
            val config = configs[0] ?: return@runCatching GpuInfo(
                vendor = "Tidak tersedia",
                renderer = "Tidak tersedia",
                glVersion = configGlEs,
                driverInfo = "Tidak tersedia"
            )

            val ctx = egl.eglCreateContext(
                display, config, EGL10.EGL_NO_CONTEXT,
                intArrayOf(0x3098, 2, EGL10.EGL_NONE)
            )
            val surf = egl.eglCreatePbufferSurface(
                display, config,
                intArrayOf(EGL10.EGL_WIDTH, 1, EGL10.EGL_HEIGHT, 1, EGL10.EGL_NONE)
            )
            egl.eglMakeCurrent(display, surf, surf, ctx)

            val vendor = GLES20.glGetString(GLES20.GL_VENDOR) ?: "Tidak tersedia"
            val renderer = GLES20.glGetString(GLES20.GL_RENDERER) ?: "Tidak tersedia"
            val glVer = GLES20.glGetString(GLES20.GL_VERSION) ?: configGlEs

            egl.eglMakeCurrent(display, EGL10.EGL_NO_SURFACE, EGL10.EGL_NO_SURFACE, EGL10.EGL_NO_CONTEXT)
            egl.eglDestroySurface(display, surf)
            egl.eglDestroyContext(display, ctx)
            egl.eglTerminate(display)

            GpuInfo(
                vendor = vendor,
                renderer = renderer,
                glVersion = configGlEs,
                driverInfo = glVer
            )
        }.getOrElse {
            GpuInfo(
                vendor = "Tidak tersedia",
                renderer = "Tidak tersedia",
                glVersion = configGlEs,
                driverInfo = "Tidak tersedia"
            )
        }
    }

    private fun readVulkanSupport(): String {
        val pm = context.packageManager
        val feature = pm.systemAvailableFeatures.firstOrNull {
            it.name == PackageManager.FEATURE_VULKAN_HARDWARE_VERSION
        } ?: return "Tidak tersedia"
        val ver = feature.version
        val major = (ver ushr 22)
        val minor = (ver ushr 12) and 0x3FF
        val patch = ver and 0xFFF
        return "Didukung (v$major.$minor.$patch)"
    }

    private fun readKernelVersion(): String {
        val procVer = runCatching {
            val f = File("/proc/version")
            if (f.canRead()) f.readText().trim() else null
        }.getOrNull()
        return procVer ?: System.getProperty("os.version") ?: "Tidak tersedia"
    }

    private fun readOneUiVersion(): String {
        return runCatching {
            val sysProps = Class.forName("android.os.SystemProperties")
            val getInt = sysProps.getMethod("getInt", String::class.java, Int::class.javaPrimitiveType)
            val semInt = getInt.invoke(null, "ro.build.version.sem_platform_int", -1) as Int
            if (semInt <= 0) {
                "Tidak tersedia"
            } else {
                val major = (semInt - 90000) / 10000
                val minor = ((semInt - 90000) % 10000) / 100
                if (major >= 1) "One UI $major.$minor" else "SEM $semInt"
            }
        }.getOrDefault("Tidak tersedia")
    }

    private data class BatterySnapshot(
        val level: Int?,
        val chargingStatus: String,
        val tempCelsius: Float?,
        val voltageMv: Int?
    )

    private fun readBatteryInfo(): BatterySnapshot {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?: return BatterySnapshot(null, "Tidak tersedia", null, null)

        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt() else null

        val statusInt = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val pluggedInt = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val statusLabel = when (statusInt) {
            BatteryManager.BATTERY_STATUS_CHARGING -> {
                val source = when (pluggedInt) {
                    BatteryManager.BATTERY_PLUGGED_AC -> "AC"
                    BatteryManager.BATTERY_PLUGGED_USB -> "USB"
                    BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
                    else -> "Charger"
                }
                "Mengisi daya ($source)"
            }
            BatteryManager.BATTERY_STATUS_FULL -> "Penuh"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Tidak mengisi (Baterai)"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Tidak mengisi"
            else -> "Tidak tersedia"
        }

        val tempRaw = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        val tempC = if (tempRaw != Int.MIN_VALUE) tempRaw / 10f else null

        val voltRaw = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, Int.MIN_VALUE)
        val voltMv = if (voltRaw > 0) voltRaw else null

        return BatterySnapshot(pct, statusLabel, tempC, voltMv)
    }

    private fun readThermalStatus(): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return "Tidak tersedia (memerlukan Android 10+)"
        }
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return when (pm.currentThermalStatus) {
            PowerManager.THERMAL_STATUS_NONE -> "Normal (None)"
            PowerManager.THERMAL_STATUS_LIGHT -> "Hangat Ringan (Light)"
            PowerManager.THERMAL_STATUS_MODERATE -> "Sedang (Moderate)"
            PowerManager.THERMAL_STATUS_SEVERE -> "Tinggi (Severe)"
            PowerManager.THERMAL_STATUS_CRITICAL -> "Kritis (Critical)"
            PowerManager.THERMAL_STATUS_EMERGENCY -> "Darurat (Emergency)"
            PowerManager.THERMAL_STATUS_SHUTDOWN -> "Thermal Shutdown"
            else -> "Tidak tersedia"
        }
    }

    private data class DisplaySnapshot(
        val resolution: String,
        val dpi: Int,
        val refreshRate: String,
        val sizeInches: String
    )

    private fun readDisplayInfo(): DisplaySnapshot {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val display = dm.getDisplay(Display.DEFAULT_DISPLAY)
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        display?.getRealMetrics(metrics)

        val w = metrics.widthPixels
        val h = metrics.heightPixels
        val dpi = metrics.densityDpi
        val rate = display?.refreshRate?.let { "${String.format(Locale.US, "%.0f", it)} Hz" } ?: "Tidak tersedia"
        val inches = if (metrics.xdpi > 0 && metrics.ydpi > 0) {
            val wi = w / metrics.xdpi
            val hi = h / metrics.ydpi
            val diag = sqrt((wi * wi + hi * hi).toDouble())
            "${String.format(Locale.US, "%.1f", diag)} inci"
        } else {
            "Tidak tersedia"
        }

        return DisplaySnapshot(
            resolution = if (w > 0 && h > 0) "${w} × ${h} px" else "Tidak tersedia",
            dpi = dpi,
            refreshRate = rate,
            sizeInches = inches
        )
    }
}

object FormatUtils {
    fun formatBytes(bytes: Long): String {
        if (bytes < 0L) return "Tidak tersedia"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
            bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
            bytes >= kb -> String.format(Locale.US, "%.1f KB", bytes / kb)
            else -> "$bytes B"
        }
    }
}
