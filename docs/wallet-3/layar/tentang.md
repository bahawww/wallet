# Tentang (S.tentang, S.lisensi)
Gambar: tentang-l, tentang-d, tentang-k
Gambar lisensi: lisensi-l, lisensi-d, lisensi-k, lisensi-penuh-l (semua isi)
2.0: versi di dasar `SettingsScreen.kt` dan feature/attributions `AttributionsScreen.kt` DIGANTI | `AttributionsProvider`, `AttributionsViewModel` DIPAKAI, isinya diganti | `AttributionsScreen`; BARU `AboutScreen` di feature/settings. Keduanya polos

## Susunan: Tentang
1. KitBar "Tentang".
2. Tengah, padding 34 atas, 40 bawah: `kit_app_icon` 84, sudut 28%, garis .5 edge + `css(10, 22, -8, 141418, .18)`; 22 di bawah "Wallet" gaya `title`; 6 di bawah versi gaya `label` on2 `<versionName> (<versionCode>)` dari `rootScreen()` (uji: "3.0 (216)").
3. KitRow min 56 tanpa ubin dan panah, nilai on2: "Lisensi" / GPL-3.0, "Source code" / bahawww/wallet. "Wallet", GPL-3.0, dan bahawww/wallet = konstanta Kotlin, tidak diterjemahkan.

## Susunan: Lisensi
KitBar "Lisensi". DayHeader per kelompok (yang pertama 8 di bawah awal isi), KitRow min 56: nama, jenis lisensi di kanan on2. Kelompok Teknologi: "Apache 2.0" sekali di kanan judul; baris hanya menulis yang berbeda.
| Kelompok | Nama, lisensi, alamat (https://) |
|---|---|
| Aplikasi | Ivy Wallet, GPL-3.0, github.com/Ivy-Apps |
| Ikon dan font | Phosphor Icons, MIT, phosphoricons.com; Inter, OFL 1.1, rsms.me/inter |
| Logo | Simple Icons, CC0, simpleicons.org; Bootstrap Icons, MIT, icons.getbootstrap.com; Devicon, MIT, devicon.dev; idn-finlogos, CC BY-NC 4.0, github.com/search?q=idn-finlogos |
| Kurs | Frankfurter, MIT, frankfurter.dev; currency-api, CC0, github.com/fawazahmed0/exchange-api |
| Teknologi (Apache 2.0) | Kotlin, kotlinlang.org; Jetpack Compose, developer.android.com/jetpack/compose; Kotlin Coroutines, kotlinlang.org/docs/coroutines-overview.html; Kotlin Flow, kotlinlang.org/docs/flow.html; Hilt, dagger.dev/hilt; ArrowKt, arrow-kt.io; DataStore, developer.android.com/topic/libraries/architecture/datastore; Room, developer.android.com/training/data-storage/room; Ktor, ktor.io/docs/getting-started-ktor-client.html; KotlinX Serialization, kotlinlang.org/docs/serialization.html; Timber, github.com/JakeWharton/timber; WorkManager, developer.android.com/topic/libraries/architecture/workmanager; Glance, developer.android.com/develop/ui/compose/glance; Coil, coil-kt.github.io; OpenCSV, opencsv.sourceforge.net; Commons Lang, commons.apache.org; Keval, MIT, github.com/notKamui/Keval |
Tulis tepat tabel ini. iconsax, Material Symbols, dan coolicons 2.0 tidak ditulis: drawable-nya hilang di tahap 7, sebelum rilis. Nama dan jenis lisensi tidak diterjemahkan.

## Keadaan
Satu saja. Memuat, kosong, galat, offline, Hide saldo: tidak berlaku. Huruf >= 1,5x: nilai turun ke bawah nama (KitRow).

## Sentuhan
| Apa | Akibat |
|---|---|
| Lisensi | S.lisensi (Push) |
| Source code | Browser https://github.com/bahawww/wallet |
| Baris lisensi | Browser alamatnya |
| HP tanpa browser | Toast galat "Pasang browser dulu buat buka ini", tanpa aksi |
Pembukanya `LocalUriHandler.current.openUri(url)`; `IllegalArgumentException` = tidak ada browser. Jangan `RootScreen.openUrlInBrowser` (Toast Android sendiri).

## Aksesibilitas
Ikon aplikasi tidak dibaca. Baris: "Phosphor Icons, MIT, buka situsnya"; Teknologi tanpa lisensi sendiri: "Kotlin, Apache 2.0, buka situsnya".

## Data
`AttributionItem.Attribution` ditambah `license: String?`; `Divider` ditambah `license: String?`, `sectionName` jadi `@StringRes Int` (`k3_license_*`, `k3_common_app`, `k3_common_rates`). Teks lengkap lisensi tetap di `docs/licenses/` (06).

## Beres kalau
1. Versi = `versionName` dan `versionCode` di build, bukan teks mati.
2. Setiap baris membuka alamat di tabel.
3. Jumlah baris = tabel di atas: 26.
