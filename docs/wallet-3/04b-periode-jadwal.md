# Periode dan jadwal
Tanda tangan: kode/kit-kerangka/input/{PeriodSheet,Schedule}.kt, `KitPeriod` di model/ (`KitPeriod.days` = tabel Rumus, sudah jadi).
Lanjutan 04-isian.md (`L/`, `M/`, `sb`, `k` sama artinya; roda = TimeSheet di 04).

## PeriodSheet(period, startDay, onPick, firstYear, spending)  2.0: M/ChoosePeriodModal.kt | tetap: L/data/model/TimePeriod.kt, FromToTimeRange.kt, LastNTimeRange.kt
Gambar: lembar-periode-l, -gajian-d, -tanggal-l/d, -lompat-l, -terakhir-l, -besar-l, -tanggal-besar-l
Tinggi semua bagian = bagian pertama. Bagian dalam: panah Kembali di kiri judul. Pindah bagian melebur .22 s. Pilihan sama = tutup saja.
1. **Bulan**: deret Pill (Bulan ini, 7 hari, 4 minggu, 6 bulan, 12 bulan, Semua); kertas r 22 `lift` padding 4/10/10: panah, tahun 17sb, kisi 3 kolom jarak 4, sel 40 + 26kb r 16: nama 17sb w600, bawahnya pengeluaran 13,5sb on2 ("5,2 jt"), kosong kalau tidak ada data (tinggi tetap). Terpilih pri; bulan berjalan titik 4. Lalu baris 52 "Tanggal" dan "Terakhir", kanannya nilai kalau dipakai, panah. Ketuk pill/bulan = pakai dan tutup. Bulan depan boleh.
2. **Tanggal**: dua kotak 34 + 24k r 18 "Dari", "Sampai" (12,5sp / 16sb), aktif garis 1,5 on, x 44 mengosongkan. Kisi 264: ujung lingkaran 40 pri, antaranya pita 40 sf. Pilih Dari lalu pindah ke Sampai; sebelum Dari / sesudah Sampai mati. Satu sisi boleh. Judul bulan (panah 16 on2 di kanannya) = kisi bulan (3 kolom, 64, nama pendek "Des"). "Pakai" mati kalau dua-duanya kosong.
3. **Terakhir**: roda 1-99 (92) dan hari/minggu/bulan/tahun (132), bawahnya rentangnya "1 Okt – 24 Des". "Pakai".
Panah atau geser mendatar >= 44 di kertas/kisi = tahun/bulan sebelah: masuk dari 22 .28 s ez.

**Rumus.** `s` = awal bulan (1-31), `h` = hari ini, `mulai(y,m)` = tanggal min(s, panjang bulan m).
| Pilihan | Dari | Sampai |
|---|---|---|
| Bulan, s = 1 | tanggal 1 | akhir bulan |
| Bulan M, s 2-15 | mulai(M) | mulai(M+1) - 1 |
| Bulan M, s 16-31 | mulai(M-1) | mulai(M) - 1 |
| n hari | h - n + 1 | h |
| n minggu | h - 7n + 1 | h |
| n bulan | awal periode berjalan, mundur n - 1 | h |
| n tahun | sama, n = 12n | h |
| Rentang | Dari; kosong = transaksi pertama | Sampai; kosong = h |
| Semua | transaksi pertama | h |
Nama bulan = bulan yang memuat hari terbanyak, jadi s = 25: sel Des = 25 Nov sampai 24 Des. Simpan di TimePeriod seperti 2.0 (month = bulan MULAI); hanya tampilannya yang bergeser. Berjalan = `TimePeriod.currentMonth(s)`. `KitPeriod.Month.name` = nama yang tampil. s > 1: isi sel = rentangnya (min(12sb, 3,1% W)), bukan pengeluaran.

## Nama di bilah dan data (PeriodSheet)
`periodName`: "Desember"; tahun lain "Jan 2025"; s > 1 dan rentang "5 – 18 Des", "25 Nov – 24 Des", tahun hanya kalau beda; satu hari "23 Des"; "7 hari terakhir", "Sejak 5 Des", "Sampai 18 Des", "Semua".
**Pakai bersama**: Beranda, Kategori, Tren, halaman akun dan kategori satu state. Laporan ikut sampai diganti di sana; sejak itu punya sendiri, lepas lagi saat periode bersama diganti. Awal bulan diganti = balik ke bulan berjalan. Judul bilah digeser mendatar > 32 = bulan sebelah (kiri = berikutnya), hanya untuk mode bulan.
**Batas tahun**: dari tahun transaksi pertama sampai tahun depan. Hide saldo: pengeluaran ditutup.
**Isi sel**: `MonthlySpendingUseCase(year)` (08 butir 10) memberi `firstYear` dan `spending`; dipanggil saat judul diketuk dan lagi tiap `onYear`. Sel tampil dulu tanpa angka, isinya menyusul tanpa menggeser. Akun dan filter layar tidak berpengaruh. Singkat: `kitShort` (01).

## ScheduleRows: `scheduleRows(late, next, actions, isFolded, hasAccount)`  2.0: Transactions.kt (due), PlannedPaymentsLogic.payOrGet/skip, PlannedPaymentsGenerator: logika tetap
Gambar: jadwal-telat-akun-l, jadwal-akun-l/d (terbuka), jadwal-lipat-l; Beranda punya baris Telat sendiri (layar/beranda.md), aksinya sama
DayHeader "Telat", lalu DayHeader "Berikutnya". Kelompok kosong tidak ada. Telat = tanggal < hari ini dan belum dibayar.
- Baris (`BillRow`, dipakai juga di Beranda dan Saldo): KitRow, KitTile layanan (`flyKey` `sub-<ruleId>`), nama, "Senin, 28 Des" (`kitBillDay`; siklus bukan bulanan/sekali: "28 Des, tiap tahun"), jumlah tanpa minus (+ kalau masuk), kanan bawah akun (kosong di halaman akun; mata uang asing: padanan rupiah). Ketuk = BillSheet.
- Telat: di bawahnya, mulai 56, Pill 36 sisi 16: "Catat bayar" (masuk: "Catat masuk") dan "Skip", jarak 8, bawah 8. Lebih dari satu: "Skip semua" di judul, dengan ConfirmPopup.
- Berikutnya: judul kanan = jumlah total (kalau semua searah dan > 1). Halaman akun, periode berjalan: **dilipat** dulu, judul baris penuh 44 "Berikutnya", "4" + panah 18; ketuk = panah berputar .3 s, baris muncul alfa .26 s. Terbuka diingat selama aplikasi hidup. Periode depan: DayHeader biasa, tidak dilipat.
- Lingkup: dengan akun/kategori = periode terpilih; tanpa keduanya = bulan berjalan.
**Skip semua** = `SkipAllPopup`: "Skip semua yang telat?", "3 tagihan nggak dicatat.", Batal, Skip; benda = 3 ubin layanan pertama, berjajar tanpa jarak, masing-masing miring -5.

## BillSheet (bagian ScheduleRows)
Gambar: lembar-bayar-l, -telat-d
Judul nama layanan, panah kanan ke Langganan (tidak ada kalau sudah di sana). BigNumber bisa diketuk, label = jatuh tempo dengan panah kanan (`opens = Page`); DetailRow Tanggal (bawaan sekarang), Akun, Catatan; bawah "Skip" dan "Catat bayar". Ubahan hanya untuk tagihan ini; ganti akun ke mata uang lain = jumlah dikonversi dengan kurs hari ini (ViewModel, `MoneyContext.toBase`), dibulatkan ke desimal mata uang itu; tanpa kurs: akun tetap, KitToast galat `k3_common_no_rate`. Lembar lanjutan menggantikan lembar ini lalu pulang ke sini: angka = AmountSheet "Jumlah", Tanggal = DateTimeSheet, Akun = AccountSheet, Catatan = TextSheet "Catatan" (`isNote`). Skip di sini langsung, tanpa popup.
Toast "Udah dicatat" / "Di-skip" + "Batalin". Bayar, skip, dan Batalin: `BillsUseCase.pay / skip`, `UndoUseCase` (08 butir 10).

## IntervalSheet(title, interval, onPick)  2.0: M/RecurringRuleModal.kt
Gambar: lembar-daftar-l, lembar-roda-l
ListSheet Sekali, Tiap minggu, Tiap bulan, Tiap tahun, Lainnya (berisi "Tiap 2 minggu" kalau dipakai). Lainnya = lembar "Tiap": roda 1-99 (84) dan hari/minggu/bulan/tahun (124), jarak 8, "Simpan".

## Beres kalau
1. s = 25, hari ini 24 Des 2026: berjalan 25 Nov-24 Des, sel Des. s = 31: Februari mulai tanggal 28/29. Uji unit untuk tiap baris tabel rumus.
2. 7 hari di Laporan tidak mengubah Kategori; Oktober di Beranda ikut di Kategori dan Tren.
3. Tiga bagian PeriodSheet sama tinggi; 360x780 huruf 1,3x tampil utuh.
4. Catat bayar lalu Batalin: tagihan dan tanggalnya kembali persis, juga yang sekali jalan.
