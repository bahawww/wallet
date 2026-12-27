# Komponen
Tanda tangan: kode/kit-kerangka/component/. Komponen menerima model tampilan `kit/model`, pengubahnya di legacy `ui/kit`. "tetap:" = dipanggil dari penghubung itu atau ViewModel, bukan dari kit. Satuan dp/sp.
`k` = skala huruf sistem. `kb` = 1 + (k-1) x 0,3: skala untuk angka besar, judul, angka kisi dan papan. Tertulis "sp" = x k; "sb" = x kb (di Compose: ukuran dp x kb diubah ke sp). `W` = lebar halaman.
Ambang huruf: k < 1,5 biasa; **k >= 1,5 = mode besar**.
Gambar: kom-dasar-l/d, kom-dasar-besar-l, kom-transaksi-l/d, kom-transaksi-besar-l (1,3x), kom-transaksi-huruf160-l (1,6x), papan-turun-l.

Aturan semua: seluruh baris bisa diketuk; yang tampak lebih kecil dari 48 daerah sentuhnya diperluas jadi 48 tanpa menggeser apa pun. Tidak ada ripple: baris yang ditekan = latar sf seketika, hilang 0,3 s. Tidak ada garis pemisah dan kartu pembungkus daftar. Terpilih = pri/onpri atau centang, ukuran tetap. Uang: angka tabular, minus "−" (U+2212), tanpa Rp di baris.

## BigNumber(value, label, ...)  2.0: NumberHeader.kt, FitAmountText.kt, AnimatedAmount.kt (diganti)
Kolom di tengah. Padding atas/bawah = `BigPlace`: Page 14/28; UnderSegment 26/28; Form (form, tepat di bawah Segmented) 26/26, **jendela < 850: 14/12**; FormTop (form tanpa Segmented: Goal baru, Balikin, Edit pinjaman) 14/26 selalu; Sheet 6/18. Yang lain disebut spec layar (`top`, `bottom`).
| Bagian | Ukuran |
|---|---|
| Angka | min(50sb, 12,6% W) w600 ls -.048em, tinggi baris 1,06, 1 baris, on |
| Rp atau kode | 0,5 x angka, w600 ls -.03em, on2, rata atas (turun 0,22em-nya), jarak kanan 0,22em-nya |
| Label | 15sp on2, 1 baris, 6 di bawah angka. `isStrong`: on w600, maks 4,8% W, tinggi baris tetap 19,5k |
- `BigUnit.Code` (halaman): `Rp` atau kode (`USD`). `Symbol` (semua lembar, form, satu transaksi, Kurs): `kitSymbol`. Halaman dan form Utang dan Goals `Code`; lembarnya `Symbol`. `None`: hitungan. Angka memakai desimal mata uangnya. Minus menempel di angka: `Rp −500.000`. Tanda + hanya bila layarnya menyebut.
- **Mengecil sendiri**: ukur lebar alami (Rp + jarak + angka) pada ukuran penuh. `f = clamp((lebar isi - 2) / lebar, .34, 1)`; `hasCursor` atau `typed`, dan hasil di Kurs: `lebar isi - 14`; seluruh huruf x f. Tinggi kotak TETAP seperti f = 1, angka di tengah tegaknya: label dan isi di bawah tidak bergeser. Tanpa elipsis, tanpa "jt". Tidak ada animasi ukuran.
- **Ganti di tempat** (periode, chip, usap grafik): hanya teks angka dan label yang diganti, langsung; tidak menghitung naik, tidak bergerak. Hitung f lagi sebelum digambar.
- Bisa diketuk (`onClick`): panah kanan 6x6 garis 1,6 sesudah label, jarak 5, warna label; tidak ikut dihitung saat menengahkan label. `opens = Sheet` = panah bawah.
- Sedang diketik (`typed`, `hasCursor`; di snapshot kursor tidak digambar): kosong = `0` dan Rp warna on4. Kursor 2,5 x 0,8em, r 2, on, 6,5 di kanan angka, tidak ikut lebar, kedip 1,1 s tanpa memudar. Digit baru: muncul dari 0,22em bawah + alfa .22 s ez, barisan bergeser ke tengah baru .26 s ez.
- Hide saldo: Rp tetap, angkanya `HiddenDots` dinaikkan .21em. Selain `Sheet`: `Modifier.heroEdge()` (KitPage.kt) di angkanya, untuk angka mini di bilah.
- Gagal dimuat (`isFailed`): garis on3 0,52 x 0,075 em di tempat angka, tanpa Rp.
- TalkBack: satu simpul "Total saldo, Rp 12.450.000". Label bukan heading.

## Segmented(items, selected, onSelect)  2.0: ConnectedChoice.kt
Tinggi 48, padding 4, r 24, sf. Penanda: tinggi 40, r 20, paper (gelap #39393d), garis .5 edge + bayangan 0 1 3 hitam 8%; pindah .34 s ez. Teks 14,5sp w600, terpilih on, lain on2 (.2 s), maks `cap`% W: 5; 4,2 di form Transaksi, Template, Langganan, Budget, di tipe satu transaksi, dan Import; 6,2 di Utang. Lebar bagian selalu sama. Mati: teks on3, tanpa penanda. Role.Tab.

## KitTile, PlainTile  2.0: IconCircle.kt, ItemIcon.kt
42x42, r 12, ikon 55% (23). Ikon Phosphor Fill (06).
| Jenis | Latar / ikon |
|---|---|
| Kategori, transfer, tanpa kategori | tb / on; `isQuiet` (cekungan koin kosong): on2 |
| Akun | warna akun / putih untuk warna merek dan Tunai; warna pilihan pengguna: `inkOn` |
| Layanan dikenal (langganan) | tb, logo 58% (logo lebar 78%); logo gelap di mode gelap: latar #f4f4f5 |
| Layanan lain | ikon menurut nama (06), lalu ikon kategorinya, tanpa kategori huruf pertama |
| Huruf (orang, mata uang) | tb / on, 19/1 w600 tanpa skala huruf (popup 26) |
| PlainTile (menu, Setting, tambah) | sf / on |
Popup: 60, r 18. Di dalam lembar gelap sf dan tb = #2b2b2f. Tanpa kategori = ikon tanda tanya. contentDescription kosong: nama ada di teks.

## KitRow(title, tile?, subtitle?, value?, subvalue?, opens)  2.0: GroupedList.kt
Tinggi min 62 (`minHeight`; Setting dan sejenisnya 56), padding tegak 9, jarak 14. Latar tekan melebar 10 ke kiri-kanan, r 18.
- Judul 16sp w600 ls -.02em, tinggi 20, maks 2 baris. Keterangan 13,5sp on2, 1 di bawahnya, maks 2 baris seimbang. Dua warna dalam satu keterangan: `subtitle: AnnotatedString`, bagian on w500 (`SpanStyle`).
- Kanan: nilai 16sp w500 ls -.025em, 1 baris, tidak pernah terpotong; keterangan 13,5sp on2 1 baris. Kiri mengalah (weight 1).
- `isValueQuiet`: nilai on2 (Setting). `isValueStrong`: nilai on w600 (Gagal, Folder hilang). `end`: centang, pegangan, x, tombol bulat.
- Panah 18 on4, jarak 8, hanya untuk baris yang membuka halaman atau lembar lain di menu (`opens`).
- Terpilih (`selected`: Kategori Insight, tablet): latar tekan menetap, .3 s ez.
- **Mode besar**: nilai turun ke baris sendiri di bawah nama, mulai di x 56 (0 tanpa ubin): nilai di kiri, keterangannya di kanan; panah tetap di tengah kanan. Judul dan keterangan maks 3 baris.
- Mati (`enabled = false`): seluruh baris alfa .4, juga sakelarnya, tidak bisa diketuk. `isDimmed` (Setting, App lock): judul dan nilai on3, tanpa alfa. Memuat: Skeleton (02).

## TxRow(tx, place, actions)  2.0: TransactionCard.kt, Transactions.kt
KitRow, tanpa panah. Ketuk = detail (`tx-<id>`); tahan 380 ms = HoldMenu.
| Keadaan | Judul | Keterangan | Nilai | Keterangan nilai |
|---|---|---|---|---|
| Pengeluaran | nama | kategori | −28.000 | akun |
| Pemasukan | nama | kategori | +10.000.000 | akun |
| Tanpa nama, atau nama = kategori | kategori | - | sama | akun |
| Tanpa kategori | nama, atau "Tanpa kategori" | "Tanpa kategori" bila ada nama | sama | akun |
| Transfer, daftar umum | nama; kosong: "Transfer" | BCA ke GoPay | 500.000 tanpa tanda | - |
| Transfer, halaman akun asal | sama | sama | −500.000 | - |
| Transfer, halaman akun tujuan | sama | sama | +500.000 (jumlah diterima, mata uang akun itu) | - |
| Transfer beda mata uang | sama | sama | jumlah asal 835.000 | jumlah tujuan USD 50,00 |
| Akun asing | sama | sama | −USD 2,99 (kode sesudah tanda) | akun |
| Halaman akun | sama | sama | sama | kosong: nama akun tidak diulang |
| Akun sudah dihapus | sama | transfer: "Akun lama" | sama | kosong |
| Jumlah 0 | sama | sama | 0 tanpa tanda | akun |
| Halaman kategori | sama | kosong: kategori tidak diulang | sama | akun |
`TxPlace`: Anywhere = daftar umum, Account(id), Category. Ubin transfer = panah bolak-balik. Punya kategori dan namanya memuat "kopi" = ikon kopi. "Label akun berwarna" (Fitur ekstra) nyala: titik 9 warna akun, garis .5 hitam 25%, jarak 6 sebelum nama akun.
`words` (Cari): teks yang memuat salah satunya = bagian cocok on, sisanya on2; teks lain dan tebalnya tetap.
Urut: tanggal turun, lalu jam turun. TalkBack: "Warung Bu Sri, Makan, minus 28.000 rupiah, GoPay".

## DayHeader(title, value?, end?, onClick?)  2.0: HistoryDateDivider.kt
Tinggi min 32, atas 30, bawah 6. Judul 19sp w600 ls -.03em, heading. Kanan 14sp on2 1 baris.
- "Hari ini", "Kemarin", "Senin, 21 Des": `kitDay` (01).
- Total = masuk - keluar hari itu dalam mata uang utama, transfer tidak dihitung (halaman akun: dihitung). Tampil hanya kalau ada 2 baris atau lebih yang dihitung dan hasilnya bukan 0 (di struk Laporan 0 tetap ditulis: laporan.md). Bertanda.
- Mode besar: total boleh turun ke baris kedua.

## DetailRow(label, value?, onClick)  (rinci)
Tinggi min 54, padding tegak 9, jarak 14. Label 16sp w500 on2, nilai 16sp w500 on rata kanan, boleh banyak baris (uang tidak dipatah). Belum diisi = "Tambah" on2. Tanpa panah. Mode besar: nilai turun ke bawah label, tetap rata kanan. Di form Transaksi baru catatan 1 baris elipsis.

## SwitchRow(title, checked, onChange)  2.0: WalletSwitch.kt
KitRow, tinggi min 56 (form 54, judul w500 on2: `isQuiet`). Sakelar 50x30 r 15: nyala pri, mati on4. Tombol 24 putih (nyala: onpri), tepi 3, bayangan 0 1 3 hitam 20%, geser 20 .28 s ez. Tetap di kanan, tengah tegak, juga di mode besar: judulnya yang membungkus. Seluruh baris = Role.Switch.

## KitButton, KitPill  2.0: WalletButton.kt, WalletChip.kt
| | Tinggi | Bentuk | Teks | Warna |
|---|---|---|---|---|
| Utama | 54 | r 27, lebar penuh | 16sp w600 tengah | pri/onpri |
| Alt | 54 (52 kalau berdua) | sama | sama | sf/on; di popup dan lembar berdua: on 7% (gelap 12%) |
| Mati | 54 | sama | sama | sf/on3 |
| Pill | 36, sentuh 48 | r 18, padding 14/10 (tanpa ikon 16/16) | 14sp w600 | sf/on; ikon 16 on2, jarak 4 |
| Pill Big: nama cepat, isian cepat, tag | 44 | r 22, padding 16 (tag 18) | 15sp w600 | terpilih pri/onpri |
| Pill Choice: Filter, Awal bulan | 44 | r 22, padding 17 | 14,5sp w600 | terpilih pri/onpri, .18 s |
Tombol ditekan: skala .97, .2 s easeTap. Berdua: dua kolom sama, jarak 8, kiri alt. Lebar >= 600: maks 360 di tengah. Simpan di form TIDAK dimatikan: lihat MissingField (04). Tombol mati hanya: Pakai tanpa tanggal, Hapus semua tanpa pilihan, panah ujung.
Teks tombol tidak pernah dua baris; huruf besar: tumbuh, padding turun ke 10.

## ChartScrub (`rememberChartScrub`, `Modifier.chartScrub`)  2.0: HoldToRead.kt (diganti)
Pembaca nilai grafik, tanpa menahan.
- Ketuk = baca di titik itu. Geser mendatar >= 6 = mulai baca, ikut jari; tegak > 8 dan lebih besar dari mendatar = gulir biasa.
- `x` 0..1 dari tepi grafik, dibulatkan ke titik data terdekat. BigNumber dan label diganti di tempat.
- Nilai TETAP sesudah jari diangkat, sampai layar disentuh di luar grafik; lalu kembali ke keadaan biasa. Selama membaca, geser antar bagian mati.
- Getar SegmentTick saat pindah titik. TalkBack: `progressBarRangeInfo` + `setProgress`, dibacakan "14 Des, 2.150.000".

## DraftGuard (`rememberDraftGuard(isChanged, onLeave, title)`)  2.0: tidak ada
Form menyimpan salinan isian saat dibuka. Kembali dengan isian berubah = ConfirmPopup: PlainTile pensil, "Buang isian ini?" (Transaksi baru: "Buang transaksi ini?"), "Belum disimpan.", kiri "Lanjut isi", kanan "Buang". Isian sama = langsung kembali. Pergi ke halaman lain untuk membuat kategori/akun lalu pulang: isian dan acuan perubahannya tetap. Ketukan di popup luar = Lanjut isi. Isian dan salinannya di `rememberSaveable` di layar, sama di semua form; hanya EditTransactionScreen dan EditPlannedScreen (2.0) menyimpannya di ViewModel. Jangan `SavedStateHandle`: ia milik activity, jadi isian satu form muncul di form lain. Proses mati = hilang.

## Beres kalau
1. −123.456.789.012 muat di 360 dp huruf 1,3x, label tidak bergeser dari letak angka pendek.
2. Semua baris tabel TxRow lolos uji screenshot terang dan gelap, juga di 1,3x dan 1,6x.
3. Nilai uang tidak pernah terpotong; yang dielipsis hanya nama.
4. Ganti segmen atau periode: tidak ada benda lain yang berpindah.
5. Lepas jari dari grafik: nilai tetap; sentuh luar: kembali.
