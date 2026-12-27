# Utang (S.pinjaman)
Gambar: utang-l, utang-d, utang-k, utang-sisi-l, utang-lunas-l, utang-kosong-l, utang-hide-l, utang-usd-l, utang-urut-l | **BARU** baru/utang-tanpa-tempo-l/d, baru/utang-muat-l/d
2.0: feature/loans/loan/LoansScreen.kt (UI diganti) | LoanViewModel, LoanTotals.openTotals, LoansAct, LoanTransactionsLogic tetap | LoansScreen
Sisi: LEND = "Aku pinjemin", BORROW = "Aku ngutang". Rumus utang untuk tiga spec Utang: `loanSum()` dan `couponDate()` di `LoanRules.kt` (domain, sudah jadi); jangan ditulis ulang.

## Susunan
KitBar "Utang", kanan `kit_sort` (hanya kalau utang belum lunas di sisi ini > 1), angka mini. Dock dan + ("Utang baru").
1. Segmented: Aku pinjemin, Aku ngutang.
2. BigNumber (atas 26, juga di jendela < 850): sisa sisi ini. Label "Belum balik" (LEND) / "Belum dibayar" (BORROW). Mata uang lain (`BigUnit.Code`): satu baris di tengah di bawah label, 17sp w600 ls -.03em, "USD 11,98", jarak 16, membungkus; margin -20 atas 26 bawah.
3. Karcis belum lunas, jarak 14: `LoanTicket(small = true)`, tinggi 108 (badan 72 + kupon 36), sisi 16, jarak 14.
   KitTile huruf: huruf pertama nama, kapital, 19/1/600, tb, on. Ikon dan warna 2.0 tidak ditampilkan (data tetap).
   Nama 16sp w600. Keterangan 13,5sp on2 "900 rb dari 1,5 jt": hanya kalau 0 < dibayar dan sisa > 0; kalau tidak ada, nama di tengah tegak. Lebih bayar: "Lebih bayar".
   Kanan: sisa 18sp w600 ls -.035em. Tanpa kode mata uang.
   Kupon: tanggal saja, "28 Des", 12,5sp on2.
4. Jarak 18, lalu baris "Lunas" (KitRow tanpa ubin): kanan jumlahnya + panah bawah 18, on2. Hanya kalau ada yang lunas. Terbuka: karcis lunas jarak 14, atas 6: tanpa kupon, angka = total utang, on2.

## Keadaan
|Keadaan|Yang berubah|
|---|---|
|Pertama dibuka|Sisi yang punya utang belum lunas; dua-duanya kosong atau ada: Aku pinjemin. Sesudah itu ingat selama aplikasi hidup (`LoanSideStore`, 08 butir 10)|
|Kosong (sisi ini, juga tanpa lunas)|0, label tetap, KitRow PlainTile `kit_loan` "Catat utang" ke Utang baru. Tanpa karcis. `kit_sort` hilang|
|Semua lunas|0, langsung baris Lunas (tertutup)|
|Tanpa jatuh tempo (semua utang dari 2.0)|Karcis tanpa kupon, tinggi 72, tepi bawah berlubang. BARU|
|Telat|Kupon tetap sama. Telat ditulis di halaman utangnya|
|Memuat|BigNumber null, `loadingText = "000.000"`, `isLabelLoading`; `kit_sort` tampil; 3 karcis berkupon tanpa tulisan dan alas, isinya `SkeletonRows(1)`. BARU|
|Gagal menyimpan urutan|Toast galat "Belum kesimpan" + Coba lagi, urutan balik|
|Hide saldo|Sisa, "•••••• dari ••••••", total ditutup; tanggal tetap|
|Nama panjang|Maks 24 huruf. 1 baris; tidak muat: 2, paling banyak 3, tinggi badan ikut|
|Angka besar / 360 dp huruf 1,3|Kalau nama, keterangan, dan jumlah tidak muat sebaris: jumlah turun ke bawah nama (masuk 56). Berlaku serentak untuk semua karcis di daftar itu|
|Lebar <= 340 isi|Sisi 14, jarak 10|
|Desimal|Sisa mata uang asing 2 desimal (JPY 0); ringkas "11,98 dari 23,96"|

## Sentuhan
|Apa|Akibat|
|---|---|
|Segmen|Angka, daftar, Lunas, ikon urut diganti di tempat, alfa 0 ke 1 .26 s Out. Tidak ada yang bergeser|
|Ketuk karcis|Satu utang, SharedFly `pj-<id>`|
|Tahan 300 lalu seret karcis|Reorder; lepas = simpan|
|`kit_sort`|`SortSheet` (02), "Selesai". Yang diurut: belum lunas di sisi ini. Tiap pindahan langsung tersimpan|
|Baris Lunas|Buka/tutup: panah 180 derajat .3 s, daftar turun dari -8 + alfa .32 s Kit.ease. State bertahan saat kembali|
|+|`EditLoanScreen(type)`, type = `LoanSideStore.side`, null: LEND|
|Geser mendatar|Tidak ada (bukan halaman akar)|

## Hitungan
Kirim catatan ke `loanSum()` urut `dateTime` naik (sama: urutan simpan), `v = convertedAmount ?: amount`. Isinya, mulai `total = loan.amount`, `dibayar = bunga = 0`:
|Catatan|Jenis tampil|Akibat|
|---|---|---|
|DECREASE, interest|Bunga|bunga += v|
|DECREASE|Bayar|dibayar += v|
|INCREASE, dibayar <= total sebelum catatan|Pinjam lagi|total += v, tambah satu kupon v|
|INCREASE, dibayar > total sebelum catatan|Balikin|dibayar -= v|
- `sisa = total - dibayar`, BigDecimal, dibulatkan ke desimal mata uang utang. sisa = 0 Lunas; < 0 Lebih bayar (tetap di daftar atas, angka tanpa minus); > 0 berjalan. `percentPaid >= 1` 2.0 tidak dipakai lagi.
- Angka besar per mata uang = jumlah maks(0, sisa). Mata uang utama dulu, lainnya menurut kode, nol dibuang, mata uang tidak pernah dijumlah (`openTotals`). Mata uang utang = mata uang akunnya; tanpa akun = utama.
- Kupon: `amount / installments` dibulatkan ke bawah, sisa pembulatan di kupon terakhir; tiap Pinjam lagi satu kupon di belakang. Paling banyak 6, kelebihannya ditambahkan ke kupon keenam.
- `paid` untuk LoanTicket = banyak kupon yang jumlah kumulatifnya <= dibayar + 1e-6.
- Tanggal kupon ke-i = bulan `dueMonth + i`, hari min(dueDay, panjang bulan). Berikutnya = i = paid.
- Ringkas: `kitShort` untuk rupiah.
- Tanpa jatuh tempo atau sisa <= 0: `coupons = emptyList()` = tanpa baris kupon. Memuat: `listOf(Coupon("", "", ""))`, `paid = 0`.

## Aksesibilitas
Satu karcis satu simpul: "Raka, belum balik 600.000, dibayar 900.000 dari 1.500.000, jatuh tempo 28 Desember, 28 Januari", + "telat 3 hari"; "lebih bayar 50.000"; "lunas, 250.000". customActions Naikin/Turunin. Baris Lunas: state terbuka/tertutup.

## Data
Ada: LoanEntity (name, amount, type, orderNum, accountId, note, dateTime nullable), LoanRecordEntity (amount di mata uang akun catatan, convertedAmount di mata uang utang atau null kalau sama, interest, loanRecordType). `reorder` 2.0 sudah menjaga tempat utang yang tidak tampil.
Dari tahap 1 (08 butir 1): `installments`, `dueMonth` (tahun x 12 + bulan - 1), `dueDay`. dueMonth tidak pernah berubah karena bayar: yang berubah hanya `paid`.
"Balikin" tidak butuh kolom: diurai dari urutan (tabel di atas).
`LoanViewModel` memuat ulang tiap `DataObserver.writeEvents` memberi TransactionsChange atau AccountChange (contoh: HomeViewModel): Batalin hapus utang terjadi di layar ini.
`LoanSideStore.side` ditulis saat ganti segmen, Simpan utang baru, ganti Tipe, dan Hapus utang.

## Beres kalau
1. Uji unit `loanSum`: 1.500.000 / 5, bayar 3 x 300.000 = sisa 600.000, paid 3; 100 / 3 = 33, 33, 34; 10,1 + 20,2 dari 30,3 = Lunas; Lebih 50 lalu INCREASE 50 = Lunas, total tidak naik.
2. dueDay 31 mulai Januari: 31 Jan, 28 Feb, 31 Mar.
3. Database dan backup 2.0 terbuka: semua utang tampil tanpa kupon, sisanya sama dengan 2.0.
4. Ganti segmen: letak karcis pertama tidak bergeser (kecuali ada baris mata uang lain).
5. Urutkan di Aku pinjemin tidak mengubah urutan Aku ngutang dan yang lunas.
