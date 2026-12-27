# Rencana kerja Wallet 3.0
Berurutan. Satu tahap selesai kalau semua "Lulus"-nya benar. Aplikasi bisa dipakai di akhir setiap putaran: layar 2.0 yang belum diganti tetap jalan (masih biru) di dalam kerangka baru. `main` tetap 2.0 sampai tahap 7.

## Cara kerja hemat
- Pemimpin: satu model kuat dengan usaha SEDANG. Pekerja: paling banyak 4 sekaligus, model yang lebih murah boleh. Putaran dengan lebih dari 4 baris: baris berikutnya mulai begitu satu selesai, urut tabel. Konteks baru tiap tahap untuk pemimpin, tiap tugas untuk pekerja. Lanjut dari `docs/wallet-3/JURNAL.md`: pemimpin menulis paling banyak 5 baris per putaran (selesai, commit, gagal, berikutnya).
- **Tugas pekerja** = satu baris tabel di bawah: nama, Bekal, kolom Muat, kolom Milik, perintah Lulus, dan fungsi `b` dan `g`. Isi spec tidak disalin ke tugas.
- **Kolom Muat** dibaca dengan `b` (START.md): `b 04- Keypad MissingField` = dua bagian itu dari 04-isian.md; tanpa nama bagian = seluruh berkas. KB = Bekal + Muat, diukur. Di luar itu pekerja hanya membuka kode 2.0 yang diganti, dan satu bagian lain kalau spec-nya menunjuk ke sana. Komponen dipakai lewat `API.md`; lengkapnya di berkas komponennya di repo, bukan di spec 02 sampai 05.
- Satu folder kerja, satu build pada satu waktu (`flock`, satu daemon). Taruh di awal sesi:
  `g(){ flock /tmp/g.lock ./gradlew "$@" -q --console=plain >/tmp/g.log 2>&1 && echo LULUS || { grep -E '^e: |error:|FAILED|Error' /tmp/g.log | head -20; tail -5 /tmp/g.log; false; }; }` (nama log lain per pekerja)
- Gambar dibuka hanya: hasil banding yang GAGAL, dan satu kali di akhir per keadaan. Pemimpin memeriksa hasil perintah, `git diff --stat`, dan satu gambar per layar, bukan kodenya.
- **Milik pemimpin saja**: Screens.kt, IvyNavGraph.kt, SharedPrefs.kt, IvyFeatures.kt, `gradle/`, semua build.gradle.kts, `shared/ui/core/src/main/res`, `shared/ui/testing/src/main`, commit; sesudah tahap 2 juga WalletFrame.kt dan `kit/` (kecuali folder kit yang disebut di kolom Milik). Pekerja butuh ubahan di sana: satu baris di TANYA.md, lanjut bagian lain.
- Pekerja hanya menulis di kolom Milik-nya. Tidak ada berkas dengan dua pemilik dalam satu putaran. Modul tidak boleh ditinggalkan gagal kompilasi; build gagal di berkas orang lain: tunggu 2 menit, ulangi.
- **Uji 2.0**: boleh diubah atau dihapus hanya yang memeriksa perilaku yang sengaja diganti spec; sebut nama ujinya di laporan. Lainnya tetap lulus apa adanya.
- **Ikut gagal kompilasi** karena ubahanmu (konstruktor bertambah, `when` atas enum yang bertambah), di modul mana pun, juga uji dan androidTest: betulkan baris itu saja walau bukan Milik-mu, sebut di laporan. Hanya di tahap 1, 2, dan untuk uji.
- **Menghapus 2.0**: hanya yang tidak dipakai siapa pun lagi (`grep -rnw Nama --include=*.kt .` tinggal berkas itu sendiri). Yang masih dipakai layar lain dibiarkan; sisanya tahap 7.
- **Berhenti**: 3 kali perbaikan untuk kegagalan yang sama, spec bertentangan, atau perlu mengubah data di luar 08. Tulis di TANYA.md, lapor. Jangan melonggarkan uji.

## Tetap dari 2.0
Database, DAO, repository, usecase, ViewModel dan Event, backup, importer, worker notifikasi, `Navigation.kt` (tumpukan, state; ditambah menurut 02-peta), Backdrop, siaran widget. Yang diganti: composable layar, modal, tema, komponen.

## Batas modul
- `shared/ui/core` hanya melihat `shared:base` dan `shared:domain`: tidak bisa memakai `com.ivy.data.model` atau `TimePeriod` (legacy-code). Jadi kit punya model tampilan sendiri (`kit/model`), penghubungnya di `temp/legacy-code/.../ui/kit/`.
- analysis memakai piechart, reports, trends. main memakai analysis, home, settings. settings memakai home (miniatur). import-data memakai `OnboardingViewModel`. Modul fitur lain tidak saling melihat: yang dipakai bersama ada di 08 butir 10 atau di kit. Tanda tangan yang dipakai lintas modul tidak diubah.
- `app` tidak punya Paparazzi: UI App lock di `kit/pin`, ujinya di `shared/ui/testing`.

## Risiko, diuji paling awal
|Risiko|Uji|Tahap|Kalau gagal|
|---|---|---|---|
|Tinggi baris hero|KitShot: "12.450.000" = 261 x 53 dp|2, sebelum pekerja|atur LineHeightStyle di KitType|
|Bobot 500/600 font variabel|KitShot + HP: dua bobot beda, "Warung Bu Sri" 105,5 dp|2|variationSettings eksplisit|
|dropShadow, innerShadow|benda-dompet terang dan gelap, snapshot + HP|2|hanya `KitShape.kt` yang diubah|
|Blur|bar digulir, dock, menu +; HP Android 12+, dan sekali di bawah 12|2|warna tanpa blur di 01|
|SharedTransition + tumpukan sendiri + geser kembali|Beranda ke Akun ke satu akun lalu kembali 20 kali, batal di tengah|2|pakai Push biasa, catat di TANYA|
|Ganti mata uang akun|uji unit: transaksi, biaya, transfer, jadwal, template, goal dikurs sekali|1|tahan fiturnya, lapor|
|Migrasi 133 ke 134|uji di tahap 1 dengan 0, 1, banyak goal|1|berhenti, jangan lanjut|

## 0 Persiapan (pemimpin)
1. `git config user.name bahawww`, `git config user.email 130915995+bahawww@users.noreply.github.com` di repo ini (bawaan mesin bisa lain). Cabang `wallet-3` dari tag v2.0.
2. Paket ke `docs/wallet-3`; `gambar/`, `bundel/`, `bundel-gambar/`, `kode/`, `aset/`, `catatan/`, `ringkas/` di dalamnya masuk .gitignore. Isi `CLAUDE-wallet.md` ditempel ke `CLAUDE.md` di akar (belum ada). Buat JURNAL.md dan TANYA.md kosong.
3. Keadaan awal: `g assembleDemo`, `g testDebugUnitTest --continue`, `g verifyPaparazziDebug --continue`, `g detekt`. Tulis di JURNAL yang memang sudah gagal, ukuran APK demo, dan apakah ada emulator atau HP. Simpan APK demo 2.0 ini untuk uji naik versi.
Lulus: APK 2.0 terbangun dari cabang; daftar kegagalan lama tercatat (itu saja yang boleh gagal nanti).

## 1 Data
Tujuan: semua ubahan data, usecase, dan fungsi bersama, tanpa ubahan rupa. Isi dan pemilik tiap berkas: 08 butir 9.
**Pemimpin dulu:** `bash docs/wallet-3/alat/pasang.sh data` (kode dan teks `k3_*`), "Dengan tangan, tahap 1" di `kode/README.md`, semua konstanta SharedPrefs, `SharedPrefs.flow`, dan fitur dari 08 butir 5 (`Features.kt` dan `IvyFeatures.kt`, `compact_account_ui` di grup Account; belum masuk `allFeatures`: `FeatureTextTest` menagih teksnya, yang dipasang pekerja Setting di 4b).
**Lalu lima pekerja BERURUTAN**, commit sesudah tiap baris:
|No|Pekerja|Muat|KB|Lulus: `g ...:testDebugUnitTest`, lalu `g compileDebugUnitTestKotlin compileDebugAndroidTestKotlin assembleDebug` (semua modul)|
|---|---|---|---|---|
|1|Simpanan|`08 kepala 1. 2. 5. 7. 8. 9.; layar/backup Balikin Data; layar/import Data`|16|:shared:data:core, :shared:domain, :feature:savings-goals; migrasi (di bawah)|
|2|Hitungan|`08 kepala 2. 3. 4. 5. 8. 9. 10.; layar/setting Dikerjakan; layar/template Data; layar/satu-utang Hitungan`|22|:shared:domain, :feature:templates, :widget:templates, :app|
|3|Akun, jadwal, kategori|`08 kepala 1. 2. 3. 4. 9.; layar/akun-edit Data; layar/satu-langganan Data; layar/atur-kategori Hitungan Data; 04b PeriodSheet`|22|:temp:legacy-code, :feature:categories|
|4|Utang dan Batalin|`08 kepala 1. 4. 8. 9. 10.; layar/satu-utang Hitungan Data; layar/utang-baru Hitungan Data; layar/utang Hitungan Data; 04b ScheduleRows`|23|:temp:legacy-code, :feature:loans|
|5|Pengingat|`08 5. 9.; layar/notifikasi Data`|6|:temp:legacy-code, :app|
Lulus tahap: `g testDebugUnitTest --continue` tanpa kegagalan baru; uji migrasi 133 ke 134 (`IvyRoomDatabaseMigrationTest`, `Migration133to134Test`, `connectedDebugAndroidTest`); backup 2.0 dibaca 3.0 dan sebaliknya; saldo tiap akun sama sebelum dan sesudah naik.
Tanpa emulator: jalankan SQL migrasi di sqlite3 (Python) dari `schemas/133.json`, bandingkan `PRAGMA table_info` dengan 134.json, dan catat bahwa uji Android wajib sebelum tahap 7.
Aplikasi: rupa 2.0, data 134.

## 2 Kit dan kerangka
**Pemimpin dulu:**
1. `bash docs/wallet-3/alat/pasang.sh kit` (kode, kerangka kit, font, aset), "Dengan tangan, tahap 2" di `kode/README.md`; KitTheme dan `wallet_surface` dipasang (01); `KitShot` (`kode/uji/README.md`). `KitShotTest` lulus. Model tampilan dan tanda tangan semua komponen ikut terpasang (isinya `TODO("nomor spec")`) dan diringkas di `API.md`: pemimpin tidak menulisnya, namanya jangan diubah. `pasang.sh kit` diulang tidak menimpa berkas kerangka.
2. Uji risiko di atas yang bertanda 2.
3. Daftarkan SEMUA Screen bertanda BARU di 02-peta, dan semua parameter baru di Screen 2.0 (berbawaan; pemakai `data object` yang jadi `data class` ikut dibetulkan), sekali. Kecuali `DayScreen` (tahap 6). Tiap Screen baru punya halaman `KitPage` dengan judulnya saja, di modulnya. Yang Screen-nya berparameter menerima `screen` dari IvyNavGraph.kt, juga yang lama: `DisclaimerScreenImpl(screen)`. Pekerja layar langsung menavigasi ke Screen yang benar sejak tahap 3; halaman yang belum dibuat tampil berjudul saja.

**Lalu 4 pekerja paralel.** KB termasuk PEDOMAN, API, kode/uji/README. Uji tiap pekerja di `shared/ui/testing/src/test/java/com/ivy/ui/testing/kit/<nama>/` (kerangka, komponen, isian, benda):
|Pekerja|Muat|KB|Milik|Lulus|
|---|---|---|---|---|
|Kerangka|`PEDOMAN; API; kode/uji/README; 01 Warna Blur Gerak Haptik Kelas sistem; 02-k; 02-p Memasang SharedFly`|45|`kit/frame`, feature/main (juga WalletFrame.kt), shared/ui/navigation kecuali Screens.kt, app RootActivity.kt (kembali, bar sistem, `onTrimMemory` = `PaperCache.clear()`), `ui/motion/Backdrop.kt`, legacy IvyWalletCtx.kt (`insightPage`, `trendSheet`)|T; `g :feature:main:testDebugUnitTest :shared:ui:navigation:testDebugUnitTest`; HP: dock, +, tahan +, usap +, kembali|
|Komponen|`PEDOMAN; API; kode/uji/README; 01 Warna Huruf Ukuran Bayangan Haptik Angka; 03`|36|`kit/component`|T|
|Isian|`PEDOMAN; API; kode/uji/README; 01 Warna Huruf; 04-; 04b; layar/notifikasi Popup; layar/transaksi Hapus`|46|`kit/input`, `legacy-code/.../ui/kit` (juga popup izin notifikasi dan `rememberTxMenu`)|T; `g :temp:legacy-code:testDebugUnitTest`|
|Benda|`PEDOMAN; API; kode/uji/README; 05a; 05b; 06 Merek Logo`|41|`kit/benda`; tidak membaca kodenya, hanya memasang, memotret tiap benda terang dan gelap (ThemeMini: bingkainya saja, gambarnya di Setting 4b), dan memperbaiki yang beda dari gambar|`g :shared:ui:testing:recordPaparazziDebug --tests '*.kit.benda.*'`, snapshot bernama `uji-benda-...`, dilihat di sebelah gambarnya|

**T** (`N` = nama pekerja): `g :shared:ui:testing:recordPaparazziDebug --tests '*.kit.N.*'`; `banding-semua.sh shared/ui/testing/src/test/snapshots/images /tmp/banding-N --paket N --tahap2` keluar 0; `grep -rn 'TODO("' <folder Milik di kit>` kosong; `g assembleDebug` (berkas orang lain belum jadi: tunggu)
Daftar Screen (tabel 02-peta, 6 KB) hanya dibaca Kerangka saat menulis jenis dock dan tujuan +.
Supaya tidak saling menunggu: Kerangka mulai dengan KitWindow, KitOverlay, KitSheet, KitPage, KitBar; Komponen dengan KitButton, KitTile, KitRow, BigNumber; Isian dengan `KitMappers.kt`, Keypad, Calculator, lalu lembarnya. Yang dipakai masih `TODO`: kerjakan bagian lain dulu. Isi `kit/filter` baru ditulis di 3a.
|Gambar|Dibandingkan di tahap 2|
|---|---|
|`kom-*`|seluruhnya, `banding-semua`|
|`lembar-*`, `menu-*`, `tahan-*`, `tn*`, `akun-naik`, `l-*`, `label-ikon`, `galat-l`, `papan-*`, `kurang-*`, `jadwal-*`|hanya kotaknya: `banding-semua.sh ... --tahap2` (wilayah di `catatan/wilayah.tsv`). Seluruh gambar dibandingkan di tahap 3 dan 4 bersama layarnya|
|`filter-*`, `export-*`|di 3a, sekali, hanya kotaknya; tidak diulang di 3b: halaman di belakangnya sudah diperiksa lewat `laporan-*` dan `insight-*`|
|`benda-*` (kiri mockup, kanan Compose), `geser-tepi-l`, `tombol3-beranda`, `aset-*`|dilihat mata|
Lulus: "Beres kalau" 01 sampai 06; `g :shared:ui:testing:testDebugUnitTest :feature:main:testDebugUnitTest :shared:ui:navigation:testDebugUnitTest assembleDebug`; `grep -rnE 'TODO\("(0|transaksi|notif)' shared/ui/core temp/legacy-code --include=*.kt` kosong; `banding-semua.sh ... --tahap2` tanpa `--paket` keluar 0. `modalBackHandling` 2.0 tetap ada sampai tahap 7. Tanda tangan yang terpaksa berubah: pemimpin membetulkan `API.md`.
Aplikasi: dock dan + baru, isi masih 2.0.

## Tugas layar (tahap 3 dan 4)
**Bekal** tiap pekerja (sudah ikut dalam KB): `PEDOMAN; API; kode/uji/README; 01 Warna Huruf; 03 kepala`.
Urutan per layar: state dari "Data", composable, snapshot tiap keadaan bergambar lewat KitWindow (dock, +, lembar ikut tergambar), gerbang PEDOMAN, hapus UI dan uji gambar 2.0 yang diganti (aturan "Menghapus 2.0"). HP mendatar: jangan, itu tahap 6.
Lulus tiap pekerja: `cek-kit.sh <folder>` 0 temuan (folder masih memuat berkas baris lain, contoh EntryDetail.kt: hanya atas berkas UI-mu sendiri); `g :feature:X:testDebugUnitTest :feature:X:recordPaparazziDebug` untuk SETIAP modul feature di kolom Milik, dan `g :temp:legacy-code:testDebugUnitTest` kalau ada legacy di sana; `banding-semua.sh` keluar 0; gambar dilihat; "Beres kalau".
Satu folder snapshot untuk dua pekerja: tambah `--paket` = awal nama paket atau kelas ujinya. Akun `--paket Account` (kelas ujinya AccountsShot dan AccountEditShot), Saldo `--paket BalanceForecast`; Setting `--paket settings_`, Backup `--paket backup`.
Berkas di `kit/filter` dan `kit/pin` (N = filter, pin): `cek-kit.sh shared/ui/core/src/main/java/com/ivy/ui/kit/N`; `g :shared:ui:testing:recordPaparazziDebug --tests '*.kit.N.*'`; `banding-semua.sh shared/ui/testing/src/test/snapshots/images /tmp/banding-N --paket N`, untuk filter juga `--tahap2` (halamannya belum ada; tabel gambar di tahap 2).
Lulus tiap putaran (pemimpin): `g assembleDebug`, `g testDebugUnitTest --continue` tanpa kegagalan baru, `g detekt`, jalan sekali di HP, baris `StillOld` (WalletFrame.kt) layar yang jadi dihapus, commit.

## 3 Layar inti
|Putaran|Pekerja|Muat|KB|Milik|
|---|---|---|---|---|
|3a|Beranda|`layar/beranda; 05a Ukuran WalletObject Gerak; 04b ScheduleRows; 08 3. 10.`|46|home. `HomeUi(state, onEvent)` publik: dipakai miniatur Setting dan uji|
|3a|Akun|`layar/akun; layar/akun-edit; 05a Ukuran AccountCard Gerak; 02-k Reorder; 03 DraftGuard; 04- MissingField; 08 2.`|45|accounts (juga menghapus AccountsSheets.kt), kecuali berkas Saldo; legacy `AccountCreator.kt`|
|3a|Transaksi baru|`layar/transaksi-baru; 04- Keypad MissingField QuickNames; 03 DraftGuard; 05a AccountCard; 08 2.`|44|edit-transaction, kecuali EntryDetail; legacy `ui/component/edit`|
|3a|Filter dan export|`layar/filter-export; 05b PrinterReceipt; 02-k KitSheet ConfirmPopup; 04- Keypad`|43|`kit/filter`, ujinya di `shared/ui/testing/src/test/.../kit/filter/`; yang di feature/reports dikerjakan Laporan|
|3a|Cari, Saldo|`layar/cari; layar/saldo; 04b ScheduleRows; 08 3. 10.`|42|search; accounts: berkas BalanceForecast* (baru), DuePayments.kt, DuePaymentsActTest|
|3b|Laporan|`layar/laporan; layar/filter-export 3. Data; 05b Dipakai PrinterReceipt; 04b bilah BillSheet; 08 10.`|48|reports|
|3b|Kategori|`layar/insight-kategori; layar/kategori-akun; layar/filter-export 2. 3.; 02-k Perpindahan; 05a CoinStack; 08 3.`|46|analysis, piechart|
|3b|Tren|`layar/tren; layar/bulan; 05b Dipakai SpiralPaper DailyBars; 03 ChartScrub; 04b bilah; 08 3.`|44|trends|
|3b|Langganan|`layar/langganan; layar/semua-jadwal; 05b Dipakai TearCalendar; 04b ScheduleRows; 08 10.`|44|planned-payments kecuali `edit/`; `BillsMemory`|
|3b|Satu akun, satu kategori|`layar/satu-akun; layar/satu-kategori; 05a Ukuran AccountCard; 04b ScheduleRows; 08 3.`|45|transactions|
|3b|Satu transaksi|`layar/transaksi; 04- MissingField; 05a AccountCard; 08 10.`|40|edit-transaction|
|3b|Satu langganan|`layar/satu-langganan; layar/langganan-baru; 04- Keypad MissingField QuickNames; 03 DraftGuard; 04b BillSheet IntervalSheet; 08 10.`|48|planned-payments `edit/`; mulai sesudah Langganan selesai|
Sebelum 3b pemimpin menambah parameter `actions: InsightActions = InsightActions()` di `TrendsPage`. Laporan menulis `ReportPdfUseCase` lebih dulu; Kategori memakainya di akhir.
Halaman Kategori baru dan Edit kategori (bagian kedua satu-kategori.md) dikerjakan di 4a.
Aplikasi: catat, lihat, dan cari sudah 3.0. Sampai 3b selesai, bagian Insight masih memakai pemilih 2.0. Bahar bisa mencoba APK debug mulai di sini.

## 4 Layar lain
Pemimpin dulu: `implementation(libs.bundles.room)` di build.gradle.kts budgets dan savings-goals (`createFlow` di BudgetStore dan GoalStore).
|Putaran|Pekerja|Muat|KB|Milik|
|---|---|---|---|---|
|4a|Budget|`layar/budget; layar/budget-baru; layar/satu-budget; 05b Dipakai Envelope; 02-k Reorder; 04- Keypad MissingField; 03 DraftGuard`|46|budgets, legacy `BudgetCreator.kt`|
|4a|Goals|`layar/goals; layar/goal-baru; layar/satu-goal; 05b Dipakai Jar; 04- Keypad MissingField; 03 DraftGuard`|44|savings-goals|
|4a|Utang|`layar/utang; layar/utang-baru; 05b LoanTicket; 04- Keypad MissingField; 02-k Reorder; 03 DraftGuard`|43|loans kecuali `loandetails/`|
|4a|Kategori|`layar/atur-kategori; layar/satu-kategori; 04- MissingField IconSheet; 02-k Reorder; 03 DraftGuard`|39|categories, legacy `CategoryCreator.kt`|
|4a|Template|`layar/template; 04- Keypad AccountSheet; 02-k Reorder; 03 DraftGuard`|34|templates|
|4a|Satu utang|`layar/satu-utang; layar/utang Hitungan; 05b Dipakai LoanTicket; 08 1. 10.`|39|loans `loandetails/`; edit-transaction: hanya cabang akun utang di EntryDetail dan EditTransactionViewModel; mulai sesudah Utang selesai|
|4b|Setting|`layar/setting; layar/lainnya; layar/notifikasi; layar/tentang; layar/backup Simpan; 05a ThemeMini`|45|settings kecuali paket `backup`, features, attributions|
|4b|Import, Backup|`layar/import; layar/backup`|43|import-data, paket `backup` di settings (baru, ViewModel dan uji sendiri), baris `CSVScreen` di Screens.kt dan IvyNavGraph.kt, legacy `logic/csv/` dan `backup/`|
|4b|App lock, Intro|`layar/app-lock; layar/intro; 05a WalletObject; 08 2.; layar/notifikasi-sistem Tujuan`|46|app: `ui/applocked`, RootViewModel, RootActivity, IvyAppStarter; `AppStarter.kt`; onboarding, disclaimer, `kit/pin` dan ujinya; legacy `PreloadDataLogic.kt`|
|4b|Kurs|`layar/kurs; 04- Keypad AmountSheet CurrencySheet`|34|exchange-rates|
App lock, Intro juga membuat untuk tahap 5: `templatesStartIntent()`, `autoBackupStartIntent()`, `plannedStartIntent()` (action berbeda tiap intent, seperti `budgetsStartIntent`), dibuka di `RootViewModel.openFromNotification`, dihapus di `RootActivity.dropUsedWidgetRequest`. `openTransaction`: `recurringRuleId` yang masih ada = EditPlannedScreen. Tanda tangan `OnboardingViewModel.importFinished` tidak diubah: Import memakainya di putaran yang sama. Lulusnya: `g :app:testDebugUnitTest :shared:ui:testing:recordPaparazziDebug`.
Aplikasi: semua layar 3.0. Tambahan lulus: `grep -rlE 'WalletScaffold|IvyModal|MaterialTheme' feature app --include=*.kt` kosong.

## 5 Di luar aplikasi (2 pekerja paralel)
Pemimpin dulu: `bash docs/wallet-3/alat/pasang.sh ikon`, lalu hapus `ic_launcher_foreground.xml`, `ic_launcher_monochrome.xml` (shared/ui/core) dan `values/ic_launcher_background.xml` (app).
|Pekerja|Muat|KB|Milik|
|---|---|---|---|
|Widget|`PEDOMAN; layar/widget`|17|widget/, termasuk res dan build.gradle.kts di dalamnya|
|Notifikasi, ikon, splash, shortcut|`PEDOMAN; layar/notifikasi-sistem; 06 aplikasi Lisensi`|13|legacy `notification/`, `android/notification/`, `backup/AutoBackupWorker.kt`; app: PaymentTileService, AndroidManifest (juga label widget), `src/main/res`|
Widget dan PDF tidak lewat gerbang PEDOMAN a sampai c: "Uji" di widget.md dan filter-export.md yang berlaku, dan hasilnya dilihat mata.
Lulus Widget: `cek-kit.sh --widget widget` 0 temuan, `testDebugUnitTest` tiap modul :widget. Lulus Notifikasi: `g :temp:legacy-code:testDebugUnitTest :app:testDebugUnitTest`. Sesudah keduanya, pemimpin: `g assembleDebug`; di HP: tiap ukuran widget, terang dan gelap, Hide saldo, terkunci; satu notifikasi tiap jenis; ikon bertema; splash; tiga shortcut.

## 6 Tablet dan foldable
Gambar `tablet-*` sudah disetujui. Pemimpin dulu: `testImplementation` semua modul fitur di feature/main/build.gradle.kts, `DayScreen` di Screens.kt dan IvyNavGraph.kt. Lalu satu pekerja per langkah, berurutan. Muat `PEDOMAN; API; 07; 02-p Memasang; 02-k Dock AddButton KitSheet ConfirmPopup; kode/uji/README` (41 KB; isi kolom Panel sudah di `Screen.pane` sejak tahap 2). Milik: feature/main, navigation, seluruh `kit/`, trends (`DayScreen`), manifest app; di modul fitur lain hanya ubahan yang disebut 07 "Modul fitur".
1. Rel, isi 480, dialog, buka kunci tegak. 2. Dua panel, `hari`. 3. Engsel setengah terbuka (`androidx.window`): boleh ditunda.
Lulus: "Beres kalau" 07; `g :feature:main:recordPaparazziDebug`, `banding-semua.sh feature/main/src/test/snapshots/images /tmp/banding-tablet` 22 gambar `tablet-*` LOLOS; layar HP tidak berubah (`g verifyPaparazziDebug --continue`, snapshot lama tidak direkam ulang); transaksi-baru-mendatar-l dilihat mata.

## 7 Bersih-bersih dan siap rilis (pemimpin + 1 pekerja)
Pekerja: butir 1, sendirian di seluruh repo, Muat `PEDOMAN; 01 Memasang` (butir 2 di sana = mengganti tema biru). Pemimpin: sisanya.
1. Hapus yang tidak dipakai: UI dan warna 2.0 (`WalletScaffold`, modal, tema biru, `modalBackHandling`), `softTotal`, `createNewFile`, `shareCSVFile`, `shareZipFile`, font lama, dependensi, uji gambarnya. Drawable lama (`ic_custom_*`, `ic_vue_*`, iconsax, Material Symbols, coolicons) WAJIB hilang: layar Lisensi tidak mencantumkannya. `temp/old-design` hilang kalau sudah kosong. Kolom data lama TIDAK dihapus.
2. `version-name` 3.0, `version-code` 216.
3. Uji naik: pasang APK demo 2.0 (tahap 0), pulihkan backup berisi banyak data, pasang APK demo 3.0 di atasnya. Saldo tiap akun, jumlah transaksi, budget, goal, utang, jadwal, template sama. Lalu backup 3.0, hapus data, pulihkan.
4. Ukuran APK demo dicatat; naik lebih dari 3 MB dari 2.0: cari sebabnya.
5. Kelancaran di HP nyata, APK demo, rute sama untuk 2.0 dan 3.0 (gulir Beranda, buka Akun, geser antar tab, lembar): `adb shell dumpsys gfxinfo com.wallet.louvre.debug reset`, jalankan, baca Janky frames dan persentil 90 dan 95. 3.0 tidak lebih buruk dari 2.0. Kalau lebih buruk: bayangan dan blur dulu.
6. `g testDebugUnitTest verifyPaparazziDebug detekt lintRelease assembleDemo` tanpa kegagalan baru; tidak ada fitur 2.0 yang hilang (`fitur-2.0.tsv`: pekerja mencocokkan per layar dengan kode, status `beda` = lihat kolom catatan); `connectedDebugAndroidTest` data dan domain; `cek-kit.sh feature app` 0 temuan; `git log v2.0.. --format='%an <%ae>|%cn <%ce>'` hanya bahawww.
7. TANYA.md dibacakan ke Bahar, lalu APK demo dan daftar ini. Merge ke main, tag, dan rilis HANYA sesudah Bahar bilang boleh.

**Cek Bahar di HP:** 1 naik dari 2.0, saldo cocok. 2 catat pengeluaran, pemasukan, transfer. 3 usap + dan tahan +. 4 kembali dengan geser, batal di tengah. 5 Hide saldo: semua layar dan widget. 6 gelap dan terang. 7 huruf HP besar. 8 bayar dan skip langganan. 9 bayar utang, nabung ke goal. 10 budget over. 11 filter lalu export PDF. 12 backup lalu balikin. 13 App lock, PIN salah, fingerprint. 14 widget. 15 notifikasi tagihan. 16 warna dan logo kartu akun.
