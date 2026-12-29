# Progress Wallet 3.0

Keadaan 29 Desember 2026, 15.06 WIB. Cabang `wallet-3-grok`. PR [#11](https://github.com/bahawww/wallet/pull/11) terbuka, base `wallet-3`.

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
| 6 langkah 2: dua panel | Kode ada. Gerbang gambar dan perangkat belum lulus |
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
- 22 shot `tablet-*` ada, termasuk akun, kategori, tren, laporan, langganan, budget, lainnya, setting, kosong, dan 840 besar.
- `uji-lapisan-t` direkam ulang setelah Bahar setuju.
- Gambar HP modul yang diubah: verify lulus, snapshot lama tidak direkam ulang.

## Belum

Gerbang RENCANA tahap 6: 22 gambar `tablet-*` LOLOS. `cek.py` sekarang: LOLOS 0, HALUS 6, GAGAL 16.

HALUS: `tablet-840-besar-l`, `tablet-lainnya-l`, `tablet-laporan-l`, `tablet-setting-l`, `tablet-tegak-l`, `tablet-mendatar-l`.

GAGAL langkah 1: `tablet-beranda-l/d`, `tablet-form-d`, `tablet-lipat-l`, `tablet-lipat-tambah-l`, `tablet-tambah-l/d`, `tablet-menu-l`, `tablet-lembar-l`.

GAGAL shot baru: `tablet-akun-l` 137, `tablet-kosong-l` 39, `tablet-tren-d` 56, `tablet-budget-l/d` 4, `tablet-kategori-l` 4, `tablet-langganan-l` 4.

HANDOVER “Urutan berikutnya”:

3. Samakan dengan gambar. Belum: keterangan baris kit masih `tnum`; pudar tanpa dock masih 30 dp, gambar 102 dp. Toast galat sudah ikut `galat-l`. Baris `TANYA.md` bertanda “ikut spec” yang soal rupa belum dibalik ke gambar.
4. Sisa GAGAL per layar. Belum ditutup.
5. Uji penuh. `assembleDebug` dan `detekt` LULUS. `testDebugUnitTest` penuh sempat timeout di `CategoriesViewModelTest` saat mesin penuh; diulang sendiri, LULUS. `verifyPaparazziDebug` masih merah: `tablet-tambah` L/D karena sel 76 dp, 7 gambar `LoansShot`, dan `SheetsPaparazziTest` account.

Sisa HANDOVER langkah 1: jarak kategori di dialog Transaksi baru sekitar 5 dp terlalu rapat; inset mentah di `EditCategoryPage` dan `EditAccountPage`; tombol papan HP mendatar 53 dp, gambar 40 dp.

`transaksi-baru-mendatar-l` sudah dilihat: susunan sama, nama kategori utuh. Tinggi tombol papan masih 53 dp.

## BELUM DICEK

- “Beres kalau” `07-tablet.md`: 599/600/839/840 dp, putar layar, tiga ketuk Beranda lalu Kembali, Buang di Transaksi baru, BCA 20 kali, huruf 1,3 di 840 dp.
- Daftar HANDOVER “Belum pernah dicoba di HP”.
- Mesin ini tidak punya `/dev/kvm`, jadi tidak ada emulator.

## Menunggu izin

- Rekam ulang `tablet-tambah-l/d` dan gambar acuan lama lain.
- Merge ke `main`, tag, rilis.
- CI PR #11: belum ada check yang terlapor.
