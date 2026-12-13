# Projects

**Fungsi:** menyiapkan konfigurasi dan folder terpisah untuk setiap situs, aplikasi, atau worker.

1. Pilih **New**, lalu beri nama dan pilih runtime serta mode yang sesuai.
2. Pilih port lokal yang belum dipakai untuk proyek yang melayani HTTP.
3. Pilih **App storage** atau **Shared storage**. Penyimpanan bersama perlu Android 11+
   dan izin **All files access**. Lokasi dipilih saat proyek dibuat.
4. Isi **web root** untuk situs, misalnya `public` jika proyek memang memakai folder itu,
   atau perintah start untuk aplikasi yang berjalan sebagai proses.
5. Simpan, jalankan jika diperlukan, dan buka alamat di kartu proyek. Periksa log bila gagal.

Bila port sudah dipakai, pilih port lain. Bila aplikasi gagal mulai, cek runtime dan perintah start.
**Impor ZIP** mengambil arsip dari Android, sedangkan **Impor dari GitHub** mengambil
salinan file branch default dari repo publik (bukan clone dengan riwayat Git).
Pilih runtime yang terpasang dan isi folder web atau perintah mulai. Hasil impor
terpisah dari proyek lain dan tetap berhenti sampai kamu menekan **Mulai**.
Ketuk nama proyek → **Buka folder** untuk melihat file proyek yang dipilih. Panah Kembali menutup pratinjau, naik folder, lalu kembali ke detail proyek dari folder awal. Link
lokal tampil di detail jika proyek web berjalan.

Simpan backup sebelum menghapus proyek. Untuk pindah penyimpanan, buat proyek baru dan pindahkan
data secara terencana; jangan hapus sumber sebelum tujuan bisa dijalankan.

Rujukan: [format proyek](../projects.md), [backup](../backup.md).
