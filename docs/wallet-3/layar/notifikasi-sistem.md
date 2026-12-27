# Notifikasi, ubin panel cepat, shortcut, splash
Gambar: BARU: baru/notifikasi-l/d/k (HP terbuka), baru/notifikasi-hide-l, baru/notifikasi-kunci-l/d (HP terkunci) | shortcut-l, splash-l/d | aset-ikon-aplikasi.webp
Jam, ubin lain, wallpaper, bentuk kartu, dan menu tahan ikon milik HP. Yang kita kirim: ikon, judul, isi, gambar kanan, tujuan.
**Milikmu**: di temp/legacy-code `notification/`, `android/notification/`, `backup/AutoBackupWorker.kt`; di app `PaymentTileService.kt`, `AndroidManifest.xml`, `src/main/res`. Jadwal, pemilihan, dan id 2.0 di sana TETAP; yang berubah teks, rupa, tujuan.

## Bentuk umum
- Templat standar Android (tanpa RemoteViews, tanpa tombol aksi, tanpa lencana sendiri). `setSmallIcon(kit_notification)`, `setColor(#111112)`, hapus `setColorized` dan `R.color.green`. Lampu ikut bawaan HP.
- Judul satu baris; isi satu baris + `BigTextStyle` supaya utuh saat dibuka. Tanpa emoji.
- Gambar kanan `setLargeIcon`: bitmap 48 dp, latar r 14, ikon 26 di tengah. Latar F2F2F4, ikon 111112; HP gelap (`uiMode` saat dikirim) 2F2F33, ikon F4F4F5. Tagihan = `kitLogoOf(nama)`, sisi `part` x 48, gelap `darkRes`; null = `kitIconOf(kategori.icon)`, tanpa kategori `kit_cat_question`. Budget = ikon kategorinya kalau tepat satu, selain itu `kit_budget`.
- Dua versi (2.0): `VISIBILITY_PRIVATE` + `setPublicVersion` berisi ikon kecil dan judul umum saja, TANPA isi dan TANPA gambar kanan. HP terkunci tidak pernah menampilkan uang, nama tagihan, atau nama budget. Catat harian dan Auto backup: `VISIBILITY_PUBLIC`.
- App lock nyala atau Hide saldo: uang hilang juga di HP terbuka; nama tetap.

| Jenis, id kanal | Kapan | HP terbuka | HP terkunci | Ketuk |
|---|---|---|---|---|
| Catat harian `transaction_reminder` | jam setelan (bawaan 20.00), hanya kalau hari itu belum ada transaksi | "Udah catat hari Jumat?" tanpa isi, tanpa gambar kanan | sama | Beranda |
| Tagihan `bill_reminder` | 09.00, jatuh tempo hari ini dan besok; harian hanya di harinya; pemasukan tidak | "YouTube, Sabtu 26 Des" / "59.000 dari GoPay". Nama + tanggal > 27 huruf: judul "Harus dibayar Sabtu 26 Des", isi "IndiHome 100 Mbps, 385.000 dari BCA" | "Harus dibayar Sabtu 26 Des" | tagihannya |
| Budget `budget_alert` | terpakai >= 80% (hampir) atau lewat (over), sekali per periode, over menggantikan hampir | "Budget hampir habis" atau "Budget over" / "Makan, 1.280.000 dari 1.500.000" | judul saja | Budget |
| Auto backup `auto_backup` | gagal; sekali sampai berhasil lagi | "Auto backup gagal" / "Foldernya hilang. Pilih lagi." atau "Cek sisa ruang. Nanti dicoba lagi." | sama | Auto backup |
- Teks (`k3_`): `notif_daily_title` (nama hari `EEEE`), `common_pair` (nama, tanggal), `common_from_of` (jumlah dari akun), `notif_bill_due`, `notif_budget_amount`, `common_count_bills`, sisanya `notif_budget*`, `notif_backup_*`. Bahasa = `context.resources.configuration.locales[0]`.
- Tanggal = nama hari `EEEE` + spasi + `kitDate`: "Sabtu 26 Des", tanpa koma. 27 huruf dihitung dari nama + tanggal, tanpa ", ".
- Uang: `kitAmount(…, KitSign.None)`, tanpa Rp; bukan mata uang utama: kode di depan ("USD 5,00 dari Jago").
- Isi saat uang ditutup: Tagihan = nama kalau judulnya "Harus dibayar", selain itu kosong; Budget = nama budget.

**Kelompok.** Dua tagihan atau lebih aktif: tiap tagihan tetap satu notifikasi, `setGroup("bills")`, ditambah ringkasan (`setGroupSummary(true)`, id 3): judul "Harus dibayar Sabtu 26 Des" (tanggal terdekat), isi "2 tagihan", ketuk ke Langganan, hilang di akhir hari jatuh tempo terakhir. Yang bunyi hanya ringkasan (`GROUP_ALERT_SUMMARY` di semuanya). Satu tagihan: tanpa kelompok. Satu dibayar: isi ringkasan ditulis ulang diam-diam (`setOnlyAlertOnce`) di `dismissNotification`, dari `activeNotifications` tanpa id yang baru dibatalkan, tanggalnya dari `extras` tiap tagihan; dibatalkan hanya kalau tidak ada isi lagi, karena membatalkan ringkasan ikut menghapus isinya. Budget: `setGroup("budgets")` tanpa ringkasan.
Hilang sendiri: Catat harian saat hari berganti; Tagihan di akhir hari jatuh temponya (2.0) dan begitu dibayar atau di-skip; Backup begitu berhasil. Semua `setAutoCancel(true)`; waktunya lewat `setTimeoutAfter`.

## Setelan dan izin
- Kunci `notif_*`, jam pilihan, dan `scheduleReminder()` sudah jadi di tahap 1 (notifikasi.md, Data): jangan diubah.
- Izin dicabut dari HP: worker tetap jalan, tidak mengirim. Nama kanal: Catat harian, Tagihan, Budget, Auto backup (`k3_notif_daily`, `k3_common_bills`, `k3_common_budget`, `k3_common_auto_backup`), tanpa deskripsi; id dan kepentingan tetap.

## Tujuan
Sudah ada sejak tahap 4b, kamu hanya memakainya: `AppStarter.autoBackupStartIntent()`, `plannedStartIntent()` (Langganan), di samping `transactionStartIntent(id)`, `budgetsStartIntent()`, `defaultStartIntent()` 2.0.
Tagihan = `transactionStartIntent(id)`: yang punya aturan membuka halaman langganannya, tagihan lepas membuka detail transaksi, sudah terhapus = Beranda. App lock: PIN dulu, lalu tujuannya. Kembali = Beranda.

## Panel cepat
Ubin `PaymentTileService`, di manifest dan diset lagi di `onStartListening`: label "Tambah pengeluaran", ikon `kit_notification`, tanpa subtitle, selalu `STATE_INACTIVE`: ia tombol, bukan sakelar. Ketuk = Transaksi baru, Pengeluaran. HP terkunci: `unlockAndRun {}`.

## Shortcut (tahan ikon aplikasi)
Urut: Tambah pengeluaran, Tambah pemasukan, Transfer antar akun. Ikon `kit_shortcut_out`, `_in`, `_transfer`. Id dan intent 2.0 tetap. Teks `k3_common_add_expense`, `k3_shortcut_income`, `k3_shortcut_transfer`. Baris "Widget" dan urutan tampil milik launcher.

## Manifest
Nama widget (`android:label` tiap receiver): Saldo `k3_common_balance`, Template `k3_common_template`, Input transaksi `k3_widget_input`, Input ringkas `k3_widget_input_compact`. Nama kelas dan sisanya tetap.

## Splash
Android 12+: `kit_splash` di tengah, latar FFFFFF / 000000, tanpa nama, tanpa animasi keluar sendiri, tanpa penundaan. Di bawahnya: latar sama tanpa ikon (rincian: 06). Lanjut ke PIN, Beranda, atau layar 1 intro; layar itu langsung tersusun penuh. Splash ikut tema HP; tema aplikasi yang lain baru berlaku di layar pertama.

## Aksesibilitas
Gambar kanan tanpa deskripsi. Ubin dibaca "Tambah pengeluaran, tombol".

## Uji
- JVM (`:temp:legacy-code:testDebugUnitTest`): judul, isi, dan versi publik = satu fungsi murni; tiap baris tabel, uang ditutup, nama panjang, mata uang asing. Uji 2.0 yang memeriksa teks lama atau `show_notifications` disesuaikan.
- HP: Catat harian: jam disetel 2 menit lagi. Budget: catat transaksi lewat batas. Backup: hapus foldernya, tunggu jadwalnya atau jalankan dari halaman Auto backup. Tagihan: dua langganan jatuh tempo besok, jam HP dimajukan ke 09.01 besok, aplikasi dipaksa berhenti lalu dibuka. Tiap jenis dilihat di HP terbuka dan terkunci, bandingkan urutan dan teksnya dengan gambar; bentuk kartunya milik HP.
- Splash, tiga shortcut, ubin, ikon bertema: lihat sekali, terang dan gelap.

## Beres kalau
1. HP terkunci: tidak ada uang, nama tagihan, atau nama budget; Hide saldo: tidak ada uang di mana pun.
2. Dua tagihan besok: dua notifikasi dalam satu kelompok; bayar satu = yang itu hilang.
3. Sudah mencatat hari itu: pengingat harian tidak datang.
4. Backup gagal tiga hari: satu notifikasi; berhasil: hilang.
5. Update dari 2.0 dengan notifikasi nyala: keempat sakelar nyala, tidak ditanya izin lagi.
6. Ketuk notifikasi backup dengan App lock nyala: PIN, lalu Auto backup, Kembali ke Beranda.
