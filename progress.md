# Progress Wallet 3.0

Keadaan 29 Desember 2026. Cabang `wallet-3` memuat semuanya, termasuk isi PR #11 dan #12. Merge ke `main`, tag, dan rilis menunggu izin Bahar.

| Tahap | Keadaan |
|---|---|
| 0 sampai 6 | Kode selesai. Tablet dan HP lipat hanya diuji lewat gambar dan uji unit, tidak ada perangkatnya |
| 7 bersih-bersih, versi 3.0 (216) | Selesai |
| 7 uji naik 2.0 ke 3.0 | LULUS di emulator Android 11, lihat `docs/wallet-3/JURNAL.md` |
| 7 backup dan pulihkan lewat layar | Belum: emulator tanpa aplikasi Files. Bahar mencobanya di HP |
| 7 daftar "Cek Bahar di HP" (`RENCANA.md`) | Belum |

Bagian di bawah ini catatan agent sebelumnya untuk tahap 6.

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
- Simulasi Paparazzi: 599 dock, 600 dan 839 rel satu panel, 840 dua panel. Huruf 1,3 di 840: angka `12.450.000` dan `28.000` utuh. Engsel buku memisah di engsel. Separuh di bawah 320: satu panel. Engsel meja: isian di atas, papan di bawah, lembar di separuh bawah.
- Simulasi pertama separuh kiri sempit menaruh dock di seluruh jendela. Sesudah perbaikan, dock dan tombol + hanya di separuh kiri, berhenti sebelum engsel 400 dp. Gambar HP Beranda tetap LULUS.
- Tiga ketuk kiri lalu satu Kembali, Buang isian, dan BCA 20 kali: uji tumpukan LULUS.
- Room `bc-99f4e840-5686-4a09-9d2a-7efadde6a55a` tidak bisa dibuka dari sesi ini. Isinya tidak dipakai.

## Belum

Gerbang RENCANA tahap 6: 22 gambar `tablet-*` LOLOS. Angka terakhir, sebelum perbaikan dock engsel: `banding-semua.sh` tablet 2 dari 22 LOLOS. `cek.py` tablet: LOLOS 2, HALUS 16, GAGAL 4. Gambar tablet datar tidak memakai engsel. Banding ulang sesudah perbaikan dock: BELUM DICEK.

LOLOS: `tablet-form-d`, `tablet-lembar-l`.

HALUS: `tablet-akun-l`, `tablet-kategori-l`, `tablet-kosong-l`, `tablet-lipat-l`, `tablet-lipat-tambah-l`, `tablet-tambah-l`, `tablet-tambah-d`, `tablet-beranda-l`, `tablet-beranda-d`, `tablet-840-besar-l`, `tablet-lainnya-l`, `tablet-laporan-l`, `tablet-setting-l`, `tablet-mendatar-l`, `tablet-langganan-l`, `tablet-tegak-l`.

GAGAL: `tablet-budget-l/d` 4, `tablet-menu-l` 263, `tablet-tren-d` 52.

Yang masih terukur:
- `tablet-budget-l/d`: angka "1.280.000" sama, beda di tepi raster angka.
- `tablet-menu-l`: blur gambar tidak tergambar di Paparazzi.
- `tablet-tren-d`: batang gambar berakhir sekitar y 743, snapshot y 751. Telepon `tren-d` batang snapshot dan gambar sama. Menggeser `DailyBars` akan merusak gambar telepon.
- 16 gambar HALUS lolos cek halus, gagal banding ketat karena raster huruf. `KitType` dan `banding.py` tidak diubah.

## Uji

- `assembleDebug` dan `detekt`: LULUS, sesudah perbaikan dock engsel
- uji unit `feature:main`, `shared:ui:navigation`, `shared:ui:core`: LULUS, sesudah perbaikan dock engsel
- `verifyPaparazziDebug` Beranda: LULUS, sesudah perbaikan dock engsel
- `verifyPaparazziDebug` `shared:ui:testing`: `kom-dasar-l` dan `kom-dasar-d` gagal. Kegagalan yang sama ada di HEAD sebelum ubahan ini. Cek ulang sesudah perbaikan dock: BELUM DICEK.

## BELUM DICEK

- Putar layar di activity sungguhan: pilihan, gulir, dan isian.
- Buang di Transaksi baru: angka transaksi di panel kanan, di luar tumpukan.
- Gulir Akun setelah BCA 20 kali, di layar sungguhan.
- Engsel dari `FoldingFeature` di perangkat lipat. Simulasi memberi `LocalKitFold` langsung.
- Daftar HANDOVER "Belum pernah dicoba di HP".
- Mesin ini tidak punya `/dev/kvm`, dicek lagi 22.13 WIB, jadi tidak ada emulator.
- Isi room `bc-99f4e840-5686-4a09-9d2a-7efadde6a55a`.

## Menunggu izin

- Merge ke `main`, tag, rilis.
- CI PR #11 dan PR #12: belum ada check yang terlapor.
