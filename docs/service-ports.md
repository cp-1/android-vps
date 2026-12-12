# Mengubah port layanan

Buka **Services → Processes → Manage ports**, atau **Edit port** di kartu proses.
MariaDB juga punya **Edit MariaDB port** di **Services → Databases**.

| Layanan | Port awal | Setelah menyimpan |
| --- | ---: | --- |
| Web default (nginx/Caddy) | 8080 | Start web server lagi. Alamat Home mengikuti port baru. |
| Demo Node.js | 3000 | Start demo lagi. Proyek Node terpisah punya portnya sendiri. |
| MariaDB | 3306 | Start MariaDB, sesuaikan port database di konfigurasi proyek/klien. |
| PostgreSQL | 5432 | Start PostgreSQL, sesuaikan konfigurasi klien. Backup bawaan memakai port baru. |
| OpenSSH | 2222 | Start SSH dan perbarui port klien SSH. |
| MCP | 8790 | Nyalakan kembali MCP dari Settings bila diperlukan. |

1. Selesaikan transaksi atau backup yang sedang berlangsung, lalu **Stop** layanan.
2. Pilih port antara **1024 dan 65535**. App menolak port yang sudah ditetapkan
   ke layanan/proyek lain, port admin Caddy 2019, dan port yang terdeteksi sedang dipakai.
3. Simpan lalu jalankan layanan lagi. Jika klien atau Cloudflare Tunnel menunjuk ke
   port lama, ubah tujuan dari klien atau tab **Tunnel**. Database tetap di 127.0.0.1;
   mengganti port tidak membuatnya terbuka ke internet.

Port proses proyek dapat diedit dari kartunya. Port virtual host PHP/static ada di **Projects**.
PHP-FPM memakai socket Unix; Cron, Supervisor, dan konektor Tunnel bukan listener TCP yang
perlu port masuk. Konfigurasi web kustom tidak ditulis ulang bila listener default yang dikelola
tidak dikenali; aplikasi mempertahankan port sebelumnya bila validasi konfigurasi gagal.

## Jika MariaDB atau nginx berhenti

- Lihat **Services → Processes → Logs** dan periksa baris error terakhir. Pesan
  **address already in use** menunjukkan bentrok port. AndroidVPS lama dan Preview
  bisa memiliki data berbeda tetapi memakai port HP yang sama. Jalankan hanya
  satu listener pada port tersebut, atau ganti salah satu port.
- Pesan **failed to retrieve the MAC address** saja tidak membuktikan penyebabnya.
  Bila error terakhir tidak menyebut port, selidiki pesan tersebut sebelum mengganti port.
- Bila panel melaporkan app login hilang, **Stop** MariaDB, buka **Databases →
  Repair app login**, cek hasilnya di log Runtimes, lalu start lagi. Fitur ini memakai
  socket lokal untuk menyiapkan akun internal aplikasi tanpa menghapus database yang ada.
- Jangan pilih **Remove Debian**, uninstall, atau hapus data Android untuk mengatasi port.
