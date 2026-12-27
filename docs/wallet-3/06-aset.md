# 06 Aset
Gambar: gambar/aset-ikon.webp, aset-kategori.webp, aset-logo.webp, aset-ikon-aplikasi.webp. Semua berkas siap salin. Jangan menggambar atau mengunduh ikon lain.

## Salin ke mana
Tabel lengkap dan skrip salin: `kode/README.md`.
| Dari `aset/` | Ke repo |
|---|---|
| `drawable/*.xml` (75 antarmuka, 359 kategori), `logo-layanan/*.xml` | `shared/ui/core/src/main/res/drawable/` |
| `values/`, `values-in/kit_icon_names.xml` (nama 357 ikon + 17 kelompok) | `shared/ui/core/src/main/res/` sama namanya; yang `-in` juga ke `values-id/` |
| `kode/KitIcons.kt`, `kode/KitLogos.kt` | `shared/ui/core/src/main/java/com/ivy/ui/kit/` |
| `logo-bank/drawable/*.xml`, `logo-bank/LISENSI.md` | modul baru `shared/ui/logo` (di bawah) |
| `ikon-aplikasi/**` | `app/src/main/res/`, KECUALI `kit_notification.xml` dan `drawable-nodpi/kit_app_icon.webp`: ke `shared/ui/core/src/main/res/` |
| `lisensi/*.txt` | `docs/licenses/` |

Berkas `.tsv` = sumber yang bisa dibaca orang; isinya sudah ada di kode, tidak perlu disalin.

## Ikon antarmuka: `R.drawable.kit_<nama>`
- Nama mockup `i-b-edit` = `kit_b_edit` (strip jadi garis bawah). 24 dp, satu warna: selalu `Icon(painterResource(..), tint = Kit.colors.on)` atau warna di spec komponen.
- Bar atas: `kit_b_edit`, `kit_b_trash`, `kit_b_copy`, `kit_b_template`, `kit_b_calc`, `kit_sort` (garis tebal). Di isi, menu, popup: `kit_edit`, `kit_trash`, `kit_copy`, `kit_template`, `kit_calc`. Urutkan selalu `kit_sort`.
- Dock: tidak aktif `kit_home_o`, `kit_chart_o`, `kit_more_o`; aktif `kit_home`, `kit_chart`, `kit_more`.
- `kit_left`, `kit_right`, `kit_bksp`, `kit_undo`, `kit_list` sudah `autoMirrored` (bahasa Arab). `kit_in`, `kit_out`, `kit_transfer` tidak dibalik.

## Ikon kategori, akun, goal: `R.drawable.kit_cat_<nama>`
- Pemilih ikon (IconSheet): `KitIconGroups` = 17 kelompok, 357 ikon, urutannya sama dengan layar. Cari: `KitIcon.matches(query, label)`.
- Bawaan: kategori tanpa ikon `kit_cat_tag`; Tanpa kategori `kit_cat_question`; Transfer `kit_cat_transfer`; transaksi atau template berkategori yang namanya memuat "kopi" `kit_cat_kopi`; goal tanpa ikon `goalIconOf(nama)` (goal-baru.md); pinjaman `kit_cat_hand_coins`.
- Akun menurut tipe: Bank `kit_cat_bank`, E-wallet `kit_cat_dompet`, Tunai `kit_cat_koin`, Tabungan `kit_cat_tabungan`, Kartu kredit `kit_cat_credit_card`.

## Data 2.0 tetap hidup
- Kolom `icon` (akun, kategori, tag, goal, pinjaman) berisi teks nama ikon. JANGAN diubah: tanpa migrasi, tanpa menulis ulang. Pemetaan hanya waktu tampil: `kitIconOf(saved)`. Jadi backup 2.0 bisa dibuka di 3.0 dan sebaliknya.
- 385 nama 2.0 (semua `ic_custom_*` dan `ic_vue_*`, dengan atau tanpa awalan, huruf besar, spasi) sudah punya pasangan: `ikon-lama-ke-baru.tsv`. Nilai asing = `kit_cat_tag`. Null = pakai bawaan di atas.
- Pilihan baru disimpan sebagai `KitIcon.id`, mis. `kit_cat_pizza` (lolos aturan `IconAsset`). Di 2.0 nama ini tidak dikenal, jadi 2.0 menampilkan ikon bawaannya, tidak rusak.
- IconSheet untuk data lama: yang terpilih = hasil `kitIconOf`. Simpan tanpa memilih ikon = nilai lama tetap.
- Hentikan pencarian lewat `getIdentifier` (`ItemIcon.kt`). Setelah tidak ada yang merujuk, hapus drawable `ic_custom_*` dan `ic_vue_*`.

### Warna lama (`ColorInt`, kolom `color`): juga tidak ditulis ulang. Kode: `kitCardColor(nama, nilai)` di KitLogos.kt
| Milik | Di 3.0 |
|---|---|
| Kategori, tag, goal, pinjaman | Tidak ditampilkan (hitam putih). Nilai lama dibiarkan. Data baru: `0xFF77777E` |
| Akun | Warna kartu, urut: (1) nilai = salah satu dari 8 warna kartu 3.0: pakai itu; (2) `kitBankOf(nama)` ada: warna merek, tinta putih; (3) selain itu petakan ke 8 warna |

- 8 warna kartu (kartu / ubin bila beda): Merah `#C93039`, Kuning `#F0C44F` / `#C08A12`, Hijau `#1B7F42`, Tosca `#0B7C88`, Biru `#2457D6`, Ungu `#6350E0`, Abu-abu `#DCDDE2` / `#8B8D97`, Hitam `#2B2B30`.
- Langkah 3 (HSL): max dikurangi min RGB < 0,1: l > 0,5 Abu-abu, lainnya Hitam. Hue (derajat): < 18 atau >= 315 Merah; <= 70 Kuning; < 162 Hijau; < 196 Tosca; < 240 Biru; lainnya Ungu. Hasil untuk 51 warna pemilih 2.0: `warna-lama-ke-baru.tsv` (pakai untuk uji unit).
- Memilih warna di Edit akun menyimpan nilai itu. Melepas pilihan pada akun bermerek menyimpan warna mereknya.
- Tinta di atas kartu atau ubin berwarna merek (`kitBankOf`, Tunai termasuk): selalu putih (keputusan pemilik 27 Des, jangan dihitung kontrasnya). Warna pilihan pengguna: putih kalau kontras putih >= 4,5:1, selain itu `#151516`.

## Logo layanan (langganan): `kitLogoOf(nama)`
Urutan: nama sama persis, awalan nama + spasi ("YouTube Premium" = YouTube), nama umum (Gym, Air, Domain), kata kunci (listrik, pulsa, wifi, bpjs). Null = ikon kategorinya, tanpa kategori = huruf pertama.
Sisi logo = `part` x sisi ubin, `ContentScale.Fit`. Latar ubin `Kit.colors.tb`. Tint: `Original` tidak ditint; `WhiteInDark` putih di gelap; `On` = `Kit.colors.on`. Gelap mengikuti tema aplikasi (`darkRes`), bukan folder `night`. Di JarSticker (kertasnya tidak ikut tema): `On` dan `WhiteInDark` = `tint` yang diberikan stiker, `Original` tetap `res` tanpa `darkRes`.

## Merek kartu akun: `kitBankOf(nama)` (13 merek + Tunai)
- Tint = tinta kartu. Tinggi = `height` dp x skala huruf (batas skala di spec kartu), lebar = tinggi x `ratio`. `contentDescription` = nama akun; nama tidak ditulis lagi.
- Merek = WARNA: "BCA 2" tetap warna BCA, "Cash" = Tunai. LOGO hanya kalau `showsLogo(nama)`: nama sama persis, huruf besar diabaikan. "BCA 2", Tunai, dan yang tidak cocok = ikon akun + nama.
- Tabel: `logo-bank/logo.tsv`. Simple Icons 16.41.0 hanya punya Gojek (bukan logo GoPay) dan Shopee (bukan ShopeePay), jadi semua 13 logo dari idn-finlogos.

### Modul `shared/ui/logo`
`include(":shared:ui:logo")`; `plugins { id("ivy.feature") }`; `namespace = "com.ivy.ui.logo"`; isi hanya `src/main/res/drawable`, `LISENSI.md`, tanpa kode dan tanpa dependensi proyek. `shared/ui/core` memakai `implementation(projects.shared.ui.logo)`. Mengganti atau mencabut satu logo = satu berkas + satu baris di `KitLogos.kt`. Isinya: 13 `kit_bank_*`, 4 `kit_nc_*` (Disney+, Prime Video).

## Ikon aplikasi, notifikasi, splash, shortcut, widget
- `mipmap-anydpi/ic_launcher.xml` menggantikan yang lama. Belakang = gradien XML, depan = webp 432 px (bayangan kabur tidak bisa di VectorDrawable), monokrom = XML. Gambar di dalam lingkaran aman 66 dp. `ic_launcher_foreground`, `ic_launcher_monochrome`, warna `ic_launcher_background` sudah dihapus pemimpin.
- Notifikasi: `setSmallIcon(R.drawable.kit_notification)`, `setColor` `#111112`, hapus `setColorized(true)`. Ganti juga `ic_notification` di manifest; ikon ubin panel cepat sama.
- Splash, `values-v31/styles.xml`, AppTheme yang sama + `android:windowSplashScreenBackground` (`#FFFFFF`; `values-night-v31` `#000000`), `android:windowSplashScreenAnimatedIcon` = `@drawable/kit_splash`. Di bawah Android 12 cukup `windowBackground` warna yang sama. `wallet_primary` = `pri` (#151516, `values-night` #F4F4F5). Tidak perlu pustaka.
- Shortcut (`xml/shortcuts.xml`): ikon `kit_shortcut_out`, `kit_shortcut_in`, `kit_shortcut_transfer`; urut dan teks: Tambah pengeluaran, Tambah pemasukan, Transfer antar akun. Intent dan id lama tetap. Baris "Widget" di gambar milik launcher, bukan kita.
- Widget: tombol `kit_in`, `kit_out`, `kit_transfer`; centang `kit_check`; kosong `kit_plus`; ubin template = ikon kategori. Warnai lewat `android:tint` di layout.
- Di dalam aplikasi (pembuka, layar kunci): `kit_app_icon`, potong sudut 28% di Compose. `wallet_logo` di daftar impor diganti ini.

## Lisensi (tambahkan ke layar Attributions)
| Aset | Sumber | Lisensi |
|---|---|---|
| `kit_*` antarmuka, `kit_cat_*`, `kit_svc_*` | Phosphor Icons 2.1.1 | MIT |
| `kit_brand_*` | Simple Icons | CC0 1.0 |
| `kit_brand_canva` | Devicon | MIT |
| `kit_brand_chatgpt` | Bootstrap Icons | MIT |
| `kit_bank_*`, `kit_nc_*` | idn-finlogos 2.5.0 | CC BY-NC 4.0, hanya nonkomersial |
| ikon aplikasi, notifikasi, splash | gambar sendiri | ikut aplikasi |

Semua nama dan logo merek tetap milik pemiliknya; dipakai hanya untuk mengenali akun dan layanan, bukan tanda kerja sama.

## Beres kalau
1. Uji unit: tiap baris `ikon-lama-ke-baru.tsv` dan `warna-lama-ke-baru.tsv` memberi hasil yang sama.
2. Impor backup 2.0, ekspor lagi: kolom `icon` dan `color` tidak berubah.
3. Tidak ada `getIdentifier` untuk ikon.
4. Ikon aplikasi, ikon bertema, notifikasi sama dengan gambar/aset-ikon-aplikasi.webp.
5. APK terbangun setelah `shared/ui/logo` diganti berkas lain bernama sama.
