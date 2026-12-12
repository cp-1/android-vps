package com.karuhundeveloper.androidvps.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.karuhundeveloper.androidvps.ui.theme.Accent

private data class Guide(val intro: String, val steps: List<String>, val tip: String)

private fun pageGuide(page: AppPage): Guide = when (page) {
    AppPage.HOME -> Guide(
        intro = "Siapkan Debian dan cek apakah server siap dipakai.",
        steps = listOf(
            "Tekan Install Debian, lalu tunggu sampai instalasi selesai.",
            "Tekan Install stack. Aktifkan Include MariaDB hanya jika proyek membutuhkannya.",
            "Tekan Start server. Buka alamat lokal yang tampil dari HP atau perangkat satu jaringan.",
            "Cek Activity untuk pesan terbaru. Buka Services untuk melihat log layanan tertentu.",
        ),
        tip = "Kalau layar mati dan layanan berhenti, cek izin baterai di Settings. Android tetap bisa menghentikan proses.",
    )
    AppPage.SERVICES -> Guide(
        intro = "Kelola proses server, versi runtime, database, dan pekerjaan terjadwal.",
        steps = listOf(
            "Buka layanan untuk melihat status dan log. Gunakan Start, Stop, atau Restart sesuai kebutuhan.",
            "Di Processes → Manage ports, hentikan layanan, ubah port, lalu start kembali.",
            "Di Runtimes, pasang runtime yang dibutuhkan proyek. Pilih Set default jika ingin menjadikannya bawaan.",
            "Di Runtimes → PHP → PHP Extensions, pilih versi untuk melihat modul CLI dan FPM. Restart PHP-FPM dari Processes setelah mengubah FPM.",
            "Di Databases, buka Manage databases untuk melihat tabel baca-saja. Save recovery point menyimpan salinan sebelum perubahan.",
            "Drop wajib menyimpan titik pemulihan dulu. Tab Recovery hanya memulihkan database yang belum ada.",
            "Di Schedules, simpan jadwal, jalankan sekali untuk tes, lalu cek log hasilnya.",
        ),
        tip = "Jangan hapus runtime yang dipakai proyek aktif. Backup data sebelum menghapus database.",
    )
    AppPage.PROJECTS -> Guide(
        intro = "Buat dan kelola situs, aplikasi, atau worker tanpa mencampur folder masing-masing.",
        steps = listOf(
            "Tekan New, lalu isi nama, runtime, mode, dan port yang belum dipakai.",
            "Pilih App storage untuk lokasi internal. Shared storage perlu izin All files access di Android 11+.",
            "Isi web root untuk situs atau perintah start untuk proyek yang memerlukannya, lalu simpan.",
            "Jalankan proyek, buka URL di kartunya, dan cek log bila alamat belum bisa diakses.",
        ),
        tip = "Lokasi proyek tidak bisa diubah langsung. Buat proyek baru bila perlu pindah penyimpanan.",
    )
    AppPage.TERMINAL -> Guide(
        intro = "Buka shell Debian dalam aplikasi dan periksa file, runtime, atau proses.",
        steps = listOf(
            "Selesaikan instalasi Debian di Home sebelum membuka Terminal.",
            "Coba pwd dan ls untuk memastikan folder sebelum menjalankan perintah lain.",
            "Pakai Ctrl+C, Tab, dan panah. Untuk pintasan tambahan, pilih Show extra keys di menu ⋮.",
            "Menu ⋮ juga berisi Paste into command, ukuran teks, dan salin transkrip.",
            "Gulir untuk membaca riwayat, lalu ketuk Jump to latest untuk mengikuti output baru.",
        ),
        tip = "Restart sesi mengganti shell aktif. Periksa perintah yang ditempel dan jangan bagikan token dari log.",
    )
    AppPage.TUNNEL -> Guide(
        intro = "Hubungkan proyek lokal yang sudah berjalan ke hostname Cloudflare.",
        steps = listOf(
            "Pastikan proyek bisa dibuka melalui alamat dan port lokal sebelum membuat rute publik.",
            "Masukkan Connector token milik tunnel kamu dan simpan. Ini berbeda dari Cloudflare API token.",
            "Untuk mengelola rute dari aplikasi, tambahkan API token dengan izin yang sesuai dan pilih tunnel.",
            "Di Public routes, tambahkan hostname → port, tekan Apply routes, lalu gunakan Test.",
        ),
        tip = "Jangan buka database, SSH, atau MCP ke internet melalui rute publik. Simpan token secara privat.",
    )
    AppPage.SETTINGS -> Guide(
        intro = "Atur perangkat, kelola manifest dan backup, serta periksa konfigurasi akses.",
        steps = listOf(
            "Di Device, cek pengaturan baterai jika layanan berhenti saat layar mati.",
            "Di Backups & projects, pilih Full backup untuk menyertakan database, atau Back up projects only untuk file dan manifest.",
            "Simpan backup di luar aplikasi. Pulihkan hanya arsip tepercaya dan cek konfirmasi sebelum menimpa data.",
            "Di Backups & projects, bagian Project manifest mengekspor konfigurasi saja, bukan file proyek.",
            "Biarkan SSH atau MCP mati jika tidak digunakan. Di Updates, lihat Changelog sebelum mengganti versi.",
        ),
        tip = "Remove Debian ada di Debian storage. Verifikasi backup eksternal sebelum menghapus data Debian.",
    )
}

@Composable
internal fun PageGuideDialog(page: AppPage, onDismiss: () -> Unit) {
    val guide = pageGuide(page)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cara pakai ${page.label}") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 450.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(guide.intro, style = MaterialTheme.typography.bodyMedium)
                guide.steps.forEachIndexed { index, step ->
                    Text("${index + 1}. $step", style = MaterialTheme.typography.bodyMedium)
                }
                Text(guide.tip, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup", color = Accent) }
        },
    )
}
