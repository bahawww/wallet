# Satu langganan (S.sub)
Gambar: satu-langganan-l/d/k, -bawah-l, -telat-l, -stop-l, -usd-l, -masuk-l, -isi-l (catatan, tag), -stoptanya-l/d, -skip-l. Lembar bayar dan jadwal: lembar-bayar-l, lembar-daftar-l, lembar-roda-l
2.0: `planned/edit/{EditPlannedScreen,RecurringRule}.kt` DIGANTI | `EditPlannedViewModel` DIPAKAI TERUS, ditambah event sendiri untuk jumlah (`OnSave` menutup layar) dan kabar galat (`save()` menelannya) | `EditPlannedScreen(plannedPaymentRuleId)`
## Susunan
1. KitBar; judul: masuk "Pemasukan", sekali "Sekali bayar", lainnya "Langganan". Kanan `kit_b_copy`. Tanpa dock dan +.
2. Ubin besar di tengah: atas dan bawah 18, 92x92 r 26, putar -5 derajat, tb + kilap putih 16% ke 0 di 55%, bayangan `css()`: dalam 0 1 0 putih 28%, garis dalam .5 hitam 10%, luar 0 1 2 #141418 12%, 0 16 24 -8 #141418 30% (gelap: dalam yang sama, luar hanya 0 16 24 -8 hitam 70%). Digambar di sini (KitTile hanya sampai 60): `kitLogoOf(nama)`, sisi 92 x `part`; `tint` `On` = on, `WhiteInDark` = putih di gelap, `darkRes` di gelap. Null: ikon kategori 58%; tanpa kategori: huruf pertama nama 44 w600.
   Lencana tanggal: kanan -9, bawah -7, min 34x28 r 10, padding 8, paper, soft, 14 x (.6 + .4k) w600 tnum = tanggal jatuh tempo berikutnya; di-stop: tanggal startDate.
3. Harga: BigNumber `label = ""`, `Symbol`, atas 14, bawah 0, `end` = pensil. `kit_b_edit` 16 on4 di tepi kanan, tidak menggeser angka (sisi 30).
4. Nama: 17sp w600 on, 1 baris elipsis (mode besar: membungkus), tinggi 44, naik 4 ke bawah angka, `kit_b_edit` 16 di tepi kanan. Bawah 16.
5. DetailRow 54, urut:

| Label | Nilai | Tampil |
|---|---|---|
| Jadwal | "Tiap bulan", "Tiap 2 minggu", "Sekali" | selalu |
| Berikutnya / **Telat** / Tanggal | "Sabtu, 26 Des" | tidak kalau di-stop. Telat kalau lewat; Tanggal kalau sekali |
| Dalam rupiah | 49.933; tanpa kurs "Belum ada kurs" | akun asing. `k3_common_rupiah`; mata uang utama lain kodenya: "Dalam SGD". Tidak bisa diketuk |
| Setahun | 708.000 | bukan sekali; tidak kalau tanpa kurs. Tidak bisa diketuk, tanpa latar tekan |
| Akun, Kategori, Tipe | GoPay, Hiburan, Pengeluaran | selalu |
| Catatan, Tag | isi, atau "Tambah" on2 | selalu; tag dipisah koma |

6. DayHeader "Udah dibayar" (masuk: "Udah masuk"), baris 54: tanggal bayar (`kitDay`; jatuh tempo di layar ini: `kitBillDay`), jumlah tanpa tanda, 16sp w500. Terbaru di atas. Tidak ada riwayat = tidak ada judul. Muat 24, lalu 24 lagi saat digulir.
7. "Stop langganan" ("Stop pemasukan", sekali: "Stop jadwal"): baris 54, atas 10, 16sp w500 on2, rata kiri. Tidak ada kalau sudah di-stop.
8. Bawah tetap: Skip (alt) dan "Catat bayar" ("Catat masuk"), KitButton berdua jarak 10; padding 28 atas, 20 sisi, inset nav + 16; gradien 0 ke bg dalam 28. Di-stop: satu tombol "Lanjutin lagi". Isi berpadding bawah 132 + (tinggi tombol - 54).
## Keadaan
| Keadaan | Berubah |
|---|---|
| Telat | label "Telat", lencana tanggalnya. Tanpa warna |
| Tunggakan lebih dari satu | yang terlama dulu; sesudah dibayar, pindah ke berikutnya |
| Di-stop | baris jatuh tempo dan Stop hilang, tombol Lanjutin lagi. Jadwal tampil tetapi tidak bisa diketuk; lainnya bisa diedit, hanya aturannya yang disimpan (`isDeleted` tetap 1) |
| Memuat | judul, ubin (tanpa lencana), dan nama dari parameter Screen `type, title, categoryId`, selalu dikirim baris asal; angka Skeleton, 8 baris 54 Skeleton tanpa ubin; tombol bawah mati. Tanpa parameter itu (notifikasi): ubin kosong |
| Nama kosong (data 2.0) | tampil nama kategori, tanpa kategori "Pengeluaran" atau "Pemasukan", juga di popup dan toast; TextSheet kosong; mengubah hal lain tidak mengisi nama |
| Aturan sudah tidak ada (dihapus, dibuka dari notifikasi lama) | langsung balik ke Langganan |
| Galat simpan | nilai lama kembali di barisnya, toast galat "Belum kesimpan" + Coba lagi |
| Offline | sama; kurs terakhir |
| Hide saldo | harga, padanan, Setahun, riwayat tertutup, juga angka mini |
| Nama panjang | elipsis; popup membungkus |
| Angka besar | hero mengecil, kotak tetap |
| 360 dp huruf 1,3x | satu-langganan-k |
## Sentuhan
| Apa | Akibat |
|---|---|
| Harga | AmountSheet "Harga", mata uang akunnya |
| Nama | TextSheet "Nama", wajib |
| Jadwal | IntervalSheet "Jadwal" (04b) |
| Berikutnya, Telat, Tanggal | DateSheet, judul = labelnya (Telat memakai "Berikutnya"). Paling awal: tanggal 1 bulan ini; sudah dibayar bulan ini dan siklus bulan atau tahun: tanggal 1 bulan depan. Paling akhir: akhir bulan ini + 24 |
| Akun, Kategori, Catatan, Tag | AccountSheet; CategorySheet menurut tipe, boleh tanpa; TextSheet `isNote`; TagSheet |
| Tipe | ListSheet Pengeluaran, Pemasukan. Kategori pindah ke pilihan sebelumnya untuk tipe itu (diingat selama layar terbuka), kalau belum ada: kategori pertama tipe itu, tanpa satu pun: Tanpa kategori |
| Baris riwayat | detail transaksi (`tx-<id>`) |
| Catat bayar | BillSheet (04b), tanpa panah ke Langganan. Skip di lembar itu langsung, tanpa popup |
| Skip (tombol bawah), Stop | ConfirmPopup di bawah |
| Lanjutin lagi | langsung, tanpa popup |
| `kit_b_copy` | Langganan baru berisi semua isian, juga tag; Mulai = jatuh tempo berikutnya, paling awal kejadian pertama sejak tanggal 1 bulan ini; di-stop: kejadian pertama sejak hari ini |
Setiap ubahan langsung tersimpan, tanpa toast. Ubahan berlaku untuk semua tagihan yang belum dibayar; riwayat tidak berubah.
## Lembar dan popup milik layar ini
ConfirmPopup, benda = ubin layanan. "Balik" = Pop; tidak ada Langganan atau Semua jadwal di tumpukan (dari Beranda, notifikasi): ke Langganan (`nav.backTo`, 02-peta). Tanggal yang dipilih di Langganan dilepas.

| Judul | Kalimat | Kanan | Sesudahnya |
|---|---|---|---|
| Skip Iuran RT? | "Minggu, 20 Des nggak dicatat."; sekali: "Bakal hilang dari daftar." | Skip | toast "Di-skip" + Batalin. Sekali: balik dulu |
| Stop catat YouTube? | yang pertama cocok: masuk (juga sekali): "Yang udah masuk tetap ada."; sekali atau tanpa logo: "Tagihannya tetap jalan."; berlogo (`kitLogoOf` ada dan tint-nya bukan `On`): "YouTube tetap nagih. Stop juga di sana." | Stop | balik, toast "YouTube di-stop" + Batalin |

Lanjutin lagi: tanpa popup, toast "YouTube lanjut lagi".
Jadwal sekali yang dibayar: balik, toast "Udah dicatat" + Batalin (sama dengan Skip).
## Hitungan
- Setahun = harga x {hari 365, minggu 52, bulan 12, tahun 1} / intervalN, mata uang utama.
- Akun ke mata uang lain: harga dikonversi kurs hari ini ke desimal mata uang itu; mata uang sama: angka tetap; tanpa kurs: ditolak, akun lama, toast galat "Belum ada kurs" (`k3_common_no_rate`).
- Siklus diganti: startDate = jatuh tempo berikutnya yang tampil, jadi tanggal itu tidak berubah. Ke Sekali: tanggal itu saja.
- Lanjutin lagi: mulai dari kejadian pertama >= hari ini; bulan selama di-stop TIDAK jadi telat. Batalin sesudah Stop: persis seperti sebelumnya, termasuk yang telat.
## Gerak
Ubin: SharedFly `sub-<id>` 440 ms, dari 0 ke -5 derajat; lencana memudar masuk bersamanya, keluar 120 ms Out. Harga, nama, nilai: ganti langsung.
## Aksesibilitas
"Edit harga, 59.000 rupiah"; "Edit nama, YouTube"; "Copy langganan". Ubin dan lencana diam. Tertutup: "Edit harga, disembunyikan".
## Data
**Aturan simpan**
| Ubahan | Lakukan |
|---|---|
| Harga, nama, akun, kategori, tipe, catatan | simpan aturan, lalu `updateUnpaid` (08), lalu `dataObserver.post(DataWriteEvent.TransactionsChange)` supaya layar lain ikut. JANGAN `generate`: id transaksi dan notifikasinya tetap |
| Jadwal, Berikutnya, Lanjutin lagi | `generate(rule, fresh = true)` |

`fresh`, `stop`, `resume`, `delete`, DAO, dan backup di bawah sudah ada sejak tahap 1. `fresh` bawaan false (perilaku dan uji 2.0 tetap): abaikan pembayaran yang `paidForDateTime`-nya sebelum tanggal startDate, dan hapus tanda skip mulai startDate. Tanpa ini, Berikutnya yang dimajukan ke 10 Jan sesudah bayar 28 Des dianggap sudah dibayar dan hilang.
Jam di startDate: pertahankan yang lama; tanggal saja yang diganti.
**Stop** = `BillsUseCase.stop(ruleId)`, Batalin = `UndoUseCase.launch(token)` (08 butir 10). Lanjut = `PlannedPaymentsLogic.resume(ruleId)`: `isDeleted = 0`, startDate = kejadian pertama >= hari ini, `generate(fresh = true)`. Isi stop, tanpa kolom baru: `isDeleted = 1` pada aturan (2.0 sudah memakai tanda itu untuk skip) + `deleteUnpaid(id)`. Aplikasi 2.0 membacanya sebagai terhapus.
- DAO (08): `findStopped()`; `findAnyById(id)` untuk layar ini.
- Backup: `plannedPaymentRules` memuat juga yang di-stop. Restore tidak berubah.
- Sekali: `deleteById` + `deleteUnpaid` + tag aturannya.
- Tanggal terpotong (mulai 31, lanjut di Februari): startDate = kejadian terakhir yang tanggalnya utuh, lalu kejadian sebelum hari ini ditandai skip.

**Berikutnya tanpa transaksi** (lebih dari 3 tahun lagi): kejadian terhitung seperti di semua-jadwal.md; Catat bayar dan Skip menyimpan transaksi jadwalnya dulu, lalu jalan biasa.

**Tag**: `tags_association` dengan `associatedId` = id aturan (tabelnya umum, ikut backup). `BillsUseCase.pay` menyalinnya ke transaksi. Layar ini hanya menulis lewat `TagRepository.associateTagToEntity / removeTagAssociation`. TagSheet: `uses` hanya menghitung id transaksi; ganti nama ke tag yang ada = semua kaitan tag lama dipindah ke sana, lalu tag lama dihapus.
**Riwayat**: `findAllByRecurringRuleId`, `settled`, urut waktu turun.
**Notifikasi** (bukan pekerjaan layar ini; `PlannedPaymentReminderWorker`, `dueReminders`: tetap): 09.00, H-1 dan hari H, hanya pengeluaran; tiap hari dan siklus yang jatuh berturutan hanya di harinya; id = `transaction.id.hashCode()`, jadi bayar, skip, stop menghapusnya (`dismissReminder`). Ketukan membuka layar ini: tahap 5, notifikasi-sistem.md.
## Beres kalau
1. YouTube 59.000 dibayar 61.000 lewat lembar: transaksi 61.000, harga tetap 59.000, Berikutnya 26 Jan. Batalin: kembali persis.
2. Bayar 28 Des, ganti Berikutnya ke 10 Jan: 10 Jan tampil. Lalu ganti harga: 10 Jan tetap.
3. Stop, tutup aplikasi, buka: ada di Di-stop. Backup, restore: tetap di sana. Lanjutin lagi: tidak ada tagihan telat baru.
4. Tiap hari: hanya notifikasi hari H; sesudah Catat bayar notifikasinya hilang.
5. 360 dp huruf 1,3x: "Catat bayar" satu baris.
