package com.harissabtulibur.optimust.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.harissabtulibur.optimust.shizuku.ShizukuStatus
import com.harissabtulibur.optimust.system.ActiveLimitEvaluation

@Composable
fun OptimustCard(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
fun KeyValueRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.45f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = valueColor,
            modifier = Modifier.weight(0.55f)
        )
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
}

@Composable
fun LightweightTrendChart(
    samples: List<Pair<Float, Float?>>,
    modifier: Modifier = Modifier
) {
    val ramColor = MaterialTheme.colorScheme.primary
    val cpuColor = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.outline

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("RAM %", style = MaterialTheme.typography.labelMedium, color = ramColor)
            Text("CPU % (jika tersedia)", style = MaterialTheme.typography.labelMedium, color = cpuColor)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
                    val y = h * frac
                    drawLine(
                        color = gridColor.copy(alpha = 0.4f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1f
                    )
                }
                if (samples.size >= 2) {
                    val stepX = w / (samples.size - 1).coerceAtLeast(1)
                    val ramPath = Path()
                    samples.forEachIndexed { idx, (ramPct, _) ->
                        val x = idx * stepX
                        val y = h - (ramPct.coerceIn(0f, 100f) / 100f) * h
                        if (idx == 0) ramPath.moveTo(x, y) else ramPath.lineTo(x, y)
                    }
                    drawPath(
                        path = ramPath,
                        color = ramColor,
                        style = Stroke(width = 3f, cap = StrokeCap.Round)
                    )

                    val cpuPoints = samples.mapIndexedNotNull { idx, (_, cpu) ->
                        cpu?.let { idx to it }
                    }
                    if (cpuPoints.size >= 2) {
                        val cpuPath = Path()
                        cpuPoints.forEachIndexed { cIdx, (idx, cpuPct) ->
                            val x = idx * stepX
                            val y = h - (cpuPct.coerceIn(0f, 100f) / 100f) * h
                            if (cIdx == 0) cpuPath.moveTo(x, y) else cpuPath.lineTo(x, y)
                        }
                        drawPath(
                            path = cpuPath,
                            color = cpuColor,
                            style = Stroke(width = 2.5f, cap = StrokeCap.Round)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ShizukuStatusCard(
    status: ShizukuStatus,
    onRequestPermission: () -> Unit,
    onRefresh: () -> Unit
) {
    val (title, detail, tone) = when (status) {
        ShizukuStatus.NotInstalled -> Triple(
            "Shizuku Tidak Terpasang",
            "Pemantauan RAM, sistem, dan penyimpanan tetap berjalan normal. Untuk fitur force-stop manual melalui Shizuku, pasang aplikasi Shizuku resmi terlebih dahulu.",
            MaterialTheme.colorScheme.tertiary
        )
        ShizukuStatus.ServiceNotRunning -> Triple(
            "Layanan Shizuku Belum Aktif",
            "Aplikasi Shizuku terpasang tetapi layanan Binder belum berjalan. Aktifkan melalui Wireless Debugging (Android 11+) atau ADB komputer.",
            MaterialTheme.colorScheme.tertiary
        )
        ShizukuStatus.PermissionRequired -> Triple(
            "Izin Shizuku Diperlukan",
            "Layanan Shizuku aktif. Berikan izin kepada Optimust agar fitur pengelolaan aplikasi yang diizinkan sistem dapat digunakan.",
            MaterialTheme.colorScheme.primary
        )
        ShizukuStatus.PermissionDenied -> Triple(
            "Izin Shizuku Ditolak",
            "Anda menolak izin Shizuku. Fitur pemantauan dasar tetap berjalan tanpa Shizuku. Anda dapat mengizinkannya kapan saja lewat aplikasi Shizuku.",
            MaterialTheme.colorScheme.error
        )
        ShizukuStatus.Connecting -> Triple(
            "Menghubungkan Binder Shizuku...",
            "Sedang mengikat OptimustUserService.",
            MaterialTheme.colorScheme.primary
        )
        is ShizukuStatus.Connected -> Triple(
            "Shizuku Terhubung (${status.modeLabel})",
            "Shizuku bukan root dan tetap mengikuti batasan izin Android/SELinux. Tindakan force-stop hanya berjalan saat Anda menekan konfirmasi manual.",
            MaterialTheme.colorScheme.secondary
        )
        is ShizukuStatus.Error -> Triple(
            "Koneksi Shizuku Bermasalah",
            status.message,
            MaterialTheme.colorScheme.error
        )
    }

    OptimustCard(title = "Status Integrasi Shizuku", subtitle = title) {
        Text(text = detail, style = MaterialTheme.typography.bodyMedium, color = tone)
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (status is ShizukuStatus.PermissionRequired || status is ShizukuStatus.PermissionDenied) {
                Button(onClick = onRequestPermission) {
                    Text("Minta Izin Shizuku")
                }
            }
            OutlinedButton(onClick = onRefresh) {
                Text("Periksa Ulang Status")
            }
        }
        if (status !is ShizukuStatus.Connected) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Panduan Aktivasi Shizuku via Wireless Debugging (Pengguna Awam):\n" +
                    "1. Buka Pengaturan Tablet -> Tentang Tablet -> Ketuk 'Nomor Versi / Build Number' 7x untuk mengaktifkan Opsi Pengembang.\n" +
                    "2. Masuk ke Opsi Pengembang -> Aktifkan 'USB Debugging' dan 'Wireless Debugging'.\n" +
                    "3. Buka aplikasi Shizuku -> Pilih 'Start via Wireless Debugging' -> Ketuk 'Pairing' dan masukkan kode pairing 6 digit.\n" +
                    "4. Kembali ke Shizuku -> Ketuk 'Start'. Setelah berjalan, buka Optimust dan setujui izin Shizuku.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun ActiveAppLimitBanner(
    evaluation: ActiveLimitEvaluation?,
    dismissed: Boolean,
    onChooseAppsToStop: () -> Unit,
    onKeepAllRunning: () -> Unit
) {
    if (evaluation == null || !evaluation.isExceeded || dismissed) return
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Peringatan Batas Aplikasi Aktif (${evaluation.detectedActiveCount} / batas ${evaluation.configuredLimit})",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = evaluation.bannerMessage.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Catatan: Ini adalah sistem pemantauan dan bantuan pengelolaan, bukan pembatasan mutlak seluruh proses Android. Optimust tidak menghentikan aplikasi secara otomatis.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onChooseAppsToStop,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Pilih Aplikasi untuk Dihentikan")
                }
                OutlinedButton(onClick = onKeepAllRunning) {
                    Text("Tetap Biarkan Semua Berjalan")
                }
            }
        }
    }
}
