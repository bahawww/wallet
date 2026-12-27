# Budget baru (S.anggaranbaru)
Gambar: budget-baru-l, -d, -k (Mingguan, sakelar nyala, amplop tidak muat), -kosong-l
2.0: BudgetModal.kt DIGANTI | BudgetCreator.createBudget, CreateBudgetData DIPAKAI | Screen BARU `NewBudgetScreen` (Rise, form), `NewBudgetViewModel` BARU
Hanya untuk membuat. Mengubah budget = satu-budget.md, tidak ada form Edit.

## Susunan
KitBar "Budget baru", kanan `kit_b_calc`. Tanpa dock dan +.
1. Segmented Bulanan / Mingguan, bawaan Bulanan.
2. BigNumber mode ketik (atas 26, bawah 26; jendela < 850: atas 14, bawah 12), label "Limit". Kosong = 0 on4 + kursor.
3. `NameRow` (04), maks 24: KitTile kategori (Semua atau beberapa: PlainTile `kit_budget`), placeholder = nama otomatis (satu-budget.md).
4. DetailRow "Kategori": Semua / Tagihan / 3 kategori.
5. SwitchRow tinggi 62, judul tebal (tanpa `isQuiet`): "Sisa ikut bulan depan" / "Sisa ikut minggu depan". Bawaan mati.
6. Keypad + Simpan menempel di bawah (04).
7. Amplop hiasan: Envelope 216 tengah, di belakang papan, tanpa tulisan. r = jarak tepi bawah baris sakelar ke tepi atas papan. Tampil hanya kalau r >= 88; tepi atas kotak Envelope (bukan ujung tutupnya) min(150, r + 4) di atas papan. seed 33. Isinya `left = limit = angka yang diketik`. Diam di tempat saat papan turun (tertinggal di atas tombol). Tidak bisa disentuh, `invisibleToUser`.

## Keadaan
|Keadaan|Yang berubah|
|---|---|
|Dibuka|Kategori bawaan = kategori pengeluaran pertama (urutan pengguna) yang belum punya budget; semua sudah punya: yang pertama; tidak ada kategori: Semua|
|Limit kosong, Simpan|MissingField: label jadi "Isi limit dulu"|
|Nama kosong|Sah: memakai nama otomatis|
|Isian berubah, kembali|DraftGuard "Buang budget ini?"|
|Hide saldo|Tidak berlaku: angka yang diketik terbuka|
|Limit 15 digit|Angka besar mengecil; amplop paling banyak 18 lembar|
|360, 1,3x|Amplop hilang karena r < 88, isi menggulir di bawah papan|
|Gagal simpan|Form tetap terbuka dengan isinya, KitToast galat "Belum kesimpan" + "Coba lagi" di atas papan|
Memuat, offline: tidak ada.

## Sentuhan
|Apa|Akibat|
|---|---|
|Segmen|Ganti periode; hanya teks sakelar yang berganti|
|Angka besar|Papan naik|
|Kategori|Lembar Kategori di satu-budget.md; ubin dan placeholder ikut|
|Simpan|Simpan, turun ke Budget; amplop barunya di ujung kelompoknya|
Dari Lainnya atau tablet tanpa daftar Budget di tumpukan: sesudah simpan mendarat di Budget.

## Gerak
Tiap digit: tumpukan uang bergeser dari jumlah lama, 520 ms ease, 14 ms per lembar, tanpa tunda. `calm`: langsung.

## Aksesibilitas
Kotak nama "Nama budget". Angka "Limit, 400.000".

## Data
SUDAH ADA: `CreateBudgetData(name, amount, categoryIdsSerialized, accountIdsSerialized = "", period, rollover)`. Semua = "" (dibaca sebagai tanpa kategori). `createBudget` diam saja kalau nama kosong atau limit 0: kirim nama otomatis. Disimpan lewat BudgetStore (budget.md).

## Beres kalau
1. Tagihan 400.000 tanpa nama: tersimpan bernama "Tagihan", orderId terakhir, bawaan 0.
2. Budget kategori lain sudah ada: bawaan melompat ke kategori yang belum punya.
3. 892 dp: amplop tampak 114 di atas papan; 780 dp 1,3x: tidak ada dan tidak ada yang terpotong.
4. Simpan dengan limit 0: tidak ada baris baru muncul, hanya label berganti.
