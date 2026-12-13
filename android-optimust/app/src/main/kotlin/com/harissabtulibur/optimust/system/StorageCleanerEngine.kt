package com.harissabtulibur.optimust.system

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest

enum class CleanerCandidateType(val label: String) {
    LARGE_FILE("File Besar (>= 50 MB)"),
    DUPLICATE_FILE("File Duplikat"),
    TEMP_FILE("File Sementara Teridentifikasi")
}

data class CleanableFileItem(
    val uri: Uri,
    val name: String,
    val relativePath: String,
    val sizeBytes: Long,
    val type: CleanerCandidateType,
    val sha256Hint: String? = null
)

data class LargeFolderSummary(
    val name: String,
    val relativePath: String,
    val totalBytes: Long,
    val fileCount: Int
)

data class CleanerScanResult(
    val largeFiles: List<CleanableFileItem>,
    val duplicateFiles: List<CleanableFileItem>,
    val tempFiles: List<CleanableFileItem>,
    val largeFolders: List<LargeFolderSummary>,
    val scannedFilesCount: Int
)

class StorageCleanerEngine(private val context: Context) {

    companion object {
        private const val LARGE_FILE_THRESHOLD = 50L * 1024L * 1024L
        private const val MAX_SCAN_FILES = 2000 // Bounded traversal for 4 GB RAM responsiveness
    }

    suspend fun scanSafDirectory(treeUri: Uri): Result<CleanerScanResult> = withContext(Dispatchers.IO) {
        val root = DocumentFile.fromTreeUri(context, treeUri)
            ?: return@withContext Result.failure(IllegalStateException("Folder SAF tidak valid atau izin ditolak."))

        val allFiles = mutableListOf<Triple<DocumentFile, String, Long>>()
        val folderTotals = mutableMapOf<String, Pair<Long, Int>>()

        fun traverse(dir: DocumentFile, relPath: String) {
            if (allFiles.size >= MAX_SCAN_FILES) return
            val children = dir.listFiles()
            for (child in children) {
                if (allFiles.size >= MAX_SCAN_FILES) break
                val childName = child.name ?: continue
                // Never inspect protected Android system/app data folders
                if (relPath.isEmpty() && (childName.equals("Android", ignoreCase = true))) {
                    continue
                }
                val nextPath = if (relPath.isEmpty()) childName else "$relPath/$childName"
                if (child.isDirectory) {
                    traverse(child, nextPath)
                } else if (child.isFile) {
                    val sz = child.length()
                    allFiles += Triple(child, nextPath, sz)
                    val topFolder = nextPath.substringBefore('/', "(Root)")
                    val prev = folderTotals[topFolder] ?: (0L to 0)
                    folderTotals[topFolder] = (prev.first + sz) to (prev.second + 1)
                }
            }
        }

        traverse(root, "")

        val largeFiles = allFiles
            .filter { it.third >= LARGE_FILE_THRESHOLD }
            .sortedByDescending { it.third }
            .map { (doc, path, sz) ->
                CleanableFileItem(
                    uri = doc.uri,
                    name = doc.name ?: "Unnamed",
                    relativePath = path,
                    sizeBytes = sz,
                    type = CleanerCandidateType.LARGE_FILE
                )
            }

        val tempFiles = allFiles
            .filter { (doc, _, _) -> isIdentifiableTempFile(doc.name) }
            .map { (doc, path, sz) ->
                CleanableFileItem(
                    uri = doc.uri,
                    name = doc.name ?: "Unnamed",
                    relativePath = path,
                    sizeBytes = sz,
                    type = CleanerCandidateType.TEMP_FILE
                )
            }

        // Duplicate detection: group by exact size (> 64 KB) first to avoid hashing everything
        val duplicates = mutableListOf<CleanableFileItem>()
        allFiles
            .filter { it.third > 64L * 1024L && it.third < 150L * 1024L * 1024L }
            .groupBy { it.third }
            .filter { it.value.size > 1 }
            .values
            .forEach { sameSizeGroup ->
                val byHash = sameSizeGroup.groupBy { (doc, _, _) -> computePartialSha256(doc.uri) }
                byHash.forEach { (hash, group) ->
                    if (hash != null && group.size > 1) {
                        // Skip first original, list duplicate copies for user review
                        group.drop(1).forEach { (doc, path, sz) ->
                            duplicates += CleanableFileItem(
                                uri = doc.uri,
                                name = doc.name ?: "Unnamed",
                                relativePath = path,
                                sizeBytes = sz,
                                type = CleanerCandidateType.DUPLICATE_FILE,
                                sha256Hint = hash.take(12)
                            )
                        }
                    }
                }
            }

        val largeFolders = folderTotals.entries
            .map { (name, pair) ->
                LargeFolderSummary(
                    name = name,
                    relativePath = name,
                    totalBytes = pair.first,
                    fileCount = pair.second
                )
            }
            .sortedByDescending { it.totalBytes }
            .take(15)

        Result.success(
            CleanerScanResult(
                largeFiles = largeFiles,
                duplicateFiles = duplicates,
                tempFiles = tempFiles,
                largeFolders = largeFolders,
                scannedFilesCount = allFiles.size
            )
        )
    }

    suspend fun deleteUserApprovedFiles(items: List<CleanableFileItem>): Pair<Int, Int> =
        withContext(Dispatchers.IO) {
            var deleted = 0
            var failed = 0
            items.forEach { item ->
                val doc = DocumentFile.fromSingleUri(context, item.uri)
                if (doc != null && doc.delete()) {
                    deleted++
                } else {
                    failed++
                }
            }
            deleted to failed
        }

    private fun isIdentifiableTempFile(name: String?): Boolean {
        if (name.isNullOrBlank()) return false
        val lower = name.lowercase()
        return lower.endsWith(".tmp") ||
            lower.endsWith(".temp") ||
            lower.endsWith(".bak") ||
            lower.startsWith("~$") ||
            lower.startsWith("optimust_bench_")
    }

    private fun computePartialSha256(uri: Uri): String? {
        return runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            val buf = ByteArray(64 * 1024)
            context.contentResolver.openInputStream(uri)?.use { input ->
                var total = 0
                while (total < 1024 * 1024) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    digest.update(buf, 0, read)
                    total += read
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        }.getOrNull()
    }
}
