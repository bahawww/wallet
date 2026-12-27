# Kategori (S.aturkat)
Gambar: atur-kategori-l, -d, -k, -masuk-l, -belum-l (+ Kos `kit_cat_bed`, Kripto `kit_cat_currency_btc`, Kucing `kit_cat_cat`, tanpa transaksi), -kosong-l (belum ada transaksi), -nol-l (belum ada kategori), -cari-l, -daftar-l, -urut-l, -susun-l, -hide-l, -muat-l
2.0: feature/categories/CategoriesScreen.kt, CategoryGroups.kt (UI dan pengelompokan diganti) | CategoriesViewModel, CategoryRepository tetap | CategoriesScreen

## Susunan
KitBar "Kategori", kanan `kit_sort` (hanya kalau kategori di tipe ini > 1), angka mini. Dock dan + ("Kategori baru").
1. Segmented Pengeluaran, Pemasukan.
2. BigNumber (atas 26, bawah 28): total tipe itu di periode; label = nama periode + panah bawah, ketuk = PeriodSheet.
3. `SearchField` (04) "Cari kategori", tanpa ikon, tanpa x (`hasClear = false`), bawah 26, menyaring sambil diketik, tidak peka huruf besar: hanya kalau kategori di tipe ini > 12 atau Fitur ekstra "Cari kategori" nyala.
4. Kisi 3 kolom, jarak tegak 26, mendatar 4, atas 8. Sel, semua di tengah:
   - Ubin 76x76 r 22: tb, di atasnya gradien putih 13% ke 0 di 55%, garis dalam .5 hitam 10%, bayangan `0 1 2 #141418 8%` + `0 10 18 -8 #141418 24%`; gelap tanpa bayangan. Ikon 35 on.
   - Nama 15sp w600 ls -.02em, baris 1,25, jarak 11, 1 baris elipsis.
   - Jumlah 13,5sp on2, jarak 2. Ada arah sebaliknya: baris kedua "+50.000" (di Pengeluaran) atau "−50.000" (di Pemasukan).
5. DayHeader "Belum kepakai", kisi yang sama (atas 14): ubin alfa .45, tanpa jumlah.

## Keadaan
|Keadaan|Yang berubah|
|---|---|
|Tidak ada yang kepakai di periode ini|Langsung kisi redup, tanpa judul "Belum kepakai"|
|Semua kepakai|Bagian 5 tidak ada|
|Tidak ada kategori di tipe ini|Satu sel di tengah, atas 30: ubin 76 garis putus 1,5 on3 (3/2), `kit_plus` 35 on2, "Bikin kategori pertama"; seluruh lebarnya bisa diketuk = +. `kit_sort` hilang|
|Cari kosong|"Nggak ketemu" (KitEmpty tanpa pil)|
|Fitur "Kartu kategori ringkas"|Dua kisi jadi daftar KitRow, atas 12: KitTile (`kt-`), nama, nilai, subvalue = arah sebaliknya. Belum kepakai: nilai "0", ubin tidak redup|
|Memuat|Angka dan label balok (02); semua ubin dan nama tipe itu dalam satu kisi, tempat baris jumlahnya sudah ada tapi kosong. Angka datang: yang belum kepakai pindah ke kelompoknya. Kartu ringkas: daftar KitRow tanpa nilai|
|Hide saldo|Angka dan jumlah ditutup; kelompok "Belum kepakai" tetap (tidak memperlihatkan angka)|
|Huruf >= 1,5|2 kolom, nama sampai 3 baris|
|360 dp 1,3|3 kolom, nama 1 baris elipsis|
|Jumlah panjang|13,5sp mengecil sampai muat selebar sel, tidak dipotong|

## Sentuhan
|Apa|Akibat|
|---|---|
|Segmen|Angka dan kisi diganti di tempat, alfa .24 s Kit.ease; kotak cari dan gulir tetap|
|Ketuk sel|Satu kategori, periode sama, SharedFly `kt-<kategori>` (ubin 76 ke 92). Ubin tertekan .94, .24 s easeTap|
|Tahan 300 lalu seret|Reorder di dalam kelompoknya. Lepas = urutan yang SEDANG TAMPIL (kepakai, lalu belum kepakai) disimpan jadi Urutan sendiri. Kotak cari berisi: tidak bisa diseret|
|`kit_sort`|ListSheet "Urutkan": Urutan sendiri, Terbesar, Paling sering, A sampai Z. Ketuk Urutan sendiri, juga kalau sudah terpilih = lembar susun menggantikan lembar ini|
|Lembar susun|`SortSheet` (02) "Urutan sendiri", "Selesai". Semua kategori tipe itu menurut orderNum; tiap pindahan langsung tersimpan|
|+|`EditCategoryScreen(null, segmen, name = isi kotak cari)`, kosong = "", bukan null|
|Kembali|Gulir sama persis. Segmen diingat selama aplikasi hidup: `CategoriesMemory` @Singleton di modul ini. Pulang dari Simpan kategori: segmen = tipenya, kotak cari kosong|

## Hitungan
- Per kategori k di periode: `keluar = jumlah EXPENSE`, `masuk = jumlah INCOME`: SEMUA akun, mata uang utama, tanpa transfer dan saldo awal (`entries()`, 08-data.md butir 3; sama dengan Insight).
- Tipe Pengeluaran: jumlah utama keluar, sebaliknya masuk. Pemasukan kebalikannya. Belum kepakai = dua-duanya 0.
- Angka besar = jumlah utama semua kategori tipe itu + transaksi searah tanpa kategori (atau kategorinya sudah dihapus). Tanpa kategori tidak punya sel di sini. Pencarian tidak mengubah angka besar.
- Terbesar = masuk + keluar turun. Paling sering = banyak transaksi turun. Dua-duanya di periode bersama, kedua arah. Sama: Urutan sendiri. Urut berlaku di dalam tiap kelompok.
- Pengurutnya `SortedCategoriesAct` (08), dipakai juga deret dan lembar Kategori di seluruh aplikasi. Jangan membuat pengurut sendiri.
- Seret satu tipe tidak mengubah urutan tipe lain: orderNum ditulis 0..n untuk semua, tipe yang diseret dulu.

## Aksesibilitas
Sel: "Makan, 1.280.000" (dua arah: + ", Pemasukan 50.000"), "Kos, belum kepakai". customActions Naikin/Turunin.

## Data
Sudah ada dari tahap 1: kolom `type`, `SortOrder.FREQUENT`, `CategoryTypesUseCase` (tipe tiap kategori, juga yang null), `SortedCategoriesAct`, pindahan setelan urut lama. Dari 2.0: `SharedPrefs.CATEGORY_SORT_ORDER`, `features.compactCategoriesMode`, `showCategorySearchBar`.
Diubah di modul ini:
- PeriodSheet: `MonthlySpendingUseCase` (08 butir 10).
- Periode: 2.0 selalu bulan berjalan. Pakai `ivyContext.selectedPeriod`; muat ulang saat berganti, saat layar tampil lagi, dan pada `TransactionsChange` dan `CategoryChange` (DataObserver).
- CategoryData + `type`, `count`; `monthlyBalance` hilang.
- Pilihan urut: DEFAULT, EXPENSES (Terbesar), FREQUENT, ALPHABETICAL. BALANCE_AMOUNT tidak ditawarkan.
- Uji 2.0 untuk pengelompokan, urut Balance, dan bulan berjalan disesuaikan.

## Beres kalau
1. Data uji Desember: 4.260.000; Makan 1.280.000 di sel pertama; Pemasukan 10.000.000.
2. Database 2.0 dengan kategori gaji berisi pemasukan: muncul di Pemasukan tanpa diedit.
3. Seret Belanja ke depan: lembar Kategori di Transaksi baru ikut, Pemasukan tidak berubah.
4. Ganti periode di Beranda ke Oktober: angka di sini ikut.
5. Kategori ke-13 memunculkan kotak cari; kategori terhapus tidak muncul di mana pun.
