# Settings

**Fungsi:** pengaturan HP, data proyek, backup, akses jarak jauh, dan versi aplikasi.

1. **Device:** cek optimasi baterai saat proses berhenti dalam kondisi layar terkunci. Izin baterai
   membantu, tetapi tidak menjamin Android tidak akan menghentikan proses.
2. **Projects:** **Export** menyimpan manifest konfigurasi saja, bukan source code atau database.
3. **Backups:** **Full backup** menyertakan database yang dikonfigurasi dan harus berjalan.
   **Back up projects only** tidak mengambil isi database. Simpan hasilnya di luar aplikasi.
4. **Restore:** gunakan arsip tepercaya. Beri izin penyimpanan bila arsip berisi proyek bersama.
   Konfirmasi hanya setelah siap mengganti file yang sama namanya atau data MariaDB.
5. **Remote access / MCP server:** biarkan mati jika tidak dibutuhkan. Jangan bagikan token atau
   buka endpoint MCP ke internet.
6. **Updates:** baca **Changelog** sebelum mengganti versi. Paket dengan tanda tangan berbeda tidak
   bisa dipasang sebagai update langsung.

**Remove Debian** menghapus data di dalam lingkungan Debian. Verifikasi backup eksternal sebelum
menghapusnya. Rujukan: [backup dan restore](../backup.md), [batas Android](../android.md).
