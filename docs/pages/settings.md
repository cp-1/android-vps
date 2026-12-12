# Settings

**Fungsi:** pengaturan AndroidVPS dibagi menjadi halaman khusus. Buka **Settings** dari sidebar,
pilih salah satu kategori, dan gunakan panah kembali untuk kembali ke daftar.

| Halaman | Cara pakai |
| --- | --- |
| **Device** | Cek optimasi baterai bila layanan berhenti ketika layar mati. Pengecualian baterai membantu, tetapi Android masih bisa menghentikan proses. |
| **Server diagnostics** | Lihat alamat lokal dan ekspor log jika perlu memeriksa masalah. Periksa log sebelum membagikannya. |
| **Web server** | Pilih nginx atau Caddy. Caddy harus diinstal dari **Services → Runtimes** dahulu. |
| **Backups & projects** | Pilih **Full backup** untuk proyek dan database yang dikonfigurasi, atau **Back up projects only** untuk file proyek dan manifest saja. Bagian manifest menyediakan ekspor/impor JSON tanpa file proyek. |
| **SSH** | Atur server SSH, port, dan kunci akses. Matikan jika tidak digunakan. |
| **MCP** | Kelola MCP secara terpisah. Matikan jika tidak digunakan dan jangan bagikan token atau buka endpoint ke internet. |
| **Updates** | Periksa rilis stabil fork. Pilih **Perbarui** tanpa uninstall; Preview tidak ikut jalur stabil. Baca [panduan update aman](../safe-updates.md) jika sertifikat lama berbeda. |
| **About** | Lihat versi dan informasi lisensi. |
| **Debian storage** | **Remove Debian** menghapus data di lingkungan Debian. Verifikasi bahwa backup eksternal bisa dibaca sebelum melanjutkan. |

Simpan backup di luar aplikasi. **Restore** hanya untuk arsip tepercaya: file yang namanya sama
dan data dalam database yang diarsipkan bisa tertimpa. Beri izin penyimpanan jika arsip berisi
proyek bersama. Lihat [backup dan restore](../backup.md) dan [batas Android](../android.md).
