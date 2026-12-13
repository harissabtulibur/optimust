package com.harissabtulibur.optimust.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.harissabtulibur.optimust.data.local.RamSnapshotEntity
import com.harissabtulibur.optimust.data.prefs.OptimizationMode
import com.harissabtulibur.optimust.data.prefs.OptimustSettings
import com.harissabtulibur.optimust.shizuku.ShizukuStatus
import com.harissabtulibur.optimust.system.ActiveLimitEvaluation
import com.harissabtulibur.optimust.system.AnalyzedAppInfo
import com.harissabtulibur.optimust.system.AppProcessStatus
import com.harissabtulibur.optimust.system.CpuSample
import com.harissabtulibur.optimust.system.DeviceHardwareInfo
import com.harissabtulibur.optimust.system.FormatUtils
import com.harissabtulibur.optimust.system.MemoryMapSegment
import com.harissabtulibur.optimust.system.RamTelemetry
import com.harissabtulibur.optimust.system.StorageMediaType
import com.harissabtulibur.optimust.system.StorageVolumeReport
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    ram: RamTelemetry?,
    cpu: CpuSample,
    systemInfo: DeviceHardwareInfo?,
    volumes: List<StorageVolumeReport>,
    apps: List<AnalyzedAppInfo>,
    chartSamples: List<Pair<Float, Float?>>,
    shizukuStatus: ShizukuStatus,
    settings: OptimustSettings,
    activeLimitEval: ActiveLimitEvaluation?,
    activeLimitDismissed: Boolean,
    onSelectMode: (OptimizationMode) -> Unit,
    onRequestShizuku: () -> Unit,
    onRefreshShizuku: () -> Unit,
    onOpenForceClose: () -> Unit,
    onKeepAllAppsRunning: () -> Unit
) {
    val activeAppsCount = apps.count {
        it.status == AppProcessStatus.FOREGROUND || it.status == AppProcessStatus.RECENT_BACKGROUND
    }
    val internalVol = volumes.firstOrNull { it.mediaType == StorageMediaType.INTERNAL }
    val sdVol = volumes.firstOrNull { it.mediaType == StorageMediaType.SD_CARD }
    val usbVol = volumes.firstOrNull {
        it.mediaType == StorageMediaType.USB_DRIVE || it.mediaType == StorageMediaType.EXTERNAL_SSD
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ActiveAppLimitBanner(
                evaluation = activeLimitEval,
                dismissed = activeLimitDismissed,
                onChooseAppsToStop = onOpenForceClose,
                onKeepAllRunning = onKeepAllAppsRunning
            )
        }

        item {
            OptimustCard(
                title = "Ringkasan Memori & Performa",
                subtitle = "Pemantauan aktif tiap ${settings.monitorIntervalSeconds} detik hanya saat Dashboard dibuka"
            ) {
                if (ram == null) {
                    Text("Membaca memori perangkat...", style = MaterialTheme.typography.bodyMedium)
                } else {
                    val pct = (ram.usedPercent / 100f).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { pct },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(6.dp))
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    KeyValueRow("Total RAM", FormatUtils.formatBytes(ram.totalBytes))
                    KeyValueRow("RAM Digunakan", FormatUtils.formatBytes(ram.usedBytes))
                    KeyValueRow("RAM Tersedia", FormatUtils.formatBytes(ram.availableBytes))
                    KeyValueRow("Persentase RAM", "${String.format(Locale.US, "%.1f", ram.usedPercent)}%")
                    KeyValueRow(
                        "CPU Usage",
                        cpu.usagePercent?.let { "${String.format(Locale.US, "%.1f", it)}%" }
                            ?: cpu.statusNote
                    )
                    KeyValueRow(
                        "GPU",
                        systemInfo?.let { "${it.gpuVendor} · ${it.gpuRenderer}" } ?: "Memuat..."
                    )
                }
            }
        }

        item {
            OptimustCard(
                title = "Grafik Penggunaan RAM & CPU",
                subtitle = "Sampel real-time ringan (maks. 30 titik)"
            ) {
                LightweightTrendChart(samples = chartSamples)
            }
        }

        item {
            OptimustCard(
                title = "Penyimpanan, Baterai & Sistem",
                subtitle = "Data langsung dari StorageManager, BatteryManager, dan Build API"
            ) {
                KeyValueRow(
                    "Internal Storage",
                    internalVol?.let {
                        "${FormatUtils.formatBytes(it.usedBytes ?: -1)} / ${FormatUtils.formatBytes(it.reportedTotalBytes ?: -1)}"
                    } ?: "Tidak tersedia"
                )
                KeyValueRow(
                    "SD Card",
                    sdVol?.let {
                        "${it.label}: ${FormatUtils.formatBytes(it.availableBytes ?: -1)} bebas dari ${FormatUtils.formatBytes(it.reportedTotalBytes ?: -1)}"
                    } ?: "Tidak terpasang"
                )
                KeyValueRow(
                    "USB / External SSD",
                    usbVol?.let {
                        "${it.label}: ${FormatUtils.formatBytes(it.availableBytes ?: -1)} bebas dari ${FormatUtils.formatBytes(it.reportedTotalBytes ?: -1)}"
                    } ?: "Tidak terpasang"
                )
                KeyValueRow(
                    "Status Baterai",
                    systemInfo?.let {
                        "${it.batteryLevelPercent ?: "--"}% · ${it.chargingStatus}"
                    } ?: "Memuat..."
                )
                KeyValueRow(
                    "Suhu Perangkat / Baterai",
                    systemInfo?.batteryTempCelsius?.let {
                        "${String.format(Locale.US, "%.1f", it)} °C · Thermal: ${systemInfo.thermalStatus}"
                    } ?: (systemInfo?.thermalStatus ?: "Tidak tersedia")
                )
                KeyValueRow(
                    "Versi Android",
                    systemInfo?.let { "Android ${it.androidVersion} (API ${it.apiLevel})" } ?: "Memuat..."
                )
                KeyValueRow(
                    "Aplikasi Aktif / Terdeteksi",
                    if (apps.isEmpty()) "Memuat..." else "$activeAppsCount aktif baru-baru ini · ${apps.size} paket terpasang"
                )
            }
        }

        item {
            OptimustCard(
                title = "Mode Optimasi",
                subtitle = "Mengatur ritme pemantauan dan rekomendasi pengelolaan — tidak mengklaim menambah RAM fisik"
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OptimizationMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.optimizationMode == mode,
                            onClick = { onSelectMode(mode) },
                            label = { Text(mode.label) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = settings.optimizationMode.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = settings.optimizationMode.realBehaviorNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            ShizukuStatusCard(
                status = shizukuStatus,
                onRequestPermission = onRequestShizuku,
                onRefresh = onRefreshShizuku
            )
        }
    }
}

@Composable
fun RamMonitorScreen(
    ram: RamTelemetry?,
    chartSamples: List<Pair<Float, Float?>>,
    ramHistory: List<RamSnapshotEntity>
) {
    val formatter = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            OptimustCard(
                title = "RAM Monitor",
                subtitle = "Detail ActivityManager, /proc/meminfo, dan zRAM"
            ) {
                if (ram == null) {
                    Text("Memuat data RAM...", style = MaterialTheme.typography.bodyMedium)
                } else {
                    KeyValueRow("Total RAM", FormatUtils.formatBytes(ram.totalBytes))
                    KeyValueRow("Used RAM", FormatUtils.formatBytes(ram.usedBytes))
                    KeyValueRow("Available RAM", FormatUtils.formatBytes(ram.availableBytes))
                    KeyValueRow(
                        "Cached Memory",
                        ram.cachedBytes?.let { FormatUtils.formatBytes(it) }
                            ?: "Tidak tersedia (akses /proc/meminfo dibatasi Android)"
                    )
                    KeyValueRow(
                        "Swap",
                        ram.swapTotalBytes?.let { total ->
                            "${FormatUtils.formatBytes(ram.swapUsedBytes ?: 0L)} / ${FormatUtils.formatBytes(total)}"
                        } ?: "Tidak tersedia"
                    )
                    KeyValueRow(
                        "zRAM",
                        ram.zramDiskSizeBytes?.let { disk ->
                            val orig = ram.zramOriginalDataBytes?.let { FormatUtils.formatBytes(it) } ?: "?"
                            val comp = ram.zramCompressedDataBytes?.let { FormatUtils.formatBytes(it) } ?: "?"
                            "Disk: ${FormatUtils.formatBytes(disk)} (Orig: $orig · Comp: $comp)"
                        } ?: "Tidak tersedia (sysfs zRAM dibatasi)"
                    )
                    KeyValueRow("Memory Pressure", ram.memoryPressureLabel)
                }
            }
        }

        item {
            OptimustCard(
                title = "Cara Kerja RAM Android",
                subtitle = "Informasi transparan"
            ) {
                Text(
                    text = "Android secara sengaja menggunakan RAM kosong untuk cache aplikasi dan proses latar belakang agar perpindahan aplikasi lebih cepat. RAM yang terlihat terpakai tinggi tidak selalu berarti perangkat bermasalah. Optimust tidak menjanjikan pengosongan seluruh RAM atau pembatasan seluruh proses sistem.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            OptimustCard(title = "Grafik Penggunaan RAM", subtitle = "Sesi pemantauan aktif") {
                LightweightTrendChart(samples = chartSamples)
            }
        }

        item {
            Text(
                text = "Riwayat Penggunaan RAM Terbaru (${ramHistory.size} entri)",
                style = MaterialTheme.typography.titleMedium
            )
        }

        items(ramHistory.take(25), key = { it.id }) { snap ->
            val pct = if (snap.totalBytes > 0) (snap.usedBytes * 100.0 / snap.totalBytes) else 0.0
            OptimustCard(
                title = formatter.format(Date(snap.timestampMillis)),
                subtitle = "Terpakai ${FormatUtils.formatBytes(snap.usedBytes)} (${String.format(Locale.US, "%.1f", pct)}%) · Tersedia ${FormatUtils.formatBytes(snap.availableBytes)}"
            ) {}
        }
    }
}

@Composable
fun MemoryMapScreen(
    ram: RamTelemetry?,
    segments: List<MemoryMapSegment>
) {
    val palette = listOf(
        Color(0xFF38BDF8),
        Color(0xFF34D399),
        Color(0xFFFBBF24),
        Color(0xFFA78BFA),
        Color(0xFFFB7185),
        Color(0xFF64748B)
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            OptimustCard(
                title = "Peta Memori Android (Memory Map)",
                subtitle = "Kategori yang tidak dapat dibaca langsung ditandai secara eksplisit sebagai Estimasi atau Tidak Tersedia"
            ) {
                val total = (ram?.totalBytes ?: 1L).toFloat()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(18.dp)
                        .clip(RoundedCornerShape(8.dp))
                ) {
                    segments.forEachIndexed { idx, seg ->
                        val b = seg.bytes ?: 0L
                        val weight = (b / total).coerceAtLeast(0f)
                        if (weight > 0.005f) {
                            Box(
                                modifier = Modifier
                                    .weight(weight)
                                    .height(18.dp)
                                    .background(palette[idx % palette.size])
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                segments.forEachIndexed { idx, seg ->
                    val tag = if (seg.isEstimate) " [Estimasi]" else " [Data OS]"
                    val valueStr = seg.bytes?.let { FormatUtils.formatBytes(it) + tag }
                        ?: "Tidak tersedia"
                    KeyValueRow(
                        label = seg.category,
                        value = valueStr,
                        valueColor = palette[idx % palette.size]
                    )
                    Text(
                        text = seg.sourceNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
            }
        }
    }
}
