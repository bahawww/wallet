# Budget (S.anggaran)
Gambar: budget-l, -d, -k; -semua-l/d, -minggu-l, -minggu-saja-l, -satu-l, -tiga-l, -over-d, -hide-l/d, -kosong-l/d, -muat-l, -hitungan-l/d, -urut-l; baru/budget-besar-k. Data tiap gambar: `KitFixtureStates.kt`
2.0: feature/budgets/BudgetScreen.kt, ProgressBar.kt, BudgetModal.kt DIGANTI | BudgetViewModel, `budgetGroups()`, `periodBudget()`, CurrentBudgetsAct, BudgetCreator, BudgetAlerts DIPAKAI TERUS, bacaannya lewat BudgetStore (Data) | BudgetScreen (dock, + = Budget baru)

## Susunan
KitBar "Budget", kanan `kit_sort` 48 (hanya kalau ada kelompok dengan 2 budget atau lebih selain "Semua pengeluaran"). Angka mini = angka besar.
1. BigNumber, label panah bawah, ketuk = lembar Hitungan.
|Isi|Label|
|---|---|
|sisa kelompok pertama >= 0|"Sisa"; ada bulanan DAN mingguan: "Sisa bulan ini"; semuanya mingguan: "Sisa minggu ini"|
|minus|"Over", angka `−73.000`|
2. Kisi amplop kelompok pertama (bulanan; kalau tidak ada, mingguan). 2 kolom, jarak 10 mendatar, 28 tegak. Urutan orderId, "Semua pengeluaran" selalu di depan.
3. Kalau dua-duanya ada: DayHeader atas 40 bawah 18, "Mingguan, 21 sampai 27 Des" (beda bulan: "28 Des sampai 3 Jan", tanpa tahun), kanan "Sisa 248.500" / "Over 20.000"; lalu kisi mingguan.

**Ukuran amplop** (c = jumlah di kelompok itu; lebar isi 372; berlaku sama untuk kisi Mingguan). Atas 0 dan jarak tegak 28, kecuali c = 4.
|Kelompok|Susunan|
|---|---|
|1|280, tengah. Kalau kelompok lain juga ada: 232|
|2|dua amplop 232, bertumpuk di tengah. Kalau kelompok lain juga ada: satu baris 2 kolom|
|3, 5, 7 ...|yang pertama 232 sendirian, sisanya 2 kolom|
|4|2 kolom, jarak tegak 40, atas 10|
|6, 8 ...|2 kolom|
|Ada "Semua pengeluaran" dan c > 1|yang pertama 280 sendirian, sisanya 2 kolom; satu sisa di ujung: tengah, lebar satu kolom|
2 kolom = (lebar isi - 10) / 2 = 181. Tinggi = lebar x 210/180.

**Muka amplop** (Envelope `face`, dasar rata bawah): baris atas nama + ikon, bawahnya sisa.
- Nama: min(14,5sp, 10,8% lebar amplop) w500, light 5F5F65 / dark A8A8AF, maks 2 baris, lalu elipsis, baris 1,25. Jarak nama ke sisa (k - 1) x 12. Ikon 21 rata bawah nama, on, jarak 8: ikon kategori; semua = `kit_budget`; beberapa = ikon pertama + "+2" 13sp w600 warna nama, jarak 4.
- Sisa: 25sb w600 ls -.045em baris 1,15; di amplop 232 = 28sb, 280 = 30sb. Batas 15% lebar amplop. Lalu mengecil sampai muat lebar muka (83%), tanpa batas bawah lain, tanpa elipsis.
- Hanya ada SATU budget di seluruh layar: tanpa sisa (sudah angka besar). Nama 19sb w600 on, ikon 24.
- `Envelope(limit)` = limit + sisa bawaan. `seed` (miringnya uang) ada di state tiap amplop: aplikasi `id.hashCode() and 63`, uji gambar memakai angka di `KitFixtureStates`.

## Keadaan
|Keadaan|Yang berubah|
|---|---|
|Kosong|Angka 0, label "Sisa" tanpa panah, tidak bisa diketuk. Satu amplop kosong 280, muka "Bikin budget pertama" 19sb + `kit_budget` 24; ketuk = Budget baru. Tanpa ikon urut|
|Memuat|Skeleton seukuran "000.000" (190 x 53) dan "Sisa", 4 amplop kosong tanpa tulisan (susunan 4). Tanpa ikon urut. Data datang: melebur, tanpa geser|
|Sisa tepat 0|Amplop kosong, "0". Bukan Over|
|Over|Slip "Over" di amplop, sisa minus. Tidak merah|
|Hide saldo|Semua uang 6 titik, juga semua nilai di Hitungan (baris akhirnya "Sisa"), slip mata dicoret, over tampil sebagai Sisa biasa, amplop semua sama|
|Nama panjang|Dua baris, ikon tetap di kanan bawah|
|Angka besar|Mengecil, amplop tetap|
|360, 1,3x|Susunan sama, amplop 155. Kepala Mingguan boleh 2 baris, kanannya tetap|
|Kategori sudah dihapus|Ikon `kit_budget`; tetap menghitung transaksi lamanya|
|Gagal simpan urutan|Susunan lama, KitToast galat "Belum kesimpan" + "Coba lagi"|

## Sentuhan
|Apa|Akibat|
|---|---|
|Amplop, ketuk|Satu budget, SharedFly `ag-<id>`|
|Amplop, tahan 300 lalu seret|Reorder di dalam kelompoknya. "Semua pengeluaran" tidak bisa dipindah atau dilewati. Tiap kisi = satu `item` dengan Layout sendiri. Selama diseret, tetangga sudah memakai letak DAN lebar tempat barunya (.26 s). Ditahan lalu dilepas di tempat: Naikin/Turunin|
|Angka besar|Lembar Hitungan|
|`kit_sort`|Lembar Urutkan|
|+|Budget baru (Rise)|

## Lembar milik layar ini
- **Hitungan** (dipakai juga Satu budget): `paperPad` r 22 padding 8/20, baris min 34 + 16k, 16sp, label on2, garis ln di antaranya; baris terakhir nilainya w600. Tanpa tombol.
  Limit; "Dari bulan lalu" / "Dari minggu lalu" (> 0); "Dibagi ke kategori" (hanya layar Budget, ada Semua dan > 0); Terpakai; Sisa atau Over (tanpa minus di sini).
- **Urutkan**: `SortSheet` (02), "Selesai". Isinya kelompok dengan 2 budget atau lebih, tanpa "Semua pengeluaran". Dua kelompok: judul "Bulanan" dan "Mingguan".

## Hitungan
- Periode SELALU yang sedang jalan, tidak ikut periode Beranda. Bulanan: ikut awal bulan di Setting (`BudgetCalendar`). Mingguan: hari pertama menurut locale (id = Senin).
- Terpakai = pengeluaran semua akun yang sudah terjadi (`Budget.counts`; `accountIdsSerialized` lama dihormati dan disimpan lagi apa adanya), dikonversi ke mata uang utama, tanpa transfer. Semua = tanpa kategori pun dihitung.
- sisa = (limit + bawaan) - terpakai. Kelompok: ada Semua, pakai Semua dengan limit terbesar; tidak ada, jumlah semua budget kelompok itu. Bulanan dan mingguan tidak pernah dijumlah.
- Dibagi ke kategori = jumlah (limit + bawaan) budget selain Semua.
- Sudah ada: `CurrentBudgets.totals()` (08 butir 10, sama dengan saku Beranda), `categoryBudgetsTotal`, `DisplayBudget.limit/carried/spentAmount`.

## Gerak
- Pertama dibuka (sekali per kunjungan): uang naik, `NoteMotion(enterIndex)`. Isi berubah sejak terakhir dilihat (catat pengeluaran, ubah limit): lembar bergeser dari jumlah lama, tunda 240 ms. Jumlah terakhir yang terlihat disimpan per id di BudgetStore (dipakai juga Satu budget).
- Terbang ke Satu budget: tulisan muka lama hilang 120 ms, yang baru muncul 240 ms tunda 120.

## Aksesibilitas
Amplop: "Makan, sisa 220.000" / "Hiburan, over 73.000" / Hide: "Makan". Ikon urut "Urutkan budget". Aksi khusus Naikin/Turunin di amplop.

## Data
- **BudgetStore** BARU, @Singleton di `feature/budgets`, dipakai tiga ViewModel layar budget. `current: StateFlow<CurrentBudgets?>` = `db.invalidationTracker.createFlow("budgets", "transactions", "accounts", "exchange_rates")`, tiap kabar `currentBudgetsAct()`, `stateIn(@AppCoroutineScope, WhileSubscribed(), null)`. Dibuka = dihitung ulang, nilai lama tampil dulu; null = Memuat. Isi `start()` 2.0 selain itu tetap.
- Simpan, hapus, Batalin, susun, dan Coba lagi = fungsi BudgetStore yang jalan di `@AppCoroutineScope`: tetap selesai walau halamannya sudah ditutup, layar berubah sendiri lewat `current`.
- SUDAH ADA di 2.0: `BudgetEntity.period` (WEEK/MONTH), `rolloverSince`, `rolloverBase`, `orderId`, `categoryIdsSerialized` (null atau kosong = Semua). Kolom baru: TIDAK ADA.
- ViewModel: OnReorder dikirim per kelompok; orderId = nomor di daftar gabungan (slot lama kelompok itu, isinya ditukar). Galat = KitToast, bukan `toaster.show`.
- `reorderModalVisible`, `budgetModalData`: hapus.
- Tumpukan uang selalu dalam rupiah: sisa dan limit lewat `exchange(ExchangeData(utama, utama, "IDR"))` 2.0, tanpa kurs x 1. Teksnya tetap mata uang utama.

## Beres kalau
1. Data uji: 490.000; Makan 220.000, Belanja 255.000, Transport 88.000, Hiburan −73.000 dengan slip Over.
2. Budget "Semua" 5.000.000 + Makan: angka besar hanya dari Semua (740.000).
3. 1, 2, 3, 4, 5 budget sesuai tabel ukuran.
4. Sisa 123.452.529.000 di 360 dp 1,3x tidak keluar dari amplop.
5. Seret Transport ke depan lalu buka ulang aplikasi: urutannya tetap.
