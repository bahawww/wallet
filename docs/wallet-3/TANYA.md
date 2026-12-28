# Pertanyaan untuk Bahar

- `kode/data/` (AccountRules, FilterRules, MoneyRules, PeriodRules dan ujinya, sudah dipasang di shared/domain/money): `detekt` menemukan 86 temuan di berkas itu saja, padahal keadaan awal 0 dan RENCANA mewajibkan lulus. Boleh dirapikan atau diberi `@Suppress` tanpa mengubah hitungan? SELESAI: boleh dirapikan gayanya tanpa mengubah hitungan; sudah dirapikan, `detekt` lulus dan uji *RulesTest lulus.
- `08-data.md` butir 7: satu backup bisa berisi dua saldo awal untuk satu akun (3.0, dibuka 2.0, lalu balik ke 3.0); keduanya mendapat id `openingId(akun)` yang sama sehingga hanya yang terakhir tersimpan dan saldo bisa berubah. Dijumlahkan, atau cukup salah satu? Sementara: dijumlahkan jadi satu baris (INCOME dikurangi EXPENSE, tanggal paling awal, baris terhapus tidak dihitung); terhadap saldo awal yang sudah ada di HP, yang dari backup menang.
- `Migration133to134Test.kt` baris 48 (paket desain) gagal di Android 11: kolom REAL dibaca dengan `getString`, dan Android memberi `6e+06` untuk 6000000.5, juga di data 133 sebelum migrasi. `getDouble` memberi 6000000.5 sebelum dan sesudahnya. Boleh ujinya membaca kolom itu dengan `getDouble`? SELESAI: Bahar bilang boleh, 12 uji migrasi lulus.

- `08-data.md` butir 4, ganti mata uang akun: jumlah kecil bisa bulat jadi 0 (mis. Rp 50 ke USD), padahal transaksi 0 tidak tampil di mana pun. Sementara: disimpan satuan terkecil (0,01 USD; 1 untuk IDR). Setuju?
- `08-data.md` butir 4: template transfer dua mata uang tanpa `toAmount` ikut aturan "diisi amount dulu", sehingga sesudah ganti mata uang ia tercatat satu banding satu (di 2.0 ditolak). SELESAI: Bahar bilang tolak seperti 2.0. `toAmount` hanya diisi kalau kedua akun tadinya satu mata uang; selain itu tetap kosong dan templatenya tidak tercatat.
- `08-data.md` butir 4 "Tanpa kurs: hanya kode" lawan `layar/akun-edit.md` "`balance` = angka di form": tanpa kurs angkanya tidak dikonversi, tetapi `setBalance(balance)` tetap jalan supaya saldo yang diketik tidak hilang. Benar?
- `layar/satu-utang.md`, pindah mata uang utang: kurs lama ke baru hari ini belum ada (mis. belum pernah tersambung). Sementara: `SaveLoanUseCase.loan` balik `false`, tidak ada yang berubah. Benar, atau pindah tanpa konversi seperti akun ("hanya kode")?
- `layar/utang-baru.md`, arah balik: pada data 2.0 judul transaksi AWAL adalah nama utang (bukan note), jadi dibaca harfiah note utang hilang begitu transaksinya diedit. Sementara: description kosong dan judul == note lama ATAU nama utang, note tetap.
- `05b-benda-kertas.md`: `benda-toples.webp` tidak ada di paket `05b`. Dibandingkan di tahap 4a bersama gambar Goals. (`benda-struk.webp` ada di paket Laporan, sudah cocok.)
- `03-komponen.md` KitTile "logo gelap di mode gelap: latar #f4f4f5": `06-aset.md` dan KitLogos tidak menandai logo mana yang gelap (hanya `darkRes` dan putih di mode gelap). Sementara: ikut 06, tanpa pelat. Logo mana yang perlu pelat?

- `kom-*` (7 gambar, 03): `banding.py` masih GAGAL dengan 9 sampai 31 kotak beda per gambar (bentuk paling banyak 0,24%, maks 1), semuanya ikon dan huruf yang beda pecahan piksel (di bawah 1 dp). Dengan batas yang sama tetapi geseran seperempat piksel (`alat/banding-halus.py`, tambahan pemimpin) ketujuhnya 0 kotak beda. `banding.py` dan toleransinya tidak diubah. Sementara: gambar yang hanya gagal begini dianggap lolos sesudah dilihat. Boleh?
- `KitType.section` (03 DayHeader): spec dan kode jarak huruf -.03em, di gambar -.023em di ketiga ukuran huruf (1, 1,3, 1,6). Sementara: ikut gambar.
- `tahan-l/d` (02, menu tahan baris): di gambar ikon Copy bertanda tambah, sedangkan `06-aset.md` ("Di isi, menu, popup: `kit_copy`") dan asetnya tanpa tambah. Sementara: ikut 06, jadi kedua gambar GAGAL di ikon itu saja (juga di `banding-halus.py`). Ganti isi `kit_copy`, atau gambarnya yang lama?
- `02-kerangka.md` KitToast "dengan aksi: tetap sampai aksi lain diketuk atau gulir > 40": sementara dibaca sebagai ketukan apa pun di luar toast atau gulir > 40, sesudah 4 s. Atau hanya ketukan pada tombol/baris yang berbuat sesuatu?
- `02-kerangka.md` Skeleton "denyut alfa 1 ke .5 selama 1,8 s bolak-balik": sementara 1,8 s sekali jalan (3,6 s bolak-balik). Atau 1,8 s satu putaran penuh?
- `04-isian.md` CurrencySheet: `IvyCurrency.getAvailable` juga memberi kode lama (ADP, AFA "Afghani Afganistan (1927–2002)"), di `lembar-mata-uang-l` tidak ada. Sementara: daftar apa adanya; uji gambar membuang dua kode itu dari datanya. Sembunyikan kode lama di aplikasi?
- `04b` / `notifikasi`: popup izin notifikasi tidak punya gambar; teksnya dari `layar/notifikasi.md`, bentuknya ikut KitPopup. Cukup?
- `04-isian.md` Kalkulator di form: galat "Pakai" (hitungan tidak sah) tidak punya tempat di spec. Sementara: KitToast galat.
- `04b` PeriodSheet "Terakhir" dan "Ulangi": nilai awal roda tidak ditulis di spec. Sementara ikut gambar: 3 bulan untuk Terakhir, 2 minggu untuk Ulangi.
- `layar/cari.md` "Langganan <bulan>": bulan jatuh temponya atau bulan dibayarnya? Sementara: jatuh tempo (`paidForDateTime`), kalau kosong tanggal transaksinya.
- `layar/cari.md` pill "Hapus": di gambar padding samping 14, `03` 16/16. Sementara: ikut 03, jadi `cari-l/d/k` dan `-tidak-ada` GAGAL di tepi pill itu.
- `layar/cari.md` "tanpa koreksi otomatis": SearchField di `04` tidak punya pilihan keyboard, jadi belum bisa diatur. Tambahkan di kit?
- `layar/beranda.md`, gambar `beranda-kosong-k`: baris ajakan di layar pendek tergambar lebih rendah daripada 62 (`03` KitRow, tinggi min 62). Sementara: ikut 03, jadi `beranda-kosong-k` juga GAGAL di baris itu. Di layar pendek 56?
- `beranda-telat3-l`: ikon Arisan di gambar = ikon kategorinya (struk), `KitMappers.billIcon` menebak dari nama (salaman). Sementara ikut tebakan nama; mana yang berlaku?
- `layar/akun.md` "Belum ada akun": `kit_card` 20, di `akun-kosong-l` ikonnya 24. Sementara: ikut spec, gambar itu GAGAL di ikon dan teksnya. Mana yang dipakai?
- `layar/akun.md` lembar Saldo cadangan: di `akun-cadangan-l/d` angka besarnya berjarak 14/28 (halaman), `03` BigNumber lembar 6/18. Sementara: ikut gambar. Benar?
- `layar/akun-edit.md` popup hapus "Transfer terjadwal ... ikut dihitung": aturan jadwal tidak bisa berupa transfer. Sementara: transfer belum dibayar dari/ke akun itu dihitung sebagai "langganan". Benar?
- `transaksi-baru-rate-l`: pil "Pakai kurs hari ini" di gambar 14sp padding 18, `04` "Pilihan cepat" = Pill 44 (15sp padding 16). Sementara: ikut 04.
- `transaksi-baru-minus-k`: angka panjang yang mengecil bergeser 1 dp dari gambar. Dibiarkan.
- `transaksi-baru-besar-l` (2x): nama kategori di deret di gambar sekitar 18, `layar/transaksi-baru.md` 13 maks 4% W. Sementara: ikut spec.
- `beranda-k`, `-panjang-k`, `-minus-k` (360 dp, huruf 1,3): baris Telat di gambar sekitar 2 dp lebih pendek daripada hasil `03` KitRow (padding 9, isi dua baris), dan semua di bawahnya ikut bergeser 2 sampai 4 dp. Sementara: ikut 03, jadi ketiganya GAGAL.
- `beranda-huruf160-l`: panah Telat di gambar sejajar nama, `03` "Mode besar" dan `layar/beranda.md` menulis tengah baris. Sementara: ikut spec.
- `saldo-januari-l`, `saldo-huruf160-l`: angka tanggal di gambar tidak berlebar sama (tanpa `tnum`), gaya kit di `01` bertanda t. Sementara: ikut 01.
- `lembar-periode-*` judul lembar dengan panah kembali mulai di 54, `filter-*` di 56. Sementara: masing-masing ikut gambarnya (`KitSheet(afterBack)`).
- `cari-lagi-l`: blur bar atas belum tergambar pada satu bingkai uji sesudah digulir. Dilihat di emulator atau HP pada tahap 7.
