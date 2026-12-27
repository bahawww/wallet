# Akun baru, Edit akun (S.akunedit)
Gambar: gambar/akun-edit-l, -d, -k, -warna-l (warna sendiri), -baru-l, -baru-d, -baru-k, -baru-ovo-l, -usd-l, -kredit-d, -tipe-l, -hapus-l, -hapus-d
2.0: temp/legacy-code ...modal/edit/AccountModal.kt dan jendela hapus di TransactionsScreen DIGANTI | AccountCreator (`createAccount`, `editAccount`), `TransactionsViewModel.deleteAccount` DIPAKAI (hapus: usecase di Data). AccountModal.kt dibiarkan selama layar lain memakainya | Screen BARU `EditAccountScreen(accountId: UUID?)` + `EditAccountViewModel` di feature/accounts, `rises = true`

## Susunan
Satu halaman, polos. KitBar "Akun baru" / "Edit akun"; kanan `kit_b_trash` hanya saat edit.
1. AccountCard `Stack` setinggi penuh (200), isi mulai tepat di garis isi, tidak bisa diketuk: nama (kosong: "Akun baru"), saldo, padanan Rp untuk mata uang lain. Berubah langsung dengan isian.
2. Delapan warna: 8 kolom sama, melebar 8 ke tiap sisi (<= 380: 4,6), atas 20 bawah 10, tinggi 52; lingkaran 32 dengan garis dalam 1 edge; terpilih: cincin 42 tebal 2 on (alfa 200). Ditekan .92, 240 easeTap. Urut: Merah, Kuning, Hijau, Tosca, Biru, Ungu, Abu-abu, Hitam (kode warna 06).
3. Akun baru saja: QuickNames `k3_input_quick_account` tanpa nama yang sudah dipakai, atas 4 bawah 10.
4. DetailRow 54, tanpa panah; Nama dan Ikon = `KitRow(isQuiet = true, minHeight = 54.dp, end = { kotak / ikon })`:
| Label | Nilai |
|---|---|
| Nama | kotak teks rata kanan, tinggi 36, placeholder "Nama akun", maks 20 |
| Tipe | Bank |
| Ikon | ikon 24 |
| Mata uang | IDR |
| Saldo awal (edit: Saldo) | 0, "USD 1.200,50", "−850.000" |
| Masuk total saldo | sakelar; label w500 on2; sakelar tetap di kanan di semua ukuran huruf |
5. Tombol "Simpan" tetap di bawah: inset nav + 16, sisi 20. Fade di belakangnya 84 + 60k, bg penuh mulai 42%.
Papan ketik HP tidak dibuka sendiri. Terbuka: Simpan naik 16 di atasnya, baris Nama digulir sampai tampak; Selesai menutupnya.

## Keadaan
| Keadaan | Yang berubah |
|---|---|
| Nama bermerek (13 bank/e-wallet, Tunai) | kartu warna merek, tinta putih, logo; tidak ada cincin warna |
| Nama tidak bermerek lagi, warna belum dipilih | kartu Ungu, cincin Ungu |
| "BCA 2" | warna BCA, tinta putih, tetapi ikon + nama (akun-kembar-l): dua kartu harus bisa dibedakan |
| Warna ditekan pada akun bermerek | kartu warna itu, logo tetap, tinta `inkOn`; tekan warna yang sama lagi = balik ke warna merek. Akun tanpa merek: tidak ada yang berubah |
| Akun 2.0 dengan warna lama | cincin di warna yang tampil (hasil petaan 06) |
| Edit, saldo belum diisi (layar/akun.md) | kartu tanpa saldo; nilai baris Saldo "Isi" on2; lembarnya kosong, judul "Saldo awal" |
| Nama kosong lalu Simpan | placeholder "Isi nama dulu" (MissingField) |
| Nama sudah dipakai (tanpa beda huruf besar) | saat kotak ditinggal atau Simpan: jadi "BCA 2", "BCA 3"; dasar nama dipotong 17 huruf; toast "Disimpan jadi BCA 2" |
| Tanpa kurs | padanan "Belum ada kurs" |
| Hide saldo | saldo di kartu dan baris ditutup; AmountSheet ikut 02 |
| Memuat | hanya bilah sampai akun terbaca (tertutup gerak Rise), tanpa kerangka |
| Galat | toast galat + Coba lagi, isian tetap |
| 360 dp 1,3x | isi menggulir di balik Simpan (akun-edit-k) |

## Sentuhan
| Apa | Akibat |
|---|---|
| Nama cepat | isi nama, warna merek, Tipe E-wallet (GoPay, OVO, DANA, ShopeePay) atau Bank, ikon ikut Tipe |
| Mengetik nama bermerek | warna merek menggantikan warna; Tipe ikut kalau belum disentuh |
| Tipe | ListSheet dengan PlainTile: Bank, E-wallet, Tunai, Tabungan, Kartu kredit. Ikon ikut berganti kecuali sudah dipilih sendiri |
| Ikon | IconSheet |
| Mata uang | CurrencySheet, `allowsFree` |
| Saldo | AmountSheet, judul "Saldo awal" / "Saldo", minus dan 0 boleh |
| Simpan | simpan, Sink ke asal, toast "Udah disimpan". Dibuka dari AccountSheet: pulang dengan akun baru terpilih |
| Kembali dengan isian berubah | DraftGuard, judul "Buang akun ini?" / "Buang perubahan ini?" |
| Hapus | HoldConfirm |

Ganti mata uang: akun baru = angka yang diketik tetap; edit = angkanya dikurs, dibulatkan ke desimal mata uang baru; tanpa kurs = angka tetap. Baru tersimpan di Simpan; akun yang sudah punya transaksi: WaitSheet "Lagi dihitung" (k3_loan_wait) selama hitung ulang.
Warna awal akun baru: yang pertama belum dipakai akun lain dari Ungu, Hijau, Merah, Hitam, Biru, Tosca, Kuning, Abu-abu; semua terpakai = Ungu.

## Popup hapus
HoldConfirm (02): AccountCard `Popup` hanya nama, "Hapus akun BCA?", isi "352 transaksi dan 11 langganan ikut hilang, nggak bisa dibalikin." Tombol "Tahan buat hapus", bawahnya "Batal".
- Isi: ambil yang > 0 dari transaksi, langganan, goal (semua goal akun ini), template, paling banyak DUA yang pertama. Transfer terjadwal dan template yang menuju akun ini ikut dihitung. Semua 0: "Nggak bisa dibalikin."
- Sesudahnya: `nav.forget { halaman satu akun dan kategori akun ini }` (02-peta), lalu `nav.back()`: ke Akun atau Beranda, toast "BCA dihapus". Tanpa Batalin.

## Hitungan
Jumlah transaksi = semua yang sudah terjadi, termasuk transfer dari dan ke akun ini, semua waktu, tanpa saldo awal dan biaya admin. Langganan = aturan jadwal akun ini yang tidak di-stop. Dihitung di ViewModel dari `findAll()` tiap repository (transaksi: `TransactionRepository.findAll()`, sudah tanpa saldo awal), tanpa DAO baru.

## Gerak
Warna kartu dan tinta 300 Fade. Nama dan logo berganti langsung. Popup: 02.

## Aksesibilitas
Warna: RadioButton "Merah" dst. Kartu dibaca sekali sebagai pratinjau: "OVO, 0". Ikon: "Ikon, " + nama ikon. Tong sampah: "Hapus akun". Tombol tahan: 02.

## Data
Sudah ada: `CreateAccountData` (name, currency, color, icon, balance, includeBalance), kolom accounts. Tidak ada kolom baru. Aturan bersama (saldo awal, ganti mata uang, hapus): 08-data.md.
- **Warna**: simpan warna kartu yang tampil; bermerek tanpa pilihan = warna merek (06). Edit tanpa menyentuh warna atau mengganti merek = nilai lama tetap.
- **Tipe** hanya menentukan ikon bawaan, jadi TIDAK ada kolom. Tampilkan dari ikon: bank/dompet/koin/tabungan/credit_card = tipenya; ikon lain = isi `account_type_<id>` (08; ditulis hanya kalau ikonnya dipilih sendiri), kosong = E-wallet untuk nama e-wallet, Tunai untuk Tunai, selain itu Bank. Tidak masuk backup.
- **Ikon** akun lama: tidak dipilih ulang = nilai lama tetap (06).
- **Akun baru**: `createAccount` jadi mengembalikan `UUID?` (hasil balik, 02-peta; null = gagal) dan memakai `OpeningBalanceUseCase.setBalance` berjudul `k3_account_opening` (dibaca AccountCreator dari `@ApplicationContext`); `orderNum` = maks + 1.
- **Edit saldo** = penyesuaian: `editAccount` mengirim `adjustTransactionTitle` = `k3_account_adjustment` ("Adjust balance" lama di data dibiarkan), dipakai juga satu akun. Belum diisi: `setBalance(isian)`; barisnya tidak disentuh = tetap belum diisi.
- **Ganti mata uang** (edit): `ChangeAccountCurrencyUseCase` dengan `balance` = angka di form, juga kalau saldonya ikut diganti; tanpa penyesuaian, dan akunnya jadi terisi.
- **Hapus**: `DeleteAccountUseCase`; saldo akun LAIN tidak boleh berubah. Utang dan budget yang menunjuk akun ini: seperti 2.0.

## Beres kalau
1. Ketik "ovo": kartu ungu, logo OVO putih, Tipe E-wallet. Hapus satu huruf: kembali ikon + nama.
2. Akun kedua "BCA" tersimpan "BCA 2".
3. Hapus GoPay: saldo BCA tetap 8.465.500, transfer "Isi saldo GoPay" hilang.
4. Tunai ganti ke USD lalu balik ke IDR: saldo sama, selisih hanya pembulatan; tidak ada pemasukan baru.
5. Lepas sebelum 1 detik: tidak ada yang terhapus.
6. Backup dari sini dibuka di 2.0: saldo semua akun sama.
