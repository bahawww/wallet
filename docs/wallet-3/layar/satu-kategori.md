# Satu kategori (S.katsatu), Kategori baru / Edit (S.katbaru)
Gambar: satu-kategori-l, -d (Hiburan, ada jadwal), -k, -dua-l (Makan + 20 Des "Refund GoFood" +50.000 GoPay), -kosong-l (Kucing), -tanpa-l (20 Des "Parkir" −5.000 Tunai), -transfer-l, -muat-l
Gambar form: kategori-baru-l dan -k (Kesehatan, `kit_cat_first_aid_kit`), -d (belum diisi), -gulir-l (gulir 700), kategori-edit-l, kategori-hapus-l
2.0: feature/transactions/TransactionsScreen.kt cabang kategori (jadi `CategoryPage.kt`; AccountPage.kt sudah ada; sisa UI 2.0 di modul itu dihapus), CategoryModal | TransactionsViewModel, CategoryCreator tetap | TransactionsScreen(categoryId, unspecifiedCategory, transactionType, accountIdFilterList, transactions) | BARU `EditCategoryScreen(categoryId?, type, name)`, form, di feature/categories

# Satu kategori
## Susunan
KitBar: BarTitle = periode (ketuk PeriodSheet), kanan `kit_b_edit` (tidak ada di Tanpa kategori dan Transfer), angka mini. Hanya +, tanpa dock.
1. Ubin besar, atas 18 bawah 18: tempat 92x92 r 26, diputar -5 derajat, tb + gradien putih 16% ke 0 di 55%, ikon 44 on, bayangan `0 1 2 #141418 12%`, `0 16 24 -8 #141418 30%`, garis dalam atas putih 28%, garis dalam .5 hitam 10%; gelap `0 16 24 -8 hitam 70%`. Tidak bisa diketuk. SharedFly `kt-<id>`, `kt-none` (Tanpa kategori), `kt-transfer`.
2. BigNumber, atas 0: total, label nama kategori.
3. Hanya kalau masuk dan keluar dua-duanya ada: naik 6, bawah 6, dua kolom sama lebar, isi di tengah: kiri "Pemasukan", kanan "Pengeluaran" 14sp on2, di bawahnya angka tanpa tanda 17sp w600 ls -.025em.
4. ScheduleRows(category), hanya periode yang memuat atau sesudah hari ini.
5. Daftar DayHeader + TxRow konteks kategori: nama kategori tidak diulang. Transfer: TxRow daftar umum ("BCA ke GoPay", tanpa tanda).

## Keadaan
|Keadaan|Yang berubah|
|---|---|
|Kosong di periode ini|0, "Belum ada transaksi" (tulisan KitEmpty untuk pencarian kosong, tanpa pil); ada jadwal: jadwalnya saja|
|Tanpa kategori|Ikon `kit_cat_question`, label "Tanpa kategori". Isi: categoryId null atau kategorinya sudah dihapus|
|Transfer|Dari Kategori satu akun. Ikon `kit_cat_transfer`, label "Transfer", bagian 3 dan 4 tidak ada. Total: `transactionType` EXPENSE = jumlah yang keluar, INCOME = jumlah yang diterima|
|Dari Insight dengan filter akun|Hanya transaksi akun itu (`accountIdFilterList`), juga totalnya|
|Refund lebih besar dari belanja|Total minus|
|Memuat|Ubin tampil (ikon dari `categoryMap`; Transfer dan Tanpa kategori dari parameter), balok angka 231x53 dan label 47x15, lalu kelompok berisi judul (59, 126, 114, 136, 116 x 25) dan satu baris. Bagian 3 dan 4 baru muncul bersama isinya|
|Kategori dihapus dari layar lain|Kembali|
|Hide saldo|Angka, dua kolom, baris|

## Sentuhan
|Apa|Akibat|
|---|---|
|Judul|PeriodSheet, periode bersama|
|Tagihan|04b ScheduleRows; bayar, skip, dan muat ulang: satu-akun.md, Data 3 dan 4|
|`kit_b_edit`|Edit kategori (Rise)|
|+|`PageAdd`, tipe dari state: Transaksi baru, tipe dan kategori ini. Transfer: tipe Transfer. Tanpa kategori: Pengeluaran, kosong|
|Ketuk / tahan transaksi|Detail / `txMenu`|

## Hitungan
Tipe Pengeluaran: total = keluar - masuk. Pemasukan: masuk - keluar. Tanpa kategori = keluar - masuk. Tipe = tipe kategorinya (`CategoryTypesUseCase`), bukan `transactionType`. Keluar/masuk: `b 08 3.`, tanpa transfer; dengan filter akun hanya akun itu.

# Kategori baru / Edit kategori
## Susunan
Judul "Kategori baru" / "Edit kategori" + `kit_b_trash`.
1. Segmented Pengeluaran, Pemasukan.
2. Ubin besar yang sama, atas 34: ikon terpilih.
3. Kotak nama: 52, di tengah, 24 kb w600 ls -.035em, tanpa latar, "Nama" on2 w500, maks 20 (nama lama yang lebih panjang tidak dipotong), bawah 22. Keyboard tidak naik sendiri; Enter menutupnya.
4. Hanya baru: QuickNames kategori menurut tipe (Pill 44, tinggi 52, bawah 10). Tidak disaring saat mengetik; yang sudah jadi kategori di tipe itu tidak ada.
5. Isi IconSheet LANGSUNG di halaman, tanpa kotak cari: `IconGroupStrip` tinggi 52, latar bg selebar layar, lalu `iconGroups(selected, onPick)` (04). Digulir: deret berhenti tepat di bawah bilah (bar status + 56), di atas isi dan di bawah blur bilah. Ketuk kelompok g: `animateScrollToItem(item sebelum iconGroups + iconGroupStart(g), -48 dp)`; yang menyala = `iconGroupAt` baris tepat di bawah deret. Selalu mulai dari kelompok pertama, juga saat edit. Compose: item di KitPage; deret yang menempel = salinan di atas isi.
6. "Simpan" menempel: sisi 20, bawah inset nav + 16, isi memudar: gradien 0 ke bg di 58%, dari tepi bawah layar setinggi 96 + 60k (`hasBottomFade = false`, digambar di `bottom`).

## Keadaan
|Keadaan|Yang berubah|
|---|---|
|Baru, nama kosong|Ikon `kit_cat_tag`|
|Nama kosong + Simpan|MissingField: "Isi nama dulu"|
|Simpan, nama sudah ada di tipe itu (tidak peka huruf besar, spasi tepi dibuang)|Edit: toast "Makan udah ada", fokus ke nama, tidak disimpan. Baru: tidak membuat dua; `name` tidak null (dari Kategori, boleh "") = `nav.backTo(TransactionsScreen(categoryId = yang ada))`; null (dari pemilih) = `nav.back(Picked.Category(yang ada))`; toast sama|
|Keyboard terbuka|Simpan naik di atasnya|
|Gagal|Toast galat "Belum kesimpan" + Coba lagi|
|Kembali dengan ubahan|DraftGuard "Buang kategori ini?" / "Buang perubahan ini?"|

## Sentuhan
|Apa|Akibat|
|---|---|
|Mengetik nama (baru)|Ikon otomatis dari namanya: `kitIconFor(nama, context::getString)` (KitIcons.kt); tidak ada = tag. Berhenti begitu pengguna memilih ikon sendiri. Edit: tidak pernah otomatis|
|Pill nama|Isi kotak, ikon ikut|
|Ikon|Terpilih pri/onpri, ubin besar berganti di tempat. Halaman tidak bergulir|
|Segmen|Tipe; pill nama ikut|
|Simpan|`nav.back(result = Picked.Category(id))`, toast "Udah disimpan". Dari CategorySheet atau Transaksi baru: langsung terpilih, isian asal utuh|
|Tempat sampah|Popup hapus|

## Popup hapus
Benda KitTile kategori. "Hapus kategori Makan?", "468 transaksinya jadi Tanpa kategori." (0: tanpa kalimat). Banyaknya = income + expense dari `typeCounts()` (08), sepanjang waktu. Hapus: buang Satu kategori milik kategori ini dari tumpukan (`nav.forget`), lalu `nav.back()`: jadi ke Kategori, Insight, atau pemilih yang membukanya (pilihannya jadi Tanpa kategori). Toast "Udah dihapus" + Batalin.

## Aksesibilitas
Ubin besar tanpa contentDescription. Ikon: nama dari kit_icon_names, "terpilih". Kotak nama "Nama kategori".

## Data
PeriodSheet: `MonthlySpendingUseCase` (08 butir 10).
Ada: TransactionsState (history, income, expenses, upcoming, overdue, category); `type` di CreateCategoryData dan Category (tahap 1). Edit menyimpan tipe di segmen.
- Parameter: `unspecifiedCategory` true dan `transactions` kosong = Tanpa kategori; berisi = Transfer (daftarnya hanya penanda; isinya dibaca ulang: transfer `accountIdFilterList` searah `transactionType` di periode terpilih). Kategori biasa: `transactionType` tidak menyaring (2.0 menyaring).
- `CategoryCreator.createCategory` dan `editCategory` mengembalikan `Category?`, null = gagal (sudah dari tahap 1).
- `color`: baru = bawaan 2.0, edit = nilai lama. Ikon tidak disentuh = nilai lama 2.0 tetap.
- Hapus hanya menghapus kategorinya; categoryId di transaksi dibiarkan dan dibaca sebagai Tanpa kategori. Batalin = `categoryRepository.save` Category yang sama (id, orderNum) dari toast di `@AppCoroutineScope`.
- `enableDeletionButton` dan ketik nama untuk hapus dibuang.

## Beres kalau
1. Ketik "kucing" = ikon kucing; pilih ikon rumah, lalu ubah nama: ikon tetap rumah.
2. Hapus Makan lalu Batalin: 1.280.000 kembali, budget dan template yang memakainya utuh.
3. Kategori baru dari Transaksi baru yang sudah terisi: pulang, kategori terpilih, jumlah dan nama tetap.
4. "makan " di Kategori baru membuka Makan yang ada, jumlah kategori tidak bertambah.
5. Ikon 2.0 `ic_custom_*` tetap sama di database sesudah ganti nama saja.
