# Utang baru (S.pinjamanbaru) dan Catat (S.pinjamancatat)
Gambar: utang-baru-l, -d, -k, -turun-l, -cicilan-l | catat-utang-l, -d, -k, -lagi-l, -kurs-l, -lebih-l, -edit-l, -balikin-l, -pinjaman-l/k, -pindah-l (popup)
2.0: L/.../modal/LoanModal.kt, LoanRecordModal.kt (diganti) | CreateLoanData, CreateLoanRecordData tetap | BARU: `EditLoanScreen(type)`, `EditLoanRecordScreen(loanId, recordId, initial)`, masing-masing ViewModel sendiri (`loandetails/` tidak disentuh), `rises = true`, polos
Keduanya form: KitBar + `kit_b_calc`, Segmented, BigNumber sebagai isian, baris min 54 (teks w500 on2), Keypad di halaman + "Simpan", DraftGuard.
Padding BigNumber: atas 26, bawah 26; jendela < 850: 14/12. Tanpa Segmented (Balikin, Edit pinjaman): 14/26 di semua tinggi.

## Utang baru, susunan
Judul "Utang baru".
1. Segmented Aku pinjemin / Aku ngutang. Awal = `screen.type`.
2. Angka, label "Jumlah", mata uang akun terpilih.
3. `NameRow` (04), maks 24, placeholder "Nama orang"; ubin kosong: PlainTile `kit_user`, terisi: KitTile huruf pertama, langsung ikut ketikan.
4. DetailRow Cicilan ("Sekali bayar", "3 kali"), Jatuh tempo ("Minggu, 24 Jan"), Akun.
5. SwitchRow "Saldo ikut berubah", awal nyala.
6. DetailRow Tanggal pinjam ("Hari ini, 17.20"), Catatan ("Tambah").

## Catat, susunan
|Dibuka dari|Judul|Segmen|Angka awal|
|---|---|---|---|
|sisa > 0|nama orang|Bayar, Pinjam lagi (awal Bayar)|sisa kupon berikutnya; tanpa kupon = seluruh sisa|
|Lunas|nama orang|sama, awal Pinjam lagi|kosong|
|Lebih bayar|nama orang|tidak ada (Balikin)|kelebihannya|
|Catatan lama Bayar / Pinjam lagi|Edit catatan + `kit_b_trash`|sama, menurut jenisnya|jumlahnya|
|Catatan lama Balikin|Edit catatan + `kit_b_trash`|tidak ada|jumlahnya|
|Pinjaman awal (`initial = true`)|Edit pinjaman|tidak ada|loan.amount|
Angka awal terisi: digit pertama MENGGANTI, hapus menyunting.
Baris: DetailRow Akun, Kurs (hanya kalau mata uang akun beda dengan utang; tidak pernah di Edit pinjaman), Tanggal, Catatan; SwitchRow Saldo ikut berubah, Ini bunga (hanya Bayar; di Pinjam lagi tempatnya tetap, tidak tampak dan mati).
Label angka = sisa sesudah disimpan, langsung ikut ketikan: "Belum balik 300.000" / "Belum dibayar 300.000", "Lunas", "Lebih 200.000".

## Keadaan
|Keadaan|Yang berubah|
|---|---|
|Jumlah kosong / nama kosong|MissingField: "Isi jumlah dulu", lalu "Isi nama dulu"|
|Belum punya akun|Akun = "Akun baru": ketuk (atau Simpan) langsung ke form akun, pulang terpilih, isian tetap|
|Akun asing|Papan ada koma, kode di depan angka (`BigUnit.Code`: USD). Catat: baris Kurs "1 USD = 16.700"|
|Kurs belum ada|Baris Kurs "Tambah", label = sisa sekarang. Baris itu dan Simpan langsung membuka AmountSheet kursnya; sesudah diisi kembali ke form, Simpan ditekan lagi|
|Edit tanpa transaksi (data lama)|Saldo ikut berubah mati|
|Gagal menyimpan|Toast galat "Belum kesimpan" + Coba lagi, form tetap terbuka|
|Hide saldo|Label sisa ditutup|
|360 dp huruf 1,3|Baris bawah di balik papan, digulir (papan turun).|
|Kembali dengan ubahan|DraftGuard: "Buang utang ini?" / "Buang catatan ini?" / edit "Buang perubahan ini?"|

## Sentuhan
|Apa|Akibat|
|---|---|
|Segmen|Utang baru: hanya tipenya. Catat: angka yang belum disentuh ikut diganti (Bayar = kupon berikutnya, Pinjam lagi = kosong); yang sudah diketik tetap; Ini bunga dimatikan|
|Cicilan|ListSheet: Sekali bayar, 2 kali sampai 6 kali|
|Jatuh tempo|DateSheet = kupon PERTAMA; min tanggal 1 bulan ini, maks 2 tahun. Awal: tanggal hari ini, bulan depan|
|Akun|AccountSheet. Utang baru: angka tetap, mata uang dan papan berganti. Catat baru, beda mata uang: angka dikonversi kurs hari ini. Edit, beda mata uang: popup di bawah tabel ini|
|Kurs|ListSheet "Kurs USD": "Hari ini" (kanan kursnya), "Ketik sendiri" ke AmountSheet, judul sama, 4 desimal, simbol mata uang utama. Hanya untuk catatan ini|
|Tanggal, Tanggal pinjam|DateTimeSheet (maks sekarang)|
|Catatan|TextSheet catatan|
|Tempat sampah|ConfirmPopup hapus catatan (satu-utang.md), lalu kembali|
|Simpan|Utang baru: Sink ke Utang di sisi itu. Catat: Sink ke satu utang; kupon yang lunas sobek. Tanpa toast|

**Popup "Pindah ke GoPay?"** (Batal, Pindah). Edit catatan: "300.000 jadi USD 17,96." (-pindah-l). Edit pinjaman: kalimat satu-utang.md, dengan sisa di label. Pindah hanya mengubah isian (akun, angka, kurs hari ini), langsung. Tanpa kurs: tidak ada popup; Edit catatan: angka tetap, baris Kurs "Tambah"; Edit pinjaman: toast galat satu-utang.md, akun tetap. Simpan pada Edit pinjaman yang pindah mata uang: WaitSheet selama semua catatan dihitung ulang (satu-utang.md Hitungan).

## Hitungan
- Baris Kurs "1 X = r": r dalam mata uang utama, X = mata uang akun; kalau akun memakai mata uang utama, X = mata uang utang. Dua-duanya asing (utang USD, akun EUR): "1 EUR = 19.500", kurs utangnya kurs hari ini.
- `convertedAmount` = angka x nilai akun / nilai utang (nilai = kurs ke mata uang utama, X memakai r), dibulatkan ke desimal mata uang utang; null kalau mata uangnya sama. Edit: r dihitung balik dari `amount` dan `convertedAmount` lama.
- Pas: kalau hasil konversi berselisih <= 1 sen mata uang akun dari sisa, dari kupon berikutnya, atau dari nilai lamanya, pakai angka itu.
- Utang baru masuk tepat sebelum utang belum lunas pertama di sisi yang sama yang temponya lebih lama (tanpa tempo = paling lama); tidak ada: paling belakang. `orderNum` semua utang ditulis ulang 0..n.

## Data
`loanRecordType`: Pinjam lagi dan Balikin INCREASE, Bayar dan Bunga DECREASE. Warna = warna bawaan 2.0, icon null.
Di layar: form menghitung `convertedAmount` sendiri (Hitungan) dan menyimpan lewat `SaveLoanUseCase`; `calculateConvertedAmount` 2.0 tidak dipanggil. Popup hapus catatan, popup pindah, dan isi karcis ditulis di `feature/loans` sekali: satu-utang.md memakainya.
Tahap 1:
- `SaveLoanUseCase` (legacy `loantrasactions/`): `loan(data: CreateLoanData): UUID?`, `loan(edited: Loan, hasTransaction: Boolean): Boolean`, `record(loanId: UUID, data: CreateLoanRecordData): UUID?`, `record(edited: LoanRecord, hasTransaction: Boolean): Boolean`. Satu tx: utang atau catatan, transaksinya (jam = `dateTime`), urutan utang baru; `convertedAmount` disimpan apa adanya; akun utang beda mata uang = pindah mata uang (satu-utang.md Hitungan). null / false = gagal, tidak ada yang berubah (tulis lewat DAO: `LoanCreator` dan `LoanRecordCreator` menelan galat).
- `getCategoryId`: cari kategori bernama memuat "loan" ATAU sama dengan "Utang" (`k3_loan_category`, dua bahasa, tidak peka huruf besar). Tidak ada: buat "Utang", ikon `kit_cat_hand_coins`, tipe pengeluaran, urutan terakhir. Batas 12 kategori dibuang.
- Catatan ditulis di `description`, bukan di judul. Judul transaksi:

|Nama transaksi|LEND|BORROW|
|---|---|---|
|awal, Pinjam lagi|Pinjemin Raka|Ngutang ke Mira|
|Bayar|Raka bayar|Bayar ke Mira|
|Bunga|Bunga dari Raka|Bunga ke Mira|
|Balikin|Balikin ke Raka|Mira balikin|

- Arah balik (transaksi diedit, `updateAssociatedLoan` / `updateAssociatedLoanRecord`): nama utang TIDAK lagi diambil dari judul. `note` = description; kalau description kosong dan judul == note lama (data 2.0), note tetap. Transaksi lama tidak ditulis ulang sampai diedit.
- Di layar, akun awal Utang baru: `LAST_SELECTED_ACCOUNT_ID`, lalu akun pertama. Catat: akun utangnya; null atau sudah dihapus: sama dengan Utang baru, utangnya sendiri tetap tanpa akun (mata uang utama).

## Beres kalau
1. Utang baru 900.000, 3 kali, 24 Jan: karcis 3 kupon 300.000 di 24 Jan, 24 Feb, 24 Mar; saldo BCA turun 900.000; transaksi "Pinjemin Tara", kategori Utang.
2. Sakelar saldo mati: tidak ada transaksi, saldo tetap; dinyalakan lewat edit: muncul sekali.
3. Bayar utang rupiah dari akun USD senilai seluruh sisa: Lunas, bukan sisa 1 rupiah.
4. Bayar 800.000 dari sisa 600.000: label "Lebih 200.000", tombol berikutnya "Balikin" berisi 200.000.
5. Edit catatan 2.0 tanpa mengubah apa pun lalu Simpan: note, amount, convertedAmount sama persis.
