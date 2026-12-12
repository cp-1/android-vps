# Update AndroidVPS tanpa instal ulang

Gunakan APK **rilis stabil fork cp-1** dari [GitHub Releases](https://github.com/cp-1/android-vps/releases).
Pilih **Update/Perbarui** di installer Android, bukan uninstall atau hapus data.
Pembaruan stabil mempertahankan ID aplikasi, memakai sertifikat signing yang sama,
dan menaikkan versionCode. Android mengganti APK, bukan direktori data aplikasi.

Cabang ini mempertahankan direktori rootfs Debian dan deteksi pemasangan yang sama.
Installer Debian menolak menimpa direktori Debian yang sudah ada, termasuk jika
penanda instalasinya hilang. Proyek internal, database, paket, konfigurasi, pengaturan
dan proyek di storage bersama tetap di tempatnya saat **update langsung yang kompatibel**.
Provisioning awal tidak diulang. Penyegaran DNS hanya mengubah file resolv.conf yang
diawali penanda AndroidVPS; file lama tanpa penanda dan konfigurasi buatan pengguna
tidak ditulis ulang oleh proses penyegaran ini. Hentikan proses yang sedang menulis
bila memungkinkan dan simpan backup sebelum update penting.

**AndroidVPS Preview** memakai ID berbeda dan dapat dipasang di samping aplikasi utama.
Preview punya data sendiri, sehingga bukan cara memperbarui atau mengambil data dari
instalasi lama. Jangan gunakan APK debug lama atau APK repo asli sebagai update fork.

## Jika APK yang sudah terpasang memakai kunci lama

- Hanya pemilik **private key** yang menandatangani APK tersebut bisa menghasilkan
  APK pengganti langsung. File APK, sidik jari, dan sertifikat publik tidak memuat private key.
- Jangan uninstall atau pilih **Clear storage** saat installer menolak. Pertahankan aplikasi
  lama sampai kuncinya ditemukan atau backup yang diperlukan sudah berhasil diverifikasi.
- Bila kunci lama tidak tersedia, perpindahan ke kunci baru untuk ID aplikasi yang sama
  memerlukan migrasi satu kali. Backup bawaan memulihkan **proyek/manifest dan dump
  database yang disertakan**, bukan seluruh filesystem Debian atau semua pengaturan aplikasi.
  Simpan salinan **di luar aplikasi**, dan ekspor terpisah konfigurasi tambahan yang dibutuhkan,
  daftar paket, kredensial atau konfigurasi layanan milikmu melalui tempat penyimpanan aman.
  Uji salinan, file penting, dan pemulihan ke lingkungan uji sebelum menghapus instalasi lama.
  Penyimpanan privat Android dan Android Keystore tidak boleh dianggap bisa dipulihkan dari
  arsip proyek.
- Penerbit tidak boleh mengganti kunci yang sudah dipakai produksi. Lihat [setup signing](building.md#setup-signing-fork).
  Jika kunci lama yang tepat masih ada, gunakan itu sebagai kunci stabil.

## Uji perangkat sebelum mengandalkan update

1. Gunakan perangkat uji dan dua rilis stabil dengan **sertifikat dan ID yang sama**,
   tetapi versionCode baru lebih tinggi. Jangan gunakan data produksi sebagai percobaan pertama.
2. Pada APK pertama, pasang Debian dan runtime contoh, buat file penanda dan proyek kecil,
   buat database contoh, dan simpan konfigurasi uji. Catat nilai atau checksum masing-masing.
3. Instal APK kedua dengan tombol **Perbarui** tanpa uninstall/clear data.
4. Pastikan Home masih melihat Debian terpasang. Buka Terminal dan cek file, paket dan
   konfigurasi; periksa proyek, database, serta pengaturan. Cocokkan isi dengan sebelum update.
5. Pastikan APK Preview atau APK dengan sertifikat berbeda tidak disajikan sebagai update stabil.
