# Tunnel

**Fungsi:** menghubungkan alamat Cloudflare ke layanan HTTP yang sudah jalan di HP.

1. Tes layanan dari alamat lokal dan catat port yang benar.
2. Di bagian konektor, simpan **Connector token** dari tunnel yang kamu kelola. Setelah tersimpan, buka **Kelola token konektor** untuk mengganti atau memeriksanya. Mulai atau hentikan konektor dari kartu status.
3. Jika ingin mengatur rute dari aplikasi, tambahkan **Cloudflare API token** berizin sesuai
   kebutuhan, lalu pilih tunnel. Buka **Lihat izin yang diperlukan** jika perlu.
   API token dan connector token tidak bisa saling menggantikan.
4. Di **Public routes**, gunakan **Add**, isi hostname dan port lokal, lalu **Apply routes**.
5. Gunakan **Test** dan buka **Route log** jika perlu. Jika gagal, cek layanan lokal dan tunnel yang dipilih.

Jangan jadikan port database, SSH, atau MCP sebagai rute publik. Simpan token secara privat dan
rotasi jika pernah dibagikan. Hapus rute yang tidak lagi diperlukan.

Rujukan: [konfigurasi Cloudflare](../tunnel.md).
