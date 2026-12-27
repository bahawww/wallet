# Lainnya (S.lainnya)
Gambar: lainnya-l, lainnya-d, lainnya-k (kecil), lainnya-kosong-l, lainnya-hide-d
2.0: feature/settings `MoreTab.kt` DIGANTI (`MenuIcon.kt` dihapus kalau tidak dipakai) | BARU `MoreViewModel` (feature/settings) | `MainScreen` tab MORE

## Susunan
1. KitBar "Lainnya", kiri dan kanan kosong. Tanpa angka mini.
2. Satu tombol selebar isi, padding 24 atas, 26 bawah, isi di tengah:
   - kalender kecil lebar 148, tinggi ikut isi (130,2 di huruf 1x): `paperPad(ink)`, di dalamnya `Box(matchParentSize().padding(horizontal = 2.dp).wireRings(3))` (05b), isi padding 22/14 di tengah: nama hari (4 + 10k) = 14 w500 on2, tanggal 76 w600 ls -.06em baris 1 tnum tanpa skala, geser kiri .05em.
   - 30 di bawah: "Langganan berikutnya" 14sp on2; 3 di bawah: nama dan jumlah satu baris, (8 + 12k) = 20 ls -.03em, nama w600 on, jumlah w500 on2, sisi .22em. Nama kosong: nama kategori; tanpa kategori "Pengeluaran". Nama panjang membungkus; jumlah turun utuh ke baris berikut.
3. KitRow 62 PlainTile tanpa panah, tanpa judul: Budget `kit_budget`, Utang `kit_loan`, Goals `kit_goal`, Template `kit_template`.
4. DayHeader "Kelola": Kategori `kit_category`, Kurs `kit_rates`, Import data `kit_import`, Setting `kit_settings`.

## Keadaan
| Keadaan | Rupa |
|---|---|
| Biasa | Tagihan keluar belum dibayar terdekat dengan tanggal >= hari ini; pemasukan dan yang telat tidak. Tanggal sama: urutan aturan |
| Tidak ada tagihan di depan | Kalender = hari ini, 30 di bawahnya hanya "Langganan" gaya nama (tanpa baris kecil dan jumlah); menu di bawahnya naik 21,2 |
| Memuat | Kalender = hari ini; di bawahnya dua balok Skeleton tinggi 11, lebar 110 dan 150, masing-masing di tengah baris teksnya; tinggi sama |
| Galat baca | Sama dengan tidak ada langganan. Tanpa pesan |
| Hide saldo | Jumlah jadi enam titik |
| Akun mata uang lain | Jumlah dengan kode: "USD 2,99" |
| Tahun depan / bulan lain | Tetap hari dan tanggal saja |

## Sentuhan
| Apa | Akibat |
|---|---|
| Kalender dan teksnya | S.langganan, kunci `cal` terbang, ditekan: kalender .97 dalam .32 s |
| Budget, Utang, Goals, Template | S.anggaran, S.pinjaman, S.target, S.template (Push) |
| Kategori, Kurs, Import data, Setting | S.aturkat, S.kurs, S.impor, S.pengaturan (Push) |
| Ketuk tab Lainnya lagi | Gulir ke 0. Pulang dari halaman mana pun: gulir persis semula |
| + | 02 (Pengeluaran; tahan = AddMenu) |

## Aksesibilitas
Tombol kalender: "Langganan berikutnya, YouTube, 59.000, Sabtu, 26 Des". Kosong: "Langganan".

## Data
`NextPlannedPayment()` di domain sudah ada (tahap 1): tagihan keluar terdekat >= hari ini, atau null. `MoreViewModel` memanggilnya saat tab tampil dan tiap `DataObserver.writeEvents`. State: `today`, `isLoading`, `next: {name, amount, currency, date}?`.

## Beres kalau
1. Bayar YouTube lebih awal: kalender pindah ke jadwal berikutnya tanpa membuka ulang.
2. Kosong, memuat, dan biasa: kalender di tempat yang sama persis.
3. Baris terakhir (Setting) seluruhnya di atas dock saat digulir habis.
