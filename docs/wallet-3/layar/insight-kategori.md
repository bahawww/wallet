# Insight, Kategori (S.analisis)
Gambar: insight-l, -d, -k (360, 1,3x), -bawah-l, -pilih-l, -banyak-l, -banyak-k, -lainnya-d, -filter-l, -filter-lembar-l/d, -hide-l, -tanpa-pemasukan-l, -kosong-l/d, -nihil-l, -masuk-l, -muat-l, -panjang-k, -besar-l (1,6x) | BARU: baru/insight-gagal-l/d, baru/insight-filter-nihil-l
2.0: `feature/piechart` CategoriesPage.kt, CategoryStrip.kt, ChartTone.kt, `feature/analysis/AnalysisPages.kt` DIGANTI | TETAP: CategoriesPageViewModel, PieChartAct, CategoryChart.toChart | MainScreen, tab ANALYSIS

## Kerangka Insight (feature/analysis)
- Halaman terpilih = `IvyWalletCtx.insightPage` (legacy, di samping `mainTab`). `AnalysisPages` = AnimatedContent dengan `KitMove.TabNext / TabPrevious .transform()`: halaman UTUH bergerak (bar, Segmented, isi), penanda Segmented langsung di tempat baru, gulir mulai 0.
- Slot `pages` tetap: tiap halaman menggambar Segmented sebagai isi pertamanya. ReportPage tidak diubah.
- Geser >= 56 dan >= 1,6 x tegak di AnalysisPages. Arahnya punya halaman: telan (`consume`) sejak lewat slop. Kategori ke kanan dan Laporan ke kiri: JANGAN ditelan, MainScreen yang membuka Beranda atau Lainnya. Grafik dan deret chip menelan gesernya sendiri.
- `AnalysisViewModel` BARU memegang filter dan export untuk Kategori dan Tren: chip, isi FilterSheet, `FileJob`. Kedua halaman menerimanya sebagai `InsightActions` (kit/filter): `CategoriesPage(pages, actions)`, `TrendsPage(pages, actions)` (parameternya sudah ditambah pemimpin). Lembar dan popup disusun `AnalysisTab`. PDF: `ReportPdfUseCase` dari feature/reports (filter-export.md Data), kerjakan paling akhir.
- Uji gambar di feature/piechart, juga -filter-lembar; slot `pages` diisi Segmented sendiri.

## Susunan
KitBar: kiri BarIcon `kit_filter` "Filter", BarTitle periode, kanan BarIcon `kit_export` "Export" (alur: filter-export.md bagian 3). Angka mini = angka besar yang sedang tampil. Dock dan +.
| Urut | Isi | Ukuran di 412 |
|---|---|---|
| 1 | Segmented Kategori, Tren, Laporan | y 104, tinggi 48 |
| 2 | BigNumber, label "Pengeluaran" | padding atas 26, bawah 28 |
| 3 | `FilterChips` (ukuran: laporan.md Susunan 4), hanya kalau ada filter | bawah 6. Kategori dulu, lalu akun |
| 4 | CoinStack: kolom sama lebar (maks 104), di tengah | tumpukan 64x179, jarak 10, KitTile 42: tinggi 231. 6 atau 7: w = lebar isi / n; lebar tumpukan min(64; .86w), tinggi ikut rasio 64:179; ubin min(42; .8w). n = 7: 45,7x127,8, tinggi 180 |
| 5 | KitRow tiap kategori pengeluaran, terbesar dulu | mulai 22 di bawah ubin |
| 6 | DayHeader "Pemasukan", lalu KitRow kategori pemasukan | hanya kalau ada pemasukan |

KitRow: KitTile, nama, keterangan = pembanding, nilai. Pengeluaran tanpa tanda, pemasukan "+". Tanpa panah, tanpa persen. Urutan sama besar: `SortedCategoriesAct(tipe)`. Tanpa kategori: "Tanpa kategori", `kit_cat_question`. Tumpukan Lainnya: ubin PlainTile `kit_more`; TIDAK ada baris Lainnya, semua anggotanya punya baris sendiri.

## Keadaan
| Keadaan | Yang berubah |
|---|---|
| Koin dipilih | Angka = kategori itu, label = namanya + panah kanan kecil (`onClick` BigNumber). Tumpukan lain alfa .35. Baris itu `selected` (latar tekan `sf` tetap) |
| Lainnya dipilih | Label "Lainnya", tanpa panah, angka = jumlah anggotanya, semua baris anggotanya berlatar |
| Belum pernah mencatat | 0, lima CoinDent + ubin ikon on2 (`KitTile(isQuiet = true)`), jarak 24, PlainTile `kit_plus` "Catat transaksi pertama". Tanpa Pemasukan. Ikon cekungan: 5 pertama dari `SortedCategoriesAct(EXPENSE)`; kurang dari 5 = cekungannya sebanyak itu, tidak ada = satu, `kit_cat_question` |
| Periode tanpa transaksi | 0, cekungan, lalu "Belum ada transaksi" 16sp w600 di tengah, atas dan bawah 34 |
| Kosong karena filter | sama, tulisannya "Nggak ketemu"; chip di atas jadi jalan keluarnya. BARU |
| Hanya pemasukan (gambar -masuk: rentang 23 Des saja, filter Gaji) | 0, tanpa koin dan cekungan, langsung bagian Pemasukan (DayHeader 30 di bawah angka atau chip) |
| Memuat > 250 ms, hanya kalau belum ada isi | Balok `sf` 5,2 x 0,72 em angka, r 0,18 em, 0,17 em dari atas kotaknya (260x36 r 9), tanpa Rp; label tetap teks. Cekungan berpadding atas 150, 5 baris Skeleton. Periode atau filter berganti: isi lama tetap sampai yang baru siap |
| Gagal | Garis on3 .52 x .075 em di tengah kotak angka, tanpa Rp, cekungan, "Kategori belum bisa dimuat", jarak 14, pill "Coba lagi" (`sel`, sisi 16). BARU |
| Hide saldo | Semua uang titik; "•••••• dari Nov". Tinggi koin tetap |
| Hide pemasukan (`HIDE_INCOME`) | Nilai pemasukan titik dan tanpa pembanding; pengeluaran biasa |

## Sentuhan
| Apa | Akibat |
|---|---|
| Tumpukan (seluruh kolom, termasuk ubin) | Pilih; ketuk lagi = batal. Tidak menggulir. Haptik tidak ada |
| Angka besar saat kategori dipilih | Halaman kategori itu |
| Baris kategori | Halaman kategori itu langsung, SharedFly `kt-<id>` dari ubin baris (Tanpa kategori `kt-none`). Membawa periode dan akun filter |
| Chip | Filter itu hilang, pilihan koin batal |
| Judul | PeriodSheet; geser > 32 = bulan sebelah, hanya mode bulan |
| Catat transaksi pertama | `EditTransactionScreen(null, EXPENSE)`, Rise |
| Coba lagi | muat ulang |
| Filter | FilterSheet, filter-export.md bagian 2 |

Pilihan koin batal saat periode atau filter berganti, tetap saat kembali dari halaman kategori. Pilihan ini dan "koin sudah jatuh" disimpan di ViewModel (hidup selama aplikasi).

## Hitungan
`T(A, C, dari, sampai)` = transaksi selesai (bukan jadwal), bukan transfer, tanggalnya di dalam, kategorinya di C (kosong = semua), akunnya di A (kosong = SEMUA akun, 08 butir 3). Kategori yang sudah dihapus = Tanpa kategori.
- Angka besar = jumlah pengeluaran T. Baris = jumlah per kategori, hanya > 0.
- Tumpukan: <= 7 kategori apa adanya; > 7: 6 terbesar + Lainnya = jumlah sisanya. Nilai koin dan banyak koin: `coinUnit(terbesar)`, `coinCount` (05a), terbesar termasuk Lainnya.
- **Pembanding**: hanya untuk mode bulan yang sudah mulai, dan ada transaksi apa pun (sebelum filter) di rentang pembandingnya. `a1` = awal periode bulan sebelumnya, `z1` = akhirnya.
  - bulan berjalan: a1 sampai min(z1, a1 + hari ke berapa sekarang - 1); bulan lampau: a1 sampai z1.
  - d = nilai - nilai kategori yang sama di rentang itu, akun dan filter sama. d > 0 "+324 rb", d < 0 "−214 rb" (`kitShort` dari |d|), d = 0 "Sama".
  - Baris PALING ATAS halaman saja diberi " dari Nov" ("Sama dengan Nov"). Nama = bulan 3 huruf, + tahun kalau tahunnya beda dari periode yang dilihat; awal bulan bukan 1: "bulan sebelumnya".
  - Kategori yang ada di rentang pembanding tapi periode ini 0 ikut tampil di bawah, nilai "0", "−35 rb", urut nilai pembandingnya. Hanya kalau kelompoknya (Pengeluaran, Pemasukan) punya baris > 0; kalau tidak, kelompok itu mengikuti tabel Keadaan.
- Kelompok Pemasukan dihitung sama.

## Gerak
| Apa | Gerak |
|---|---|
| Koin jatuh | sekali selama aplikasi hidup (05a) |
| Pilih koin | tumpukan lain ke .35 dan latar baris .3 s ease; angka alfa .2 ke 1 .26 s ease, tanpa geser |
| Ganti periode atau filter | semua di bawah Segmented melebur: lama .16 s, baru .3 s tunda .08; koin tidak jatuh lagi |

## Aksesibilitas
Grup koin: "Pengeluaran per kategori, satu koin 50 rb" (Hide saldo: "satu koin disembunyikan"). Kolom: tombol, selected, "Makan, 1.280.000". Angka besar: liveRegion Polite; tombol hanya saat kategori dipilih, label "Buka Transport". Chip: "Hapus filter Makan".

## Data
Ada: `CategoriesPageState.chart.rows/parts`, `income`, `selectedKey`, `hideIncome`, `hasTransactions`; `PieChartAct.Input.accountIdFilterList`: kosong di 2.0 = hanya akun dalam total, diubah jadi semua akun (08 butir 3). Halaman kategori: `TransactionsScreen(categoryId, unspecifiedCategory, transactionType, accountIdFilterList)`, daftar akunnya = akun filter, kosong tanpa filter (2.0 mengirim semua id).
PeriodSheet: `MonthlySpendingUseCase` (08 butir 10), tanpa filter Insight.
Jalur `PieChartStatisticScreen.transactions` dan `hasPeriod` biarkan, layar tidak memakainya.
Ubah di `toChart()`: tone hilang; batas jadi 7 dan 6 + Lainnya (2.0 memakai jumlah warna).
BELUM ADA, tanpa kolom database:
1. `InsightFilterStore` (08). Saring kategori sesudah `categorySums`, angka besar = jumlah baris.
2. Pembanding: panggil `PieChartAct` sekali lagi dengan `PeriodRules.comparison`, sejajar, di IO. Ada tidaknya transaksi di rentang itu: `TransactionRepository.findAllBetween`.
3. `Failed` di state: tangkap Exception (kecuali CancellationException) di `load()`, `Timber.e`; Coba lagi = `load()`.

## Beres kalau
1. Data uji: 4.260.000; koin 26, 19, 17, 12, 11 (satu 50 rb); "+324 rb dari Nov", "−214 rb", "−40 rb", "+96 rb", "+249 rb"; Gaji "+4 jt".
2. Filter Makan + Transport + GoPay: 435.000; koin 16, 6 (20 rb); "+267 rb dari Nov", "+49 rb".
3. Februari: 5.300.000, Belanja "+573 rb dari Jan". 7 hari terakhir: 1.057.400, tanpa pembanding. Awal bulan 25: 5.165.000, "+161 rb dari bulan sebelumnya".
4. Sembilan kategori (data uji + 20 Des BCA: Kos 1.200.000 `kit_cat_house`, Kopi 210.000 `kit_cat_kopi`, Pulsa 150.000 `kit_cat_device_mobile`, Sedekah 50.000 `kit_cat_hand_heart`): 6 + Lainnya; pilih Lainnya = 410.000 di insight-lainnya-d; jumlah tumpukan = angka besar.
5. Pilih koin mana pun: tidak ada benda yang berpindah tempat.
