package com.harissabtulibur.optimust.system

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class RamTelemetry(
    val totalBytes: Long,
    val availableBytes: Long,
    val usedBytes: Long,
    val usedPercent: Float,
    val cachedBytes: Long?,
    val buffersBytes: Long?,
    val swapTotalBytes: Long?,
    val swapUsedBytes: Long?,
    val zramDiskSizeBytes: Long?,
    val zramOriginalDataBytes: Long?,
    val zramCompressedDataBytes: Long?,
    val lowMemory: Boolean,
    val thresholdBytes: Long,
    val memoryPressureLabel: String,
    val meminfoReadable: Boolean
)

data class MemoryMapSegment(
    val category: String,
    val bytes: Long?,
    val isEstimate: Boolean,
    val sourceNote: String
)

data class CpuSample(
    val usagePercent: Float?,
    val statusNote: String
)

class RamMonitorEngine(private val context: Context) {

    private var lastTotalCpuTicks: Long? = null
    private var lastIdleCpuTicks: Long? = null

    suspend fun readRamTelemetry(): RamTelemetry = withContext(Dispatchers.IO) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)

        val total = memInfo.totalMem.coerceAtLeast(1L)
        val avail = memInfo.availMem.coerceIn(0L, total)
        val used = (total - avail).coerceAtLeast(0L)
        val usedPercent = ((used.toDouble() / total.toDouble()) * 100.0).toFloat()

        val procMem = parseProcMemInfo()
        val zram = parseZramStats()

        val pressure = determineMemoryPressure(am, memInfo, usedPercent)

        RamTelemetry(
            totalBytes = total,
            availableBytes = avail,
            usedBytes = used,
            usedPercent = usedPercent,
            cachedBytes = procMem["Cached"],
            buffersBytes = procMem["Buffers"],
            swapTotalBytes = procMem["SwapTotal"],
            swapUsedBytes = procMem["SwapTotal"]?.let { sTotal ->
                procMem["SwapFree"]?.let { sFree -> (sTotal - sFree).coerceAtLeast(0L) }
            },
            zramDiskSizeBytes = zram.diskSizeBytes,
            zramOriginalDataBytes = zram.origDataBytes,
            zramCompressedDataBytes = zram.comprDataBytes,
            lowMemory = memInfo.lowMemory,
            thresholdBytes = memInfo.threshold,
            memoryPressureLabel = pressure,
            meminfoReadable = procMem.isNotEmpty()
        )
    }

    suspend fun buildMemoryMap(
        telemetry: RamTelemetry,
        foregroundBytesKnown: Long?,
        backgroundBytesKnown: Long?
    ): List<MemoryMapSegment> = withContext(Dispatchers.Default) {
        val cached = telemetry.cachedBytes
        val buffers = telemetry.buffersBytes
        val avail = telemetry.availableBytes

        // Only compute residual estimates transparently and mark them explicitly as estimates.
        val knownAppSum = (foregroundBytesKnown ?: 0L) + (backgroundBytesKnown ?: 0L)
        val kernelAndSystemEstimate = (telemetry.usedBytes - knownAppSum - (cached ?: 0L))
            .coerceAtLeast(0L)

        listOf(
            MemoryMapSegment(
                category = "System & Kernel",
                bytes = kernelAndSystemEstimate,
                isEstimate = true,
                sourceNote = "Estimasi sisa ruang aktif kernel/OS di luar proses terukur dan cache."
            ),
            MemoryMapSegment(
                category = "Foreground Applications",
                bytes = foregroundBytesKnown,
                isEstimate = foregroundBytesKnown == null,
                sourceNote = if (foregroundBytesKnown != null) {
                    "Diukur dari PSS proses foreground via Shizuku/ActivityManager."
                } else {
                    "Tidak tersedia tanpa izin inspeksi proses (Shizuku)."
                }
            ),
            MemoryMapSegment(
                category = "Background Applications",
                bytes = backgroundBytesKnown,
                isEstimate = backgroundBytesKnown == null,
                sourceNote = if (backgroundBytesKnown != null) {
                    "Diukur dari PSS aplikasi background yang terdeteksi."
                } else {
                    "Tidak tersedia tanpa izin inspeksi proses (Shizuku)."
                }
            ),
            MemoryMapSegment(
                category = "Cached Processes & Page Cache",
                bytes = cached,
                isEstimate = false,
                sourceNote = if (cached != null) {
                    "Dibaca langsung dari /proc/meminfo (Cached)."
                } else {
                    "Tidak tersedia (akses /proc/meminfo dibatasi perangkat)."
                }
            ),
            MemoryMapSegment(
                category = "Kernel Buffers",
                bytes = buffers,
                isEstimate = false,
                sourceNote = if (buffers != null) {
                    "Dibaca dari /proc/meminfo (Buffers)."
                } else {
                    "Tidak tersedia pada perangkat ini."
                }
            ),
            MemoryMapSegment(
                category = "Available Memory",
                bytes = avail,
                isEstimate = false,
                sourceNote = "Dilaporkan langsung oleh ActivityManager.MemoryInfo.availMem."
            )
        )
    }

    suspend fun sampleCpuUsage(): CpuSample = withContext(Dispatchers.IO) {
        val line = runCatching {
            File("/proc/stat").bufferedReader().use { it.readLine() }
        }.getOrNull()

        if (line.isNullOrBlank() || !line.startsWith("cpu ")) {
            return@withContext CpuSample(
                usagePercent = null,
                statusNote = "Tidak tersedia (akses /proc/stat dibatasi SELinux pada Android ${Build.VERSION.RELEASE})."
            )
        }

        val parsed = parseProcStatLine(line) ?: return@withContext CpuSample(
            usagePercent = null,
            statusNote = "Format /proc/stat tidak dapat dibaca."
        )

        val prevTotal = lastTotalCpuTicks
        val prevIdle = lastIdleCpuTicks
        lastTotalCpuTicks = parsed.first
        lastIdleCpuTicks = parsed.second

        if (prevTotal == null || prevIdle == null) {
            return@withContext CpuSample(
                usagePercent = null,
                statusNote = "Menunggu sampel kedua untuk menghitung delta CPU."
            )
        }

        val totalDelta = (parsed.first - prevTotal).coerceAtLeast(1L)
        val idleDelta = (parsed.second - prevIdle).coerceIn(0L, totalDelta)
        val busyPercent = (((totalDelta - idleDelta).toDouble() / totalDelta.toDouble()) * 100.0).toFloat()
        CpuSample(
            usagePercent = busyPercent.coerceIn(0f, 100f),
            statusNote = "Dihitung dari delta /proc/stat."
        )
    }

    internal fun parseProcStatLine(line: String): Pair<Long, Long>? {
        val parts = line.trim().split(Regex("\\s+")).drop(1)
        if (parts.size < 4) return null
        val nums = parts.mapNotNull { it.toLongOrNull() }
        if (nums.size < 4) return null
        val idle = nums[3] + (nums.getOrNull(4) ?: 0L)
        val total = nums.sum()
        return total to idle
    }

    internal fun parseProcMemInfoText(raw: String): Map<String, Long> {
        val result = mutableMapOf<String, Long>()
        raw.lineSequence().forEach { line ->
            val idx = line.indexOf(':')
            if (idx > 0) {
                val key = line.substring(0, idx).trim()
                val valueKb = line.substring(idx + 1)
                    .trim()
                    .split(Regex("\\s+"))
                    .firstOrNull()
                    ?.toLongOrNull()
                if (valueKb != null) {
                    result[key] = valueKb * 1024L
                }
            }
        }
        return result
    }

    private fun parseProcMemInfo(): Map<String, Long> {
        return runCatching {
            val file = File("/proc/meminfo")
            if (!file.canRead()) return emptyMap()
            parseProcMemInfoText(file.readText())
        }.getOrDefault(emptyMap())
    }

    private data class ZramStats(
        val diskSizeBytes: Long? = null,
        val origDataBytes: Long? = null,
        val comprDataBytes: Long? = null
    )

    private fun parseZramStats(): ZramStats {
        val diskSize = runCatching {
            val f = File("/sys/block/zram0/disksize")
            if (f.canRead()) f.readText().trim().toLongOrNull() else null
        }.getOrNull()

        val mmStat = runCatching {
            val f = File("/sys/block/zram0/mm_stat")
            if (f.canRead()) f.readText().trim().split(Regex("\\s+")) else null
        }.getOrNull()

        val orig = mmStat?.getOrNull(0)?.toLongOrNull()
        val compr = mmStat?.getOrNull(1)?.toLongOrNull()
        return ZramStats(diskSize, orig, compr)
    }

    private fun determineMemoryPressure(
        am: ActivityManager,
        memInfo: ActivityManager.MemoryInfo,
        usedPercent: Float
    ): String {
        if (memInfo.lowMemory) return "Tinggi (Low Memory Flag Aktif)"
        val runningState = ActivityManager.RunningAppProcessInfo()
        ActivityManager.getMyMemoryState(runningState)
        return when {
            runningState.lastTrimLevel >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ->
                "Kritis (TRIM_MEMORY_RUNNING_CRITICAL)"
            runningState.lastTrimLevel >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ->
                "Sedang-Tinggi (TRIM_MEMORY_RUNNING_LOW)"
            usedPercent >= 88f -> "Tinggi (${usedPercent.toInt()}% terpakai)"
            usedPercent >= 75f -> "Sedang (${usedPercent.toInt()}% terpakai)"
            else -> "Normal (${usedPercent.toInt()}% terpakai)"
        }
    }
}
