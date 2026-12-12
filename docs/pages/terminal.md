# Terminal

**Fungsi:** menjalankan perintah di shell Debian AndroidVPS, bukan di shell Android host.

1. Pasang Debian di [Home](home.md), lalu buka **Terminal**. Jika sesi sudah berhenti, ketuk **Start**.
2. Isi kolom **Command**, periksa isinya, lalu tekan **Send command** atau tombol kirim keyboard.
   Coba pwd untuk melihat folder aktif dan ls untuk melihat isinya.
3. Baris pintasan punya **Ctrl+C**, **Tab**, panah, dan **Esc**. Geser baris untuk melihat
   tombol lain, atau pilih **⋮ → Show extra keys** untuk Ctrl+D, Ctrl+Z, Ctrl+L, Home, End,
   PgUp, dan PgDn. Pintasan dikirim ke shell, bukan untuk mengedit draf di kolom Command.
4. Geser output untuk membaca riwayat. Ketuk **Jump to latest** untuk melanjutkan gulir otomatis.
   Menu **⋮** juga menyediakan opsi untuk menjeda gulir.
5. Dari **⋮**, tempel satu baris ke draf, atur ukuran teks, salin transkrip, atau bersihkan
   tampilan dengan konfirmasi. Tempel tidak langsung menjalankan perintah.
6. Gunakan **Restart shell** hanya jika perlu. Setelah dikonfirmasi, sesi lama berhenti dan
   perintah yang sedang berjalan bisa terputus. **Clear transcript** tidak menghentikan shell.

Proyek internal ada di /root/projects; proyek penyimpanan bersama muncul di /mnt/projects.
Jangan bagikan transkrip yang berisi token atau rahasia. Lihat [panduan terminal teknis](../terminal.md).

Untuk perintah lama atau APT manual, aktifkan **⋮ → Keep shell in background** sebelum pindah aplikasi.
Lihat [batas instalasi latar belakang](../debian-download.md).
