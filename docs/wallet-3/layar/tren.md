# Insight, Tren (S.tren)
Gambar: tren-l, -d, -k, -baca-l, -lalu-l, -minggu-l, -7hari-l, -depan-l, -bawah-l | tren-pakai-l, -pakai-baca-d, -pakai-k, -pakai-tanpa-l, -gajian-l | tren-saldo-l, -saldo-baca-l, -saldo-semua-d, -saldo-minus-l | tren-selisih-l, -d, -k, -baca-l, -tanpa-pemasukan-l | tren-hide-l, -kosong-l/d, -muat-l, -gagal-l/d
2.0: `feature/trends` TrendsPage.kt, SpendingSection.kt, MonthCards.kt, ChartLines.kt, ChartAxis.kt DIGANTI | TETAP: TrendsViewModel, TrendsCalculator (ditambah) | MainScreen, tab ANALYSIS

## Susunan
`TrendsPage(pages, actions: InsightActions)`. KitBar: kiri `kit_filter` "Filter" (`onFilter`), judul periode, kanan `kit_export` "Export" (`onExport`), angka mini = angka yang tampil. Lalu `pages()` di y 104 (isinya Segmented milik feature/analysis; di uji gambar susun sendiri), BigNumber `UnderSegment`, `FilterChips` kalau ada (bawah 6). Lembar Filter, Export, dan popupnya dikerjakan pekerja Kategori.
1. SpiralPaper 262 (y 284,5 di 412), satu DailyBars per lembar.
2. Jarak 30. Empat KitRow 62, tanpa panah: ubin PlainTile, nama, nilai. Terpilih: ubin pri/onpri, baris TANPA latar.
3. Jarak 22. Baris 62 tanpa ubin, tidak bisa diketuk: "Rata-rata pengeluaran", "5 bulan terakhir", nilai.

| Lembar | Baris | Angka besar dan label |
|---|---|---|
| 0 Per hari | "Per hari" | rata-rata per hari, "Rata-rata per hari" |
| 1 Pengeluaran | "Pengeluaran" | jumlah periode, "Pengeluaran" |
| 2 Total saldo | "Total saldo"; bulan lampau "Saldo akhir September" | saldo, label sama |
| 3 Selisih | "Selisih" | pemasukan - pengeluaran, bertanda, "Selisih Desember" |

Bawaan: Per hari, rentang 6 bulan. Lembar dan rentang di TrendsViewModel (hidup selama aplikasi), tetap saat periode atau filter berganti. Saat tampil: `IvyWalletCtx.trendSheet` terisi (dari saku Beranda) = lembar itu langsung, lalu dikosongkan. Nilai di baris tidak ikut berubah saat grafik dibaca.
Ikon ubin (`PlainTile`, tint biasa): `kit_trend_day`, `_spending`, `_balance`, `_difference`; Hide pemasukan `kit_trend_expense`.

## Isi `TrendSheet` (rupa: 05b)
| | Per hari | Pengeluaran | Total saldo | Selisih |
|---|---|---|---|---|
| Satu titik | hari atau `q` hari | hari atau `q` hari | bulan | bulan |
| `lines` | rata-rata per hari tiap titik, batang | kumulatif | saldo akhir bulan | pengeluaran, lalu pemasukan |
| Lain | `average` = rata-rata periode | `usual` = Biasanya, `tagUsual` | garis nol kalau ada yang minus | `tags` ikut jari, letaknya tetap |
| `peakText` | ya | hanya tanpa Biasanya | ya | tidak |
| `rest` | titik terakhir yang sudah jalan | sama | bulan terpilih | bulan terpilih |
| Tombol rentang: sisi 11, lebar min 58k + 22, `sel` | - | - | ya | ya |

**Sumbu.** Nama bulan: pola `LLL` / `LLLL`, locale aplikasi. Per hari dan Pengeluaran: hari pertama dan terakhir periode; mode bulan angkanya saja ("1", "31"), lainnya "18 Des"; periode > 200 hari "Okt 2025". Titik terbaca memakai tanggal PERTAMA titik itu.
Bulan: <= 12 titik nama 3 huruf; 6 titik tampil semua kalau jarak titik > 36k, selain itu tiap dua dihitung dari kanan. 13 sampai 24: Januari, April, Juli, Oktober dan titik pertama (kecuali Desember); titik pertama dan Januari ditulis tahunnya. > 24: Januari saja, sebagai tahun.

**Teks saat dibaca** (angka dan label)
| Lembar | Label |
|---|---|
| Per hari | "Sabtu, 5 Des", "Hari ini", "Kemarin"; q > 1: "16 – 22 Des, per hari" (rentang: 04b "Nama di bilah") |
| Pengeluaran | dengan Biasanya "15 Des, biasanya 2.968.933" (huruf > 1,35x: "Biasanya 2,97 jt"); tanpa: "Sampai 15 Des". Tanggal = hari TERAKHIR titik itu |
| Total saldo | "Saldo akhir September"; bulan berjalan "Total saldo" |
| Selisih | "Selisih September" |

Awal bulan bukan 1: saldo "Saldo akhir 24 Sep", selisih "Selisih 25 Agu – 24 Sep". Tahun lain: "Saldo akhir November 2025".

## Keadaan
| Keadaan | Yang berubah |
|---|---|
| Bulan lampau | batang sampai akhir bulan; `rest` = hari terakhir; saldo dan selisih = bulan itu |
| 7 hari, rentang, Semua, n bulan | tanpa Biasanya; saldo dan selisih = bulan berjalan |
| Periode belum mulai | 0; kertas dan sumbu saja, tidak bisa dibaca; di lembar Pengeluaran garis dan nama Biasanya tetap ada (Jan 2027: dari Okt dan Nov, U(31) = 4.925.000); saldo dan selisih = bulan berjalan |
| Tidak ada pengeluaran di periode | tanpa batang, tanpa garis rata-rata, tanpa angka puncak |
| Belum pernah mencatat (selain saldo awal) | "Rata-rata per hari" 0, kertas kosong tanpa sumbu, jarak 36, "Catat transaksi pertama". Tanpa empat baris |
| Semua akun yang dihitung ada di `accounts_without_balance` | baris dan lembar Total saldo tidak ada (nomor lembar lain tetap; sedang terpilih: ke lembar 0) |
| Hide pemasukan | baris "Per bulan", angka "Pengeluaran Desember", satu garis pengeluaran hitam dengan namanya; tanpa pemasukan dan selisih |
| Hide saldo | semua uang titik, juga puncak dan tag: kirim "••••••" sebagai `peakText` dan nilai `tags`, `hideAmounts` tetap false; bentuk grafik tetap |
| Saldo atau selisih minus | "−" di angka; saldo: garis nol `on4` 1 dp |
| Filter akun | saldo = akun itu saja, transfernya ikut. Filter kategori tidak mengubah saldo |
| Memuat > 250 ms | `BigNumber(null)`, label lembar itu, kertas tanpa grafik, 4 baris Skeleton |
| Gagal | garis on3 di tempat angka; 7 di bawah tengah kertas "Tren belum bisa dimuat" 16sp w600, jarak 16, pill "Coba lagi" (sel). `OutOfMemoryError` (gambar -gagal): baris sebab 14sp on2 "Memori HP penuh, tutup aplikasi lain dulu", jarak 4. Tanpa baris daftar |
| Belum ada bulan lewat | baris rata-rata hilang |

## Sentuhan
| Apa | Akibat |
|---|---|
| Baris | lembar itu naik ke atas; kalau tergulir > 60 gulir halus ke 0. Baris yang sudah terpilih: tidak apa-apa |
| Grafik, ketuk atau geser | ChartScrub. Nilai tetap sampai disentuh di luar grafik |
| Tombol rentang | 6 bulan, 12 bulan, Semua, 6 bulan. Berlaku di dua lembar bulan dan baris rata-rata |
| Geser mendatar di luar grafik | bagian Insight lain |
| Judul | PeriodSheet; geser > 32 = bulan sebelah, hanya mode bulan |
| Chip | `onRemoveChip` |
| Catat transaksi pertama | `EditTransactionScreen(null, EXPENSE)`, Rise |
| Coba lagi | `Retry` |

## Hitungan
`T` = `entries()` yang lolos `InsightFilter.accepts` (08 butir 3). s = awal bulan, periode = 04b. `N` = panjang periode, `now` = hari yang sudah jalan (0 kalau belum mulai), `a` = hari pertama. Bilangan bulat dari hari kalender, bukan jam.
1. **Rata-rata per hari** = pengeluaran a sampai hari ini / now. 0 kalau now = 0. Dibulatkan ke 0 desimal untuk IDR.
2. **Titik Per hari**: q = 1 kalau N <= 62; 7 kalau N <= 434; selebihnya ceil(N/434) x 7. Titik i = hari a+iq sampai a+iq+q-1. Banyak titik ceil(N/q), yang terisi ceil(now/q). Tinggi = jumlah titik / min(q, now - iq).
3. **Titik Pengeluaran**: q = max(1, ceil(N/92)), kumulatif, terisi ceil(now/q). Titik terakhir = jumlah periode.
4. **Biasanya**, hanya mode bulan. Ambil paling banyak 3 periode bulan TEPAT sebelum periode yang dilihat; buang yang belum selesai dan yang tidak punya satu transaksi pun (dihitung sebelum filter). m = banyaknya yang tersisa; m = 0: tidak ada Biasanya.
   `U(d) = (1/m) x jumlah K_j(min(d, panjang_j))`, d = 1..N. K_j(d) = pengeluaran T bulan j dari hari pertamanya sampai hari ke-d.
   Jadi: rata-rata kumulatif asli, tanpa dihaluskan, tanpa dibulatkan ke puluhan ribu. Bulan pendek menahan jumlah penuhnya. Bulan tersisa dengan pengeluaran 0 tetap ikut dibagi. Tag "Biasanya 5,18 jt" = U(N) penuh, juga saat dibaca.
   Fungsinya `usualSpending()` (08), dipakai juga Beranda.
5. **Bulan**: dari bulan transaksi pertama sampai bulan berjalan. Bulan sebelum itu di jendela 6 atau 12: tempatnya ada, garisnya tidak (`first`). Semua = max(6, banyak bulan berdata), paling jauh 120. Bulan yang dipilih di luar itu: jendela berakhir di bulan berjalan.
   Jendela r bulan berakhir di bulan berjalan; kalau bulan yang dipilih lebih tua dari itu, berakhir di bulan yang dipilih.
6. **Saldo akhir bulan** = saldo sekarang dikurangi semua mutasi sesudah akhir bulan itu, akun dalam total (atau akun filter). Transfer dihitung per sisi.
7. **Rata-rata pengeluaran** = pengeluaran bulan di jendela itu, sampai bulan yang dipilih, tanpa bulan berjalan, dibagi banyak bulannya; keterangan memakai banyak itu.
8. Transaksi bertanggal sesudah hari ini (data lama) tidak masuk lembar 0 dan 1.

## Gerak
Ganti lembar: 05b. Gambar pertama (05b): sekali selama aplikasi hidup, hanya lembar yang di atas. Angka saat ganti lembar: alfa .2 ke 1 .26 s ease; saat dibaca langsung. Ganti rentang: isi dua lembar bulan alfa 0 ke 1 .28 s ease-out, kertas diam. Ubin terpilih .24 s. Ganti periode: halaman melebur, garis tidak digambar ulang.

## Aksesibilitas
Kertas: satu simpul, `describe`: "Pengeluaran per hari, rata-rata 177.500, paling besar Sabtu, 12 Des, 503.000"; "Pengeluaran 4.260.000, biasanya 4.046.100" (U di titik terakhir yang terisi); bulanan: label dan angka, lalu tiap bulan. Hide saldo: nama lembar saja. Geser TalkBack = pindah titik. Baris: Role.Tab, selected. Tombol: "Ganti rentang bulan, sekarang 6 bulan". Lembar yang tidak di atas: `clearAndSetSemantics {}`.

## Data
PeriodSheet: `MonthlySpendingUseCase` (08 butir 10).
Ada: `TrendsCalculator.history` (income, expense, balance), `averageExpense`, `TrendsState`, `Retry`. Baca sekali `transactionRepository.findAllWithOpening()` (08: saldo awal hanya masuk saldo), hitung semua lembar di Default.
BELUM ADA, tanpa kolom database: `InsightFilterStore` (08) di calculator (akun mengganti `includeInBalance`); q batang terpisah dari `MaxPoints` 92; kumulatif; `usual: List<Double>?`; jendela bulan yang mengikuti periode. Tangkap juga OutOfMemoryError.

## Beres kalau (data uji)
1. Desember: 177.500, puncak 503 rb; baris 4.260.000, 12.450.000, +5.740.000; rata-rata 5.160.000 dari 5 bulan.
2. U(10) = 1.914.433, U(15) = 2.968.933, tag 5,18 jt. September: U(10) = 1.976.733, tag 5,09 jt. Maret (Februari 28 hari): tag 5,26 jt. Filter BCA: U(10) = 1.542.100, 3,77 jt.
3. Awal bulan 25: 172.167, U(10) = 1.639.367, tag 5,1 jt, selisih +4.835.000.
4. 6 bulan: 26 batang, rata-rata 169.831, puncak 263 rb. Semua: 171.222, puncak 220 rb, 77.050.000.
5. Lembar Pengeluaran, Oktober 2025: tanpa Biasanya, puncak 5,4 jt. November 2025: Biasanya dari satu bulan, 5,31 jt.
