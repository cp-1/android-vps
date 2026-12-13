# Manajer File Debian

**Fungsi:** membaca isi lingkungan Debian yang disimpan oleh instalasi AndroidVPS ini, tanpa izin akses semua file.

1. Pastikan Debian sudah terpasang di **Beranda**.
2. Buka **Menu → Manajer File**. Ketuk folder untuk masuk. Di atas, ketuk bagian dari jalur folder untuk melompat ke induk mana pun, atau gunakan panah dan tombol Kembali Android.
3. Ketuk ikon kaca pembesar untuk menyaring isi folder saat ini. Ganti **Tampilan daftar/kisi** dengan ikon di bilah alat. Menu **⋮** berisi pengurutan nama, perubahan terbaru, atau ukuran, serta **Segarkan** dan **Salin jalur**.
4. Ketuk file teks UTF-8 hingga **64 KiB** untuk pratinjau satu halaman. Gunakan ikon salin untuk mengambil jalur file, atau kembali tanpa kehilangan posisi daftar. File biner tidak dibuka sebagai teks.

Tidak ada hapus, pindah, atau edit. Tautan simbolis tidak diikuti. Gunakan [Terminal](terminal.md)
untuk edit atau buka lokasi yang hanya ada saat Debian berjalan, misalnya `/mnt/projects`,
`/proc`, atau `/dev`. Jika perangkat tidak mendukung pembacaan folder yang aman, Manajer File
akan menolak operasi, bukan memakai akses langsung yang berisiko.
