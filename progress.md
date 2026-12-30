# Progress Wallet 3.0

Keadaan 30 Desember 2026. Cabang `wallet-3` memuat tahap 0 sampai 7. Gerak Insight ada di cabang `wallet-3-animasi`, PR #13, belum digabung. Merge ke `main`, tag, dan rilis menunggu izin Bahar.

| Tahap | Keadaan |
|---|---|
| 0 sampai 6 | Kode selesai. Tablet dan HP lipat hanya diuji lewat gambar dan uji unit, tidak ada perangkatnya |
| 7 bersih-bersih, versi 3.0 (216) | Selesai |
| 7 uji naik 2.0 ke 3.0 | LULUS di emulator Android 11, lihat `docs/wallet-3/JURNAL.md` |
| 7 backup dan pulihkan lewat layar | Belum: emulator tanpa aplikasi Files. Bahar mencobanya di HP |
| 7 daftar "Cek Bahar di HP" (`RENCANA.md`) | Belum |
| Gerak Insight: Kategori, Tren, Laporan | Kode di `wallet-3-animasi`. Gerak di HP BELUM DICEK |

## Gerak Insight

POIN 1. Bar judul dan pemilih tab diam. Penanda putih meluncur 340 ms. Isi di bawah pemilih masuk 20 dp, 320 ms, `KitCurve.Move`. Arah mengikuti tab tujuan, termasuk ke kiri. Gulir halaman baru mulai dari atas. `MainScreen` Beranda, Insight, Lainnya tidak diubah. Halaman kategori satu akun tidak memakai gerak ini.

Commit di `wallet-3-animasi`:
- `05d4bb41` bar dan pemilih diam, isi di bawahnya bergerak
- `e98b92c8` arah geser mengikuti tab tujuan
- `92d0f676` tata letak muat Laporan ditahan sampai geser tab selesai

Yang dikerjakan:
- `AnalysisPages` tidak lagi memudarkan seluruh halaman. Penanda `Segmented` hidup di luar halaman yang berganti.
- Isi Kategori, Tren, dan Laporan masuk lewat `insightEnter`.
- Pindah ke Laporan: kertas muat dan balok angka tampil tanpa tunda 250 ms, supaya ikut geser.
- Kalau data Laporan datang di tengah geser, tata letak muat tetap sampai geser 320 ms selesai.
- Beda dengan spec dicatat di `docs/wallet-3/TANYA.md`.

## Uji gerak

- `cek-kit.sh feature`: 0 temuan
- uji unit, `verifyPaparazziDebug`, dan `detekt` modul yang berubah: LULUS
- sesudah ubahan kit: semua modul `testDebugUnitTest verifyPaparazziDebug detekt --continue`: LULUS
- `assembleDemo`: LULUS
- Uji gambar hanya keadaan akhir. Gambar tidak direkam ulang.
- Rekaman Paparazzi dipakai untuk melihat arah geser dan muat Laporan. Itu layoutlib, bukan HP.

## BELUM DICEK

- Gerak pindah Kategori, Tren, Laporan di HP. Bahar yang menilai.
- Buka Laporan pertama kali di HP: balok angka dan kertas ikut masuk, lalu isi siap sesudah penanda selesai.
- Kunjungan berikutnya ke Laporan di HP.
- Mesin ini tidak punya `/dev/kvm`, jadi tidak ada emulator.
- Daftar "Cek Bahar di HP" di `RENCANA.md`.
- Backup dan pulihkan lewat layar di HP.

## Menunggu izin

- Merge PR #13 ke `wallet-3`.
- Merge ke `main`, tag, rilis.
- CI PR #13: belum ada check yang terlapor.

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

## Uji tahap 6

- `assembleDebug` dan `detekt`: LULUS, sesudah perbaikan dock engsel
- uji unit `feature:main`, `shared:ui:navigation`, `shared:ui:core`: LULUS, sesudah perbaikan dock engsel
- `verifyPaparazziDebug` Beranda: LULUS, sesudah perbaikan dock engsel
- `verifyPaparazziDebug` `shared:ui:testing`: `kom-dasar-l` dan `kom-dasar-d` gagal. Kegagalan yang sama ada di HEAD sebelum ubahan ini. Cek ulang sesudah perbaikan dock: BELUM DICEK.
