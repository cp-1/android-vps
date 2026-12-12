# MariaDB: lihat tabel dan pulihkan database

Buka **Services → Databases → Manage databases** saat MariaDB berjalan. Jika belum
terpasang, pasang dari **Runtimes**, lalu jalankan di **Processes**. Jangan membuka port
MariaDB ke internet; panel menggunakan koneksi lokal.

## Memeriksa tabel

1. Pilih **Browse tables** pada database aplikasi.
2. Pilih tabel. Panel menampilkan sampel baca-saja: maksimal 200 nama tabel, sampai 25
   baris dan 12 kolom per tabel. Teks dibatasi 160 karakter per sel; data biner ditampilkan
   sebagai potongan heksadesimal. Ini bukan editor atau konsol SQL.
3. Jangan bagikan tangkapan layar atau output yang memuat data pribadi atau rahasia.

## Membuat titik pemulihan atau menghapus database

1. Jeda layanan proyek dan klien lain yang menulis ke database. **Biarkan MariaDB berjalan**.
2. Ketuk **Save recovery point** untuk menyimpan dump tanpa mengubah database. Untuk
   menghapus, pilih **Drop**, konfirmasi tidak ada penulis lain, lalu **Save point and drop**.
3. Penghapusan tidak dimulai jika dump gagal, kosong, atau titik pemulihan tidak bisa
   disimpan. Akun dan grant MariaDB yang sudah ada tidak dihapus. Dump bisa mengunci
   tabel sementara dan tidak menangkap perubahan dari klien lain setelah dump selesai.

## Memulihkan

1. Buka tab **Recovery**. Pilih titik pemulihan berdasarkan nama, tanggal dan ukurannya.
2. **Restore** memeriksa checksum lalu membuat ulang database dengan **nama aslinya**.
   Jika nama itu sudah ada, pemulihan ditolak agar data aktif tidak tertimpa.
3. Bila ingin kembali ke titik lama untuk database yang masih ada, buat dan verifikasi
   backup eksternal dulu, lalu gunakan **Save point and drop** dan pilih titik lama dengan
   cermat. Cek tabel dan koneksi aplikasi sebelum menyalakan layanan proyek lagi.
4. Jika impor berhenti di tengah, database yang baru dibuat bisa berisi data parsial.
   Titik pemulihan tetap tersimpan. Jangan arahkan proyek ke hasil parsial; periksa penyebabnya
   dan amankan data sebelum mencoba pemulihan lagi.

**Batas:** titik pemulihan mencakup isi dan definisi database (termasuk trigger, routine
dan event yang dapat didump), bukan akun server, konfigurasi, atau kata sandi. Titik ini
ada di penyimpanan privat aplikasi, tidak dienkripsi oleh fitur ini, dan bisa hilang
jika data aplikasi dihapus atau aplikasi dicopot. Ukuran dapat bertambah. Perintah SQL
di Terminal, perubahan dari situs/klien lain, dan restore arsip dari Settings tidak
membuat titik otomatis di panel ini. Gunakan [backup eksternal](backup.md) untuk data penting.
