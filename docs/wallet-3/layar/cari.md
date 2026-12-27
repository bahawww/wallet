# Cari (S.cari)
Gambar: cari-l, -d, -k (360, 1,3x), -hasil-l/d/k, -catatan-l, -jumlah-l, -transfer-l, -lagi-l, -tidak-ada-l/d, -tanpa-riwayat-l, -kosong-l, -hide-l
2.0: `feature/search/SearchScreen.kt` dan SearchField.kt DIGANTI | TETAP: SearchViewModel (pencocokan diperluas) | `SearchScreen`
Dibuka dari kaca pembesar di Beranda, Push. Tanpa dock dan +.

## Susunan
`bar` KitPage diisi Row sendiri, tinggi 56 di bawah bar status (blur dari KitPage): BarIcon Kembali 48 (sisi 8), lalu `SearchField` (04) tanpa ikon sampai 20 dari kanan, placeholder "Cari transaksi". x: ikon 18 on2, alfa .15 s. ImeAction.Search, tanpa koreksi otomatis. Tidak ada angka mini.

**Sebelum mengetik**
1. Atas 12: chip kategori (KitPill Big tanpa ikon), membungkus, jarak 8: `SortedCategoriesAct(null)`, terakhir "Transfer".
2. DayHeader "Terakhir", kanan pill 36 "Hapus". Baris min 54: `kit_search` 20 on2, jarak 14, teks 16sp w500. Paling banyak 5. Tidak ada riwayat = bagian ini hilang.

**Hasil**
1. Atas 12: kiri "83 transaksi", kanan jumlahnya; 14sp baris 1,43 on2.
2. 18 di bawahnya DayHeader pertama, selanjutnya jarak biasa. TxRow per hari dari SELURUH riwayat, terbaru dulu.
3. 50 baris pertama, ditambah sampai hari terakhirnya utuh; sisanya di balik pill 36 "Lihat lagi" di tengah, atas 16. Tiap ketuk +50 dengan cara sama, gulir tetap.

**Penanda di baris**: bagian teks yang cocok `on`, sisanya di teks itu `on2`, di judul, keterangan, dan akun. Teks yang tidak memuat kata cari tetap warna biasa. `txDays(words = kata)`; pencarian angka: tanpa penanda, `words` kosong.
Kalau ada kata yang hanya cocok di catatan, tag, atau langganan: keterangan baris diganti teks itu (`note`; catatan apa adanya; tag "#Kerja, #Kuliah"; "Langganan Desember"). Catatan terlalu panjang: buang kata depan sampai kata yang cocok terlihat, awali "…".

## Keadaan
| Keadaan | Yang berubah |
|---|---|
| Nggak ketemu | "Nggak ketemu" 19sp w600 ls -.03em di tengah, atas 64 bawah 36, lalu "Terakhir" tanpa kata yang sedang dicari |
| Belum pernah mencatat | hanya PlainTile `kit_plus` "Catat transaksi pertama"; kotak cari tetap |
| Hanya spasi | sama dengan kosong |
| Memuat pertama | kotak cari langsung bisa diketik; chip dan Terakhir muncul begitu terbaca, tanpa kerangka |
| Sedang mencari | hasil lama tetap sampai yang baru siap; tidak ada tanda memuat |
| Gagal | toast galat "Pencarian gagal" + "Coba lagi", hasil lama tetap |
| Hide saldo | jumlah total dan baris titik; tulisan di kotak tetap |
| Keyboard terbuka | isi menggulir di atasnya, `imePadding`. Menggulir > 8 menutup keyboard |
| Nama panjang, angka besar | aturan TxRow. 360 dp 1,3x: jumlah turun ke baris kedua kalau tidak muat di sebelah banyaknya |

## Sentuhan
| Apa | Akibat |
|---|---|
| Buka dari Beranda | kosong, keyboard langsung terbuka |
| Ketik | hasil langsung tiap huruf, gulir ke 0, batas balik ke 50 |
| Chip, baris Terakhir | mengisi kotak, masuk riwayat, keyboard tutup |
| Tombol cari di keyboard | masuk riwayat, keyboard tutup |
| x | kosongkan, keyboard terbuka |
| Hapus | riwayat kosong, tanpa tanya |
| Lihat lagi | +50 baris |
| Catat transaksi pertama | `EditTransactionScreen(null, EXPENSE)`, Rise |
| TxRow | detail transaksi (`tx-<id>`), kata cari masuk riwayat. Tahan = `txMenu`; data berubah = hasil dihitung lagi |
| Kembali | dari hasil pun langsung ke Beranda. Dari detail: teks, hasil, dan gulir tetap, keyboard tutup |

Riwayat: terbaru di atas, sama (tanpa peduli huruf besar) = pindah ke atas, paling banyak 5.

## Hitungan
- Yang dicari: transaksi selesai. Jadwal yang belum dibayar tidak.
- Angka kalau seluruh ketikan hanya digit, titik, koma, spasi, boleh diawali "Rp": ambil digitnya, cocok kalau digit jumlah transaksi DIAWALI itu ("24" dan "24.000" kena 24.000 dan 240.000). Digit jumlah = `kitNumber` sebagaimana tampil, tanpa pemisah (USD 12,50 = 1250). Transfer beda mata uang: kedua jumlahnya.
- Selain itu: pecah jadi kata (spasi). Setiap kata harus ada di gabungan nama, kategori ("Transfer" untuk transfer), akun, akun tujuan, catatan, #tag, "Langganan <bulan>" (transaksi dari jadwal). Boleh di tempat berbeda: "makan gopay". Huruf besar diabaikan, potongan kata cocok.
- Jumlah = pemasukan - pengeluaran, transfer tidak dihitung, mata uang utama, bertanda. Semua hasilnya transfer: jumlah transfernya tanpa tanda. Banyaknya menghitung semua, juga transfer dan yang belum ditampilkan.

## Aksesibilitas
Banyaknya diumumkan 700 ms sesudah ketikan berhenti ("83 transaksi", "Nggak ketemu"), liveRegion Polite. x: "Hapus teks". Chip dalam grup "Kategori". Fokus awal: kotak cari.

## Data
Ada: `AllTrnsAct`, `TrnsWithDateDivsAct`, `CategoryRepository`, `AccountsAct`, `TagRepository.findByAllTagsForAssociations`, `recurringRuleId`.
Ketikan di `rememberSaveable`, dikirim ke ViewModel saat layar tampil: ViewModel-nya hidup terus, layar baru mulai kosong.
Ubah: baca semua sekali saat layar dibuka (dan saat data berubah), simpan satu teks huruf kecil per transaksi, saring di Default tiap ketikan (batalkan yang lama). 2.0 hanya nama dan catatan.
BELUM ADA: riwayat, kunci `recent_searches` (08). Tidak ikut backup; hilang dengan "Hapus semua data".

## Beres kalau (data uji)
1. "kopi" 83 transaksi −1.946.000; "KOPI tuku" 23, −506.000; "makan gopay" 204, −5.541.000.
2. "gaji" 15, +89.500.000; "transfer" 31, 26.700.000 tanpa tanda; "24.000" 82, −2.184.000.
3. "raka" di catatan: keterangan baris jadi "Makan siang bareng Raka", hanya "Raka" bertinta.
4. 5.000 transaksi: tiap ketikan tampil < 100 ms, keyboard tidak tersendat.
