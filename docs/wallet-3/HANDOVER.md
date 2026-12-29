# Serah terima Wallet 3.0
Keadaan 28 Desember 2026, cabang `wallet-3`.

## Keputusan Bahar yang mengalahkan berkas lain
1. **Gambar menang untuk yang terlihat** (28 Desember 2026): ukuran, jarak, warna, ikon, teks, susunan tiap layar harus sesuai gambar. Spec tetap dipakai untuk perilaku, data, gerak, TalkBack, dan keadaan yang tidak punya gambar. Ini mengalahkan urutan "spec, gambar" di `CLAUDE.md` dan `PEDOMAN.md`.
2. Template transfer tanpa jumlah masuk ditolak, seperti 2.0.
3. Jalan terus sampai tahap 7 tanpa minta izin per tahap. Merge ke `main`, tag, dan rilis tetap menunggu izinnya.
4. Hemat token, tetapi fitur dan animasi tidak dipangkas.

## Mulai di mesin baru
1. `git clone`, lalu `git checkout wallet-3`. Pasang nama dan email commit dari `AGENTS.md`.
2. Pasang paket desain dari repo privat (butuh akses baca dari Bahar), dari akar repo ini:
   ```
   git clone --depth 1 https://github.com/bahawww/wallet-3-desain ../wallet-3-desain
   cp -r ../wallet-3-desain/{gambar,kode,aset,catatan} docs/wallet-3/
   ```
   Jangan di-commit di sini: repo ini publik. Jangan jalankan `alat/pasang.sh` atau `alat/ambil.py` lagi; hasilnya sudah ada di kode.
3. JDK 21, Android SDK (`platforms;android-37.1`, `build-tools;36.0.0`), `ANDROID_HOME`. Python 3 dengan `pillow` dan `numpy`. Jaringan ke Maven Google, Maven Central, dan jitpack.io.
4. `. docs/wallet-3/alat/env.sh`, lalu `g assembleDebug` harus mencetak LULUS.

## Desain dan aturan ada di mana
|Yang dicari|Berkas|
|---|---|
|Mockup, 1,5 px per dp|`gambar/<layar>-<keadaan>-<l terang, d gelap, k 360 dp huruf 1,3>.webp`|
|Keadaan apa di tiap gambar|`grep <nama gambar> docs/wallet-3/catatan/*-gambar.tsv`|
|Warna, huruf, jarak, sudut, gerak|`01-dasar.md`; kodenya `Kit.*` di `shared/ui/core/src/main/java/com/ivy/ui/kit`|
|Dock, bar, lembar, popup, toast, navigasi|`02-kerangka.md`, `02-peta.md`|
|Komponen dan tanda tangannya|`03-komponen.md`, `04-isian.md`, `API.md`|
|Dompet, koin, struk, amplop, toples|`05a-*.md`, `05b-*.md`|
|Tiap layar|`layar/<nama>.md`|
|Tablet dan lipat|`07-tablet.md`|
|Data dan hitungan|`08-data.md`|
|Boleh dan tidak boleh|`PEDOMAN.md`, contoh `gambar/benar-salah.webp`|
|Riwayat, masalah, uji yang dihapus|`JURNAL.md`|
|Pertanyaan terbuka|`TANYA.md`|

## Memeriksa satu layar
```
. docs/wallet-3/alat/env.sh
g :feature:budgets:recordPaparazziDebug :feature:budgets:testDebugUnitTest
python3 docs/wallet-3/alat/cek.py budget feature/budgets/src/test/snapshots/images
python3 docs/wallet-3/alat/lihat.py $WALLET_HASIL/cek-budget/budget-l.png potong.png 0,90,412,300
bash docs/wallet-3/alat/cek-kit.sh feature/budgets/src/main
```
`cek.py`: LOLOS = `banding.py` ketat; HALUS = 0 kotak beda di cek halus; GAGAL = daftar kotak `(beda, x, y)` dalam dp. `lihat.py`: kiri gambar, tengah aplikasi, kanan beda.
Gerbang resmi tetap LOLOS. HALUS adalah kelonggaran sementara yang belum disetujui Bahar.

## Batas serah terima
Agent sebelumnya berhenti sesudah tahap 6 langkah 1. Agent berikutnya mulai dari **tahap 6 langkah 2 (dua panel)**. Tidak ada pekerja lain yang masih jalan.

## Posisi
|Tahap|Keadaan|
|---|---|
|0 sampai 3|Selesai|
|4 Lainnya, App lock, Intro|Layar selesai. Uji penuh semua modul BELUM tuntas (terputus karena memori; 1.767 uji lewat tanpa gagal)|
|5 Widget|Selesai|
|5 Notifikasi, splash, shortcut|Selesai, belum dilihat di HP|
|6 langkah 1: rel, dialog, HP mendatar|Kode selesai, build, uji `feature:main` dan `navigation`, detekt, cek-kit lulus. Gambar `tablet-*`: 2 HALUS, 9 GAGAL (lihat bawah). Uji gambar HP: ada yang merah (lihat bawah)|
|6 langkah 2: dua panel|Belum. `DayScreen` sudah di `Screens.kt`, cabangnya di `IvyNavGraph.kt` masih kosong|
|6 langkah 3: engsel|Boleh ditunda|
|7 bersih-bersih, versi, uji naik|Belum|

## Sisa dari langkah 1
Uji gambar yang masih merah. Jangan merekam ulang sebelum Bahar setuju:
|Uji|Sebab|
|---|---|
|`KitShotTest` `layer[T]` (`uji-lapisan-t`)|Disengaja: jendela >= 600 sekarang memakai rel, snapshot lama masih dock. Perekaman ulang diblokir penjaga izin|
|7 gambar `LoansShot`|Beda 0,005 sampai 0,02%. Dugaan: langkah `autoSize` di `LoanSlip.kt` berubah dari .1 sp ke 1% (commit `36f6ab2`) tanpa rekam ulang|
|`SheetsPaparazziTest` account (legacy)|Desimal ".00"; sebabnya belum dicari|

Beda yang belum dibetulkan: jarak kategori di dialog Transaksi baru sekitar 5 dp terlalu rapat; inset mentah di `EditCategoryPage` dan `EditAccountPage`; tombol papan HP mendatar 53 dp, gambar 40 (rupa: ikut gambar). Tanda baris terpilih memang bagian langkah 2.

Yang sudah ada untuk langkah 2:
- Kit: `KitSide{Only,Left,Right,Dialog,Full}`, `KitPane(side,isTwoColumn,nav,leftTitle)`, `LocalKitPane`, `KitPaneBox`, `KitPanes(left,right?,emptyIcon)`, `KitDialog(isTwoColumn,onDismiss,content)`, `Modifier.paneMark(selected,radius,top,side,bottom)`, `kitLayout(DpSize)` = `Phone|Rail|TwoPane`, `kitIsLow`, `kitLeftPaneWidth`, `kitScreenSize()`, `LocalKitRightBack` (true = panah kembali di panel kanan).
- Navigasi: `Navigation.stack`, `paneEntry` (internal), `dialogHasTwoColumns(screen, window)`, `floatingOnRail(stack, tab)`.

## Urutan berikutnya
1. (Selesai) Notifikasi. Tinggal dilihat di HP.
2. **Mulai di sini**: tahap 6 langkah 2, dua panel. Muat `07-tablet.md` (Dua panel, Compose, Modul fitur, Uji), `02-peta.md` kolom Panel. Isi `DayScreen` di modul trends dan cabangnya di `IvyNavGraph.kt`. Langkah 3 (engsel) boleh ditunda. Layar HP (< 600 dp) tidak boleh berubah: `verifyPaparazziDebug` harus lulus tanpa merekam ulang.
3. Samakan dengan gambar (keputusan 1). Mulai dari kit karena mengenai banyak layar: angka keterangan baris tanpa `tnum`, pudar bawah halaman tanpa dock 102 dp, toast galat. Lalu baris `TANYA.md` bertanda "ikut spec" yang soal rupa. Soal perilaku (kolom CSV ditebak, halaman tidak digulir kalau muat) tetap ikut spec.
4. Sisa GAGAL per layar: tabel di `JURNAL.md`.
5. Uji penuh: `./gradlew testDebugUnitTest --continue --max-workers=2`, `verifyPaparazziDebug`, `detekt`. Tanpa batas itu mesin 15 GB kehabisan memori.
6. Tahap 7 di `RENCANA.md`, termasuk uji naik dari APK 2.0 (dibuat dari tag `v2.0`).

## Belum pernah dicoba di HP
Gerak, blur, dock, tahan dan usap, sidik jari dan kunci HP, jeda salah PIN, widget 2.0 tetap hidup setelah naik versi, notifikasi, ekspor dan bagikan PDF, kurs berinternet, TalkBack, naik versi dari 2.0.

## Catatan teknis
- `isLegacy = true` di `Screens.kt` untuk layar 2.0 memang disengaja (`02-peta.md`).
- `SharedPrefs.kt`, `Screens.kt`, `IvyNavGraph.kt`, dan `kit/` dipakai banyak modul: ubah satu orang saja pada satu waktu.
- Collector di `init` ViewModel membuat uji menggantung bersama Paparazzi; pakai `LaunchedEffect`.
- Di uji dengan `runAsyncTest`, jangan mengganti `coEvery` selagi layar masih memuat dari tiruan yang sama: ujinya jadi goyah. Tunggu `isLoading` false dulu.
