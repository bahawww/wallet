# Goal baru (S.targetbaru)
Gambar: goal-baru-l, -d, -k, -kosong-l | lembar Deadline: satu-goal-bulan-l/d
2.0: SavingsGoalModal.kt DIGANTI | GoalStore (goals.md) DIPAKAI | Screen BARU `NewSavingsGoalScreen` (Rise, form), `NewSavingsGoalViewModel` BARU
Hanya untuk membuat. Mengubah goal = satu-goal.md, tidak ada form Edit.

## Susunan
KitBar "Goal baru", kanan `kit_b_calc`. Tanpa dock dan +.
1. BigNumber mode ketik (atas 14, bawah 26), mata uang akun terpilih, label "Target".
2. `NameRow` (04), maks 26, placeholder "Nama goal", ubinnya tombol ikon (`onTile`). Nama kosong dan ikon belum dipilih: PlainTile `kit_edit`. Lainnya KitTile ikon goal.
3. DetailRow "Deadline": "Jul 2027"; belum diisi "Nggak ada" on2.
4. DetailRow "Akun": nama akun.
5. Keypad + Simpan menempel di bawah (04). Tidak ada toples di sini.

## Keadaan
|Keadaan|Yang berubah|
|---|---|
|Dibuka|Tanpa deadline. Akun = akun pertama yang ikonnya `kit_cat_tabungan`; tidak ada: akun pertama (urutan `AccountOrder`)|
|Tidak ada akun|Baris Akun bernilai "Akun baru" on; ketuk = Akun baru, pulang langsung terpilih|
|Simpan, target 0|MissingField: label "Isi target dulu"|
|Simpan, nama kosong|MissingField kotak nama: "Isi nama dulu"|
|Simpan, tanpa akun|Buka Akun baru|
|Isian berubah, kembali|DraftGuard "Buang goal ini?"|
|Akun asing|Kode + 2 desimal, papan punya koma. Ganti dari USD ke rupiah: desimal dibuang. Angka tidak dikonversi|
|Hide saldo|Tidak berlaku, angka yang diketik terbuka|
|360, 1,3x|Semua muat, papan tombol 48|
|Gagal simpan|Form tetap, KitToast galat "Belum kesimpan" + "Coba lagi"|
Memuat, offline: tidak ada.

## Sentuhan
|Apa|Akibat|
|---|---|
|Ikon|IconSheet; pilihan sendiri menang atas saran|
|Mengetik nama|Ikon saran langsung ikut|
|Deadline|Lembar Deadline (satu-goal.md)|
|Akun|AccountSheet dengan "Akun baru"|
|Simpan|Turun ke Goals, toples baru di ujung, kosong 0%|

## Hitungan
`goalIconOf(nama)`, BARU di `feature/savings-goals`, dipakai semua ikon goal selama `icon` null, mencari di `KitIconGroups` (`words` dan label bahasa aplikasi): pecah nama jadi kata huruf kecil; kata umum (dana, tabungan, nabung, beli, buat, uang) dicoba terakhir; kata pertama yang sama persis dengan satu kata di sana menang, ikon urutan teratas dulu. Samaan: umroh = umrah, iphone = hp, ipad dan macbook = laptop, resepsi = nikah, kamera = foto. Tidak ketemu: `kitLogoOf(nama)`, kalau tidak ada huruf depan (`TileUi.Service(nama)`).

## Aksesibilitas
"Pilih ikon", kotak "Nama goal".

## Data
Kolom dan penyimpanan: goals.md. Goal baru: saved 0.0 (bukan null), orderNum maks + 1, icon = nama drawable atau null kalau saran, deadlineEpochDay = akhir bulan.
Akun yang sudah punya goal tetap ditawarkan (beda dari 2.0: `rememberOfferedAccounts` dihapus).

## Beres kalau
1. "Sepeda" langsung berikon sepeda; hapus namanya: kembali ke pensil.
2. Dua goal di akun yang sama tersimpan dan tampil dua-duanya.
3. Urutan yang kurang: target, lalu nama, lalu akun.
4. Kembali dari form yang belum disentuh: tanpa popup.
