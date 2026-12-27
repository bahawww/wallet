# Ringkasan satu bulan (S.bulan)
Gambar: bulan-l, -d, -k (360, 1,3x), -kini-l, -pertama-l, -hide-l
2.0: tidak ada | hitungan dari TrendsCalculator.history | Screen BARU `MonthSummaryScreen(month)`, di feature/trends
Dibuka dari baris "Ringkasan" di Beranda saat bulan lampau dipilih (tablet: juga titik bulan di Tren). Push.

## Susunan
KitBar: Kembali, BarTitle nama bulan, kanan kosong, angka mini. Tanpa dock, tanpa +, tanpa Segmented.
1. BigNumber di 104, padding 14/28. Label "Pengeluaran".
2. Kertas bulan, 10 di bawahnya, di tengah, lebar 148, tinggi 117,2 + 13k (k 1: 130,2; 1,3: 134,1), `paperPad` r 22, `wireRings(3)` dengan padding mendatar 2 (ring 30 dari sisi, naik 9). Padding 22 atas, 14 bawah. Isi di tengah: tahun (4 + 10k) px w500 on2, baris 1,3; bulan 3 huruf 58 w600, baris 76, ls -.06em, on, TIDAK ikut skala huruf. Diam, tidak bisa diketuk.
3. 38 di bawahnya, empat baris min 52, padding tegak 6, tanpa ubin, tidak bisa diketuk: label 16sp w500 on2, nilai 16sp w500 on tabular rata kanan, jarak min 12. Tidak muat: nilai turun ke baris sendiri, rata kanan.

| Baris | Nilai |
|---|---|
| "vs Oktober" (bulan sebelumnya, tanpa tahun) | pengeluaran bulan ini - bulan sebelumnya, bertanda, 0 = "0" |
| "Pemasukan" | bertanda |
| "Selisih" | pemasukan - pengeluaran, bertanda |
| "Saldo akhir bulan"; bulan berjalan dan bulan depan "Saldo sekarang" | total saldo di akhir periode itu; minus "−" |

## Keadaan
| Keadaan | Yang berubah |
|---|---|
| Bulan sebelumnya tanpa transaksi | "vs September" nilainya "−" (U+2212, k3_month_none), dibaca "belum ada data" |
| Bulan ini tanpa transaksi, juga bulan depan | 0; Pemasukan "0"; Selisih "0"; "vs" tetap dihitung; saldo tetap |
| Bulan berjalan | sampai hari ini, dibanding bulan sebelumnya PENUH (beda dengan Kategori) |
| Awal bulan bukan 1 | bar "25 Nov – 24 Des"; kertas dan "vs" memakai nama bulan (04b) |
| Memuat > 250 ms | `BigNumber(null)`, label tetap; nilai baris = garis Skeleton 64; kertas dan label langsung tampil |
| Gagal | angka dan nilai jadi garis on3 (.52 x .075 em hurufnya, nilai rata kanan); toast galat "Ringkasan belum bisa dimuat" + "Coba lagi" |
| Hide saldo | angka besar dan keempat nilai titik, juga "vs" |
| Hide pemasukan | Pemasukan, Selisih titik |
| Angka besar | BigNumber mengecil; nilai baris tidak dipotong |

## Sentuhan
| Apa | Akibat |
|---|---|
| Judul | PeriodSheet. Bulan: ganti di tempat. Pilihan bukan bulan: pakai lalu kembali ke Beranda |
| Geser judul mendatar > 32 | bulan sebelah |
| Kembali | Beranda; periodenya = bulan terakhir yang dilihat di sini |

Periodenya periode bersama. Filter Insight TIDAK berlaku di sini.

## Hitungan
Pengeluaran dan pemasukan: semua akun, tanpa transfer, mata uang utama (08-data.md). Rentang bulan dari 04b. Saldo = tren.md butir 6 (akun dalam total).

## Gerak
Ganti bulan: isi lama alfa 1 ke 0 .2 s ease-out di atas isi baru, isi baru 0 ke 1 .28 s tunda .06 ease-out. Isi lama tetap sampai angka baru siap. Letak sama persis, tidak ada yang bergeser; judul dan angka mini langsung.

## Aksesibilitas
Kertas dihilangkan dari TalkBack (bulannya sudah di judul). Tiap baris satu simpul: "vs Oktober, minus 350.000".

## Data
PeriodSheet: `MonthlySpendingUseCase` (08 butir 10).
Ada: `MonthTrend.income/expense/balance` untuk bulan itu dan sebelumnya. Untuk bulan di luar 120 atau di depan: hitung lewat fungsi yang sama dengan rentangnya. ViewModel baru, membaca `ivyContext.selectedPeriod`; `month` terisi (panel kanan tablet): bulan itu, periode bersama tidak dibaca dan tidak diubah. Tidak ada kolom baru.

## Beres kalau
1. November: 4.750.000; −350.000; +6.000.000; +1.250.000; 6.710.000.
2. Oktober 2025: 5.400.000; "−"; +5.500.000; +100.000; 100.000.
3. Desember: vs November −490.000, "Saldo sekarang" 12.450.000. Awal bulan 25: 5.165.000, vs November +14.300.
4. Angka sama dengan Tren lembar Selisih dan Total saldo bulan itu.
