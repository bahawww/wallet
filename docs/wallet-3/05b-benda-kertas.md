# Benda kertas: Tren, struk, kalender, amplop, toples, karcis
Kode siap salin: `kode/benda/{KertasAlat,SpiralPaper,DailyBars,PrinterReceipt,DateTile,TearCalendar,Banknote,Envelope,Jar,LoanTicket}.kt`, paket `com.ivy.ui.kit.benda`. Butuh juga `BlurMask.kt` dan `WalletObject.kt` (konstanta `TNUM`) dari 05a. Aset: `aset/benda/kertas_serat.png` ke `res/drawable-nodpi/`, muat sekali dengan `ImageBitmap.imageResource` (jangan bitmap HARDWARE).
JANGAN menggambar ulang atau merapikan angkanya. Gambar (kiri mockup, kanan Compose; kotak hitam = tempat ikon): `gambar/benda-{tren,struk,kalender,amplop,toples,karcis}.webp`; baris akhir toples = Nabung di 250, 420, 560, 760 ms.

## Dipakai semua
- `ink = PaperInk.of(gelap)`: warna benda sudah di dalam, tidak perlu dikirim. `text = Kit.type.paint`; ukuran dan bobot diatur bendanya.
- Bayangan digambar DI LUAR ukuran benda: induknya jangan `clip`, dan sisakan jarak halaman 20 dp.
- Gerak dikirim sebagai lambda ms (`{ jam.value }`), dibaca waktu menggambar: tanpa recomposition. `Float.MAX_VALUE` = diam. Pakai `rememberObjectClock(kunci, TOTAL, play, wait)`; kurva sudah ada di dalam. Pratinjau dan snapshot (`LocalInspectionMode`): semua benda langsung di keadaan akhir. `hidden` dan `oldAlpha` struk milik layar: mulai dari nilai akhirnya kalau `Kit.calm`. `SpiralPaper` dan `TearCalendar`: `still = Kit.calm`.
- Kinerja: bagian diam jadi ImageBitmap sekali di `PaperCache` (LRU 32 MB, dipakai bersama benda seukuran); per bingkai hanya `drawImage` dan path yang sudah jadi. `PaperCache.clear()` dipanggil RootActivity (`onTrimMemory`). Jangan membuat Path, Brush, atau Paint baru di `onDraw`.
- Hanya Android: `Paint.blurMask` (BlurMaskFilter), selalu ke bitmap, aman dari API 28.

## SpiralPaper (Tren), tinggi 262
`SpiralPaper(ink, pages, current, still) { i -> Box(fillMaxSize().paperGrid(ink)); if (dekat) DailyBars(...) }`
| Bagian | Ukuran |
|---|---|
| Lembar | radius 22, garis 1; dua lembar di bawahnya turun 5 dan 10, masuk 4 dan 9 |
| Lubang | 16 buah, 8, 11 dari atas, 24 dari sisi, diam waktu lembar dibalik |
| Kisi | 16,75; garis tegak dari tengah + 8 |
| Tombol rentang (KitPill) | atas 36, kanan 12, tinggi 36, latar sel, sisi 11, lebar min 58k + 22 |
Ganti lembar: engsel di tepi atas, rotationX 0 ke 86, mata 1500 dp, 460 ms Kit.ease; bayangan 0 ke .16; memudar waktu hampir tegak. `paperPad(ink)` = kertas lain (Hitungan).

## DailyBars dan garis (satu composable, `TrendSheet.bars`)
Sumbu: tepi 22, nol di y 217,25 (baris kisi 13), puncak di baris `topRows`. y = 217,25 - (v - min) / (maks - min) x (217,25 - puncak); min = 0, atau nilai minus terendah (garis nol 1 dp muncul).
| Lembar | lines | topRows (huruf > 1,4x) | Lain |
|---|---|---|---|
| Per hari | 1, bars | 4 (5) | average, peakText |
| Pengeluaran | 1 kumulatif | 4 (5) | usual + tags "Biasanya" + tagUsual; tanpa riwayat: peakText |
| Total saldo | 1 | 6 (7) | peakText |
| Selisih | Pengeluaran lalu Pemasukan | 7 | tags dua. Hide pemasukan: 1 garis (Pengeluaran), 1 tag |
- Batang: lebar = setengah jarak hari, 1,5 sampai 7, ujung bulat; hari 0 kosong. Lebih dari 62 hari: satu batang per 7 hari (lebih dari 434 hari: ceil(N/434) x 7), nilainya rata-rata per hari.
- Garis 2,4; garis kedua on4; putus-putus 1,5 (4, 5); titik 10 dengan ring kertas 3. Nama ujung mencari tempat sendiri (`placeTags`).
- Angka puncak setengah kisi di atasnya; di samping titik kalau puncaknya titik diam.
- Tahan: `hold` = `sheet.indexAt(fraksi, lebarDp)` dari ChartScrub, `holdFade` 0..1 160 ms: batang lain alpha .28, atau garis tegak alpha .5. Nama di bawah jari tebal, yang tertabrak hilang.
- Gambar pertama (`TREND_DRAW_MS` 1100, sekali selama aplikasi hidup): batang tumbuh dari nol 560 ms tunda 100; garis 900 ms tunda 120 kurva (.45, 0, .15, 1); titik dan angka memudar masuk 250 ms tunda 850.
- Data kosong: `last = -1`, hanya sumbu. Memuat atau gagal: kertas tanpa DailyBars. Hide saldo: kirim "••••••" sebagai peakText dan nilai tags, `hideAmounts` tetap false; `describe` tanpa angka.

## PrinterReceipt (Laporan)
`PrinterReceipt(ink, lebarLayarDp, hidden = { 0f }, old, oldAlpha) { Column(receiptPaper(ink).padding(p, 20, p, 26)) {...}; slip }`, p = `receiptPadding(lebar)` (18).
| Bagian | Ukuran |
|---|---|
| Batang pencetak | 20, radius 10; kertas keluar dari y 10; sisi kertas = 0,28 lebar - 100, antara 10 dan 16 |
| Gigi sobekan | 7 lebar, 3,5 tinggi, jumlahnya dibulatkan ke lebar kertas |
| `ReceiptRow` | min 44, atas 12 bawah 10; kolom tanggal 12 + 18kb (30), huruf >= 1,5x 8 + 16k; huruf 15, tanggal 13 on2; titik tiap 5 |
| `ReceiptDayTotal` | garis 1 di atas, 13 on2; hanya hari dengan 2 baris bukan transfer atau lebih |
| `ReceiptTotals` | garis putus 5/4, baris 34; baris akhir 17 SemiBold tanpa titik |
| Nama bulan | 13 on2, atas 16 bawah 4 |
| Slip Telat dan Berikutnya | `receiptPaper(ink, teethTop = true, teethBottom = false, bottomRadius = 3f)`, langsung di bawah gigi; isi pertama padding 7/2, terakhir 2/6, garis ln di antaranya; kepala `ReceiptFoldHead` 52 |
- Ditekan: latar sel radius 10, 10 lebih lebar kiri kanan. Kalau slip berdiri sendiri: `teethTop = false`, padding atas 20.
- Struk boleh ribuan dp. Tampilkan 120 baris, lalu Lihat lagi.
- Huruf 1,5x ke atas (sudah di `ReceiptRow` dan `ReceiptTotals`): titik hilang; jumlah turun ke bawah nama, rata kanan, hanya kalau tidak muat sebaris.
| Gerak | Nilai |
|---|---|
| Filter berubah | baru: hidden 1 ke 0, paling jauh 900 dp, 560 ms Kit.ease; lama: oldAlpha 1 ke 0, 260 ms tunda 60 ease-out |
| Memuat | hidden 1 ke .12, 2600 ms (.2, .6, .2, 1), kertas 5 baris abu |
| Buka lipatan | rotationX -72 ke 0, mata 700 dp, engsel atas, alpha .2 ke 1, 420 ms; panah 180 derajat 300 ms; slip di bawahnya meluncur 420 ms |
| Export, `MiniPrinter` 168x136 | hidden 1 ke 0, 1500 ms (.4, .1, .3, 1); gagal: berhenti di tempat, kalau belum bergerak .72 |

## TearCalendar (Langganan)
`TearCalendar(months, current, selected, weekdays, ink, text, compact = tinggi jendela < 850)`. Tinggi `calendarHeight(baris, k, compact)`: 5 minggu = 338, 6 = 386; compact 14 lebih pendek (324, 372), sel mulai 8 lebih atas.
- 11 ring 9x22, 28 dari sisi, naik 9. Judul 19kb, hari 12k (paling besar 4,1% lebar layar) on2, tanggal 16kb; sel (lebar - 24) / 7 x 48; di luar bulan on3; hari ini lingkaran pri 34.
- Tanda: ubin 35 radius 10, miring tetap `markTilt(tgl)`; 2 atau 3 di satu tanggal mekar 13 derajat (dipilih 16, 360 ms), hanya yang depan bergambar. Isi slot `tiles`: logo 58%, ikon 55% dari 35 (33 kalau lebih dari satu).
- Lencana tanggal: 16 tinggi, radius 6. Selesai: ada centang. Dipilih: hitam. Telat: hitam selama tidak ada yang dipilih.
- Pindah bulan (tombol diam 44, atas 12, compact 7, kanan 52 dan 8, DI ATAS ring; atau usap > 40 dp): rotationX 0 ke 128, poros 2 dp di atas kertas, mata 2600 dp, 560 ms Kit.ease; lewat 90 derajat tampak punggung polos. Lembar bawah terang 400 ms. Beda tinggi: daftar di bawah meluncur 420 ms.
- Ketukan: taruh Box clickable 48 di `month.dayOffset(tgl, lebar, k, compact)` untuk tiap tanda.

## DateTile (Beranda)
`DateTile("24", ink, text)`: 42x42 radius 12, dua pin 4x9 masuk 11, naik 3. Angka 19, nama bulan 3 huruf 15; tidak ikut skala huruf.

## Envelope dan Banknote (Budget), 180 : 210
`Envelope(sisa, limit, seed, ink, text, "Over", serat, hidden, lift, motion, eye) { tulisan muka }`. Satuan u = lebar / 180. seed = angka tetap per budget (budget.md).
| Rumus (`NoteStack.of`) | |
|---|---|
| d = sisa / 50.000 dibulatkan turun; n lembar | d < 1: 1; d < 6: d; selebihnya 5 + ceil((d - 5) / 2), paling banyak 18 |
| Warna | lembar ke-5 ke belakang kemerahan (100 ribu) mulai i = n - floor((d - 5) / 2) |
| Lembar depan F, r = min(1, sisa / limit) | r < 3%: 8 + 100r (angka tidak tampil); selain itu 24 + 8r |
| Tinggi tumpukan H | maks(F + 1,2(n - 1); min(F + 7,6(n - 1); 10 + 66 x r^0,4)) di atas bibir saku (y 82) |
| Angka lembar depan | 50; sisa < 50 ribu: 20, 10, 5, 2, 1 |
Mata uang lain: ubah dulu ke rupiah. Limit 0 atau sisa 0: amplop kosong. Sisa minus: slip putih "Over" miring -2,5. Hide saldo: slip dengan `kit_eye_off` 22u; angka muka jadi titik. Memuat: limit 0, tanpa tulisan.
Muka: inset atas 54%, sisi 8,5%, bawah 7,5%; isinya di layar/budget.
| Gerak | Nilai |
|---|---|
| Pertama buka | `NoteMotion(ms, enterIndex)`: tiap lembar naik 74u, 520 ms, tunda min(kartu, 5) x 45 + maks(0, 7 - i) x 18 + 100; TOTAL `NOTES_ENTER_MS` 850 |
| Isi berubah | `NoteMotion(ms, from = lama)`: lembar lama bergeser 520 ms, yang baru naik dari saku, yang keluar turun, selisih 14 ms per lembar; TOTAL 760, mulai 240 ms setelah layar |
| Ditekan | skala .98, 200 ms Kit.easeTap; lift 0 ke 1, 320 ms Kit.ease |

## Jar (Goals), 200 : 238
`Jar(slot, part, ink, hidden, motion) { u -> JarSticker(z, "20%", penuh, text, fontScale = k) { ukuran, warna -> ikon } }`
- slot = nomor tumpukan milik goal, disimpan dan tidak berubah walau goal lain dihapus. 1 sampai 3 tumpukan asli, 4 sampai 6 cerminannya, lalu berulang.
- Isi: `CoinPile` menjatuhkan sekitar 260 koin sekali (acak berbenih, JANGAN diubah), lalu dipotong: jumlah = koin pertama yang volumenya >= part, paling sedikit 3 kalau ada uang, 0 kalau kosong.
- Persen: belum penuh = min(99, round(part x 100)), penuh 100. `CoinPile.warm()` sudah dipanggil WalletFrame.
- Stiker 32z x 33z, tengah di y 132u. z: daftar = lebar toples / 100 x (.6k + .4); satu goal = 2,84 x (.4k + .6).
| Keadaan | Tampil |
|---|---|
| Kosong | tanpa koin; daftar kosong: tanpa stiker |
| Penuh atau lebih | koin sampai leher, stiker hitam 100% |
| Lewat deadline | tampilan toples sama; hanya teks di bawahnya |
| Hide saldo | kaca buram, tanpa koin, stiker ikon saja (percent null) |
Gerak Nabung dan Ambil, `JarMotion(partLama, ms)`, TOTAL `JAR_MS` 1050, mulai setelah lembar turun: tutup naik 22u miring -5 (0 sampai 24%), turun 60 sampai 100%; koin jatuh dari mulut 380 ms tunda 130 + urutan x 330 (.5, .04, .86, .62); Ambil: koin teratas naik keluar 360 ms tunda 160 + urutan. Nabung terlalu kecil untuk koin baru: koin teratas jatuh sekali lagi. Stiker lama memudar 260 ms tunda 740 (taruh dua JarSticker bertumpuk).

## LoanTicket (Utang)
`LoanTicket(coupons, paid, small, ink, text, tearFrom, tear, headerLabel, onHeader, couponsLabel, onCoupons) { kepala }`. `onHeader` dan `onCoupons` = dua tombol karcis besar (batas ketuk dan TalkBack sudah di dalam); karcis kecil = satu tombol dari luar. `rememberCouponsStacked(coupons, paid, small, text, lebarDp)` = tanggal jadi dua baris. Kepala diukur dulu, tinggi A = maks(72 daftar, 88 halaman; isi + 24 atau 30).
- Radius 18 daftar, 22 halaman. Tinggi kupon: daftar 18 + 18k (dua baris 14 + 33k), halaman 30 + 44k (74). Lubang jari-jari 2,1, jarak kira-kira 8,4 = lebar / kupon dibagi rata.
- Porsi: `paid` = kupon yang seluruh jumlahnya sudah tertutup (jumlah kumulatif <= total bayar + 1e-6). Tempatnya jadi alas abu. Kupon berikutnya dikurangi bayaran sebagian. Lebar sama rata; kalau tanggal atau jumlah tidak muat, kupon yang tersisa melebar ke tempat yang sudah sobek; masih tidak muat dan huruf > 1x: tanggal dua baris, hanya kupon berikutnya yang memuat jumlah.
- Lunas semua, atau `coupons` kosong (tanpa jatuh tempo, memuat): tanpa baris kupon, tepi bawah berlubang.
- Bayar: kupon `tearFrom` sampai `paid` sobek: 35% pertama turun 5 miring 2,5, lalu turun 46 miring 7 sambil hilang; 450 ms Kit.ease, tunda 420 + 70 per kupon. TOTAL 870 + 70 x (jumlah - 1).

## Aksesibilitas
Satu contentDescription per benda dari layarnya, tanpa angka saat Hide saldo: grafik = `describe`; amplop "Makan, sisa 220.000"; toples "Nabung ke Laptop, 7%, 600.000 dari 9.000.000"; karcis nama, sisa, terbayar, jatuh tempo; tanggal "Sabtu, 20 Des, Iuran RT, 50.000, telat". Target sentuh paling kecil 48.

## Beres kalau
1. Benda sama dengan gambar di kedua tema.
2. Layout Inspector: tidak ada recomposition selama animasi benda.
3. Budget 100, 3, 0%, minus; Goals 0, 1, 99, 120% benar.
4. Lebar 360 huruf 1,3x: kupon, tag Tren, dan nama bulan tidak bertabrakan.
