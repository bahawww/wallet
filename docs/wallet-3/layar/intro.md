# Intro (S.buka) dan Sebelum mulai (S.setuju)
Gambar: intro-l/d/k, intro-akun-l/d/k, intro-akun-awal-l, intro-kategori-l/d/k, intro-kategori-baru-l
Gambar setuju: baru/setuju-l/d/k, baru/setuju-lihat-l
2.0: seluruh UI feature/onboarding (steps, components) dan DisclaimerScreen.kt DIGANTI | OnboardingViewModel, DisclaimerViewModel, LegalRepository, PreloadDataLogic dipakai, OnboardingRouter dihapus | `OnboardingScreen(start)`: First, Accounts, ViewOnly; `DisclaimerScreen(next)`: Existing, Start, Import, Restore, ViewOnly

## Alur
| Dari | Ke |
|---|---|
| Baru dipasang, atau semua data dihapus | layar 1 (dompet kosong), tanpa Sebelum mulai di atasnya |
| Mulai | Sebelum mulai (Start), Setuju, Beranda kosong. Tanpa pertanyaan mata uang, akun, kategori |
| Import data / Balikin backup | Sebelum mulai (Import / Restore), Setuju, `ImportScreen(launchedFromOnboarding = true)` / `ImportScreen(true, restoreBackup = true)` menggantikan Sebelum mulai |
| Sudah pernah setuju | Sebelum mulai dilewati |
| Baris "Pilih akun dan kategori" di Beranda | start = Accounts: langkah Akun, lalu Kategori, Selesai, Beranda |
| Setting, "Lihat intro" | start = ViewOnly, layar 1 hanya dilihat: tombol "Lanjut", Kembali ada, dua pintasan hilang; lalu Sebelum mulai dengan tombol "Tutup"; pulang ke Setting di gulir yang sama. Tidak menulis apa pun |
| Pengguna lama yang belum setuju | Sebelum mulai (Existing) di atas Beranda; Kembali = keluar aplikasi (2.0) |
RootViewModel.openFirstScreen: Existing hanya kalau `ONBOARDING_COMPLETED` true dan belum setuju. Import berhasil: langsung Beranda. Gagal: tetap di layar Import, Kembali ke layar 1.

## Susunan S.buka
Satu layar, satu dompet; langkah hanya mengganti isi. Sisi 20, atas bar status + 56, bawah inset nav + 16, lebar maks 520. Tidak menggulir; hanya daftar yang menggulir.
| Bagian | Layar 1 | Akun | Kategori |
|---|---|---|---|
| Bar | kosong | Kembali, garis kemajuan 72x3 r 2 (sel, isi on) setengah | penuh |
| Judul, kotak 44+20kb, jarak 12 | "Wallet" 46kb w600 ls -.055em, 10 lebih naik; di atasnya `kit_app_icon` 72 r 28% | "Akun", gaya title | "Kategori" |
| Dompet | `WalletObject(slots = 4)`, tanpa kartu, saku kosong | kartu terpilih + pensil, saku kiri "Saldo" + total | sama, tanpa pensil, kartu tidak bisa diketuk |
| Isi, 26 di bawah dompet | - | kisi akun | kisi kategori |
| Bawah | Import data, Balikin backup (dua kolom, tinggi 48, 16sp w600 on2), 10 di atas tombol | - | - |
| KitButton | Mulai | Lanjut | Selesai |
Bagian Bawah dan KitButton satu Column dengan `Modifier.toastAbove()` (kit/frame): toast 12 di atasnya.
Layar 1: ikon 14 di atas kotak nama, garis luar .5 edge + bayangan `css(10, 22, -8, 141418, .18)`. Judul dan dompet digeser turun 40 + sisa ruang (jarak dompet ke pintasan minimal 22), paling banyak 96 (412x892: dompet 272 sampai 582). Huruf >= 1,5: pintasan 15kb, lebar menurut isinya, jarak rata.
Kartu, belakang ke depan: Tunai, GoPay, Dana darurat, BCA, akun lain menurut dibuatnya (terbaru paling depan). `cards` = semua itu, `shown` = yang terpilih: rapat ke saku, gerak dan jarak untuk 5 atau 6 kartu diurus WalletObject. Lebih dari 6 terpilih: lima terdepan + kartu "Lainnya" (05a) paling belakang. `editIcon` = `kit_b_edit`. Belum diisi = "0". Total = akun terpilih yang dihitung dalam total, mata uang utama.
Lebar <= 380 = kolom kedua:
| | Biasa | <= 380 |
|---|---|---|
| Tombol akun: 2 kolom jarak 8, tinggi 56, r 18, mati sf, terpilih pri/onpri | 16sp w600, sisi 18/16, kotak warna 24x16 r 4 | 16kb, sisi 14/12, 18x12 r 3 |
| Kisi kategori, jarak kolom 6 | 4 kolom, baris 14 | 3 kolom, baris 2 |
| Ubin, ikon 55%; terpilih pri/onpri, mati tb dan on2 | 54 r 16, ke nama 7 | 48 r 14, ke nama 4 |
| Pudar bawah (isi + 30 di ujung) | 44 | 22 |
Nama ubin 13,5sp w600 1 baris, terpilih on, mati on2. Urut tombol akun: Tunai, BCA, GoPay, Dana darurat, akun lain, "Akun lain" (`kit_plus` 20 on2). Ubin terakhir: `kit_plus` "Lainnya".

### Saran kategori (kunci teks k3_intro_cat_*, ikon kit_cat_*), 6 pertama terpilih
food makan, shopping belanja, bills tagihan, transport transport, fun hiburan, salary gaji | groceries shopping_cart, gifts gift, health first_aid_kit, investments trend_up, loans hand_coins, car car, work briefcase, home house, restaurant bowl_steam, family users_three, social cheers, order_food hamburger, travel suitcase_rolling, gym barbell, courses chalkboard_teacher, clothes t_shirt, beauty hand_soap, education graduation_cap, pets paw_print, sports soccer_ball. `type`: salary INCOME, semua lainnya dan kategori buatan sendiri EXPENSE.

## Sebelum mulai (S.setuju)
KitBar "Sebelum mulai", Kembali ke layar 1. Kertas `lift` r 22, atas 8, padding 4/20, empat butir: padding tegak 16, garis 1 ln, 14,5sp w500 baris 1,45 on2, frasa kunci w600 on. KitButton "Setuju" menempel di bawah di atas pudar 28; isi menggulir di baliknya.
**Teks butir = `DisclaimerViewModel.LegalCheckboxes` (text, keyPhrase), Inggris, sama persis, di SEMUA bahasa.** Teks hukum: jangan diterjemahkan, dipindah ke strings.xml, atau diringkas; di empat baris `text = ` tulis `// kit-ok: teks hukum` di ujungnya. `lang = en` di semantik (`LocaleList("en")`). Tanpa kotak centang: satu ketukan Setuju menyetujui semuanya (`setDisclaimerAccepted(true)`).

## Keadaan
| Keadaan | Aturan |
|---|---|
| Tinggi jendela < 600 | layar 1: isi mulai bar status + 8, ikon hilang, "Wallet" 34kb dalam kotak 48kb, geser hanya sisa ruang, dompet diskala sampai muat (min .3) |
| Langkah Akun dan Kategori: di antara dompet setinggi penuh dan tombol tersisa < 218 | tanpa dompet, judul pindah ke bar menggantikan garis, daftar mulai di garis isi |
| Huruf >= 1,5 | nama akun 2 baris, tinggi tombol minimum 56 |
| Akun yang sudah dipakai (transaksi selain saldo awal, jadwal, goal, template, utang) | tidak bisa dilepas: ketuk = lembar saldo |
| Kategori yang sudah dipakai (transaksi, jadwal, budget, template) | ketuk = toast "Udah dipakai di transaksi" |
| Tidak ada yang dipilih | Selesai mempertahankan pilihan yang sekarang berlaku |
| Gagal menulis (Setuju, Selesai) | tetap di layar, toast galat "Belum kesimpan" + Coba lagi |
| Memuat, offline | tidak ada; kurs disegarkan belakangan |

## Sentuhan
| Apa | Akibat |
|---|---|
| Tombol akun / ubin | pilih atau lepas; kartu turun atau naik |
| Kartu, atau tahan tombol akun bawaan (yang belum terpilih jadi terpilih) | AmountSheet "Saldo BCA", boleh 0 dan minus |
| Akun lain, tahan akun buatan sendiri | `EditAccountScreen(null / id)`: langsung tersimpan di sana; pulang ke langkah ini, `nav.takeResult()` = akun terpilih |
| Lainnya, tahan ubin | KitSheet "Kategori baru" / "Edit kategori": QuickNames `k3_input_quick_category_expense` (baru saja; ketuk = mengisi, belum simpan), ubin ikon 56 r 18 (ketuk = IconSheet lalu balik ke sini), jarak 10, kotak "Nama" maks 20 huruf (56, r 18, sf, sisi 18, 17sp w500, fokus = garis dalam 1,5 on3); baru: ikon `kitIconFor(nama, context::getString)` (KitIcons.kt) sampai dipilih sendiri, kosong = `kit_cat_tag`; Simpan mati selama nama kosong |
| Kembali di Kategori / Akun | ke Akun / ke Beranda; akun yang baru dibuat di sini dihapus (`DeleteAccountUseCase`), pilihan lain dibuang |
| Kembali di layar 1 | keluar aplikasi |

## Gerak
Pertama kali saja: ikon dan nama tampil dulu di 31% tinggi dompet, 620 ms; lalu naik .6 s ease, dompet dari y 90 + alfa .4 s, tombol alfa .4 s. Ganti langkah: isi lama x -24 alfa .18 s, baru dari x 24 .42 s ease alfa .28 s tunda .1; garis .45 s; judul silang .22 s; dompet .5 s ease. Kartu: WalletObject. Gerak mati: langsung.

## Data
Tiga fungsi di `PreloadDataLogic` (daftar saran 2.0 diganti tabel di atas):
| Fungsi | Isi | Dipanggil |
|---|---|---|
| `ensureSettings()` | kalau belum ada baris Settings: tema AUTO, mata uang wilayah HP `IvyCurrency.getDefault()` | awal dua fungsi di bawah, dan Setuju jalur Import dan Restore |
| `startEmpty()` | satu transaksi database: akun "Tunai" kalau belum ada akun (idnya masuk `accounts_without_balance`), enam kategori pertama kalau belum ada kategori. Lalu `intro_pick_pending = true`, `ONBOARDING_COMPLETED = true`, lalu `finish()` | Setuju jalur Start; Mulai kalau sudah pernah setuju |
| `finishImport()` | `ONBOARDING_COMPLETED = true`, `intro_pick_pending` tetap false, lalu `finish()` | `OnboardingViewModel.importFinished(true)` |
`finish()` = `scheduleReminder()` dan `syncExchangeRatesUseCase.sync` di belakang (2.0). Sesudah startEmpty dan finishImport: `resetBackStack()`, `navigateTo(MainScreen)`. `importFinished` membaca Settings yang ada, tidak bergantung pada state layar 1; `importSkip` dihapus.
- **`intro_pick_pending`** (SharedPrefs, bool, bawaan false, tidak masuk backup). Jadi true HANYA di `startEmpty()`. Jadi false: Selesai, x di barisnya di Beranda, sesudah balikin backup. Import, balikin backup, dan pengguna 2.0 tidak pernah true. Kembali dari langkah Akun: tetap true.
- `OnboardingState` jadi First, Accounts, Categories. State: langkah, akun terpilih, saldo yang diketik, kategori terpilih, kategori baru, nama dan ikon yang diubah, id akun yang dibuat di sini; semua di `OnboardingViewModel`.
- Isian awal langkah Akun: semua akun dan kategori yang ada = terpilih. Nama sama dengan saran (tanpa beda huruf besar) = saran itu, lainnya = akun lain (ubin tambahan sebelum "Lainnya"). Saldo = saldo sekarang.
- Akun saran: warna `kitCardColor(nama, 0).card`, Dana darurat `#DCDDE2`; ikon Tunai `kit_cat_koin`, BCA `kit_cat_bank`, GoPay `kit_cat_dompet`, Dana darurat `kit_cat_tabungan`; dalam total; `orderNum` = maks + 1. Nama: `k3_common_cash`, "BCA", "GoPay", `k3_intro_acc_emergency` dalam bahasa saat itu. Kategori: ikon `kit_cat_*`, warna `0xFF77777E`.
- Selesai, satu transaksi database: akun baru disimpan; saldo yang DIKETIK di sini (0 juga) = `OpeningBalanceUseCase.setBalance` (08-data.md), yang tidak diketik tidak disentuh; akun baru tanpa saldo masuk `accounts_without_balance`. Kategori baru dan yang diubah disimpan. Yang dilepas dan belum dipakai dihapus. Lalu Beranda.
- "Sudah dipakai": dari `findAll()` tiap repository (transaksi, jadwal, goal, budget, template, utang), dibaca sekali saat langkah Akun dibuka.
- Izin notifikasi TIDAK diminta di sini: notifikasi.md.

## Aksesibilitas
Tombol akun dan ubin = Checkbox bernama isinya. Kartu: "Saldo awal BCA, 8.465.500" (`k3_intro_opening_balance`). Pensil dan kotak warna dekoratif. Saat langkah berganti fokus ke judul.

## Beres kalau
1. Baru dipasang: Mulai, Setuju, Beranda; dua ketukan, ada Tunai dan enam kategori.
2. Keempat teks setuju sama byte per byte dengan 2.0 di bahasa Indonesia dan Inggris.
3. Kembali di Sebelum mulai tidak pernah membuka Beranda sebelum setuju.
4. Layar putar, atau ke form akun lalu balik, di langkah Akun: pilihan tetap.
5. 360x780 huruf 1,3: Mulai, Import data, Balikin backup utuh; Kategori 3 kolom.
6. Dibuka dari Setting: tidak ada baris baru di database dan prefs.
