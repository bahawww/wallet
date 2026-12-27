# Import data (S.impor, S.imporcara, S.imporcek, S.imporhasil)
Gambar: import-l, import-d, import-k, import-urung-l, import-salah-file-l; import-cara-l, -d, -k; import-cek-l, -d, -k, import-cek-penuh-l, import-belum-l, import-kolom-jumlah-l, -tanggal-l, -tipe-l, -akun-d; import-jalan-l, -d; import-hasil-l, -d, -k, import-baru-l, import-hasil-lewat-l, -buruk-l, import-batalin-l, import-sebagian-l, import-galat-l, -d; Balikin backup: restore-l, restore-d, restore-cek-l, restore-tanya-l, restore-jalan-d, restore-hasil-l, restore-batalin-l, restore-galat-l. Isi file di state uji: baca dari gambarnya
2.0: feature/import-data semua UI (`flow/**`, `ImportScreen.kt`, `CSVScreen.kt`) DIGANTI | `ImportViewModel`, `CSVViewModel`, `CSVImporterV2`, `CSVImporter`, `CSVMapper`, `CSVNormalizer`, `ImportType`, `ParseFields` DIPAKAI | `ImportScreen(launchedFromOnboarding, restoreBackup)`; `CSVScreen` dilebur: kamu juga menghapus barisnya di Screens.kt dan IvyNavGraph.kt (nama `ImportCSVScreen` tetap). Semua polos
Backup ZIP/JSON memakai layar yang sama: bedanya di backup.md "Balikin backup".

## Langkah
Satu Screen, langkah di state ViewModel: `AnimatedContent` + `KitMove.transform` (Push, Pop; berhasil ke Hasil: Melt), gulir diingat per langkah. Kembali lewat `nav.onBackPressed`; pratinjau EdgeBack hanya di langkah pertama.
Kembali: dari Cek ke Cara (File CSV: ke Pilih sumber), dari Cara ke Pilih sumber (Balikin backup dari Setting atau intro: ke asal), hasil gagal ke langkah sebelumnya, hasil berhasil ke asal (Lainnya atau Setting, semua langkah dibuang; dari intro: tanpa tombol Kembali, kembali ditelan). "Atur sendiri" dari hasil berhasil lalu Kembali = Hasil lagi.

## 1. Pilih sumber (S.impor)
KitBar "Import data". KitRow dengan panah: "File CSV" `kit_import`, "Backup Wallet" `kit_shield`. Kalau ada import yang masih bisa dibatalin: "Batalin import" (atau "Batalin backup") `kit_undo`, nilai jumlahnya, tanpa panah.
DayHeader "Aplikasi lain", ubin sf dengan huruf pertama 19 w600 (bukan logo), urutan dan nama persis:
| Nama | ImportType | Langkah | Baris artikel |
|---|---|---|---|
| Money Manager | MONEY_MANAGER | "Export ke Excel"; "Ubah XLS ke CSV" / "Kalau nama filenya nggak berakhiran .xls, tambahin dulu." | "Konverter XLS ke CSV" |
| Wallet by BudgetBakers | WALLET_BY_BUDGET_BAKERS | "Export ke CSV" | "Cara export" |
| Spendee | SPENDEE | "Export ke CSV"; "Cek email, termasuk folder Spam"; "Download semua file transactions_export" / "Satu file per mata uang, import satu-satu." | "Cara export" |
| Monefy | MONEFY | "Export ke file" / "Karakter UTF-8, desimal titik, pemisah koma." | - |
| 1Money, Bluecoins Finance, Money Manager (KTW) | ONE_MONEY, BLUE_COINS, KTW_MONEY_MANAGER | "Export ke CSV" | - |
| Fortune City | FORTUNE_CITY | "Export ke CSV" | "Cara export" |
| Financisto | FINANCISTO | "Export ke CSV" / "Opsi standar, header ikut." | - |
Langkah terakhir selalu "Pilih file CSV". Alamat artikel dan konverter = yang sudah ada di `flow/instructions/*.kt`, Play Store = `ImportType.appId()`.

## 2. Cara (S.imporcara)
- Padding 14/26, tengah: ubin 72 r 21 sf, huruf 31 (backup: ikon 55%); 14 di bawah nama 24sb w600 ls -.04em.
- Kertas r 22 `lift` padding 8/20 (lebar layar <= 380: 6/16). Langkah: padding tegak 15, garis ln di antaranya, kolom nomor 12 + 16k w600 on2, judul row 1,32, rincian 14,5sp on2 4 di bawahnya.
- 16 di bawah: KitRow 54 tanpa ubin, panah: baris artikel, "Buka di Play Store" (`openGooglePlayAppPage` 2.0).
- Tombol bawah 54 (inset nav + 16) "Pilih file". Fade 130.
"File CSV" di layar 1 melewati layar ini: langsung pemilih file.

## 3. Cek (S.imporcek)
1. BigNumber jumlah baris (tanpa Rp), label "baris". Pill nama file + `kit_down`, naik 12 ke padding label, 20 di bawahnya; ketuk = ganti file.
2. Kertas r 16 `lift`: judul kolom + 5 baris pertama. 14sp, sel padding 6/12, tinggi min 24 + 15k, lebar maks 134k (dengan padding), dua baris dibagi rata (`LineBreak.Heading`), tabel minimal selebar kertas, garis ln, kepala paper2 13sp on2. Rata kanan (kepalanya juga): kolom yang isinya angka bertitik atau berkoma ("28.000"; "0412" tetap kiri). Menggulir mendatar; tepi yang masih ada isinya memudar maks 40. "Wajib" 26 di bawah kertas.
3. DetailRow, nilai = nama kolom di file, "Tanda minus", atau nama akun (Satu akun):
| DayHeader | Baris |
|---|---|
| Wajib | Jumlah, Tipe, Tanggal, Akun |
| Transfer | Ke akun, Jumlah diterima, Mata uang tujuan |
| Opsional | Nama, Kategori, Catatan, Mata uang akun |
Wajib belum cocok: `KitRow(isQuiet = true, minHeight = 54.dp, end = chip)`, chip "Pilih kolomnya" (sf r 14, padding 4/11, w600, .88em). Lainnya kosong: "Nggak ada" on2.
4. Tombol "Import". Selalu bisa diketuk: ada yang belum cocok = gulir ke baris itu dan buka lembarnya.

### Lembar satu isian
Judul = nama baris. Baris 52: nama kolom, contoh isi pertama 15sp on2 di kanan (maks 56%, 2 baris), centang di tempat 24. Opsional: "Nggak ada" paling atas. Ketuk = pilih; langsung tutup, kecuali yang punya setelan di bawah (ditutup "Oke"; setelan 14 di bawah daftar, tombol 14 di bawahnya).
| Isian | Setelan bawah |
|---|---|
| Jumlah, Jumlah diterima | Segmented ÷100, ÷10, Asli, ×10, ×100 (teks maks 4,2% W). Contoh kolom terpilih ikut berubah |
| Tanggal | Segmented "Hari dulu", "Bulan dulu". Contoh kolom terpilih = hasil baca ("24 Des") |
| Tipe | Pilihan tambahan "Tanda minus" paling atas. Tiga baris 50 dengan garis ln di antaranya: Pemasukan, Pengeluaran, Transfer (on2, fokus on); kotak kata tanpa latar, rata kanan, on, maks 20, placeholder "Isi kolomnya" on2; jumlah baris yang terbaca sebagai tipe itu, on2, min 24 rata kanan, 0 = kosong. Kolom belum dipilih: alfa .35, mati |
| Akun | DayHeader "Satu akun" + semua akun (KitTile, baris 60, centang): satu file untuk satu akun (menggantikan kolom) |
Sesudah tutup: kolom itu berlatar sel di kertas dan digulir ke tengah.

## 4. Berjalan
Bar Kembali alfa .25 dan mati (`left` = ikon `kit_left` on di kotak 48, bukan BarIcon), kembali ditelan. Gulir ke 0. Pill dan DetailRow hilang (tempatnya tetap), kertas alfa .45, tombol diganti garis 200x3 r 2. Angka besar menghitung `N x progres` dari 0; baca = 0 sampai .5, tulis = .5 sampai 1. Selesai: garis penuh 260 ms, lalu Hasil (Melt; angka besar letaknya sama di kedua langkah, tanpa SharedFly).

## 5. Hasil (S.imporhasil)
| Hasil | Bar | Isi | Tombol |
|---|---|---|---|
| Biasa | Import data | jumlah masuk, "transaksi di-import"; DetailRow Akun baru, Kategori baru, Di-skip, Nggak kebaca (0 = hilang); "Kolom" / "Atur sendiri" kalau ada yang nggak kebaca; 18 di bawah KitRow tanpa ubin, on2, "Batalin import" | Lihat transaksi |
| Kurang dari separuh terbaca | Import gagal | jumlah terbaca, "dari 50 baris, sisanya tanpa jumlah"; Nggak kebaca; Kolom. TIDAK ADA yang disimpan | Pilih file lain |
| Bukan CSV | Import gagal | 120 di bawah: ubin 72 `kit_x` 55%, judul seperti di Cara "File nggak kebaca", 6 di bawahnya 16sp on2 "Itu foto, bukan file CSV" (bukan gambar: "Bukan file CSV") | Pilih file lain |
| Semua sudah ada | Import data | 0, Di-skip 48, tanpa Batalin | Lihat transaksi |
- Sebab di label gagal hanya kalau semuanya sama: "tanpa jumlah", "tanggalnya nggak kebaca", "tanpa tipe", "tanpa akun". Campur: "dari 50 baris".
- DetailRow = KitSheet daftar baris KitRow tanpa panah, tidak bisa diketuk. Akun baru: ubin, nama, saldo. Kategori baru: ubin, nama. Di-skip: TxRow dari baris file dengan isian yang dipakai, ubin kategori bernama sama, keterangan "Udah ada", tanpa nama akun. Nggak kebaca: nomor baris file (42 lebar, on2, tengah), nama (kosong: isi sel pertama yang ada), "Jumlah kosong" / "Tanggal 31/02/2026" / "Tipe nggak dikenal" / "Akun kosong".
- "Atur sendiri" = Cek dengan isian yang sama. Kalau sudah berhasil, import lagi hanya menambah yang belum masuk; sisanya Di-skip.
- "Lihat transaksi" = Beranda, tumpukan kosong: `selectMainTab(HOME)`, `nav.resetBackStack()`, `navigateTo(MainScreen)`. Dari intro: `onboardingViewModel.importFinished(true)`, yang membuka Beranda sendiri: tanpa `nav.back()` sesudahnya. Gagal: tidak dipanggil; Kembali di langkah pertama = `nav.back()`.

## Keadaan lain
| Keadaan | Rupa |
|---|---|
| Foto (`contentResolver.getType` = `image/*`) dipilih lewat "File CSV" | Tidak pindah: toast galat "Itu foto, pilih file CSV" + "Ganti" |
| File lain yang bukan CSV (tidak terbaca, ada karakter NUL, atau kurang dari 3 kolom dengan `,` dan `;`) | Hasil "Bukan CSV" |
| File backup lewat jalur mana pun (`isWalletBackup`) | Cek Balikin backup; sebaliknya CSV di Balikin backup = galatnya |
| File besar, membaca lama | Skeleton di tempat angka dan kertas |
| Aplikasi kosong / dari intro | Lembar Akun tanpa "Satu akun" kalau belum ada akun |
| Hide saldo | Isi file, contoh, dan jumlah baris terbuka; uang di lembar Di-skip dan Akun baru ditutup |
| Nama file panjang | Pill maks selebar isi, elipsis di ujung |
| 0 baris (hanya kepala) | "File nggak kebaca", "Filenya kosong" |

## Batalin import
ConfirmPopup ubin `kit_import`, "Batalin import?", "46 transaksi dihapus lagi.", kiri "Nggak jadi", kanan "Batalin". Sesudahnya langkah Pilih sumber (juga dari Balikin backup) + toast "Udah dibatalin"; Kembali dari sana = ke asal, dari intro ke intro lagi. Berlaku bertumpuk, yang terakhir dulu, sampai proses aplikasi mati.

## Hitungan
- Wajib cocok: Jumlah: >= 1 baris terbaca. Tipe: >= 1 baris cocok Pemasukan atau Pengeluaran; Fortune City dan Financisto cukup kolomnya ada. Tanggal: LEBIH dari separuh baris terbaca. Akun: kolom dipilih, atau satu akun. Dari aplikasi lain dan isian belum diubah: cukup kolomnya ada di file (2.0 membaca lebih banyak bentuk tanggal).
- Terbaca = jumlah > 0, tanggal, tipe, akun semua terbaca, diperiksa urut itu, yang pertama gagal jadi sebabnya. Transfer tanpa akun tujuan = "Akun kosong". `parseDate` ditambah tahun dua angka (`d/M/yy`, `M/d/yy`, juga dengan `-`), dicoba terakhir. Gagal kalau (terbaca + sudah ada) x 2 <= jumlah baris; dihitung per baris file, sebelum transfer Financisto digabung.
- "Tanda minus" = kolom Tipe sama dengan kolom Jumlah: minus Pengeluaran, selain itu Pemasukan. Ubah U+2212 jadi "-" sebelum dibaca.
- Kata penanda: `contains`, tidak peka huruf besar; bawaan Pemasukan, Pengeluaran, Transfer (bahasa aplikasi); dari aplikasi lain income, expense, transfer.
- Sudah ada: kolom ID (2.0); tanpa ID: transaksi dengan akun, akun tujuan, hari, tipe, jumlah, dan nama sama (tanpa beda huruf besar; kosong sama dengan kosong). Dihitung satu lawan satu: dua kopi yang sama di file dan satu di aplikasi = satu dilewati, satu masuk.

## Aksesibilitas
Garis: "Lagi import" + persen. Pill: "Ganti file, sekarang Transaksi-2026.csv". Kertas: "Isi file". Lembar: grup "Kolom Jumlah".

## Data
Ada: baca file (UTF-8 lalu UTF-16, pemisah `,` lalu `;`), semua mapping. Dari tahap 1: `ImportResult` + `failedReasons: List<String>` (seurut `failedRows`; kode "amount", "date", "type", "account", layar yang mengubahnya jadi teks), `duplicates: ImmutableList<CSVRow>`, `createdAccounts`, `createdCategories`, `createdTransactions: List<UUID>`, bawaan kosong; `BackupDataUseCase` (backup.md).
BELUM ADA (tanpa kolom database):
- Satu ViewModel untuk semua langkah: gabung `ImportViewModel` ke `CSVViewModel`. Nama file = `OpenableColumns.DISPLAY_NAME`. Isian tetap saat ganti file kalau nama kolomnya sama (2.0 `orUnmapped`).
- Isian awal dari aplikasi: `CSVMapper.mapping()` ke `ColumnMapping`. Tidak ada kolom tipe (Monefy) = Tanda minus; Fortune City = kolom Kategori.
- Isian TIDAK diubah pengguna: `CSVImporter` 2.0 dengan `RowMapping` aslinya. Tambah `import(rows: List<List<String>>, ...)`: layar mengirim baris yang sudah dibacanya, jadi file ber-`;` juga masuk; yang menerima teks memanggilnya. Diubah: `CSVImporterV2`, dengan aturan 2.0 yang hilang di sana, hanya untuk file aplikasi lain (di File CSV tipe kosong = "Tipe nggak dikenal"): tipe kosong, dan tipe tak dikenal di Fortune City, = Pengeluaran; Financisto: tipe tak dikenal menurut tanda jumlah, lalu daftar transaksinya lewat `RowMapping.joinTransactions` (transfer dua baris jadi satu) sebelum akun tujuan diperiksa.
- Isian awal File CSV: tebak dari nama kolom, sama persis dulu lalu memuat, tidak peka huruf besar, satu kolom satu isian: Jumlah amount, jumlah, nominal, mutasi, nilai; Tipe type, tipe, jenis, d/k; Tanggal date, tanggal, tgl, waktu; Akun account, akun, dompet, wallet; Ke akun "to account", "ke akun", "ke dompet"; Nama title, name, nama, keterangan, uraian; Kategori category, kategori, grup; Catatan note, description, catatan, memo; Mata uang akun currency, "mata uang"; Jumlah diterima "receive amount"; Mata uang tujuan "receive currency". Tidak ketemu = belum dipilih.
- Pengali `÷10` = metadata -10 (2.0). Akun tetap: parameter `fixedAccountId` di `CSVImporterV2`.
- Kedua importer: baca dulu baru tulis. Akun dan kategori baru ditahan di memori sampai putaran tulis, hanya dari baris yang masuk; gagal = berhenti. Tulis = satu `DatabaseTransaction` lewat DAO `Write...Dao`, bukan repository (memonya bisa saling kunci), seperti `BackupDataUseCase.saveToDb`; sesudahnya `invalidateMemo()` akun dan kategori, `dataObserver.post(DataWriteEvent.AllDataChange)`. Batalin sama.
- Batalin: `ImportUndo` (@Singleton di import-data, memori) berisi id itu. Entri yang barangnya sudah tidak ada satu pun (Hapus semua data) dibuang saat S.impor tampil. Hapus transaksinya, lalu akun dan kategori buatan import HANYA kalau tidak dipakai data lain.

## Beres kalau
1. Kesembilan aplikasi: file kecil buatanmu di uji (3 baris menurut kolom `CSVMapper`; 2.0 tidak punya contohnya) memberi transaksi yang sama dengan importer 2.0 (hasilnya dicatat sebelum kamu mengubahnya) kalau isian tidak diubah.
2. File yang sama diimport dua kali: yang kedua 0 masuk, semua Di-skip.
3. File 9 dari 50 terbaca: database tidak berubah sama sekali.
4. Import, Atur sendiri, import lagi, Batalin dua kali: jumlah transaksi, akun, kategori persis semula.
5. Kembali saat berjalan: tidak terjadi apa-apa; layar diputar: import jalan terus.
