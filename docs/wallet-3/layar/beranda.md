# Beranda (S.beranda, S.kosong)
Gambar: gambar/beranda-l, -d, -k (360 dp, 1,3x), -mini-l (tergulir), -hide-l, -telat-l/d, -telat3-l, -langganan-l, -tips-l, -biasanya-l, -gajian-l, -banyak-l/d, -panjang-k, -minus-k, -huruf160-l, -oktober-l, -januari-l, -hampa-l, -kosong-l/d/k, -kosong-isi-l, -kosong-nol-l, -pertama-isi-l, lembar-bayar-telat-d; **BARU** baru/beranda-muat-l/d
2.0: feature/home: HomeTab.kt, HomePanel.kt, HomeBar.kt, PanelScroll.kt DIGANTI | HomeViewModel, HomeState, HomeEvent, CustomerJourneyCardsProvider DIPAKAI | MainScreen tab HOME

## Susunan
1. KitBar: kiri mata `kit_eye` (disembunyikan: `kit_eye_off`), tengah BarTitle nama periode, kanan `kit_search`. Angka mini = angka besar tanpa Rp.
2. BigNumber: angka utama (tabel di bawah).
3. WalletObject (05a), tepat di bawah BigNumber. Kartu: `cd-<akun>`.
4. Satu baris ajakan ("baris pintu"), 22 di bawah dompet (layar < 850: 12).
5. TxRow per hari + DayHeader. Jarak judul hari pertama: 20 di bawah baris pintu, 26 kalau tidak ada baris (layar < 850: 8).

**Angka utama**
| Periode | Label | Angka | Ketuk |
|---|---|---|---|
| Sedang berjalan | Total saldo | total sekarang | Akun, panah kanan |
| Belum mulai | Saldo hari ini | total sekarang | Akun, panah kanan |
| Sudah lewat, satu bulan, awal bulan 1 | Saldo akhir Oktober | saldo di akhir hari terakhirnya | tidak |
| Sudah lewat, lainnya | Saldo 18 Des (tanggal akhir) | sama | tidak |
| Aplikasi baru, belum satu saldo pun diisi | Pengeluaran | pengeluaran periode | tidak |

**Kartu**: saldo saat ini; periode lewat: saldo di akhir periode itu. Urutan dan isi "Lainnya": `AccountOrder.wallet` (08 butir 4), ditentukan saldo SEKARANG, jadi kartu tidak bertukar saat ganti periode.

**Saku**: kiri selalu "Pengeluaran" (jumlah periode). Kanan, yang pertama cocok:
| Syarat | Label | Nilai |
|---|---|---|
| Periode diganti dan belum mulai | Harus dibayar | tagihan keluar yang belum dibayar di periode itu |
| Periode diganti, lainnya | Pemasukan | pemasukan periode |
| Ada budget | Sisa budget / Over budget | angka dari layar Budget, tanpa minus |
| Awal bulan bukan 1 | Gajian | "Besok" kalau 1, selain itu "12 hari lagi" |
| Ada pembanding | Biasanya | lihat Hitungan |
| Tidak ada | kosong | |
"Periode diganti" = bukan bulan berjalan, jadi "7 hari terakhir" juga: kanannya Pemasukan. "Berjalan" di tabel lain = periode apa pun yang memuat hari ini. Angka utama sudah "Pengeluaran": kiri kosong, kanan Pemasukan (beranda-kosong-l).

**Baris pintu**, yang pertama cocok:
| Syarat | Baris |
|---|---|
| Periode satu bulan yang sudah lewat, ada transaksi | DateTile "Okt" (15sp), "Ringkasan", "Selisih", nilai pemasukan-pengeluaran bertanda, panah. Ke layar bulan |
| Periode lain yang tidak memuat hari ini | tidak ada |
| Ada yang telat | Telat (di bawah) |
| Aplikasi baru, ada akun belum diisi saldonya | PlainTile dengan ikon akun itu, "Isi saldo Tunai", tanpa panah. Lebih dari satu: yang kartunya paling belakang |
| Aplikasi baru, "Pilih akun dan kategori" masih ditawarkan | PlainTile `kit_grid`, teks itu, x (bisa bersama baris di atasnya) |
| Belum ada langganan, sudah ada >= 1 transaksi, tip belum ditutup | DateTile hari ini, "Tambah langganan", x |
| Lainnya | DateTile tanggal tagihan terdekat, "Langganan", "YouTube, 26 Des", 59.000, panah. Tanpa tagihan: tanggal hari ini, hanya "Langganan" dan panah |
Di bawah "Langganan" saja: PlainTile `kit_widget` "Pasang widget" + x, kalau sudah ada >= 3 transaksi, tip belum ditutup, dan `isRequestPinAppWidgetSupported`. Tidak pernah bersama Telat atau "Tambah langganan".
Tombol x: BarIcon 48, ikon 18 on2, menonjol 13 ke kanan; isi baris berhenti 48 dari kanan.

**Telat**, satu tagihan: DateTile tanggalnya, "Telat", "Iuran RT, 20 Des", 50.000, akun. Lebih dari satu: DateTile yang paling lama, "Telat", "3 tagihan", jumlah (keluar tanpa tanda; bersih masuk pakai +), tanpa akun. Kanan `kit_down` 18 on4, jarak 8, sejajar tengah baris.
Terbuka: satu tagihan = pil saja, mulai x 56, atas 2, bawah 8, jarak 8. Banyak = per tagihan `BillRow` (04b, tinggi min 56) + pil, terakhir pil "Skip semua". Lebar <= 380: padding pil 11, jarak 6, boleh turun baris.

## Keadaan
| Keadaan | Yang berubah |
|---|---|
| Aplikasi baru | Slot "+ Akun" di dompet kalau akun < 4. Akun belum diisi: kartunya hanya nama |
| Belum ada transaksi sama sekali | Ganti daftar dengan paling banyak DUA baris, urut: "Catat transaksi pertama" (PlainTile plus), "Isi saldo ...", "Pilih akun dan kategori" + x |
| Tidak ada akun (kosong-nol-l) | Rp 0 "Total saldo", dompet hanya slot, "Catat transaksi pertama" |
| Periode tanpa transaksi | "Belum ada transaksi di Apr 2025" (bulan, awal 1), selain itu "Belum ada transaksi": Text biasa 16sp w500 on2 tengah, padding tegak 44 (bukan KitEmpty) |
| Bulan depan | Judul "Berikutnya" + tagihan bulan itu (`BillRow`, 04b). Tidak ada tagihan: teks di atas |
| Memuat (**BARU**) | Dompet dan kartu utuh tanpa angka, saku hanya "Pengeluaran", sisanya Skeleton. Balok label 15 di dalam kotak 19,5: tidak ada yang bergeser saat angkanya datang |
| Galat | Bayar, skip, hapus, simpan saldo gagal = toast galat "Belum kesimpan" + Coba lagi. Tidak ada layar galat (data di HP). Kurs tidak ada: akunnya hilang dari dompet dan total |
| Hide saldo | 02. Total, kartu, saku, baris, mini. "Besok" dan "12 hari lagi" tetap terbaca |
| Nama panjang | elipsis di kartu, angka utuh (beranda-panjang-k) |
| Besar / minus | BigNumber mengecil; akun minus = paling belakang (beranda-minus-k) |

## Sentuhan
| Apa | Akibat |
|---|---|
| Mata | Hide saldo nyala/mati, tersimpan |
| Judul | ketuk PeriodSheet; geser > 32 bulan sebelah |
| Cari | SearchScreen, Push |
| Angka utama | Akun, SharedFly `heroKey(label, angka, mata uang)` dan `cd-`. "Saldo hari ini" beda label dengan Akun: tidak terbang |
| Kartu / Lainnya | satu akun / Akun, SharedFly |
| Slot + Akun | Akun baru, Rise |
| Saku kiri | Tren lembar Pengeluaran, TabNext: `IvyWalletCtx.insightPage = InsightPage.Trends`, `trendSheet = 1`, lalu `selectMainTab(ANALYSIS)` |
| Saku kanan | Budget kalau isinya Sisa/Over budget; selain itu seluruh saku = satu tombol, tujuan sama dengan saku kiri |
| Ringkasan | `MonthSummaryScreen(bulan itu)`, Push |
| Catat transaksi pertama | `EditTransactionScreen(null, EXPENSE)`, Rise |
| Telat | buka/tutup di tempat; awalnya tertutup |
| Catat bayar / Catat masuk / Skip | langsung, toast + Batalin (04b) |
| Skip semua | `SkipAllPopup` (04b) |
| Baris tagihan di Telat banyak, dan di Berikutnya | BillSheet |
| Langganan / Tambah langganan | PlannedPaymentsScreen (SharedFly `cal`) / EditPlannedScreen(null) |
| Isi saldo | AmountSheet "Saldo Tunai", boleh minus dan 0, mata uang akun |
| Pilih akun dan kategori | `OnboardingScreen(IntroStart.Accounts)` |
| Pasang widget | dialog pasang widget Android (`pinWidget`, `AddTransactionWidgetCompact`) |
| x | tip ditutup selamanya. "Tambah langganan" berubah di tempat jadi baris "Langganan", tip widget baru muncul saat Beranda dimuat lagi; yang lain melipat |
| TxRow | EditTransactionScreen(id, tipe). Tahan = `txMenu` |

## Hitungan
- Total saldo: 08 butir 3.
- Pengeluaran, Pemasukan, saldo akhir hari (`balanceAt`): 08 butir 3.
- Biasanya = `usualSpending()` (08) di hari ke-n, n = hari yang sudah jalan. 0 atau null = saku kanan kosong.
- Telat = belum dibayar dan tanggalnya < hari ini, tanpa melihat periode.
- "Aplikasi baru" = belum ada transaksi biasa, ATAU masih ada akun "saldo belum diisi" (layar/akun.md, Data).

## Gerak
- Ganti periode: nama bulan dan isi di bawah dompet masuk dari 22 (berikutnya = dari kanan) + alfa, 320 ez; angka utama, saldo kartu, isi saku alfa 320. Dompet dan kartu diam. Kalau tergulir, gulir halus ke 0.
- Telat dibuka: isi alfa + y -10 ke 0, yang di bawahnya turun setinggi isi, 360 ez; tutup 280 ez. Panah 180 derajat 300 ez.
- Ke/dari Akun: 05a.

## Aksesibilitas
Mata: "Hide saldo", toggleable. Telat: tombol dengan expanded/collapsed. Pil: "Catat bayar Iuran RT". x: "Tutup Pasang widget". DateTile tidak dibaca. Urutan baca kartu: depan ke belakang tidak perlu, ikut layar dari atas.

## Data
Sudah ada: `parts`, `history`, `overdue` (+ `expanded`), `customerJourneyCard`, `hideBalance`, `SetPeriod`, `SelectNextMonth/PreviousMonth`, `PayOrGetPlanned`, `SkipPlanned`, `SkipAllPlanned`, `DismissCustomerJourneyCard`.
`HomeUi(state, onEvent, txMenu)` public: Setting memakainya di miniatur. Ditambah di HomeState (hitung saja, tanpa kolom baru):
- `accounts`: id, nama, warna, ikon, mata uang, saldo asli, saldo utama (null tanpa kurs), saldo akhir periode, sudah diisi atau belum.
- `spent`, `income`, `usual`, `dueInPeriod`, `budgetLeft` (`CurrentBudgets.totals().first?.left`; null tanpa budget), `nextBill` (`NextPlannedPayment()`), `upcoming` (periode depan).
- Tip langganan dan widget: `loadCard()` 2.0 tetap (satu, syarat dan kuncinya sama); widget diabaikan kalau baris Langganan tidak tampil. x = `dismissCard` lalu `customerJourneyCard = null`, tanpa muat ulang. "Pilih akun dan kategori" = `intro_pick_pending` true (intro.md, Data); x menulis false.
- Muat dua tahap: (1) akun, mata uang, hide, periode, "aplikasi baru", dan ada tidaknya kurs tiap akun: langsung digambar, kartu dari `AccountOrder.wallet(sorted, null)` = kartu yang terakhir tampil; (2) angka. Kartu hanya bertukar kalau saldonya memang sudah berubah urutan. Muat ulang karena data berubah: angka lama tetap sampai yang baru siap, tanpa Skeleton.
- PeriodSheet: `MonthlySpendingUseCase` (08 butir 10).
- Bayar, skip, hapus, Batalin, budget: fungsi 08 butir 10, bukan rumus di sini. `HiddenBalanceClick` 2.0 (intip 5 detik) dibuang: ketuk total selalu membuka Akun.

## Beres kalau
1. Snapshot = gambar untuk semua nama di atas.
2. Telat dibayar lewat pil: baris pintu jadi Langganan, Pengeluaran naik 50.000, Batalin mengembalikan persis.
3. Pengeluaran Desember di sini, Kategori, dan Tren sama: 4.260.000.
4. Oktober: 5.460.000, kartu 1.364.200 / 1.218.500 / 250.000 / 2.627.300, saku 5.100.000 dan 6.000.000.
5. Dompet tidak bergerak satu piksel saat ganti periode dan saat selesai memuat.
6. Tidak pernah lebih dari dua baris ajakan.
