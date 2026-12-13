package com.harissabtulibur.optimust.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "ram_snapshots")
data class RamSnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMillis: Long,
    val totalBytes: Long,
    val availableBytes: Long,
    val usedBytes: Long,
    val cachedBytes: Long?,
    val swapTotalBytes: Long?,
    val swapUsedBytes: Long?,
    val lowMemoryFlag: Boolean
)

@Entity(tableName = "chrome_alerts")
data class ChromeAlertEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMillis: Long,
    val memoryMb: Int?,
    val thresholdMb: Int,
    val message: String
)

@Entity(tableName = "force_stop_logs")
data class ForceStopLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMillis: Long,
    val packageName: String,
    val appLabel: String,
    val success: Boolean,
    val detailMessage: String
)

@Entity(tableName = "optimization_mode_logs")
data class OptimizationModeLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMillis: Long,
    val modeName: String,
    val note: String
)

@Entity(tableName = "sd_check_results")
data class SdCheckResultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMillis: Long,
    val volumeLabel: String,
    val checkOption: String, // "OPTION_A_METADATA" or "OPTION_B_READ_WRITE"
    val testMode: String,    // "METADATA", "QUICK", "STANDARD", "FULL"
    val status: String,      // "Informasi terbaca", "PASS", "WARNING", "FAIL", etc.
    val reportedBytes: Long,
    val testedBytes: Long,
    val writtenBytes: Long,
    val readBytes: Long,
    val verifiedBytes: Long,
    val blocksPassed: Int,
    val blocksFailed: Int,
    val dataMismatchCount: Int,
    val writeSpeedMbPerSec: Double,
    val readSpeedMbPerSec: Double,
    val durationMillis: Long,
    val summaryNote: String
)

@Entity(tableName = "benchmark_results")
data class BenchmarkResultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMillis: Long,
    val volumeLabel: String,
    val mediaType: String,
    val seqWriteMbPerSec: Double,
    val seqReadMbPerSec: Double,
    val randomReadMbPerSec: Double?,
    val randomWriteMbPerSec: Double?,
    val sampleSizeMb: Int,
    val note: String
)

@Entity(tableName = "storage_diagnostics")
data class StorageDiagnosticEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMillis: Long,
    val volumeLabel: String,
    val severity: String, // "INFO", "WARNING", "ERROR"
    val code: String,
    val message: String
)

@Entity(tableName = "notification_items")
data class NotificationItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMillis: Long,
    val category: String,
    val title: String,
    val message: String,
    val severity: String,
    val isRead: Boolean = false
)

@Entity(tableName = "protected_apps")
data class ProtectedAppEntity(
    @PrimaryKey val packageName: String,
    val appLabel: String,
    val addedTimestampMillis: Long
)

@Entity(tableName = "error_logs")
data class ErrorLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMillis: Long,
    val module: String,
    val userMessage: String,
    val technicalDetail: String
)
