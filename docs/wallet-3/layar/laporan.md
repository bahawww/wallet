# Laporan (S.laporan)
Gambar: laporan-l, -d, -k (360 dp, 1,3x), -h160-l, -ujung-l, -jadwal-d, -filter-l, -bulan-l, -lagi-l, -depan-l, -kosong-l/d, -nihil-l, -hide-l, -muat-l/d; **BARU**: baru/laporan-catatan-l, baru/laporan-telat-l, baru/laporan-gagal-l/d. Benda: benda-struk. Tablet: 07.
2.0: `feature/reports/` ReportPage.kt, ActiveFilters.kt DIGANTI | ReportViewModel, ReportFilter, FilterPart, ReportTotal DIPAKAI TERUS | MainScreen tab ANALYSIS, AnalysisTab Laporan (bukan Screen sendiri).
Filter dan Export: layar/filter-export.md; gambarnya sudah lolos di 3a, jangan dipotret lagi. Perilaku lembarnya: bagian 1 di sana. Periode: 04b.
Data gambar yang tidak ada di KitFixture: -depan = tagihan bulanan `Bills` di tanggal yang sama + Pajak motor; -catatan dan -telat = angka di gambarnya, YouTube jatuh tempo 22 Des.

## Susunan
1. KitBar: BarIcon `kit_filter`, BarTitle nama periode, BarIcon `kit_export`. Angka mini = angka besar tanpa Rp. Tidak ada tombol kembali.
2. Segmented Kategori, Tren, Laporan: slot `ReportPage(pages)` 2.0 tetap, isinya dari feature/analysis. Sampai halaman Kategori dikerjakan aplikasi menampilkan pemilih 2.0; uji gambar mengirim Segmented 03 sendiri. Geser ke Tren atau Lainnya juga dipasang pekerja Kategori.
3. BigNumber: angka dan label dari tabel Hitungan. Selisih bertanda.
4. `FilterChips` (kit/filter), hanya kalau ada: naik 8 dari akhir BigNumber, deret 44, KitPill 36 dengan `kit_x` 16 on2, jarak 8. Menggulir dari tepi ke tepi (isi mulai 20); muat = di tengah, tidak muat = mulai kiri. Urut: tipe, kategori, akun, jumlah, ada kata, tanpa kata, ada tag, tanpa tag, transfer dihitung; di dalamnya urutan dipilih.
5. PrinterReceipt: tepat di bawah BigNumber, atau 22 di bawah deret chip. Lebar struk di 412 dp = 341,3; isi 305,3.
6. Slip Telat, lalu Berikutnya, menempel di bawah gigi struk. Yang kosong tidak ada.

### Isi struk
| Bagian | Isi |
|---|---|
| Baris | tanggal (angka saja, "24") hanya di baris pertama hari itu; nama; titik; jumlah. Tanpa nama = kategori; transfer tanpa nama = "Transfer" |
| Baris kecil, 13 on2 | kiri: catatan, lalu tag bertanda #, dipisah koma. Kanan: jumlah lain (tabel Hitungan). Tidak ada keduanya = tidak ada barisnya |
| Nama bulan | sebelum baris pertama bulan lain dari baris di atasnya: "November", tahun lain "Desember 2025". Baris paling atas tidak diberi |
| Jumlah hari | `ReceiptDayTotal` sesudah baris terakhir hari itu |
| Lihat lagi | KitPill `sel` di tengah, sisi 16, atas 8 bawah 4: sesudah 120 baris, tambah 120 |
| Total | `ReceiptTotals`: ada masuk dan keluar = Pemasukan, Pengeluaran, Selisih; selain itu hanya "Total". Selalu dari SEMUA baris, bukan yang tampil |

### Slip
`ReceiptFoldHead` "Telat" / "Berikutnya", jumlah, `kit_down` 18 on2. Terbuka: baris sama seperti struk (tanpa catatan), padding bawah 10, lalu
- Telat dengan 2 baris atau lebih: pill `sel` "Skip semua".
- Ada masuk dan keluar: garis putus lalu Pemasukan dan Pengeluaran (15 on2, atas 6 + 6), tanpa Selisih karena sudah di kepala.
- Nama bulan: aturan struk, ditambah baris pertama kalau bulannya bukan bulan berjalan dan periodenya lebih dari satu bulan.
Awalnya tertutup. Tidak ada transaksi sama sekali = terbuka dan slip keluar langsung dari celah (laporan-depan-l).

## Keadaan
| Keadaan | Yang berubah |
|---|---|
| Biasa | bulan berjalan tanpa filter |
| Belum pernah mencatat | 0 "Pengeluaran"; struk "Belum ada transaksi" (16 w600 tengah, padding 52/18/56); 36 di bawah struk KitRow PlainTile `kit_plus` "Catat transaksi pertama". Filter dan Export mati (on3) |
| Periode kosong, tanpa filter | 0 "Total"; struk "Belum ada transaksi", tanpa tombol. Filter tetap hidup |
| Filter tanpa hasil | 0 "Total"; "Nggak ketemu", jarak 14, pill `sel` "Hapus filter" (periode tetap) |
| Kosong tapi ada terjadwal | hanya slip, terbuka |
| Memuat pertama | balok 210x53 r 14 `sf` (4,2 x 1,06 huruf angka), label "Total"; printer dengan kertas 216 (padding struk biasa 20 dan 26): 5 baris 34, di tiap baris garis 8 r 4 `sf` (gelap `sel`) mulai 6 dari atas baris. Diam dan di gambar: hidden .12, jadi garis pertama ada di balik celah. Tampak sesudah 250 ms; Filter dan Export tampak biasa, ketukannya diabaikan |
| Memuat sesudah itu | struk lama tetap sampai yang baru siap |
| Galat | 0 "Total"; struk "Laporan belum bisa dimuat" (padding seperti struk kosong), jarak 14, pill `sel` "Coba lagi". Filter dan Export mati (on3) |
| Hide saldo | semua angka struk, slip, chip jumlah = 6 titik |
| Nama panjang, angka besar | nama membungkus (paling sempit 40), jumlah tidak; tanggal dan jumlah sejajar baris pertama |
| 360 dp, 1,3x | kolom tanggal 35; susunan sama |
| Huruf >= 1,5x | titik hilang; jumlah turun ke bawah nama rata kanan HANYA kalau tidak muat sebaris; kolom tanggal 8 + 16k; nama maks lebar - 8 - 16k |

## Sentuhan
| Apa | Akibat |
|---|---|
| Baris struk | detail transaksi, Push (tanpa ubin terbang). Pulang: gulir sama, isi segar tanpa animasi printer |
| Baris slip | BillSheet (04b). Tercatat: masuk ke struk dan angka besar |
| Kepala slip | buka atau tutup. Diingat selama tab hidup, tidak kembali sendiri saat filter berubah |
| Skip semua | `SkipAllPopup` (04b), hanya yang ada di slip ini |
| Chip | filter itu lepas, struk baru |
| Judul bilah | PeriodSheet; geser > 32 = bulan sebelah |
| Catat transaksi pertama | form Pengeluaran, Rise |
| Usap mendatar di isi | ke Tren atau Lainnya (pekerja Kategori); deret chip menahan usapannya sendiri |

## Hitungan
Transaksi = `happened` (sudah dibayar, sampai hari ini, bukan saldo awal), dalam periode, lolos filter. Semua dijumlah dalam mata uang utama. M = pemasukan, K = pengeluaran.
| Kondisi | Label | Angka |
|---|---|---|
| M > 0 dan K > 0 | Selisih | M - K, bertanda |
| hanya K / hanya M | Pengeluaran / Pemasukan | tanpa tanda |
| hanya transfer, "Hitung transfer" mati | Transfer | tiap transfer sekali, tanpa tanda |
| tidak ada | Total | 0 (belum pernah mencatat: label Pengeluaran) |
- "Hitung transfer": akun asal ikut filter = tambah ke K; akun tujuan ikut filter = tambah ke M. Tanpa filter akun keduanya ikut.
- Tanda di baris hanya kalau M dan K dua-duanya ada. Transfer tanpa tanda, kecuali dihitung dan hanya satu sisinya ikut filter: keluar "−", masuk "+".
- Mata uang lain: jumlah asli di baris ("−USD 1,05", kode sesudah tanda), nilai mata uang utama di baris kecil. Transfer beda mata uang: baris kecil = jumlah diterima ("USD 50,00").
- Jumlah hari = masuk - keluar hari itu, transfer tidak dihitung walau "Hitung transfer" nyala. Tampil hanya kalau >= 2 baris bukan transfer; bertanda hanya kalau baris bertanda. 0 tetap ditulis.
- Urut: tanggal turun, jam turun. Slip: tanggal NAIK (2.0 menurunkan Telat: ubah).
- Kepala slip: hanya keluar = tanpa tanda; hanya masuk = "+"; campur = selisih bertanda. Slip tidak pernah masuk angka besar.
- Telat = jatuh tempo sebelum hari ini dan belum dibayar. Hari ini = Berikutnya.

## Gerak
- Filter, chip, atau periode berubah: angka dan label diganti langsung; struk baru turun menutupi yang lama (05b "Filter berubah"); isi menggulir halus ke 0. Deret chip muncul atau hilang: printer bergeser 420 ms ease (`graphicsLayer`), tanpa meloncat.
- Catat atau Skip dari slip: struk diganti tanpa animasi printer.

## Aksesibilitas
- Baris satu simpul: "Selasa, 22 Des, Kopi Kenangan, minus 24.000 rupiah, bareng Raka, #Kuliah". Jumlah hari: "Total Selasa, 22 Des, minus 144.000 rupiah".
- Kepala slip: Role.Button, stateDescription terbuka/tertutup. Chip: "Hapus filter Makan". Memuat: "Membuat laporan".
- Struk baru: liveRegion Polite pada BigNumber saja.

## Data
Sudah ada (ujinya: `ReportViewModelTest` boleh diubah hanya di konstruktor dan baris `historyInputs`, yang jadi memeriksa `transactions`): `ReportScreenState.{total, income, expenses, transactions, upcomingTransactions, overdueTransactions, upcoming*, overdue*, filter, hasTransactions, loading}`; `history` (kepala hari 2.0) tidak dipakai lagi, kelompokkan `transactions` di ViewModel, jangan di composable. Event Pay/Skip/Expanded tetap, tetapi isi Pay dan Skip = `BillsUseCase` (08 butir 10): `UndoToken`-nya dikirim ke layar untuk toast "Batalin". `hasTransactions` = ada transaksi selain saldo awal.
Ditambah di state (tanpa kolom database):
- PeriodSheet: `MonthlySpendingUseCase` (08 butir 10).
- `failed: Boolean`: `applyFilter` 2.0 tidak menangkap galat; bungkus `runCatching`, teruskan CancellationException, Coba lagi = `start()`.
- Per baris: jumlah asli, mata uang, nilai mata uang utama (`amountInBaseCurrency` jadi satu hasil per transaksi, dipakai juga filter jumlah dan jumlah hari), tag (`TagRepository.findByAllTagsForAssociations()` sekali, lalu dicocokkan per id).
- `loading` hanya untuk muat pertama; penggantian filter memakai penanda lain.
- Periode milik Laporan sendiri: `ReportFilter.period`. Selama belum pernah diganti di Laporan, ikut `ivyContext.selectedPeriod`; aturan lepasnya di 04b. 2.0 selalu mulai dari bulan berjalan: ubah.

## Beres kalau
1. Data uji Desember: Selisih +5.740.000; 48 baris; 23 Des jumlah hari +9.913.600 (transfer 1.750.000 tidak ikut); Telat 50.000; Berikutnya +250.000.
2. Pengeluaran + Makan + GoPay + "kopi": 118.000, 5 baris, tanpa tanda, tanpa jumlah hari.
3. Tipe Transfer saja: 2.250.000 "Transfer"; dengan "Hitung transfer" tanpa filter akun: Selisih 0.
4. Semua periode: 120 baris, Total +12.450.000 sebelum dan sesudah Lihat lagi.
5. Catat bayar Iuran RT dari Telat: angka jadi +5.690.000, slip Telat hilang, Batalin mengembalikan.
6. Buka transaksi lalu kembali: gulir dan slip yang terbuka sama persis.
