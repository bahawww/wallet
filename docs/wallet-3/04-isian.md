# Isian
Tanda tangan: kode/kit-kerangka/input/, model di model/. Lembar = KitSheet (02), judulnya = label baris yang membukanya kecuali spec layar menulis lain. `sb` dan mode besar: kepala 03. Dalam lembar gelap: sf, tb = #2b2b2f. Tombol bawah = KitButton 54, jarak 18. Sesudah `onSave` atau `onPick` halaman yang menutup (02).
Berkas 2.0: `L/` = temp/legacy-code/src/main/java/com/ivy/legacy, `M/` = L/legacy/ui/theme/modal.
**Ditutup tanpa Simpan** (semua lembar isian): tidak ada pertanyaan. Yang sudah diketik disimpan sebagai draf di halaman itu dan muncul lagi saat lembar yang sama dibuka; hilang saat pindah halaman. Simpannya: angka = `rememberKitEntry` di halaman; teks dan pilihan = `KitOverlayState.drafts`, kunci judul lembar. Catatan: langsung tersimpan. Kecuali Filter: pilihan yang belum dipakai dibuang.

**Yang mengetik** = `KitEntry` (model): Keypad menekan, BigNumber dan AmountSheet menampilkan. Isinya `rememberKitEntry` di `legacy-code/.../ui/kit`, di atas AmountEntry dan hitungan 2.0. Uji gambar: `FixedEntry("28.000", 28000.0)`.

## Keypad  2.0: M/edit/Keypad.kt | tetap: L/ui/component/edit/AmountEntry.kt (press, reset, MaxDigits 15, usesDecimals), utils/AmountFormatting.kt
Gambar: papan-naik-l, papan-turun-l
3 kolom, jarak 8, tanpa jarak baris. Tombol 25sb w600, tanpa latar; ditekan = on 9% r 18 (inset tegak 1) seketika, hilang .35 s. Hapus = ikon 26.
`1 2 3 / 4 5 6 / 7 8 9 / 000 0 hapus`. Fitur ekstra `standardKeypadLayout` mati: 7 8 9 di atas, di semua papan (`LocalCalculatorOrder`, dipasang KitWindow; layar tidak mengirimnya).
| Tinggi jendela | >= 850 | 700-849 | 600-699 | < 600 |
|---|---|---|---|---|
| Tinggi tombol di halaman | 54 | 48 | 44 | 40 |
| Di lembar | 54 | 54 | 44 | 40 (lebar >= 600: 36; tinggi < 430: 34) |
Lembar Filter bagian Jumlah memakai baris "di halaman" (780 dp = 48).
- Kiri bawah: rupiah dan mata uang tanpa desimal = `000`; lainnya = koma (id) atau titik (en). Tahan `000` = koma (fitur 2.0, tetap).
- Desimal maks: 2; kripto dan kode sendiri 8 (isian angka 12); kurs 4. Tanda desimal kedua diabaikan. Koma di awal = `0,`.
- Maks 15 digit (bulat + desimal); digit berikutnya diabaikan. Nol di depan dibuang; hanya nol = kosong.
- Ketuk hapus = satu; tahan 380 ms = kosong + getar. Tiap tombol: haptik Tick.
- Tampil sambil diketik: titik ribuan langsung, desimal apa adanya (`12,`).
**Di halaman form** (pasangPapan): papan menempel di bawah, sf, r 28 atas, padding 12/20/inset nav + 12, lalu tombol Simpan (jarak 8). Isi memudar 24 di atas papan: `KeypadPanel` yang menggambarnya, juga di balik sudutnya.
| Turun (tinggal Simpan) | Naik |
|---|---|
| Isi digeser > 14, atau ketuk apa pun selain angka, segmen, dan pilihan kategori/akun saat angka masih kosong; fokus ke kotak teks | Ketuk angka besar; Simpan saat jumlah kosong |
Gerak: papan turun 4 tombol + 8, tombolnya memudar .2 s; Simpan DIAM di tempat; .36 s ez. Isi tidak melompat: bantalan bawah mengikuti. Form yang dibuka lagi dalam keadaan tergulir = papan sudah turun. Kursor hanya ada saat papan naik. Jendela terlalu pendek untuk angka besar: angkanya tampil di judul bilah. HP mendatar: tahap 6 (07), jangan dibuat sebelum itu.
**Parameter**: di form `KeypadPanel(entry, state, "Simpan", onSave)` di `KitPage(bottom)`; `button = null` = tanpa Simpan (Kurs): tinggi 12 + 4 tombol + 12 + inset. `Keypad(keyHeight, twoColumn)`: bawaan dari tabel di atas; dialog tablet mengirim tinggi 40 sampai 68 dan `twoColumn = true`: papan di kolom kanan, tidak pernah turun, Simpan di bawahnya (07).
TalkBack: tombol "Hapus angka", "Koma"; tiap ketikan membacakan angkanya.

## Calculator  2.0: M/edit/CalculatorModal.kt | tetap: calculate() (Keval), formatExpression, typed
Gambar: lembar-kalkulator-l/d, lembar-kalkulator-besar-l
Menukar papan DI TEMPAT, bukan lembar baru; tinggi sama. Tombol kalkulator di kanan judul (lembar) atau di bilah (form): 48, ikon 23, menyala = lingkaran 40 sf. Isi melebur .2 s.
`C ( ) ÷ / 1 2 3 × / 4 5 6 − / 7 8 9 + / , 0 hapus =`: 4 kolom jarak 8, tinggi 44 (< 600: 36). Kolom operasi: latar on 7% (gelap 13%) r 16, 27sb w500. Bawah: "Pakai".
- Mulai dari angka yang ada. Angka besar menampilkan hitungannya: `28.000 × (3 + 2`; mengecil sampai muat, terkecil 18, lalu menggulir ke ujung kanan.
- Operator sesudah operator = mengganti. Operator di awal atau sesudah `(`: hanya minus. `(` sesudah angka = kali. `)` hanya kalau ada yang terbuka dan sebelumnya angka/`)`. Angka sesudah `)` = kali. Kurung belum ditutup dianggap tertutup di ujung.
- Kali/bagi dulu. Hasil dibulatkan ke desimal mata uang saat dipakai. Bagi nol, tak hingga, >= 1e15 = tidak sah.
- `=` menghitung di tempat. Pakai: operator di ujung dibuang; sah = papan biasa kembali dengan hasilnya. Tidak sah: "Cek hitungannya"; kosong atau 0: "Isi angkanya dulu"; minus hanya kalau isian boleh minus.
- Tekan ikon kalkulator lagi, atau aksi form lain: papan kembali, hasil sah ikut dipakai, kalau tidak sah angka lama.

## AmountSheet(title, entry, onSave, ok, allowsZero, allowsMinus, shortcuts, action, above, below)  2.0: M/edit/AmountModal.kt (confirmedAmount, isEmptyZero, showPlusMinus tetap)
Gambar: lembar-angka-l/d, -usd-l, -kurang-d, -panjang-l
Judul + kalkulator (dan ± di kirinya kalau boleh minus). BigNumber di tengah, tanpa label: atas 6, bawah 18; `below` terisi = bawah 0, jarak atas dan bawahnya diatur isi `below` (spec layar). `BigUnit.Symbol` di semua lembar. Keypad. "Simpan" memanggil `onSave` saja: angka yang ditolak halaman (uangnya kurang) = halaman tetap menyusun lembar, angkanya tetap.
- Digit pertama mengganti angka lama; hapus menyunting angka lama. Tidak disentuh lalu Simpan = nilai asli utuh dengan desimalnya.
- ± (teks 24 `key` w500 baris 1, lingkaran 40 di 48) membalik tanda, menyala sf saat minus; hilang (tempatnya tetap) selama kalkulator.
- Pilihan cepat (`shortcuts`: biaya 2.500, 6.500, Hapus): Pill 44 di tengah, jarak 8, 14 di bawah angka dan 14 di atas papan (bukan 18), `onClick` langsung menyimpan. Pill 36 ("Pakai otomatis", "Tambah biaya admin") dan baris di bawah angka: `below`. Hapus kurs, "Ambil": `action`, kiri kalkulator (ikon 22 di 48, atau SheetLink).
- Kosong/0 yang tidak boleh: judul jadi "Isi angkanya dulu" + getar, balik saat mengetik. Tombol tidak dimatikan.
- Rupiah disimpan bulat dari kurs; isian dengan mata uang sendiri disimpan dalam mata uang itu.

## TextSheet(title, value, onSave, max = 40, isOptional, isNote, suggest, before)  2.0: M/NameModal.kt, DescriptionModal.kt
Gambar: lembar-teks-l, -kurang-d
Kotak 56, r 18, sf, sisi 18, 17sp (min 16) w500; fokus = garis dalam 1,5 on3. Placeholder on2. Keyboard terbuka 320 ms sesudah lembar masuk (ada deret saran: tidak, dan kotaknya belum fokus). Enter = Simpan. Lembar naik di atas keyboard.
- Wajib tapi kosong: placeholder "Isi nama dulu" w600 on, fokus, getar.
- Catatan: 4 baris (tinggi 32 + 4 x 1,4 huruf), tumbuh sampai 8 lalu menggulir, maks 500, baris baru boleh, disimpan apa adanya.
- `before(ketikan)` = di kiri kotak, menerima teks yang sedang diketik (ikon goal: lembar Ikon menyimpannya bersama ikon; kosong = nama lama).

## QuickNames, NameRow, SearchField
**QuickNames** (cepat): deret Pill 44 jarak 8 (tinggi 52 dengan 4 atas bawah, 10 di atas kotak), menggulir dari tepi ke tepi, di atas kotak (di form: di bawah baris nama). Ketuk = terisi (di lembar: langsung simpan). Nama transaksi: riwayat, skor = jumlah pakai + 100 kategori sama + 10 akun sama + 1000 berawalan ketikan, maks 10, disaring sambil mengetik, tinggi deret tetap. Daftar tetap akun, kategori, langganan: string-array `k3_input_quick_*` (akun dan kategori: yang sudah dipakai disembunyikan).

**NameRow** (baris nama di form): tinggi 64, KitTile, jarak 14, kotak 44 tanpa latar, isi 17sp (min 16) w600, placeholder w500 on2; kurang = placeholder w600 on. Seluruh baris = fokus. Ubinnya mengikuti ketikan menurut spec layar.
**SearchField** (cari di lembar, Cari, Atur kategori): tinggi 46, r 23, sf, 16sp w500 (min 16), ikon 20 on2 di kiri (teks mulai 46; tanpa ikon 18), x 46 di kanan sejak huruf pertama (`hasClear = false`: tanpa x; lembar Ikon dan Mata uang).

## ListSheet(title, options, selected), PickSheet
Gambar: lembar-daftar-l
KitRow 62, ubin kalau `OptionUi.tile` ada. Terpilih: centang 24 di tempat 24 yang selalu disediakan. Ketuk = `onPick`. Tanpa tombol. Role.RadioButton. PickSheet = pilihan yang menjalankan sesuatu: ubin, tanpa centang.

## CategorySheet(categories, choice, allowsNone, first)  2.0: M/edit/ChooseCategoryModal.kt | tetap: urutan orderNum, `SortOrder`
Gambar: lembar-kategori-l/d, -besar-l
Kisi 4 kolom, jarak 18/2, atas 6; lebar min kolom = maks(25% isi - 2, 70k - 13): 1,3x masih 4, 1,6x jadi 3, 2x jadi 2. Sel: ubin 58 r 17 tb ikon 26, nama 13sp w600 maks 2 baris, jarak 8. Terpilih: ubin pri/onpri (.18 s). Tekan: ubin .94.
Urut: kategori tipe itu (`categories.type`, 08-data.md) dalam urutan pengguna, "Tanpa kategori" (kalau boleh), "Kategori baru" (PlainTile plus).
- `KitChoice.One`: ketuk = pilih dan tutup. `Many`: ketuk = nyala/mati, tombol "Pakai". `first` = sel pertama khusus ("Semua" di Budget).
- **Tahan 380 ms = Edit kategori itu**, pulang ke lembar ini dengan pilihan yang sama. Kategori baru: ke halamannya, pulang langsung terpilih; batal = lembar tertutup, isian tetap.
- Tidak ada kategori: hanya dua sel terakhir.

## AccountSheet(accounts, choice, exclude)  2.0: M/edit/AccountModal.kt (pemilihnya)
Gambar: lembar-akun-l, -banyak-d
KitRow, KitTile warna akun + nama; kode mata uang di kanan kalau bukan mata uang utama; centang. Terakhir "Akun baru" (PlainTile). Urut: `AccountOrder.sorted(accounts, balances = null, newApp = false)`, kecuali layarnya sudah punya saldo. Lainnya sama dengan CategorySheet. Transaksi baru memakai kartu, bukan baris: AccountCardSheet di layar/transaksi-baru.md.

## TagSheet(selected)  2.0: L/ui/component/tags/* | tetap: TagRepository, TagAssociation
Gambar: lembar-tag-l/d, -edit-l
Chip 44 r 22 sisi 18, 15sp w600, jarak 8, membungkus; sf, terpilih pri. Bawahnya kotak "Cari atau bikin tag" (maks 20) + tombol plus 48 di dalam kanan, mati kalau kosong atau sudah ada. "Simpan".
- Mengetik = menyaring chip (tidak peka huruf besar). Plus, Enter, atau Simpan = tag baru, terpilih. Nama sama = pilih yang ada. Tidak ada # saat ditampilkan.
- "Edit" di kanan judul (hanya kalau ada tag), jadi "Selesai": chip bergaris 1,5 on4 tanpa isi; ketuk = Edit tag. Tahan chip = sama, kapan saja.
- Edit tag = TextSheet + "Hapus" di kanan judul. Ganti ke nama yang ada = digabung. Hapus: popup "Hapus tag Kerja?", "Lepas dari 3 transaksi." (0 = tanpa kalimat). Selesai/batal = balik ke TagSheet. Berlaku juga di langganan.

## IconSheet(selected)  2.0: M/ChooseIconModal.kt | ikon, label, kata cari: aset/ikon-kategori.tsv, ikon-kelompok.tsv (17 kelompok, 357 ikon)
Gambar: baru/lembar-ikon-cari-tetap-l/d, -hasil-l, -kosong-l (**BARU**: kotak cari tetap di atas)
Tinggi tetap: layar - 60. Kotak cari 46 r 23 (ikon 20, teks mulai 46). Deret kelompok menempel: ikon 22 dalam 47x44, on2 alfa .7, aktif on; menggulir dari tepi ke tepi. Isi: judul kelompok 15sp w600 on2, atas 14 bawah 6; kisi 6 kolom, sel tinggi 58, kotak 50 r 15 sf ikon 24; terpilih pri/onpri.
- Dibuka langsung di kelompok ikon terpilih. Ketuk kelompok = gulir halus; menggulir memindah tanda kelompok dan membawanya ke tengah deret. Di ujung bawah = kelompok terakhir.
- Mencari: kata diawali ketikan, atau label memuatnya; deret kelompok hilang, kelompok kosong hilang, gulir kembali ke 0. Kosong: "Nggak ketemu".
- Ketuk = pilih dan tutup. LazyColumn, satu item = satu baris 6 sel. `IconGroupStrip` dan `iconGroups(...)` dipakai juga langsung di halaman Kategori baru. Nama lama 2.0 dipetakan lewat aset/ikon-lama-ke-baru.tsv.
- Saran ikon dari nama kategori: `kitIconFor(nama, label)` (KitIcons.kt, jadi).

## DateSheet(date, min, max)  2.0: ui/time/impl/AndroidDateTimePicker.kt (tidak diubah: layar 3.0 menyusun DateSheet sendiri, `DateTimePicker` hilang di tahap 7)
Gambar: lembar-tanggal-l/d, -bulan-l
Kepala: panah 48, tengah 44 "Desember 2026" 17sb (tahun w500 on2), panah. Hari 12sp on2, minggu mulai Senin (en: ikut locale). Kisi 7 kolom, tinggi SELALU 288: 5 minggu = 57,6, 6 minggu = 48; angka 16sb w500 dalam lingkaran 40.
Terpilih pri/onpri w600; hari ini titik 4 di bawah angka; di luar min/max on3, mati; panah mati kalau bulan itu seluruhnya di luar batas. Lebar isi <= 384: kisi melebar 8 ke tiap sisi.
- Ketuk hari = memilih saja; "Simpan" memakai. Ganti bulan tidak mengubah pilihan.
- Ketuk bulan = kisi 12 bulan (3 kolom, tinggi total sama, r 20, terpilih pri), panah mengganti tahun; ketuk bulan = balik ke kisi hari. Melebur .2 s.
- Batas: transaksi maks hari ini; lainnya disebut spec layarnya. Layar rendah: kisi menggulir ke minggu terpilih.
- TalkBack: "Selasa, 22 Desember 2026, terpilih".

## TimeSheet(time, max)
Gambar: lembar-jam-l/d, -ketik-l, baru/lembar-jam-12-l/d (**BARU**)
Dua roda 84 dengan "." di tengah (16; en ":"), tinggi 220 = 5 x 44, 26sb w600; tengah on di pita 44 r 14 sf selebar isi, lain on2, memudar ke tepi (penuh di 40-60%). Lengket per baris (`snapFlingBehavior`), getar SegmentTick, tidak berputar ulang. Ketuk angka lain = ke sana.
- HP disetel 12 jam (`kitIs24Hours()` false): jam 12, 01-11 dan roda ketiga AM/PM 84. Bawaan: 00-23.
- Ketuk angka yang di tengah = **diketik**: tempat dan tinggi sama, dua kotak 84x44 r 14 (aktif sf) + Keypad tombol 44 tanpa 000. Jam > 2 atau dua digit = pindah ke menit. Digit yang membuat > 23 / > 59 diabaikan. Hapus di menit kosong = balik ke jam. Ketuk kotak aktif = roda lagi.
- Lewat `max`: judul "Paling telat 17.20", tidak menutup.

## DateTimeSheet(dateTime)
Gambar: lembar-tanggal-jam-l/d
DateSheet maks hari ini + DetailRow "Jam 12.17" di bawah kisi. Ketuk = TimeSheet MENGGANTI lembar tanpa scrim berkedip; Simpan atau tutup = balik ke tanggal, pilihan tanggal tetap. Satu Simpan untuk keduanya. Hari ini dengan jam lewat sekarang = jam sekarang.

## CurrencySheet(currencies, selected, exclude, allowsFree)  2.0: L/legacy/ui/theme/components/CurrencyPicker.kt, CurrencyModal.kt | tetap: IvyCurrency.getAvailable
Gambar: lembar-mata-uang-l, -cari-d
Tinggi layar - 60. Kotak cari 46 tetap. Baris 50: nama 16sp w500, centang 22, kode 15sp on2. Judul kelompok 14sp w600 on2 menempel di atas. Daftar sampai tepi bawah jendela (menembus padding KitSheet), memudar inset nav + 38.
- Kelompok: Populer (yang terpilih paling atas, lalu IDR USD SGD MYR EUR JPY SAR AUD CNY GBP), per huruf kode, Kripto, Kode sendiri.
- Cari: kode berawalan atau nama memuat, juga `words`: USD dolar amerika serikat; CNY tiongkok cina renminbi; GBP poundsterling; SAR arab; KRW korea selatan; AED dubai; EUR eropa jerman belanda prancis. Saat mencari: satu daftar tanpa judul, Kripto tetap terpisah. Kosong: "Nggak ketemu".
- `allowsFree` (Kurs, akun): 2-10 huruf/angka yang tidak dikenal = baris "Pakai kode XYZ".
- Ketuk = pilih dan tutup. Nama: `kitCurrencyName(kode)` = `Currency.getDisplayName(locale)`, kecuali 10 populer `k3_input_currency_*`; tidak dikenal = kodenya.

## MissingField (`rememberMissingField`)  (kurang)
Gambar: kurang-jumlah-l, kurang-nama-l, lembar-teks-kurang-d
Simpan selalu bisa diketuk. Yang kurang ditunjuk DI TEMPATNYA, tanpa baris baru, tanpa merah, tanpa toast: teks yang ada diganti, on w600, + getar + dibacakan. Balik begitu diisi. Satu per satu, dari atas.
| Kurang | Yang berubah |
|---|---|
| Jumlah | label angka: "Isi jumlah dulu"; gulir ke atas, papan naik |
| Kotak nama | placeholder: "Isi nama dulu"; papan turun, fokus, gulir ke tengah |
| Baris (akun, tanggal) | nilai di kanan |
| Lembar | judul lembar |

## Beres kalau
1. 15 digit, koma, tahan hapus, dan `28000 × (3 + 2` = 140.000 lolos uji unit; `AmountEntry` lama tetap lolos.
2. Tidak ada lembar yang berubah tinggi saat mencari, ganti bulan, atau pindah roda ke ketik.
3. Papan turun dan naik: Simpan tidak bergerak satu piksel pun.
4. 360x780 huruf 1,3x: DateTimeSheet tampil utuh tanpa terpotong.
5. Tidak pernah ada dua lembar bertumpuk; menutup dengan cara apa pun menyimpan draf.
