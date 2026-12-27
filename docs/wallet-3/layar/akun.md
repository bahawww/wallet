# Akun (S.akun)
Gambar: gambar/akun-l, -d, -k, -besar-l (1,6x), -asing-l, -luar-d (tergulir), -kembar-l, -hide-l, -kosong-l (tanpa akun), -baru-l (saldo belum diisi), -porsi-l/d, -porsi-lima-l, -urut-l/d, akun-naik (menu Naikin/Turunin), -cadangan-l, -cadangan-kurang-d, -ringkas-l/d (Fitur ekstra); **BARU** baru/akun-muat-l
2.0: feature/accounts: AccountsScreen.kt, AccountsCards.kt, AccountsSheets.kt DIGANTI | AccountsViewModel, AccountsState, AccountsEvent, DuePaymentsAct, reserveOptions DIPAKAI | AccountsScreen

## Susunan
1. KitBar "Akun", hanya Kembali. Dock tampil; + = Akun baru.
2. BigNumber total, label "Total saldo", panah bawah (membuka lembar porsi).
3. AccountStack (05a): akun dalam total. Urutan `AccountOrder.sorted` (08): saldo terbesar paling depan. Akun asing: "USD 1.200,50", padanan "Rp 20.048.350" di bawahnya, tanpa kurs: "Belum ada kurs".
4. DayHeader "Di luar total" (atas 36) + AccountStack kedua, hanya kalau ada akun di luar total.
5. Tiga KitRow tanpa ubin, 20 di bawah tumpukan:
| Judul | Nilai | Kanan |
|---|---|---|
| Saldo akhir bulan | saldo akhir bulan kalender ini (layar/saldo.md) | panah kanan |
| Saldo cadangan | cadangan; keterangan nilai "Kurang 7.550.000" hanya kalau kurang | panah bawah |
| Urutan | "Saldo" atau "Sendiri"; hanya kalau akun > 1 | panah bawah |

## Keadaan
| Keadaan | Yang berubah |
|---|---|
| Belum ada akun | Rp 0 tanpa panah; kartu putus-putus setinggi kartu penuh (200), r 20, garis 1,5 on4, `kit_card` 20 + "Tambah akun" 16sp w600 on2, jarak 8. Ditekan sf. Tiga baris hilang |
| Aplikasi baru: belum ada transaksi biasa, atau masih ada akun yang saldonya belum diisi | Angka tanpa panah: belum satu saldo pun diisi = "Pengeluaran" periode Beranda, selain itu "Total saldo" akun yang sudah diisi. Kartu menurut `orderNum`, yang terkecil PALING BELAKANG; belum diisi: hanya nama. Tiga baris diganti satu KitRow "Isi saldo BCA" (PlainTile ikon akunnya, atas 24): akun belum diisi yang paling belakang, bukan yang di luar total. Hilang kalau semua sudah diisi |
| Memuat (**BARU**) | Kartu utuh tanpa angka, urutan `accounts_last_order` (08). Balok angka 261x53, label 75x15. Judul dan panah tiga baris tampil, nilainya balok 64x11. Aplikasi baru sudah diketahui di sini: urutan dan baris "Isi saldo" menurut baris di atas |
| Galat | Simpan cadangan/urutan gagal: kembali ke yang lama + toast galat + Coba lagi |
| Hide saldo | total, kartu, padanan, nilai baris, lembar porsi (persen tetap), lembar cadangan (angka besar; pilihan segmen tetap terbaca) |
| Kartu akun ringkas (Fitur ekstra) | `rememberCardMetrics(..., compact = true)`, hanya di layar ini: kartu terdepan 70 + 28k, jarak antar kartu maks(30 + 24k, kepala kartu) |
| 360 dp 1,3x | nama dan saldo sebaris; huruf >= 1,5x: saldo di bawah nama (05a) |
| Minus | "−850.000", kartu paling belakang; total boleh minus |

## Sentuhan
| Apa | Akibat |
|---|---|
| Total | lembar Total saldo |
| Tambah akun (kartu putus-putus) | Akun baru, Rise |
| Kartu | satu akun, SharedFly `cd-`, kartu lain turun (05a) |
| Kembali | Beranda, SharedFly `heroKey(label, angka, mata uang)` dan `cd-` |
| Tahan kartu 420 ms (batal > 8) | getar Hold, lembar Urutkan. Hanya kalau akun > 1 dan bukan aplikasi baru. Lewat `cardModifier`: pointerInput `PointerEventPass.Initial`; sesudah 420 sisa gestur dikonsumsi supaya ketuknya batal |
| Saldo akhir bulan | layar saldo, Push |
| Saldo cadangan, Urutan | lembarnya |
| Isi saldo | AmountSheet "Saldo BCA", minus dan 0 boleh |

## Lembar
**Total saldo** (KitSheet, tanpa tombol). Garis porsi: tinggi 14, atas 6 bawah 14, celah 3, r 3, ujung luar r 7, satu potong saja r 7. Lalu KitRow per akun dalam total, saldo besar ke kecil: kotak 12x12 r 4 di tempat ubin (jarak 14), nama, saldo (mata uang utama), persen. Ketuk = lembar tutup, satu akun.
- Warna potong ke-a (0,1,2,3) = campuran on dan dockS: 100, 75, 50, 25% on. Akun bersaldo positif > 4: potong ke-4 = gabungan akun ke-4 dan seterusnya; kotak mereka 25%.
- Saldo <= 0: tidak ada di garis, kotak kosong bergaris 1,5 on4, tanpa persen. Tanpa kurs: sama, paling bawah, "USD 1.200,50" dengan keterangan "Belum ada kurs". Semua <= 0: garis tidak ada.
- Persen = saldo / jumlah saldo positif, dibulatkan; di bawah 1 = "<1%". Potong paling sempit 1,5% lebar.

**Saldo cadangan**: BigNumber (bukan tombol), label "Bisa dipakai" atau "Kurang dari cadangan" (angka tanpa minus); Segmented 0, 500 rb, 1 jt, 2 jt; KitRow "Jumlah lain", nilai on2 "Isi" atau jumlahnya; tombol Simpan.
- Bukan rupiah: pilihan dari `reserveOptions` 2.0 (setengah, biasa, dua kali), `kitShort`.
- Pilih segmen = angka besar berganti di tempat. Jumlah bukan salah satu pilihan: penanda segmen hilang (alfa 200 ms), nilainya di "Jumlah lain".
- Jumlah lain = AmountSheet "Saldo cadangan", tombol "Pakai", 0 boleh, minus tidak; pulang ke lembar ini. Baru tersimpan di Simpan.

**Urutkan**: aksi kanan judul "Pakai saldo" 14,5 w600 on2 (tidak ada, tempatnya kosong, kalau sudah menurut saldo). `SortSheet` tanpa tombol (`done` null), urutannya sama dengan yang di layar: baris atas = kartu belakang. Semua akun, juga di luar total. Geser = tersimpan seketika, tumpukan di belakang ikut. "Pakai saldo" = kembali menurut saldo dan tutup.

## Hitungan
- Total saldo: 08 butir 3. Padanan = saldo x kurs terakhir, bulat.
- Bisa dipakai = total - cadangan - tagihan KELUAR yang belum dibayar sampai akhir bulan kalender ini, bukan `startDayOfMonth` 2.0 (yang telat ikut; pemasukan dan akun di luar total tidak). Keluar = EXPENSE di `DuePaymentsAct.payments` lewat `MoneyContext.toBase` (08 butir 10); `DuePayments.kt` milik pekerja Saldo, jangan diubah. Contoh 12.450.000 - 1.000.000 - 550.000 = 10.900.000.

## Aksesibilitas
Tahan kartu = customAction "Urutkan". Total: "Total saldo, Rp 12.450.000", role tombol. Garis porsi tidak dibaca. Kartu asing: "Jenius USD, USD 1.200,50, Rp 20.048.350".

## Data
Sudah ada: `accountsData` (balance, balanceBaseCurrency), `totalBalance`, `duePayments`, `reserve` = settings.bufferAmount, `SetReserve`, `OnReorder`, `includeInBalance`, `orderNum`.
Aturan dan kunci di 08-data.md, tanpa kolom database:
1. **Urutan**: `AccountOrder.sorted`, kunci `accounts_own_order`. Geser = `OnReorder` + true. "Pakai saldo" = false, `orderNum` dibiarkan, lalu `post(TransactionsChange)`. Kunci ditulis sebelum `orderNum`. `orderNum` 0 = kartu PALING DEPAN, jadi daftar di layar dibalik sebelum disimpan.
2. **Saldo awal** (butir 2 di sana): hanya dihitung di saldo, tidak muncul di daftar mana pun. "Isi saldo" v = `OpeningBalanceUseCase.setBalance(akun, v)`: saldonya persis v walau sudah ada transaksi.
3. **Saldo belum diisi**: `accounts_without_balance`, diisi onboarding untuk akun yang dipilih tanpa saldo. Idnya hilang saat saldo diisi (0 juga berarti diisi), saldonya diedit, atau akun dihapus. Akun dari form selalu dianggap terisi.

## Beres kalau
1. Porsi contoh: 68, 16, 10, 6%. Lima akun positif: empat potong.
2. Akun di luar total: tumpukan sendiri, total turun, Bisa dipakai tidak menghitung tagihannya.
3. Geser di lembar mengubah kartu di Beranda; tutup aplikasi, urutan tetap; "Pakai saldo" mengembalikan.
4. Isi saldo 500.000: Pemasukan tetap 0, daftar tetap kosong, saldo 500.000; backup dan pulihkan: sama.
5. Akun tidak bergeser saat angkanya selesai dimuat.
