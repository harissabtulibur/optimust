package com.harissabtulibur.optimust.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.harissabtulibur.optimust.BuildConfig
import com.harissabtulibur.optimust.data.local.BenchmarkResultEntity
import com.harissabtulibur.optimust.data.local.ChromeAlertEntity
import com.harissabtulibur.optimust.data.local.ErrorLogEntity
import com.harissabtulibur.optimust.data.local.ForceStopLogEntity
import com.harissabtulibur.optimust.data.local.NotificationItemEntity
import com.harissabtulibur.optimust.data.local.OptimizationModeLogEntity
import com.harissabtulibur.optimust.data.local.RamSnapshotEntity
import com.harissabtulibur.optimust.data.local.SdCheckResultEntity
import com.harissabtulibur.optimust.data.local.StorageDiagnosticEntity
import com.harissabtulibur.optimust.data.prefs.ActiveAppLimitOption
import com.harissabtulibur.optimust.data.prefs.AppLanguage
import com.harissabtulibur.optimust.data.prefs.AppThemeMode
import com.harissabtulibur.optimust.data.prefs.OptimizationMode
import com.harissabtulibur.optimust.data.prefs.OptimustSettings
import com.harissabtulibur.optimust.shizuku.ShizukuStatus
import com.harissabtulibur.optimust.system.DeviceHardwareInfo
import com.harissabtulibur.optimust.system.FormatUtils
import com.harissabtulibur.optimust.system.RamTelemetry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class HistoryCategory(val label: String) {
    RAM("RAM"),
    CHROME("Chrome"),
    FORCE_STOP("Force-Stop"),
    MODES("Mode Optimasi"),
    SD_CHECKER("SD Checker"),
    BENCHMARK("Benchmark"),
    DIAGNOSTICS("Diagnostik"),
    ERRORS("Log Error Lokal")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
    ramHistory: List<RamSnapshotEntity>,
    chromeAlerts: List<ChromeAlertEntity>,
    forceStopLogs: List<ForceStopLogEntity>,
    modeLogs: List<OptimizationModeLogEntity>,
    sdHistory: List<SdCheckResultEntity>,
    benchmarkHistory: List<BenchmarkResultEntity>,
    diagnostics: List<StorageDiagnosticEntity>,
    errorLogs: List<ErrorLogEntity>,
    retentionDays: Int,
    onClearAll: () -> Unit
) {
    var selectedTab by remember { mutableStateOf(HistoryCategory.RAM) }
    val fmt = SimpleDateFormat("dd/MM HH:mm:ss", Locale.getDefault())

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OptimustCard(
                title = "History & Statistics (Room Database)",
                subtitle = "Retensi aktif: $retentionDays hari agar database tetap ringan"
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HistoryCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedTab == cat,
                            onClick = { selectedTab = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(onClick = onClearAll) {
                    Text("Bersihkan Semua Riwayat")
                }
            }
        }

        when (selectedTab) {
            HistoryCategory.RAM -> items(ramHistory, key = { "ram_${it.id}" }) { item ->
                OptimustCard(
                    title = fmt.format(Date(item.timestampMillis)),
                    subtitle = "Used: ${FormatUtils.formatBytes(item.usedBytes)} / ${FormatUtils.formatBytes(item.totalBytes)}"
                ) {}
            }
            HistoryCategory.CHROME -> items(chromeAlerts, key = { "chrome_${it.id}" }) { item ->
                OptimustCard(
                    title = fmt.format(Date(item.timestampMillis)),
                    subtitle = item.message
                ) {}
            }
            HistoryCategory.FORCE_STOP -> items(forceStopLogs, key = { "stop_${it.id}" }) { item ->
                OptimustCard(
                    title = "${item.appLabel} (${if (item.success) "Berhasil" else "Gagal"})",
                    subtitle = "${fmt.format(Date(item.timestampMillis))} · ${item.detailMessage}"
                ) {}
            }
            HistoryCategory.MODES -> items(modeLogs, key = { "mode_${it.id}" }) { item ->
                OptimustCard(
                    title = "Mode ${item.modeName}",
                    subtitle = "${fmt.format(Date(item.timestampMillis))} · ${item.note}"
                ) {}
            }
            HistoryCategory.SD_CHECKER -> items(sdHistory, key = { "sd_${it.id}" }) { item ->
                OptimustCard(
                    title = "${item.volumeLabel} — ${item.testMode} (${item.status})",
                    subtitle = "${fmt.format(Date(item.timestampMillis))} · Diverifikasi: ${FormatUtils.formatBytes(item.verifiedBytes)} · ${item.summaryNote}"
                ) {}
            }
            HistoryCategory.BENCHMARK -> items(benchmarkHistory, key = { "bench_${it.id}" }) { item ->
                OptimustCard(
                    title = "${item.volumeLabel} (${item.sampleSizeMb} MB)",
                    subtitle = "${fmt.format(Date(item.timestampMillis))} · Write: ${String.format(Locale.US, "%.1f", item.seqWriteMbPerSec)} MB/s · Read: ${String.format(Locale.US, "%.1f", item.seqReadMbPerSec)} MB/s"
                ) {}
            }
            HistoryCategory.DIAGNOSTICS -> items(diagnostics, key = { "diag_${it.id}" }) { item ->
                OptimustCard(
                    title = "[${item.severity}] ${item.volumeLabel} · ${item.code}",
                    subtitle = "${fmt.format(Date(item.timestampMillis))} · ${item.message}"
                ) {}
            }
            HistoryCategory.ERRORS -> items(errorLogs, key = { "err_${it.id}" }) { item ->
                OptimustCard(
                    title = "${item.module} — ${item.userMessage}",
                    subtitle = fmt.format(Date(item.timestampMillis))
                ) {
                    Text(item.technicalDetail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun NotificationCenterScreen(
    notifications: List<NotificationItemEntity>,
    onMarkRead: (Long) -> Unit,
    onMarkAllRead: () -> Unit,
    onClearAll: () -> Unit
) {
    val fmt = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OptimustCard(
                title = "Notification Center",
                subtitle = "Semua peringatan lokal (RAM tinggi, batas aplikasi aktif, Chrome, penyimpanan penuh, SD card terputus, Shizuku, thermal)"
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onMarkAllRead) { Text("Tandai Semua Dibaca") }
                    OutlinedButton(onClick = onClearAll) { Text("Hapus Semua") }
                }
            }
        }

        if (notifications.isEmpty()) {
            item {
                OptimustCard(title = "Belum Ada Notifikasi") {
                    Text("Notifikasi baru akan muncul di sini sesuai pengaturan notifikasi Anda.", style = MaterialTheme.typography.bodyMedium)
                }
            }
        } else {
            items(notifications, key = { it.id }) { n ->
                OptimustCard(
                    title = "${if (!n.isRead) "[Baru] " else ""}${n.title}",
                    subtitle = "${n.category} · ${fmt.format(Date(n.timestampMillis))}"
                ) {
                    Text(n.message, style = MaterialTheme.typography.bodyMedium)
                    if (!n.isRead) {
                        TextButton(onClick = { onMarkRead(n.id) }) { Text("Tandai Dibaca") }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: OptimustSettings,
    onUpdateSettings: ((OptimustSettings) -> OptimustSettings) -> Unit,
    onOpenSmartProtection: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OptimustCard(title = "Tema & Bahasa") {
                Text("Tema Antarmuka", style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppThemeMode.entries.forEach { t ->
                        FilterChip(
                            selected = settings.themeMode == t,
                            onClick = { onUpdateSettings { it.copy(themeMode = t) } },
                            label = { Text(t.label) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text("Bahasa Aplikasi", style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = settings.language == lang,
                            onClick = { onUpdateSettings { it.copy(language = lang) } },
                            label = { Text(lang.label) }
                        )
                    }
                }
            }
        }

        item {
            OptimustCard(title = "Mode Optimasi Default & Batas Aplikasi Aktif") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OptimizationMode.entries.forEach { m ->
                        FilterChip(
                            selected = settings.optimizationMode == m,
                            onClick = { onUpdateSettings { it.copy(optimizationMode = m) } },
                            label = { Text(m.label) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActiveAppLimitOption.entries.forEach { opt ->
                        FilterChip(
                            selected = settings.activeAppLimit == opt,
                            onClick = { onUpdateSettings { it.copy(activeAppLimit = opt) } },
                            label = { Text(opt.label) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(onClick = onOpenSmartProtection) {
                    Text("Kelola Daftar Aplikasi Terlindungi")
                }
            }
        }

        item {
            OptimustCard(title = "Ambang Peringatan & Interval Pemantauan") {
                Text("Ambang Peringatan RAM: ${settings.ramWarningPercent}%", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = settings.ramWarningPercent.toFloat(),
                    onValueChange = { v -> onUpdateSettings { it.copy(ramWarningPercent = v.toInt()) } },
                    valueRange = 65f..95f
                )
                Text("Ambang Peringatan Chrome: ${settings.chromeThresholdMb} MB", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = settings.chromeThresholdMb.toFloat(),
                    onValueChange = { v -> onUpdateSettings { it.copy(chromeThresholdMb = v.toInt()) } },
                    valueRange = 250f..1500f
                )
                Text("Interval Pemantauan Dashboard (saat dibuka): ${settings.monitorIntervalSeconds} detik", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = settings.monitorIntervalSeconds.toFloat(),
                    onValueChange = { v -> onUpdateSettings { it.copy(monitorIntervalSeconds = v.toInt().coerceIn(5, 10)) } },
                    valueRange = 5f..10f,
                    steps = 4
                )
                Text("Retensi Riwayat Room Database: ${settings.retentionDays} hari", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = settings.retentionDays.toFloat(),
                    onValueChange = { v -> onUpdateSettings { it.copy(retentionDays = v.toInt()) } },
                    valueRange = 3f..60f
                )
            }
        }

        item {
            OptimustCard(title = "Pengaturan Notifikasi") {
                SettingToggle("Peringatan RAM Tinggi", settings.notifyHighRam) { checked ->
                    onUpdateSettings { it.copy(notifyHighRam = checked) }
                }
                SettingToggle("Peringatan Batas Aplikasi Aktif", settings.notifyActiveLimit) { checked ->
                    onUpdateSettings { it.copy(notifyActiveLimit = checked) }
                }
                SettingToggle("Peringatan Memori Chrome", settings.notifyChromeHigh) { checked ->
                    onUpdateSettings { it.copy(notifyChromeHigh = checked) }
                }
                SettingToggle("Peringatan Penyimpanan Hampir Penuh", settings.notifyStorageLow) { checked ->
                    onUpdateSettings { it.copy(notifyStorageLow = checked) }
                }
                SettingToggle("Peringatan SD Card & Hasil Pemeriksaan", settings.notifySdEvents) { checked ->
                    onUpdateSettings { it.copy(notifySdEvents = checked) }
                }
                SettingToggle("Peringatan Shizuku Terputus", settings.notifyShizukuDisconnect) { checked ->
                    onUpdateSettings { it.copy(notifyShizukuDisconnect = checked) }
                }
                SettingToggle("Peringatan Thermal", settings.notifyThermalWarning) { checked ->
                    onUpdateSettings { it.copy(notifyThermalWarning = checked) }
                }
            }
        }

        item {
            OptimustCard(title = "Shizuku, SD Checker, Benchmark & Laporan") {
                SettingToggle("Hubungkan Shizuku otomatis saat izin tersedia", settings.shizukuAutoConnect) { checked ->
                    onUpdateSettings { it.copy(shizukuAutoConnect = checked) }
                }
                SettingToggle("Tampilkan konfirmasi pembersihan file tes SD Checker", settings.sdAutoCleanupPrompt) { checked ->
                    onUpdateSettings { it.copy(sdAutoCleanupPrompt = checked) }
                }
                Text("Ukuran Sampel Benchmark: ${settings.benchmarkSampleMb} MB", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = settings.benchmarkSampleMb.toFloat(),
                    onValueChange = { v -> onUpdateSettings { it.copy(benchmarkSampleMb = v.toInt()) } },
                    valueRange = 16f..128f
                )
                Text("Format Laporan Default", style = MaterialTheme.typography.bodySmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("PDF", "TXT").forEach { fmt ->
                        FilterChip(
                            selected = settings.defaultReportFormat == fmt,
                            onClick = { onUpdateSettings { it.copy(defaultReportFormat = fmt) } },
                            label = { Text(fmt) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingToggle(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun AboutOptimustScreen(
    systemInfo: DeviceHardwareInfo?,
    ram: RamTelemetry?,
    shizukuStatus: ShizukuStatus
) {
    val shizukuText = when (shizukuStatus) {
        is ShizukuStatus.Connected -> "Terhubung (${shizukuStatus.modeLabel})"
        ShizukuStatus.NotInstalled -> "Tidak terpasang"
        ShizukuStatus.ServiceNotRunning -> "Belum aktif"
        ShizukuStatus.PermissionRequired -> "Menunggu izin"
        ShizukuStatus.PermissionDenied -> "Izin ditolak"
        ShizukuStatus.Connecting -> "Menghubungkan..."
        is ShizukuStatus.Error -> "Error: ${shizukuStatus.message}"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OptimustCard(
                title = "Optimust",
                subtitle = "Versi ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) · Developer: ${BuildConfig.DEVELOPER_NAME}"
            ) {
                Text(
                    text = "Optimust adalah pusat pemantauan dan pengelolaan perangkat Android yang membantu pengguna memahami penggunaan RAM, aplikasi, sistem, dan media penyimpanan melalui alat diagnostik yang ringan dan aman.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        item {
            OptimustCard(title = "Spesifikasi & Status Saat Ini") {
                KeyValueRow("Nama Aplikasi", "Optimust")
                KeyValueRow("Versi Aplikasi", "${BuildConfig.VERSION_NAME} (Code ${BuildConfig.VERSION_CODE})")
                KeyValueRow("Developer", BuildConfig.DEVELOPER_NAME)
                KeyValueRow(
                    "Perangkat",
                    systemInfo?.let { "${it.manufacturer} ${it.model} (${it.deviceCodename})" } ?: "Memuat..."
                )
                KeyValueRow(
                    "Versi Android",
                    systemInfo?.let { "Android ${it.androidVersion} (API ${it.apiLevel})" } ?: "Memuat..."
                )
                KeyValueRow(
                    "RAM Perangkat",
                    ram?.let { FormatUtils.formatBytes(it.totalBytes) } ?: "Memuat..."
                )
                KeyValueRow("Minimum Requirement", "Android 9 (API 28)+ · Dioptimalkan untuk RAM 4 GB · Tanpa Root")
                KeyValueRow("Status Shizuku", shizukuText)
            }
        }
    }
}
