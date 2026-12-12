# Services

**Fungsi:** mengelola proses yang diawasi aplikasi, runtime, database, dan jadwal.

| Bagian | Cara pakai | Cara cek |
| --- | --- | --- |
| Layanan | Pilih proses yang diperlukan dan jalankan, hentikan, atau restart. | Lihat status dan log saat proses keluar. |
| **Runtimes** | Pasang versi yang dibutuhkan proyek. Gunakan **Set default** jika perlu. | Buka proyek dan pastikan versi runtime yang dipilih sesuai. |
| **Databases** | Jalankan MariaDB, lalu buat database dan pengguna proyek. | Pakai detail koneksi di aplikasi yang membutuhkannya. Jangan gunakan akun admin untuk proyek. |
| **Schedules** | Buat jadwal, lalu tes sekali sebelum membiarkannya aktif. | Baca waktu eksekusi dan log pekerjaan. |

Hentikan layanan yang tidak dipakai untuk mengurangi beban perangkat. Backup database sebelum
menghapus data. Jangan hapus versi runtime yang masih dipakai proyek aktif.

Rujukan: [runtime](../runtimes.md), [jadwal](../schedules.md), [backup](../backup.md).
