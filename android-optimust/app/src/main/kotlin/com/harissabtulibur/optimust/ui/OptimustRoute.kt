package com.harissabtulibur.optimust.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.SdCard
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.ui.graphics.vector.ImageVector

enum class OptimustRoute(
    val title: String,
    val icon: ImageVector
) {
    DASHBOARD("Dashboard", Icons.Outlined.Dashboard),
    RAM_MONITOR("RAM Monitor", Icons.Outlined.Memory),
    MEMORY_MAP("Memory Map", Icons.Outlined.Layers),
    APP_ANALYZER("App Analyzer", Icons.Outlined.Analytics),
    FORCE_CLOSE("Force Close Manager", Icons.Outlined.StopCircle),
    CHROME_MANAGER("Chrome Manager", Icons.Outlined.Public),
    SMART_PROTECTION("Smart Protection", Icons.Outlined.Shield),
    SYSTEM_INFO("System Information", Icons.Outlined.Devices),
    STORAGE_CENTER("Storage Center", Icons.Outlined.Storage),
    SD_CHECKER("SD Card Checker", Icons.Outlined.SdCard),
    STORAGE_BENCHMARK("Storage Benchmark", Icons.Outlined.Speed),
    STORAGE_CLEANER("Storage Cleaner", Icons.Outlined.CleaningServices),
    HISTORY("History", Icons.Outlined.History),
    NOTIFICATIONS("Notification Center", Icons.Outlined.Notifications),
    SETTINGS("Settings", Icons.Outlined.Settings),
    ABOUT("About Optimust", Icons.Outlined.Info)
}
