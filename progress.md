# Progress Wallet 3.0

Keadaan 29 Desember 2026, 21.04 WIB. Cabang `cursor/fix-stage6-gagal-3966`, dari `wallet-3-grok`. PR [#12](https://github.com/bahawww/wallet/pull/12) terbuka, base `wallet-3-grok`. PR [#11](https://github.com/bahawww/wallet/pull/11) terbuka, base `wallet-3`.

Tujuan sesi: selesaikan tahap 1–6. Tahap 7 belum. Merge ke `main`, tag, dan rilis menunggu izin.

`HANDOVER.md` masih menulis posisi 28 Desember (langkah 2 belum). Berkas ini yang mencatat posisi sekarang.

## Tahap

| Tahap | Keadaan |
|---|---|
| 0 sampai 3 | Selesai |
| 4 Lainnya, App lock, Intro | Layar selesai |
| 5 Widget | Kode selesai |
| 5 Notifikasi, splash, shortcut | Kode selesai, belum dilihat di HP |
| 6 langkah 1: rel, dialog, HP mendatar | Kode selesai |
| 6 langkah 2: dua panel | Kode ada. Gerbang 22 gambar `tablet-*` LOLOS belum lulus |
| 6 langkah 3: engsel | Kode ada. Disimulasikan di Paparazzi. Perangkat lipat belum |
| 7 bersih-bersih, versi, uji naik | Belum, sesuai permintaan |

## Sudah di langkah 2

- Jendela lebar >= 840 dp dan tinggi >= 480 dp memakai dua panel.
- `DayScreen` di modul trends, cabangnya di `IvyNavGraph.kt`.
- Lima akar tab mengisi pilihan bawaan di panel kanan.
- Tanda terpilih di baris, tagihan Beranda, kartu akun, amplop, dan benda daftar lain.
- ChartScrub di dua panel: 120 ms saat jari masih di chart, langsung saat jari lepas.
- Form di bawah layar lain tidak mengambil tombol kembali layar itu.
- Sel kategori Transaksi baru dua kolom 76 dp.
- Amplop Budget di panel kiri memakai jarak kolom 18 dp.
- Keterangan baris kit tanpa `tnum`. Pudar halaman tanpa dock: inset nav + 30. AddOnly tetap 102.
- Tombol papan 40 dp kalau tinggi jendela di bawah 480 dp.
- `EditAccountPage` dan `EditCategoryPage` memakai `kitInsets()`.
- Ikon tagihan: `kitLogoOf`, kalau null ikon kategori (`06`).
- Jarak judul hari pertama di layar pendek 4 dp.
- Gambar acuan lama dan `tablet-tambah` direkam ulang setelah izin.
- `tablet-form-d` dan `tablet-lembar-l` LOLOS.
- Teks saku di panel turun 3 dp. Label `tablet-beranda-l` sekarang di y 636, sama dengan gambar. Gambar HP tidak berubah: `verifyPaparazziDebug` Beranda LULUS.

## Sudah di langkah 3

- `androidx.window` 1.5.1. Engsel hanya dipakai kalau `isSeparating` dan setengah terbuka.
- Engsel tegak: dua panel dipisah di engsel. Separuh kiri − 80 < 360: dock di separuh kiri. Separuh < 320: satu panel.
- Engsel mendatar: form penuh jendela, isi di atas, papan dan Simpan di bawah. Dialog dan lembar lain di separuh bawah.
- Uji unit aturan engsel di `TabletLayoutTest` LULUS.
- Simulasi Paparazzi: 599 dock, 600 dan 839 rel satu panel, 840 dua panel. Engsel buku memisah di engsel. Separuh kiri sempit: dock hanya di separuh kiri. Separuh di bawah 320: satu panel. Engsel meja: isian di atas, papan di bawah, lembar di separuh bawah.
- Tiga ketuk kiri lalu satu Kembali, Buang isian, dan BCA 20 kali: uji tumpukan LULUS.

## Belum

Gerbang RENCANA tahap 6: 22 gambar `tablet-*` LOLOS. `banding-semua.sh` tablet: 2 dari 22 LOLOS. `cek.py` tablet: LOLOS 2, HALUS 16, GAGAL 4.

LOLOS: `tablet-form-d`, `tablet-lembar-l`.

HALUS: `tablet-akun-l`, `tablet-kategori-l`, `tablet-kosong-l`, `tablet-lipat-l`, `tablet-lipat-tambah-l`, `tablet-tambah-l`, `tablet-tambah-d`, `tablet-beranda-l`, `tablet-beranda-d`, `tablet-840-besar-l`, `tablet-lainnya-l`, `tablet-laporan-l`, `tablet-setting-l`, `tablet-mendatar-l`, `tablet-langganan-l`, `tablet-tegak-l`.

GAGAL: `tablet-budget-l/d` 4, `tablet-menu-l` 263, `tablet-tren-d` 52.

Yang masih terukur:
- `tablet-budget-l/d`: angka "1.280.000" sama, beda di tepi raster angka.
- `tablet-menu-l`: blur gambar tidak tergambar di Paparazzi.
- `tablet-tren-d`: batang gambar berakhir sekitar y 743, snapshot y 751. Telepon `tren-d` batang snapshot dan gambar sama. Menggeser `DailyBars` akan merusak gambar telepon.
- 16 gambar HALUS lolos cek halus, gagal banding ketat karena raster huruf. `KitType` dan `banding.py` tidak diubah.

## Uji

- `assembleDebug` dan `detekt`: LULUS
- uji unit `feature:main`, `shared:ui:navigation`, `shared:ui:core`: LULUS
- `verifyPaparazziDebug` Beranda: LULUS
- `verifyPaparazziDebug` `shared:ui:testing`: `kom-dasar-l` dan `kom-dasar-d` gagal. Kegagalan yang sama ada di HEAD sebelum ubahan ini.

## BELUM DICEK

- Putar layar di activity sungguhan: pilihan, gulir, dan isian.
- Buang di Transaksi baru: angka transaksi di panel kanan, di luar tumpukan.
- Gulir Akun setelah BCA 20 kali, di layar sungguhan.
- Engsel dari `FoldingFeature` di perangkat lipat. Simulasi memberi `LocalKitFold` langsung.
- Daftar HANDOVER "Belum pernah dicoba di HP".
- Mesin ini tidak punya `/dev/kvm`, jadi tidak ada emulator.

## Menunggu izin

- Merge ke `main`, tag, rilis.
- CI PR #11 dan PR #12: belum ada check yang terlapor.
