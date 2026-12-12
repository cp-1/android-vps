# Download dan instalasi Debian di latar belakang

1. Buka **Home → Install Debian**. Izinkan notifikasi agar progres latar belakang mudah dilihat.
2. Setelah download mulai, kamu bisa pindah aplikasi. AndroidVPS memakai foreground service
   dengan notifikasi progres untuk download, verifikasi, ekstraksi, dan instalasi paket dari aplikasi.
3. Pakai **Pause download** untuk menyimpan bagian yang sudah diunduh. Pakai **Resume download**
   di Home untuk melanjutkan. Jika HP mematikan aplikasi atau reboot, buka kembali AndroidVPS
   dan pilih Resume. Pekerjaan tidak dilanjutkan otomatis setelah force-stop/reboot.
4. Jeda hanya berlaku saat **download**, bukan saat **Verifying**, **Unpacking**, atau APT
   sedang memasang paket. Jangan hentikan proses tersebut atau mencopot aplikasi.
5. Data lanjutan hanya ditambahkan setelah server mengembalikan byte range yang sesuai.
   Jika mirror menolak Range, unduhan mulai ulang. Arsip lengkap dicocokkan dengan Git blob
   yang dipatok sebelum ekstraksi. Setup Debian yang sudah ada tidak ditimpa.

**Terminal:** sebelum menjalankan instalasi manual dari shell, buka **⋮ → Keep shell in
background**. Opsi ini berlaku selama shell itu hidup; AndroidVPS melepasnya saat shell
berhenti atau kamu mematikannya. Jangan jalankan APT manual bersamaan dengan installer
aplikasi. Foreground service membantu saat berpindah aplikasi atau layar mati, tetapi tidak
dapat menjamin pekerjaan terus berlangsung jika Android/OEM mematikan proses, kamu menekan
**Paksa berhenti**, atau HP dimatikan. Sesudah interupsi paket, periksa log dan keadaan APT
sebelum mencoba lagi; paket tidak didukung sebagai pekerjaan pause/resume.
