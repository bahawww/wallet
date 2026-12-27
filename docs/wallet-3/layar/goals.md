# Goals (S.target)
Gambar: goals-l, -d, -k; -satu-l, -dua-l, -campur-l/d (penuh, lewat deadline, 0, nama panjang), -kurang-l, -hide-l/d, -kosong-l/d, -muat-l. Data tiap gambar: `KitFixtureStates.kt`
2.0: feature/savings-goals SavingsGoalsScreen.kt, ProgressBar.kt, GoalColors.kt, SavingsGoalModal.kt DIGANTI | SavingsGoalsViewModel (daftar saja), CalcAccBalanceAct DIPAKAI, diubah sesuai Data | SavingsGoalsScreen (dock, + = Goal baru)

## Arti uang goal (dipakai tiga layar Goals)
Uang goal = CATATAN bagian saldo sebuah akun. Nabung dan Ambil tidak membuat transaksi dan tidak mengubah saldo. Satu akun boleh dipakai beberapa goal. Progres 2.0 (seluruh saldo akun) tidak dipakai lagi.
`terkumpul` dan `target` dalam mata uang akunnya. `bebas(akun)` = maks(0, saldo akun - jumlah terkumpul semua goal di akun itu).

## Susunan
KitBar "Goals", kanan kosong. Angka mini = total.
1. BigNumber total terkumpul (dikonversi ke mata uang utama), label "Udah kekumpul". Tidak bisa diketuk.
2. Kisi toples, urut waktu dibuat. Item = Jar, nama 16sp w600 atas 8 tengah, baris tidak dibatasi (nama maks 26 huruf), terkumpul 15sp w500 on2 atas 1. Tanpa kode untuk rupiah; akun asing "USD 120,00".
|Jumlah goal|Susunan (lebar isi 372)|
|---|---|
|1|toples 284 - 130 x (k - 1), atas 8; nama 18sp atas 14; TANPA jumlah|
|2|bertumpuk, 206 - 60 x (k - 1), jarak 20|
|3, 5, 7 ...|yang pertama sendirian di tengah selebar satu kolom, sisanya 2 kolom|
|genap >= 4|2 kolom|
Kolom = (lebar isi - 12) / 2 = 180, toples 88% kolom (158 x 188), jarak tegak 22, item sebaris rata atas.
Stiker: ikon goal + persen; z = lebar TOPLES / 100 x (.6k + .4) (1 goal: 2,84 x (.4k + .6)). Ikon berupa huruf depan: w600 ls -.03em, 9,2 z, juga saat Hide. Logo: sisi sama dengan ikon.

## Keadaan
|Keadaan|Yang berubah|
|---|---|
|Kosong|0, satu toples kosong TANPA stiker, ukuran dan jarak sama dengan baris 1 goal, "Bikin goal pertama" 18sp. Ketuk = Goal baru|
|Memuat|Skeleton seukuran "0.000.000" (230 x 53) dan "Udah kekumpul"; 3 toples kosong (susunan 3) tanpa stiker, tempat nama dan jumlah tetap kosong|
|Penuh|Koin sampai leher, stiker hitam 100%|
|0 terkumpul|Tanpa koin, "0%"|
|Terkumpul > 0 tapi < 1%|3 koin, "0%"|
|Lewat deadline|Tidak ada tanda di daftar; tampil di Satu goal|
|Saldo akun kurang|Label total jadi "Saldonya kurang 500.000"|
|Hide saldo|Titik, kaca buram, tanpa koin, tanpa persen, tanpa stiker hitam; label selalu "Udah kekumpul"|
|360, 1,3x|Susunan sama, kolom 154|
Offline: tidak berpengaruh, kurs terakhir dipakai.

## Sentuhan
Seluruh item (toples + nama) = Satu goal, SharedFly `tg-<id>`; ditekan skala .98. Tidak ada tahan, tidak ada urutkan.

## Hitungan
- Persen: 05b. Kurang = jumlah per akun (jumlah terkumpul - maks(0, saldo)) yang > 0, dikonversi; tampil kalau >= 1.
- Goal yang akunnya diarsip atau tidak dihitung di total: tetap tampil.

## Aksesibilitas
"Dana darurat, 20%, 1.200.000 dari 6.000.000". Hide: "Dana darurat". Kosong: "Bikin goal pertama".

## Data
Dari tahap 1 (08 butir 1): tabel `savings_goals` versi 134. Arti kolomnya:
|Kolom|Isi|
|---|---|
|id (kunci)|goal lama = accountId, goal baru = acak|
|saved|terkumpul. null = data 2.0 yang belum diisi|
|orderNum|1, 2, 3 ...: urutan tampil DAN `slot` Jar; tidak pernah dipakai ulang atau digeser|
- **GoalStore** BARU, @Singleton di `feature/savings-goals`, dipakai tiga ViewModel layar goal. `goals: StateFlow<GoalsData?>` (goal, akun, saldo, `bebas`) = `db.invalidationTracker.createFlow("savings_goals", "transactions", "accounts", "exchange_rates")`, `stateIn(@AppCoroutineScope, WhileSubscribed(), null)`. Tiap kabar: ada `saved` null (naik versi, balikin backup 2.0) = `GoalsUseCase.fillOldGoals()` (08) dulu, lalu isi `items()` 2.0. Dibuka = dihitung ulang, nilai lama tampil dulu; null = Memuat.
- Simpan, hapus, Batalin, dan Coba lagi = fungsi GoalStore di `@AppCoroutineScope`: selesai walau halamannya sudah ditutup. `editing`, `hideBalance`, `screens`, `DataObserver` di ViewModel 2.0: hapus.
- Goal baru: saved 0, orderNum maks + 1. Hapus lalu Batalin: baris yang sama disimpan lagi. Hapus akun menghapus semua goalnya.
- `color` tidak dipakai lagi, disimpan apa adanya; `saveMissingColor` dihapus.
- Ikon: `icon` 2.0 lewat ikon-lama-ke-baru.tsv; null = `goalIconOf(nama)` (goal-baru.md), bukan bawaan 06.

## Beres kalau
1. Uji migrasi 133 ke 134: dua goal 2.0 (saldo 2 jt dari 6 jt; saldo 8 jt dari 5 jt) jadi 33% dan 100%, tidak ada baris hilang.
2. Backup 2.0 diimpor dua kali: jumlah goal sama.
3. Data uji: 2.000.000; 20%, 7%, 8%.
4. Hapus goal kedua: letak koin goal lain tidak berubah.
5. Hide saldo: persen dan tinggi koin tidak terbaca, juga di TalkBack.
