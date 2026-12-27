# Satu akun (S.<kunci akun>, screens/detail.js)
Gambar: gambar/satu-akun-l, -d, -k, -huruf160-l, -telat-l, -usd-l (asing, di luar total), -november-l, -januari-l, -hampa-l, -baru-l, -belum-l, -hide-l, -edit-saldo-l; **BARU** baru/satu-akun-muat-l
2.0: feature/transactions: TransactionsScreen.kt, TransactionsHeader.kt, TransactionsBar.kt untuk `accountId != null` DIGANTI | TransactionsViewModel, TransactionsState DIPAKAI | TransactionsScreen(accountId)
Tulis di `AccountPage.kt` (baru); TransactionsScreen.kt bercabang ke sana kalau `accountId != null`. Tampilan kategori 2.0 tetap sampai satu kategori jadi.

## Susunan
1. KitBar: Kembali; judul dua baris (satu tombol, tinggi 48): nama akun `bar`, bawahnya periode 13kb w500 on2 + `kit_down` 14, jarak 2, masing-masing satu baris elipsis; kanan `kit_b_edit`. Angka mini = saldo. Aplikasi baru: hanya nama, tanpa periode.
2. BigNumber, bukan tombol. Kode mata uang akun. Label, yang pertama cocok:
| Syarat | Label |
|---|---|
| Saldo belum diisi | "Pengeluaran", angkanya pengeluaran akun ini |
| Periode lewat | "Saldo akhir November" (satu bulan, awal bulan 1), lainnya "Saldo 18 Des" (tanggal akhir); angka saldo saat itu |
| Akun asing | "Rp 22.503.417" atau "Belum ada kurs"; di luar total ditambah ", di luar total" |
| Di luar total | "Di luar total" |
| Periode belum mulai | "Saldo hari ini" |
| Lainnya | "Saldo" |
3. AccountCard `Page`, `cd-<akun>`, stats "Masuk" dan "Keluar" periode itu. Akun asing: angka tanpa kode (150,00).
4. Dua KitButton alt sama lebar: "Transfer", "Edit saldo" (belum diisi: "Isi saldo"). Khas di sini: tinggi 50, jarak 10, atas 18.
5. ScheduleRows (akun ini). Bulan berjalan: Berikutnya dilipat; periode depan: DayHeader biasa (kanan jumlah total, aturan 04b), tidak bisa dilipat; periode lewat dan aplikasi baru: tidak ada. "7 hari terakhir" dan sejenisnya hanya memuat yang tanggalnya di dalam rentang.
6. TxRow halaman akun (03) + DayHeader, transfer ikut total hari.
Hanya + (tanpa dock): Pengeluaran dengan akun ini.

## Keadaan
| Keadaan | Yang berubah |
|---|---|
| Belum ada transaksi, periode berjalan atau aplikasi baru | "Catat transaksi pertama" (PlainTile plus), atas 18. Ketuk = Pengeluaran, akun ini. Hanya kalau akunnya memang belum punya transaksi sama sekali; kalau punya di bulan lain: teks di bawah |
| Periode lain kosong, tanpa jadwal | "Belum ada transaksi" 15sp w500 on2 tengah, atas 34 |
| Memuat (**BARU**) | Kartu dengan nama saja (stats belum tampil, muncul sekaligus), tombol tampil, sisanya Skeleton: angka 231x53, label 39x15; judul 91x25 (r 8, tempat 44) dengan 31x18 di kanan; judul 71x25 + baris 58/22% dan 46/28%; lalu judul 126x25 dan 114x25, masing-masing + baris 46/28%. Saldo dari layar sebelumnya (`openingState`) langsung tampil dengan labelnya, hanya untuk periode berjalan. Aplikasi baru atau saldo belum diisi: sama, tanpa judul Berikutnya |
| Akun sudah tidak ada | kembali (DeletedException, tetap) |
| Hide saldo | angka, padanan, stats, baris; lembar Edit saldo ikut 02 |
| 360 dp 1,3x | jarak stats 18; stats tidak pernah turun baris: angkanya maks 6% lebar |
| Galat | toast galat + Coba lagi |

## Sentuhan
| Apa | Akibat |
|---|---|
| Judul | PeriodSheet; periode bersama Beranda dan Insight |
| Geser kartu mendatar > 44 dan > 1,6 x tegak | bulan sebelah (kiri = berikutnya), hanya periode bulan |
| Masuk / Keluar (Compose sendiri memperluas sentuhnya jadi 48) | PieChartStatisticScreen akun ini, jenis itu |
| Transfer | form Transfer, Rise, Dari = akun ini, Ke = akun pertama yang lain. Hanya satu akun: Ke dibiarkan kosong |
| Edit saldo | AmountSheet "Saldo sekarang" berisi saldo sekarang, minus dan 0 boleh, mata uang akun; toast "Saldo di-update" |
| Isi saldo | AmountSheet sama, kosong; jadi saldo awal (layar/akun.md Data 2) |
| Pensil | Edit akun, Rise |
| TxRow; tahan; tagihan | detail; `txMenu`; 04b |

## Hitungan
- Masuk, Keluar: `calcAccIncomeExpenseAct`, transfer ikut kalau `TRANSFERS_AS_INCOME_EXPENSE` (bawaan ya). Dimatikan: label kanan jadi "Pengeluaran" dan total hari tanpa transfer.
- Edit saldo v: selisih = v - saldo. 0 = tidak ada yang dicatat, tanpa toast. Selain itu transaksi "Penyesuaian saldo", sekarang, tanpa kategori, masuk atau keluar (`adjustBalance`, 08 butir 2). Transaksi biasa: tampil di daftar dan dihitung. Selalu mengubah saldo SEKARANG walau periode yang tampil sudah lewat.

## Gerak
Masuk/kembali: 05a (kartu lain turun/naik 440). Ganti bulan lewat geser kartu: stats dan semua di bawah tombol masuk dari 14 + alfa, 300 ez. Kartu dan tombol diam.

## Aksesibilitas
Judul: "BCA, Desember, ganti periode". Stats: "Masuk 10.000.000, buka Insight". Edit saldo: "Edit saldo BCA, Rp 8.465.500". Kartu customActions: "Bulan berikutnya", "Bulan sebelumnya" (k3_input_date_*). TxRow transfer dibaca dengan tandanya.

## Data
PeriodSheet: `MonthlySpendingUseCase`.
Sudah ada: `balance`, `balanceBaseCurrency`, `income`, `expenses`, `history`, `upcoming`, `overdue`, `isNewAccount`, `EditAccount`, `SetPeriod`, `NextMonth/PreviousMonth`.
Diubah:
1. State `periodBalance` = `balanceAt()` di akhir periode; `balance` tetap saldo sekarang (Edit saldo memakainya).
2. State `isBalanceMissing` (id ada di `accounts_without_balance`) dan `isNewApp` (belum ada transaksi biasa, atau daftar itu tidak kosong).
3. `PayOrGet`, `Skip*` diganti `BillsUseCase.pay / skip` dan `UndoUseCase` (`b 08 10.`). Baris = `Transaction.toBill` (API.md).
4. ViewModel mendengar `DataObserver.writeEvents` seperti HomeViewModel: `TransactionsChange` = `refresh` di tempat, tanpa Skeleton. Sesudah Edit saldo dan Isi saldo ia mengirimnya sendiri: repository tidak.
Judul "Penyesuaian saldo" sudah dikirim `AccountCreator` (akun-edit.md).

## Beres kalau
1. BCA Desember: 8.465.500, Masuk 10.000.000, Keluar 5.398.500, Kemarin +8.250.000. November: 3.864.000, 6.000.000, 4.763.300.
2. Edit saldo ke 8.000.000: satu baris "Penyesuaian saldo" −465.500; Beranda ikut.
3. Dari Akun ke sini dan balik: kartu terbang, + tidak berkedip, gulir kembali persis.
4. Ganti periode di sini lalu ke Beranda: periodenya sama.
5. Akun USD: baris "−USD 2,99", label "Rp ..., di luar total".
