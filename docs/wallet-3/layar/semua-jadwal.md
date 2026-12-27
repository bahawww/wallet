# Semua jadwal (S.jadwal)
Gambar: semua-jadwal-l (tinggi 1500), -d, -k, -stop-l, -kosong-l; **BARU** baru/semua-jadwal-tahan-l/d, baru/semua-jadwal-hapus-l
2.0: `PlannedPaymentsScreen` (bagian Berulang dan Sekali waktu) | `PlannedPaymentsViewModel.nextDueDates` DIPAKAI TERUS | Screen baru `AllSchedulesScreen`, berkasnya di `list/` (cek-kit hanya folder itu: `edit/` masih 2.0)
## Susunan
1. KitBar "Semua jadwal", kanan kosong. Tanpa dock dan +.
2. BigNumber "Rata-rata per bulan", tidak bisa diketuk.
3. DayHeader (tanpa angka) dan KitRow 62 tanpa panah:

| Kelompok | Isi | Urut | Keterangan |
|---|---|---|---|
| Pengeluaran | satu baris per jadwal keluar, berulang dan sekali | jatuh tempo berikutnya, terdekat dulu | sama dengan baris Langganan; telat: "Telat, 20 Des" |
| Pemasukan | yang masuk | sama | sama, jumlah "+" |
| Di-stop | jadwal berulang yang di-stop, keluar dan masuk | nama | siklusnya ("Tiap bulan") |

Kelompok kosong tidak ada. Jatuh tempo sejauh apa pun tampil. Ubin, nama kosong, tanggal, tanpa kurs: sama dengan baris di langganan.md. Telat selalu "Telat, 20 Des", tanpa siklus.
## Keadaan
| Keadaan | Berubah |
|---|---|
| Kosong | 0, satu baris PlainTile `kit_plus` "Tambah langganan", atas 24 |
| Hanya yang di-stop | angka 0, kelompok Di-stop |
| Memuat | `BigNumber(null, loadingText = "1.417.667")`, judul selebar "Pengeluaran", 6 baris. Yang di-stop baru muncul bersama isinya |
| Galat, offline | data lokal: tidak ada; kurs terakhir. Hapus gagal: toast galat "Belum kesimpan" + Coba lagi |
| Hide saldo | angka besar dan jumlah tertutup |
| Nama panjang, angka besar | KitRow, BigNumber |
| 360 dp huruf 1,3x | semua-jadwal-k |
## Sentuhan
| Apa | Akibat |
|---|---|
| Baris | Satu langganan, SharedFly `sub-<id>`; pulang ke gulir yang sama |
| Tahan baris Di-stop | HoldMenu (`actions` BillRow): Edit (= ketuk), Hapus. Baris lain tidak punya menu |
| Tambah langganan | Langganan baru, Rise |
## Lembar dan popup milik layar ini
Hapus: ConfirmPopup, benda ubin layanan, "Hapus langganan Netflix?" / "Yang udah dibayar tetap ada." (masuk: "Hapus pemasukan Gaji?" / "Yang udah masuk tetap ada."; belum pernah dibayar: tanpa kalimat), Batal, Hapus. Toast "Udah dihapus" + Batalin.
## Hitungan
Rata-rata = jumlah "Setahun" semua pengeluaran berulang yang jalan, dibagi 12. Setahun = jumlah x {hari 365, minggu 52, bulan 12, tahun 1} / intervalN. Sekali, pemasukan, dan yang di-stop tidak dihitung. Dalam mata uang utama, dibulatkan saat ditampilkan.
Jangan pakai `recurringExpenses()` 2.0 (30,436875 hari per bulan): hasilnya tidak cocok dengan baris Setahun.
## Gerak
Tidak ada yang khas.
## Aksesibilitas
Baris dibaca "Iuran RT, telat, 20 Des, 50.000 rupiah, Tunai". Judul kelompok = heading.
## Data
Ada: `findAllByOneTime`, `findAllDueToBetween` (yang pertama per aturan = berikutnya). Generator berhenti di 3 tahun ke depan: aturan berulang tanpa transaksi belum dibayar ("Tiap 5 tahun" yang baru dibayar) memakai kejadian pertama dari `occurrences()` (08) yang belum dibayar dan belum di-skip.
Yang di-stop: `findStopped()` (08). Hapus = `BillsUseCase.delete(ruleId)` (08 butir 10); transaksi lunas dan `recurringRuleId`-nya tidak disentuh. Batalin = `UndoUseCase.launch(token)`: aturan (id dan tanda Di-stop sama) dan tagnya kembali.
## Beres kalau
1. Data uji: 1.417.667; Iuran RT pertama, IndiHome terakhir di Pengeluaran.
2. Netflix di-stop: angka 1.297.667 dan barisnya pindah ke Di-stop.
3. Hapus Netflix yang di-stop: baris hilang, transaksi Netflix bulan lalu tetap ada dan saldo tidak berubah; Batalin mengembalikannya.
4. Jadwal tahunan yang jatuh 11 bulan lagi dan sekali di 2030 ada di daftar.
