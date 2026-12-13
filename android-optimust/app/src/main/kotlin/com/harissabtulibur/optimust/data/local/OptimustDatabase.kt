package com.harissabtulibur.optimust.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        RamSnapshotEntity::class,
        ChromeAlertEntity::class,
        ForceStopLogEntity::class,
        OptimizationModeLogEntity::class,
        SdCheckResultEntity::class,
        BenchmarkResultEntity::class,
        StorageDiagnosticEntity::class,
        NotificationItemEntity::class,
        ProtectedAppEntity::class,
        ErrorLogEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class OptimustDatabase : RoomDatabase() {
    abstract fun dao(): OptimustDao

    suspend fun pruneOlderThanDays(days: Int) {
        if (days <= 0) return
        val cutoff = System.currentTimeMillis() - (days.toLong() * 24L * 60L * 60L * 1000L)
        val d = dao()
        d.pruneRamSnapshots(cutoff)
        d.pruneChromeAlerts(cutoff)
        d.pruneForceStopLogs(cutoff)
        d.pruneOptimizationLogs(cutoff)
        d.pruneSdCheckResults(cutoff)
        d.pruneBenchmarkResults(cutoff)
        d.pruneStorageDiagnostics(cutoff)
        d.pruneNotifications(cutoff)
        d.pruneErrorLogs(cutoff)
    }

    companion object {
        @Volatile
        private var INSTANCE: OptimustDatabase? = null

        fun getInstance(context: Context): OptimustDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    OptimustDatabase::class.java,
                    "optimust_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
