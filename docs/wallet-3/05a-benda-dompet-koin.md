# Benda: dompet, kartu akun, koin, dompet hitam kecil, miniatur tema
Kode siap salin: `kode/benda/{WalletObject,AccountCard,CoinStack,WalletIconBlack,ThemeMini,MiniScreen,BlurMask}.kt`, paket `com.ivy.ui.kit.benda`. JANGAN menggambar ulang atau "merapikan" angkanya: hasilnya sudah dicocokkan dengan mockup.
Gambar (kiri mockup, kanan Compose): `gambar/benda-dompet.webp`, `benda-kartu.webp`, `benda-koin.webp` (baris akhir = koin jatuh di 60, 140, 220, 320 ms).
Kirim dari luar: `dark = Kit.colors.isDark`, `font = Kit.type.font`, Painter ikon dan logo, teks jadi. `AccountFace`: `rememberAccountFace(akun)` (legacy). Warna benda sudah di dalam.

## Ukuran bersama: `rememberCardMetrics(lebarJendela, tinggiJendela)`
k = 16.sp dalam dp / 16. kb = 1+(k-1)x0,3. Semua tinggi di bawah dalam dp.
| Nama | Biasa | short (tinggi < 850) | stacked (lebar/k < 276) |
|---|---|---|---|
| step: bagian kartu yang mengintip di dompet | 26+20k = 46 | 20+18k = 38 | head-1 |
| head: kepala kartu | 28+20k = 48 | di dompet step+2, di Akun tetap 28+20k | 18+40xmin(k,2) |
| tinggi kartu di dompet | step+60 | sama | sama |
| kartu pertama dari atas dompet | 13 | 9 | ikut short atau tidak |
| tinggi dompet, n slot | 126+n x step (4 kartu = 310) | 94+n x step | ikut short |
| saku depan | 118 | 90 | ikut short |
| Akun: jarak antar kartu | 46+26k = 72 | sama | head+4 |
| kartu penuh (Akun, halaman akun) | 172+28k = 200 | sama | sama |
| kartu terdepan di Akun | min(penuh, 122+28k) = 150 | sama | sama |
`compact` (Fitur ekstra, hanya layar Akun): layar/akun.md.
Lebar: dompet dan kartu Akun = lebar isi halaman (paling lebar 480, 07). Kartu di dompet masuk 9 kiri kanan. Sudut kartu 15 di dompet, 20 di Akun dan halaman akun, 16 di popup (168x104, diputar -4 derajat oleh ConfirmPopup).
stacked = dua baris: nama lalu saldo, rata kiri, huruf 16xmin(k,2), logo skala 1,3 (1,1 kalau lebar <= 380).

## WalletObject
`WalletObject(cards, left, right, m, dark, font, onCard, addLabel, addIcon, onAdd, amount, pocketOut, cardModifier, slots = 0, shown)`
- `cards` urut belakang ke depan: akun terbesar PALING AKHIR (paling depan). Urutan sendiri dari Akun mengalahkan urutan saldo.
- Yang masuk: akun yang dihitung dalam total dan (rupiah atau punya kurs).
- Lebih dari 4: tiga saldo terbesar (urutan aslinya tetap) + satu kartu paling belakang `key="lain"`, nama "Lainnya", ikon kartu, warna #6B6C73, saldo = jumlah sisanya, ketuk ke Akun.
- Slot putus-putus "Akun" (`addLabel`): paling belakang. Hanya kalau tidak ada akun, atau aplikasi masih baru dan akun < 4.
- Saldo belum diisi: `amount = null`, kepala hanya nama (di intro: 0).
- `slots` > 0 (intro): tinggi tetap sekian kartu juga kalau kosong, `cards` = semua calon, yang tidak `shown` menunggu 170 di atas; kartu masuk .45 s, 5 dan 6 kartu berbagi tinggi. `editIcon` = pensil 16 alfa .8 sebelum saldo.
- Saku: dua `PocketText`. Kedua `onClick` ada = dua tombol setengah saku; satu saja = seluruh saku satu tombol. Isi teksnya di layar/beranda.
- Label saku 13,5k (paling besar 5% lebar) bobot 500 #A9A9B0; angka 19kb bobot 600 putih.
- Di layar lebar lekuk ikut melebar (skala x = lebar/372), tebal garis tetap. Jangan diubah.
- Mode gelap tidak menggambar bayangan luar (tak terlihat di #000), diganti garis tepi 1 dp putih 12%.

## AccountCard
`AccountCard(face, m, kind, dark, font, modifier, onClick, stats, amount)`; `AccountStack(...)` = tumpukan di Akun.
| kind | Dipakai |
|---|---|
| Wallet | di dalam dompet |
| Stack, Front | Akun; Front = kartu terakhir. Satu akun saja: Front |
| Page | halaman akun: `amount=null`, `stats` = Masuk dan Keluar (jarak max(18, 68-40k), kiri 18, bawah 16) |
| Popup | popup hapus akun |
- Tinta (logo, nama, angka, ikon): kartu berwarna merek (`brand = true`: 13 bank dan e-wallet, juga Tunai) SELALU putih FFFFFF. Akun yang warnanya dipilih pengguna (contoh: Dana darurat, abu-abu muda): `cardInk(warna)`, putih kalau kontras >= 4,5:1, selain itu #151516. Warna kartu pilihan pengguna tidak diubah.
- `kitCardColor(nama, warnaTersimpan)` memberi `card` dan `brand`. "BCA 2" = warna BCA, "Cash" = Tunai.
- `kitBankOf(nama)?.showsLogo(nama)`: logo saja (nama sama persis, huruf besar diabaikan). Selain itu ("BCA 2", Tunai, akun lain): ikon akun (1,36 x huruf) + 8 + nama satu baris elipsis. Saldo tidak pernah terpotong.
- `converted` = padanan rupiah akun asing (13k, kanan 18, atas 23+16k), hanya di Akun; di dompet tidak tampil.

Logo, satu warna (tint). lebar = tinggi x rasio, lalu x k (lebar layar <= 380: x min(k; 1,1)):
| Akun | tinggi dp | rasio | | Akun | tinggi dp | rasio |
|---|---|---|---|---|---|---|
| BCA | 20,6 | 3,077 | | Jenius | 17,2 | 4,444 |
| Mandiri | 21,5 | 3,2 | | blu by BCA | 22,4 | 2,222 |
| BRI | 23,2 | 1,951 | | GoPay | 17,2 | 4,444 |
| BNI | 18,1 | 3,333 | | OVO | 15,5 | 3,077 |
| BSI | 20,6 | 1,633 | | DANA | 18,1 | 3,478 |
| Jago | 18,9 | 3,077 | | ShopeePay | 23,2 | 2,222 |
| SeaBank | 18,9 | 3,077 | | | | |

## CoinStack
`unit = coinUnit(terbesar)`, `CoinStack(coinCount(nilai, unit), index, dark, Modifier.width(..), time)`
- Nilai satu koin = angka terkecil dari 1; 2; 2,5; 5 x 10^n, paling kecil 1.000, sehingga terbesar/unit <= 26,5. Jumlah koin = bulat(nilai/unit), paling sedikit 1, paling banyak 26. Contoh: 1.280.000 -> unit 50.000 -> 26 koin; 573.000 -> 11.
- Urut nilai terbesar di kiri. Paling banyak 7 tumpukan; kalau kategori lebih dari 7: 6 terbesar + "Lainnya" (jumlah sisanya, ikut menentukan terbesar).
- Kotak tumpukan 64x179 selalu sama tinggi, dasar koin selalu sejajar, jadi tata letak tidak bergeser. Koin 52 lebar, tebal 5,5. Geser acak per koin tetap (dari nomor koin dan `index`), bukan Random.
- Kolom: lebar sama (paling lebar 104), isi di tengah: tumpukan, jarak 10, ubin kategori 42 sudut 12. Untuk 6 atau 7: tumpukan min(64; 0,86w), ubin min(42; 0,8w), w = (lebar layar-40)/n.
- Terpilih: yang lain alpha 0,35 dalam 300 ms Kit.ease. Ketuk lagi = batal.
- Kosong: lima `CoinDent` (52x17) + 20 + ubin abu-abu, atas 8. Memuat: sama, atas 150 supaya dasarnya di tempat koin.

## WalletIconBlack, ThemeMini
- `WalletIconBlack(dark)` 132x104: PIN, App lock, layar aplikasi terakhir. Hanya hiasan.
- `ThemeMinis(dark, "Terang", "Gelap", font, k, onPick) { gelap -> ... }`: dua telepon, lebar paling besar 146, rasio 412:892, jarak 36, padding 18 atas 14 bawah. Isi = Beranda ASLI dalam tema itu, digambar pada 412x892 dp huruf 1x lalu dikecilkan. Isinya dibungkus `MiniScreen(gelap, jam) { ... }`: tema, jendela 412x892, bar status, garis gestur, diam, ketukan diserap. Ikut Hide saldo. `ThemeMini` satuan untuk tempat lain.
- Terpilih: cincin 2,5 dp, 6,5 dp di luar tepi, muncul 200 ms, tidak menggeser apa pun. Ditekan: 0,98 dalam 240 ms Kit.easeTap.

## Gerak
Kurva Kit.ease kecuali disebut lain. Animasi sistem mati: langsung ke keadaan akhir.
| Apa | Gerak |
|---|---|
| Kartu ditekan | naik 6 (dompet) atau 7 (Akun), 320 ms. Sudah di kode |
| Saku ditekan | teksnya alpha 0,6, 200 ms. Sudah di kode |
| Kartu terbang (SharedFly kunci `cd-<key>`), dompet <-> Akun <-> halaman akun | 440 ms. Tujuan mulai dari letak lama, skala seragam lebar lama/baru, bukan gepeng; tinggi yang bertambah dibuka lewat clip dari bawah. Rupa lama ikut bergerak di atasnya dan pudar 220 ms ease-out. Urutan z = urutan kartu |
| Saku saat pergi dari Beranda | `pocketOut` 0 -> 1 (turun 150, pudar), 300 ms; kembali 1 -> 0, 440 ms. Selalu di atas kartu |
| Isi layar lain saat kartu terbang | melebur: lama pudar 160 ms, baru muncul 300 ms tunda 80. Ubin transaksi tidak ikut terbang |
| Akun -> halaman akun | kartu lain turun ke bawah tepi layar bersamaan 440 ms (kembali: naik ke tempatnya); dipasang halaman Akun lewat `cardModifier`, dari `LocalScreenVisibilityScope` |
| Ganti periode di Beranda | dompet dan kartu diam; hanya saldo kartu dan isi saku pudar masuk 320 ms |
| Koin jatuh | `rememberCoinDrop(play, jumlahTumpukan)`, hanya pertama kali Kategori dibuka selama aplikasi hidup; diam di pratinjau dan snapshot. Tiap koin 260 ms, dari 16 di atas + alpha 0; tunda = tumpukan x 30 + koin x 7. Bayangan 300 ms, tunda tumpukan x 30 + 40. Selanjutnya koin berganti tanpa animasi |

## Kinerja
- Semua gambar (kulit, bayangan, koin) dibuat SEKALI per ukuran dan tema di `drawWithCache` menjadi ImageBitmap. Jangan memindahkannya ke `onDraw` atau mengubah ukuran selama animasi: gerak hanya translation, scale, alpha lewat `graphicsLayer {}` atau lambda.
- `preloadGrain(density)` sudah dipanggil WalletFrame; halaman Setting memanggilnya juga dengan density miniatur (density x lebar mini/412), di Dispatchers.Default.
- `time` dan `pocketOut` dibaca saat menggambar: tidak ada recomposition per bingkai. Selama koin jatuh, koin digambar satu per satu; sesudahnya satu bitmap per tumpukan.
- `AccountFace` dan Painter di-`remember`. `kitText`, `Tinted`, `shadowImage`, `picture`, `Ez` bersifat internal; benda lain di paket ini boleh memakainya, jangan membuat nama kembar.
- Khusus Android hanya `BlurMask.kt`. Dipakai di kanvas perangkat lunak, jadi benar dari API 28..

## Aksesibilitas
- Kartu: satu tombol, dibaca "BCA, 8.465.500"; logo punya contentDescription nama akun. Hide saldo: penyembunyi di `amount` membaca "disembunyikan".
- Saku: "Pengeluaran 4.260.000". Stats: `spoken` = "Masuk 10.000.000, buka Insight".
- Kolom koin: tombol dengan `selected`, "Makan, 1.280.000"; grupnya "Pengeluaran per kategori, satu koin 50 rb". CoinStack tanpa deskripsi.
- ThemeMini: RadioButton bernama labelnya, isi telepon tidak dibaca.

## Beres kalau
1. 412x892 huruf 1x: dompet 372x310, kartu ke-n mengintip 46, saku mulai 192 dari atas dompet.
2. 360x780 huruf 1,3x: dompet 320x267,6 dan "Dana darurat 2.000.000" utuh sebaris.
3. 412 huruf 2x: kepala kartu dua baris, dompet tinggi 514.
4. Enam akun: tiga terbesar + "Lainnya", jumlah keempatnya = total saldo.
5. Mode gelap: tepi dompet terbaca di #000, tanpa kotak abu-abu bayangan.
6. Layout Inspector: 0 recomposition di benda selama gulir, koin jatuh, dan kartu terbang.
