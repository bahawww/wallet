# Satu budget (S.anggaransatu)
Gambar: satu-budget-l, -d, -k, -huruf160-l, -over-l/d, -hide-l, -lalu-l, -banyak-l, -sepi-l, -hitungan-l, -periode-l, -kategori-l, -kategori-banyak-l, -hapus-l, -galat-l; baru/satu-budget-besar-k
2.0: BudgetModal.kt (isian lama) DIGANTI: tiap isian diubah langsung di halaman ini, tidak ada layar Edit | BudgetCreator.editBudget/deleteBudget, CurrentBudgetsAct DIPAKAI | Screen BARU `BudgetDetailsScreen(budgetId)`, polos, `BudgetDetailsViewModel` BARU
Muka, ukuran, hitungan dasar: budget.md.

## Susunan
KitBar: judul = nama (`onTitle`, `hasArrow = false`, elipsis), kanan `kit_b_trash`. Angka mini = sisa.
1. BigNumber sisa / minus, label "Sisa" / "Over" + panah bawah.
2. Envelope 280 di tengah. Di muka: gambar timbul ikon kategori 19% lebar amplop (53), tengah, atasnya 4,5% lebar amplop di bawah tepi atas kotak `face`: warna E4E4E7 (gelap 1B1B1E), di belakangnya salinan turun 1 dp putih (gelap putih 10%). Beberapa, semua, dihapus = `kit_budget`.
   Dasar muka dua kolom: kiri "Per hari", kanan "Terpakai" rata kanan. Label 14,5sp baris 1,25 warna nama amplop; nilai 20sb w600 ls -.035em baris 1,2, batas 8% lebar. Over: "Per hari" hilang, "Terpakai" pindah ke kiri.
   Dua nilai + jarak 12 tidak muat: keduanya mengecil sama besar sampai muat.
3. Tiga sel, atas 20, melebar 6 ke sisi, tinggi min 52, r 14, rata tengah: label 13,5sp on2 (batas 4,4% lebar layar), nilai 16sp w500 (batas 4,9%), 1 baris elipsis. Kolom Limit selebar isinya, dua lainnya berbagi rata.
   |Limit|Periode|Kategori|
   |---|---|---|
   |1.500.000|Bulanan / Mingguan|Semua / Makan / 3 kategori / Dihapus|
4. Hanya kalau bawaan > 0: DetailRow "Dari bulan lalu" / "Dari minggu lalu", 10 di bawah tabel.
5. Transaksi periode ini: DayHeader + TxRow seperti daftar umum. Judul pertama 30 di bawah tabel, atau 18 di bawah baris bawaan.

## Keadaan
|Keadaan|Yang berubah|
|---|---|
|Belum ada transaksi|Tanpa daftar, tanpa teks|
|Over|Slip "Over", tabel di atas|
|Hide saldo|Sisa, limit, per hari, terpakai, bawaan, baris: titik. "Per hari" tetap ada walau over|
|Memuat|Angka dan amplop langsung dari `BudgetStore.current`; daftar transaksi Skeleton 3 baris. `current` masih null: Skeleton angka + amplop kosong|
|Budget hilang dari `current` (juga karena Hapus)|Satu-satunya jalan keluar: `nav.backTo(BudgetScreen)`, sekali|
|k >= 1,5|Tiga sel jadi tiga baris min 52 selebar isi, atas tetap 20: label kiri, nilai kanan, 16sp|
|Gagal simpan|Nilai lama tetap. KitToast galat "Belum kesimpan" + "Coba lagi"|

## Sentuhan
|Apa|Akibat|
|---|---|
|Judul|TextSheet "Nama", maks 24|
|Angka besar, baris bawaan|Lembar Hitungan (budget.md)|
|Amplop|Transaksi baru, Pengeluaran, kategori pertama yang masih ada; Semua: tanpa kategori|
|Limit|AmountSheet "Limit", > 0|
|Periode|Lembar Periode|
|Kategori|Lembar Kategori|
|Transaksi|detail `tx-<id>`; tahan = `txMenu`|
|`kit_b_trash`|ConfirmPopup "Hapus budget Makan?", KitTile budget, tanpa kalimat, "Hapus". Tersimpan: KitToast "Udah dihapus" + "Batalin", halaman keluar sendiri (Keadaan)|

## Lembar
- **Periode**: ListSheet Bulanan, Mingguan; ketuk = simpan dan tutup. Di bawahnya, atas 8, garis ln, 4, SwitchRow tinggi 62 "Sisa ikut bulan depan" (periode Mingguan: "Sisa ikut minggu depan"): langsung tersimpan, lembar TETAP terbuka.
- **Kategori**: CategorySheet pengeluaran tanpa "Tanpa kategori", dengan sel pertama "Semua" (PlainTile `kit_budget`). Kanan judul tautan 15sp w600 on2 tinggi 44: "Beberapa" menukar isi lembar di tempat jadi pilihan banyak (tanpa sel Semua, tombol "Pakai", tautan jadi "Satu aja"). Yang terpilih terbawa, kecuali Semua (mulai kosong). "Satu aja" sesudah beberapa: tidak ada yang tertanda, ketuk = mengganti semuanya. "Kategori baru" di Beberapa: pulang ke lembar yang sama, yang baru ikut tertanda, baru tersimpan saat Pakai. Pakai tanpa pilihan = tutup, tidak berubah. Budget dengan > 1 kategori langsung terbuka di "Beberapa".
  Nama yang masih otomatis ikut diganti; nama buatan pengguna tidak. Nama otomatis: "Semua pengeluaran"; 1 atau 2 kategori "Makan, Belanja" (potong 24 huruf); lebih "Makan +2".

## Hitungan
- Per hari = maks(0, lantai(sisa / hari tersisa / 100) x 100), hari tersisa = hari ini sampai `BudgetSpent.range.to`, termasuk hari ini. 220.000 / 8 = 27.500. Mata uang selain rupiah: lantai ke satuan terkecil mata uang itu.
- Bawaan = `BudgetPeriod.carried`: sisa tiap periode selesai menumpuk, over tidak dibawa (paling kecil 0). Baru menyalakan sakelar: mulai dari periode ini, jadi 0.
- Ubah limit, kategori, atau periode tidak menulis ulang masa lalu: `BudgetCreator.withRollover` sudah mengurusnya.

## Gerak
Sesudah catat pengeluaran atau ubah limit: `NoteMotion(from = lama)`, 520 ms, tunda 240. Angka dan label ganti di tempat.

## Aksesibilitas
Amplop: "Makan, sisa 220.000, per hari 27.500, terpakai 1.280.000, catat pengeluaran". Judul "Makan, ubah nama". Tempat sampah "Hapus budget Makan". Sel dibaca "Limit, 1.500.000". Susunan: `k3_budget_a11y_left` jadi %1 dari `k3_budget_a11y_detail`; over: `_over` di dalam `_detail_over`; Hide: `_detail_hidden` dengan nama saja.

## Data
- Budgetnya dari `BudgetStore.current` (budget.md). Batalin hapus = `budgetWriter.save(entity)` lewat BudgetStore, id dan orderId sama.
- Daftar transaksi = `HistoryTrnsAct(BudgetSpent.range)` disaring `Budget.counts(expense)`, fungsi yang sama dengan `CurrentBudgetsAct`: jumlah baris = Terpakai. Dibaca ulang tiap `current` berubah.
- 2.0 menyimpan limit dalam mata uang utama; ganti mata uang utama tidak mengubah angkanya (biarkan).

## Beres kalau
1. Makan: 220.000, per hari 27.500, terpakai 1.280.000 = jumlah baris di bawahnya.
2. Sakelar nyala, bulan lalu sisa 458.000: Hitungan 1.500.000 + 458.000 - 1.280.000 = 678.000.
3. Per hari 12.345.519.000 dan Terpakai 1.280.000 di 360 dp 1,3x tidak bertabrakan.
4. Hapus lalu Batalin: kembali di urutan semula, dengan bawaan yang sama.
5. Ganti Bulanan ke Mingguan: judul bagian, label sakelar, per hari, dan daftar ikut minggu ini.
