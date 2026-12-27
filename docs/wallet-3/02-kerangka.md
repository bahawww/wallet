# Kerangka
Satuan dp/sp. `ez` = Kit.ease = `MovementEasing` 2.0. Kode siap salin: kode/KitTransitions.kt. Tanda tangan: kode/kit-kerangka/frame/ (isi yang masih `TODO` ditulis pekerja). Peta navigasi: 02-peta.md. "Gerak mati" = skala animasi sistem 0: semua langsung, tahan dan seret tetap jalan.
Gambar: menu-l/d, l-usap, l-usap-gelap, label-ikon, tahan-l/d, tnhapus-l/d, tnakun-l, tnsemua-d, l-batal (toast aksi), galat-l, l-tunggu, l-muat, kosong-l, l-hide, akun-naik, geser-tepi-l, tombol3-beranda.

## Dari 2.0
| 2.0 | Jadi |
|---|---|
| navigation/NavigationRoot.kt, Navigation.kt | Tetap (tumpukan, SaveableState, ignoreTouches), kecuali umur ViewModel: 02-peta. Bungkus dengan SharedTransitionLayout; HAPUS CoveredShade |
| main/WalletFrame.kt | Tinggal memberi KitWindow data dan navigasi: `floatingOn` (02-peta; layar yang masih 2.0: persis seperti 2.0, daftarnya `StillOld` di berkas ini), aksi (AddActions.kt tetap), Hide saldo, Hide pemasukan (`SharedPrefs.flow`, 08 butir 5), mata uang utama (dibaca lagi tiap ganti halaman dan tiap `AllDataChange`), `overlay.onPage()` tiap ganti halaman; sekali saat mulai, di Dispatchers.Default: `preloadGrain(density)`, `CoinPile.warm()` |
| main/MainBottomBar.kt, DockTabs.kt, AddMenu.kt, AddButton.kt | Rupanya pindah ke kit/frame (`KitDockLayer`). Buang morph bergelombang |
| ui/motion/Backdrop.kt | Semua blur. Radius: tabel Blur di 01. Bilah atas: satu langkah saja |
| ui/motion lainnya | Tetap |
| component/WalletScaffold.kt, TopBar.kt, States.kt | Diganti KitPage, KitBar, KitEmpty/Skeleton. ScrolledDistance tetap |
| IvyModal.kt (ModalBottomSheet), ReorderModal, Toaster | Diganti KitSheet, Reorder, KitToast |

## Lapisan (bawah ke atas)
halaman (isi 0, fade dan blur bilah 3, bilah 4) < SharedFly 2 < tirai menu 4 < dock, +, isi menu 5 < pil usap 6 < KitSheet, ConfirmPopup, HoldMenu 7 < toast, IconTip 8 < menu Naikin/Turunin 9.
**KitWindow** (kit/frame) = semua lapisan ini, dipakai WalletFrame, KitShot, miniatur Setting, LockScreen. Dock dan + di luar halaman. Toast yang sudah tampil saat lembar dibuka turun ke bawah scrim (3); toast baru saat lembar terbuka tetap di 8.
Lembar, popup, HoldMenu satu host di sana (`KitOverlayState`), bukan jendela sendiri. Halaman menyusun lembarnya selama terbuka, dan hanya halaman yang menutupnya (berhenti menyusun): `onSave`, `onPick`, `onUse` dipanggil sekali dan tidak diikuti `onDismiss`. `KitLayer` mendaftarkannya ke host, isi baru MENGGANTI yang lama tanpa scrim berkedip. Sudah ada di KitOverlay.kt; tinggal scrim, gerak, kembali, fokus.
Inset: `LocalKitInsets` (kit/benda) kalau ada, baru WindowInsets. Kalau ada: tanpa blur, tanpa BackHandler.
Blur: saat lembar, popup, HoldMenu, atau menu + terbuka, blur bilah atas dan dock dimatikan; dock memakai dockS. Hanya tirai menu (31) dan HoldMenu (16) yang mem-blur. Android < 12: dock = dockS, bilah = bg penuh sampai 72% lalu memudar, tirai menu 60% bg, tirai HoldMenu alfa .9 (gelap .88).

## KitPage, KitBar, BarIcon, BarTitle, IconTip
- Isi: padding atas = bar status + 60, sisi 20, bawah = inset nav + 110. Jendela >= 600 (semua bagian di berkas ini): 07-tablet.md mengalahkan, dikerjakan di tahap 6.
- KitBar tinggi 56 di bawah bar status, grid 1fr/auto/1fr, sisi 8. BarIcon 48x48 bulat, ikon 24; tekan = sf seketika, hilang .3 s. Kiri kosong = Kembali; sisi kosong tetap 48.
- Judul di tengah 17sp w600 ls -.02em, 1 baris elipsis. BarTitle: tinggi 44, sisi 8, panah 16 on2, jarak 3; ketuk = PeriodSheet. Nama barang (budget, goal): tinggi sama, tanpa panah. Digeser > 32: 04b.
- Gulir > 8: blur + gradien muncul .22 s, area 128 (blur penuh sampai 80%, .5 di 91%, 0 di 100%); gradien bg 92% di 0, 82% di 45%, 50% di 74%, 0 di 100%, tinggi 132.
- Angka mini: begitu tepi bawah BigNumber (`LocalKitHero`, KitPage.kt) lewat garis isi (bar status + 60), judul diganti angkanya: judul alfa 0 dan y -8, angka y 8 ke 0; alfa .2 s, geser .32 s ez. Tidak dibacakan.
- Fade bawah: gradien 0 ke bg di 82%, tinggi inset nav + 102; tanpa dock: + 30 (tiga tombol: penuh di 42%).
- IconTip: tahan BarIcon 420 ms (batal kalau geser > 10): getar, label contentDescription tampil 2 di bawah ikon, padding 7x12, r 12, pri/onpri, 13sp w600, minimal 8 dari tepi. Masuk .16 s dari y -4. Hilang 900 ms sesudah dilepas; ketukannya tidak dijalankan.

## Dock
Beranda, Insight, Lainnya. Bawah = inset nav + 12, kiri 20. Tinggi 62, padding 6, r 31, bayangan soft, kaca `dock` blur 41 saturasi 1,6. Lebar tab = (lebar - 122)/3 (412: 96,7; 360: 79,3), tinggi 50. Jendela >= 600: diganti NavRail (07). Ikon 24 di atas nama 12sp w600 (maks 4,9% lebar layar), jarak 1. Aktif: on, ikon Fill; lain: on2, Regular; silang .2 s. Penanda r 25, sf (gelap #343438), bergeser .38 s ez.
- Ketuk tab lain: buka bagian terakhirnya (Insight ingat Kategori/Tren/Laporan) di gulir terakhir. Ketuk tab yang sedang dibuka = gulir halus ke 0 (KitPage mendaftarkan `scroll`-nya ke KitWindowState). Dari halaman dalam ber-dock: ke akar tab, tumpukan dikosongkan.
- Tab yang dibuka dengan geser: Insight dari Beranda = Kategori, dari Lainnya = Laporan (`IvyWalletCtx.insightPage`); lewat dock = yang terakhir. Isi tiap tab dalam SaveableStateProvider.
- `IvyWalletCtx` (legacy) mendapat: `insightPage: InsightPage` (Categories, Trends, Report; enum di `legacy.data.model`; `mutableStateOf`, bawaan Categories) = bagian Insight yang terbuka, di samping `mainTab`; `trendSheet: Int?` (null; nomor lembar di tren.md) = lembar Tren yang diminta halaman lain, dibaca Tren lalu dikosongkan. Diisi sebelum `selectMainTab(ANALYSIS)`.
- Hilang (tanpa dock): alfa .22 s, + meluncur ke tempatnya .42 s. Tanpa keduanya: alfa .22 s dan turun 40 (.42 s).
- Getar SegmentTick saat ganti tab. Semantik: Role.Tab, selected.

## AddButton, AddMenu, AddSwipe
AddButton 62 bulat pri/onpri, ikon 26, kanan 20, bawah sama dengan dock; letaknya tetap tanpa dock. Tekan: skala .95.
| Sentuhan | Akibat |
|---|---|
| Ketuk | Menu terbuka: tutup. Lainnya: `add` halaman (02-peta.md); tanpa `add`: form Pengeluaran (Pemasukan kalau dari kategori pemasukan) |
| Tahan 380 ms tanpa geser 10 | Getar, AddMenu |
| Geser >= 10 (dy < 4) | AddSwipe tampil. Terpilih kalau naik > 26 dan jarak > 44: `abs(dx) <= .55 naik` Pengeluaran, kiri Pemasukan, kanan Transfer. Getar tiap ganti. Lepas = buka form; lepas di luar = batal |
Isian awal: akun atau kategori (dan tipenya) halaman itu, juga untuk Langganan; Transfer hanya akun.
- AddMenu (atas ke bawah): Template (hanya di tiga tab dan kalau ada template), Langganan, Transfer, Pemasukan, Pengeluaran. Kanan 20, bawah inset nav + 86, jarak 8. Pil tinggi 54, padding 18/22, ikon 24, jarak 12, 16sp w600, dockS, soft. Masuk y 20 ke 0 dan alfa .3 s ez; tirai bg 60% + blur 31, .25 s; plus berputar 45 derajat .32 s. Ketuk di mana saja menutup.
- AddSwipe: kanan 20, bawah inset nav + 90, tinggi 62, padding 6, r 31, dockS. Tiga tempat 56x50, yang terpilih melebar ke 74 + 81 x skala huruf dan memuat namanya 15sp. Pil sf (belum sah) atau pri (sah), .3 s ez. Masuk y 12 dan skala .97, alfa .18 s. Plus ikut jari maks 8,4.

## KitSheet
Bawah penuh, tinggi ikut isi, maks tinggi - 60. dockS, r 30 atas, padding 10/20/inset nav + 16. Pegangan 36x4 on3, area sentuh sampai judul. Judul 22sp w600 ls -.035em, baris 44, aksi teks/ikon di kanan, deretnya 12 lewat tepi isi (ikon 8 dari jendela). Isi menggulir, padding atas 8. Tombol bawah diam, jarak 18. Scrim rgba(10,10,12,.36), gelap hitam .6.
- Masuk y 100% ke 0 .4 s ez, scrim .25 s. Keluar .28 s.
- Tutup: ketuk scrim, ketuk pegangan, kembali, tarik. Tarik mulai sesudah 7 turun (batal: naik 6, atau mendatar > 10): dari pegangan/judul kapan saja, dari isi hanya kalau gulirannya 0; tidak dari roda dan kotak teks. Ikut jari 1:1, scrim memudar sampai 10%. Lepas: tutup kalau > 1/3 tinggi, atau kecepatan > 350 dp/s dan sudah > 16; kalau tidak balik .32 s.
- Semua cara menutup tanpa simpan lewat satu `onDismiss`, supaya draf isian tersimpan.
- Fokus terkunci di dalam, kembali ke asal; `paneTitle` = judul.
Compose: Box + `AnchoredDraggableState(Hidden, Expanded)` + NestedScrollConnection; `imePadding`.

## ConfirmPopup, HoldConfirm, WaitSheet
Di tengah, lebar maks 330, sisi 24, r 32, padding 28/18/18, dockS, scrim sama. Benda 60 (ikon putar -5 derajat r 18; kartu akun 168x104 putar -4), jarak 18; judul 21sp w600 tengah; akibat (hanya kalau belum jelas) 15sp on2, jarak 8; tombol 52 dua kolom jarak 8, atas 24: kiri Batal (on 7%, gelap 12%), kanan aksi pri. Masuk skala .94 dan alfa .32 s; keluar .97, .18 s. Ketuk luar/kembali = Batal.
- HoldConfirm (hapus akun, hapus semua data): tombol satu kolom, aksi di atas, Batal polos di bawah. Tahan 1000 ms: isian pri dari kiri linear, teks terbalik warna di batasnya. Lepas dini: surut .28 s ez. Getar di awal dan selesai. Gerak mati: teks "Tahan 3, 2, 1" dan isi per sepertiga. Compose: `Animatable` + `drawWithContent { clipRect }`. TalkBack: `onClick` semantik langsung menjalankan, label "Hapus akun BCA, nggak bisa dibalikin".
- WaitSheet: lebar maks 280, padding 28/28/30: benda 60 yang sama dengan popup sebelumnya, jarak 18, judul, garis 4 r 2 (sf, isi on) jarak 22. Tidak bisa ditutup; kembali ditelan. Hanya untuk pindah mata uang utang atau akun ("Lagi dihitung"). Judul: utang dan akun `k3_loan_wait`. Export dan Backup: FilePopup (layar/filter-export.md). Garis ikut progres asli (gambar l-tunggu: .6); tanpa progres: ke 90% dalam 1,1 s, penuh saat selesai.

## KitToast
Satu saja, yang baru mengganti. Tengah, pri/onpri 14,5sp w600, maks lebar - 32. Tanpa aksi: tinggi 44, r 22, padding 10x20. Dengan aksi: 52, r 26, padding 4/4/4/20, tombol 44 r 22 onpri 16%. Galat: ikon peringatan 20 di kiri. Bawah = inset nav + 90, atau + 26 tanpa dock; kalau menimpa tombol bawah atau papan angka (`bottom` KitPage, atau halaman yang memakai `Modifier.toastAbove()`: `toastFloor`), naik ke 12 di atasnya. Teks panjang: dua baris, rata kiri, baris 1,25, tinggi tetap 52. Masuk y 10 + alfa .2 s, geser .32 s.
| Jenis | Lama |
|---|---|
| Hasil | 4 s |
| Galat | 6 s |
| Dengan aksi (Batalin, Coba lagi) | Tetap sampai: aksi lain diketuk atau gulir > 40 (paling cepat 4 s sesudah muncul), pindah halaman (kecuali muncul < 700 ms sebelumnya), ditarik turun > 18 |
liveRegion Polite, galat Assertive. `LocalKitOverlay.current.show(KitToast(...))`. Aksinya jalan sesudah halaman ditutup: panggil `UndoUseCase.launch(token)` (08 butir 10) atau usecase di scope aplikasi, jangan ViewModel halaman.

## HoldMenu
Tahan baris 380 ms (batal kalau geser > 8 atau gulir), getar. Kartu baris: sisi 8, r 22, tinggi min 74, padding 12, dockS, di letak asalnya (min 50 dari atas, 34 dari bawah); baris asli disembunyikan. Menu lebar 150 + 64 x skala huruf, kanan 8, 10 di bawah kartu (di atas kalau tidak muat), r 24, padding 6; baris 50, padding sisi 14, r 18, 17sp w500, ikon 22 kanan; Hapus terpisah 13 dengan garis ln. Tirai rgba(240,240,243,.42), gelap hitam .42, blur 16.
Masuk .34 s ez: menu skala .8 dari sudut kanan dekat kartu, kartu skala .975. Keluar alfa .2 s.
Jari boleh langsung digeser (> 14) ke aksi lalu dilepas; yang tersentuh berlatar on 7%.
Transaksi: Edit, Copy, Jadiin template, Hapus: satu untuk semua daftar, `rememberTxMenu()` (legacy). Layar lain memberi daftarnya sendiri. TalkBack: aksi sama sebagai `customActions`.

## Skeleton, KitEmpty, galat
- Skeleton tampak sesudah 250 ms (alfa .3 s), denyut alfa 1 ke .5 selama 1,8 s bolak-balik. Warna sf (gelap #242427). Baris: ubin 42 r 12, dua garis 11 (46% dan 28%; anak genap 58% dan 22%, judul hari ikut dihitung: baris pertama di bawah judul = 58%), kanan 64; tinggi 62. Angka besar (`BigNumber(value = null)`): balok r 14 setinggi kotak angka dan selebar `loadingText` (angka terakhir yang diketahui, atau contoh di spec layar), tanpa Rp. Tanpa `loadingText` (Kategori, Tren): balok 5,2 x 0,72 em, r 0,18 em, 0,17 em dari atas kotak. Label yang sudah pasti tetap teks; `isLabelLoading` = balok 15 r 8 di tengah kotak setinggi baris label asli (19,5 k). Judul hari: balok 25 r 8. Benda tetap tampil, angkanya tidak. TalkBack: "Memuat" sekali. Compose: `OpeningParts` + `infiniteTransition` di `graphicsLayer`.
- KitEmpty: angka 0, bendanya kosong, lalu satu baris untuk mulai ("Catat transaksi pertama", PlainTile plus). Pencarian/filter kosong = `KitEmpty("Nggak ketemu")`: 16sp w600 tengah, padding 52/56, jarak 14, pil "Hapus filter" (kalau ada filter).
- Aksi gagal = toast galat + Coba lagi. Isi halaman gagal = di tempat bendanya: judul, satu sebab, pil Coba lagi.

## Perpindahan
| Nama | Kapan | Gerak |
|---|---|---|
| Push / Pop | Halaman dalam | baru x 100% ke 0, lama ke -24% / balik; .42 s ez, tanpa gelap |
| Rise / Sink | Form (`rises`) | y 100% ke 0 .42 s / turun .36 s; yang di bawah diam |
| TabNext / TabPrevious | Tab, bagian Insight | lama alfa 0 dan 20 menjauh .11 s ease-out; baru dari 20, alfa .32 s tunda .04 |
| Melt | Ada SharedFly, ganti Push/Pop | lama .16 s, baru alfa .3 s tunda .08 |
Geser mendatar >= 56 dan >= 1,6 x tegak, hanya di halaman akar: Beranda, Kategori, Tren, Laporan, Lainnya (ujung berhenti). MainScreen hanya memindah tab; antar bagian Insight di `AnalysisPages` (3b), yang menelan gesernya. Tidak dari grafik, chip gulir, kartu akun, nama bulan.
Gulir: tiap halaman akar ingat; pindah bagian di dalam Insight (segmen atau geser) mulai dari 0; kembali = gulir persis. Fokus TalkBack halaman baru: judul.
Penjaga ketukan ganda: ketukan < 500 ms sesudah halaman berganti dan < 28 dari ketukan sebelumnya ditelan, kecuali Kembali dua kali.

## SharedFly
.44 s ez; benda dari letak dan ukuran lama ke baru, sisanya Melt. Hanya kalau keduanya di dalam layar: `sharedFly` mencatat kunci yang tampak per halaman, dan `flyKeyOf(screen)` (shared/ui/navigation) memberi kunci layar yang lebih dalam (akun `cd-<id>`, layar Akun `cd-` mana pun, Langganan `cal`, lainnya `tx-`, `sub-`, `kt-`, `ag-`, `tg-`, `pj-` + id di parameternya). Tercatat di halaman di bawahnya = `shares` di `kitMove`, juga saat kembali. Kunci: tabel di 02-peta.md.
Compose: SharedTransitionLayout di NavigationRoot, `sharedBounds(key, LocalScreenVisibilityScope, boundsTransform = tween(440, ez), resizeMode = ScaleToBounds(FillWidth, TopStart))`. Kunci dobel di satu halaman: hanya yang pertama. Angka besar: `heroKey(...)`.

## Tombol kembali dan EdgeBack
Urutan `kembali`: menu Naikin/Turunin, AddMenu, lembar/popup/HoldMenu, penanganan khusus halaman (`nav.onBackPressed`), form berubah = DraftGuard, halaman sebelumnya, tab lain ke Beranda, keluar aplikasi. Tanpa riwayat (dari notifikasi/widget): ke akar tabnya.
Di Beranda bersih, callback RootActivity `isEnabled = false` supaya pratinjau keluar sistem jalan. Pakai gestur sistem kiri dan kanan, jangan pendengar tepi sendiri (mockup: tepi 24, jadi > 56 atau jentikan > 450 dp/s).
EdgeBack (Android 14+): halaman mengecil mengikuti `progress`: g = 1-(1-p)^2, skala 1-.1g, geser sisi x (5% lebar - 8)g, y .14 x jari (maks 60), r 36, garis luar 1 edge, bayangan `css(18, 60, -12, Color.Black, .34f)` (gelap sama), digambar lewat `kitDrops` di pembungkus yang bergerak sama: di `edgeBackPage` ia ikut terpotong. Di belakangnya halaman tujuan, digelapkan rgba(10,10,12,.07), gelap .36. Dock diam. Jadi: ke 14% lebar, skala .86, alfa 0 .26 s. Batal: balik .28 s.
Tanpa pratinjau: ada lembar/menu (hanya ditutup saat lepas), penanganan khusus, gerak mati. Sesudah EdgeBack tanpa SharedFly. DraftGuard: halaman balik dulu, lalu popup.
Compose: `PredictiveBackHandler` di NavigationRoot; `SeekableTransitionState.seekTo(0f, tujuan)` agar tujuan tersusun dengan state-nya, gerak dari `Modifier.edgeBackPage`, lalu `nav.back()` + `snapTo`. Ganti `modalBackHandling` dengan KitOverlay.

## HideAmounts
SharedPrefs HIDE_CURRENT_BALANCE, satu untuk semua, tanpa animasi; `LocalAmountsHidden` dan `LocalIncomeHidden` dipasang KitWindow, juga `LocalCalculatorOrder` (`isCalculatorOrder` = kebalikan fitur `standardKeypadLayout`; WalletFrame yang mengisinya). Kit memakai `HiddenDots` (6 titik); `HiddenAmount` 2.0 (4 titik) tidak diubah dan hilang bersama layar 2.0.
- Ditutup: SEMUA uang yang ditampilkan: angka besar (Rp/kode tetap, titik dinaikkan .21em), kartu, baris, jumlah hari, struk, budget, utang, goals, lembar, popup, toast, angka mini, nilai grafik, tanda + dan minus, widget. Contoh: "•••••• balik ke GoPay".
- Tetap: tanggal, jam, jumlah hari/transaksi, persen (kecuali di Goals: ikut ditutup), cicilan ke-n, kurs, bentuk grafik/koin/amplop, papan angka dan angka yang sedang diketik (terbuka sejak tombol pertama), isian form di atas papan.
- Hide pemasukan (layar/setting.md) lewat fungsi yang sama.
- Over dan minus tampil sebagai Sisa biasa.
- contentDescription: "disembunyikan". `money(...)` untuk teks, `spokenMoney(...)` untuk semantik; bukan blur.

## Reorder
BarIcon pegangan 48 (ikon on4) di kanan baris. Seret pegangan > 4 langsung; atau tahan baris 300 ms (batal > 8). Baris terangkat skala 1,02, dockS + lift, getar; lainnya menyingkir .26 s; gulir sendiri 130 dari atas / 110 dari bawah, maks 12 per frame. Batal gestur = susunan semula.
Ketuk pegangan (atau tahan lalu lepas di tempat): menu Naikin/Turunin lebar 116 + 40 x skala huruf, r 22, baris 48; menu diam saat baris pindah (.24 s). Simpan tiap perubahan lewat `Reorderable` 2.0. Kisi juga (Kategori 3 kolom, Budget): letak tiap barang diukur di `reorderItem`, sasaran = barang yang tengahnya terdekat ke jari, yang lain bergeser dengan `graphicsLayer`, tanpa `animateItem`. TalkBack: customActions Naikin/Turunin, dibacakan "GoPay, urutan 2 dari 4". Lembar "Urutkan" = `SortSheet`: KitTile + nama + pegangan, tinggi 66, pegangan 12 lewat tepi kanan isi.

## Beres kalau
1. + diam dan tidak berkedip dari Beranda ke Akun, satu akun, lalu balik.
2. Bagian Insight dan gulir kembali persis; ketuk tab aktif naik ke 0.
3. Kembali menutup satu lapis tiap tekan; di Beranda sistem yang keluar.
4. Ketuk ganda di Simpan tidak membuka apa pun.
5. Hide saldo: tidak ada uang tersisa di teks maupun TalkBack, termasuk popup dan toast.
6. 360 dp huruf 1,3x: dock 20..270, + 278..340, nama tab utuh.
7. Uji unit umur ViewModel (02-peta): entri yang ditumpuk memakai yang sama saat kembali; yang keluar dari tumpukan di-`onCleared`.
