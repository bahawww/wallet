# Pertanyaan untuk Bahar

- `kode/data/` (AccountRules, FilterRules, MoneyRules, PeriodRules dan ujinya, sudah dipasang di shared/domain/money): `detekt` menemukan 86 temuan di berkas itu saja, padahal keadaan awal 0 dan RENCANA mewajibkan lulus. Boleh dirapikan atau diberi `@Suppress` tanpa mengubah hitungan?
- `08-data.md` butir 7: satu backup bisa berisi dua saldo awal untuk satu akun (3.0, dibuka 2.0, lalu balik ke 3.0); keduanya mendapat id `openingId(akun)` yang sama sehingga hanya yang terakhir tersimpan dan saldo bisa berubah. Dijumlahkan, atau cukup salah satu?
- `Migration133to134Test.kt` baris 48 (paket desain) gagal di Android 11: kolom REAL dibaca dengan `getString`, dan Android memberi `6e+06` untuk 6000000.5, juga di data 133 sebelum migrasi. `getDouble` memberi 6000000.5 sebelum dan sesudahnya. Boleh ujinya membaca kolom itu dengan `getDouble`?
