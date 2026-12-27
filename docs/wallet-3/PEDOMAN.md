# Pedoman desain Wallet 3.0
Semua pekerja UI membaca berkas ini dulu. Setiap butir dijawab ya atau tidak. Satu "tidak" = belum selesai.

## Urutan kebenaran
1. Kata terakhir Bahar. 2. Berkas spec. 3. Gambar di `gambar/`.
Token selalu dari 01, komponen dari `API.md` (rupanya di 02 sampai 05); spec layar hanya menambah yang khas.
Tidak ada di ketiganya: BERHENTI di bagian itu, tulis satu baris di `TANYA.md` (layar, keadaan, pertanyaan), lanjut ke bagian lain. Hapus, Batalin, bayar, skip, filter, total budget, simpan berkas sudah ada: `b 08 10.` Jangan mengisi sendiri, jangan meniru 2.0, jangan memakai bawaan Material.

## Rupa
1. Warna hanya dari `Kit.colors`. Warna lain hanya ada di kartu akun, ubin akun, dan logo layanan.
2. Uang masuk, uang keluar, over, telat, galat, hapus: tidak merah, tidak hijau. Uang masuk cukup "+".
3. Gelap: latar `000000`. Bukan 121212, tanpa tint elevasi, tanpa warna dinamis.
4. Kartu bank, e-wallet, dan Tunai: logo, nama, dan angka SELALU putih. Warna kartunya tetap. Akun yang warnanya dipilih pengguna: `inkOn(warna)`.
5. Huruf hanya `Kit.type`, Inter 500 dan 600. Tidak ada 400, 700, Roboto.
6. Daftar polos: tanpa kartu pembungkus, tanpa garis pemisah, tanpa garis warna di sisi kiri.
7. Satu layar = bar, satu angka besar, satu benda, daftar. Tidak ada kartu di dalam kartu.
8. Ikon hanya dari `aset/drawable` lewat `KitIcons`. Tidak ada Icons.Default, tidak menggambar ikon sendiri.
9. Benda (dompet, koin, spiral, struk, kalender, amplop, toples, karcis) disalin dari `kode/benda`, tidak disederhanakan.
10. Tidak ada teks yang tidak tertulis di spec: tanpa subjudul, kalimat penjelas, petunjuk, atau lencana tambahan.

## Tingkah
11. Tanpa ripple. Ditekan = latar `sf` (baris) atau skala .97 (tombol).
12. Seluruh baris bisa diketuk; sentuhan minimal 48 dp.
13. Lembar `KitSheet`, popup `ConfirmPopup`, kabar `KitToast`. Bukan ModalBottomSheet, AlertDialog, Snackbar. Tidak pernah dua lapis.
14. Ganti pilihan, periode, atau isi: tidak ada benda lain yang bergeser.
15. Gerak hanya `KitCurve` dan `KitTime`. Tanpa spring, tanpa pantulan. Hanya posisi, skala, alfa.
16. Hide saldo: tidak ada uang yang terbaca, juga di TalkBack, popup, toast.
17. Angka uang tidak pernah terpotong. Nama yang mengalah.
18. Teks dari `teks/` lewat stringResource, dua bahasa. Tanpa titik tengah, tanpa tanda pisah panjang, tanpa emoji. Minus "−".

Contoh benar dan salah: `gambar/benar-salah.webp`.

## Gerbang tiap layar
Widget dan PDF tidak lewat a sampai c: ikuti bagian "Uji" di spec-nya, lalu lihat hasilnya.
a. `bash alat/cek-kit.sh <folder layar>` = 0 temuan.
b. Uji Paparazzi dengan `KitShot`, data dari `kode/uji/`: terang 412x892, gelap 412x892, 360x780 huruf 1,3, dan tiap keadaan yang punya gambar di spec.
c. `bash alat/banding-semua.sh <folder snapshot> <folder hasil>` keluar 0: semua LOLOS, tanpa PERINGATAN (cara: `kode/uji/README.md`; satu gambar: `python3 alat/banding.py <snapshot> <gambar spec> hasil.png`). Toleransi: tepi benda dan baris 1 dp, garis dasar teks 2 dp, warna 3 per 255.
d. Buka gambar hasilnya dan LIHAT: susunan, teks, ikon, jarak sama. LOLOS dari skrip saja belum cukup.
e. "Beres kalau" di spec layar terpenuhi.
Tidak lolos: perbaiki kodenya, bukan gambar, spec, atau toleransi.
