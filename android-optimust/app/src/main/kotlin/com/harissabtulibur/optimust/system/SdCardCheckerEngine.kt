package com.harissabtulibur.optimust.system

import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.util.zip.CRC32
import kotlin.random.Random

enum class MetadataCheckStatus(val label: String) {
    READABLE("Informasi terbaca"),
    INCONSISTENCY_DETECTED("Ada indikasi ketidaksesuaian"),
    UNVERIFIABLE("Belum dapat diverifikasi")
}

data class SdMetadataCheckResult(
    val volumeLabel: String,
    val reportedTotalBytes: Long?,
    val availableBytes: Long?,
    val usedBytes: Long?,
    val filesystem: String,
    val mountState: String,
    val isRemovable: Boolean,
    val isReadOnly: Boolean?,
    val uuid: String?,
    val status: MetadataCheckStatus,
    val findings: List<String>,
    val mandatoryDisclaimer: String =
        "Metadata hanya menunjukkan kapasitas yang dilaporkan kartu dan sistem operasi. Kartu SD palsu dapat melaporkan kapasitas 128 GB meskipun kapasitas flash fisiknya jauh lebih kecil. Karena itu, pemeriksaan metadata tidak dapat membuktikan keaslian kapasitas kartu."
)

enum class SdReadWriteMode(val label: String, val maxTargetBytes: Long, val description: String) {
    QUICK(
        label = "Quick Test",
        maxTargetBytes = 256L * 1024L * 1024L,
        description = "Menguji hingga 256 MB ruang kosong untuk mendeteksi kegagalan dasar dengan cepat."
    ),
    STANDARD(
        label = "Standard Test",
        maxTargetBytes = 1024L * 1024L * 1024L,
        description = "Menguji hingga 1 GB ruang kosong secara bertahap dengan verifikasi blok."
    ),
    FULL(
        label = "Full Test",
        maxTargetBytes = Long.MAX_VALUE,
        description = "Full Test membutuhkan waktu lebih lama dan dapat menggunakan sebagian besar ruang kosong yang dipilih (maksimal sesuai batas aman yang disetujui pengguna)."
    )
}

enum class SdTestOutcomeStatus(val label: String) {
    PASS("PASS"),
    WARNING("WARNING"),
    FAIL("FAIL")
}

data class SdReadWriteProgress(
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val phase: String = "",
    val blocksCompleted: Int = 0,
    val blocksTotal: Int = 0,
    val bytesProcessed: Long = 0L,
    val targetBytes: Long = 0L,
    val currentWriteSpeedMb: Double = 0.0,
    val currentReadSpeedMb: Double = 0.0
)

data class SdReadWriteResult(
    val volumeLabel: String,
    val mode: SdReadWriteMode,
    val reportedTotalBytes: Long,
    val testedTargetBytes: Long,
    val writtenBytes: Long,
    val readBytes: Long,
    val verifiedBytes: Long,
    val blocksPassed: Int,
    val blocksFailed: Int,
    val dataMismatchCount: Int,
    val writeSpeedMbPerSec: Double,
    val readSpeedMbPerSec: Double,
    val durationMillis: Long,
    val status: SdTestOutcomeStatus,
    val safRootUri: Uri?,
    val testFolderUri: Uri?,
    val createdTestFiles: List<Uri>,
    val safLimitationNote: String,
    val conclusion: String
)

class SdCardCheckerEngine(private val context: Context) {

    companion object {
        const val TEST_FOLDER_NAME = "Optimust_Capacity_Test"
        const val TEST_FILE_PREFIX = "optimust_rw_test_block_"
        const val TEST_FILE_SUFFIX = ".optbin"
        private val MAGIC_HEADER = byteArrayOf(0x4F, 0x50, 0x54, 0x4D, 0x53, 0x44, 0x30, 0x31) // "OPTMSD01"
        private const val CHUNK_SIZE_BYTES = 512 * 1024 // 512 KB streaming buffer for 4 GB RAM
        private const val BLOCK_FILE_SIZE_BYTES = 16L * 1024L * 1024L // 16 MB per test file
    }

    private val _progress = MutableStateFlow(SdReadWriteProgress())
    val progress: StateFlow<SdReadWriteProgress> = _progress.asStateFlow()

    @Volatile
    private var pauseRequested = false

    @Volatile
    private var cancelRequested = false

    fun requestPause() {
        pauseRequested = true
        _progress.value = _progress.value.copy(isPaused = true, phase = "Dijeda oleh pengguna")
    }

    fun requestResume() {
        pauseRequested = false
        _progress.value = _progress.value.copy(isPaused = false)
    }

    fun requestCancel() {
        cancelRequested = true
        pauseRequested = false
    }

    /**
     * OPSI A — QUICK METADATA CHECK (STRICTLY READ-ONLY)
     * Never writes, never creates files, never deletes, never formats.
     */
    suspend fun runQuickMetadataCheck(
        volume: StorageVolumeReport?,
        safTreeUri: Uri? = null
    ): SdMetadataCheckResult = withContext(Dispatchers.IO) {
        if (volume == null) {
            return@withContext SdMetadataCheckResult(
                volumeLabel = "Tidak ada kartu SD terdeteksi",
                reportedTotalBytes = null,
                availableBytes = null,
                usedBytes = null,
                filesystem = "Tidak tersedia",
                mountState = Environment.MEDIA_REMOVED,
                isRemovable = true,
                isReadOnly = null,
                uuid = null,
                status = MetadataCheckStatus.UNVERIFIABLE,
                findings = listOf("Tidak ditemukan volume SD card yang terpasang di sistem.")
            )
        }

        // Read-only SAF inspection if user supplied a SAF tree URI
        val safDocName = safTreeUri?.let { uri ->
            runCatching { DocumentFile.fromTreeUri(context, uri)?.name }.getOrNull()
        }

        val findings = mutableListOf<String>()
        val total = volume.reportedTotalBytes
        val avail = volume.availableBytes
        val used = volume.usedBytes

        var inconsistency = false
        if (total == null || avail == null) {
            findings += "Statistik kapasitas volume belum dapat dibaca oleh StatFs."
        } else {
            if (avail > total) {
                inconsistency = true
                findings += "Ruang tersedia (${FormatUtils.formatBytes(avail)}) melebihi total kapasitas yang dilaporkan (${FormatUtils.formatBytes(total)})."
            }
            if (used != null && used < 0L) {
                inconsistency = true
                findings += "Nilai kapasitas terpakai bernilai negatif."
            }
            if (volume.isRemovable && total > 2L * 1024L * 1024L * 1024L * 1024L) {
                inconsistency = true
                findings += "Kapasitas yang dilaporkan (${FormatUtils.formatBytes(total)}) melebihi batas wajar SDXC (>2 TB)."
            }
        }

        if (volume.mountState != Environment.MEDIA_MOUNTED && volume.mountState != Environment.MEDIA_MOUNTED_READ_ONLY) {
            findings += "Status mount saat ini: ${volume.mountState}."
        }
        if (safDocName != null) {
            findings += "Folder SAF terbaca dalam mode baca-saja: $safDocName."
        }
        if (findings.isEmpty()) {
            findings += "Semua metadata sistem terbaca konsisten tanpa melakukan penulisan ke kartu SD."
        }

        val status = when {
            inconsistency -> MetadataCheckStatus.INCONSISTENCY_DETECTED
            total == null || avail == null || volume.mountState != Environment.MEDIA_MOUNTED ->
                MetadataCheckStatus.UNVERIFIABLE
            else -> MetadataCheckStatus.READABLE
        }

        SdMetadataCheckResult(
            volumeLabel = volume.label,
            reportedTotalBytes = total,
            availableBytes = avail,
            usedBytes = used,
            filesystem = volume.filesystemType,
            mountState = volume.mountState,
            isRemovable = volume.isRemovable,
            isReadOnly = volume.isReadOnly,
            uuid = volume.uuid,
            status = status,
            findings = findings
        )
    }

    /**
     * OPSI B — REAL CAPACITY READ-WRITE TEST
     * Must ONLY be called after the user checks consent and taps "Saya Mengerti, Lanjutkan".
     */
    suspend fun runRealCapacityTest(
        userConfirmedConsent: Boolean,
        safRootUri: Uri,
        volume: StorageVolumeReport,
        mode: SdReadWriteMode,
        approvedMaxBytes: Long
    ): Result<SdReadWriteResult> = withContext(Dispatchers.IO) {
        if (!userConfirmedConsent) {
            return@withContext Result.failure(
                IllegalStateException("Persetujuan pengguna wajib dicentang sebelum memulai tes baca-tulis.")
            )
        }

        val rootDoc = DocumentFile.fromTreeUri(context, safRootUri)
            ?: return@withContext Result.failure(
                IllegalStateException("Izin folder SAF tidak valid atau ditolak.")
            )

        if (!rootDoc.canWrite()) {
            return@withContext Result.failure(
                IllegalStateException("Media tidak dapat ditulis (Read-Only atau izin SAF ditolak).")
            )
        }

        val freeBytes = volume.availableBytes ?: 0L
        val safeFreeCap = (freeBytes - 64L * 1024L * 1024L).coerceAtLeast(0L) // Keep 64 MB safety headroom
        val requestedBytes = minOf(mode.maxTargetBytes, approvedMaxBytes, safeFreeCap)
        if (requestedBytes < 16L * 1024L * 1024L) {
            return@withContext Result.failure(
                IllegalStateException("Ruang kosong pada kartu SD tidak mencukupi (minimum 80 MB ruang kosong diperlukan agar aman).")
            )
        }

        // Dedicated Optimust test folder — never overwrites user directories or personal files
        val testDir = rootDoc.findFile(TEST_FOLDER_NAME)?.takeIf { it.isDirectory }
            ?: rootDoc.createDirectory(TEST_FOLDER_NAME)
            ?: return@withContext Result.failure(
                IllegalStateException("Gagal membuat folder khusus $TEST_FOLDER_NAME pada kartu SD.")
            )

        pauseRequested = false
        cancelRequested = false

        val startTime = System.currentTimeMillis()
        val numBlocks = ((requestedBytes + BLOCK_FILE_SIZE_BYTES - 1) / BLOCK_FILE_SIZE_BYTES).toInt().coerceAtLeast(1)
        val createdUris = mutableListOf<Uri>()
        val blockHashes = mutableMapOf<Int, ByteArray>()
        val blockSizes = mutableMapOf<Int, Long>()
        val seedBase = System.currentTimeMillis()

        var writtenTotal = 0L
        var readTotal = 0L
        var verifiedTotal = 0L
        var blocksPassed = 0
        var blocksFailed = 0
        var mismatchCount = 0
        var writeElapsedMs = 0L
        var readElapsedMs = 0L

        try {
            _progress.value = SdReadWriteProgress(
                isRunning = true,
                phase = "Menulis blok data pseudorandom ke folder khusus Optimust...",
                blocksCompleted = 0,
                blocksTotal = numBlocks,
                targetBytes = requestedBytes
            )

            val buffer = ByteArray(CHUNK_SIZE_BYTES)
            // Phase 1: Streaming Write
            for (blockIndex in 0 until numBlocks) {
                while (pauseRequested && !cancelRequested) {
                    kotlinx.coroutines.delay(250)
                }
                if (cancelRequested) break
                currentCoroutineContext().ensureActive()

                val remaining = requestedBytes - writtenTotal
                if (remaining <= 0L) break
                val blockTargetSize = minOf(BLOCK_FILE_SIZE_BYTES, remaining)

                val uniqueName = "${TEST_FILE_PREFIX}${seedBase}_${blockIndex}$TEST_FILE_SUFFIX"
                if (testDir.findFile(uniqueName) != null) {
                    throw IllegalStateException("File tes sudah ada; dibatalkan untuk menghindari penimpaan file.")
                }

                val docFile = testDir.createFile("application/octet-stream", uniqueName)
                    ?: throw IllegalStateException("Gagal membuat file tes blok #$blockIndex (kemungkinan penyimpanan penuh atau kartu dilepas).")

                createdUris += docFile.uri
                val blockStart = System.currentTimeMillis()
                val digest = MessageDigest.getInstance("SHA-256")
                val prng = Random(seedBase + blockIndex.toLong())
                var blockWritten = 0L

                context.contentResolver.openOutputStream(docFile.uri, "w")?.use { out ->
                    // Write magic header + block index so Optimust can strictly verify file ownership before cleanup
                    out.write(MAGIC_HEADER)
                    digest.update(MAGIC_HEADER)
                    blockWritten += MAGIC_HEADER.size

                    while (blockWritten < blockTargetSize) {
                        if (cancelRequested) break
                        val toWrite = minOf(buffer.size.toLong(), blockTargetSize - blockWritten).toInt()
                        prng.nextBytes(buffer, 0, toWrite)
                        out.write(buffer, 0, toWrite)
                        digest.update(buffer, 0, toWrite)
                        blockWritten += toWrite
                    }
                    out.flush()
                } ?: throw IllegalStateException("Tidak dapat membuka OutputStream SAF untuk blok #$blockIndex.")

                writeElapsedMs += (System.currentTimeMillis() - blockStart).coerceAtLeast(1L)
                writtenTotal += blockWritten
                blockHashes[blockIndex] = digest.digest()
                blockSizes[blockIndex] = blockWritten

                val writeMbSec = (writtenTotal / (1024.0 * 1024.0)) / (writeElapsedMs / 1000.0).coerceAtLeast(0.01)
                _progress.value = _progress.value.copy(
                    blocksCompleted = blockIndex + 1,
                    bytesProcessed = writtenTotal,
                    currentWriteSpeedMb = writeMbSec
                )
            }

            // Phase 2: Streaming Read & Checksum Verification
            _progress.value = _progress.value.copy(
                phase = "Membaca ulang dan memverifikasi checksum SHA-256 tiap blok...",
                blocksCompleted = 0,
                blocksTotal = createdUris.size
            )

            for ((idx, fileUri) in createdUris.withIndex()) {
                while (pauseRequested && !cancelRequested) {
                    kotlinx.coroutines.delay(250)
                }
                if (cancelRequested) break
                currentCoroutineContext().ensureActive()

                val expectedHash = blockHashes[idx]
                val expectedSize = blockSizes[idx] ?: 0L
                val blockStart = System.currentTimeMillis()

                val readResult = runCatching {
                    val digest = MessageDigest.getInstance("SHA-256")
                    var bytesInBlock = 0L
                    context.contentResolver.openInputStream(fileUri)?.use { input ->
                        var read = input.read(buffer)
                        while (read != -1) {
                            digest.update(buffer, 0, read)
                            bytesInBlock += read
                            read = input.read(buffer)
                        }
                    } ?: throw IllegalStateException("InputStream SAF null.")

                    readTotal += bytesInBlock
                    val actualHash = digest.digest()
                    val matched = expectedHash != null &&
                        bytesInBlock == expectedSize &&
                        actualHash.contentEquals(expectedHash)
                    matched to bytesInBlock
                }

                readElapsedMs += (System.currentTimeMillis() - blockStart).coerceAtLeast(1L)
                readResult.onSuccess { (matched, bytesInBlock) ->
                    if (matched) {
                        blocksPassed++
                        verifiedTotal += bytesInBlock
                    } else {
                        blocksFailed++
                        mismatchCount++
                    }
                }.onFailure {
                    blocksFailed++
                }

                val readMbSec = (readTotal / (1024.0 * 1024.0)) / (readElapsedMs / 1000.0).coerceAtLeast(0.01)
                _progress.value = _progress.value.copy(
                    blocksCompleted = idx + 1,
                    bytesProcessed = readTotal,
                    currentReadSpeedMb = readMbSec
                )
            }

            val totalDuration = (System.currentTimeMillis() - startTime).coerceAtLeast(1L)
            val writeSpeed = (writtenTotal / (1024.0 * 1024.0)) / (writeElapsedMs / 1000.0).coerceAtLeast(0.01)
            val readSpeed = (readTotal / (1024.0 * 1024.0)) / (readElapsedMs / 1000.0).coerceAtLeast(0.01)
            val reportedTotal = volume.reportedTotalBytes ?: 0L

            val outcome = when {
                mismatchCount > 0 || blocksFailed > 0 -> SdTestOutcomeStatus.FAIL
                cancelRequested || (reportedTotal > 0L && verifiedTotal < (reportedTotal * 0.85)) ->
                    SdTestOutcomeStatus.WARNING
                else -> SdTestOutcomeStatus.PASS
            }

            val conclusion = when (outcome) {
                SdTestOutcomeStatus.PASS ->
                    "Seluruh area yang diuji (${FormatUtils.formatBytes(verifiedTotal)}) berhasil ditulis, dibaca ulang, dan lolos verifikasi SHA-256 tanpa mismatch."
                SdTestOutcomeStatus.WARNING ->
                    "Pengujian selesai parsial (${FormatUtils.formatBytes(verifiedTotal)} dari kapasitas dilaporkan ${FormatUtils.formatBytes(reportedTotal)}). Jangan menyatakan kartu 100% asli jika baru sebagian kapasitas yang diuji."
                SdTestOutcomeStatus.FAIL ->
                    "Ditemukan $mismatchCount ketidakcocokan data atau $blocksFailed blok gagal baca-tulis! Media berindikasi kapasitas palsu atau mengalami kegagalan I/O."
            }

            Result.success(
                SdReadWriteResult(
                    volumeLabel = volume.label,
                    mode = mode,
                    reportedTotalBytes = reportedTotal,
                    testedTargetBytes = requestedBytes,
                    writtenBytes = writtenTotal,
                    readBytes = readTotal,
                    verifiedBytes = verifiedTotal,
                    blocksPassed = blocksPassed,
                    blocksFailed = blocksFailed,
                    dataMismatchCount = mismatchCount,
                    writeSpeedMbPerSec = writeSpeed,
                    readSpeedMbPerSec = readSpeed,
                    durationMillis = totalDuration,
                    status = outcome,
                    safRootUri = safRootUri,
                    testFolderUri = testDir.uri,
                    createdTestFiles = createdUris,
                    safLimitationNote = "Pengujian berjalan melalui Android SAF (Storage Access Framework) pada ruang kosong yang tersedia; area yang sudah ditempati file pribadi Anda tidak diuji.",
                    conclusion = conclusion
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(
                IllegalStateException("Pengujian terhenti: ${t.localizedMessage ?: "I/O error atau kartu dilepas"}. File pribadi Anda tidak dihapus.", t)
            )
        } finally {
            _progress.value = _progress.value.copy(isRunning = false, isPaused = false)
        }
    }

    /**
     * Strict ownership verification before deleting ANY test file.
     * Never deletes files that do not match Optimust's folder, filename pattern, AND magic header.
     */
    fun isOptimustOwnedTestFile(fileName: String?, headerBytes: ByteArray?): Boolean {
        if (fileName.isNullOrBlank()) return false
        if (!fileName.startsWith(TEST_FILE_PREFIX) || !fileName.endsWith(TEST_FILE_SUFFIX)) return false
        if (headerBytes == null || headerBytes.size < MAGIC_HEADER.size) return false
        return headerBytes.copyOfRange(0, MAGIC_HEADER.size).contentEquals(MAGIC_HEADER)
    }

    suspend fun cleanupVerifiedTestFiles(
        safRootUri: Uri?,
        fileUris: List<Uri>
    ): Pair<Int, Int> = withContext(Dispatchers.IO) {
        var deleted = 0
        var skipped = 0
        fileUris.forEach { uri ->
            val doc = DocumentFile.fromSingleUri(context, uri)
            val name = doc?.name
            val header = runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    val buf = ByteArray(MAGIC_HEADER.size)
                    var offset = 0
                    while (offset < MAGIC_HEADER.size) {
                        val read = input.read(buf, offset, MAGIC_HEADER.size - offset)
                        if (read <= 0) break
                        offset += read
                    }
                    if (offset == MAGIC_HEADER.size) buf else null
                }
            }.getOrNull()

            if (isOptimustOwnedTestFile(name, header) && doc != null && doc.delete()) {
                deleted++
            } else {
                skipped++
            }
        }
        // Only remove test directory if it is named TEST_FOLDER_NAME and now empty
        if (safRootUri != null) {
            val root = DocumentFile.fromTreeUri(context, safRootUri)
            val testDir = root?.findFile(TEST_FOLDER_NAME)
            if (testDir != null && testDir.isDirectory && testDir.name == TEST_FOLDER_NAME && testDir.listFiles().isEmpty()) {
                runCatching { testDir.delete() }
            }
        }
        deleted to skipped
    }

    fun calculateCrc32(bytes: ByteArray): Long {
        val crc = CRC32()
        crc.update(bytes)
        return crc.value
    }
}
