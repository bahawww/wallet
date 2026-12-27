# Tablet, foldable, HP mendatar
Gambar (`gambar/`, 1,5x, untuk banding): tablet-beranda-l/d, -akun-l, -kategori-l, -tren-d, -laporan-l, -langganan-l, -budget-l/d, -lainnya-l, -setting-l, -tambah-l/d, -form-d, -lembar-l, -menu-l, -kosong-l (1280x800); -tegak-l (800x1280); -lipat-l, -lipat-tambah-l (673x841); -840-besar-l (840x1100, huruf 1,3x); -mendatar-l (892x412). Isian di HP mendatar: transaksi-baru-mendatar-l.

Isi setiap layar SAMA dengan versi HP. Yang berubah hanya kerangka: berkas ini mengalahkan 01 sampai 04 untuk jendela >= 600. Gambarnya sudah disetujui: jangan diubah.

## Titik ubah (ukuran jendela, dp)
| Jendela | Navigasi | Panel |
|---|---|---|
| lebar < 600 | dock bawah (02) | 1 |
| lebar 600..839, atau tinggi < 480 | rel kiri 80 | 1 |
| lebar >= 840 dan tinggi >= 480 | rel kiri 80 | 2: daftar dan rincian |

W = lebar jendela, H = tinggi. Panel kiri mulai x 80, lebar 36% dari (W-80), dijepit 360..440. Garis tegak 1 `ln` di tepi kanannya, setinggi jendela; panel kanan = sisanya. 1280: garis di x 512. 840: di x 440. Semua latar `bg`.
- Isi panel: paling lebar 480, di tengah panel, tepi paling kecil 24. KitBar selebar isi + 12 di tiap sisi (ikon segaris dengan tepi isi). Tombol paling lebar 360, berdua selebar isi; di dialog dan lembar selebar isi.
- **Inset navigasi** dalam rumus 02 sampai 05 dihitung inset asli - 10 (gestur 18 jadi 8, tiga tombol 38), di dialog 8. Akhir isi dan fade bawah: itu + 32 (= 40), bukan ruang dock. Tombol bawah yang diam: itu + 16 (= 24).
- Panel kiri digambar dan dipotong mulai 20 di luar tepinya (x 60), rel di atasnya: bayangan dompet tidak terpotong.
- **Ukuran untuk rumus**: `W` dan `Kit.window` (pendek, rapat, rendah, susun) = ukuran panel atau dialog, bukan jendela; panel kiri: lebar + 20; lembar: 440 x H. Caranya seperti `MiniScreen`: `LocalWindowInfo` diganti, lalu `KitTheme` di dalamnya.

## Rel (NavRail)
- Lebar 80, latar polos. Tab pertama mulai inset status + 11 (y 55). Tiap tab 80x58, jarak 12.
- Tab: pil 56x34 r17 di atas (aktif: `sf`, gelap #2C2C30; tidak aktif: kosong), ikon 24 (aktif Fill `on`, lainnya Regular `on2`), jarak 3, nama 12 sp w600 (skala paling besar 1,3). Pil melebur 200 ms. Ikon dan teks sama dengan Dock.
- AddButton 56 di dasar rel, x 12, bawah 24 (tiga tombol: 54), `pri`, ikon 26, tanpa bayangan.
- Rel dan + selalu ada, juga di halaman tanpa dock. Hilang hanya di layar PENUH dan layar isian HP mendatar.
- Tab yang menyala = kolom Tab 02-peta untuk layar di panel kiri (satu panel: layar yang tampil).
- **Tujuan +** = kolom + di 02-peta milik layar teratas di tumpukan yang punya isinya (dari atas ke bawah, tanpa dialog, tanpa pilihan bawaan), dengan isian awal dan `PageAdd` layar itu. `PageAdd` dari pilihan bawaan diabaikan. `Lainnya | Budget` = Budget baru; `Beranda | BCA` = Pengeluaran dari BCA; `Setting | Notifikasi` = Pengeluaran.
- Tahan + = AddMenu: pil rata kiri x 12, bertumpuk ke atas mulai 12 di atas tombol. Template ada kalau panel kiri akar tab. Tirai seluruh jendela di bawah rel, tab rel kelegapan 25%.
- AddSwipe: mulai saat geser ke kanan >= 10 dan lebih mendatar daripada tegak. Pil di x 80, tengahnya setinggi +, urut Pengeluaran, Pemasukan, Transfer. Sah kalau jari di x > 84 dan < 60 dari tengah tegak pil; tempat = (x - 84) / 64 dibulatkan ke bawah, 0..2. Masuk dari x -12. Sisanya 02.

## Dua panel
Jenis tiap layar: kolom Panel 02-peta (D daftar, R rincian, G dialog, P penuh). Akar tab = tiga tab, termasuk tiga bagian Insight.
Panel dihitung dari tumpukan navigasi:
1. PENUH di puncak: seluruh jendela, isi 480 di tengah, tanpa rel.
2. DIALOG di puncak digambar di atas panel; panelnya dihitung tanpa semua dialog di puncak. Dua dialog: hanya yang teratas tampak, isian di bawahnya tetap.
3. Puncak = akar tab: kiri = tab itu, kanan = pilihan bawaan.
4. Selain itu: kanan = puncak, kiri = layar DAFTAR terdekat di bawahnya.
5. Tidak ada DAFTAR di bawahnya: sisipkan `MainScreen` dengan tab layar itu di dasar tumpukan (dibuka dari widget, notifikasi). Kalau dasarnya PENUH (Import dari intro): satu panel di tengah tanpa rel.
Contoh: `Lainnya | Budget`, ketuk Makan = `Budget | Makan` (Budget pindah ke kiri), Kembali = `Lainnya | Budget`. `Beranda | BCA`, ketuk transaksi = `Beranda | transaksi`, panah ke BCA.

| Akar | Pilihan bawaan di kanan |
|---|---|
| Beranda | TxRow pertama yang tampil (tanpa Telat dan Berikutnya) |
| Kategori | baris pertama (`TransactionsScreen` kategori) |
| Tren | `hari` atau bulan yang sedang dibaca, kalau tidak ada titik `rest` |
| Laporan | baris pertama struk |
| Lainnya | Langganan |

- Pilihan bawaan bukan isi tumpukan: tidak dihitung Kembali, tidak terbuka kalau jendela menyempit, ikut berganti kalau daftarnya berubah. Begitu diketuk di kiri, atau sesuatu di dalamnya membuka layar lain, ia masuk tumpukan sebagai entri yang SAMA (tanpa gerak, gulir tetap), baru layar berikutnya di atasnya. `Lainnya | Langganan` bawaan, ketuk Iuran RT = `Langganan | Iuran RT`.
- Pilihan pengguna ikut saat jendela menyempit: rincian penuh dengan panah kembali.
- Isi pilihan dihapus: pindah ke baris sesudahnya, kalau tidak ada ke sebelumnya, kalau tidak ada ke induknya.
- Tidak ada pilihan bawaan (daftarnya kosong): ikon 72 di tengah panel, `sel` (gelap #26262A), tanpa teks, tidak dibaca TalkBack: `kit_bill`, Kategori `kit_category`. Daftar masih memuat: panel kanan `bg` saja.

### `hari` = `DayScreen(from, to)` (di modul trends, hanya panel kanan Tren)
- KitBar: judul `kitDay(from)` ("Sabtu, 12 Des"); titik yang berisi beberapa hari: "16 – 22 Des" (04b). Kanan kosong.
- BigNumber jumlah pengeluaran, label "Pengeluaran". Langsung di bawahnya TxRow semua tipe hari itu, terbaru di atas, HoldMenu biasa. Beberapa hari: DayHeader per hari.
- Data: `FilterTransactions` (08) dengan `InsightFilterStore` dan rentang itu; angkanya sama dengan jumlah batang. Hari tanpa transaksi: 0 saja. Memuat: Skeleton 02. Gagal: "Tren belum bisa dimuat" + "Coba lagi" di tempat daftar.
- ChartScrub mengganti panel kanan saat jari berhenti 120 ms atau dilepas. Lembar Per hari: hari titik itu. Pengeluaran: hari terakhir titik itu. Total saldo dan Selisih: `MonthSummaryScreen(month)`; `month` terisi = periode bersama tidak dibaca dan tidak diubah.

### Tanda terpilih (di panel kiri)
Yang ditandai: entri tepat di atas layar kiri di tumpukan, atau pilihan bawaan. Alasnya `sf`, menetap, tanpa menggeser apa pun.
| Benda | Tanda |
|---|---|
| KitRow, TxRow | parameter `selected`: alas tekan (melebar 10 kiri kanan, r 18). Ubin di atasnya jadi `bg`, gelap #2E2E32 |
| Baris struk Laporan | alas melebar 8, r 12, gelap #2E2E32 |
| Amplop, toples, kalender Lainnya | alas r 24 di belakang: 10 atas, 8 samping, 12 bawah |
| Karcis utang | alas r 22: 6 atas bawah, 8 samping |
| Sel Atur kategori | alas r 24: 10 atas, 0 samping, 8 bawah; ubin seperti KitRow |
| Kartu akun (dompet, Akun) | naik 4 dp (`cardModifier`), tanpa alas |
| Tren | batang yang terbaca, tidak ada tanda lain |
Jarak kolom kisi Budget di panel kiri 18, bukan 10.

### Bar atas dan judul
- Setiap panel punya KitBar, blur, dan fade sendiri.
- Panah kembali: di kiri kalau panel kiri bukan akar; di kanan hanya kalau di bawah puncak ada RINCIAN (`Beranda | BCA > transaksi`).
- Judul kanan tanpa panah yang sama dengan judul kiri tidak digambar, angka mini tetap. Judul berpanah (periode) selalu digambar.

## Sentuhan
| Apa | Akibat |
|---|---|
| Ketuk baris di kiri | isi kanan diganti: semua di atas layar kiri dibuang, lalu layar baru. Sekali Kembali langsung ke induk |
| Ketuk tautan di kanan | ditumpuk |
| Apa pun yang membuka DIALOG | ditumpuk, panel di bawahnya tidak berubah |
| Ketuk tab lain | tab itu, tumpukan dikosongkan. Tab yang menyala: sama, dan panel kiri naik ke atas |
| Kembali, Esc | menu, popup, lembar, dialog, puncak tumpukan, tab Beranda, keluar |
| Geser tepi (EdgeBack) | dua panel: Kembali biasa, layar tidak mengecil |
| Geser mendatar antar tab | dua panel: hanya dari panel kiri |
| Tahan transaksi (HoldMenu) | tirai seluruh jendela, baris dan menu di panel asalnya; kartunya selebar isi + 12 di tiap sisi |

## Dialog, lembar, popup (jendela >= 600)
Semuanya di tengah jendela. Scrim 02. Lembar dari dalam dialog tampil di atasnya dengan scrim yang sama.
| Di HP | Di sini | Ukuran |
|---|---|---|
| DIALOG dengan Keypad (semua kecuali akunedit, katbaru), dua panel | dua kolom sama lebar: isian kiri, papan kanan `sf` | min(840, W-96) x min(584, H-96), r 30 |
| yang sama, satu panel; akunedit, katbaru selalu | satu kolom | 480 x min(760, H-48), r 30 |
| KitSheet apa pun | kartu | 440 lebar, setinggi isi, paling tinggi H-96, r 30, padding 16/20/20 |
| ConfirmPopup, HoldConfirm, WaitSheet, FilePopup | sama | sama dengan 02 |
| KitToast | tengah bawah area di kanan rel | lebar paling besar 440, letak bawah 02 |
- Tinggi jendela < 480 (HP mendatar): DIALOG jadi layar penuh dua kolom tanpa rel (gambar tablet-mendatar-l, transaksi-baru-mendatar-l): isi 50% kiri, sisi 20, bawah 40, sel kategori 76; kanan panel `sf` penuh tanpa sudut, papan dan Simpan di tengah tegak, sisi 28, Simpan maks 360. PinPage (tinggi < 600, lebar >= 600): papan 320 di kanan, isi di kiri, jarak 40, maks 820; akunedit dan katbaru satu kolom 480 di tengah.
- Dialog tidak punya bar status. Satu kolom: BarIcon mulai y 20, isi y 76, sisi 20. Dua kolom: BarIcon y 32, isi y 84, KitBar dan isi hanya di kolom kiri, sisi 20, fade bawah 36.
- Kolom isian (dialog rendah, juga HP mendatar): BigNumber dulu (atas 6, bawah 14), Segmented, jarak 14, lalu sisanya.
- Papan dua kolom (`Keypad(twoColumn = true)`): menempati kolom kanan penuh, sisi 28, di tengah tegak. Tinggi tombol = (tinggi dialog - 200) / 4, dijepit 40..68; lebar mengikuti kolom (116 di 840), jarak 8; angka 28sb. Simpan 54 setinggi biasa, lebar min(360, kolom - 56), 16 di bawahnya. Papan tidak pernah turun. Kalkulator menggantikannya di tempat yang sama.
- Panah kembali jadi `kit_x` (label Tutup). DraftGuard berlaku untuk silang, Kembali, Esc, ketuk luar. Gelap: dialog #151517, `sf` dan `tb` #232326; dialog dan lembar bergaris tepi luar 1 dp putih 9%.
- Lembar: tanpa pegangan dan tarik; `kit_x` 48 paling kanan di baris judul, 12 melewati tepi isi, sesudah aksi lain. Ketuk luar menutup.

## Gerak
- Ganti isi panel (kanan atau keduanya): melebur, lama keluar 160 ms, baru masuk 300 ms tunda 80. Layar yang pindah panel: hilang seketika di tempat lama, melebur masuk di tempat baru. Garis, rel, dan + diam.
- RINCIAN ditumpuk di atas RINCIAN: push biasa (420 ms), dipotong di tepi panel.
- Dialog dan lembar: pudar dan skala .94 ke 1, 320 ms `Kit.ease`; tutup .97, 280 ms.
- SharedFly mati di dua panel.

## Lipatan (langkah 3, FoldingFeature, hanya kalau `isSeparating`)
- Setengah terbuka, engsel tegak (buku): dua panel, dipisah tepat di engsel. Kalau separuh kiri - 80 < 360: rel diganti dock di separuh kiri. Separuh < 320: satu panel biasa.
- Setengah terbuka, engsel mendatar (meja): layar isian penuh jendela, isian di separuh atas, Keypad dan Simpan di separuh bawah. Dialog dan lembar lain di separuh bawah.
- Paket `androidx.window` belum ada di libs.versions.toml.

## Compose
**`kit/frame/KitPanes.kt`** (baru, tidak kenal navigasi, jadi bisa dipakai uji):
```kotlin
enum class KitSide { Only, Left, Right, Dialog, Full }
@Immutable class KitPane(val side: KitSide, val isTwoColumn: Boolean, val nav: Dp, val leftTitle: String?)
val LocalKitPane: CompositionLocal<KitPane?>            // null = HP
@Composable fun KitPaneBox(side: KitSide, content: @Composable () -> Unit) // letak, potongan, ukuran, LocalKitPane
@Composable fun KitPanes(left: @Composable () -> Unit, right: (@Composable () -> Unit)?, @DrawableRes emptyIcon: Int?) // garis + dua KitPaneBox
@Composable fun KitDialog(isTwoColumn: Boolean, onDismiss: () -> Unit, content: @Composable () -> Unit)
fun Modifier.paneMark(selected: Boolean, radius: Dp, top: Dp, side: Dp, bottom: Dp): Modifier
```
KitPage, KitBar, KitSheet, popup, toast membaca `LocalKitPane` dan jendela sendiri: KitPage menaruh `bottom`-nya di kolom kanan kalau `isTwoColumn`, KitBar menukar panah jadi silang. Layar fitur tidak tahu ada tablet, kecuali yang di bawah. KitDockLayer memilih dock atau rel; `KitFloating.tab` null = tanpa rel (PENUH).
KitDialog = `KitLayer` dengan `KitLayerKind.Dialog` baru, karena scrimnya menutup rel juga. KitOverlayHost menggambar lapisan Dialog, lalu satu lapisan teratas lain di atasnya. `onDismiss` = Kembali.
**`shared/ui/navigation`**
- `Screen.pane: PaneRole` (List, Detail, Dialog, Full = D, R, G, P; bawaan Detail) sudah ada dari tahap 2; EditTransactionScreen dan EditPlannedScreen: id null = Dialog. `panesOf(stack, twoPane)`: fungsi murni aturan 1 sampai 5, uji unit.
- `Navigation`: `twoPane`, `paneDefault: Screen?`, `touchSide`, `focusSide`. `navigateTo`: DIALOG atau PENUH = dorong. Lainnya: sisi = `touchSide ?: focusSide`; kiri = buang semua di atas entri kiri lalu dorong; kanan = masukkan pilihan bawaan dulu kalau itu yang tampil, lalu dorong; tidak diketahui (TalkBack) = seperti kanan. `touchSide` dikosongkan sesudah tiap pindah.
- Sisi diisi pembungkus panel: `pointerInput` (PointerEventPass.Initial, saat jari turun) dan `onFocusChanged`. Rel dan menu + = kiri. Lembar dan popup tidak mengubahnya.
- `NavigationRoot`, dua panel: garis, lalu SATU susunan `for (entry in tampil) key(entry.id) { KitPaneBox(sisinya) { AnimatedVisibility(...) } }`; DIALOG di KitDialog. Jangan dua AnimatedContent atau `KitPanes` (itu untuk uji): entri yang pindah sisi akan tersusun dua kali dengan kunci SaveableStateProvider yang sama, dan itu crash. `LocalScreenVisibilityScope` dari AnimatedVisibility itu. Satu panel: AnimatedContent dari tahap 2.
- **ViewModel**: layar `isLegacy` berbagi satu ViewModel per kelas di activity; transaksi di kanan dan Transaksi baru di dialog akan saling timpa. Jadi penyimpan per `entry.id` dari tahap 2 (02-peta, Umur ViewModel) dipakai juga untuk entri `isLegacy` berjenis RINCIAN dan DIALOG. DAFTAR, PENUH, dan ImportScreen (memakai OnboardingViewModel) yang `isLegacy` tetap di activity.
- `AndroidManifest.xml`: hapus `screenOrientation="portrait"` dan `tools:ignore="LockedOrientationActivity"`. Memutar = activity baru; tumpukan (`Navigation` @Singleton), gulir, dan ViewModel tetap. Lembar boleh tertutup; isian form tetap (di ViewModel atau `rememberSaveable`).

## Modul fitur
Hanya ini yang boleh diubah: (1) layar DAFTAR mengisi `selected` atau `paneMark` lewat `isPaneSelected { it is EditTransactionScreen && it.initialTransactionId == id }`; (2) lima akar memanggil `PaneDefault(screen, emptyIcon)`, dua-duanya null = masih memuat (fungsi (1) dan (2) di `shared/ui/navigation`, Composable). (1) membaca `LocalPaneSelection: CompositionLocal<Screen?>` (bawaan null = tidak ada tanda), diisi NavigationRoot dan uji, jadi aman di KitShot; (2) dipanggil di Screen, bukan di UI-nya; (3) fungsi UI layar (`HomeUi(state, onEvent)`) jadi publik untuk uji; (4) tiap `BackHandler` ditambah `nav.currentScreen == screen` di `enabled`, karena dua layar hidup bersamaan; (5) jarak kolom kisi Budget dan sel kategori 76 di Transaksi baru, dari `LocalKitPane`.

## Uji
Di `feature/main`, dengan `testImplementation` semua modul fitur (ditambah pemimpin). `KitWindow(floating) { KitPanes({ HomeUi(...) }, { EntryDetailUi(...) }, null) }`, dialog = `KitDialog` sesudahnya, lalu `shot("tablet-beranda", KitFrame.L, width = 1280, height = 800)`. Isi kiri, kanan, dan keadaan tiap gambar: `catatan/T-gambar.tsv` (l = kiri, r = kanan, dlg = dialog, pil = baris terpilih (`LocalPaneSelection provides EditTransactionScreen(id, type)`), y = gulir kiri). HP mendatar: `shot("uji-mendatar", KitFrame.L, width = 892, height = 412)`, dilihat di samping transaksi-baru-mendatar-l; nama gambarnya sendiri akan menagih semua gambar transaksi-baru.

## Fokus dan TalkBack
Urutan: rel (Beranda, Insight, Lainnya, +), panel kiri, panel kanan. Tiap bagian `isTraversalGroup`, panel punya `paneTitle` (judul layarnya). Ketuk baris kiri: fokus tetap di baris. Baris terpilih `selected = true`. Fokus awal dialog isian = angka.

## Beres kalau
1. 599, 600, 839, 840 dp: dock/1, rel/1, rel/1, rel/2. Memutar layar tidak menghilangkan pilihan, gulir, atau isian.
2. Tiga baris diketuk berurutan di Beranda, Kembali sekali: tidak melewati baris sebelumnya.
3. `Beranda | transaksi`, + lalu ketik 5.000, silang, Buang: transaksi di kanan tidak berubah.
4. `Beranda | Akun`, ketuk BCA, Kembali, 20 kali: tidak crash, gulir Akun tetap.
5. 840 dp huruf 1,3x: angka uang tidak terpotong. Benda utama tidak pernah lebih lebar dari 480.
