# Isi transaksi (S.transaksi)
Gambar: transaksi-l, -d, -k, -transfer-l, -masuk-l, -penuh-l, -tanpa-l (tanpa nama dan kategori), -biaya-l, -dolar-d/k, -panjang-k, -hide-l, -jumlah-l/k, -akun-l, -lainnya-l, -hapus-l/d; **BARU** baru/transaksi-jadwal-l/d/k
2.0: GANTI `feature/edit-transaction`: EntryDetail.kt | PAKAI TERUS EditTransactionViewModel, `findOthers`; `Duplicate` dan `Delete` diganti `copyOf` dan `DeleteTransactionUseCase` | `EditTransactionScreen(id, type)`, Push, tanpa dock dan +.

## Susunan
KitBar: judul tipe (Pengeluaran, Pemasukan, Transfer), angka mini = jumlah tanpa tanda; kanan `kit_b_copy` "Copy transaksi", `kit_b_trash` "Hapus transaksi".
| Urut | Isi | Ukuran |
|---|---|---|
| 1 | Ubin besar | kotak 92 di tengah, padding 18/18, kunci `tx-<id>`. Ubin 92 r 26 putar -5 derajat, tb + gradien putih 16% ke 0 di 55%, ikon 55% on. Bayangan `css()`: dalam 0 1 0 putih 28%, garis dalam .5 hitam 10%, luar 0 1 2 #141418 12%, 0 16 24 -8 #141418 30% (gelap: hanya 0 16 24 -8 hitam 70%). Ikon seperti TxRow |
| | Label tanggal | kanan -9 bawah -7 dari kotak, min 34x28, sisi 8, r 10, paper, `soft`, 14 x (.6 + .4k) w600: "24". Tidak miring |
| 2 | Jumlah | BigNumber, padding atas 14, sisi 30, simbol mata uang akun asal, tanpa tanda. Pensil `kit_b_edit` 16 on4 di tepi kanan, tengah tegak |
| 3 | Nama | 17sp w600, min 44, 4 di atas menumpuk kotak angka, sisi 26, tengah, membungkus. Pensil sama. Bawah 16 |
| 4 | DetailRow | min 54 |
| 5 | DayHeader "Warung Bu Sri lainnya" + baris | min 54: "Kamis, 17 Des" 16sp w500 on, jumlah bertanda 16sp w500 |

**DetailRow menurut tipe** (kosong = "Tambah" on2):
| Pengeluaran, pemasukan | Transfer |
|---|---|
| Kategori ("Tanpa kategori" on2), Akun, Biaya admin (hanya kalau ada), Tanggal, Catatan, Tag | Dari, Ke, Diterima (beda mata uang: "USD 100,00", bawahnya 13sp on2 "1 USD = 16.700", jarak 2), Biaya admin (selalu), Tanggal, Catatan, Tag, Kategori (hanya kalau ada) |
Lalu, kalau berlaku: Utang (nama orang), Langganan (nama), Buat (transaksi induk biaya). Terakhir "Lainnya" dengan panah 18 on4.
Tanggal: `kitDay` + jam: "Kemarin, 14.08", "Kamis, 17 Des, 09.30". Akun yang sudah dihapus: "Akun lama" on2, tetap bisa diganti. Catatan: utuh, baris baru dipertahankan. Nama kosong: nama kategori, tanpa kategori: nama tipe. Transfer tanpa nama: "Transfer".

**Transaksi serupa**: nama sama persis (rapikan spasi, tanpa peka huruf besar), bulan kalender yang sama dengan transaksi ini, bukan dirinya, bukan biaya admin, bukan jadwal; terbaru di atas, semua. Tanpa nama atau tidak ada = bagian ini tidak ada. Transfer tanpa tanda; asing "−USD 2,99".

## Keadaan
| Keadaan | Yang berubah |
|---|---|
| Memuat | Judul dari `screen.type`; sesudah 250 ms Skeleton: ubin 92 r 26 tegak tanpa label, angka, nama 140x16 r 8, 5 baris (kiri 64, kanan 88, tinggi 11, dalam baris 54); ikon bar mati, warna on3. Transfer dan terjadwal: kerangka sama; tombol bawah terjadwal datang bersama isinya |
| Sudah dihapus / id tidak ada | Langsung kembali, toast "Transaksinya udah nggak ada". State `isGone`: isi tetap Skeleton sampai halaman hilang |
| Biaya admin (transaksi biaya) | Tipe tidak bisa diganti, tanpa pil dan baris biaya, tanpa Ulangi; baris "Buat" |
| Pembayaran atau pinjaman awal utang | Tipe tidak bisa diganti, tanpa Ulangi; baris "Utang" |
| Hide saldo | Jumlah, biaya, diterima, serupa, popup, angka mini ditutup; kurs tetap. Lembar Jumlah tertutup sampai tombol pertama |
| Nama panjang | Membungkus, semua turun. Di 360 dp 1,3x dua baris |
| Angka besar | Mengecil di lebar isi - 60, tinggi tetap |
| Galat simpan | Nilai lama kembali, toast galat "Belum kesimpan" + "Coba lagi" |
| 360 dp 1,3x | Ubin tetap 92; huruf k. k >= 1,5: nilai DetailRow turun ke bawah label |

## Sentuhan
Setiap ubahan LANGSUNG tersimpan, tanpa toast, tanpa pindah gulir.
| Ketuk | Akibat |
|---|---|
| Jumlah | Lembar Jumlah |
| Nama | TextSheet + QuickNames. Dikosongkan = nama dilepas (tampil nama kategori). Dibuka tanpa nama: kotak kosong |
| Kategori | CategorySheet tipe itu + "Tanpa kategori". Ikon ubin besar ikut |
| Akun, Dari, Ke | AccountSheet (baris, bukan kartu). Akun lawan = bertukar. Tanpa kurs: Akun dan Dari ditolak, akun lama, toast galat "Belum ada kurs"; Ke: Lembar Kurs dulu, ditutup = akun lama |
| Diterima | Lembar Kurs |
| Biaya admin | Lembar Biaya admin. 0 = dihapus |
| Tanggal | DateTimeSheet; biaya admin ikut. Transaksi bertanggal depan dari 2.0: batas atasnya tanggal itu |
| Catatan, Tag | TextSheet, TagSheet |
| Utang / Langganan / Buat | pinjamansatu / sub / transaksi induk, Push |
| Lainnya | PickSheet, bawah |
| Transaksi serupa | Transaksi itu, Push (Melt tidak: tanpa ubin). Bisa beruntun, Kembali satu per satu |
| Copy | Transaksi baru (`copyOf`) terisi: tipe, jumlah, kategori, akun, tujuan, kurs, nama, catatan, tag, biaya; tanggal sekarang; tanpa utang dan jadwal. Belum tersimpan. Isian ini = isian awal DraftGuard. Rise |
| Hapus | popup "Hapus" di bawah |
Kunci terbang saat kembali: `tx-<id>`.

## Lembar dan popup
- **Jumlah**: AmountSheet, di bawah judul (jarak 4/8) Segmented tipe; 6 di bawah angka satu baris 14,5sp w600 maks 4,8% W, tinggi baris 1,3 selalu disediakan: "Sisa GoPay −8.615.500"; 12 di bawahnya papan, atau 4 di bawahnya Pill 36 lalu 14 ke papan: "Tambah biaya admin" (bukan Pemasukan, bukan biaya, belum punya biaya) = simpan jumlah, lalu lembar Biaya. Tipe baru dipakai saat Simpan:
  - ke Pengeluaran/Pemasukan: kategori tetap kalau tipenya cocok, selain itu dilepas.
  - ke Transfer: sesudah Simpan muncul AccountSheet "Ke" tanpa akun asal; dipilih = jadi transfer. Ditutup = tipe lama, jumlah baru tetap.
  - jadi Pemasukan: biaya admin dihapus.
- **Biaya admin, Kurs**: lembar Transaksi baru, sudah ada di modul ini. "Akun baru", "Kategori baru": pulang lewat `takeResult()`, dipasang ke baris yang lembarnya terbuka, sesudah daftarnya dimuat ulang.
- **Lainnya** (PickSheet, yang tidak berlaku tidak ada): `kit_bill` Biaya admin (Pengeluaran tanpa biaya), `kit_category` Kategori (Transfer tanpa kategori), `kit_repeat` Ulangi (bukan Transfer, biaya, utang, langganan) = subbaru terisi tanggal transaksi, `kit_template` Jadiin template = templatebaru (`fromTransactionId`).
- **Ganti akun utang ke mata uang lain**: sampai halaman Utang jadi (tahap 4), AccountSheet transaksi utang hanya berisi akun bermata uang sama. Sisanya: satu-utang.md, Data.

## Hapus dan menu tahan
Satu untuk semua daftar, `rememberTxMenu()` (legacy, tahap 2): Edit = halaman ini; Copy = `EditTransactionScreen(null, tipe, copyOf = id)`; Jadiin template = `EditTemplateScreen(null, fromTransactionId = id)`; Hapus = popup di bawah. Tombol Hapus di sini: `DeleteTxPopup` yang sama (API.md), penghapusan di ViewModel ini, di dalam `saveMutex` dengan `deletedId`.
Popup: benda = ubin 60. "Hapus Warung Bu Sri?" Akibat: pengeluaran "28.000 balik ke GoPay."; pemasukan "10.000.000 ditarik dari BCA."; transfer "Saldo BCA dan GoPay ikut balik.". Nama kosong: nama yang tampil ("Hapus Makan?", "Hapus Pengeluaran?"). Asing: "USD 2,99 balik ke Wise.". Pengeluaran berbiaya: angkanya jumlah + biaya. Akun sudah dihapus: tanpa kalimat. Hapus = `DeleteTransactionUseCase(id)`, toast "Udah dihapus" + Batalin (`UndoUseCase.launch(token)`, 08 butir 10); di layar ini juga `forget` semua EditTransactionScreen id itu, lalu kembali.

## Terjadwal (BARU)
Transaksi `dueDate != null`, `dateTime == null`:
1. Baris tagihan di Beranda, akun, kategori, Laporan = BillSheet (04b); di Langganan, Semua jadwal, Saldo = satu langganan. Dibuka lewat id-nya (notifikasi, tautan) dan `recurringRuleId`-nya masih ada: saat memuat, sebelum Skeleton tampil, `navigateTo(EditPlannedScreen)` lalu `forget` layar ini.
2. Tanpa jadwal induk (sisa impor lama): layar ini. Beda: bar hanya Copy; baris Tanggal tanpa jam, lewat = label "Telat"; tanpa Biaya admin, Lainnya, serupa. Bawah menempel: Skip (alt) dan "Catat bayar" ("Catat masuk"), 54, jarak 10, sisi 20, bawah inset nav + 16, gradien bg 28 di atasnya; isi bawah + 114.
- Catat bayar = `BillsUseCase.pay`, tanggal sekarang, kembali, toast "Udah dicatat" + Batalin. Skip = ConfirmPopup "Skip Iuran RT?" "Bakal hilang dari daftar.", lalu `BillsUseCase.skip`, toast "Di-skip" + Batalin.

## Hitungan
- Sisa di lembar Jumlah: saldo tanpa transaksi ini (saldo + jumlah lama kalau keluar/transfer, - jumlah lama kalau masuk) - angka baru. Tampil kalau tipe baru bukan Pemasukan, saldo tanpa transaksi ini >= 0, hasil < 0 dan lebih rendah dari saldo sekarang.
- Ganti jumlah: kurs tetap, diterima dihitung ulang. Ganti Dari/Akun ke mata uang lain: jumlah dikonversi kurs hari ini, dibulatkan. Ganti akun = kurs ketikan hilang kalau pasangannya beda.
- Kurs tampil = `toAmount / amount` tersimpan (rumus arah di transaksi-baru.md). "Pakai kurs hari ini" muncul kalau beda > 0,05% dari kurs hari ini.
- Transfer dari 2.0 `toAmount` null = jumlah.

## Gerak
Masuk dari daftar: ubin terbang 440 ease dan memiring 0 ke -5 derajat; label tanggal alfa 0 dan skala .7 sampai 45%, lalu ke 1 (Out). Kembali: label hilang 120 Out, ubin tegak lagi. Isi berganti di tempat tanpa gerak.

## Aksesibilitas
"Edit jumlah, 28.000 rupiah", "Edit nama, Warung Bu Sri", DetailRow "Akun, GoPay". Ubin dan label tanggal tidak dibaca. Urutan: Kembali, judul, Copy, Hapus, jumlah, nama, baris, serupa (judulnya heading). Hapus memindah fokus ke popup.

## Data
Sudah ada: `others`, `fee`, `displayLoanHelper`, `customExchangeRateState`, `isFee`, TransactionFeeUseCase. Tanpa kolom baru.
BELUM ADA:
1. `findOthers`: tambah saringan bulan yang sama, buang `take(5)` dan yang ber-`dueDate`.
2. State: nama dan id pinjaman (`loanId`), id dan nama langganan (`recurringRuleId` + rule masih ada), id dan nama induk biaya. Id biaya diturunkan dari id induk satu arah: cari induk di transaksi akun dan `dateTime` yang sama yang `feeId()`-nya cocok; tidak ketemu = tanpa baris "Buat".
3. `trnByIdAct` null saat edit = keadaan "Sudah dihapus" (2.0 membuat transaksi baru).
4. Transfer belum punya tujuan: simpan tipe baru hanya bersama tujuannya.
5. Konversi jumlah saat mata uang akun berganti. Saldo untuk Sisa: state `balances`, sudah ada.
6. `start`: id terisi = SELALU baca ulang saat layar tampil lagi (2.0 berhenti kalau layarnya sama), sesudah simpanan yang antre di `saveMutex`; isi lama tetap tampil. Kalau tidak, ubahan dari halaman utang tertimpa.
7. Tiap simpan, juga tag, diakhiri `dataObserver.post(DataWriteEvent.TransactionsChange)`: repository tidak mengirimnya.

## Beres kalau
1. Ubah jumlah, tipe, akun: Beranda, Akun, Kategori benar tanpa dibuka ulang; hapus lalu Batalin = semua angka, tag, dan biaya kembali persis.
2. Hapus transaksi berbiaya 2.500: dua-duanya hilang, popup menulis 30.500.
3. Transfer 1.670.000 ke USD: ganti jadi 3.340.000 = USD 200,00; Pengeluaran jadi Transfer lalu lembar Ke ditutup = tetap Pengeluaran.
4. 360x780 1,3x: nama 37 huruf membungkus, 1.250.450.000 utuh, tidak menimpa pensil.
5. Biaya admin dan catatan utang: segmen tipe tidak ada.
6. Id yang sudah dihapus tidak pernah membuka layar kosong.
