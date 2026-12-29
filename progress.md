# Progress Wallet 3.0

Keadaan 29 Desember 2026, 20.08 WIB. Cabang `cursor/fix-stage6-gagal-3966`, dari `wallet-3-grok`. PR [#12](https://github.com/bahawww/wallet/pull/12) terbuka, base `wallet-3-grok`. PR [#11](https://github.com/bahawww/wallet/pull/11) terbuka, base `wallet-3`.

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
- Keterangan baris kit tanpa `tnum`. Pudar halaman tanpa dock: inset nav + 30. AddOnly tetap 102.
- Tombol papan 40 dp kalau tinggi jendela di bawah 480 dp.
- `EditAccountPage` dan `EditCategoryPage` memakai `kitInsets()`.
- Ikon tagihan: `kitLogoOf`, kalau null ikon kategori (`06`). Arisan di `beranda-telat3-l` sekarang struk, HALUS.
- Jarak judul hari pertama di layar pendek 4 dp. Di `tablet-beranda-l` jarak ubin Telat ke "Hari ini" sekarang 16 dp, sama dengan gambar. Sebelumnya 20 dp.
- Gambar acuan lama dan `tablet-tambah` direkam ulang setelah izin.
- `transaksi-baru-mendatar-l` dilihat: susunan sama, nama kategori utuh, tombol papan 40 dp.
- `tablet-form-d` LOLOS. Kartu BCA di panel kiri tidak naik, sesuai gambar.
- Mode besar: panah lipat Telat di baris nama. Panah `opens` tetap di tengah kanan. `beranda-huruf160-l` HALUS. `akun-besar-l` tetap HALUS.
- Baris ajakan layar pendek min 58. Judul `tablet-kosong-l` dekat gambar. Sisa kotak di teks saku.
- `akun-kosong-l`: ikon `kit_card` 24, sama dengan gambar.
- Pill "Skip semua" di Langganan sisi 12. `langganan-telat2-l` dan `langganan-skipsemua-l` tidak lagi GAGAL.
- Halaman tanpa dock: pudar bawah inset nav + 30, sesuai `02` dan gambar `saldo-*`. AddOnly tetap 102.

## Belum

Gerbang RENCANA tahap 6: 22 gambar `tablet-*` LOLOS. `cek.py` tablet sekarang: LOLOS 1, HALUS 10, GAGAL 11.

`cek.py` lain, 20.08 WIB: Beranda LOLOS 1, HALUS 25, GAGAL 4. Akun LOLOS 9, HALUS 34, GAGAL 0. Langganan LOLOS 6, HALUS 36, GAGAL 3.

HALUS: `tablet-840-besar-l`, `tablet-kategori-l`, `tablet-lainnya-l`, `tablet-langganan-l`, `tablet-laporan-l`, `tablet-lipat-tambah-l`, `tablet-mendatar-l`, `tablet-setting-l`, `tablet-tambah-d`, `tablet-tegak-l`.

LOLOS: `tablet-form-d`.

GAGAL: `tablet-akun-l` 24, `tablet-beranda-l/d` 24, `tablet-budget-l/d` 4, `tablet-kosong-l` 8, `tablet-lembar-l` 13, `tablet-lipat-l` 24, `tablet-menu-l` 261, `tablet-tambah-l` 10, `tablet-tren-d` 52.

Yang masih terukur:
- `tablet-beranda-l/d`, `tablet-akun-l`, `tablet-lipat-l`, `tablet-tambah-l`, `tablet-lembar-l`, `tablet-kosong-l`: teks saku snapshot sekitar 2 px lebih tinggi daripada gambar. Padding saku pendek 15 dp sama dengan paket desain. `beranda-l` HALUS dengan geser yang sama.
- `tablet-budget-l/d`: angka "1.280.000" sama, beda di tepi raster angka.
- `tablet-menu-l`: blur gambar tidak tergambar di Paparazzi.
- `tablet-tren-d`: batang gambar berakhir sekitar y 743, snapshot y 751. Telepon `tren-d` batang snapshot y 751, gambar y 752. Menggeser `DailyBars` akan merusak gambar telepon.
- `beranda-kosong-k`: sisa kotak di teks saku, judul ajakan dekat gambar.
- `beranda-minus-k` 7, `beranda-panjang-k` 1: geser kecil di -k.
- `tombol3-beranda-l`: tombol navigasi sistem tidak tergambar di Paparazzi.
- Folder akun: GAGAL 0, termasuk semua `saldo-*` dan `akun-kosong-l`.
- Folder langganan: `langganan-*` tidak lagi GAGAL. Sisa GAGAL `semua-jadwal-k` 4, `semua-jadwal-hapus-l` 27, `semua-jadwal-tahan-d` 4.

Baris `TANYA.md` bertanda "ikut spec" yang soal rupa belum semua dibalik ke gambar.

## Uji

- `assembleDebug` dan `detekt`: LULUS
- uji unit modul yang diubah: LULUS. `CategoriesViewModelTest` timeout saat mesin penuh, diulang sendiri, LULUS
- `verifyPaparazziDebug` modul yang snapshot-nya berubah: LULUS
- `cek-kit` berkas layar yang diubah: LOLOS

## BELUM DICEK

- "Beres kalau" `07-tablet.md`: 599/600/839/840 dp, putar layar, tiga ketuk Beranda lalu Kembali, Buang di Transaksi baru, BCA 20 kali, huruf 1,3 di 840 dp.
- Daftar HANDOVER "Belum pernah dicoba di HP".
- Mesin ini tidak punya `/dev/kvm`, jadi tidak ada emulator.

## Menunggu izin

- Merge ke `main`, tag, rilis.
- CI PR #11 dan PR #12: belum ada check yang terlapor.
