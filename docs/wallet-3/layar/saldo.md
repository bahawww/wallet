# Saldo akhir bulan (S.saldo)
Gambar: gambar/saldo-l, -d, -k, -huruf160-l, -januari-l, -bulan-l, -kosong-l, -hide-l; **BARU** baru/saldo-muat-l
2.0: lembar "Setelah pembayaran terencana" di AccountsSheets.kt DIGANTI | DuePaymentsAct DIPAKAI (diperluas) | Screen BARU `BalanceForecastScreen(month)`

## Susunan
Polos, tanpa dock dan +. Mulai di `month`, null = bulan ini.
1. KitBar: BarTitle nama bulan; mulai bulan ke-13 dengan tahun ("Desember 2027", tetapi "Januari" untuk bulan depan), begitu juga di lembar Bulan. Angka besar, kertas, dan judul hari: selalu tanpa tahun. Kanan kosong. Angka mini.
2. BigNumber "Saldo akhir Desember", bukan tombol.
3. Kertas: `Modifier.paperPad(PaperInk.of(gelap))` (kode/benda/SpiralPaper.kt, sudah dengan dua lembar di bawahnya), r 22, atas 4, padding 8/20. Tiga baris tinggi min 34+16k (50), padding tegak 6, 16sp ls -.02em; label w500 on2, nilai w500 on tabular; pemisah 1 ln di dalam tinggi baris. Tidak muat sebaris: nilai turun, rata kanan.
| Label | Nilai |
|---|---|
| Saldo sekarang; bulan lain "Akhir Desember" (bulan sebelumnya) | total sekarang; saldo akhir bulan sebelumnya |
| Harus dibayar | −550.000, atau 0 |
| Bakal masuk | +750.000, atau 0 |
4. DayHeader "Telat" (hanya bulan ini) lalu DayHeader nama bulan, tanpa total. Baris = baris tagihan 04b, urut tanggal, akun di kanan bawah. Kelompok kosong tidak ada.

## Keadaan
| Keadaan | Yang berubah |
|---|---|
| Tidak ada tagihan | "Tambah langganan" (PlainTile plus), atas 24, ganti daftar |
| Aplikasi baru, belum satu saldo pun diisi | Angka utama = "Harus dibayar"; baris pertama jadi tombol "Saldo sekarang", "Isi" + `kit_down` 18 on4; baris Harus dibayar tidak diulang. Bulan lain dan lembar Bulan sama: angkanya Harus dibayar bulan itu. Sebagian akun sudah diisi: tampilan biasa, total dari yang sudah diisi |
| Memuat (**BARU**) | label kertas tampil, nilainya kosong. Balok angka 261x53, label 152x15; judul hari 41x25 (r 8) + 1 baris, judul hari 88x25 + baris sampai bawah; tiap kelompok mulai dari baris 58/22% (02) |
| Galat | data lokal, tidak ada layar galat. Isi saldo gagal = toast galat + Coba lagi |
| Hide saldo | semua angka, juga di lembar Bulan |
| Minus | "Rp −500.000"; tanpa warna, tanpa peringatan |
| 1,6x | jumlah di bawah nama (saldo-huruf160-l) |

## Sentuhan
| Apa | Akibat |
|---|---|
| Judul | lembar Bulan |
| Geser judul > 32 | bulan sebelah; berhenti di ujung daftar |
| Tagihan | satu langganan, Push, `sub-<id>` |
| Saldo sekarang, Isi | AmountSheet "Saldo BCA" (akun pertama yang belum diisi) |
| Tambah langganan | form Langganan baru, Rise |

## Lembar Bulan
KitSheet "Bulan" tanpa tombol. 25 bulan mulai bulan ini. KitRow tinggi min 36+18k (54): nama, saldo akhirnya, tempat centang 24 (jarak 14) selalu ada. Terbuka dengan pilihan terlihat (120 di bawah tepi atas isi). Ketuk = tutup, ganti.

## Hitungan
- Bulan kalender, tidak ikut Awal bulan gajian. Periode bersama tidak berubah.
- Akhir bulan i = akhir bulan i-1 + masuk(i) - keluar(i); sebelum bulan pertama = total sekarang. Bulan pertama memuat SEMUA yang telat, dari bulan mana pun.
- Yang dihitung: tagihan (08 butir 3) yang akunnya dalam total. Tanpa kurs = 0, barisnya tetap tampil.
- Transfer terjadwal tidak mengubah total: tidak ikut.
- Nilai baris "Saldo akhir bulan" di Akun = bulan pertama di sini.

## Gerak
Ganti bulan: isi lama alfa ke 0 200 Out; isi baru alfa dari 0 280 Out tunda 60, di tempat yang sama. Gulir tetap. Judul langsung.

## Aksesibilitas
Baris kertas: satu simpul per baris, "Harus dibayar, minus 550.000 rupiah". Lembar Bulan: RadioButton. Isi: "Isi saldo BCA".

## Data
Sudah ada: transaksi jadwal yang belum dibayar (`findAllDueToBetween`), `change`.
Ditambah: `BalanceForecastViewModel` dengan `DuePaymentsAct` sampai akhir bulan ke-25, dikelompokkan per bulan di IO; `DuePayment` ditambah `bill: BillUi? = null` (`Transaction.toBill`, API.md); medan baru wajib berbawaan, karena Akun memakainya bersamaan. Kejadian di memori = `bill.copy(id, due)`. Bulan terpilih di `rememberSaveable`; pulang dari tagihan: isinya langsung ada (ViewModel-nya tetap hidup), lalu dihitung ulang di tempat. Jadwal harian dan mingguan hanya dibuat 72 kali di muka oleh PlannedPaymentsGenerator: untuk bulan sesudah transaksi terakhir sebuah aturan, lanjutkan tanggalnya di memori dengan `occurrences()` (08), jangan disimpan. Tidak ada kolom baru.

## Beres kalau
1. Desember 12.450.000 - 550.000 + 750.000 = 12.650.000; Januari 20.962.000; Februari 29.559.000.
2. Jadwal harian 10.000 mengurangi setiap bulan sampai bulan ke-25, juga sesudah hari ke-72.
3. Akun dikeluarkan dari total: tagihannya hilang dari daftar dan angka.
4. Ganti bulan: kertas dan judul hari tidak berpindah kalau jumlah kelompoknya sama.
