package com.harissabtulibur.optimust.system

import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import android.os.storage.StorageVolume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

enum class StorageMediaType(val label: String) {
    INTERNAL("Internal Storage"),
    SD_CARD("SD Card"),
    USB_DRIVE("USB Drive"),
    EXTERNAL_SSD("External SSD / Storage"),
    OTHER("Volume Penyimpanan Lainnya")
}

data class StorageVolumeReport(
    val id: String,
    val label: String,
    val mediaType: StorageMediaType,
    val reportedTotalBytes: Long?,
    val usedBytes: Long?,
    val availableBytes: Long?,
    val usedPercent: Float?,
    val filesystemType: String,
    val mountState: String,
    val isReadOnly: Boolean?,
    val isRemovable: Boolean,
    val isPrimary: Boolean,
    val uuid: String?,
    val mountPath: String?,
    val capacityNote: String
)

data class DiagnosticFinding(
    val volumeLabel: String,
    val severity: String, // "INFO", "WARNING", "ERROR"
    val code: String,
    val message: String
)

class StorageCenterEngine(private val context: Context) {

    suspend fun inspectAllVolumes(): List<StorageVolumeReport> = withContext(Dispatchers.IO) {
        val sm = context.getSystemService(Context.STORAGE_SERVICE) as StorageManager
        val volumes = sm.storageVolumes
        val mounts = readProcMounts()

        if (volumes.isEmpty()) {
            val internalStat = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
            return@withContext listOfNotNull(
                internalStat?.let { stat ->
                    val total = stat.totalBytes
                    val avail = stat.availableBytes
                    val used = (total - avail).coerceAtLeast(0L)
                    StorageVolumeReport(
                        id = "internal_fallback",
                        label = "Penyimpanan Internal",
                        mediaType = StorageMediaType.INTERNAL,
                        reportedTotalBytes = total,
                        usedBytes = used,
                        availableBytes = avail,
                        usedPercent = ((used.toDouble() / total.coerceAtLeast(1L)) * 100.0).toFloat(),
                        filesystemType = "Tidak tersedia",
                        mountState = Environment.getExternalStorageState(),
                        isReadOnly = false,
                        isRemovable = false,
                        isPrimary = true,
                        uuid = null,
                        mountPath = Environment.getDataDirectory().path,
                        capacityNote = "Kapasitas yang dilaporkan oleh StatFs Android (bukan ukuran chip fisik mentah)."
                    )
                }
            )
        }

        volumes.mapIndexed { index, vol ->
            buildVolumeReport(index, vol, mounts)
        }
    }

    suspend fun runDiagnostics(volumes: List<StorageVolumeReport>): List<DiagnosticFinding> =
        withContext(Dispatchers.Default) {
            val findings = mutableListOf<DiagnosticFinding>()
            if (volumes.isEmpty()) {
                findings += DiagnosticFinding(
                    volumeLabel = "Sistem",
                    severity = "WARNING",
                    code = "NO_VOLUMES",
                    message = "Tidak ada volume penyimpanan yang terbaca dari StorageManager."
                )
                return@withContext findings
            }

            volumes.forEach { vol ->
                val state = vol.mountState
                if (state == Environment.MEDIA_UNMOUNTED ||
                    state == Environment.MEDIA_REMOVED ||
                    state == Environment.MEDIA_BAD_REMOVAL
                ) {
                    findings += DiagnosticFinding(
                        volumeLabel = vol.label,
                        severity = "WARNING",
                        code = "DISCONNECTED",
                        message = "Media penyimpanan terputus atau tidak terpasang (state: $state)."
                    )
                } else if (state == Environment.MEDIA_UNMOUNTABLE || state == Environment.MEDIA_NOFS) {
                    findings += DiagnosticFinding(
                        volumeLabel = vol.label,
                        severity = "ERROR",
                        code = "UNRECOGNIZED_FS",
                        message = "Filesystem tidak dapat dikenali atau volume gagal di-mount (state: $state)."
                    )
                }

                if (vol.isReadOnly == true) {
                    findings += DiagnosticFinding(
                        volumeLabel = vol.label,
                        severity = "WARNING",
                        code = "READ_ONLY",
                        message = "Volume berada dalam mode hanya-baca (Read-Only)."
                    )
                }

                val pct = vol.usedPercent
                if (pct != null && pct >= 90f) {
                    findings += DiagnosticFinding(
                        volumeLabel = vol.label,
                        severity = "WARNING",
                        code = "NEARLY_FULL",
                        message = "Kapasitas hampir penuh (${pct.toInt()}% terpakai). Ruang bebas rendah dapat memperlambat I/O tablet."
                    )
                }

                if (vol.reportedTotalBytes == null || vol.availableBytes == null) {
                    findings += DiagnosticFinding(
                        volumeLabel = vol.label,
                        severity = "INFO",
                        code = "UNREADABLE_STATS",
                        message = "Statistik kapasitas volume tidak dapat dibaca langsung; pilih folder melalui SAF untuk akses."
                    )
                } else if (vol.availableBytes > vol.reportedTotalBytes || vol.usedBytes != null && vol.usedBytes < 0) {
                    findings += DiagnosticFinding(
                        volumeLabel = vol.label,
                        severity = "ERROR",
                        code = "INCONSISTENT_CAPACITY",
                        message = "Terdeteksi ketidakkonsistenan antara total kapasitas dan ruang tersedia yang dilaporkan sistem."
                    )
                }
            }

            if (findings.isEmpty()) {
                findings += DiagnosticFinding(
                    volumeLabel = "Semua Volume",
                    severity = "INFO",
                    code = "NOMINAL",
                    message = "Tidak ditemukan kesalahan mount, status read-only, atau kapasitas penuh yang terdeteksi oleh API Android."
                )
            }
            findings
        }

    private fun buildVolumeReport(
        index: Int,
        vol: StorageVolume,
        mounts: Map<String, MountEntry>
    ): StorageVolumeReport {
        val desc = vol.getDescription(context) ?: "Volume ${index + 1}"
        val dirPath = resolveVolumeDirectory(vol)
        val stat = dirPath?.let { path ->
            runCatching { StatFs(path) }.getOrNull()
        }

        val total = stat?.totalBytes
        val avail = stat?.availableBytes
        val used = if (total != null && avail != null) (total - avail).coerceAtLeast(0L) else null
        val pct = if (total != null && total > 0L && used != null) {
            ((used.toDouble() / total.toDouble()) * 100.0).toFloat()
        } else null

        val mountEntry = dirPath?.let { path ->
            mounts.entries.firstOrNull { path.startsWith(it.key) }?.value
        }

        val mediaType = classifyMediaType(vol, desc, dirPath)
        val state = vol.state
        val readOnly = when {
            state == Environment.MEDIA_MOUNTED_READ_ONLY -> true
            mountEntry?.isReadOnly == true -> true
            state == Environment.MEDIA_MOUNTED -> false
            else -> null
        }

        return StorageVolumeReport(
            id = vol.uuid ?: "${mediaType.name}_$index",
            label = desc,
            mediaType = mediaType,
            reportedTotalBytes = total,
            usedBytes = used,
            availableBytes = avail,
            usedPercent = pct,
            filesystemType = mountEntry?.fsType ?: "Tidak tersedia",
            mountState = state,
            isReadOnly = readOnly,
            isRemovable = vol.isRemovable,
            isPrimary = vol.isPrimary,
            uuid = vol.uuid,
            mountPath = dirPath,
            capacityNote = "Kapasitas di atas adalah nilai yang dilaporkan oleh sistem/controller, bukan pembuktian kapasitas fisik NAND sebenarnya."
        )
    }

    private fun resolveVolumeDirectory(vol: StorageVolume): String? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val dir = vol.directory
            if (dir != null && dir.exists()) return dir.absolutePath
        }
        if (vol.isPrimary) {
            return Environment.getExternalStorageDirectory().absolutePath
        }
        val uuid = vol.uuid ?: return null
        val candidate = File("/storage/$uuid")
        return if (candidate.exists()) candidate.absolutePath else null
    }

    private fun classifyMediaType(
        vol: StorageVolume,
        description: String,
        path: String?
    ): StorageMediaType {
        if (vol.isPrimary && !vol.isRemovable) return StorageMediaType.INTERNAL
        val combined = "$description ${path.orEmpty()}".lowercase()
        return when {
            combined.contains("ssd") -> StorageMediaType.EXTERNAL_SSD
            combined.contains("usb") || combined.contains("otg") || combined.contains("flash") ->
                StorageMediaType.USB_DRIVE
            combined.contains("sd") || vol.isRemovable -> StorageMediaType.SD_CARD
            else -> StorageMediaType.OTHER
        }
    }

    private data class MountEntry(val fsType: String, val isReadOnly: Boolean)

    private fun readProcMounts(): Map<String, MountEntry> {
        val result = mutableMapOf<String, MountEntry>()
        runCatching {
            val file = File("/proc/mounts")
            if (!file.canRead()) return result
            file.forEachLine { line ->
                val parts = line.split(" ")
                if (parts.size >= 4) {
                    val mountPoint = parts[1]
                    val fsType = parts[2]
                    val options = parts[3].split(",")
                    result[mountPoint] = MountEntry(
                        fsType = fsType,
                        isReadOnly = "ro" in options
                    )
                }
            }
        }
        return result
    }
}
