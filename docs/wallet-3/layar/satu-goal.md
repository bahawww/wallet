# Satu goal (S.targetsatu)
Gambar: satu-goal-l, -d, -k, -huruf160-l, -penuh-l/d/k, -lebih-l, -lewat-l, -tanpa-deadline-l, -saldo-kurang-l, -hide-l, -nabung-l/d/k, -nabung-lebih-l, -nabung-habis-l, -ambil-l, -ambil-lebih-l, -bulan-l/d, -nama-l, -hapus-l | gerak: benda-toples (baris akhir); baru/satu-goal-besar-k (judul elipsis, sel jadi baris)
2.0: SavingsGoalModal.kt DIGANTI: tiap isian diubah langsung di sini, tidak ada layar Edit | GoalStore (goals.md), `monthlySaving` (rumus diubah) | Screen BARU `SavingsGoalDetailsScreen(goalId)`, polos, `SavingsGoalDetailsViewModel` BARU
Arti uang goal, `bebas`, kolom data: goals.md. 3.0 tidak punya riwayat Nabung dan Ambil: jangan menambahkannya.

## Susunan
KitBar: judul = nama (`onTitle`, `hasArrow = false`, elipsis), kanan `kit_b_trash`. Angka mini = terkumpul.
1. BigNumber terkumpul (mata uang akun), tidak bisa diketuk. Label:
|Syarat, dari atas|Label|
|---|---|
|terkumpul semua goal akun itu > saldo akun (selisih >= 1)|"Saldo Dana darurat cuma 2.000.000" (saldo, paling kecil 0)|
|terkumpul >= target|"Kekumpul semua"|
|lainnya|"Udah kekumpul"|
2. Jar lebar maks(200, 284 - 200 x (k - 1)), atas 8, tengah. JarSticker z = 2,84 x (.4k + .6).
3. Empat sel, 2 kolom, jarak 4 tegak 12 mendatar, atas 12 bawah 18; tiap sel min 34 + 18k, padding 4/6, r 16, tengah: label 13,5sp on2, nilai 17sp w600 ls -.025em baris 1,25.
|Sel|Nilai|
|---|---|
|Target|6.000.000|
|Deadline|"Agu 2027"; "Nggak ada"; bulan sudah lewat dan belum penuh: "Lewat, Okt 2026"|
|ketiga|lihat Hitungan|
|Akun|nama akun, boleh 2 baris|
   Ada nilai yang lebih lebar dari lebar sel - 12 (Akun tidak dihitung, ia membungkus): SEMUA jadi satu kolom, label kiri, nilai kanan, jarak 14, padding sisi 0. Uang tidak pernah patah baris.
4. Tombol, jarak 8: "Nabung" utama. Penuh: "Nabung" alt + "Pakai uangnya" utama, lebar = teks + 32, sisa ruang dibagi dua; tidak muat = bertumpuk. Ikut isi, tidak menempel.

## Keadaan
|Keadaan|Yang berubah|
|---|---|
|Penuh / lebih|Stiker hitam 100%, label, sel ketiga, dua tombol|
|Lewat deadline|"Lewat, Okt 2026", sel ketiga "Kurang". Tanpa merah|
|Hide saldo|Uang jadi titik, kaca buram, stiker ikon saja. Label selalu "Udah kekumpul", tombol selalu satu "Nabung", sel ketiga Per bulan / Kurang seperti belum penuh|
|Akun asing|"USD 120,00"; lembarnya mata uang itu dengan simbol (`$`)|
|360, 1,3x|Toples 224|
|k >= 1,6|Toples 200|
|Memuat|Langsung dari `GoalStore.goals`; masih null: Skeleton angka + toples kosong|
|Gagal simpan|Nilai lama, KitToast galat "Belum kesimpan" + "Coba lagi"|
|Goal sudah tidak ada (juga karena Hapus)|Satu-satunya jalan keluar: `nav.backTo(SavingsGoalsScreen)`, sekali|

## Sentuhan
|Apa|Akibat|
|---|---|
|Toples, "Nabung"|Lembar Nabung|
|"Pakai uangnya"|Lembar Ambil, terisi semua uangnya|
|Judul|Lembar Nama|
|Target|AmountSheet "Target", > 0|
|Deadline|Lembar Deadline|
|"Per bulan"|AmountSheet "Per bulan": mengubah deadline = bulan ini + naikkan(kurang / isian), 1 sampai 132 bulan|
|"Kurang" / "Lebih"|Tidak bisa diketuk (nilai on; Kurang 0 = on2)|
|Akun|AccountSheet; lihat Pindah akun|
|`kit_b_trash`|ConfirmPopup "Hapus goal Laptop?", KitTile ikon goal, "Saldo akunnya nggak berubah." (hanya kalau terkumpul > 0), "Hapus". Tersimpan: KitToast "Udah dihapus" + "Batalin", halaman keluar sendiri (Keadaan)|

## Lembar
**Nabung / Ambil** = AmountSheet (04), tombol "Tambah" / "Ambil". Kiri ikon kalkulator: tautan 15sp w600 on2 tinggi 44 "Ambil" / "Nabung" yang menukar arah di tempat, angka yang diketik tetap; hanya kalau terkumpul > 0.
Di antara angka dan papan: satu baris min 44 (`below`, menggantikan jarak 18 di bawah angka), 6 di bawah angka, 12 di atas papan, 14,5sp baris 1,3, tengah. Dua teks di tempat yang sama, silang .18 s; tinggi = yang TERTINGGI dari keduanya (termasuk pil) sejak lembar dibuka, jadi tidak berubah saat mengetik:
|Arah|Biasa (on2 w500)|Tidak cukup (on w600)|
|---|---|---|
|Nabung|"600.000 bebas di Dana darurat"|isian > bebas: "Cuma 600.000 bebas di Dana darurat". bebas 0, langsung tampil: "Uang Dana darurat udah kepakai semua"; saldo <= 0: "BCA lagi kosong"|
|Ambil|kosong|isian > terkumpul: "Cuma ada 200.000 di Liburan"|
- Nabung tidak cukup dan ada akun lain bersaldo > 0: KitPill "Transfer" di kanannya (jarak 12; tidak muat: di bawahnya, jarak 4, seperti di -nabung-k: tinggi 89). Buka Transaksi baru, Transfer, dari akun lain dengan saldo terbesar (nilai mata uang utama) ke akun goal, jumlah = isian - bebas (dikonversi, dibulatkan ke atas; 0 = kosong). Simpan atau batal: pulang ke sini, lembar Nabung terbuka lagi dengan angka tadi (lembar mana yang terbuka dan isiannya = `rememberSaveable` di layar ini).
- Tidak cukup lalu ditekan "Tambah"/"Ambil": lembar tetap disusun (AmountSheet tidak menutup dirinya), Reject, teksnya berkedip alfa .25 ke 1 260 ms.
- Boleh melebihi target.
- Sesudah Ambil: KitToast "Udah diambil" + "Catat" = Transaksi baru, Pengeluaran, akun goal, jumlah itu. Sesudah Nabung: tanpa toast.
- Hide saldo: "•••••• bebas di Dana darurat".

**Nama** = TextSheet maks 26 dengan tombol ikon 56 r 18 tb di kiri kotak, jarak 10. Ketuk = IconSheet menggantikan lembar; pilih = nama yang sedang diketik (`before(text)`; kosong: nama lama) + ikon langsung tersimpan.
**Deadline**: kanan judul tautan "Nggak ada" (terpilih: on). Kepala panah 48, tahun 17sb w600; kisi 4 kolom, jarak 4/6, sel 52 r 26, "Jan" 16sb w500, terpilih pri/onpri w600. Ketuk = simpan dan tutup, tanpa tombol. Bisa dipilih: bulan depan sampai 132 bulan ke depan; bulan lain on3 mati, panah mati kalau setahun itu tidak ada yang bisa dipilih. Dibuka di tahun pilihan, atau tahun pertama yang bisa. Deadline yang sudah tidak bisa dipilih: tidak ada bulan yang tertanda.

## Hitungan
|Sel ketiga, dari atas|Label, nilai|
|---|---|
|terkumpul > target|"Lebih", selisih|
|terkumpul = target|"Kurang", 0|
|tanpa deadline atau lewat|"Kurang", target - terkumpul|
|lainnya|"Per bulan", naikkan((target - terkumpul) / n)|
- n = maks(1, selisih bulan kalender dari bulan ini ke bulan deadline). Des 2026 ke Agu 2027 = 8; 4.800.000 / 8 = 600.000. Dibulatkan ke atas ke satuan utuh; kripto 8 desimal.
- Lewat = bulan deadline < bulan ini.
- Pindah akun: uangnya harus muat. `terkumpul x kurs > bebas(akun baru)` = ditolak, KitToast galat "Cuma 500.000 bebas di GoPay". Mata uang beda tanpa kurs = ditolak juga: akun lama, KitToast galat "Belum ada kurs" (`k3_common_no_rate`). Ada kurs: target dan terkumpul dikonversi kurs hari ini (rupiah bulat, lain 2 desimal, kripto 8).

## Gerak
Lembar turun, 240 ms, lalu serentak: `JarMotion(partLama, ms)` 1050 ms; angka besar ganti dengan digit naik .22em .22 s; sel ganti di tempat. Persen berubah: dua JarSticker melebur 260 ms tunda 740. Pindah halaman sebelum itu: tidak ada yang digerakkan. `calm`: langsung ke akhir.

## Aksesibilitas
Toples "Nabung ke Laptop, 7%, 600.000 dari 9.000.000"; Hide "Nabung ke Laptop". Baris bebas = liveRegion Polite. Tombol ikon "Ganti ikon". Bulan dibaca lengkap "Agustus 2027".

## Data
- Kolom: goals.md. Nabung/Ambil = `saved` + atau - isian, dibatasi 0 sampai 999.999.999.999, BigDecimal.
- `deadlineEpochDay` = hari terakhir bulan pilihan. Nilai 2.0 di tengah bulan dibiarkan sampai diubah.
- `monthlySaving` 2.0 menghitung bulan dari tanggal (24 Des ke 31 Agu = 9): ganti ke selisih `YearMonth`, sesuaikan MonthlySavingTest.
- Simpan dan hapus memakai `id` goal, bukan accountId. "Transfer" dan "Catat" = parameter `toAccountId` dan `amount` di EditTransactionScreen (02-peta).

## Beres kalau
1. Nabung 600.000 ke Dana darurat: terkumpul 1.800.000, 30%, koin lama tidak berpindah, saldo akun tetap 2.000.000.
2. Nabung 900.000: ditolak di tempat, tinggi lembar tidak berubah satu piksel.
3. Transfer lalu Simpan: lembar Nabung terbuka lagi berisi 900.000 dan sudah cukup.
4. Per bulan diisi 1.000.000: deadline jadi 5 bulan lagi (Mei 2027).
5. Ambil semua: toples kosong, 0%, tautan "Ambil" hilang.
6. Pindah ke akun USD lalu balik: selisih paling banyak pembulatan.
