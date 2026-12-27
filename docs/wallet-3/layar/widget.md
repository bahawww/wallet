# Widget (di luar aplikasi)
Cukup dibaca bersama PEDOMAN. Gambar, semua **BARU**: baru/widget-saldo-l/d, -saldo-keadaan-l/d, -input-l/d, -template-l/d, -template-keadaan-l/d, -huruf-besar-l/d (1,3x), -kisi-sempit-l/d (HP 5 kolom). Tulisan di bawah tiap widget dan latar abu-abunya bukan bagian widget. Hurufnya contoh huruf sistem.
**Milikmu: seluruh `widget/`, termasuk res dan build.gradle.kts di dalamnya.** Yang dipakai Saldo dan Input (kulit, tombol) di `widget/shared-base`, tambah `implementation(projects.shared.ui.core)` di sana. Data, receiver, dan pembaruan 2.0 DIPAKAI TERUS, rupanya diganti. Sudah ada saat kamu mulai: teks `k3_*`, ikon, WidgetLeather.kt, tiga webp, `AppStarter.templatesStartIntent()`. Bukan milikmu: label di manifest (pekerja Notifikasi), baris "Pasang widget" (Beranda).
PEDOMAN "Gerbang" a sampai c tidak berlaku di sini (Glance memang butuh TextStyle, sp, dan warna mentah). Gantinya "Uji" di bawah.

## Yang bisa dan tidak di widget
| Bisa | Tidak, jadi begini |
|---|---|
| Glance 1.2.0: Box, Row, Column, Text, Image dari Bitmap, `LocalSize`, `SizeMode.Exact`, warna terang/gelap | gradien, jahitan, bayangan: SATU bitmap dari WidgetLeather.kt di belakang |
| huruf sistem, bobot Medium (500) untuk semua | Inter, 600, jarak huruf, tnum |
| sudut sistem: `android.R.dimen.system_app_widget_background_radius` (API 31+), 28 dp di bawahnya | bayangan luar: launcher memotongnya, jadi tidak ada |
| ketuk per bagian | animasi, tahan, geser (kecuali daftar) |
Kulit SAMA di terang dan gelap; garis tepi putih 16% membuatnya terbaca di wallpaper hitam. Hanya kertas Template yang berganti, lewat `values-night`. Tanpa warna dinamis: jangan `GlanceTheme`, `system_accent`, `dynamicColor`.

## Teknik
| Widget | Kelas receiver, JANGAN diganti nama (widget terpasang hilang) | Teknik |
|---|---|---|
| Saldo | WalletBalanceWidgetReceiver | Glance, `SizeMode.Exact` |
| Input transaksi, Input ringkas | AddTransactionWidget, AddTransactionWidgetCompact | pindah ke Glance: jadi `GlanceAppWidgetReceiver`, satu `GlanceAppWidget` bersama; `updateBroadcast` tetap |
| Template | TemplatesWidgetReceiver | tetap RemoteViews: ketukan baris Glance lewat activity, dan daftar harus di susunan terluar |
- Akar Glance: `Box(fillMaxSize().appWidgetBackground().cornerRadius(R))`, lalu `Image(ImageProvider(bitmap), contentScale = FillBounds)`, lalu isi. Template: `@android:id/background` + `clipToOutline`.
- `widgetLeather(kind, w, h, density, R, cards, pocketTop, step).asAndroidBitmap()` dari `com.ivy.ui.kit.benda`. density = `widgetScale(density, w, h, jumlah ukuran Exact, piksel layar)`: menjaga batas memori RemoteViews. Simpan di `LruCache` proses (4), kuncinya ukuran, bentuk, `cards`. `provideGlance` mengisinya di Dispatchers.Default untuk tiap ukuran widget itu (`OPTION_APPWIDGET_SIZES`; di bawah API 31 dari min dan max) SEBELUM `provideContent`, supaya kulit tidak berkedip; ukuran atau `cards` yang belum ada: buat di tempat.
- initialLayout widget kulit = keadaan MEMUAT: satu View, shape gradien 2B2B2E, 141415, 0B0B0C, sudut 28, tanpa teks.
- Ditekan: Glance tanpa keadaan ditekan: `clickable(aksi, rippleOverride = R.drawable.widget_no_ripple)`, drawable buatanmu: shape `#00000000`. Baris Template: selector, ditekan on 7%, tanpa ripple.
- Tulisan yang ukurannya dihitung: jangan sampai dikali k lagi. Template: px (`TypedValue.COMPLEX_UNIT_PX`). Text Glance hanya menerima sp: API 34+ `TypedValue.deapplyDimension(COMPLEX_UNIT_SP, px, metrics)`, di bawahnya dp / k.

## Pemilih widget dan pasang
| Nama, keterangan (`k3_`) | Sel awal | min / minResize |
|---|---|---|
| Saldo `common_balance`, `widget_balance_desc` | 4x3 | 240x120 / 110x40 |
| Template `common_template`, `widget_template_desc` | 4x3 | 180x110 / 110x110 |
| Input transaksi `widget_input`, `widget_input_desc` | 4x1 | 180x40 / 180x40, maks tinggi 120 |
| Input ringkas `widget_input_compact`, `widget_input_desc` | 2x1 | 110x40 / 110x40 |
Semua `resizeMode` dua arah, `previewLayout`, tanpa `android:configure`. Pratinjau = susunan yang sama dengan contoh yang ditulis langsung di layout: Rp 12.450.000, Pemasukan 10.000.000, Pengeluaran 4.260.000; Template: Gojek −17.500 GoPay (`kit_cat_transport`), Kopi Kenangan −24.000 GoPay (`kit_cat_kopi`), Isi saldo GoPay 500.000 BCA ke GoPay (`kit_transfer`). Kulitnya `R.drawable.kit_widget_{balance,input,compact}` (shared/ui/core) di ImageView `fitXY`. `providePreview` Android 15 tidak dikerjakan.

## Saldo: susunan menurut ukuran (dp nyata, bukan sel)
k = skala huruf, kb = 1+(k-1)x0,3.
**Angka** (Rp + angka, putih): s = min(maks x kb, tempat / lebar pada s = 1), minimum 14, diukur `TextPaint(sans-serif-medium)`. Rp = 0,5s, #A9A9B0, rata atas dan turun 0,05s; jarak Rp ke angka 0,14s. Kotaknya setinggi 1,2 x maks x kb: di A dan B tepat di tengah tegak widget, di C sampai E angka rata atas di kotaknya, jadi yang di bawahnya tidak bergeser waktu angka mengecil.
| Bentuk | Syarat | Isi |
|---|---|---|
| A | tinggi < 130, lebar < 200 | kulit Strip; maks 26 di tengah, sisi 24 (lebar < 150: 18) |
| B | tinggi < 130, lebar >= 200 | Strip; maks 30 mulai kiri 22; kanan 19: n tombol bulat 48, jarak 8. n = 2 (Pemasukan, Pengeluaran) kalau lebar >= 300, selain itu 1 (Pengeluaran). Tempat angka = lebar - 45 - 56n |
| C | lebar < 200 | dompet; maks 26, sisi 24 (lebar < 150: 18); satu tombol Pengeluaran selebar isi. Tinggi saku P = 106+31,2kb |
| D | selain itu | dompet; maks 32, sisi 20; tiga tombol. P = 106+38,4kb |
| E | tinggi cukup untuk P = 124+45,6kb+16,25k+21,25kb | seperti D, maks 38, ditambah baris bulan: Pemasukan (kiri) dan Pengeluaran (kanan), label 13k #A9A9B0 di atas angka 17kb putih, sisi 24. Tiap sisi paling lebar (lebar - 60) / 2: label dan angkanya mengecil sendiri sampai muat, minimum 11 |
Kartu: c = jumlah kartu, maks 4. Muat kalau tinggi - 10 - P >= 6 x maks(c, 1). step = min(40, (tinggi-10-P)/c), pocketTop = 10 + max(c x step, 8). E tidak muat: D. C/D tidak muat: Strip, isi di tengah, jarak 12.
Isi saku: atas 30 (E 32), bawah 16. Sisa ruang: C/D di antara angka dan tombol; E: angka, 14 + setengah sisa, baris bulan, setengah sisa, tombol. Tombol (latar shape drawable: `cornerRadius` Glance mati di bawah API 31): sisi 16, jarak 8, tinggi 48 r 24, ikon 22 (`kit_in`, `kit_out`, `kit_transfer`); biasa putih 13%, ikon putih; Pengeluaran putih, ikon #111112.
Kartu yang tampil: akun yang ikut total dan punya kurs, `AccountOrder.sorted(accounts, balances, newApp)` dengan SEMUA akun (fungsi itu menulis `accounts_last_order`), baru disaring, ambil 4 pertama; yang pertama = kartu depan. Lebih dari 4: sisanya tidak digambar. `newApp` = `accounts_without_balance` tidak kosong, atau `HasTrnsAct` false. Warna = `kitCardColor(nama, warna).card`.

## Saldo: keadaan
| Keadaan | Rupa |
|---|---|
| Hide saldo | "Rp ••••••", juga Pemasukan dan Pengeluaran; Rp rata tengah. Bukan blur. Kartu tetap |
| Hide pemasukan | hanya Pemasukan "••••••" |
| App lock nyala | tinggi >= 150: kulit Closed, "Terkunci" 15k #D6D6DA, 20 dari bawah; kurang: Strip, "Terkunci" di tengah. Tanpa tombol, tanpa warna kartu |
| Belum selesai intro | sama dengan terkunci, teksnya "Mulai" (`k3_intro_start`) |
| Akun Tunai saja | satu kartu, step sampai 40 |
| Tanpa akun | dompet tanpa kartu, "Rp 0", tombol tetap |
| Saldo belum diisi: ada akun, semua idnya di `accounts_without_balance` | angka = pengeluaran bulan ini. Label "Pengeluaran" 13k #A9A9B0, 2 di bawah angka, tengahnya sama dengan tengah angka. Tanpa bentuk E; P di C/D ditambah 16,25k + 2. A dan B: label hanya kalau tinggi >= 60k |
| Angka >= 1 miliar | `kitShort`: "1,25 M", "2,5 T"; di bawah itu penuh (`kitAmount`, KitFormat.kt). Bahasa = `resources.configuration.locales[0]`. Minus "−" menempel |
| Mata uang lain | kode menggantikan Rp |
| Galat hitung | isi terakhir dibiarkan (2.0) |

## Input
| Bentuk | Syarat | Isi |
|---|---|---|
| Ringkas 2x1 | lebar < 200, tinggi < 130 | Pemasukan, Pengeluaran |
| Ringkas 2x2 | lebar < 200, tinggi >= 130 | Pengeluaran selebar isi di atas; Pemasukan, Transfer di bawah. Tombol mengisi seluruh widget: tepi 16, jarak 8, dua baris sama tinggi, r 24 |
| Transaksi | lebar >= 200 | tiga tombol; label di bawahnya kalau tinggi >= 82+15k: 12,5k (maks 3,85% lebar), #D6D6DA, jarak 6 |
Selalu kulit Strip, isi di tengah tegak. Tombol sama dengan Saldo. Tidak berubah oleh App lock atau Hide saldo: tidak ada data.

## Template
Tiga lembar kertas, garis 1 `edge`: belakang (atas 30, sisi 12, bawah 0, r 24) dan tengah (atas 20, sisi 6, bawah 5, r 26) `paper2`; depan (atas 0, sisi 0, bawah 10, r 28) `paper` berisi semuanya.
| | paper | paper2 | edge | on | on2 | tb | pri / onpri | kerangka |
|---|---|---|---|---|---|---|---|---|
| terang | FFFFFF | FBFBFC | 151719 12% | 111112 | 68686E | F2F2F4 | 151516 / FFFFFF | ECECEF |
| gelap | 1B1B1E | 121214 | FFFFFF 13% | F4F4F5 | A0A0A7 | 2B2B2F | F4F4F5 / 111112 | 2B2B2F |
- Kepala tinggi 34+16k, atas 4, kiri 18, kanan 10: "Template" 16k. Tetap setinggi itu saat ada pesan, jadi daftar tidak bergeser.
- Baris tinggi min 36+20k, padding tegak 6, sisi 18: ubin 38 r 11 `tb` ikon 22 `on`, jarak 12, nama 15k satu baris elipsis.
- Lebar >= 250: di bawah nama akunnya 13k on2 ("BCA ke GoPay"), di kanan jumlah 15k. Lebar < 250: di bawah nama jumlahnya, tanpa akun; sisi 14/12, jarak 10.
- **Ubin**: `kitIconOf(kategori.icon)`, null = `kit_cat_tag`; punya kategori dan nama template memuat "kopi" = `kit_cat_kopi`; transfer = `kit_transfer`; tanpa kategori = `kit_cat_question`.
- **Nama**: nama template, kosong = nama kategori, tanpa kategori = Pengeluaran / Pemasukan / Transfer. Akun yang sudah dihapus: "Akun dihapus" (`k3_common_account_deleted`).
- **Jumlah**: − pengeluaran, + pemasukan, transfer tanpa tanda, lalu `kitAmount(…, KitSign.None)`; bukan mata uang utama: kode sesudah tanda ("−USD 5,00"). Transfer dua mata uang: hanya jumlah yang keluar. 0 = kosong. `TemplateRowTest` 2.0 disesuaikan dengan ini.
| Keadaan | Kepala / baris |
|---|---|
| Memuat (initialLayout) | "Template", tiga baris: ubin `tb` kosong + balok kerangka tinggi 12 r 6, lebar 46%, 58%, 46% dari kolom nama. Diam |
| Dicatat | nama 16k + "Dicatat" atau "Dicatat 2 kali" 13k on2; tombol "Batalin" 14kb, tinggi 36 r 18 `pri`, sisi 14, satu baris (lebar < 250: bulat 36 `kit_undo` 22). Ubin baris itu `pri` dengan `kit_check`, sampai pesannya hilang |
| Gagal catat | "Gojek nggak kecatat. Cek akun dan jumlahnya." 13k on2, maks 2 baris, tanpa tombol. Juga untuk template tanpa jumlah (`NeedsAmount`): siaran tidak boleh membuka layar |
| Gagal batal | "Gagal dibatalin, transaksinya masih ada" 13k on2, maks 2 baris; tombol Batalin TETAP ada |
| Hide saldo atau App lock | tanpa jumlah; Hide pemasukan: pemasukan saja |
| Kosong | satu baris, ubin `kit_plus`, "Bikin template dulu", boleh 2 baris |
Pesan hilang di pembaruan berikutnya (2.0). Lebar dari `OPTION_APPWIDGET_MIN_WIDTH`; pasang ulang di `onAppWidgetOptionsChanged`. Satu RemoteViews per widget, jangan peta ukuran: daftarnya jadi kosong.

## Sentuhan
| Apa | Ke |
|---|---|
| Badan Saldo | Beranda (`defaultStartIntent`) |
| Tombol | Transaksi baru dengan tipenya (`addTransactionStartIntent`) |
| Baris Template | langsung tercatat (`TemplateActionReceiver`, dua ketukan cepat = satu) |
| Kepala Template, baris kosong | halaman Template (`templatesStartIntent`) |
| Batalin | transaksi itu dihapus, kepala kembali |
App lock: semua yang membuka aplikasi lewat PIN dulu; baris Template tetap langsung mencatat (2.0). Sentuh minimal 48x48 (Batalin: lebarkan area). Tinggi widget 40: tombol boleh setinggi widget.

## Data
Ada di 2.0: CalcWalletBalanceAct, CalcIncomeExpenseAct (semua akun, periode berjalan, awal bulan pengguna), SharedPrefs, siaran saat buka, onStop, tiap jam, sesudah template. Cukup: App lock, Hide saldo, dan mata uang diganti di dalam aplikasi, jadi onStop sudah memperbarui. Tanpa perubahan database.
Kunci state Glance ditambah: `cards` (teks: hex 4 kartu, dipisah koma, belakang ke depan), `setup` (bool, true kalau baris settings ada), `noBalance` (bool). Kunci lama tetap. "Mulai" = `setup` false, atau `setup` dan `balance_v2` dua-duanya tidak ada; jadi widget 2.0 yang baru naik versi tidak sempat berubah jadi "Mulai".

## Aksesibilitas
contentDescription badan Saldo: "Total saldo, Rp 12.450.000" (belum diisi: "Pengeluaran, ..."; Hide: "Total saldo, disembunyikan"; terkunci: "Wallet terkunci, buka"; Mulai: "Buka Wallet"). Tombol: Pemasukan, Pengeluaran, Transfer, Batalin. Bitmap kulit: null. Baris Template: nama, jumlah, akun.

## Uji
1. Hitungan susunan = fungsi murni, uji JVM (4 kartu dan k 1 kalau tidak disebut; step / pocketTop): 178x86 A | 372x86 B | 178x186 C 9,7 / 48,8 | 372x186 D 7,9 / 41,6 | 372x254 E 9,2 / 46,9 | 372x337 E 30,0 / 129,9 | 372x254 satu kartu E 36,9 / 46,9 | 372x186 tanpa kartu D 0 / 18 | 372x254 k 1,3 E 6,5 / 36,0 | 372x254 k 2 D 22,0 / 98,1 | 372x186 k 2 isi D di Strip.
2. Uji JVM: `templateRow` (tanda, asing, dua mata uang, Hide), "1,25 M", `cards`, dan 2.0 `andNow`.
3. HP atau emulator: pasang tiap widget, ubah ke ukuran di gambar, tangkap layar terang dan gelap, taruh di samping gambarnya dan LIHAT: bentuk, urutan, jarak, warna. Beda huruf dan beda ukuran sel launcher bukan kesalahan.

## Beres kalau
1. Widget 2.0 yang sudah terpasang tetap ada sesudah update dan berganti rupa.
2. Ukuran 178x86, 372x86, 178x186, 372x186, 372x254, 372x337 sama susunannya dengan gambar.
3. Huruf HP 1,3x dan 2x: angka tidak pernah terpotong, Pemasukan dan Pengeluaran tidak bertabrakan.
4. App lock nyala: tidak ada angka atau warna kartu di Saldo dan tidak ada jumlah di Template.
5. Ganti tema HP: Template berganti tanpa membuka aplikasi.
6. Baru dicatat dan Batalin: daftar tidak bergeser.
