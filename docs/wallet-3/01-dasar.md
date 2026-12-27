# 01 Dasar (token)
Salin ke `shared/ui/core/src/main/`: `kode/Kit{Colors,Type,Shape,Motion,Theme,Format,Transitions}.kt` ke `java/com/ivy/ui/kit/`, `aset/font/inter_variable.ttf` ke `res/font/`, lisensinya ke layar Lisensi. Nilai lengkap ada di kode. 1 px mockup = 1 dp.
## Warna `Kit.colors`
|nama|terang|gelap|pakai|
|---|---|---|---|
|bg|FFFFFF|000000|halaman|
|on / on2|111112 / 68686E|F4F4F5 / A0A0A7|teks utama / teks kedua|
|on3|B4B4BA|55555B|mati, pegangan lembar.|
|on4|8A8A90|6E6E75|panah baris, pegangan seret, angka nol|
|sf|F3F3F5|1B1B1D|tombol alt, isian, segmen, pil, baris ditekan|
|sel|ECECEF|262629|pilihan yang diisi|
|ln|151719 10%|FFFFFF 10%|garis tipis|
|pri / onpri|151516 / FFFFFF|F4F4F5 / 111112|tombol utama, +, toast, terpilih / isinya|
|paper / paper2|FFFFFF / FBFBFC|1B1B1E / 121214|kertas / lembar di belakangnya|
|edge|151719 12%|FFFFFF 13%|tepi benda|
|dock / dockS|FFFFFF 82% / FFFFFF|1E1E21 80% / 1E1E21|kaca dock / lembar, menu, popup, dock tanpa blur|
|tb|F2F2F4|1C1C1F|ubin ikon|
|w1 w2 w3 / stitch|2B2B2E 141415 0B0B0C / putih 20%|3A3A3E 232326 1A1A1C / putih 22%|kulit dompet / jahitan|
|thumb / mark|FFFFFF / F3F3F5|39393D / 343438|penanda segmen / penanda dock dan usap +|
|raised|F2F2F4|2C2C30|ubin di popup dan di baris yang ditahan|
|scrim|0A0A0C 36%|000000 60%|belakang lembar dan popup|
|holdTint / holdSolid|F0F0F3 42% / 90%|000000 42% / 88%|belakang menu tahan: di atas blur / tanpa blur|
- Isi lembar dibungkus `KitSheetColors {}` (gelap: sf, tb = 2B2B2F). Menu ditekan = `press()` (on 7%). Tombol abu di popup = `press(strong = true)` (gelap 12%).
- Uang masuk cukup tanda +. Galat dan hapus tidak merah.
- Tinta di atas kartu berwarna merek (bank, e-wallet, Tunai): selalu putih. Di atas warna pilihan pengguna = `inkOn(warna)`: L = luminans WCAG; 1,05/(L+0,05) < 4,5 jadi 151516, selain itu putih. Warna kartu tidak diubah (`userColor()` 2.0 tidak dipakai).
## Huruf `Kit.type`
Inter variabel (wght, opsz), hanya bobot 500 dan 600. Warna diberi di tempat pakai. Fitur: `calt`, plus `tnum` di gaya bertanda t. `ss03` di CSS tidak ada di font mockup: jangan dinyalakan. Arab, Hindi, Kannada, China otomatis memakai huruf sistem dengan jarak huruf 0.

Skala: **k** = huruf HP penuh. **kb** = 1+(k-1)*0,3. **maks** = dibatasi persen lebar jendela. Jarak huruf ada di kode. Sudah dihitung di `KitType`: jangan dikali lagi, jangan menulis `.sp`.
|gaya|px / baris / bobot, skala|pakai|
|---|---|---|
|hero t|50/1,06/600 kb, maks 12,6%|angka besar|
|heroUnit|25/1/600 kb, maks 6,3%|Rp di depannya, on2|
|title|30/1,1/600 kb|judul intro, nama aplikasi|
|key|25/1,3/600 kb|papan angka|
|headline|24/1,15/600 kb|judul langkah impor, nama kategori|
|sheet|22/1,3/600 kb|judul lembar|
|popup|21/1,22/600 kb|judul popup|
|number t|19/1,3/600 kb|angka kedua: saku dompet, rincian|
|bar|17/1,3/600 kb|judul bar, bulan di kalender|
|cell t|16/1,3/500 kb|tanggal di kisi|
|section|19/1,3/600 k|Hari ini, Privasi|
|menu|17/1,3/500 k|menu tahan|
|field|17/1,2/500 k, min 16|isian teks|
|row|16/1,25/600 k|judul baris, 2 baris|
|body|16/1,3/500 k|bawaan|
|amount t|16/1,3/500 k|jumlah di kanan|
|button|16/1,3/600 k|tombol|
|card t|16/1,3/600 k, maks 5,5%|nama dan saldo di kartu akun|
|label|15/1,3/500 k|di bawah angka besar, on2|
|para|15/1,4/500 k|isi popup|
|segment|14,5/1,3/600 k, maks 5%|segmen|
|toast|14,5/1,25/600 k|toast|
|pill|14/1,3/600 k|pil|
|meta t|14/1,3/500 k|kanan judul hari|
|sub t|13,5/1,3/500 k|keterangan baris|
|caption|13/1,35/500 k|keterangan kecil, struk. 600 = nama ikon (tip)|
|axis t|12,5/1/500 k|sumbu dan label grafik|
|dock|12/1,2/600 k, maks 4,9%|nama tab. 500 = nama hari di kalender|

Pasangan lain di mockup = gaya di atas + `.copy()`:
|px di mockup|ambil|
|---|---|
|15 w600 (tautan, chip), 15 baris 1,25 / 1,35 (struk)|label / para|
|14,5 w500 baris 1,25 sampai 1,5|para, 14,5|
|16 w600 kb (kisi terpilih), 16 maks 4,6 sampai 4,9%, 15,5|cell, row|
|17 w600 / w500 k, 18 k|menu, bobot 600|
|19 kb w600 bukan angka, 20, 18 kb|number|
|24 w500 baris 1, 26, 27, 28 kb (jam, kalkulator)|key, ukuran itu|
|21 baris 28 kb (Laporan), 25 baris 1,15 maks 15% (amplop)|popup, key|
|34 dan 40 kb (PIN, angka status, maks 11%), 46 kb (intro)|title, ukuran itu|
|13 w600 (chip kecil), 13 maks 4% (kategori di Catat)|caption|
|12 sampai 11 (minggu, lencana)|dock|

Tanpa skala: huruf di ubin 19/1/600/-.03, tanggal di ikon kecil, tulisan pada benda (76, 64, 58). Tulis `Kit.type.style(px, 1f, ...)`, angkanya di spec layar atau 05.
Hero kepanjangan: hurufnya mengecil (paling kecil 0,34x), tinggi kotaknya tetap.
## Ukuran `KitSize`, `KitRadius`
- Sisi halaman 20 + `WindowInsets.displayCutout`. Jarak: 4 6 8 10 12 14 18 20 24 28 30. Baris: tinggi min 62, isi atas bawah 9, ubin ke teks 14. Judul hari: atas 30, bawah 6, tinggi min 32.
- Radius: ubin 12, item menu 16, baris/kartu/pil 18, kertas/toast 22, menu dan segmen 24, tombol 27, lembar 30 atas, dock 31, popup 32, halaman saat ditarik 36.
- Ikon: bar 24, tombol + 26, menu 22, isian 20, panah baris 18, pil dan judul bar 16, di ubin 55%.
- Sentuh: paling kecil 48x48. Pil 36, segmen 40, pegangan lembar 36x4: perluas areanya, bukan gambarnya.
## Bayangan `Kit.shadow`
`Modifier.kitDrops(Kit.shadow.lift, bentuk).background(warna, bentuk).kitInners(Kit.shadow.lift, bentuk)`.
lift = kertas dan benda di halaman. soft = dock, +, tombol menu +. menu = menu tahan, baris terangkat, Naikin/Turunin. popup, thumb (segmen), card (kartu akun di dompet).
- Bayangan lain ditulis sebagai CSS `y blur spread warna`: `css(y, blur, spread, warna, alpha)`. Radius Compose = blur CSS x 0,866. `0 0 0 Npx` = garis luar N dp.
- `dropShadow` menggambar juga DI BAWAH isi: latar benda harus padat. Spread minus hanya untuk sudut yang sama besar; sudut beda (saku dompet) pakai `drawBehind` + `Path`.
- Gelap: pemisahnya garis putih 11%, bukan bayangan. Jangan dihilangkan.
## Blur: pakai `com.ivy.ui.motion.Backdrop` 2.0
Radius Compose = blur CSS / 0,577.
|tempat|radius|warna di atasnya|di bawah Android 12|
|---|---|---|---|
|bar atas (gulir > 8, 220 ms), tinggi 128 dari atas jendela|14 dp, topeng penuh sampai 80%, 50% di 91%, habis 100%|bg 92% di 0, 82% di 45%, 50% di 74%, 0 di 100% (tinggi 132)|bg penuh sampai 72%, lalu 0|
|dock|41 dp|dock|dockS|
|belakang menu +|31 dp|bg 60%|bg 60%|
|belakang menu tahan|16 dp|holdTint|holdSolid|
- `BlurSteps` 2.0 dua lapis: ganti jadi satu lapis 14 dp dengan stop di atas.
- Blur dock dan bar mati selama lembar atau menu terbuka (dock jadi dockS).
## Gerak `KitCurve`, `KitTime`
`Kit.ease` (.32,.72,0,1) semua yang bergerak. `Kit.easeTap` (.23,1,.32,1) jawaban jari. `Out` (0,0,.58,1) pudar masuk/keluar. `Fade` (.25,.1,.25,1) warna, alfa di tempat. `Run` (.4,.1,.3,1) garis tunggu, printer. Tanpa spring. Gerak lewat `graphicsLayer {}`.
|apa|ms, kurva|
|---|---|
|halaman masuk/keluar: geser 100%, yang di bawah 24%|420 ease|
|layar input naik 100% / turun|420 / 360 ease|
|ganti tab: geser 20 dp + alfa / yang lama hilang|320 tunda 40 ease / 110 Out|
|melebur (ada benda terbang) masuk / keluar|300 tunda 80 / 160 Out|
|benda terbang (SharedFly)|440 ease|
|lembar naik / tutup, scrim|400 / 280 ease, 250 / 280 Fade|
|popup masuk alfa+skala ,94 / keluar ,97|320 / 280 ease, alfa keluar 180|
|menu tahan skala ,8 dari sudut, baris dari ,975 / keluar|340 ease / 200|
|tombol menu + naik 20 dp / + berputar 45 derajat|300 / 320 ease|
|usap dari +: pil dan penanda|300 ease|
|penanda dock / segmen|380 / 340 ease|
|judul bar jadi angka, 8 dp|320 ease, alfa 200|
|tombol ditekan ,97 / + ,95|200 / 240 easeTap|
|baris ditekan: sf muncul seketika, hilang|0 / 300|
|toast naik 10 dp|320 ease, alfa 200|
|papan angka turun/naik|360 ease|
|susun ulang: tetangga menyingkir, lepas / satu langkah|260 / 240 ease|
|tarik dari tepi batal / jadi|280 / 260 ease|
|kerangka memuat: muncul / denyut alfa 1 ke ,5|300 tunda 250 Out / 1800|
|tahan buat hapus|1000 linear, lepas 280 ease|

Tahan: 380 ms (baris, +, tombol angka), 420 (nama ikon, kartu di Akun), 300 (susun ulang); batal kalau jari bergeser > 8 dp (+ dan nama ikon: 10).
`Kit.calm` juga menyala di `LocalInspectionMode` (Paparazzi, pratinjau): semua gerak masuk mulai dari keadaan AKHIR, skeleton tidak berdenyut, kursor angka tidak digambar.
Animasi dimatikan di HP: Compose langsung ke akhir. `Kit.calm`: tahan buat hapus tetap 1 detik tapi menulis "Tahan 3, 2, 1" dan terisi per sepertiga; tarik dari tepi tanpa pratinjau.
## Haptik `view.kitHaptic(KitHaptic.X)`
Cadangan API lama ada di kode. Pass = SEGMENT_FREQUENT_TICK, Tick = SEGMENT_TICK, Hold = LONG_PRESS, Reject = REJECT, Confirm = CONFIRM.
|kejadian|X|
|---|---|
|baris bertukar saat diseret|Pass|
|sasaran usap + berganti, nama ikon muncul, tahan buat hapus mulai, tiap langkah saat `calm`|Tick|
|tahan baris, +, kategori, kartu akun, tombol angka; baris terangkat|Hold|
|isian kurang, jumlah melebihi, PIN salah|Reject|
|tahan buat hapus penuh|Confirm|

Dipertahankan dari 2.0: papan angka, ganti tab dock, pindah titik grafik = Tick. Lainnya tidak ada haptik (sakelar, segmen, baris).
## Kelas ukuran `Kit.window` (termasuk bar sistem)
|nama|syarat|akibat umum|
|---|---|---|
|pendek / rapat|tinggi < 850 / < 700|tombol angka 54 jadi 48 / 44|
|rendah|< 600|tombol angka 40, lembar maks tinggi - 44|
|mepet|< 430|tombol angka 34 di lembar|
|lebar|lebar >= 600|rel, panel, dialog, dan lebar isi (480): 07-tablet.md|
|besar|k >= 1,5|jumlah turun ke bawah nama (masuk 56 dp), nama 3 baris|
|susun|lebar/k < 276|kartu akun: nama lalu saldo; kepala kartu 18+40*min(k,2), biasanya 28+20*k|

360 dp: k 1,3 = hero 45,4, dock 15,6. k 2 = hero 45,4, bar 22,1, dock 17,6, kelas besar dan susun aktif. Tinggi baris, tombol, pil = MINIMUM. Teks membungkus, angka uang mengecil, dock dan segmen satu baris.
## RTL
Manifest 2.0 `supportsRtl="false"`: biarkan. Arab tetap bersusun kiri ke kanan. Tulis `start/end`, panah `autoMirrored`. Benda, grafik, papan angka tidak pernah dicermin.
## Angka dan tanggal (`KitFormat.kt`, locale = `DevicePreferences.locale()`)
|apa|hasil id-ID|fungsi|
|---|---|---|
|jumlah|1.750.000|Layar memakai `money(...)` (02 HideAmounts), yang memanggil `kitAmount`: aturan desimal di bawah sudah di dalamnya. `kitNumber(...)` hanya untuk yang bukan uang|
|tanda|−28.000, +28.000, nol tanpa tanda. Minus U+2212, bukan "-"|`KitSign.Both` di baris dan total hari|
|transfer|tanpa tanda, kecuali di halaman akun|`KitSign.None`|
|rupiah|tanpa kode di baris; Rp hanya di angka besar|desimal 0; 2 hanya kalau tidak bulat. `hideZeroDecimalsOfIdr` 2.0 diabaikan|
|mata uang lain|USD 12,50: kode, spasi, angka|2 desimal; JPY KRW VND dan sejenis 0; kripto maks 8 tanpa nol ekor|
|ringkas (grafik)|1,5 jt, 28 rb, 1,2 M, 950|`kitShort`. Bukan IDR dan bukan bahasa Indonesia: 1.5m, 28k|
|judul hari|Hari ini / Kemarin / Selasa, 22 Des / Rabu, 24 Des 2025|`kitDay`|
|tanggal|22 Des, 24 Des 2025|`kitDate`. Tahun: tahun lalu, atau > 97 hari ke depan di tahun lain|
|jatuh tempo|Sabtu, 26 Des; tahun mulai bulan ke-12|`kitBillDay`|
|simbol|Rp, $, S$; tanpa simbol = kodenya|`kitSymbol`|
|jam|17.20|`kitTime` (kit/frame), ikut 12/24 jam HP. Di kit "sekarang" = `kitNow()`, bukan `LocalDate.now()`|
|periode|Desember; Des 2025; 25 Nov – 24 Des; 7 hari terakhir|04b "Nama di bilah"|

`FormatMoneyUseCase` (k/m/b, "-") jangan dipakai layar 3.0. Minggu mulai Senin.
## Bar sistem
- `enableEdgeToEdge()` tetap; tambah `window.isNavigationBarContrastEnforced = false` (API 29+).
- Mockup: status 44, gestur 18, tiga tombol 48. Aplikasi: inset asli. Bar = atas + 56, isi mulai atas + 60, dock = bawah + 12, akhir isi = bawah + 110.
- Lembar dengan isian teks memakai `imePadding`.
- Ikon status gelap di tema terang, terang di gelap. `DarkBelowStatusBar` tidak dipakai lagi.
- `wallet_surface` di `app/src/main/res/values/colors.xml` = FFFFFF, `values-night` = 000000 (pemimpin, tahap 2).
## Memasang KitTheme
1. Di `IvyMaterial3Theme`: `content = { KitTheme(dark, content) }`. Semua (juga `IvyTheme` lama dan Paparazzi) lewat sana. Layar 2.0 yang tersisa tetap biru.
2. Setelah layar 2.0 terakhir hilang: `colorScheme = kitColorScheme(dark)`, tipografi Material memakai keluarga Inter, hapus `DarkColors`, `TrueBlackColors`, `hero*`, `google_sans_flex.ttf`. `WalletMotion` tetap.

Pilihan tema (`S.pengaturan`): dua gambar Terang dan Gelap, plus sakelar "Tema ikut HP".
`Theme` 2.0: AUTO = sakelar nyala. LIGHT = Terang. DARK dan AMOLED_DARK = Gelap, selalu hitam murni.
Ketuk gambar = simpan LIGHT atau DARK, sakelar mati. Sakelar nyala = AUTO, dimatikan = simpan tema yang sedang tampil. Baris AMOLED hilang: `amoledDark` tetap di data (backup lama terbaca), diabaikan. Tanpa warna dinamis.
## Beres kalau
- `Kit.type.hero` "12.450.000" di 412 dp = 261 x 53 dp; "Warung Bu Sri" `row` = 105,5 x 20.
- Gelap: piksel latar tepat 000000, juga dengan `amoledDark` mati.
- Huruf HP 1,3x: row 20,8 dp di Android 13 dan 14.
- `kitShort(999600.0, "IDR", id)` = 1 jt; `inkOn(DCDDE2)` = 151516; `inkOn(2457D6)` = putih.
