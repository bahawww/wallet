# Template (S.template), Template baru / Edit (S.templatebaru)
Gambar: template-l, -d (baru dicatat), -k, -kosong-l, -tahan-l, -hide-l, -kasus-l (GoPay jadi USD; Gojek tanpa jumlah; akun Kopi Kenangan dihapus; transfer 100.000 jadi 6), -urut-l | template-baru-l, -d dan -k (edit Warung Bu Sri), -transfer-l (GoPay USD, 100.000, kurs 0,00006)
2.0: feature/templates/TemplatesScreen.kt, TemplateModal.kt (UI diganti; TemplateDraft tetap, `isValid` diganti urutan di "Simpan, ada yang kurang") | TemplatesViewModel, TemplatesUseCase, RecordTemplateUseCase tetap | TemplatesScreen | BARU `EditTemplateScreen(templateId?, fromTransactionId?)`, form
**Ketukan 2.0 berubah: baris = Edit, tombol + di kanan = catat.**

# Template
## Susunan
KitBar "Template", kanan `kit_sort` (hanya kalau > 1). Dock dan + ("Template baru"). Tanpa angka besar.
Baris 62: KitTile, judul 16sp w600, keterangan 13,5sp (KitRow `subtitle` AnnotatedString): jumlah w500 **on** lalu ", GoPay" on2. Kanan tombol catat: sentuh 48, lingkaran 36 sf, `kit_plus` 18, tepi kanannya 6 lewat sisi halaman. Latar tekan baris melebar sampai di bawah tombol; ditekan di tombol: lingkaran sel, skala .92 .2 s easeTap.
|Isi|Aturan|
|---|---|
|Judul|title; kosong: nama kategori; tanpa kategori: Pengeluaran / Pemasukan / Transfer|
|Ubin|kategori (ikon kopi: aturan TxRow, 03); transfer = panah; tanpa kategori = tanda tanya|
|Jumlah|Pengeluaran tanpa minus, Pemasukan "+", Transfer tanpa tanda, kode kalau asing "USD 5,00"|
|Transfer dua mata uang|"100.000 jadi USD 6,00, BCA ke GoPay"|
|Tanpa jumlah|Hanya akun|
|Akun hilang|"24.000, Akun dihapus"; transfer yang kehilangan salah satu akun sama, tanpa "ke"|
Keterangan boleh 2 baris; jumlah tidak dipatah. Tidak pernah turun ke mode besar: nama selalu selebar baris.

## Keadaan
|Keadaan|Yang berubah|
|---|---|
|Kosong|Satu KitRow PlainTile `kit_template` "Bikin template pertama" ke Template baru|
|Memuat|4 baris Skeleton TANPA tombol catat|
|Hide saldo|Jumlah ditutup, toast tidak memuat uang|
|Catat gagal|`Template.account` null, atau `toAccount` null pada transfer: "Gagal, akunnya udah dihapus"; sebab lain: "Gagal, cek akun dan jumlahnya". Toast galat, aksi "Edit" = Edit template itu|
|Batalin gagal|"Gagal dibatalin, transaksinya masih ada", toast galat|

## Sentuhan
|Apa|Akibat|
|---|---|
|Tombol catat|Langsung tercatat, tanggal dan jam sekarang. Toast "Warung Bu Sri dicatat" + Batalin; Batalin = transaksi dihapus, toast "Udah dibatalin"|
|Tombol catat, tanpa jumlah|Transaksi baru terisi dari template, papan naik|
|Dua ketukan < 1 s|Satu transaksi (`RecordTemplateUseCase`)|
|Baris|Edit template|
|Tahan baris|HoldMenu: Edit `kit_edit`, Urutkan `kit_sort` (kalau > 1), Hapus `kit_trash`|
|`kit_sort`|`SortSheet` (02) "Urutkan", "Selesai"; tiap pindahan tersimpan|

## Popup
"Hapus template Gojek?" (namanya = Judul di atas, jadi bisa "Hapus template Transfer?"), benda ubinnya, tanpa kalimat. Dari Edit: kembali ke asal. Toast "Udah dihapus" + Batalin = simpan lagi entity yang sama (id, orderNum) di `@AppCoroutineScope`, lalu `dataObserver.post(TransactionsChange)` supaya daftarnya memuat ulang.

# Template baru / Edit template
## Susunan
Judul "Template baru" / "Edit template"; kanan `kit_b_calc`, edit juga `kit_b_trash`. Keypad di halaman, "Simpan", DraftGuard.
1. Segmented Pengeluaran, Pemasukan, Transfer. 2. BigNumber mode ketik, label "Jumlah" (boleh kosong), atas 26 bawah 26; jendela < 850: 14/12.
3. `NameRow` (04), maks 24, tidak wajib: ubin ikut kategori dan nama, placeholder = nama kategori atau tipenya. Fokus: papan turun, keyboard naik; Enter menutupnya.
4. DetailRow: Kategori, Akun, Catatan. Transfer: Dari, Ke, Diterima (hanya dua mata uang), Kategori, Catatan. Belum diisi "Tambah" on2, juga Kategori di semua tipe; akun hilang "Akun dihapus" on2; belum punya akun "Akun baru".

## Keadaan dan sentuhan
|Apa|Akibat|
|---|---|
|Isian awal|Dari "Jadiin template" (transaksi.md): semua isian transaksi itu, tanpa tag dan biaya. Lainnya: akun LAST_SELECTED_ACCOUNT_ID, lalu yang pertama di `AccountOrder`; kategori pertama tipe itu di `SortedCategoriesAct`; Transfer: Ke = akun bernama Tunai, atau akun lain pertama; tanpa kategori|
|Ganti tipe|Kategori disetel ulang, akun dan jumlah tetap, baris alfa .24 s Out|
|Kategori|CategorySheet + Tanpa kategori; Transfer: semua kategori (`SortedCategoriesAct(null)`), kategori baru bertipe EXPENSE|
|Akun / Dari / Ke|AccountSheet. Memilih akun yang sama dengan sisi lain = keduanya bertukar|
|Ganti ke mata uang lain|Papan ikut; Diterima dikosongkan|
|Diterima|AmountSheet mata uang tujuan. Jumlah diganti sesudahnya: Diterima ikut dengan perbandingan yang sama, dibulatkan ke desimalnya|
|Simpan, ada yang kurang|Membuka lembar yang kurang, urut: Akun/Dari, Ke, Diterima (kalau jumlah terisi)|
|Simpan, sama persis dengan yang ada|Toast "Template ini udah ada", tetap di form|
|Simpan berhasil|Kembali; toast "Udah jadi template" (baru) / "Udah disimpan"|
|Simpan gagal|Toast galat "Belum kesimpan" + Coba lagi|
|Kembali dengan ubahan|"Buang template ini?" / "Buang perubahan ini?"|
|360 dp huruf 1,3|Dibuka dengan papan naik (gambar -k); isi digulir = papan turun (04)|

## Aksesibilitas
Tombol catat: "Catat Warung Bu Sri". Baris: "Warung Bu Sri, 28.000, GoPay, edit". customActions: Catat, Edit, Urutkan, Hapus.

## Data
Ada semua di TransactionTemplateEntity (title, type, amount, accountId, toAccountId, toAmount, categoryId, description, orderNum). Tidak ada kolom baru.
- Tanpa jumlah = `amount 0.0`, `toAmount null`. `RecordResult.NeedsAmount` (amount 0, akunnya ada; sudah dibuat di tahap 1): layar membuka `EditTransactionScreen(null, type, templateId = id)`. Daftar memuat ulang pada `TransactionsChange`, `AccountChange`, `CategoryChange`.
- Baru disimpan lewat `TemplatesUseCase.add`. Sama persis = aturannya (tanpa id dan orderNum; nama dan catatan kosong = null, `toAmount` null kecuali dua mata uang); untuk Edit dibandingkan di ViewModel dengan `findAll()`, dirinya dikecualikan.
- Simpan dengan toast gagal: `write` di ViewModel sekarang tidak menangkap galat; tangkap seperti `saveAsTemplate`.
- "Udah jadi template, tanpa biaya admin" dan lembar Template di form: layar/transaksi-baru.md (kunci teksnya `k3_template_*` di sini). Hapus akun ikut menghapus templatenya (popup akun).

## Beres kalau
1. Ketuk + dua kali cepat: satu transaksi, saldo turun sekali; Batalin mengembalikan.
2. Template tanpa jumlah: ketuk + membuka Transaksi baru dengan nama, kategori, akun terisi.
3. Transfer BCA ke akun USD 100.000 jadi 6,00; jumlah jadi 200.000: Diterima 12,00.
4. Urutan baru sama di menu + Template, form, dan widget.
5. Baris panjang "Isi saldo GoPay" 360 dp 1,3x: + tidak bergeser dari letak baris lain.
