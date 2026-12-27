# Langganan baru (S.subbaru)
Gambar: langganan-baru-l/d/k, -kosong-l, -bawah-l (papan turun), -usd-l, -masuk-l, -kurang-l; **BARU** baru/langganan-baru-tanpaakun-l
2.0: `planned/edit/EditPlannedScreen.kt` (mode baru) DIGANTI | `EditPlannedViewModel` DIPAKAI TERUS (`start`, `OnRuleChanged`, `OnSave`) | `EditPlannedScreen(plannedPaymentRuleId = null, ...)`
## Susunan
Form Rise, tanpa dock dan +.
1. KitBar "Langganan baru", kanan kalkulator (`kit_b_calc` 23).
2. Segmented Pengeluaran, Pemasukan.
3. BigNumber "Jumlah" (atas 26, bawah 26; jendela < 850: 14, 12), sedang diketik, simbol mata uang akun.
4. `NameRow` (04), maks 40, placeholder "Nama".
   Ubin mengikuti ketikan seketika: kosong PlainTile `kit_edit`; terisi `KitTile(TileUi.Service(nama, ikon kategori))`.
5. QuickNames, 4 di bawahnya, tepi ke tepi: `k3_input_quick_subscription_expense` atau `_income`, selalu semuanya.
6. DetailRow 54, 10 di bawah deret:

| Label | Bawaan |
|---|---|
| Jadwal | Tiap bulan |
| Mulai (sekali: Tanggal), `kitBillDay` | tanggal 28 bulan ini; hari ini > 28: 28 bulan depan |
| Akun | paling depan di `AccountOrder.sorted(accounts, null, false)`, urutan AccountSheet juga |
| Kategori | keluar: yang pertama berikon `kit_cat_hiburan` (`kitIconOf(icon)`), kalau tidak ada yang pertama; masuk: yang pertama; tidak ada: Tanpa kategori. Urutan `SortedCategoriesAct(tipe)` |
| Catatan, Tag | Tambah |

7. Keypad menempel, tombol Simpan (04).
## Isian awal
| Dari | Terisi |
|---|---|
| Halaman akun, kategori | akun itu; kategori itu dan tipenya |
| Transaksi baru, baris Ulangi | jumlah, nama, akun, kategori, tipe, catatan, tag |
| Detail transaksi, Copy langganan | sama; Copy juga jadwal dan Mulai |
| Baris "Tambah langganan" | bawaan |
## Keadaan
| Keadaan | Berubah |
|---|---|
| Kosong | "0" dan Rp on4, papan naik |
| Akun asing | `$`, kiri bawah papan koma. Ganti akun: angka ketikan tetap, hanya simbol dan papan yang ganti; desimal lebih dibuang |
| Tidak ada akun | baris Akun "Akun baru" on2, ketuk = Akun baru, pulang dengan isian utuh dan akun terpilih. JANGAN `nav.back()` + "no_accounts" seperti 2.0 |
| Memuat | tampil langsung dengan bawaan; akun dan kategori menyusul di tempat |
| Galat simpan | tetap di form, toast galat "Belum kesimpan" + Coba lagi |
| Offline | sama |
| Hide saldo | angka yang diketik tetap terbuka |
| Nama panjang | kotak menggulir mendatar |
| Angka besar | BigNumber mengecil |
| 360 dp huruf 1,3x | langganan-baru-k |
## Sentuhan
| Apa | Akibat |
|---|---|
| Segmen | jumlah, nama, jadwal tetap; kategori jadi bawaan tipe itu; deret nama ganti, gulir ke 0 |
| Pil nama | nama terisi dan ubinnya ganti; tidak menyimpan, keyboard tidak terbuka |
| Jadwal | IntervalSheet |
| Mulai | DateSheet, paling awal tanggal 1 bulan ini, paling akhir akhir bulan ini + 24. Tanggal lewat boleh: jadi Telat |
| Akun, Kategori, Catatan, Tag | sama dengan satu-langganan |
| Kembali | DraftGuard "Buang langganan ini?", "Belum disimpan." |
**Simpan**, kurang satu per satu (MissingField):
1. jumlah 0: "Isi jumlah dulu"; 2. nama kosong (spasi saja = kosong): placeholder "Isi nama dulu"; 3. tanpa akun: nilai baris Akun "Bikin akun dulu", gulir ke tengah.

Lengkap: simpan sekali (ketukan kedua ditelan), Sink ke **Langganan** dengan bulan dan tanggal Mulai terpilih, urut Tanggal, gulir 0: `BillsMemory.show(mulai, asksNotification)`, tanpa toast. Tumpukan: `nav.backTo(PlannedPaymentsScreen, drop)` (02-peta): sudah di bawah form = Pop biasa, belum = ditaruh di sana dulu; `fromEntry`: `drop` membuang EditTransactionScreen.

**Izin notifikasi**: `asksNotification` = langganan ini satu-satunya, `notif_bills` false atau `notificationsAllowed(context, Bills)` false, dan `notif_asked` false. Popupnya dibuka halaman Langganan (sudah ada di sana).
## Lembar dan popup milik layar ini
Tidak ada.
## Hitungan
Kejadian ke-n = `incrementDate(startDate, n x intervalN)`. Mulai 28 Des tiap bulan: 28 Des, 28 Jan. Mulai 31: hari terakhir bulan pendek, lalu balik ke 31.
## Gerak
Ubin nama ganti langsung. Lainnya 04.
## Aksesibilitas
Kotak: "Nama". Ubin diam. Segmen `Role.Tab`, label "Tipe".
## Data
| Isian | Aturan (`PlannedPaymentRule`) |
|---|---|
| Sekali | `oneTime = true`, intervalN dan intervalType null |
| Tiap n satuan | `oneTime = false`, intervalN 1-99, DAY, WEEK, MONTH, YEAR |
| Mulai | startDate, jam 12.00 waktu HP |
| Jumlah | amount dalam mata uang akun; aturan tidak punya mata uang sendiri |
| Catatan, nama | description, title (di-trim) |
Data 2.0 dengan intervalN > 99 tetap tampil apa adanya; roda mulai dari 99.
Parameter: 02-peta. `fromEntry` = datang dari Transaksi baru, yang dibuang sesudah Simpan. Tag: lihat satu-langganan. Sesudah simpan `generate(rule)` seperti 2.0. Tanpa kolom baru.
Isian di `EditPlannedViewModel`: bertahan saat putar HP dan pindah halaman.
## Beres kalau
1. Ketik "spotify premium": logo Spotify muncul; hapus: pensil.
2. Tiap 3 hari mulai 28 Des: 28, 31 Des dan 3 Jan bertanda di kalender.
3. Simpan dari Transaksi baru: Kembali dari Langganan tidak membuka form lama.
4. Simpan ditekan dua kali cepat: satu jadwal.
5. Akun USD, 2,99: Satu langganan menulis $ 2,99 dan padanan rupiahnya.
