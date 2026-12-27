# Backup (Setting > Data, S.autobackup, Balikin backup)
Gambar: backup-l, backup-d, backup-k (kecil), backup-mati-l, backup-jalan-l, backup-nunggu-l, backup-gagal-l, backup-hilang-d, backup-tanpa-akun-l, backup-tolak-l. Simpan file: di setting.md; Balikin backup: di import.md
2.0: `AutoBackupRows.kt` (dihapus pekerja Setting), `ProgressModal`, flow/`IvyWalletSteps.kt` DIGANTI | `BackupDataUseCase`, `ExportCsvUseCase`, `AutoBackup`, `AutoBackupWorker` DIPAKAI | BARU `AutoBackupScreen` (polos); `AutoBackupViewModel` baru di paket `com.ivy.settings.backup` (`AutoBackup`, `BackupFolder`, `SharedPrefs`, akun); `SettingsViewModel` tidak disentuh; restore = `ImportScreen(restoreBackup = true)`, dikerjakan bersama Import: cukup baca bagian "Balikin backup"

## Simpan file (Backup dan Export CSV)
`FileExporter` dan `FilePopup` (filter-export.md bagian 3; Backup: `isBackup = true`), nama `WalletBackup_20261224-1720.zip` / `WalletExport_20261224-1720.csv`.
Export CSV tanpa transaksi: toast "Belum ada transaksi", pemilih tidak dibuka. Backup jadi: nilai baris Backup langsung "Hari ini".

## Susunan: Auto backup
1. KitBar "Auto backup".
2. Status di tempat BigNumber: 40sb w600 ls -.048em baris 1,2 (maks 11% lebar), label 15sp on2 6 di bawahnya, padding 14/28.
3. 6 di bawah: SwitchRow 56 "Auto backup"; Segmented Harian / Mingguan (atas 6, bawah 8); KitRow 56 "Folder", nilai nama folder on2.
4. Tombol 54 menempel di bawah: inset nav + 16, sisi 20. Fade bawah 130, penuh di 46%.

## Keadaan
Lebih dari satu yang benar: urut Mati, Berjalan, WAITING, tanpa akun, lalu hasil terakhir.
| Keadaan | Status / label | Tombol |
|---|---|---|
| Mati (menyala tanpa hasil: sama, semua hidup) | Hari backup terakhir apa pun, atau "Belum pernah" / "Backup terakhir". Segmented dan Folder mati (on3, tanpa penanda), Folder "Belum dipilih" | Backup sekarang, mati |
| Berhasil | `kitDay`: "Hari ini", "Kemarin", "Selasa, 22 Des" / "Backup jam 09.24". Yang terakhir backup manual: "Backup terakhir" | Backup sekarang |
| Berjalan | status lama / "Lagi backup" | Diganti garis 180x3 r 2 (sel, isi on) di tempat yang sama. Tidak ada persen dari worker: ke 90% dalam 1,1 s, penuh saat selesai (snapshot: 55%) |
| WAITING | status lama / "Nunggu baterai atau memori lega" | mati |
| FAILED | "Gagal" / "Memori HP penuh" (`context.filesDir.usableSpace` < 20 MB), lainnya "File nggak kesimpan" | Coba lagi |
| FOLDER_LOST | "Folder hilang" / "Udah dihapus atau dipindah" | Pilih folder |
| Tanpa akun saat ini (hasil NOTHING_TO_BACK_UP padahal akunnya ada = tanpa hasil) | "Belum pernah" / "Backup terakhir" | Tambah akun dulu = S.akunedit |
Memuat, offline: tidak ada. Hide saldo: tidak ada uang di sini.

## Sentuhan
| Apa | Akibat |
|---|---|
| Sakelar mati | SELALU pemilih folder Android (`turnOff()` melupakan folder); batal = tetap mati. Folder dipilih = menyala dan langsung backup |
| Sakelar nyala | Mati. Pilihan sering tetap |
| Harian / Mingguan | `AutoBackup.setFrequency` |
| Folder | Pemilih folder, lalu langsung backup |
| Folder ditolak | Toast galat "Folder Foto nggak bisa buat backup" (boleh dua baris) + "Ganti" (= pemilih lagi), 12 di atas tombol. Nama = `BackupFolder.name(uri)`; `chooseFolder(): Boolean` tetap |
| HP tanpa pemilih folder | Toast galat "HP ini nggak punya aplikasi buat pilih folder" |

## Balikin backup
Dari Setting > Balikin backup, Import > Backup Wallet, atau intro. Langkah, ukuran, Kembali, dan gerak sama dengan import.md; judul bilah selalu "Balikin backup". Bedanya:
1. **Cara** (S.imporcara): ubin `kit_shield`, "Backup Wallet"; langkah "Bikin backup di Wallet lama" / "Setting, lalu Backup. Bukan File CSV.", "Pilih file ZIP atau JSON". Tanpa Play Store. Tombol "Pilih file".
2. **Cek**: angka = jumlah transaksi (tanpa yang terhapus), label "transaksi"; pill nama file; 5 transaksi terbaru di kertas dengan kolom Tanggal (24/12/2026), Nama, Jumlah, Tipe, Akun, Ke, Kategori, Catatan; 20 di bawah kertas DetailRow Akun, Kategori, Langganan (yang 0 hilang), ketuk = lembar daftarnya. Tanpa transaksi: 0, tanpa kertas. Tombol "Balikin".
   Lembar: KitRow tanpa panah, tidak bisa diketuk: Akun (ubin, nama, saldo = transaksi di backup yang sudah dibayar dan tidak terhapus, transfer per sisi), Kategori (ubin, nama), Langganan (ubin, nama, jumlah). Uang di sini ikut Hide saldo; isi kertas tidak.
3. Sudah ada transaksi, langganan, budget, goal, atau utang: ConfirmPopup ubin `kit_shield`, "Balikin backup?", "Setting dan data yang sama bakal ketimpa.", "Balikin". Selain itu langsung.
4. Berjalan: sama dengan import, garis ikut `onProgress`.
5. **Hasil**: angka, "transaksi balik", baris yang sama, "Batalin backup ini", tombol "Lihat transaksi".
6. Galat (bukan ZIP atau JSON Wallet, isi rusak): bar tetap "Balikin backup", `kit_x`, "File nggak kebaca", "Bukan file backup Wallet", tombol "Pilih file lain".
7. **Batalin**: popup import.md, judul "Batalin backup ini?". "48 transaksi dihapus lagi." = transaksi yang belum ada sebelum balikin; 0 = tanpa kalimat. Angka itu juga nilai baris "Batalin backup" di S.impor.

`BackupDataUseCase` (dari tahap 1): `readBackup(uri): IvyWalletCompleteData?` (tanpa menulis; null = galat, tidak pernah jadi hasil 0 baris), `restore(data, onProgress): RestoreUndo`, `undoRestore(undo)`.
- `restore` menyimpan `generateJsonBackup()` ke `cacheDir` sebelum menulis; hilang saat proses mati. `RestoreUndo(file: File, addedTransactions: Int, restoredIds: Map<String, List<String>>)`: nama tabel ke id dari backup (`tags_association`: "tagId associatedId"; `settings` tidak ada di sana). Gagal di tengah = lempar galat, tidak ada yang tertulis (satu transaksi database).
- `undoRestore`: per tabel, id dari backup yang tidak ada di simpanan = dihapus; yang ada = ditulis balik; setting dan sharedPrefs ditulis balik. Data yang dibuat sesudah balikin tetap. Satu transaksi database.

## Data
- Sakelar menyala = `autoBackup.settings` tidak null (2.0).
- `last_backup_at` (Long, SharedPrefs, 08 butir 5): ditulis backup manual dan otomatis yang berhasil, tidak dihapus saat ganti folder atau mati (`forgetStatus()` hanya menghapus kunci 2.0). Baris Backup, status, dan popup hapus data memakai yang terbaru dari ini dan `lastSuccess`. 2.0 dengan `data_backup_completed = true` tanpa waktu: nilai baris Backup kosong.
- `auto_backup_*`, `last_backup_at`, PIN: JANGAN ikut backup. Yang ikut: kolom B di 08 butir 5.
- Format file tidak berubah: UTF-16, satu `.json` dalam ZIP, field lama tetap.

## Aksesibilitas
Garis: `progressBarRangeInfo` "Lagi backup". Status `liveRegion` Polite. Segmented: grup "Seberapa sering".

## Beres kalau
1. Backup 2.0 (v133) balik utuh di 3.0, dan backup 3.0 terbuka di 2.0.
2. Balikin lalu Batalin: `generateJsonBackup()` sama dengan sebelumnya.
3. Cabut akses folder di HP, Backup sekarang: "Folder hilang", baris Setting ikut.
4. Tombol, garis, dan toast tidak menggeser isi lain.
5. Backup manual jadi: baris Backup di Setting dan status Auto backup "Hari ini".
