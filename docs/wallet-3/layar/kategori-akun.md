# Kategori satu akun (S.katakun)
Gambar: katakun-l, -d, -k (360, 1,3x), -masuk-l, -pilih-l, -nihil-l
2.0: `feature/piechart/PieChartStatisticScreen.kt` DIGANTI | TETAP: CategoriesPageViewModel lewat `categoriesViewModel(key, screen)` 2.0: kuncinya beda dari Insight, `open` mengosongkannya tiap kunjungan | `PieChartStatisticScreen(type, accountList = [akun], filterExcluded = false, treatTransfersAsIncomeExpense)`
Dibuka dari Keluar atau Masuk di kartu halaman akun, Push.

Isi, keadaan, sentuhan, pembanding, gerak = insight-kategori.md, dengan beda ini saja. Pakai composable isi yang sama.

## Beda
| Bagian | Di sini |
|---|---|
| Kerangka | Kembali, BarTitle periode, sisi kanan kosong. Tanpa dock, + tetap. Tanpa Segmented, filter, chip, Export |
| BigNumber | mulai di 104, padding atas 14 |
| Label | EXPENSE "Keluar dari BCA", INCOME "Masuk ke GoPay". Kalau periode itu tidak ada transfer di arah ini: "Pengeluaran BCA", "Pemasukan BCA" |
| Isi | hanya satu arah: tumpukan dan baris arah itu. Tidak ada bagian Pemasukan |
| Tanda | nilai baris tanpa "+" di kedua arah |
| Transfer | ikut sebagai kategori "Transfer" (`k3_common_transfer`), ubin `TileUi.Icon(kit_cat_transfer)`, bukan nama dan ikon `accountTransfersCategory` 2.0: EXPENSE = keluar dari akun ini, INCOME = masuk ke akun ini. Ada koin, baris, dan pembandingnya. Tidak ikut kalau setting transfer (`TRANSFERS_AS_INCOME_EXPENSE`) mati |
| Akun di luar total | tetap dihitung |
| Akun mata uang asing | dalam mata uang utama; transfer masuk memakai jumlah yang diterima x kurs |
| + | Pengeluaran, akun ini sudah terisi (INCOME: Pemasukan) |

## Keadaan khas
| Keadaan | Yang berubah |
|---|---|
| Periode tanpa transaksi | 0, "Pengeluaran Dana darurat", cekungan, "Belum ada transaksi" |
| Belum pernah mencatat | cekungan + "Catat transaksi pertama"; label "Keluar dari ..." / "Masuk ke ..." |
| Memuat, gagal | insight-kategori, tanpa Segmented: angka dan isi naik 60; gagal: "Kategori belum bisa dimuat" |
| Hide pemasukan, INCOME | angka besar, angka mini di bar, dan nilai baris titik; pembanding hilang |
| Nama akun panjang | label 1 baris, elipsis di ujung nama |

## Sentuhan
| Apa | Akibat |
|---|---|
| Baris, atau angka besar saat koin dipilih | Halaman kategori, hanya akun ini, periode sama. Transfer: halaman yang sama berjudul angka "Transfer", isinya transfer akun ini, SharedFly `kt-transfer` |
| Koin | pilih, ketuk lagi batal |
| Judul | PeriodSheet; periode bersama dengan halaman akun dan Insight |
| Catat transaksi pertama | sama dengan + (akun terisi), Rise |
| Kembali | halaman akun, Pop |

Tidak ada lembar sendiri. Pilihan koin di sini terpisah dari Insight.

## Aksesibilitas
Grup koin: "Keluar dari BCA per kategori, satu koin 100 rb".

## Data
PeriodSheet: `MonthlySpendingUseCase` (08 butir 10), semua akun.
Semua ada: `PieChartAct` dengan `treatTransferAsIncExp` dan `accountTransfersCategory`. Buka Transfer: `TransactionsScreen(categoryId = null, unspecifiedCategory = true, transactionType = arahnya, accountIdFilterList = [akun], transactions = transfer akun itu di arah dan periode ini)`. Barisnya 0 di periode ini: kirim transfer rentang pembandingnya, sebab daftar kosong dibaca sebagai Tanpa kategori. `associatedTransactions` 2.0 kosong di layar ini: isi juga saat `existingTransactions` kosong. Nama akun: `ivyContext.accountMap` atau AccountsAct.

## Beres kalau
1. BCA keluar, Desember: 5.398.500; Transfer 2.250.000 "+1,3 jt dari Nov", Tagihan 850.000, Makan 778.000, Belanja 730.500, Hiburan 498.000, Transport 292.000.
2. GoPay masuk: 500.000, satu tumpukan di tengah. Setting transfer mati: 0 dan "Pemasukan GoPay".
3. Angka besar = Keluar atau Masuk di halaman akun untuk periode yang sama.
4. Buka Transfer: jumlah daftarnya 2.250.000.
