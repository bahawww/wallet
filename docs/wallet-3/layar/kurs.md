# Kurs (S.kurs)
Gambar: kurs-l, kurs-d, kurs-k (kecil), kurs-ketik-l, kurs-tukar-d, kurs-usd-d (utama USD), kurs-sendiri-l, kurs-ubah-l, kurs-hapus-l, kurs-tambah-l, kurs-kode-l, kurs-minimum-k (angka besar), kurs-kosong-l/d, kurs-muat-l
2.0: feature/exchange-rates `ExchangeRatesScreen.kt`, `component/RateItem.kt`, `modal/AddRateModal.kt` DIGANTI | `ExchangeRatesViewModel`, `RatesState`, `RatesEvent`, `ExchangeRatesRepository`, `SyncExchangeRatesUseCase` DIPAKAI | `ExchangeRatesScreen`
Dock ada, + = Tambah mata uang (`PageAdd`, bukan pindah halaman). `U` = mata uang utama. Harga selalu "1 X = v U". Simbol = `kitSymbol(kode)`.

## Susunan
1. KitBar "Kurs", kiri Kembali, kanan kosong. Angka mini = hasil, tanpa simbol.
2. BigNumber hasil, simbol + label nama mata uang hasil ("Rupiah"), padding bawah 14: `typed` = teks hasil (Hitungan), `hasCursor = false`, jadi Hide saldo tidak menutupnya. Tanpa panah di label. Di layar ini simbol, bukan kode ($, €).
3. Pil isian: tengah, tinggi 50, r 25, sf, 20sb. Kiri (sisi kiri 20): simbol w500 on2, jarak .3em, angka w600 on, kursor 2 x .95em 3 di kanan (tampak saat papan naik, tempatnya selalu ada). Kanan 52x50: `kit_swap` 22 on2.
4. DayHeader "Mata uang", atas 24, kanan tanggal kurs ("24 Des").
5. Baris 62 (digambar di layar ini, bukan KitRow): ubin 42 r 12 sf berisi simbol w600 (1 huruf 19, 2: 16, 3: 13, 4: 11, tanpa skala; potong 4 huruf), nama, kode di bawahnya, harga di kanan. Kode sendiri: nama = kode, tanpa keterangan.
   Terpilih: ubin pri/onpri (.2 s) dan pil sf r 18 di belakang harga, melebar 11 kiri-kanan dan 7 atas-bawah; angka tidak bergeser. Kurs isian sendiri: "Kurs sendiri" di bawah harga.
6. `KeypadPanel(button = null)`: hanya empat baris tombol, turun saat layar dibuka.

## Keadaan
| Keadaan | Rupa |
|---|---|
| Biasa | Terpilih = pilihan terakhir. Belum pernah, atau yang terpilih dihapus: yang paling atas selain IDR. Isian 100 dan arah X ke U tiap kali layar dibuka |
| Isian dihapus habis | Pil "0", hasil 0 |
| Memuat: belum ada kurs untuk U dan pengambilan masih jalan (juga sesudah "Coba lagi") | Skeleton 5 baris mulai di atas, tanpa angka besar |
| Belum ada kurs untuk U dan gagal ambil | Tengah, 190 di bawah awal isi: "Kurs butuh internet" (body w600), jarak 16, KitPill Big "Coba lagi". + tetap jalan |
| Satu mata uang tanpa kurs | Harga "Belum ada kurs", hasil 0. Terpilih lalu diketuk: AmountSheet kosong |
| Offline tapi punya kurs | Tidak ada pesan. Tanggal di judul tetap tanggal kurs yang dipakai |
| Tanggal tidak diketahui (data 2.0) | Kanan judul kosong sampai sinkron berhasil |
| Hide saldo | Tidak ada yang ditutup: ini kurs, bukan uang pengguna |
| Nama panjang | Nama 2 baris, harga utuh |
| Huruf besar | Harga tetap di kanan (bukan turun ke bawah) |
| U bukan IDR | Rupiah masuk daftar, paling atas. U tidak pernah ada di daftar |

## Sentuhan
| Apa | Akibat |
|---|---|
| Angka besar atau angka di pil | Papan naik, dock dan + turun 40 + alfa (`HideDock`). Tombol angka pertama mengganti isian lama: `rememberKitEntry(value = 100.0, currency = isian, decimals = 8, replaces = true)`, dan `entry.set(nilainya)` tiap papan naik |
| Geser isi > 14, ketuk di luar | Papan turun, dock kembali |
| Baris | Jadi terpilih, hitung lagi. Isian tetap |
| Harga di baris TERPILIH | AmountSheet "1 Yen Jepang". Di baris lain harga = memilih baris |
| Ikon tukar | Arah dibalik: hasil lama jadi isian (2 desimal; hasil < 1: 8), hasilnya mata uang lain. Dibulatkan dulu, lalu `entry.set` |
| + | CurrencySheet "Tambah mata uang" (`exclude` U, `allowsFree`). Sudah ada di daftar = jadi terpilih |

## Lembar dan popup
- **AmountSheet kurs**: judul "1 " + nama, simbol U, desimal maks 12, nilai awal = harga dengan 12 angka penting. Ikon `kit_b_trash` di kiri kalkulator. Pill 36 "Pakai otomatis" 10 di bawah angka, 14 di atas papan, hanya kalau kursnya isian sendiri dan mata uangnya dikenal. 0 atau kosong: "Isi angkanya dulu". Kurs otomatis yang disimpan tanpa diubah = tetap otomatis.
- Ikon hapus tidak ada kalau: dipakai akun mana pun, atau tinggal satu di daftar.
- **ConfirmPopup** hapus: ubin simbol, "Hapus Yen Jepang?", keterangan "Kurs yang kamu isi ikut hilang." hanya kalau isian sendiri; "Hapus". Menggantikan lembarnya; Batal = ke halaman. Toast "Yen Jepang dihapus".
- **Tambah**: ada kursnya = masuk daftar paling bawah, terpilih, digulir sampai terlihat. Tidak ada kursnya (kode bebas) = AmountSheet dulu; ditutup tanpa simpan = tidak ditambah.

## Hitungan
- 2.0 menyimpan `rate` = 1 U ke X. Harga tampil `v = 1 / rate`. Menyimpan isian: `rate = 1 / v`, `manualOverride = true`.
- Hasil: X ke U `isian * v`; U ke X `isian / v`. Isian ditolak kalau hasil >= 1e15.
- Tulis hasil: >= 1 atau 0: maks 2 desimal; lebih kecil: 3 angka penting (0,0599), maks 12 desimal. Nol di ekor dibuang.
- Tulis harga: isian sendiri 12 angka penting; otomatis 6 angka penting kalau v >= 1.000, selain itu 4. Contoh 16.700; 107; 1,168; 0,00005988. Tidak pernah notasi E.

## Gerak
Tukar: angka besar dari y 26, isi pil dari y -18, alfa 0 ke 1, ikon dari -180 derajat; 340 ms ease. Gerak mati: langsung.

## Aksesibilitas
Baris: Role.RadioButton. Pil harga: "Kurs Yen Jepang 108,25, ubah". Pil kiri: "Jumlah, 100 Dolar AS". Tukar: "Tukar arah". Hasil dibacakan (Polite) sesudah berhenti mengetik 500 ms.

## Data
Ada: `RatesState.manual/automatic`, `UpdateRate`, `AddRate`, `RemoveOverride` (= Pakai otomatis, tetap jalan offline). `RatesEvent.Search` dibuang.
Dari tahap 1 (08 butir 5, semua SharedPrefs):
- `rates_date` (yyyy-MM-dd): `ExchangeRatesRepository.fetchEurExchangeRates` menulis `response.date` (tanggal dari server, bukan hari ini) tiap kali berhasil.
Di ViewModel layar ini:
- Hasil `sync` (Either) disimpan: `isLoading` = belum terbaca, atau kurs U kosong dan `sync` jalan; `failed` = kurs U kosong dan `sync` Left. "Coba lagi" = `sync` lagi.
- `rates_list` (kode, koma). Kosong = isi awal, ditulis saat layar pertama dibuka: IDR, USD, EUR, SGD, JPY, MYR. Yang TAMPIL = daftar itu, lalu mata uang akun dan `manualOverride` yang belum ada di dalamnya, tanpa U. Jadi akun baru dengan mata uang asing tidak perlu menulis apa pun. Ikut backup.
- `rates_selected` = kode terpilih, tidak ikut backup.
- Hapus dari daftar: keluarkan dari `rates_list`, lalu `RemoveOverride` kalau manual. Baris tabel otomatis JANGAN dihapus.
- Kode bebas lewat `AssetCode.from`. Ganti mata uang utama: setting.md, bukan di sini.
Uji gambar: `KitFixture.Rates`.

## Beres kalau
1. JPY diisi 108,25, tutup aplikasi, buka: tetap 108,25 "Kurs sendiri"; "Pakai otomatis" mengembalikan.
2. Pesawat: aplikasi yang sudah punya kurs tampil normal, yang belum tampil "Kurs butuh internet".
3. Akun USD ada: ikon hapus USD tidak ada.
4. 987.654.321 USD di 360 dp huruf 1,3x: hasil utuh, satu baris.
5. Ketuk tukar dua kali: isian kembali ke angka semula (toleransi pembulatan 2 desimal).
