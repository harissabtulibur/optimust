package com.harissabtulibur.optimust.system

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import kotlin.random.Random

data class BenchmarkOutput(
    val volumeLabel: String,
    val mediaType: String,
    val seqWriteMbPerSec: Double,
    val seqReadMbPerSec: Double,
    val randomReadMbPerSec: Double?,
    val randomWriteMbPerSec: Double?,
    val sampleSizeMb: Int,
    val note: String
)

class StorageBenchmarkEngine(private val context: Context) {

    companion object {
        private const val BUFFER_BYTES = 256 * 1024 // 256 KB gentle streaming buffer
    }

    suspend fun benchmarkInternalAppStorage(sampleMb: Int): Result<BenchmarkOutput> =
        withContext(Dispatchers.IO) {
            val safeMb = sampleMb.coerceIn(16, 128)
            val tempFile = File(context.cacheDir, "optimust_bench_${System.currentTimeMillis()}.tmp")
            try {
                val totalBytes = safeMb.toLong() * 1024L * 1024L
                val buffer = ByteArray(BUFFER_BYTES)
                Random(42).nextBytes(buffer)

                // Sequential Write
                val writeStart = System.nanoTime()
                tempFile.outputStream().use { out ->
                    var written = 0L
                    while (written < totalBytes) {
                        val step = minOf(buffer.size.toLong(), totalBytes - written).toInt()
                        out.write(buffer, 0, step)
                        written += step
                    }
                    out.fd.sync()
                }
                val writeSec = ((System.nanoTime() - writeStart) / 1_000_000_000.0).coerceAtLeast(0.001)

                // Sequential Read
                val readStart = System.nanoTime()
                tempFile.inputStream().use { input ->
                    while (input.read(buffer) != -1) {
                        // streaming consume
                    }
                }
                val readSec = ((System.nanoTime() - readStart) / 1_000_000_000.0).coerceAtLeast(0.001)

                // Random 4KB Read / Write on temp file
                val block4k = ByteArray(4096)
                Random(99).nextBytes(block4k)
                val ops = 256
                val randWriteStart = System.nanoTime()
                RandomAccessFile(tempFile, "rw").use { raf ->
                    val maxPos = (totalBytes - 4096L).coerceAtLeast(0L)
                    repeat(ops) { i ->
                        val offset = ((i * 7919L) % maxPos.coerceAtLeast(1L))
                        raf.seek(offset)
                        raf.write(block4k)
                    }
                    raf.fd.sync()
                }
                val randWriteSec = ((System.nanoTime() - randWriteStart) / 1_000_000_000.0).coerceAtLeast(0.001)

                val randReadStart = System.nanoTime()
                RandomAccessFile(tempFile, "r").use { raf ->
                    val maxPos = (totalBytes - 4096L).coerceAtLeast(0L)
                    repeat(ops) { i ->
                        val offset = ((i * 7919L) % maxPos.coerceAtLeast(1L))
                        raf.seek(offset)
                        raf.read(block4k)
                    }
                }
                val randReadSec = ((System.nanoTime() - randReadStart) / 1_000_000_000.0).coerceAtLeast(0.001)

                val randBytesMb = (ops * 4096.0) / (1024.0 * 1024.0)
                Result.success(
                    BenchmarkOutput(
                        volumeLabel = "Internal Storage",
                        mediaType = "Internal Flash",
                        seqWriteMbPerSec = safeMb / writeSec,
                        seqReadMbPerSec = safeMb / readSec,
                        randomReadMbPerSec = randBytesMb / randReadSec,
                        randomWriteMbPerSec = randBytesMb / randWriteSec,
                        sampleSizeMb = safeMb,
                        note = "Benchmark menggunakan file sementara internal Optimust ($safeMb MB) dan langsung dihapus. Hasil hanya mengukur kecepatan transfer sementara, bukan kesehatan/umur NAND."
                    )
                )
            } catch (t: Throwable) {
                Result.failure(IllegalStateException("Benchmark internal gagal: ${t.localizedMessage}", t))
            } finally {
                runCatching { tempFile.delete() }
            }
        }

    suspend fun benchmarkSafVolume(
        safTreeUri: Uri,
        volumeLabel: String,
        mediaType: String,
        sampleMb: Int
    ): Result<BenchmarkOutput> = withContext(Dispatchers.IO) {
        val safeMb = sampleMb.coerceIn(16, 128)
        val root = DocumentFile.fromTreeUri(context, safTreeUri)
            ?: return@withContext Result.failure(IllegalStateException("Akses folder SAF tidak valid."))
        if (!root.canWrite()) {
            return@withContext Result.failure(IllegalStateException("Volume bersifat Read-Only atau izin tulis SAF ditolak."))
        }

        val benchFile = root.createFile("application/octet-stream", "optimust_bench_${System.currentTimeMillis()}.tmp")
            ?: return@withContext Result.failure(IllegalStateException("Gagal membuat file sementara benchmark pada $volumeLabel."))

        try {
            val totalBytes = safeMb.toLong() * 1024L * 1024L
            val buffer = ByteArray(BUFFER_BYTES)
            Random(42).nextBytes(buffer)

            val writeStart = System.nanoTime()
            context.contentResolver.openOutputStream(benchFile.uri, "w")?.use { out ->
                var written = 0L
                while (written < totalBytes) {
                    val step = minOf(buffer.size.toLong(), totalBytes - written).toInt()
                    out.write(buffer, 0, step)
                    written += step
                }
                out.flush()
            } ?: throw IllegalStateException("Tidak dapat membuka OutputStream SAF.")
            val writeSec = ((System.nanoTime() - writeStart) / 1_000_000_000.0).coerceAtLeast(0.001)

            val readStart = System.nanoTime()
            context.contentResolver.openInputStream(benchFile.uri)?.use { input ->
                while (input.read(buffer) != -1) {
                    // consume
                }
            } ?: throw IllegalStateException("Tidak dapat membuka InputStream SAF.")
            val readSec = ((System.nanoTime() - readStart) / 1_000_000_000.0).coerceAtLeast(0.001)

            Result.success(
                BenchmarkOutput(
                    volumeLabel = volumeLabel,
                    mediaType = mediaType,
                    seqWriteMbPerSec = safeMb / writeSec,
                    seqReadMbPerSec = safeMb / readSec,
                    randomReadMbPerSec = null,
                    randomWriteMbPerSec = null,
                    sampleSizeMb = safeMb,
                    note = "Benchmark sekuensial melalui SAF ($safeMb MB). Random I/O langsung tidak tersedia pada DocumentFile SAF standar. Bukan ukuran kesehatan fisik NAND."
                )
            )
        } catch (t: Throwable) {
            Result.failure(IllegalStateException("Benchmark $volumeLabel gagal: ${t.localizedMessage}", t))
        } finally {
            runCatching { benchFile.delete() }
        }
    }
}
