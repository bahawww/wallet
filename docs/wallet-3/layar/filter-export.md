# Filter dan Export (dipakai Laporan, Kategori, Tren)
Gambar: filter-l, -d, -k (360 dp, 1,3x), -isi-l, -insight-l (Kategori dan Tren), -jumlah-l/d/k, -kalkulator-l, -kata-l, -tag-d, -tag-k; export-jenis-l, -jalan-l, -jadi-l/d/k, -gagal-l; **BARU**: baru/export-pdf.
2.0: `feature/reports/` FilterSheet.kt DIGANTI | FilterPart.kt (toDraft, toFilter, parts, toggled), ReportFilter, event OnDraft, OnApplyDraft, OnTagSearch, OnExport DIPAKAI TERUS | ExportCsvUseCase tetap.
Letak kode: semuanya di `kit/filter` (shared/ui/core), tanpa ViewModel, supaya tiga halaman Insight dan Setting (Backup, Export CSV) memakai yang sama: `FilterSheet`, `FilterChips`, `FilePopup`, `FileExporter`, `PdfReport`; tanda tangan di kode/kit-kerangka/filter/.

## 1. Lembar Filter (Laporan)
KitSheet setinggi isi (data uji 815), paling tinggi layar - 60, judul "Filter", kanan "Hapus semua". Isi menggulir, tombol bawah diam.
| Bagian | Isi | Filter 2.0 |
|---|---|---|
| Tipe | Pengeluaran, Pemasukan, Transfer | trnTypes |
| Kategori | semua kategori urutan pengguna (Pengeluaran lalu Pemasukan, `categories.type`), terakhir "Tanpa kategori" | categories |
| Akun | semua akun urutan pengguna, juga yang tidak ikut total | accounts |
| Periode | baris, nilai = nama periode | period |
| Jumlah | baris: "Semua", "Dari 50.000", "Sampai 200.000", "50.000 sampai 200.000" | minAmount, maxAmount |
| Kata | baris: "Semua" atau "kopi, warung, tanpa kantor" | includeKeywords, excludeKeywords |
| Tag | baris: "Semua" atau "#Kuliah, tanpa #Kerja". Tidak ada kalau belum punya tag | includedTags, excludedTags |
| Hitung transfer | sakelar. Mati (seluruh baris alfa .4, sakelarnya ikut) kalau Tipe dipilih tanpa Transfer; nilainya tetap diingat | countsTransfers |

Ukuran: judul bagian 14 w500 on2, bawah 10; antar bagian 20. Pilihan: KitPill `Choice` (`isToggle`), jarak 8, membungkus, tanpa centang. Baris: min 52, atas 14 dari Akun; label 16 w500 on2; nilai rata kanan on ("Semua" on2), 1 baris elipsis; `kit_right` 18 on4, jarak 8. "Hapus semua" 14,5 w600 on2, 44, tidak ada (tempatnya kosong) selama tidak ada pilihan.
**Tombol bawah** menghitung sambil dipilih (tunda 120 ms, angka lama tetap sampai yang baru siap): "Lihat 28 transaksi"; 0 transaksi tapi ada terjadwal: "Lihat 2 terjadwal"; tidak ada: "Nggak ketemu", mati (sf, teks on2).

### Bagian dalam (Jumlah, Kata, Tag)
Mengganti isi lembar yang sama. Tinggi lembar dikunci setinggi Filter: halaman Filter tetap diukur tanpa ditempatkan, juga kalau lembar dibuka langsung di bagian dalam. Kepala 48: `kit_left` 48 (letak kiri 6), judul, kanan "Hapus" (hanya bagian ini). Tombol "Lihat n" sama dan langsung memakai semuanya. Isi masuk x 18 (balik: dari -18) + alfa, 260 ms ease; kembali ke Filter = gulir semula.
| Bagian | Susunan dan aturan |
|---|---|
| Jumlah | Dua kotak sama lebar, jarak 8, r 18, sf, padding 14/16: "Dari" / "Sampai" 14 on2, angka 21 kb w600 (tinggi 28 kb), kosong "Bebas" on2; aktif garis dalam 1,5 on. Angka panjang mengecil sampai .68 lalu menggulir ke ujung kanan, tepi kiri memudar 22. Keypad di bawah (04; tinggi tombol 54, jendela 700-849 = 48, di bawahnya menurut 04), kalkulator di kanan "Hapus", tanpa "Pakai" (`hasUse = false`): tiap hasil sah langsung masuk kotak, minus = 0. Isian = `report.from` / `to`: pindah kotak `set(nilainya)`, "Hapus" `press(Clear)`. Ketuk kotak = pindah; digit pertama mengganti. Dibuka di Dari, atau Sampai kalau hanya itu yang terisi |
| Kata | "Ada kata" lalu "Tanpa kata", jarak 20: kotak teks 56 maks 24 huruf, `kit_plus` 48 di kanan dalam; di bawahnya (12) pill 36 dengan `kit_x`. Enter atau plus = tambah, fokus tetap. Yang masih terketik ikut saat "Lihat n" |
| Tag | "Ada tag" lalu "Tanpa tag", pilihan bertanda #. Lebih dari 8 tag: kotak "Cari tag" di atas (18), menyaring keduanya. Memilih di satu kelompok melepasnya di yang lain; kata sama |

### Aturan cocok (dan antar bagian, atau di dalam bagian)
- Jumlah: nilai mutlak dalam mata uang utama setelah dibulatkan ke desimalnya, batas ikut. 0 = tanpa batas. Dari > Sampai: ditukar saat dipakai. Bukan rupiah: angka memakai simbol (`$50,50`).
- Kata: huruf kecil semua, dirapikan, dicari di nama dan catatan. Cukup satu "Ada kata"; tidak boleh satu pun "Tanpa kata".
- Tag: cukup satu "Ada tag"; tidak boleh satu pun "Tanpa tag".
- Akun: transfer cocok kalau asal ATAU tujuannya dipilih. Kategori: begitu ada yang dipilih, transfer tanpa kategori hilang. Kategori yang sudah dihapus = "Tanpa kategori".
- Terjadwal ikut disaring dengan aturan yang sama.
- Semua pilihan satu bagian dipilih = tanpa filter: tidak jadi chip. Berlaku di hitungan tombol dan saat dipakai; di lembar yang terbuka semuanya tetap menyala.
- Kategori atau akun dihapus: lepas dari filter (`refreshed` 2.0). Tag dihapus: tetap, bernama "Tag dihapus".

| Sentuhan | Akibat |
|---|---|
| Lihat n | pakai, tutup, struk baru |
| Tutup dengan cara lain | pilihan yang belum dipakai dibuang (pengecualian dari aturan draf 04) |
| Hapus semua | kosong, Hitung transfer mati, periode tetap, lembar tetap terbuka |
| Periode | PeriodSheet mengganti lembar. Periode langsung dipakai Laporan; memilih atau menutupnya = balik ke Filter dengan pilihan utuh dan hitungan baru |
| Kembali di bagian dalam | ke Filter |

Chip di halaman: teks sama dengan pilihannya; "Dari 50.000", "Sampai 200.000", "kopi", "Tanpa kantor", "#Kuliah", "Tanpa #Kerja", "Transfer dihitung". Hide saldo: "Dari ••••••"; di dalam lembar angka batas tetap terbaca.

## 2. Lembar Filter (Kategori dan Tren)
Lembar yang sama (ukuran, "Hapus semua") tapi hanya Kategori (tipe pengeluaran + "Tanpa kategori") dan Akun (semua, juga di luar total); tinggi ikut isi; tombol "Pakai" tidak pernah mati. Kosong = semua; semua dipilih = kosong. Satu pilihan dipakai bersama Kategori dan Tren, TIDAK dengan Laporan; hidup selama proses aplikasi, tidak disimpan. Chip dan letaknya sama dengan Laporan. Dipakai atau chip dilepas = kategori yang sedang dipilih di koin lepas.

## 3. Export
`kit_export` = ListSheet "Export": File CSV, File PDF, Backup lengkap. Alur:
1. Pilih jenis. Isinya (tabel di bawah) kosong: toast "Belum ada transaksi", berhenti. Hanya ada terjadwal: CSV jalan, PDF toast.
2. Pemilih file Android (`ACTION_CREATE_DOCUMENT`), nama terisi. Batal di sana = tidak terjadi apa-apa.
3. FilePopup, sampai selesai.

| Jenis | Isi | Nama (jam lokal, `yyyyMMdd-HHmm`) | MIME |
|---|---|---|---|
| CSV | yang lolos filter dan periode halaman itu, termasuk terjadwal (kolom dueDate); format 2.0 tidak diubah | `WalletReport_20261224-1720.csv` | text/csv |
| PDF | yang lolos dan sudah terjadi, tanpa terjadwal | `WalletReport_...pdf` | application/pdf |
| Backup lengkap | semua data, mengabaikan filter (`BackupDataUseCase`) | `WalletBackup_...zip` | application/zip |

Kategori dan Tren: periode bersama + kategori + akun, semua tipe. Laporan: semua filternya. Hide saldo tidak menutup isi file.

### FilePopup
Kerangka ConfirmPopup (02): `MiniPrinter` 168x136, atas 28, bawah 20; judul 21; keterangan 15 on2 (maks 4,7% lebar layar); dua tombol 52. Tinggi SAMA di semua tahap: sisakan tempat keterangan terpanjang.
| Tahap | Judul | Keterangan | Kiri | Kanan |
|---|---|---|---|---|
| Jalan | Lagi disimpan | nama file | Batal | Bagikan (mati) |
| Jadi | File jadi | nama file | Tutup | Bagikan |
| Gagal, memori penuh (`ErrnoException` ENOSPC di rantai sebab) | Export gagal / Backup gagal | Memori HP penuh, hapus file lama dulu | Batal | Coba lagi |
| Gagal, sebab lain | sama | Coba simpan ke folder lain | Batal | Coba lagi |
- Nama file = nama sebenarnya dari pemilih (`OpenableColumns.DISPLAY_NAME`), membungkus, tidak dielipsis.
- Kertas keluar 1500 ms Run; `FileExporter` menahan `Done` sampai 1500 ms sejak mulai menulis (Batal sebelum itu tetap menghapus file). Snapshot: Jalan hidden .34, Gagal .72. File belum selesai di 1500 ms: kertas diam di hidden .08, lalu turun habis. Gagal: berhenti di tempat, sebelum bergerak .72.
- Ketuk luar atau kembali = tombol kiri. Batal saat jalan: coroutine dibatalkan, file yang setengah jadi dihapus (`DocumentsContract.deleteDocument`).
- Coba lagi: memori penuh = tulis ulang ke tempat sama; sebab lain = pemilih file lagi.
- Bagikan: popup tutup, lalu lembar bagikan BAWAAN Android (`shareFile(uri, mime)`). Tanpa toast sesudahnya.
- Judul: liveRegion Polite, gagal Assertive. Fokus awal di judul. Printer tidak dibaca. Gerak mati: kertas langsung keluar.

### Isi PDF (baru/export-pdf, kertas selalu putih)
`android.graphics.pdf.PdfDocument`, A4 595x842 pt, sisi 48, isi dari y 44 sampai paling bawah 794. Font Inter dari `res/font` (500, 600, `tnum`), tinta #111112, kedua #68686E. Ukuran di bawah: huruf/baris.
- Kepala halaman 1, tinggi 42, jarak bawah 22. Kanan: "Rp +5.740.000" 22/28 w600, di bawahnya labelnya 10/14 kedua. Angka dan label = tabel Hitungan laporan.md, juga dari Kategori dan Tren. Kiri: nama periode 22/28 w600, rata bawah (sejajar label). Ada filter: nama periode naik, di bawahnya sebaris dengan label satu baris 10/14 kedua: teks semua chip dipisah koma, elipsis 24 sebelum label.
- Kolom: tanggal 52, nama (sisa, 167), kategori 104, akun 92, jumlah 84 rata kanan; 10/14 w500, padding baris 4 atas bawah (baris 22). Tanggal, kategori, akun warna kedua. Tanggal "24 Des" hanya di baris pertama hari itu dan baris pertama tiap halaman; tahun ditulis menurut `kitDate`. Kategori transfer = "Transfer", akunnya "BCA ke GoPay". Tanpa kategori = kosong. Kategori dan akun: 1 baris elipsis, berhenti 8 sebelum kolom berikutnya. Nama membungkus. Catatan dan tag 9/13 kedua di bawah nama, selebar nama sampai akun. Tanda = aturan baris Laporan. Mata uang lain: jumlah asli, di bawahnya 9/13 kedua nilai mata uang utama.
- Akhir: jarak 8, garis putus 1 #B4B4BA (3/2), jarak 8, Pemasukan dan Pengeluaran 10/14 kedua (baris 20), lalu baris akhir 13/18 w600 (baris 24): label kiri, angka kanan dengan Rp. Hanya satu arah = baris akhir saja.
- Pindah halaman: baris atau blok akhir yang bawahnya lewat 794 pindah utuh. Kaki kanan bawah tiap halaman: "1 / 2" 9 kedua, bawahnya 30 dari tepi.
- **Uji**: `pdfPages(report, lebarTeks): List<PdfPage>` murni (teks, letak, ukuran), diuji di JVM: data uji Desember, baris pertama bercatatan = 30 dan 18 baris, baris terakhir halaman 1 berakhir di 781, garis putus halaman 2 di 448; blok akhir yang tidak muat pindah utuh. `drawPdfPage(canvas, page)` menggambar ke `android.graphics.Canvas` biasa, dipakai PdfDocument dan snapshot: `shot("export-pdf", KitFrame.L, floating = null, width = 1206, height = 842)`, dua halaman berdampingan skala penuh, halaman 2 mulai x 611,3, celah #808080; bandingkan sendiri dengan `python3 alat/banding.py <snapshot> gambar/baru/export-pdf.webp hasil.png`. Sekali di HP: buka file aslinya, bobot 600 tampak tebal.

## Keadaan
| Keadaan | Yang berubah |
|---|---|
| Banyak kategori atau tag | menggulir; tidak ada "lihat semua" |
| Nama kategori/akun panjang | pilihan maks selebar isi, 1 baris elipsis |
| 360 dp, 1,3x | pilihan membungkus; baris Periode dst di bawah gulungan; Jumlah: tombol angka 48 |
| Keyboard terbuka (Kata, Cari tag) | tombol bawah naik di atasnya, lembar tidak berubah tinggi |
| Memuat hitungan | tombol tetap menulis angka lama |

## Aksesibilitas
Pilihan: Role.Checkbox, dikelompokkan dengan judul bagiannya; tag dibaca "Ada tag, Kuliah". Kepala: "Kembali ke Filter". Kotak jumlah: "Dari, 50.000". Plus: "Tambah, Ada kata". Hitungan tombol: liveRegion Polite, tunda 600 ms.

## Data
Sudah ada di 2.0: semua medan ReportFilter, `matches`, `foundTags`, `exportCsvUseCase.exportToFile(uri, exportScope)`.
Dari tahap 1 (08 butir 10): `FilterTransactions`, `InsightFilterStore`, `RootScreen.createDocument(name, mime, onResult: (Uri?) -> Unit)`, `RootScreen.shareFile(uri, mime)`.
Kamu buat (tanpa kolom database):
- `ReportFilter.toTransactionFilter()` dan kebalikannya `ReportFilter.with(TransactionFilter)` di feature/reports (pekerja Laporan): id, rentang tanggal, jumlah, kata, tag. Untuk lembar: draf apa adanya. Untuk hitungan, laporan, CSV, PDF: sesudah `toDraft`, jadi semua dipilih = kosong. "Tanpa kategori" = null, bukan id acak `unSpecifiedCategory` 2.0. Draf 2.0 (`toDraft`, `toFilter`, `parts`, `toggled`) tetap di ViewModel. Penyaring 2.0 di ReportViewModel diganti `FilterTransactions`, hitungan lembar memakai `from`.
- `ReportPdfUseCase(filter: TransactionFilter, period: String, chips: List<String>, countsTransfers: Boolean = false): PdfReport?` (@Inject, publik, feature/reports; pekerjaan PERTAMA pekerja Laporan): baris, label, angka, dan jumlah akhir menurut "Isi PDF" dan Hitungan laporan.md; null = tidak ada yang sudah terjadi. `chips` = teks chip dengan angka asli walau Hide saldo (`kitAmount`). Teksnya lewat `ContextCompat.getContextForLanguage(context)` (androidx.core), supaya ikut bahasa aplikasi. Dipakai juga feature/analysis.
- `matches` 2.0 menjumlah semua (pekerja Laporan): pecah jadi `matches` (`happened`) dan `matchesPlanned` (belum dibayar).
- `FileExporter`: `start` membuka pemilih (null = tidak terjadi apa-apa), `close()` = tombol kiri di semua tahap (jalan = batalkan dan hapus file), `job` null = popup tertutup. `root` = `LocalContext.current as RootScreen`, dikirim layar lewat event, tidak disimpan. ViewModel tiap layar memilikinya (viewModelScope, tahan putar layar) dan hanya memberi `write`: CSV `exportCsvUseCase`, PDF `writePdf`, Backup `BackupDataUseCase`. `Either.Left(failure)` dari 2.0: lempar `failure.e`, supaya sebabnya terbaca.
- `PdfReport.kt`: bentuk data sudah ada (semuanya teks jadi); tulis `pdfPages`, `drawPdfPage`, dan `writePdf(context, report, uri)` lewat `contentResolver.openOutputStream(uri, "wt")` di IO.

## Beres kalau
1. Tiap medan ReportFilter bisa diisi, jadi chip (kecuali periode), dan dilepas; `FilterPartTest` 2.0 tetap lolos.
2. Dari 100.000 Sampai 50.000 dipakai sebagai 50.000 sampai 100.000. Dari 50.000 di Desember: "Lihat 27 transaksi"; Sampai 200.000 ditambah: 18.
3. Pindah Filter, Jumlah, Kata, Tag: tepi atas lembar dan tombol bawah tidak bergeser satu piksel pun.
4. Filter Makan + BCA di Kategori: 778.000, sama di Tren, Laporan tetap tanpa filter.
5. FilePopup sama tinggi di empat tahap. Batal saat jalan tidak meninggalkan file.
6. CSV hasil 3.0 dengan data sama byte demi byte dengan 2.0; PDF 48 transaksi = 2 halaman dan total di PDF = angka besar di layar.
