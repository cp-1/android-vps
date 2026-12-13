# Settings

**Fungsi:** pengaturan AndroidVPS dibagi menjadi halaman khusus. Buka **Settings** dari sidebar,
pilih satu kategori. Panah di header atau tombol Kembali Android membuka daftar pengaturan
di posisi scroll sebelumnya. Tiap subhalaman menyimpan posisi scroll-nya sendiri.
Di layar sempit atau saat font diperbesar, deretan tombol dapat turun ke baris berikutnya.

| Halaman | Cara pakai |
| --- | --- |
| **Device** | Cek optimasi baterai bila layanan berhenti ketika layar mati. Pengecualian baterai membantu, tetapi Android masih bisa menghentikan proses. |
| **Server diagnostics** | Lihat alamat lokal. Pilih **Copy logs / Salin log** untuk menyalin diagnostik, atau ekspor untuk membagikannya lewat aplikasi lain. Periksa log sebelum membagikannya. |
| **Web server** | Pilih nginx atau Caddy. Caddy harus diinstal dari **Services → Runtimes** dahulu. |
| **Backups & projects** | Pilih **Full backup** untuk proyek dan database yang dikonfigurasi, atau **Back up projects only** untuk file proyek dan manifest saja. Bagian manifest menyediakan ekspor/impor JSON tanpa file proyek. |
| **SSH** | Atur server SSH, port, dan kunci akses. Matikan jika tidak digunakan. |
| **MCP** | Kelola MCP secara terpisah. Matikan jika tidak digunakan dan jangan bagikan token atau buka endpoint ke internet. |
| **Appearance** | Pilih **Ikuti sistem**, **Terang**, **Gelap**, atau **AMOLED**. Tema langsung berlaku dan tersimpan; warna terminal diatur dari menu Terminal. |
| **Language** | Pilih **English** atau **Bahasa Indonesia**. Pilihan disimpan untuk pembukaan berikutnya. Output Debian dan log layanan tetap dalam bahasa aslinya. |
| **Updates** | Periksa rilis stabil fork. Pilih **Perbarui** tanpa uninstall; Preview tidak ikut jalur stabil. Baca [panduan update aman](../safe-updates.md) jika sertifikat lama berbeda. |
| **About** | Lihat versi dan informasi lisensi. |
| **Debian storage** | **Remove Debian** menghapus data di lingkungan Debian. Verifikasi bahwa backup eksternal bisa dibaca sebelum melanjutkan. |

Simpan backup di luar aplikasi. **Restore** hanya untuk arsip tepercaya: file yang namanya sama
dan data dalam database yang diarsipkan bisa tertimpa. Beri izin penyimpanan jika arsip berisi
proyek bersama. Lihat [backup dan restore](../backup.md) dan [batas Android](../android.md).
