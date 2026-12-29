# Jurnal Wallet 3.0

## Tahap 0
- Keadaan awal v2.0: uji unit 1217, gagal 0, lewat 1; verifyPaparazziDebug lulus; detekt 0 temuan (`docs/**` dikecualikan, isinya paket desain). Tidak ada kegagalan lama, jadi tidak ada yang boleh gagal nanti.
- APK demo 2.0: 10.029.234 byte, dibangun ulang dari tag v2.0 kalau mesin berganti.
- Mesin tanpa emulator dan tanpa HP (tidak ada /dev/kvm): uji Android dan uji di HP belum bisa, wajib sebelum tahap 7.
- SQL migrasi 133 ke 134 di sqlite3 dengan 0, 1, 500 baris di 14 tabel: data utuh. Banding dengan 134.json di tahap 1.

## Tahap 1
- Uji migrasi LULUS di emulator Android 11 (12 dari 12) sesudah Bahar mengizinkan `getDouble`. Bahar: jalan terus tanpa minta izin; merge, tag, rilis tetap menunggu dia.
- Riwayat berhentinya:
- sqlite3 dengan 0, 1, 500 baris: data utuh, tabel sama dengan 134.json. Emulator Android 11: 11 uji migrasi lama lulus, `Migration133to134Test` gagal (TANYA.md, baris terakhir).
- Emulator jalan tanpa KVM: `ANDROID_I_WANT_MY_TCG=yes`, `-accel off`, `system-images;android-30;aosp_atd;x86_64`, menyala sekitar 4 menit.
- Pekerja Simpanan dihentikan di tengah, ubahannya di commit WIP (terkompilasi, ujinya belum dijalankan lengkap, belum ditinjau). Berikutnya: jawaban Bahar, lalu lanjutkan Simpanan.
- 1 Simpanan selesai: 1248 uji unit 0 gagal, uji Android shared:data:core 15 dari 15.
- 2 Hitungan selesai: 1279 uji 0 gagal, ganti mata uang aktif (Room asli 2 dari 2). `LogoutLogic.logout()` belum menulis `wallet3_ready`: pekerja 3.
- 3 Akun, jadwal, kategori selesai, semua uji unit lulus. Untuk 3a Akun: `AccountCreator` masih memakai judul "Adjust balance" 2.0; `DeleteAccountUseCase` belum dipakai layar. Untuk 3b Tren: `happened` di `TrendsCalculator` masih `utcNow()`. Untuk 3b Satu akun: `TransactionsViewModel.deleteAccount` masih 2.0.
- 4 Utang dan Batalin selesai, semua uji unit lulus. Layar 2.0 masih memakai cara hapus lama sampai layarnya diganti. Ikon `kit_cat_hand_coins` baru ada sesudah `pasang.sh kit`.
- 5 Pengingat selesai, semua uji unit lulus. Sampai layar Notifikasi 3.0 jadi (4b), sakelar notifikasi 2.0 di Setting tidak berpengaruh dan izin notifikasi tidak diminta.
- TAHAP 1 SELESAI. Uji Android 17 dari 18; `SyncExchangeRatesUseCaseTest` butuh internet, emulator di sini tidak punya: ulangi di HP. Backup 2.0 dibaca 3.0 dan backup 3.0 dibaca kode v2.0 asli: 300 transaksi acak, saldo 3 akun sama.

## Tahap 2
- Kit terpasang; 16 Screen baru + parameter, tiap satu halaman berjudul. `KitShotTest` dan `KitTypeTest` lulus: hero 261,1 x 53,3 dp, `row` 106,0 x 20 dp.
- Tinggi hero tadinya 61 dp. Sebab: Compose 1.13 hanya merapatkan baris pertama dan terakhir dengan `Mode.Tight` + `Trim.Both`. `KitType` memakainya untuk baris di bawah 1,21 (tinggi Inter sendiri). `BlurMask`: `asFrameworkPaint()` diganti `nativePaint` (usang).
- detekt: kode gambar `kit/benda`, `KitIcons`, `KitLogos` dikecualikan (disalin apa adanya); angka dan panjang baris di kit dibiarkan. Parameter kerangka yang belum dipakai hilang saat diisi.
- Benda: 64 snapshot dilihat, cocok dengan gambar; dompet lolos `banding.py`. Dibetulkan: `CoinPile` di atas 100% hanya memberi 3 koin.
- Teks geser sampai 2 dp dari gambar. Sebab: Android membulatkan lebar tiap huruf ke piksel. `KitType` memakai `TextMotion.Animated`; jangan menambalnya per komponen.
- Komponen: tujuh gambar `kom-*` cocok (`banding-halus.py` 0 kotak beda; `banding.py` lihat TANYA). Yang tadinya salah: `opsz` harus dari ukuran huruf akhir, garis dasar dibulatkan ke dp, lebar angka besar termasuk jarak huruf terakhir, tinggi baris KitRow dibulatkan sekali saja.
- KitShot: `LocalInspectionMode` harus di luar tema, kalau tidak lembar dan popup terpotret sebelum masuk.
- Kerangka: 13 dari 15 gambar cocok (`banding-halus.py` 0); `tahan-l/d` beda hanya di ikon Copy (TANYA). SharedTransition + tumpukan + geser kembali lolos (`StackTest`), jadi tidak perlu Push biasa. TxRow dan KitRow memakai `holdActions()` supaya TalkBack mendapat aksi menu tahan. Uji dan 16 snapshot dock 2.0 dihapus, dock-nya diganti. Belum: NavRail (tahap 6), fokus TalkBack ke judul halaman baru.
- detekt: aturan bentuk API Compose (List tidak stabil, parameter modifier, nama lambda, `composed`, CompositionLocal) dikecualikan untuk `ui/kit` karena tanda tangannya ditetapkan paket; di folder lain tetap berlaku. Sisanya diperbaiki atau diberi `@Suppress` di fungsinya.
- Isian: 50 dari 56 gambar 0 kotak beda di `banding-halus.py`; `lembar-kalkulator-l/d` beda hanya "+" (TANYA), sisanya dibetulkan di BigNumber dan KitRow. Belum diuji di perangkat: ketik, roda, popup izin notifikasi, menu tahan transaksi.
- Tahap 2 ditutup di sisi gambar dan uji; mencobanya di emulator digabung dengan akhir 3a, saat halamannya sudah ada isinya. Angka panjang di lembar: "Rp" tetap di atas kotak saat angkanya mengecil, seperti gambar. Sisa GAGAL: `tahan-l/d` (ikon Copy) dan `lembar-kalkulator-l/d` ("+"), keduanya di TANYA.

## Tahap 3
- 3a selesai: Beranda, Akun, Edit akun, Saldo, Cari, Transaksi baru, Filter dan export. Uji unit semua modul lulus. Gambar cocok (asli atau halus): kit 94 dari 97, Beranda 23 dari 30, Akun dan Saldo 40 dari 43, Cari 8 dari 15, Transaksi baru 26 dari 29. Yang GAGAL tercatat di TANYA: kebanyakan spec beda dari gambar; `beranda-*-k` selisih 2 sampai 4 dp yang sebab pastinya belum diketahui.
- Huruf besar di Android 14: `sp` di atas 15 tumbuh lebih lambat, dompet dan kertas jadi lebih kecil dari spec. Sebab: ukuran mentah `X.sp`. Pakai `KitType` atau `density.linearSp(x)`. Mengganti `LocalDensity` tidak menolong: Compose memakai lagi skala Android di tiap node.
- `opsz` di teks benda (`kitText`) harus dari ukuran akhirnya, bukan 16.
- Bar status hilang di gambar kalau uji ViewModel jalan lebih dulu: pekerjaan Compose yang tertinggal di dispatcher. `KitShot` menjalankannya dulu.

## Tahap 3b
Selesai: Langganan, Semua jadwal, Satu langganan, Langganan baru, Laporan, Kategori (Insight), Tren, bulan, satu akun, satu kategori, satu transaksi.

|Layar|cek halus|Sisanya|
|---|---|---|
|Langganan, Semua jadwal|6/24|spec lawan gambar (TANYA)|
|Satu langganan, baru|21/21| |
|Laporan|16/20|pembulatan tinggi baris, "Lihat lagi"|
|Kategori|13/30|tnum|
|Satu akun, kategori|9/22|pudar bawah, tnum|
|Tren, bulan|31/35|TANYA|
|Satu transaksi|21/21|2 gambar memuat tidak ada di paket|

Uji 2.0 yang dihapus atau ditulis ulang karena layarnya diganti: PlannedPaymentsPaparazziTest, EditPlannedPaparazziTest, tiga uji EditPlannedViewModelTest, report/ReportPaparazziTest, CategoriesPaparazziTest, 5 uji CategoryChartTest, satu uji PieChartActTest, DayTotalsTest, TransactionsPaparazziTest, TransactionsViewModelTest, ChartLinesTest, TrendsPaparazziTest, TrendsDataTest, TrendsViewModelTest, EditTransactionPaparazziTest, sebagian EditTransactionViewModelTest, FloatingTest (contoh layar 2.0).

Masalah yang diperbaiki:
- Struk makin ke bawah makin geser. Sebab: jumlah hari dibulatkan ke atas tiap hari, dan `opsz` tetap. Solusi: tinggi dibulatkan sekali, huruf lewat `familyFor`. Cegah: jangan menjumlah tinggi teks yang sudah dibulatkan.
- Popup "Skip semua" miring dua kali. Solusi: `ConfirmPopup(itemTilts = false)`, tiap ubin miring sendiri.
- Garis tahan DailyBars terlalu pendek. Sebab: ikut puncak lembar. Solusi: `HoldTop` tetap. Cegah: gambar tahan ada di tiga lembar.

Belum dilihat di HP: gerak, blur, ekspor dan bagikan PDF, TalkBack.

## Tahap 4
Selesai: Atur kategori, Template, Goals, Kurs, Budget, Utang, satu utang, Setting, Fitur, Lisensi, Import, Auto backup, App lock, Intro, Sebelum mulai. `StillOld` dan CSVScreen dibuang.

|Layar|cek halus|Sisanya|
|---|---|---|
|Atur kategori|18/19|tnum|
|Template|12/12| |
|Goals|36/41|geser teks|
|Kurs|12/15|geser teks|
|Budget|24/40|geser teks 1 sampai 3 dp|
|Utang|14/29|tnum, `utang-baru-turun-l` (TANYA)|
|Satu utang|5/13|tnum|
|Setting|24/30|Tentang 40 lawan 46 dp (TANYA)|
|Import|27/37|tinggi baris, toast (TANYA)|
|Auto backup|5/10|teks judul, toast (TANYA)|
|PIN|19/20|popup Lupa PIN (TANYA)|
|Intro|4/11|kartu di 360 dp (TANYA)|
|Sebelum mulai|0/4|baris 31,5 px jadi 32 (TANYA)|

Uji 2.0 yang dihapus atau ditulis ulang karena layarnya atau perilakunya diganti spec: semua *PaparazziTest 2.0 layar di atas; CategoryGroupsTest, CategoriesViewModelTest, TemplatesViewModelTest dan TemplateDraftTest (sebagian), SavingsGoalModalTest, GoalColorsTest, SavingsGoalsViewModelTest, MonthlySavingTest, 4 uji ViewModel Budget, LoanViewModelTest, 3 uji LoanDetailsViewModelTest, FeatureTextTest, 3 uji SettingsViewModelTest, CSVImporterTest (lewat DAO Write), OnboardingRouterTest, 2 uji OnboardingRestoreTest.

Masalah yang diperbaiki:
- Gambar yang digulir ke bawah berhenti 62 dp terlalu awal. Sebab: KitShot menggulir sebelum inset bar datang. Solusi: `rememberKitScroll` memasang ulang posisi saat inset datang. Cegah: ada di kit; aplikasi tidak kena.
- Tanda di lembar kategori Budget hilang saat bikin kategori baru. Sebab: tanda hanya ada di lembar. Solusi: `KitChoice.Many(onLeave)`. Belum ada ujinya, coba di emulator.
- Jumlah di Utang 360 dp turun ke bawah nama. Sebab: keterangan tidak mengecil dulu. Solusi: mengecil sampai .88. Cegah: `utang-k`.
- Uji ViewModel menggantung 45 detik bersama Paparazzi. Sebab: collector di `init`. Solusi: `LaunchedEffect` di layar.

Belum dilihat di HP: gerak, sidik jari dan kunci HP, jeda salah PIN, import saat layar diputar, kurs berinternet, TalkBack.

## Tahap 7, 29 Desember 2026
Uji naik di emulator Android 11: APK 2.0 diisi 8 akun (3 mata uang), 5.006 transaksi, 20 kategori, 5 budget, 4 goal, 6 utang, 6 jadwal, 5 template, 300 pasangan tag, lalu 3.0 dipasang di atasnya. Semua kolom lama di 14 tabel sama, saldo total di Beranda sama sampai sen dengan hitungan SQL. 2.500 ketukan acak tanpa mogok. APK demo 10,03 MB jadi 10,88 MB.

Masalah yang diperbaiki:
- Dua panel tidak pernah aktif di tablet asli. Sebab: `IvyUI` 2.0 di `RootActivity` membatasi lebar 640 dp. Solusi: `IvyUI` dihapus. Cegah: uji gambar tidak melewati `RootActivity`, jadi perubahan di sana dicoba di emulator.
- Ketukan di daftar kiri menumpuk layar di kanan. Solusi: `dropAboveLeft`, uji di `PanesTest`.
- `CategoriesViewModelTest` menggantung 45 detik. Sebab: collector di `init`. Solusi: `LaunchedEffect`.
- Angka Template tanpa `tnum`. Solusi: `fontFeatureSettings` di `TemplateRows`.
- Emulator menggambar hitam. Sebab: `debug.hwui.drawing_enabled` = 0 di image uji. Solusi: `adb shell setprop debug.hwui.drawing_enabled 1`, lalu buka ulang app.

Belum diuji: backup dan pulihkan lewat layar (image emulator tanpa DocumentsUI; logikanya lulus di uji unit dan uji perangkat), `SyncExchangeRatesUseCaseTest` (butuh internet), kelancaran gerak.
