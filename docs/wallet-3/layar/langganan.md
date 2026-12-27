# Langganan (S.langganan)
Gambar: langganan-l/d/k, -bawah-l (Selesai terbuka), -pilih-l/d (tanggal dipilih), -januari-l, -6minggu-l, -jumlah-l (urut), -minggu-l (jadwal mingguan), -kosong-l, -hide-d; **BARU** baru/langganan-muat-l/d, -telat2-l, -skipsemua-l
2.0: `planned/list/{PlannedPaymentsScreen,PlannedPaymentsLazyColumn,PlannedPaymentCard}.kt` DIGANTI | `PlannedPaymentsViewModel` tetap, state diganti (Data) | `PlannedPaymentsScreen`
Satu fitur untuk semua yang terjadwal: berulang dan sekali, keluar dan masuk.
## Susunan
1. KitBar "Langganan", kanan `kit_list` = Semua jadwal. Dock dan + (Langganan baru).
2. BigNumber "Harus dibayar", panah kanan. Angka bulan yang tampil.
3. TearCalendar, 25 lembar: bulan ini sampai bulan ini + 24. Dua tombol bulan 44.
4. 10 di bawah kalender: daftar bulan itu. DayHeader pertama atas 30, tinggi min 36.

| Kelompok | Isi | Kanan judul |
|---|---|---|
| Telat | jatuh tempo < hari ini, belum dibayar | Pill "Skip semua" kalau > 1 |
| Berikutnya | belum dibayar, hari ini ke depan | Pill urut "Tanggal" / "Jumlah" + `kit_down` 16 |
| Selesai | sudah dibayar atau masuk, terbaru di atas | jumlah baris 14sp w600 + panah 18; baris 44, **tertutup** dulu |

Kelompok kosong tidak ada. Pill urut: `KitPill(others = kata yang lain)`, lebarnya tetap.
**Baris** (`BillRow`): KitTile layanan; nama; keterangan; jumlah (masuk "+", keluar tanpa minus); akun.
- Ubin (keempat layar): `kitLogoOf(nama)`; kalau null ikon kategori; tanpa kategori huruf pertama nama w600 on: 19 di ubin 42, 26 di popup, 18 di kalender, 44 di ubin besar.
- Keterangan: "Senin, 28 Des", hari ini juga nama harinya. Siklus bukan "tiap bulan" dan bukan sekali: "28 Des, tiap tahun" (tanpa nama hari; teks IntervalSheet, huruf awal kecil).
- Tanggal jatuh tempo di keempat layar: `kitBillDay`, BUKAN `kitDay`: tahun baru ditulis untuk bulan ke-12 ke atas ("Selasa, 28 Des 2027"; Mei 2027 tanpa tahun).
- Akun asing: "USD 2,99", di bawahnya padanan rupiah, tanpa nama akun; tanpa kurs: "Belum ada kurs", di jumlah dihitung 0.
- Nama kosong (data 2.0): nama kategori; tanpa kategori: Pengeluaran atau Pemasukan. Selesai: nama aturannya ("Gaji", bukan judul transaksi); aturan sudah hilang: judul transaksi.

**Tanggal dipilih**: daftar diganti satu kelompok, judul "Senin, 28 Des", kanan jumlahnya kalau > 1 baris (masuk - keluar; "+" kalau positif; semua keluar tanpa minus). Keterangan baris jadi siklusnya ("Tiap bulan", "Sekali").
**Tanda kalender**: `CalendarMark(day, done = semua selesai, late = ada yang telat, tiles)`. Ubin 2 atau 3 yang tampil = urutan data; yang depan terakhir. Isi `tiles`: logo 58%, ikon 55% dari 35 (dari 33 kalau lebih dari satu); warna logo: `tint` `On` = on, `WhiteInDark` = putih di gelap, `darkRes` di gelap.
**Tinggi jendela < 850** (langganan-k): BigNumber bawah 18 (bukan 28); `TearCalendar(compact = true)`, nilai yang sama untuk `calendarHeight` dan `dayOffset`, tombol bulan atas 7 (bukan 12); daftar 4 di bawah kalender, judul pertama atas 18 bawah 2.
## Keadaan
| Keadaan | Berubah |
|---|---|
| Kosong (tidak ada tagihan di bulan itu) | angka 0; kalender tanpa ubin; satu baris PlainTile `kit_repeat` "Tambah langganan" (atas 24) = form |
| Memuat | `BigNumber(null, loadingText = "550.000", isLabelLoading = true)`; judul selebar "Telat" + 1 baris; judul selebar "Berikutnya" + 5 baris (judul r 8, tinggi kelompok tetap 36, tanpa pill); kalender tampil dengan tanggal tanpa ubin; tombol bulan sudah jalan; tidak ada yang bergeser saat isi datang |
| Galat | tidak ada layar galat: data lokal. Skip gagal = KitToast galat "Belum kesimpan" + Coba lagi |
| Offline | sama; kurs terakhir |
| Hide saldo | angka besar, jumlah baris, jumlah tanggal, padanan rupiah tertutup, "+" ikut; tanggal dan jumlah baris Selesai tetap |
| Nama panjang | 2 baris; akun 1 baris elipsis |
| Angka besar | BigNumber mengecil sendiri |
| 6 minggu | kertas 48 lebih tinggi, daftar meluncur turun |
| 360 dp huruf 1,3x | langganan-k |
## Sentuhan
| Apa | Sentuh | Akibat |
|---|---|---|
| Angka besar | ketuk | `BalanceForecastScreen(month)` = bulan yang tampil, Push |
| `kit_list` | ketuk | Semua jadwal, Push |
| Tombol bulan; kertas | ketuk; usap > 40 dan > 1,4 x tegak | kiri = bulan berikutnya. Pilihan tanggal dilepas. Di ujung: panah on3, mati |
| Tanggal bertanda | ketuk | pilih; ketuk lagi = lepas. Tanggal kosong tidak bisa diketuk |
| Tempat kosong halaman | ketuk (tanpa gulir) | lepas tanggal |
| Baris | ketuk | Satu langganan, SharedFly `sub-<id>` |
| Baris Selesai yang aturannya sudah hilang (sekali, dihapus) | ketuk | detail transaksinya (`tx-<id>`). Di-stop: Satu langganan |
| Pill urut | ketuk | bergantian Tanggal, Jumlah (besar ke kecil). Berlaku di semua bulan |
| Judul Selesai | ketuk | buka atau tutup, berlaku di semua bulan |
| Skip semua | ketuk | `SkipAllPopup` |
Bulan, urutan, tanggal, dan Selesai diingat selama aplikasi hidup, juga waktu pulang dari Satu langganan: `BillsMemory` (Data). Kembali = Pop, tanpa lepas tanggal dulu. Kertas tidak ikut geser antar tab.
## Lembar dan popup milik layar ini
Skip semua (langganan-skipsemua-l): `SkipAllPopup` (04b), lalu toast "Di-skip" + Batalin (kembalikan semuanya).
## Hitungan
- Harus dibayar(bulan) = jumlah keluar yang belum dibayar di bulan itu, dalam mata uang utama. Pemasukan tidak mengurangi. Setiap kejadian harian dan mingguan dihitung.
- **Tunggakan dari bulan lalu** masuk ke bulan ini: ikut angka dan kelompok Telat ("Jumat, 20 Nov"), tanpa ubin di kalender, terlama di atas.
- Berikutnya urut tanggal; sama = urutan aturan. Urut Jumlah memakai padanan mata uang utama, masuk dan keluar campur.
- Selesai = semua transaksi lunas dengan `recurringRuleId`, juga yang aturannya di-stop atau dihapus, ditaruh di tanggal `paidForDateTime` (bukan tanggal bayar), jumlah yang benar-benar dibayar.
- Tanggal 29 sampai 31: `incrementDate(startDate, n x interval)`, jadi 31 Jan, 28 Feb, 31 Mar.
- Yang di-skip, dan tagihan belum dibayar dari yang di-stop, tidak tampil.
## Gerak
| Apa | Nilai |
|---|---|
| Datang dan pulang | `sharedFly("cal")` di TearCalendar |
| Bulan | TearCalendar; angka dan daftar melebur: lama .12 s, baru .28 s tunda .12, di tempat yang sama |
| Beda jumlah minggu | daftar meluncur 420 ms ease |
| Pilih tanggal | ubin menyebar dari kalender ke barisnya: letak, skala, putaran ke 0, 420 ms ease, tunda 35 per baris; teks alfa 260 ms tunda 80 Out |
| Lepas tanggal | alfa 260 ms |
| Urut | baris berpindah 380 ms ease (`animateItem`) |
| Selesai | panah 180 derajat 300 ms ease; baris alfa 260 ms Out; menutup langsung |
Ketukan bulan beruntun membalik gerak yang sedang jalan, tidak mengantre. Hanya bulan tampil dan dua tetangganya yang disusun.
## Aksesibilitas
- Tanda: "Senin, 28 Des, ChatGPT, Canva, 291.000" + ", selesai" / ", telat"; `selected`. Tanggal kosong dibaca sebagai teks kisi, hari ini "hari ini".
- Tombol bulan: "Bulan sebelumnya", "Bulan berikutnya"; ganti bulan membacakan "Januari 2027". Pill: "Urut dari tanggal". Selesai: `stateDescription` terbuka atau tertutup.
- Urutan: angka, tombol bulan, tanggal, daftar.
## Data
Ada: `PlannedPaymentRuleEntity`; transaksi terjadwal = `dueDate != null && dateTime == null`; `PlannedPaymentsGenerator`, `payOrGet`, `skip`.
BELUM ADA (tanpa kolom baru):
- `BillsMemory` @Singleton di `list/`: `month: YearMonth`, `day: LocalDate?`, `isByAmount`, `isDoneOpen`, `goesToTop`, `asksNotification`, semua state Compose; `clearDay()` (dipanggil Stop dan Skip), `show(day: LocalDate, asksNotification: Boolean)` (dipanggil Langganan baru sesudah simpan): bulan dan tanggal itu, `isByAmount` false, `goesToTop` true. Halaman ini menggulir ke 0 lalu mematikan `goesToTop`.
- `asksNotification` true: 700 ms sesudah halaman tampil dan tidak ada lembar terbuka, jadikan false, lalu `rememberNotificationAsk()(NotificationKind.Bills) { ... }` (API.md); diizinkan = `notif_bills` dan `show_notifications` true, `TransactionReminderLogic.scheduleReminder()`.
- State baru `months: List<BillMonth>` (bulan, jumlah, telat, berikutnya, selesai; hanya bulan tampil dan dua tetangganya), menggantikan daftar Berulang dan Sekali. Dihitung di IO, dan **dihitung ulang** sesudah kembali, bayar, skip, Batalin.
- Isi bulan = transaksi belum dibayar + yang lunas + **kejadian terhitung**: generator hanya membuat 72 kejadian (harian habis dalam 72 hari). Untuk tanggal sesudah transaksi terakhir sebuah aturan, pakai `occurrences()` (08), kurangi yang di-skip (`findSkippedDueDates`). Kejadian terhitung hanya ditampilkan, tidak disimpan; `BillUi.id` = `UUID.nameUUIDFromBytes` dari id aturan + tanggal (kunci daftar). Baris Selesai yang aturannya hilang: `ruleId` null.
- Batalin sesudah skip: 04b.
## Beres kalau
1. Data uji: 550.000 di Desember, 1.688.000 di Januari; Iuran RT di Telat.
2. Les gitar tiap minggu mulai 25 Des: 1, 8, 15, 22, 29 Januari bertanda. Harian: penuh juga di bulan ke-24.
3. Tagihan November yang belum dibayar ada di Telat bulan ini dan di angkanya.
4. Lima ketukan cepat di panah berhenti di bulan kelima, tanpa kedip.
5. Pilih 28: hanya lencana 28 yang hitam; angka dan kalender tidak bergeser.
