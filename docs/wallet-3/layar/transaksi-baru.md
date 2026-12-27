# Transaksi baru (S.tambah)
Gambar: transaksi-baru-l, -d, -k (360 dp 1,3x), -kosong-l, -masuk-l, -transfer-l/d/k, -turun-l/k (papan turun), -minus-l/k, -kurs-l, -dolar-d, -kurang-d, -kalkulator-l, -tanpa-akun-l, -satu-akun-d (transfer), -akun-l, -ke-d, -nama-l/d, -biaya-l, -rate-l, -catatan-d, -template-l, -buang-l, -besar-l (2x), -pendek-l (360x640), -mendatar-l (892x412).
Snapshot: tanpa kursor angka, di gambar juga. -mendatar-l: tahap 6 (07), hanya dilihat dengan mata.
2.0: GANTI `feature/edit-transaction`: EntryInput.kt, cabang `initialTransactionId == null` di EditTransactionScreen.kt. EntrySheets.kt, `OnChangeDate`, dan `ui/component/edit` masih dipakai EntryDetail (3b) dan modul lain: tulis lembarmu di berkas baru, hapus 2.0 hanya yang tidak dipakai siapa pun lagi | PAKAI TERUS EditTransactionViewModel, ViewState, ViewEvent, AmountEntry | `EditTransactionScreen(null, ...)`, form; parameter di 02-peta.md

## Susunan
KitPage; fade bawahnya diganti fade di atas papan (04). KitBar "Transaksi baru"; kanan: kalkulator (`kit_b_calc`, 23), template (`kit_b_template`).
| Urut | Isi | Ukuran (huruf k; `cd` = 28 + 20k) |
|---|---|---|
| 1 | Segmented Pengeluaran, Pemasukan, Transfer | y = isi mulai, 48 |
| 2 | BigNumber (mode diketik), label "Jumlah" | padding 26/26; jendela < 850: 14/12. Simbol mata uang akun asal (Rp, $; tanpa simbol = kode) |
| 3 | Slot, tinggi SAMA di tiga tipe | 60 + 17k + 54 + 20k (151; 1,3x = 162). Anak pertama di atas, terakhir di bawah |
| 4 | Baris rincian | 16 di bawah slot (< 850: 6). Baris min 38 + 16k. Label 16sp w500 on2 selebar isinya, nilai 16sp w500 rata kanan 1 baris elipsis, kosong = "Tambah" on2, tanpa panah |
| 5 | Keypad menempel, "Simpan" | 04 Keypad |

**Slot, pengeluaran dan pemasukan** = deret kategori lalu kartu akun.
- Deret: menggulir dari tepi ke tepi (isi mulai x 18), sel max(63, 17,6% W); sedikit = di tengah. Ubin 52 r 15, ikon 55%, nama 13sp (maks 4% W) 1 baris elipsis, jarak 8. Tidak terpilih: ubin skala .92, tb/on, nama w500 on2. Terpilih: skala 1, pri/onpri, nama w600 on.
- Isi: kategori tipe itu dalam urutan pengguna (`SortedCategoriesAct(tipe)`, bukan `sortCategories()` ViewModel ini), ujung "Tambah": garis dalam 1,5 sel tanpa isi, plus 22 on2. Kategori terpilih yang beda tipe (dari Copy atau template) tampil paling depan.
- Terpilih selalu terlihat: kalau kurang dari 20 dari tepi, gulir ke tengah (saat dibuka langsung, saat diketuk halus).

**Kartu akun (EntryAccountCard)**: tinggi `cd` (48), r 15, warna dan logo/nama seperti AccountCard (05a), tinta sama. Isi satu baris: kiri 18, kanan 14, jarak 8 (< 850: 15/11/6). Logo sebesar tabel 05a, atau ikon 1,36 huruf + nama w600 (elipsis), saldo 16sp w600 maks 4,8% W utuh, panah bawah 18.
Latar tambahan: gradien putih 12% di atas ke 0 di 40% tinggi. Bayangan `css()`: dalam 0 1 0 putih 35%, garis dalam .5 hitam 12%, luar 0 1 2 #141418 12%, 0 8 16 -6 #141418 24%. Ditekan .98.
**Slot, transfer** = kartu "Dari", tombol tukar 44 bulat (`kit_swap` 22) di tengah, kartu "Ke". "Dari"/"Ke" w500 alfa .82, 11 sebelum logo.
Belum ada akunnya: kartu garis putus 1,5 on4, tanpa isi, plus 20 + "Akun baru" 16sp w600 on.

**Baris**
| Tipe | Urutan |
|---|---|
| Pengeluaran | Nama, Tanggal, Catatan, Tag, Biaya admin, Ulangi |
| Pemasukan | Nama, Tanggal, Catatan, Tag, Ulangi |
| Transfer | Kurs (hanya beda mata uang), Tanggal, Biaya admin, Nama, Catatan, Tag, Kategori |
Nilai: Tanggal "Hari ini, 17.20"; Catatan: baris baru jadi spasi; Tag dipisah koma; Kurs "1 USD = 16.700", dua-duanya asing "1 USD = EUR 0,92"; Biaya 2.500 (asing "USD 0,50"); Ulangi selalu "Nggak" on2.

**Isian awal**: tipe dan akun/kategori dari layar pemanggil. Akun: `accountId`, lalu LAST_SELECTED_ACCOUNT_ID, lalu yang pertama. Kategori: `categoryId`, lalu yang pertama di deret (ganti: 2.0 kosong). Transfer: kosong ("Tambah"). Ke: akun pertama selain Dari, tidak pernah kosong selama ada dua akun. Tanggal: sekarang, jamnya dihitung lagi saat Simpan kalau belum disentuh.

## Keadaan
| Keadaan | Yang berubah |
|---|---|
| Dibuka | Papan sudah naik di bingkai pertama, angka 0 on4, langsung bisa diketik. Keyboard HP tidak muncul |
| Memuat (akun, kategori) | Tipe dan angka tetap bisa dipakai. > 250 ms: slot = 5 balok 52 r 15 di letak ubin, tanpa nama, dan satu balok di letak kartu, warna Skeleton. Transfer: dua balok kartu, tombol tukar on3 mati. Nilai baris kosong. Simpan mati |
| Jumlah kosong + Simpan | MissingField "Isi jumlah dulu" di label |
| Saldo jadi minus | Label = "Sisa GoPay −8.615.500", on w600 15sp maks 4,8% W, tinggi baris tetap 19,5k; angka yang mengecil tidak mengubah tinggi kotaknya, jadi slot diam. Tetap boleh disimpan. Dibacakan 900 ms sesudah ketikan berhenti. Mengalahkan "Jadi ..." |
| Transfer beda mata uang | Label "Jadi USD 100,00" selama angka > 0; baris Kurs paling atas |
| Kurs belum ada | Baris Kurs "Tambah"; label "Jumlah". Simpan = nilai baris itu "Isi kurs dulu", papan turun. Jangan pakai kurs 1 |
| Akun asing | Simbolnya; kunci kiri bawah jadi koma kalau mata uangnya berdesimal; kartu "USD 60,00". Ganti akun: angka yang diketik tetap |
| Saldo belum diisi (`accounts_without_balance`) | Kartu "0"; label Sisa tidak pernah muncul |
| Tanpa akun | Kartu "Akun baru"; Simpan membuka akunedit, pulang dengan akun itu terpilih. Satu akun + Transfer: kartu Ke yang putus-putus, tombol tukar mati (on3), Simpan sama |
| Hide saldo | Saldo di kartu dan label Sisa/Jadi ditutup. Angka diketik terbuka; angka bawaan (Copy, template) tertutup sampai tombol pertama |
| Galat simpan | Toast galat "Belum kesimpan" + "Coba lagi"; layar dan isian tetap |
| Offline | Tidak ada bedanya |
| 360 dp 1,3x | Segmen maks 4,2% W, slot 162, tombol 48. Papan naik: satu baris terlihat |
| 360x640 | Kartu akun di balik papan: gulir menurunkannya |
| lebar/k < 276 (2x) | Kartu 18 + 40 min(k,2): nama lalu saldo, panah di kanan; deret 85, sel max(80, 24% W), jarak 12; nilai baris turun ke bawah label |
| Tinggi < 600 | Angka di atas segmen (padding 0/10), slot 14 di bawah segmen. HP mendatar dan tablet: tahap 6 (07) |

## Sentuhan
| Apa | Akibat |
|---|---|
| Tipe | Isi slot, baris melebur; angka, akun, nama, tanggal, catatan, tag tetap. Kategori diingat per tipe. Papan tidak turun |
| Angka besar | Papan naik |
| Kategori | Pilih; ketuk lagi = tanpa kategori. Tahan 380 ms = getar, Edit kategori (katbaru), pulang ke sini dengan isian sama |
| "Tambah" di deret | Kategori baru dengan tipe ini, pulang langsung terpilih; tipenya diganti di sana = tipe form ikut |
| Kartu akun | AccountCardSheet. Kartu putus: Akun baru |
| Tukar | Dari dan Ke bertukar. Papan tidak turun |
| Baris | Lembarnya, tabel di bawah. Papan turun dulu dan tetap turun sesudah lembar ditutup |
| Ulangi | subbaru terisi (tipe, jumlah, nama, akun, kategori, tanggal, catatan, tag), Push. Kembali = isian di sini utuh. Disimpan di sana = Transaksi baru dibuang dari tumpukan, tidak ada transaksi tercatat |
| Kalkulator | Calculator di tempat (04) |
| Template | TemplateSheet |
| Simpan | Cek: jumlah, akun, tujuan, kurs. Lalu simpan sekali (`isClosing`), tutup turun ke asal, toast "Udah disimpan". Tanpa tumpukan (widget, pintasan): ke Beranda |
| Kembali | Ada ubahan dari isian awal (angka juga): DraftGuard "Buang transaksi ini?". Tidak ada: langsung |
Papan naik/turun: 04 Keypad. Baris rincian tertutup papan boleh digulir; bantalan bawah = tinggi papan + 28.

## Lembar milik layar ini
- **AccountCardSheet** ("Akun", "Dari", "Ke"): kartu yang sama setinggi 36 + 20k (56), sisi 18/18, tanpa panah, jarak 14, atas 6, bawah 18. Urutan `AccountOrder` (08), terbesar paling atas. Terpilih = garis 2 on, renggang 3, r 20. Ujung: kartu putus "Akun baru". Ketuk = pakai dan tutup. Pilih akun yang ada di sisi lain = dua akun bertukar. Hanya "Ke": KitRow PlainTile `kit_user` "Orang lain" 10 di bawah kartu terakhir: jadi Pengeluaran, tanpa kategori, sisanya tetap.
- **Nama**: TextSheet boleh kosong + QuickNames di atas kotak; tanpa kotak saran kalau fitur `showTitleSuggestions` mati atau riwayat kosong. Ketuk nama = simpan dan tutup.
- **Tanggal**: DateTimeSheet. **Catatan**: TextSheet 4 baris, tersimpan juga saat ditutup. **Tag**: TagSheet. **Kategori** (transfer): CategorySheet pengeluaran dengan "Tanpa kategori".
- **Biaya admin**: AmountSheet boleh 0, mata uang akun asal. `shortcuts`: 2.500 dan 6.500 (hanya IDR), "Hapus" kalau sudah terisi. Kosong + Simpan = biaya hilang.
- **Kurs**: AmountSheet judul "Kurs 1 USD", simbol mata uang lawan, 4 desimal, kunci koma. Kurs yang diketik sendiri: `shortcuts` "Pakai kurs hari ini".
- **TemplateSheet** ("Template"): KitRow: KitTile, nama, keterangan "28.000, GoPay" (`subtitle` AnnotatedString: angka w500 on, sisanya on2; transfer "500.000, BCA ke GoPay"; beda mata uang "1.670.000 jadi USD 100,00, ..."; tanpa jumlah: akun saja; akun hilang: "Akun dihapus"). Ketuk = SEMUA isian diganti, juga nama, catatan, tag, biaya dikosongkan bila template tidak punya; tanggal dan jam tetap; akun yang sudah dihapus diganti akun awal. Kosong: "Belum ada template" on2. Bawah: KitButton alt "Simpan jadi template": lembar tutup, form tetap, toast "Udah jadi template" (ada biaya: "Udah jadi template, tanpa biaya admin"; sama persis: "Template ini udah ada"; gagal: toast galat "Belum kesimpan" + "Coba lagi"), kunci `k3_template_*`. Jumlah atau kurs kosong: lembar tutup, "Isi jumlah dulu" / "Isi kurs dulu".

## Hitungan
- Sisa = saldo asal - jumlah - biaya, di mata uang akun asal. Tampil kalau tipe bukan Pemasukan, saldo sekarang >= 0, hasil < 0.
- Kurs `1 X = r Y`: X = mata uang asal kalau asing, selain itu tujuan. Asal asing: diterima = jumlah x r; asal utama: jumlah / r. Dibulatkan ke desimal mata uang tujuan. Tulis r maks 2 desimal, < 10 maks 4. Di 2.0 `exchangeRate` = tujuan per asal, jadi r = 1/exchangeRate kalau asal mata uang utama.
- Kurs ketikan hilang kalau pasangan mata uangnya berganti; tetap kalau pasangannya sama; tukar = hilang.
- Biaya admin pada Pemasukan: disimpan di isian, tidak dipakai.
- Nama kosong disimpan null, jangan diisi nama kategori.

## Gerak
| Apa | Gerak |
|---|---|
| Digit baru, barisan angka | 03 BigNumber |
| Ganti tipe: tiap anak slot | alfa 0 ke 1, 240 ms Out |
| Tukar | dua kartu bertukar letak 360 ease |
| Terpilih | skala .92 ke 1, 280 ease; warna 200 Fade |
| Kosong ke terisi | warna angka 150 Fade |

## Aksesibilitas
Urutan: Kembali, judul, Kalkulator, Template, tipe, angka, kategori, akun (Dari, Tukar akun, Ke), papan, Simpan, baris rincian. Papan turun: baris sebelum Simpan. Fokus awal: judul.
Angka = satu simpul tombol "Jumlah, Rp 28.000"; liveRegion Polite. Kategori: RadioButton, onLongClick "Edit kategori". Kartu: "Dari BCA, 8.465.500". Keyboard fisik: angka, koma, Backspace, Enter = Simpan.

## Data
Sudah ada: semua event di EditTransactionViewEvent; `account/toAccount/category/fee/customExchangeRateState/titleSuggestions/templates/tags`. Tanpa kolom baru.
BELUM ADA (ViewModel):
1. State `balances: Map<UUID, Double>` dalam mata uang akun: sekali `transactionRepo.findAllWithOpening()` (08) di IO, saring `settled` dan tanggal <= hari ini, lalu per akun jumlah `effectOn(setOf(id)) { it.amount.value.toBigDecimal() }` (`MoneyRules.kt`). JANGAN `AccountStatsUseCase` atau `AccountBalanceUseCase`: tagihan yang belum dibayar ikut terhitung. Kartu tampil dulu, saldo menyusul tanpa menggeser.
2. Tujuan awal transfer; tidak ada akun = jangan `closeScreen()`.
3. `convertAmountOrNull` menggantikan `convertAmount` (yang diam-diam memakai 1); bulatkan `convertedAmount`.
4. `hasUnsavedInput` = beda dari salinan isian awal, semua isian. Isian di ViewModel ini: bertahan saat putar HP dan pindah halaman; + selalu membuka form kosong.
5. `fillFrom`: kosongkan tag dan biaya. `onTagSaved`: simpan nama apa adanya, jangan dikecilkan. TagSheet dan lembar lain mengirim hasilnya sekali, saat Simpan. `save`: sesudah tertulis, sebelum menutup, `dataObserver.post(DataWriteEvent.TransactionsChange)`; gagal: beri tahu UI (sekarang ditelan).
6. Setter tanggal+jam sekaligus, di samping `OnChangeDate`.
7. Parameter awal (02-peta.md): `copyOf` (semua isian transaksi itu kecuali tanggal, utang, jadwal: aturan `duplicate()` 2.0, tapi dibaca dari id supaya jalan juga dari HoldMenu), `templateId`, `toAccountId`, `amount`. EditPlannedScreen: `startDate`, `tagIds`, `fromEntry`.
8. Skor nama (04 QuickNames) ditulis di modul ini, menggantikan `SmartTitleSuggestionsLogic`: hanya riwayat tipe yang sama, tanpa biaya admin.

## Beres kalau
1. Buka, ketik 28000, ketuk Belanja, Simpan: 4 langkah tanpa lembar; ketikan pertama masuk walau data belum selesai dimuat.
2. Ganti tiga tipe: angka, kartu bawah, baris pertama, papan tidak bergeser (selisih 0 dp).
3. 360x780 1,3x: angka 45,4, saldo dan "Sisa Dana darurat −1.248.450.000" utuh; turun-k sama.
4. BCA 1.670.000 ke Wise kurs 16.700 = USD 100,00; kurs 16.000 = 104,38; balik ke kurs hari ini = 100,00. Tanpa kurs tidak tersimpan.
5. Biaya 6.500 + Simpan: dua transaksi, saldo turun jumlah + biaya. Ketuk Simpan dua kali: satu catatan.
6. Ke kategori baru/akun baru/Ulangi lalu balik, atau putar HP: isian tetap. Tutup lalu + lagi: kosong.
