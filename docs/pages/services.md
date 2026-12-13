# Services

Layanan membuka daftar subhalaman, bukan tab. Pilih **Proses**, **Runtime**, **Database**, atau **Jadwal**. Tombol **Kelola port** yang berwarna membuka daftar port. Setiap kartu port mempunyai tombol **Ubah port**. Panah navbar atau tombol Kembali Android kembali ke daftar sebelumnya tanpa mengulang scroll.

**Fungsi:** mengelola proses yang diawasi aplikasi, runtime, database, dan jadwal.

| Bagian | Cara pakai | Cara cek |
| --- | --- | --- |
| Layanan | Pilih proses yang diperlukan dan jalankan, hentikan, atau restart. | Lihat status dan log saat proses keluar. |
| **Runtimes** | Pasang versi yang dibutuhkan proyek. Gunakan **Set default** jika perlu. | Buka proyek dan pastikan versi runtime yang dipilih sesuai. |
| **Databases** | Jalankan MariaDB, lalu ketuk nama database → nama tabel. Panah Kembali mengembalikan posisi daftar. | Sampel tabel bersifat baca-saja; geser tabel ke samping untuk kolom lain. **Buat database** dan **Pemulihan** punya halaman sendiri. Lihat [cara pemulihan MariaDB](../mariadb-recovery.md). |
| **Schedules** | Buat jadwal, lalu tes sekali sebelum membiarkannya aktif. | Baca waktu eksekusi dan log pekerjaan. |

Ubah listener dari **Layanan → Kelola port**, atau lewat **Edit port** di kartu.
Stop layanan dulu, pilih port yang kosong, lalu start kembali. Baca [panduan port](../service-ports.md)
untuk MariaDB, PostgreSQL, nginx/Caddy, Node.js, SSH dan MCP.

Untuk PHP, buka **Runtimes → PHP → PHP Extensions**. Pilih versi lalu cek kolom CLI
versus FPM. Untuk situs, restart PHP-FPM lewat **Processes** setelah mengubah FPM.

Hentikan layanan yang tidak dipakai untuk mengurangi beban perangkat. Backup database sebelum
menghapus data. Jangan hapus versi runtime yang masih dipakai proyek aktif.

Rujukan: [runtime](../runtimes.md), [jadwal](../schedules.md), [backup](../backup.md).
