# Progress Wallet 3.0

Keadaan 29 Desember 2026, 16.42 WIB. Cabang `wallet-3-grok`. PR [#11](https://github.com/bahawww/wallet/pull/11) terbuka, base `wallet-3`.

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
| 6 langkah 3: engsel | Boleh ditunda. Belum dikerjakan |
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
- Keterangan baris kit tanpa `tnum`. Pudar tanpa dock 102 dp.
- Tombol papan 40 dp kalau tinggi jendela di bawah 480 dp.
- `EditAccountPage` dan `EditCategoryPage` memakai `kitInsets()`.
- Ikon tagihan pemasukan memakai ikon kategori, sesuai gambar Gaji dan Freelance.
- Jarak judul hari pertama di layar pendek 4 dp. Di `tablet-beranda-l` jarak ubin Telat ke "Hari ini" sekarang 16 dp, sama dengan gambar. Sebelumnya 20 dp.
- Gambar acuan lama dan `tablet-tambah` direkam ulang setelah izin.
- `transaksi-baru-mendatar-l` dilihat: susunan sama, nama kategori utuh, tombol papan 40 dp.

## Belum

Gerbang RENCANA tahap 6: 22 gambar `tablet-*` LOLOS. `cek.py` sekarang: LOLOS 0, HALUS 10, GAGAL 12.

HALUS: `tablet-840-besar-l`, `tablet-kategori-l`, `tablet-lainnya-l`, `tablet-langganan-l`, `tablet-laporan-l`, `tablet-lipat-tambah-l`, `tablet-mendatar-l`, `tablet-setting-l`, `tablet-tambah-d`, `tablet-tegak-l`.

GAGAL: `tablet-akun-l` 24, `tablet-beranda-l/d` 24, `tablet-budget-l/d` 4, `tablet-form-d` 64, `tablet-kosong-l` 39, `tablet-lembar-l` 13, `tablet-lipat-l` 24, `tablet-menu-l` 261, `tablet-tambah-l` 10, `tablet-tren-d` 52.

Yang masih terukur:
- `tablet-beranda-l`: teks saku snapshot 2 sampai 5 px lebih tinggi daripada gambar. Pintu 2 px lebih rendah.
- `tablet-kosong-l`: "Isi saldo Tunai" snapshot 8 px lebih rendah. Gambar dan snapshot sama-sama tidak menampilkan "Catat transaksi pertama".
- `tablet-budget-l/d`: angka "1.280.000" sama, beda di tepi raster angka.
- `tablet-menu-l`: blur gambar tidak tergambar di Paparazzi.
- `tablet-tren-d`: batang hari yang ditahan sejajar dalam 1 px. Sisa kotak di chart belum ditutup.
- `beranda-kosong-k`: baris kedua snapshot masih lebih rendah daripada gambar.

Baris `TANYA.md` bertanda "ikut spec" yang soal rupa belum semua dibalik ke gambar.

## Uji

- `assembleDebug` dan `detekt`: LULUS
- uji unit modul yang diubah: LULUS. `CategoriesViewModelTest` timeout saat mesin penuh, diulang sendiri, LULUS
- `verifyPaparazziDebug`: snapshot cocok. Satu putaran penuh timeout di `CategoriesViewModelTest`; diulang sendiri, LULUS
- `LoansShot` dan `SheetsPaparazziTest` lulus setelah rekam ulang

## BELUM DICEK

- "Beres kalau" `07-tablet.md`: 599/600/839/840 dp, putar layar, tiga ketuk Beranda lalu Kembali, Buang di Transaksi baru, BCA 20 kali, huruf 1,3 di 840 dp.
- Daftar HANDOVER "Belum pernah dicoba di HP".
- Mesin ini tidak punya `/dev/kvm`, jadi tidak ada emulator.

## Menunggu izin

- Merge ke `main`, tag, rilis.
- CI PR #11: belum ada check yang terlapor.
