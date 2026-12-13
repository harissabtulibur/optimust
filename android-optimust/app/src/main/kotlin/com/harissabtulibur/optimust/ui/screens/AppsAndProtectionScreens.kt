package com.harissabtulibur.optimust.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.util.LruCache
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.harissabtulibur.optimust.data.local.ChromeAlertEntity
import com.harissabtulibur.optimust.data.prefs.ActiveAppLimitOption
import com.harissabtulibur.optimust.data.prefs.OptimustSettings
import com.harissabtulibur.optimust.shizuku.ShizukuStatus
import com.harissabtulibur.optimust.system.ActiveLimitEvaluation
import com.harissabtulibur.optimust.system.AnalyzedAppInfo
import com.harissabtulibur.optimust.system.AppProcessStatus
import com.harissabtulibur.optimust.system.ChromeInspection
import com.harissabtulibur.optimust.system.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Bounded icon cache (max 48 icons) to keep memory footprint minimal on 4 GB RAM tablets
private object BoundedAppIconCache {
    val cache = LruCache<String, ImageBitmap>(48)
}

@Composable
fun AppIconImage(packageName: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var bitmap by remember(packageName) { mutableStateOf(BoundedAppIconCache.cache.get(packageName)) }

    LaunchedEffect(packageName) {
        if (bitmap == null) {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val drawable = context.packageManager.getApplicationIcon(packageName)
                    val w = drawable.intrinsicWidth.coerceIn(48, 96)
                    val h = drawable.intrinsicHeight.coerceIn(48, 96)
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bmp)
                    drawable.setBounds(0, 0, canvas.width, canvas.height)
                    drawable.draw(canvas)
                    bmp.asImageBitmap()
                }.getOrNull()
            }
            if (loaded != null) {
                BoundedAppIconCache.cache.put(packageName, loaded)
                bitmap = loaded
            }
        }
    }

    bitmap?.let {
        Image(
            bitmap = it,
            contentDescription = packageName,
            modifier = modifier
                .size(40.dp)
                .clip(RoundedCornerShape(8.dp))
        )
    }
}

enum class AppFilterMode(val label: String) {
    ALL("Semua"),
    USER("Aplikasi Pengguna"),
    ACTIVE("Aktif Baru-baru Ini"),
    PROTECTED("Dilindungi")
}

enum class AppSortMode(val label: String) {
    STATUS("Status"),
    NAME("Nama"),
    SIZE("Ukuran")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppAnalyzerScreen(
    apps: List<AnalyzedAppInfo>,
    isLoading: Boolean,
    hasUsageAccess: Boolean,
    settings: OptimustSettings,
    activeLimitEval: ActiveLimitEvaluation?,
    activeLimitDismissed: Boolean,
    onRequestUsageAccess: () -> Unit,
    onRefreshApps: (Boolean) -> Unit,
    onChangeActiveLimit: (ActiveAppLimitOption) -> Unit,
    onOpenForceClose: () -> Unit,
    onKeepAllAppsRunning: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf(AppFilterMode.USER) }
    var sortMode by remember { mutableStateOf(AppSortMode.STATUS) }
    var visibleLimit by remember { mutableIntStateOf(40) }

    val filtered = remember(apps, query, filterMode, sortMode) {
        apps.filter { app ->
            val matchesQuery = query.isBlank() ||
                app.appName.contains(query, ignoreCase = true) ||
                app.packageName.contains(query, ignoreCase = true)
            val matchesFilter = when (filterMode) {
                AppFilterMode.ALL -> true
                AppFilterMode.USER -> !app.isSystemApp
                AppFilterMode.ACTIVE -> app.status == AppProcessStatus.FOREGROUND ||
                    app.status == AppProcessStatus.RECENT_BACKGROUND
                AppFilterMode.PROTECTED -> app.protection.isProtected
            }
            matchesQuery && matchesFilter
        }.let { list ->
            when (sortMode) {
                AppSortMode.STATUS -> list
                AppSortMode.NAME -> list.sortedBy { it.appName.lowercase() }
                AppSortMode.SIZE -> list.sortedByDescending { it.appSizeBytes ?: -1L }
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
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
                title = "Batas Aplikasi Aktif (Active App Limit)",
                subtitle = "Pemantauan dan bantuan pengelolaan — bukan pembatasan mutlak seluruh proses Android"
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActiveAppLimitOption.entries.forEach { opt ->
                        FilterChip(
                            selected = settings.activeAppLimit == opt,
                            onClick = { onChangeActiveLimit(opt) },
                            label = { Text(opt.label) }
                        )
                    }
                }
                if (!hasUsageAccess) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Izin Akses Penggunaan (Usage Access) belum aktif. Tanpa izin ini, Android membatasi deteksi aplikasi foreground/background.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(onClick = onRequestUsageAccess) {
                        Text("Buka Pengaturan Usage Access")
                    }
                }
            }
        }

        item {
            OptimustCard(title = "Filter & Pencarian Aplikasi", subtitle = "Menampilkan ${filtered.size} dari ${apps.size} aplikasi") {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it; visibleLimit = 40 },
                    label = { Text("Cari nama atau package name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppFilterMode.entries.forEach { m ->
                        FilterChip(
                            selected = filterMode == m,
                            onClick = { filterMode = m; visibleLimit = 40 },
                            label = { Text(m.label) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppSortMode.entries.forEach { s ->
                        FilterChip(
                            selected = sortMode == s,
                            onClick = { sortMode = s },
                            label = { Text("Urut: ${s.label}") }
                        )
                    }
                    OutlinedButton(onClick = { onRefreshApps(false) }, enabled = !isLoading) {
                        Text(if (isLoading) "Memindai..." else "Segarkan")
                    }
                    OutlinedButton(onClick = { onRefreshApps(true) }, enabled = !isLoading) {
                        Text("Baca Memori (Shizuku)")
                    }
                }
            }
        }

        items(filtered.take(visibleLimit), key = { it.packageName }) { item ->
            OptimustCard(
                title = item.appName,
                subtitle = "${item.packageName} · ${item.categoryLabel}"
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIconImage(packageName = item.packageName)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        KeyValueRow("Status", item.status.label)
                        KeyValueRow("Memori", item.memoryNote)
                        KeyValueRow(
                            "Ukuran",
                            item.appSizeBytes?.let { FormatUtils.formatBytes(it) } ?: "Tidak tersedia"
                        )
                        KeyValueRow("Aktivitas", item.activitySummary)
                        if (item.protection.isProtected) {
                            Text(
                                text = "Dilindungi: ${item.protection.reasons.joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }
        }

        if (filtered.size > visibleLimit) {
            item {
                OutlinedButton(
                    onClick = { visibleLimit += 40 },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Muat 40 Aplikasi Berikutnya (${filtered.size - visibleLimit} tersisa)")
                }
            }
        }
    }
}

@Composable
fun ForceCloseManagerScreen(
    apps: List<AnalyzedAppInfo>,
    shizukuStatus: ShizukuStatus,
    feedback: String?,
    onForceStop: (List<AnalyzedAppInfo>) -> Unit,
    onDismissFeedback: () -> Unit,
    onRequestShizuku: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedPackages by remember { mutableStateOf(setOf<String>()) }
    var showConfirmDialog by remember { mutableStateOf(false) }

    val candidates = remember(apps, query) {
        apps.filter { app ->
            !app.isSystemApp &&
                (query.isBlank() ||
                    app.appName.contains(query, ignoreCase = true) ||
                    app.packageName.contains(query, ignoreCase = true))
        }
    }

    val selectedApps = remember(candidates, selectedPackages) {
        candidates.filter { it.packageName in selectedPackages && !it.protection.isProtected }
    }

    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            title = { Text("Konfirmasi Force-Stop Manual") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Force-stop akan menghentikan proses aplikasi yang dipilih secara paksa dan dapat menyebabkan hilangnya aktivitas atau data yang belum disimpan di dalam aplikasi tersebut."
                    )
                    Text(
                        "Aplikasi yang akan dihentikan (${selectedApps.size}):\n" +
                            selectedApps.joinToString("\n") { "• ${it.appName} (${it.packageName})" },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDialog = false
                        onForceStop(selectedApps)
                        selectedPackages = emptySet()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Hentikan Sekarang")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDialog = false }) {
                    Text("Batalkan")
                }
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
                title = "Force Close Manager (Manual)",
                subtitle = "Optimust tidak pernah melakukan force-stop secara otomatis tanpa persetujuan Anda"
            ) {
                if (shizukuStatus !is ShizukuStatus.Connected) {
                    Text(
                        text = "Shizuku belum terhubung. Penghentian paksa langsung memerlukan izin Shizuku aktif. Anda masih dapat meninjau daftar aplikasi di bawah.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(onClick = onRequestShizuku) {
                        Text("Hubungkan / Minta Izin Shizuku")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                if (!feedback.isNullOrBlank()) {
                    Text(
                        text = "Hasil Tindakan:\n$feedback",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    TextButton(onClick = onDismissFeedback) { Text("Tutup Pesan") }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Cari aplikasi") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { showConfirmDialog = true },
                    enabled = selectedApps.isNotEmpty() && shizukuStatus is ShizukuStatus.Connected,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Force-Stop ${selectedApps.size} Aplikasi Terpilih")
                }
            }
        }

        items(candidates.take(80), key = { it.packageName }) { item ->
            val isProtected = item.protection.isProtected
            val isChecked = item.packageName in selectedPackages
            OptimustCard(
                title = item.appName,
                subtitle = "${item.packageName} · ${item.status.label}"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = isChecked,
                        enabled = !isProtected,
                        onCheckedChange = { checked ->
                            selectedPackages = if (checked) {
                                selectedPackages + item.packageName
                            } else {
                                selectedPackages - item.packageName
                            }
                        }
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    AppIconImage(packageName = item.packageName)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isProtected) {
                                "Dilindungi: ${item.protection.reasons.joinToString(", ")}"
                            } else {
                                item.activitySummary
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isProtected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Ukuran: ${item.appSizeBytes?.let { FormatUtils.formatBytes(it) } ?: "Tidak tersedia"} · Memori: ${item.memoryNote}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ChromeManagerScreen(
    inspection: ChromeInspection?,
    alerts: List<ChromeAlertEntity>,
    thresholdMb: Int,
    shizukuStatus: ShizukuStatus,
    onThresholdChange: (Int) -> Unit,
    onInspect: () -> Unit,
    onOpenChromeSettings: () -> Unit,
    onForceStopChrome: () -> Unit
) {
    var confirmStop by remember { mutableStateOf(false) }
    val fmt = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())

    LaunchedEffect(Unit) {
        onInspect()
    }

    if (confirmStop) {
        AlertDialog(
            onDismissRequest = { confirmStop = false },
            title = { Text("Konfirmasi Force-Stop Chrome") },
            text = {
                Text("Menghentikan paksa Google Chrome akan menutup proses dan tab aktif saat ini. Cache, cookies, riwayat, sandi, dan data situs Anda TIDAK akan dihapus.")
            },
            confirmButton = {
                Button(
                    onClick = { confirmStop = false; onForceStopChrome() },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Force-Stop Chrome")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmStop = false }) { Text("Batalkan") }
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
                title = "Google Chrome Manager",
                subtitle = "Optimust tidak menghitung RAM per tab jika Android tidak menyediakannya, dan tidak pernah menghapus cache, cookies, riwayat, sandi, atau data situs"
            ) {
                if (inspection == null) {
                    Text("Memeriksa Google Chrome...", style = MaterialTheme.typography.bodyMedium)
                } else {
                    KeyValueRow("Terpasang", if (inspection.isInstalled) "Ya (v${inspection.versionName})" else "Tidak")
                    KeyValueRow("Status", if (inspection.isStopped) "Stopped" else "Aktif / Terpasang")
                    KeyValueRow("Penggunaan Memori", inspection.memoryStatusNote)
                    KeyValueRow("Ambang Peringatan", "${inspection.thresholdMb} MB")
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = inspection.recommendation,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (inspection.isOverThreshold) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text("Atur Ambang Peringatan Chrome: $thresholdMb MB", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = thresholdMb.toFloat(),
                    onValueChange = { onThresholdChange(it.toInt()) },
                    valueRange = 250f..1500f
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onInspect) { Text("Periksa Ulang") }
                    OutlinedButton(onClick = onOpenChromeSettings) { Text("Buka Pengaturan Chrome") }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { confirmStop = true },
                    enabled = shizukuStatus is ShizukuStatus.Connected && inspection?.isInstalled == true,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Force-Stop Chrome Manual")
                }
            }
        }

        item {
            Text("Riwayat Peringatan Chrome (${alerts.size})", style = MaterialTheme.typography.titleMedium)
        }

        items(alerts, key = { it.id }) { alert ->
            OptimustCard(
                title = fmt.format(Date(alert.timestampMillis)),
                subtitle = alert.message
            ) {}
        }
    }
}

@Composable
fun SmartProtectionScreen(
    apps: List<AnalyzedAppInfo>,
    onToggleManualProtect: (AnalyzedAppInfo, Boolean) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val userAndProtected = remember(apps, query) {
        apps.filter {
            (query.isBlank() || it.appName.contains(query, ignoreCase = true) || it.packageName.contains(query, ignoreCase = true)) &&
                (!it.isSystemApp || it.protection.isProtected)
        }.sortedByDescending { it.protection.isProtected }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OptimustCard(
                title = "Smart App Protection",
                subtitle = "Melindungi aplikasi penting dari rekomendasi penghentian — aplikasi background tidak otomatis dianggap bermasalah"
            ) {
                Text(
                    text = "Kategori yang dilindungi otomatis:\n" +
                        "• Launcher default perangkat\n" +
                        "• System UI & komponen inti Android\n" +
                        "• Keyboard (Input Method) yang aktif\n" +
                        "• Layanan Aksesibilitas (Accessibility Services)\n" +
                        "• Aplikasi Foreground yang sedang digunakan\n" +
                        "• Layanan Shizuku dan daftar perlindungan manual Anda",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Cari aplikasi untuk dilindungi/kelola") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        items(userAndProtected.take(80), key = { it.packageName }) { item ->
            val autoReasons = item.protection.reasons.filter { it != "Dilindungi manual oleh pengguna" }
            val isManual = "Dilindungi manual oleh pengguna" in item.protection.reasons
            OptimustCard(
                title = item.appName,
                subtitle = item.packageName
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (item.protection.isProtected) {
                                "Dilindungi: ${item.protection.reasons.joinToString(", ")}"
                            } else {
                                "Tidak masuk daftar perlindungan otomatis"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (item.protection.isProtected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = item.protection.isProtected,
                        enabled = autoReasons.isEmpty(),
                        onCheckedChange = { checked ->
                            onToggleManualProtect(item, checked)
                        }
                    )
                }
                if (autoReasons.isNotEmpty() && !isManual) {
                    Text(
                        text = "Perlindungan otomatis sistem tidak dapat dinonaktifkan demi stabilitas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
