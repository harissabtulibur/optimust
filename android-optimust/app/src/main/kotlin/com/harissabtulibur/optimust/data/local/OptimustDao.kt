package com.harissabtulibur.optimust.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface OptimustDao {

    @Insert
    suspend fun insertRamSnapshot(item: RamSnapshotEntity)

    @Query("SELECT * FROM ram_snapshots ORDER BY timestampMillis DESC LIMIT :limit")
    fun observeRamSnapshots(limit: Int = 120): Flow<List<RamSnapshotEntity>>

    @Insert
    suspend fun insertChromeAlert(item: ChromeAlertEntity)

    @Query("SELECT * FROM chrome_alerts ORDER BY timestampMillis DESC LIMIT 100")
    fun observeChromeAlerts(): Flow<List<ChromeAlertEntity>>

    @Insert
    suspend fun insertForceStopLog(item: ForceStopLogEntity)

    @Query("SELECT * FROM force_stop_logs ORDER BY timestampMillis DESC LIMIT 100")
    fun observeForceStopLogs(): Flow<List<ForceStopLogEntity>>

    @Insert
    suspend fun insertOptimizationModeLog(item: OptimizationModeLogEntity)

    @Query("SELECT * FROM optimization_mode_logs ORDER BY timestampMillis DESC LIMIT 100")
    fun observeOptimizationModeLogs(): Flow<List<OptimizationModeLogEntity>>

    @Insert
    suspend fun insertSdCheckResult(item: SdCheckResultEntity)

    @Query("SELECT * FROM sd_check_results ORDER BY timestampMillis DESC LIMIT 100")
    fun observeSdCheckResults(): Flow<List<SdCheckResultEntity>>

    @Insert
    suspend fun insertBenchmarkResult(item: BenchmarkResultEntity)

    @Query("SELECT * FROM benchmark_results ORDER BY timestampMillis DESC LIMIT 100")
    fun observeBenchmarkResults(): Flow<List<BenchmarkResultEntity>>

    @Insert
    suspend fun insertStorageDiagnostic(item: StorageDiagnosticEntity)

    @Query("SELECT * FROM storage_diagnostics ORDER BY timestampMillis DESC LIMIT 100")
    fun observeStorageDiagnostics(): Flow<List<StorageDiagnosticEntity>>

    @Insert
    suspend fun insertNotification(item: NotificationItemEntity)

    @Query("SELECT * FROM notification_items ORDER BY timestampMillis DESC LIMIT 150")
    fun observeNotifications(): Flow<List<NotificationItemEntity>>

    @Query("UPDATE notification_items SET isRead = 1 WHERE id = :id")
    suspend fun markNotificationRead(id: Long)

    @Query("UPDATE notification_items SET isRead = 1")
    suspend fun markAllNotificationsRead()

    @Query("DELETE FROM notification_items")
    suspend fun clearNotifications()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun protectApp(entity: ProtectedAppEntity)

    @Query("DELETE FROM protected_apps WHERE packageName = :packageName")
    suspend fun unprotectApp(packageName: String)

    @Query("SELECT * FROM protected_apps ORDER BY appLabel ASC")
    fun observeProtectedApps(): Flow<List<ProtectedAppEntity>>

    @Insert
    suspend fun insertErrorLog(item: ErrorLogEntity)

    @Query("SELECT * FROM error_logs ORDER BY timestampMillis DESC LIMIT 100")
    fun observeErrorLogs(): Flow<List<ErrorLogEntity>>

    // Data retention cleanup to keep Room lightweight on 4 GB RAM devices
    @Query("DELETE FROM ram_snapshots WHERE timestampMillis < :cutoffMillis")
    suspend fun pruneRamSnapshots(cutoffMillis: Long)

    @Query("DELETE FROM chrome_alerts WHERE timestampMillis < :cutoffMillis")
    suspend fun pruneChromeAlerts(cutoffMillis: Long)

    @Query("DELETE FROM force_stop_logs WHERE timestampMillis < :cutoffMillis")
    suspend fun pruneForceStopLogs(cutoffMillis: Long)

    @Query("DELETE FROM optimization_mode_logs WHERE timestampMillis < :cutoffMillis")
    suspend fun pruneOptimizationLogs(cutoffMillis: Long)

    @Query("DELETE FROM sd_check_results WHERE timestampMillis < :cutoffMillis")
    suspend fun pruneSdCheckResults(cutoffMillis: Long)

    @Query("DELETE FROM benchmark_results WHERE timestampMillis < :cutoffMillis")
    suspend fun pruneBenchmarkResults(cutoffMillis: Long)

    @Query("DELETE FROM storage_diagnostics WHERE timestampMillis < :cutoffMillis")
    suspend fun pruneStorageDiagnostics(cutoffMillis: Long)

    @Query("DELETE FROM notification_items WHERE timestampMillis < :cutoffMillis")
    suspend fun pruneNotifications(cutoffMillis: Long)

    @Query("DELETE FROM error_logs WHERE timestampMillis < :cutoffMillis")
    suspend fun pruneErrorLogs(cutoffMillis: Long)

    @Query("DELETE FROM ram_snapshots")
    suspend fun clearAllRamSnapshots()

    @Query("DELETE FROM chrome_alerts")
    suspend fun clearAllChromeAlerts()

    @Query("DELETE FROM force_stop_logs")
    suspend fun clearAllForceStopLogs()

    @Query("DELETE FROM sd_check_results")
    suspend fun clearAllSdCheckResults()

    @Query("DELETE FROM benchmark_results")
    suspend fun clearAllBenchmarkResults()

    @Query("DELETE FROM storage_diagnostics")
    suspend fun clearAllStorageDiagnostics()

    @Query("DELETE FROM error_logs")
    suspend fun clearAllErrorLogs()
}
