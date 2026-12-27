# Setting (S.pengaturan, S.fitur)
Gambar: setting-l, setting-d, setting-k (kecil), setting-penuh-l (semua isi), setting-bawah-d (folder hilang), setting-hide-l, setting-bahasa-l, setting-uang-l, setting-awal-l/k, setting-hapus-l, setting-hapus-backup-d; simpan file (backup.md): backup-simpan-l, backup-jadi-l/d, backup-gagal-simpan-l
Gambar fitur: fitur-l, fitur-d, fitur-k
2.0: feature/settings `SettingsScreen.kt`, `AutoBackupRows.kt`; feature/features `FeaturesScreen.kt` DIGANTI, `FeatureText.kt` dihapus | `SettingsViewModel`, `SettingsEvent`, `FeaturesViewModel`, `IvyFeatures` DIPAKAI | `SettingsScreen` (dock), `FeaturesScreen` (polos)

## Susunan: Setting
KitBar "Setting". Lalu `ThemeMinis` (05a) "Terang" "Gelap", 6 di bawahnya KitRow dan SwitchRow tinggi min 56 (bukan 62), tanpa ubin dan TANPA panah, nilai on2:
| Kelompok (DayHeader) | Baris | Nilai | Ketuk |
|---|---|---|---|
| (tanpa judul) | Tema ikut HP | sakelar | Nyala = AUTO; mati = simpan tema yang sedang tampil. Ketuk miniatur = LIGHT atau DARK, sakelar mati |
| | Nama | nama; kosong "Belum diisi" | TextSheet "Nama", maks 20 (bukan 40), boleh kosong = simpan "" |
| | Bahasa | "Indonesia" | ListSheet |
| | Mata uang | IDR | CurrencySheet |
| | Awal bulan | "Tanggal 1" atau "Gajian, tanggal 25" | Lembar awal bulan |
| | Notifikasi | Nyala / Mati (notifikasi.md), dibaca lagi tiap `ON_RESUME` | S.notif |
| Privasi | App lock | Nyala / Mati | S.applock |
| | Hide saldo | sakelar | `SetHideCurrentBalance` |
| | Hide pemasukan | sakelar | `SetHideIncome` |
| Data | Backup | `kitDay` backup terakhir ("Hari ini", "Selasa, 22 Des"); "Belum pernah"; 2.0 tanpa waktu: kosong (backup.md) | backup.md |
| | Auto backup | Harian / Mingguan / Mati; FAILED **Gagal**, FOLDER_LOST **Folder hilang**, keduanya w600 on (`k3_autobackup_*`, `k3_common_weekly`) | S.autobackup |
| | Balikin backup | - | backup.md |
| | Export CSV | - | backup.md, "Simpan file" |
| | Hapus semua data | -, warna biasa | HoldConfirm |
| Aplikasi | Fitur ekstra | - | S.fitur |
| | Tentang | - | S.tentang |
| | Lihat intro | - | `OnboardingScreen(IntroStart.ViewOnly)`; pulang ke gulir semula, tanpa mengubah data |

**Isi miniatur** (kodenya sudah ada): `ThemeMinis(...) { gelap -> MiniScreen(gelap, jam) { KitWindow(...) { HomeUi(state, onEvent = {}) } } }`. `MiniScreen` (kit/benda) memberi tema, jendela 412x892, bar status, garis gestur, tanpa gerak dan blur, dan menelan ketukan isi. KitWindow: dock Beranda dan +, tanpa lembar.
- `HomeUi` dan `HomeViewModel` dari feature/home (settings memakai home; tidak melingkar). State: `screenScopedViewModel<HomeViewModel>()`, satu untuk kedua miniatur. Sesudah ganti mata uang atau awal bulan: `HomeEvent.SetPeriod(ivyContext.selectedPeriod)`.
- `jam` = jam saat layar dibuka, `TimeFormatter`. Uji gambar: "17.20" dan HomeState uji Beranda, pembuatnya disalin dari `feature/home/src/test`; setting-awal-l/k: judul "25 Nov – 24 Des", Pengeluaran 5.165.000, Over budget 300.000.

## Susunan: Fitur ekstra
DayHeader pertama 8 di bawah awal isi, SwitchRow 56, tanpa keterangan. Urutan dan kelompok ditulis tetap di FeaturesViewModel menurut tabel ini, lewat properti `Features` (`compactAccountsMode` dst), bukan `FeatureGroup` atau `allFeatures`; `FeatureTextTest` dihapus.
| Kelompok | Sakelar | Bawaan | Kunci | Akibat |
|---|---|---|---|---|
| Akun | Kartu akun ringkas | mati | BARU `compact_account_ui` | S.akun: kartu lebih pendek (akun.md) |
| | Label akun berwarna | mati | `show_account_color` | Titik warna di TxRow (03) |
| Kategori | Kartu kategori ringkas | mati | `compact_category_ui` | S.aturkat: baris, bukan kisi |
| | Cari kategori | mati (2.0: nyala) | `search_categories` | S.aturkat: kotak cari selalu ada. Mati: muncul kalau > 12 kategori |
| Input | Saran nama | nyala | `show_title_suggestions` | QuickNames (04) |
| | Papan angka kayak telepon | nyala | `enable_standard_keypad_layout` | Nyala 1 2 3 di atas, mati 7 8 9 di atas |
| Hitungan | Transfer ikut dihitung | nyala | SharedPrefs `transfers_as_inc_exp`, dibaca dan ditulis FeaturesViewModel | Halaman akun: transfer dihitung Masuk dan Keluar |
Akibatnya sudah dikerjakan layar masing-masing; di sini hanya sakelarnya.

**Setting 2.0 yang tidak punya baris lagi**
| 2.0 | 3.0 |
|---|---|
| Mode gelap AMOLED | Gelap selalu hitam (01). `amoled_dark_mode` dibiarkan |
| Tampilkan notifikasi | Empat sakelar di S.notif |
| Urutkan kategori A ke Z `sort_categories_ascending` | Ikon urut di S.aturkat; nilai true = A sampai Z |
| Sembunyikan saldo total `hide_total_balance` | Sekali saat naik versi: true = Hide saldo nyala, lalu kunci lama jadi false |
| Hilangkan ,00 `hide_zero_decimals_of_idr` | Selalu begitu; kunci diabaikan |
| Lisensi, versi | S.tentang |
| Zona bahaya dua dialog | HoldConfirm |

## Keadaan
| Keadaan | Rupa |
|---|---|
| Hide saldo nyala | Dua miniatur ikut tertutup, langsung |
| Aplikasi kosong | Miniatur = Beranda kosong |
| Memuat | Baris langsung ada; nilai yang belum terbaca kosong, tidak diisi bawaan |
| Nama panjang | Nilai 1 baris elipsis, judul utuh |
| Bahasa di luar daftar | Nama bahasa dari sistem |
| Offline, galat | Tidak ada bedanya; ganti mata uang tetap jalan |

## Lembar dan popup
- **Bahasa**: ListSheet, judul nama dalam bahasa aplikasi, keterangan nama aslinya; yang dipakai bercentang. Nama `k3_language_*`, urutan tetap menurut daftar tag di "Data"; nama asli, urutan sama, tetap di kode: Bahasa Indonesia, English, العربية, Български, 简体中文, 繁體中文, Galego, हिन्दी, Italiano, Deutsch, ಕನ್ನಡ, Монгол, Polski, Português, Русский, Español, Tiếng Việt. Ketuk = lembar tutup 280 ms, baru bahasa diganti; kembali ke Setting dengan gulir sama. Terpilih = bahasa yang sedang dipakai aplikasi (belum pernah diatur: bahasa HP), dicocokkan dari kode bahasanya (`in` = id; zh Hant, TW, HK = zh-TW, zh lain zh-CN).
- **Mata uang**: CurrencySheet, U terpilih. Ketuk = langsung ganti, tanpa tanya; jumlah transaksi tidak diubah, hanya totalnya dikurs.
- **Awal bulan**: KitSheet tanpa tombol. Dua KitPill `Choice` (jarak 8) "Tanggal 1" dan "Gajian" (terpilih kalau > 1), 12 di bawahnya kisi 7 kolom 1 sampai 31, sel tinggi 50, lingkaran 42, 16sb w500; terpilih pri/onpri w600; 8 di bawah kisi. Semua ukuran itu tetap di huruf besar. Ketuk apa pun = simpan dan tutup: angka = angkanya, "Tanggal 1" = 1, "Gajian" = selalu 25. Mengganti = periode balik ke bulan berjalan (04b) dan periode sendiri di Laporan dilepas.
- **Hapus semua data**: HoldConfirm, ubin `kit_trash`, "Hapus semua data?", tombol "Tahan buat hapus". Keterangan:
  - belum ada backup: "969 transaksi hilang, nggak bisa dibalikin. Belum ada backup."; tanpa data apa pun: "Nggak bisa dibalikin. Belum ada backup."
  - ada: "969 transaksi hilang. File backup di HP tetap ada."; tanpa data: hanya kalimat kedua.
  - yang disebut = yang pertama ada: transaksi (`countHappenedTransactions()`), langganan (aturan yang jalan), budget, goal, utang, akun.
  - "ada backup" = `last_backup_at`, `lastSuccess`, atau `data_backup_completed` 2.0. Dihitung sebelum popup dibuka.
  - Penuh: popup tutup, ketukan di Setting ditelan, `LogoutLogic.logout()` (2.0, sudah pindah ke S.buka), lalu toast "Semua data udah dihapus" (letaknya diurus intro): `val overlay = LocalKitOverlay.current` diambil di layar, `overlay.show` dikirim di event dan dipanggil tepat sesudah `logout()`.

## Gerak
Ganti tema: warna halaman langsung, miniatur tidak digambar ulang, cincin pindah 200 ms, gulir tetap, tanpa animasi masuk.

## Aksesibilitas
Tema: grup "Tema", RadioButton "Terang", "Gelap". Sesudah ganti tema fokus tetap di pilihan itu. Tombol hapus: "Hapus semua data, nggak bisa dibalikin".

## Data
**Dikerjakan pekerja layar ini:**
- `SettingsState`: buang `amoledDark`, `showNotifications`, `treatTransfersAsIncomeExpense`, `progressState`, `languageOptionVisible` dan event yang memakainya, `SetLockApp`, dan uji AMOLED 2.0. `AutoBackupEvent` dan dua ujinya juga dibuang: S.autobackup punya ViewModel sendiri di paket `backup` (pekerja Backup); di sini `autoBackup` hanya dibaca untuk nilai barisnya. Event lain tetap.
- Bahasa: ganti `SwitchLanguage` dengan `AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))`. Tag: id, en, ar, bg, zh-CN, zh-TW, gl, hi, it, de, kn, mn, pl, pt-BR, ru, es, vi. Locale di luar daftar = tidak ada centang. `RootActivity` sudah AppCompatActivity. Teks 3.0 hanya ada Indonesia dan Inggris; 15 bahasa lain menampilkan Inggris untuk teks baru, daftarnya tetap.
- Mata uang: `ChangeBaseCurrency(new)`. Widget menyegar sendiri di onStop (2.0).

## Beres kalau
1. Setiap baris 2.0 ada di tabel atas atau tabel "tidak punya baris lagi".
2. Awal bulan 25: judul miniatur dan Beranda "25 Nov – 24 Des".
3. Android 12: ganti bahasa, tutup paksa, buka: bahasanya tetap.
4. Lepas tahan di 0,9 detik: tidak ada data yang hilang.
5. USD jadi utama saat offline: total Beranda tetap terisi.
6. Hide pemasukan: "+10.000.000" tidak ada di pohon semantik.

## Dikerjakan di tahap 1 dan 2 (pekerja layar ini tidak perlu membaca)
- Manifest: service `androidx.appcompat.app.AppLocalesMetadataHolderService`, `enabled=false`, `exported=false`, meta-data `autoStoreLocales=true` (Android 12 ke bawah). `feature/settings/build.gradle.kts` + `implementation(projects.feature.home)` dan `implementation(libs.bundles.activity)`.
- `ChangeBaseCurrency(new)` di domain (diakhiri `dataObserver.post(AllDataChange)`: jendela dan daftar ikut): simpan kode, lalu sebelum `sync`: kurs isian sendiri dihitung ulang, `rate(baru, X) = rate(lama, X) / rate(lama, baru)`, `manualOverride = true`; juga `rate(baru, lama) = 1 / rate(lama, baru)` sebagai otomatis, supaya offline tidak kosong.
- Backup 2.0 tidak memuat `hide_income` dan `start_date_of_month`: tambahkan ke `getSharedPrefsData()` dan pembacaannya (kunci hilang = tidak diubah).
- Fitur baru: `compactAccountsMode` = `BoolFeature("compact_account_ui", FeatureGroup.Account, false)`. `search_categories` ganti `defaultValue` jadi false; yang pernah memilih tetap.
- **Hide pemasukan** (`hide_income`, `LocalIncomeHidden` di KitWindow, fungsi `money(...)` yang sama dengan Hide saldo): semua angka uang masuk jadi enam titik: TxRow dengan +, total hari yang positif, "Masuk" di semua layar, widget, notifikasi. Pengeluaran, saldo, dan total tetap. Ketuk untuk membuka tidak ada. TalkBack "disembunyikan".
