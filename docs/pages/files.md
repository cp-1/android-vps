# Manajer File Debian

**Fungsi:** membaca isi lingkungan Debian yang disimpan oleh instalasi AndroidVPS ini, tanpa izin akses semua file.

1. Pastikan Debian sudah terpasang di **Beranda**.
2. Buka **Menu → Manajer File**. Ketuk folder untuk masuk; gunakan **Folder induk** atau tombol Kembali Android untuk naik.
3. Gunakan **Saring berdasarkan nama**, **Segarkan**, atau **Salin jalur** saat diperlukan. Filter berlaku pada daftar saat ini, bukan semua subfolder.
4. Ketuk file teks UTF-8 hingga **64 KiB** untuk pratinjau. File biner tidak dibuka sebagai teks.

Tidak ada hapus, pindah, atau edit. Tautan simbolis tidak diikuti. Gunakan [Terminal](terminal.md)
untuk edit atau buka lokasi yang hanya ada saat Debian berjalan, misalnya `/mnt/projects`,
`/proc`, atau `/dev`. Jika perangkat tidak mendukung pembacaan folder yang aman, Manajer File
akan menolak operasi, bukan memakai akses langsung yang berisiko.
