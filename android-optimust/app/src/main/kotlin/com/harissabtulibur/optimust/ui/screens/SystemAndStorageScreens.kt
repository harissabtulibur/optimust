package com.harissabtulibur.optimust.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.harissabtulibur.optimust.system.BenchmarkOutput
import com.harissabtulibur.optimust.system.CleanableFileItem
import com.harissabtulibur.optimust.system.CleanerScanResult
import com.harissabtulibur.optimust.system.DeviceHardwareInfo
import com.harissabtulibur.optimust.system.DiagnosticFinding
import com.harissabtulibur.optimust.system.FormatUtils
import com.harissabtulibur.optimust.system.MetadataCheckStatus
import com.harissabtulibur.optimust.system.SdMetadataCheckResult
import com.harissabtulibur.optimust.system.SdReadWriteMode
import com.harissabtulibur.optimust.system.SdReadWriteProgress
import com.harissabtulibur.optimust.system.SdReadWriteResult
import com.harissabtulibur.optimust.system.SdTestOutcomeStatus
import com.harissabtulibur.optimust.system.StorageMediaType
import com.harissabtulibur.optimust.system.StorageVolumeReport
import java.io.OutputStream
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SystemInformationScreen(
    info: DeviceHardwareInfo?,
    reportTextProvider: () -> String,
    onWritePdf: (OutputStream) -> Boolean,
    onRefresh: () -> Unit
) {
    val context = LocalContext.current
    var statusNotice by remember { mutableStateOf<String?>(null) }

    val txtLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(reportTextProvider().toByteArray(Charsets.UTF_8))
                }
                true
            }.getOrDefault(false)
            statusNotice = if (ok) "Laporan TXT berhasil disimpan." else "Gagal menyimpan laporan TXT."
        }
    }

    val pdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    onWritePdf(out)
                } ?: false
            }.getOrDefault(false)
            statusNotice = if (ok) "Laporan PDF berhasil dibuat." else "Gagal membuat laporan PDF."
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OptimustCard(
                title = "System Information Center",
                subtitle = "Tanpa IMEI, serial number, atau identifier pribadi. Data yang dibatasi sistem ditampilkan sebagai 'Tidak tersedia'."
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onRefresh) { Text("Refresh Information") }
                    OutlinedButton(onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Optimust System Info", reportTextProvider()))
                        statusNotice = "Informasi sistem disalin ke clipboard."
                    }) { Text("Copy System Information") }
                    Button(onClick = { txtLauncher.launch("optimust_system_report.txt") }) {
                        Text("Generate TXT Report")
                    }
                    Button(onClick = { pdfLauncher.launch("optimust_system_report.pdf") }) {
                        Text("Generate PDF Report")
                    }
                }
                if (!statusNotice.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(statusNotice!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                }
            }
        }

        if (info == null) {
            item {
                OptimustCard(title = "Memuat Informasi Perangkat...") {
                    Text("Sedang mengumpulkan data perangkat keras...", style = MaterialTheme.typography.bodyMedium)
                }
            }
        } else {
            item {
                OptimustCard(title = "Informasi Perangkat") {
                    KeyValueRow("Manufacturer", info.manufacturer)
                    KeyValueRow("Device Model", info.model)
                    KeyValueRow("Codename", info.deviceCodename)
                    KeyValueRow("Board", info.board)
                    KeyValueRow("Brand", info.brand)
                    KeyValueRow("Hardware", info.hardware)
                    KeyValueRow("Build Info", info.buildFingerprintSummary)
                }
            }
            item {
                OptimustCard(title = "CPU") {
                    KeyValueRow("Prosesor / SoC", info.cpuModel)
                    KeyValueRow("Arsitektur", info.cpuArchitecture)
                    KeyValueRow("Jumlah Core", "${info.cpuCores}")
                    KeyValueRow("Frekuensi CPU", info.cpuFrequenciesMhz)
                    KeyValueRow("CPU Usage", info.cpuUsageText)
                }
            }
            item {
                OptimustCard(title = "GPU") {
                    KeyValueRow("GPU Vendor", info.gpuVendor)
                    KeyValueRow("GPU Renderer", info.gpuRenderer)
                    KeyValueRow("OpenGL ES", info.openGlEsVersion)
                    KeyValueRow("Vulkan", info.vulkanSupport)
                    KeyValueRow("Driver Info", info.gpuDriverInfo)
                }
            }
            item {
                OptimustCard(title = "RAM") {
                    KeyValueRow("Total RAM", info.totalRam)
                    KeyValueRow("Used RAM", info.usedRam)
                    KeyValueRow("Available RAM", info.availableRam)
                    KeyValueRow("zRAM", info.zramInfo)
                    KeyValueRow("Swap", info.swapInfo)
                    KeyValueRow("Memory Pressure", info.memoryPressure)
                }
            }
            item {
                OptimustCard(title = "Android & Sistem") {
                    KeyValueRow("Android Version", info.androidVersion)
                    KeyValueRow("API Level", "${info.apiLevel}")
                    KeyValueRow("Security Patch", info.securityPatch)
                    KeyValueRow("Build Number", info.buildNumber)
                    KeyValueRow("Kernel Version", info.kernelVersion)
                    KeyValueRow("One UI Version", info.oneUiVersion)
                }
            }
            item {
                OptimustCard(title = "Battery & Thermal") {
                    KeyValueRow("Battery Level", info.batteryLevelPercent?.let { "$it%" } ?: "Tidak tersedia")
                    KeyValueRow("Charging Status", info.chargingStatus)
                    KeyValueRow(
                        "Battery Temp",
                        info.batteryTempCelsius?.let { "${String.format(Locale.US, "%.1f", it)} °C" }
                            ?: "Tidak tersedia"
                    )
                    KeyValueRow("Voltage", info.batteryVoltageMv?.let { "$it mV" } ?: "Tidak tersedia")
                    KeyValueRow("Thermal Status", info.thermalStatus)
                }
            }
            item {
                OptimustCard(title = "Display") {
                    KeyValueRow("Screen Resolution", info.screenResolution)
                    KeyValueRow("Pixel Density", "${info.pixelDensityDpi} dpi")
                    KeyValueRow("Refresh Rate", info.refreshRateHz)
                    KeyValueRow("Display Size", info.displaySizeInches)
                }
            }
        }
    }
}

@Composable
fun StorageCenterScreen(
    volumes: List<StorageVolumeReport>,
    diagnostics: List<DiagnosticFinding>,
    onRefresh: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OptimustCard(
                title = "Storage Information Center",
                subtitle = "Membedakan kapasitas yang dilaporkan sistem (StorageManager/StatFs) dari kapasitas fisik chip sebenarnya"
            ) {
                OutlinedButton(onClick = onRefresh) {
                    Text("Segarkan Volume Penyimpanan")
                }
            }
        }

        items(volumes, key = { it.id }) { vol ->
            OptimustCard(title = vol.label, subtitle = vol.mediaType.label) {
                vol.usedPercent?.let { pct ->
                    LinearProgressIndicator(
                        progress = { (pct / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
                KeyValueRow(
                    "Kapasitas Dilaporkan Sistem",
                    vol.reportedTotalBytes?.let { FormatUtils.formatBytes(it) } ?: "Tidak tersedia"
                )
                KeyValueRow(
                    "Terpakai",
                    vol.usedBytes?.let { FormatUtils.formatBytes(it) } ?: "Tidak tersedia"
                )
                KeyValueRow(
                    "Tersedia",
                    vol.availableBytes?.let { FormatUtils.formatBytes(it) } ?: "Tidak tersedia"
                )
                KeyValueRow(
                    "Persentase Penggunaan",
                    vol.usedPercent?.let { "${String.format(Locale.US, "%.1f", it)}%" } ?: "Tidak tersedia"
                )
                KeyValueRow("Filesystem", vol.filesystemType)
                KeyValueRow("Mount State", vol.mountState)
                KeyValueRow(
                    "Akses Tulis",
                    when (vol.isReadOnly) {
                        true -> "Read-Only"
                        false -> "Writable"
                        null -> "Tidak tersedia"
                    }
                )
                KeyValueRow("Removable", if (vol.isRemovable) "Ya" else "Tidak")
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = vol.capacityNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            OptimustCard(
                title = "Storage Diagnostics",
                subtitle = "Optimust tidak dapat membaca kesehatan fisik atau atribut SMART semua jenis kartu SD dan tidak mengarang data kesehatan media"
            ) {
                diagnostics.forEach { d ->
                    val color = when (d.severity) {
                        "ERROR" -> MaterialTheme.colorScheme.error
                        "WARNING" -> MaterialTheme.colorScheme.tertiary
                        else -> MaterialTheme.colorScheme.secondary
                    }
                    Text(
                        text = "[${d.severity}] ${d.volumeLabel} (${d.code}): ${d.message}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = color,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SdCardCheckerScreen(
    volumes: List<StorageVolumeReport>,
    metadataResult: SdMetadataCheckResult?,
    safUri: Uri?,
    progress: SdReadWriteProgress,
    rwResult: SdReadWriteResult?,
    actionMessage: String?,
    onSetSafUri: (Uri?) -> Unit,
    onRunOptionA: (StorageVolumeReport?) -> Unit,
    onRunOptionB: (Boolean, StorageVolumeReport, SdReadWriteMode, Long) -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onApproveCleanup: () -> Unit
) {
    val context = LocalContext.current
    val sdVolumes = remember(volumes) {
        volumes.filter { it.isRemovable || it.mediaType == StorageMediaType.SD_CARD }
    }
    var selectedVolume by remember(sdVolumes) { mutableStateOf(sdVolumes.firstOrNull()) }
    var selectedMode by remember { mutableStateOf(SdReadWriteMode.QUICK) }
    var showWarningModal by remember { mutableStateOf(false) }
    var consentChecked by remember { mutableStateOf(false) }

    val safLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            onSetSafUri(uri)
        }
    }

    if (showWarningModal) {
        AlertDialog(
            onDismissRequest = { showWarningModal = false },
            title = { Text("PERINGATAN: TES BACA-TULIS KARTU SD") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Tes ini akan menulis data sementara ke kartu SD dan membaca ulang data tersebut untuk memverifikasi kapasitas sebenarnya.\n\n" +
                            "Peringatan risiko:\n" +
                            "• Proses ini menggunakan ruang kosong pada kartu SD.\n" +
                            "• Jangan mencabut kartu SD selama pengujian.\n" +
                            "• Gangguan daya, kerusakan kartu, kegagalan sistem, atau kesalahan media penyimpanan dapat menyebabkan kehilangan atau kerusakan data.\n" +
                            "• Selalu cadangkan file penting sebelum memulai.\n" +
                            "• File tes yang dibuat Optimust akan dibersihkan setelah proses selesai jika pengguna menyetujui pembersihannya.\n" +
                            "• Optimust tidak boleh menghapus file pribadi pengguna.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = consentChecked,
                            onCheckedChange = { consentChecked = it }
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "Saya memahami risiko dan sudah mencadangkan data penting.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = consentChecked && selectedVolume != null,
                    onClick = {
                        val vol = selectedVolume ?: return@Button
                        showWarningModal = false
                        val approvedCap = when (selectedMode) {
                            SdReadWriteMode.QUICK -> 256L * 1024L * 1024L
                            SdReadWriteMode.STANDARD -> 1024L * 1024L * 1024L
                            SdReadWriteMode.FULL -> (vol.availableBytes ?: 0L)
                        }
                        onRunOptionB(consentChecked, vol, selectedMode, approvedCap)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Saya Mengerti, Lanjutkan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showWarningModal = false }) {
                    Text("Batalkan")
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            OptimustCard(
                title = "Pilih Media SD Card",
                subtitle = "Dua metode terpisah: Pemeriksaan Metadata Tanpa Tulis (Opsi A) dan Uji Baca-Tulis Kapasitas Nyata (Opsi B)"
            ) {
                if (sdVolumes.isEmpty()) {
                    Text(
                        text = "Tidak ada SD card atau volume eksternal yang terdeteksi saat ini. Pasang kartu SD lalu segarkan Storage Center.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        sdVolumes.forEach { vol ->
                            FilterChip(
                                selected = selectedVolume?.id == vol.id,
                                onClick = { selectedVolume = vol },
                                label = { Text("${vol.label} (${FormatUtils.formatBytes(vol.reportedTotalBytes ?: -1)})") }
                            )
                        }
                    }
                }
                if (!actionMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(actionMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // OPSI A — QUICK METADATA CHECK
        item {
            OptimustCard(
                title = "Opsi A — Quick Metadata Check (Baca-Saja / Aman)",
                subtitle = "Hanya membaca metadata Android tanpa membuat file, tanpa menulis, tanpa menghapus, dan tanpa mengubah isi kartu"
            ) {
                Button(onClick = { onRunOptionA(selectedVolume) }) {
                    Text("Jalankan Opsi A (Quick Metadata Check)")
                }

                metadataResult?.let { res ->
                    Spacer(modifier = Modifier.height(12.dp))
                    KeyValueRow("Status Pemeriksaan", res.status.label)
                    KeyValueRow("Label Volume", res.volumeLabel)
                    KeyValueRow("Kapasitas Dilaporkan", res.reportedTotalBytes?.let { FormatUtils.formatBytes(it) } ?: "Tidak tersedia")
                    KeyValueRow("Tersedia", res.availableBytes?.let { FormatUtils.formatBytes(it) } ?: "Tidak tersedia")
                    KeyValueRow("Terpakai", res.usedBytes?.let { FormatUtils.formatBytes(it) } ?: "Tidak tersedia")
                    KeyValueRow("Filesystem", res.filesystem)
                    KeyValueRow("Mount State", res.mountState)
                    KeyValueRow("Removable", if (res.isRemovable) "Ya" else "Tidak")
                    KeyValueRow("UUID", res.uuid ?: "Tidak tersedia")
                    Spacer(modifier = Modifier.height(6.dp))
                    res.findings.forEach { f ->
                        Text("• $f", style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Text(
                            text = res.mandatoryDisclaimer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }

        // OPSI B — REAL CAPACITY READ-WRITE TEST
        item {
            OptimustCard(
                title = "Opsi B — Real Capacity Read-Write Test",
                subtitle = "Menguji kapasitas fisik nyata melalui folder khusus SAF (${com.harissabtulibur.optimust.system.SdCardCheckerEngine.TEST_FOLDER_NAME}) dengan verifikasi SHA-256"
            ) {
                OutlinedButton(onClick = { safLauncher.launch(null) }) {
                    Text(if (safUri == null) "1. Pilih Folder Root SD Card (Izin SAF)" else "Izin SAF Aktif (Ganti Folder)")
                }
                if (safUri != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "URI SAF: ${safUri.lastPathSegment ?: safUri}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text("2. Pilih Mode Pengujian:", style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SdReadWriteMode.entries.forEach { mode ->
                        FilterChip(
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode },
                            label = { Text(mode.label) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = selectedMode.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                selectedVolume?.availableBytes?.let { avail ->
                    val target = minOf(selectedMode.maxTargetBytes, (avail - 64L * 1024L * 1024L).coerceAtLeast(0L))
                    val estSeconds = (target / (15.0 * 1024.0 * 1024.0)).toInt().coerceAtLeast(1)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Estimasi ukuran uji aman: ${FormatUtils.formatBytes(target)} · Estimasi awal: ~${estSeconds} detik (tergantung kecepatan kartu).",
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                if (!progress.isRunning) {
                    Button(
                        onClick = {
                            consentChecked = false
                            showWarningModal = true
                        },
                        enabled = selectedVolume != null && safUri != null,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("3. Mulai Tes Baca-Tulis (Tampilkan Peringatan)")
                    }
                } else {
                    Text(progress.phase, style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    val ratio = if (progress.blocksTotal > 0) {
                        progress.blocksCompleted.toFloat() / progress.blocksTotal.toFloat()
                    } else 0f
                    LinearProgressIndicator(
                        progress = { ratio.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Blok ${progress.blocksCompleted}/${progress.blocksTotal} · Write: ${String.format(Locale.US, "%.1f", progress.currentWriteSpeedMb)} MB/s · Read: ${String.format(Locale.US, "%.1f", progress.currentReadSpeedMb)} MB/s",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (progress.isPaused) {
                            Button(onClick = onResume) { Text("Lanjutkan") }
                        } else {
                            OutlinedButton(onClick = onPause) { Text("Pause") }
                        }
                        Button(
                            onClick = onCancel,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) {
                            Text("Cancel")
                        }
                    }
                }

                rwResult?.let { res ->
                    Spacer(modifier = Modifier.height(14.dp))
                    val statusColor = when (res.status) {
                        SdTestOutcomeStatus.PASS -> MaterialTheme.colorScheme.secondary
                        SdTestOutcomeStatus.WARNING -> MaterialTheme.colorScheme.tertiary
                        SdTestOutcomeStatus.FAIL -> MaterialTheme.colorScheme.error
                    }
                    KeyValueRow("Status Hasil", res.status.label, statusColor)
                    KeyValueRow("Kapasitas Dilaporkan", FormatUtils.formatBytes(res.reportedTotalBytes))
                    KeyValueRow("Target Kapasitas Diuji", FormatUtils.formatBytes(res.testedTargetBytes))
                    KeyValueRow("Berhasil Ditulis", FormatUtils.formatBytes(res.writtenBytes))
                    KeyValueRow("Berhasil Dibaca Ulang", FormatUtils.formatBytes(res.readBytes))
                    KeyValueRow("Berhasil Diverifikasi", FormatUtils.formatBytes(res.verifiedBytes))
                    KeyValueRow("Blok Berhasil / Gagal", "${res.blocksPassed} berhasil · ${res.blocksFailed} gagal")
                    KeyValueRow("Data Mismatch", "${res.dataMismatchCount}")
                    KeyValueRow("Write Speed", "${String.format(Locale.US, "%.2f", res.writeSpeedMbPerSec)} MB/s")
                    KeyValueRow("Read Speed", "${String.format(Locale.US, "%.2f", res.readSpeedMbPerSec)} MB/s")
                    KeyValueRow("Durasi Pengujian", "${res.durationMillis / 1000.0} detik")
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(res.conclusion, style = MaterialTheme.typography.bodyMedium, color = statusColor)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(res.safLimitationNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (res.createdTestFiles.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(onClick = onApproveCleanup) {
                            Text("Bersihkan ${res.createdTestFiles.size} File Tes Optimust Saja")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StorageBenchmarkScreen(
    volumes: List<StorageVolumeReport>,
    isRunning: Boolean,
    latestResult: BenchmarkOutput?,
    errorMessage: String?,
    sampleMb: Int,
    onRunInternal: () -> Unit,
    onRunSaf: (Uri, String, String) -> Unit
) {
    val context = LocalContext.current
    var pendingSafTarget by remember { mutableStateOf<StorageVolumeReport?>(null) }
    var showPreTestWarning by remember { mutableStateOf(false) }

    val safLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        val vol = pendingSafTarget
        if (uri != null && vol != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            onRunSaf(uri, vol.label, vol.mediaType.label)
        }
    }

    if (showPreTestWarning) {
        AlertDialog(
            onDismissRequest = { showPreTestWarning = false },
            title = { Text("Peringatan Storage Benchmark") },
            text = {
                Text("Benchmark akan membuat file uji sementara ($sampleMb MB) milik Optimust lalu menghapusnya kembali. File pribadi tidak tersentuh. Hasil hanya menggambarkan kecepatan transfer saat ini, bukan kesehatan atau umur fisik NAND.")
            },
            confirmButton = {
                Button(onClick = {
                    showPreTestWarning = false
                    val target = pendingSafTarget
                    if (target == null) {
                        onRunInternal()
                    } else {
                        safLauncher.launch(null)
                    }
                }) { Text("Jalankan Benchmark") }
            },
            dismissButton = {
                TextButton(onClick = { showPreTestWarning = false }) { Text("Batalkan") }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OptimustCard(
                title = "Storage Benchmark",
                subtitle = "Modul terpisah dari SD Card Checker. Menggunakan buffer kecil ($sampleMb MB sampel) agar tablet RAM 4 GB tetap responsif"
            ) {
                Button(
                    onClick = {
                        pendingSafTarget = null
                        showPreTestWarning = true
                    },
                    enabled = !isRunning
                ) {
                    Text(if (isRunning) "Sedang Menguji..." else "Benchmark Internal Storage")
                }
                Spacer(modifier = Modifier.height(8.dp))
                volumes.filter { it.isRemovable || it.mediaType != StorageMediaType.INTERNAL }.forEach { vol ->
                    OutlinedButton(
                        onClick = {
                            pendingSafTarget = vol
                            showPreTestWarning = true
                        },
                        enabled = !isRunning,
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Text("Benchmark ${vol.label} (${vol.mediaType.label}) via SAF")
                    }
                }
                if (!errorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(errorMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }

        latestResult?.let { res ->
            item {
                OptimustCard(title = "Hasil Benchmark: ${res.volumeLabel}", subtitle = res.mediaType) {
                    KeyValueRow("Sequential Write", "${String.format(Locale.US, "%.2f", res.seqWriteMbPerSec)} MB/s")
                    KeyValueRow("Sequential Read", "${String.format(Locale.US, "%.2f", res.seqReadMbPerSec)} MB/s")
                    KeyValueRow(
                        "Random 4K Write",
                        res.randomWriteMbPerSec?.let { "${String.format(Locale.US, "%.2f", it)} MB/s" }
                            ?: "Tidak tersedia via SAF"
                    )
                    KeyValueRow(
                        "Random 4K Read",
                        res.randomReadMbPerSec?.let { "${String.format(Locale.US, "%.2f", it)} MB/s" }
                            ?: "Tidak tersedia via SAF"
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(res.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun StorageCleanerScreen(
    isScanning: Boolean,
    scanResult: CleanerScanResult?,
    message: String?,
    onScanDirectory: (Uri) -> Unit,
    onDeleteApproved: (List<CleanableFileItem>, Uri?) -> Unit
) {
    val context = LocalContext.current
    var activeUri by remember { mutableStateOf<Uri?>(null) }
    var selectedUris by remember { mutableStateOf(setOf<Uri>()) }
    var showConfirmDelete by remember { mutableStateOf(false) }

    val safLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            activeUri = uri
            selectedUris = emptySet()
            onScanDirectory(uri)
        }
    }

    val allCandidates = remember(scanResult) {
        if (scanResult == null) emptyList()
        else scanResult.tempFiles + scanResult.duplicateFiles + scanResult.largeFiles
    }

    val selectedItems = remember(allCandidates, selectedUris) {
        allCandidates.filter { it.uri in selectedUris }
    }

    if (showConfirmDelete) {
        val totalSize = selectedItems.sumOf { it.sizeBytes }
        AlertDialog(
            onDismissRequest = { showConfirmDelete = false },
            title = { Text("Konfirmasi Penghapusan File") },
            text = {
                Text(
                    "Anda akan menghapus ${selectedItems.size} file terpilih (${FormatUtils.formatBytes(totalSize)}). Tindakan ini permanen dan tidak bisa dibatalkan."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDelete = false
                        onDeleteApproved(selectedItems, activeUri)
                        selectedUris = emptySet()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Hapus File Terpilih") }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDelete = false }) { Text("Batalkan") }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OptimustCard(
                title = "Storage Cleaner (Aman & Manual)",
                subtitle = "Tidak pernah menghapus data secara otomatis dan tidak menyentuh folder data aplikasi/database"
            ) {
                Button(onClick = { safLauncher.launch(null) }, enabled = !isScanning) {
                    Text(if (isScanning) "Memindai..." else "Pilih Folder untuk Dipindai (SAF)")
                }
                if (!message.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                if (selectedItems.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { showConfirmDelete = true },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Hapus ${selectedItems.size} File (${FormatUtils.formatBytes(selectedItems.sumOf { it.sizeBytes })})")
                    }
                }
            }
        }

        scanResult?.let { res ->
            item {
                OptimustCard(
                    title = "Ringkasan Pemindaian (${res.scannedFilesCount} file diperiksa)",
                    subtitle = "Folder pemakan ruang terbesar"
                ) {
                    if (res.largeFolders.isEmpty()) {
                        Text("Tidak ada sub-folder besar terdeteksi.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        res.largeFolders.forEach { folder ->
                            KeyValueRow(
                                label = "${folder.name} (${folder.fileCount} file)",
                                value = FormatUtils.formatBytes(folder.totalBytes)
                            )
                        }
                    }
                }
            }

            items(allCandidates, key = { "${it.type.name}_${it.uri}" }) { item ->
                val checked = item.uri in selectedUris
                OptimustCard(
                    title = item.name,
                    subtitle = "${item.type.label} · ${FormatUtils.formatBytes(item.sizeBytes)}"
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { c ->
                                selectedUris = if (c) selectedUris + item.uri else selectedUris - item.uri
                            }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Lokasi: ${item.relativePath}", style = MaterialTheme.typography.bodySmall)
                            item.sha256Hint?.let {
                                Text("Hash parsial: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
