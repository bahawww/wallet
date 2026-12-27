# Satu utang (S.pinjamansatu)
Gambar: satu-utang-l, -d, -k, -riwayat-l, -lunas-l, -lebih-l, -bunga-l, -pindah-l, -hapus-l, -akun-l, -hide-l | **BARU** baru/satu-utang-tanpa-tempo-l, baru/satu-utang-muat-l
2.0: feature/loans/loandetails/LoanDetailsScreen.kt dan L/.../modal/LoanModal.kt (UI diganti) | LoanDetailsViewModel, LoanCreator, LoanRecordCreator, LoanTransactionsLogic tetap | `LoanDetailsScreen(loanId, type: LoanType? = null)`; `type` dikirim layar Utang
Rumus sisa, kupon, jenis catatan: utang.md Hitungan (`LoanRules.kt`).

## Susunan
KitBar judul "Aku pinjemin" / "Aku ngutang", kanan `kit_b_trash`. Angka mini = sisa. Tanpa dock dan +.
1. BigNumber: |sisa|, mata uang utang. Label: "Belum balik" / "Belum dibayar"; 0 = "Lunas"; < 0 = "Lebih bayar".
2. LoanTicket besar, atas 6 bawah 26, badan min 88 + kupon 74, sisi 20: KitTile huruf, nama 19 kb w600, "900 rb dari 1,5 jt" 13,5sp on2, kanan "3 dari 5" 14sp on2 (hanya kalau kupon > 1). Kupon: "28 Des" 12,5sp on2, di bawahnya sisa kupon ringkas "300 rb" 15sp w600.
3. DetailRow, urut:
|Label|Nilai|Tampil|
|---|---|---|
|Total utang|1.500.000|selalu|
|Bunga|30.000 (2%)|bunga > 0. Persen = bunga / total, maks 1 desimal|
|Jatuh tempo|"Senin, 28 Des", "Hari ini", "Telat 3 hari"; tanpa tempo "Tambah" on2; sisa <= 0 "Selesai" on2|selalu|
|28 Jan|jumlah kupon penuh|hanya kalau `rememberCouponsStacked(...)` (LoanTicket.kt) true, satu baris per kupon sesudah yang berikutnya|
|Akun|nama akun; null atau sudah dihapus: "Tambah" on2|selalu|
|Catatan|teks; kosong: "Tulis catatan" on2|selalu|
|Tipe|Aku pinjemin / Aku ngutang|selalu|
4. DayHeader "Riwayat", kanan "Dibayar 900.000" (hanya kalau > 0).
5. KitRow tanpa ubin tanpa panah per catatan, terbaru di atas, "Pinjaman awal" selalu paling bawah.
   Judul: catatannya; kosong = jenisnya (Bayar, Pinjam lagi, Balikin, Bunga). Keterangan: "28 Nov, BCA"; kalau judulnya catatan: "Bayar, 28 Nov, BCA". Pinjaman awal tidak memakai catatan sebagai judul. Tanggal "Hari ini" / "Kemarin" / tanggal pendek. Akun null: hanya tanggal; dateTime null (data lama): hanya akun.
   Kanan: jumlah di mata uang utang bertanda; akun beda mata uang: di bawahnya jumlah di mata uang akun.
6. Tombol utama menempel: sisi 20, bawah inset nav + 16, pudar 28 di atasnya. Isi berakhir di inset nav + 114.
|sisa|Tombol|
|---|---|
|> 0|Catat bayar|
|0|Pinjam lagi|
|< 0, LEND / BORROW|Balikin / Udah dibalikin|

## Keadaan
|Keadaan|Yang berubah|
|---|---|
|Tanpa jatuh tempo|Karcis tanpa kupon (88), "3 dari 5" hilang, Jatuh tempo "Tambah". Diisi: kupon muncul. BARU|
|Lunas / lebih bayar|Tanpa kupon dan alas; keterangan di karcis hilang|
|Memuat|Judul dari `screen.type` (null: kosong), tempat sampah tampil; tombol "Catat bayar"; angka dan label balok seperti utang.md; karcis berkupon kosong berisi `SkeletonRows(1)`; `SkeletonRows(5, hasTile = false, minHeight = 54.dp)`; ketukan belum ditanggapi. BARU|
|Utang tidak ada (dihapus, atau dibuka dari transaksi lama)|Satu-satunya jalan keluar: `nav.backTo(LoansScreen)`, sekali|
|Gagal menyimpan|Toast galat "Belum kesimpan" + Coba lagi; nilai di layar balik|
|Kurs belum ada saat pindah mata uang|Tanpa popup: toast galat "Kurs USD belum ada, isi dulu"; akun tidak berubah|
|Hide saldo|Semua uang; "3 dari 5", tanggal, persen bunga tetap|
|360 dp huruf 1,3|Aturan karcis 05b; "3 dari 5" turun ke bawah nama kalau tidak muat|

## Sentuhan
|Apa|Akibat|
|---|---|
|Badan karcis (`onHeader`)|TextSheet "Nama", maks 24, wajib. Judul transaksi yang terkait ikut diganti|
|Kupon (`onCoupons`, seluruh barisnya), tombol|Form catat (utang-baru.md)|
|Total utang|Form catat, "Edit pinjaman"|
|Bunga|Gulir halus ke Riwayat|
|Jatuh tempo, baris tanggal|DateSheet "Jatuh tempo": menyetel kupon BERIKUTNYA. Min tanggal 1 bulan ini (atau tempo sekarang kalau lebih lama), maks 2 tahun. Sisa <= 0: toast "Udah lunas"|
|Akun|AccountSheet; kanan judul lembar "Buka BCA" (on2) ke halaman akun, tidak ada kalau akun null|
|Catatan|TextSheet catatan, boleh kosong|
|Tipe|ListSheet dua sisi. Semua transaksi terkait dibalik arahnya (`updateRecordTransactions`)|
|Ketuk catatan|Form catat, "Edit catatan" / "Edit pinjaman"|
|Tahan catatan|HoldMenu: Edit `kit_edit`, "Buka BCA" (`kit_card`, kalau ada akun), Hapus `kit_trash`. Pinjaman awal tanpa Hapus|
|Tempat sampah|ConfirmPopup hapus|

## Lembar dan popup milik layar ini
Benda di popup = KitTile huruf.
|Popup|Judul|Kalimat|Aksi|
|---|---|---|---|
|Hapus utang|Hapus utang Raka?|"3 catatan ikut kehapus, saldonya balik." (ada transaksi) / "3 catatan ikut kehapus." / tanpa catatan, ada transaksi: "Saldo BCA ikut balik." / kosong|Hapus: toast "Udah dihapus" + Batalin, keluar sendiri (Keadaan) ke sisi yang sama|
|Hapus catatan|Hapus bayaran 300.000? (bunga / pinjaman / balikan)|"Saldo BCA ikut balik." kalau punya transaksi|Hapus, toast + Batalin|
|Pindah mata uang|Pindah ke GoPay?|"600.000 jadi USD 35,93. Semua catatan dihitung ulang pakai kurs hari ini."|Pindah: WaitSheet "Lagi dihitung"|
Jumlah catatan tidak menghitung Pinjaman awal. Mata uang sama: pindah langsung, tanpa popup.

## Hitungan
- Tanda riwayat = arah uang akun: LEND awal, Pinjam lagi, Balikin minus; Bayar dan Bunga plus. BORROW kebalikannya.
- Kupon berikutnya = kumulatif kupon itu - dibayar; kupon sesudahnya penuh.
- Setel jatuh tempo ke (bulan m, hari d): `dueMonth = m - paid`, `dueDay = d`.
- Pindah mata uang, kurs lama ke baru hari ini: `movedLoan()` (`LoanRules.kt`, jadi): sisa tepat, pembulatan masuk ke `loan.amount`. `amount` catatan (mata uang akunnya) TIDAK berubah, hanya `convertedAmount`, diisi juga kalau mata uangnya jadi sama. Transaksi Pinjaman awal pindah akun dan memakai loan.amount baru.

## Gerak
Sesudah Catat bayar tersimpan dan layar ini tampil: `tearFrom` = paid lama, waktunya di 05b. Pembayaran sebagian: tanpa gerak, angkanya saja. Hapus bayaran: kupon langsung ada lagi.

## Aksesibilitas
Dua simpul, lewat `headerLabel` dan `couponsLabel` LoanTicket. Badan karcis: "Raka, dibayar 900.000 dari 1.500.000, cicilan 3 dari 5, ubah nama". Baris kupon: "Catat bayar, 28 Desember 300.000, 28 Januari 300.000".

## Data
Ada: semua state di LoanDetailsScreenState. `findAllByLoanId`, `findLoanRecordTransaction`. Memuat ulang seperti utang.md Data.
Dari tahap 1 (08 butir 10), layar tinggal memanggil:
- `SaveLoanUseCase.loan(edited, hasTransaction): Boolean` dan `.record(...)`: juga transaksinya, judulnya, pindah mata uang; false = gagal, tidak ada yang berubah.
- `DeleteLoanUseCase.loan(id)` / `.record(id)`, Batalin = `UndoUseCase.launch(token)`.
Dikerjakan layar:
- Tiap baris (nama, catatan, tipe, akun) langsung disimpan dengan `loan.copy(...)`, `hasTransaction` = ada tidaknya transaksi sekarang. Form catat menyimpan sendiri: `createLoanRecord`, `editLoanRecord`, dan ujinya dihapus dari LoanDetailsViewModel.
- Ganti akun dari Isi transaksi (feature/edit-transaction, `EntryDetail.kt`, cabang utang): buang saringan mata uang di AccountSheet; akun beda mata uang = popup "Pindah ke ...?": transaksi pinjaman awal kalimat dan WaitSheet di sini, transaksi catatan "300.000 jadi USD 17,96." tanpa WaitSheet. Pindah = `EditTransactionViewModel` memanggil `SaveLoanUseCase` (`.loan` akun baru; `.record` akun baru, jumlah terkonversi, nilai di mata uang utang tetap), lalu memuat ulang transaksinya.

## Beres kalau
1. Bayar 300.000 dari form: kembali ke sini, satu kupon sobek, sisa 300.000, Jatuh tempo maju sebulan. Hapus bayaran itu: tempo balik persis.
2. Ganti Tipe: tanda di Riwayat dan saldo akun berbalik, sisa tetap.
3. Pindah ke akun USD lalu balik ke BCA dengan kurs yang sama: sisa beda paling banyak pembulatan 1 sen.
4. Hapus utang lalu Batalin: riwayat, transaksi, saldo, urutan kembali.
5. Bunga tidak mengurangi sisa dan tidak menyobek kupon.
