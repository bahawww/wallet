# Wallet 3.0, mulai di sini
Paket ini memuat tampilan baru aplikasi Wallet: ukuran, teks, ikon, gambar, dan sebagian kode. Tugas sesi koding: mengganti UI 2.0 dengan ini di repo `wallet`. Tidak ada yang perlu dirancang lagi.

## Mengambil paket
Paket ini artifact privat. Tautannya dikirim Bahar di pesan pertama; tanpa itu tanya dia, jangan menebak. Tautan itu tidak ditulis di repo.
1. Panggil alat berkas artifact (`read_file`) dengan tautan itu dan `paths`: `alat/ambil.py`, `bundel/{kode,aset,spec-1,spec-2,wajib}.txt`, `bundel/biner.tsv` (3,4 MB, sekali panggil). Hasilnya jadi berkas; isinya tidak perlu dibaca.
2. Taruh di `docs/wallet-3/` dengan jalur yang sama, lalu di sana `python3 alat/ambil.py`: memeriksa, lalu membongkar semuanya.
3. Gambar (758 berkas, 49 MB) tidak di-commit. Per spec satu berkas: `bundel-gambar/<nama spec>.txt`, contoh `bundel-gambar/beranda.txt`, `bundel-gambar/02-kerangka.txt` (yang besar: `-1`, `-2`). Ambil hanya untuk spec yang sedang dikerjakan, satu berkas sekali panggil, taruh, jalankan `ambil.py` lagi; berkas `.txt`-nya boleh dihapus sesudahnya. Dikerjakan pemimpin sebelum pekerjanya mulai.
Mesin baru: ulangi 1 dan 2 (`bundel/`, `bundel-gambar/`, `kode/`, `aset/`, `gambar/`, `catatan/` tidak di-commit).

## Urutan baca
- Pemimpin: berkas ini, `RENCANA.md`, `PEDOMAN.md`, `kode/README.md`. Spec layar tidak. Usaha model sedang, paling banyak 4 pekerja.
- Pekerja: hanya Bekal dan kolom Muat barisnya di RENCANA, kira-kira 45 KB. Satu bagian saja, beri fungsi ini di tiap tugas:
  `b(){ f=docs/wallet-3/$1; shift; [ -f $f.md ] && f=$f.md || f=$(ls $f*.md); awk -v k="$*" 'BEGIN{n=split(k,w," ");p=!n;for(i in w)if(w[i]=="kepala")p=1} n&&/^## /{p=0;for(i in w)if(index($0,w[i]))p=1} p' $f; }`
  Contoh `b 04- Keypad MissingField`, `b 08 10.`, `b layar/akun`. "kepala" = isi sebelum bagian pertama.
- Jangan dibuka: `catatan/` (kecuali `grep <nama gambar> docs/wallet-3/catatan/*-gambar.tsv` = keadaan gambar itu), `KitFixtureHistory.kt`, `aset/drawable`, `KitIcons.kt`, kode benda (salin saja).

## Selalu berlaku
`PEDOMAN.md`: urutan kebenaran, aturan rupa, gerbang a sampai e. Yang tidak ada di spec ditulis di `TANYA.md`, tidak dikarang.

## Jangan disentuh
- Data pengguna: tidak ada tabel atau kolom selain di `08-data.md`; tidak ada data yang dihapus saat naik versi.
- Format backup: backup 2.0 dan yang lebih lama harus tetap terbaca. Kunci baru selalu punya bawaan.
- `applicationId` com.wallet.louvre, tanda tangan, tag dan rilis 2.0, cabang `main` (sampai Bahar bilang rilis).
- Bahasa selain Indonesia dan Inggris: teks lama tetap, daftar pilihan tetap.
- ViewModel, usecase, dan DAO 2.0 di luar yang disebut 08 dan bagian "Data".

## Layar
Spec: `layar/<nama>.md`, angka = KB. Modul `feature/`, kecuali ditulis lain. Berkas = UI 2.0 yang diganti; BARU = Screen baru. M = `temp/legacy-code/.../legacy/legacy/ui/theme/modal`.
|Spec|KB|Modul: berkas 2.0|Tahap|
|---|---|---|---|
|beranda|10|home: HomeTab, HomePanel, HomeBar, PanelScroll|3a|
|cari|6|search: SearchScreen|3a|
|akun|7|accounts: AccountsScreen, AccountsCards, AccountsSheets|3a|
|akun-edit|8|accounts: BARU, dari M/edit/AccountModal|3a|
|saldo|5|accounts: BARU, dari AccountsSheets|3a|
|satu-akun|6|transactions: TransactionsScreen, Header, Bar (akun)|3b|
|transaksi-baru|13|edit-transaction: EntryInput, EntrySheets, EditTransactionScreen|3a|
|transaksi|11|edit-transaction: EntryDetail|3b|
|laporan|10|reports: ReportPage, ActiveFilters|3b|
|filter-export|14|reports: FilterSheet; jadinya di kit/filter|3a|
|insight-kategori|9|piechart: CategoriesPage, CategoryStrip, ChartTone; analysis: AnalysisPages|3b|
|kategori-akun|4|piechart: PieChartStatisticScreen|3b|
|tren|10|trends: TrendsPage, SpendingSection, MonthCards, ChartLines, ChartAxis|3b|
|bulan|4|trends: BARU|3b|
|langganan|9|planned-payments: list/ (3 berkas UI)|3b|
|semua-jadwal|4|planned-payments: BARU|3b|
|satu-langganan|10|planned-payments: edit/EditPlannedScreen, RecurringRule|3b|
|langganan-baru|5|planned-payments: edit/EditPlannedScreen (id null)|3b|
|budget|8|budgets: BudgetScreen, ProgressBar|4a|
|budget-baru, satu-budget|3, 6|budgets: BARU, dari BudgetModal|4a|
|goals|5|savings-goals: SavingsGoalsScreen, ProgressBar, GoalColors|4a|
|goal-baru, satu-goal|3, 8|savings-goals: BARU, dari SavingsGoalModal|4a|
|utang|7|loans: loan/LoansScreen, ProgressBar|4a|
|satu-utang|8|loans: loandetails/LoanDetailsScreen|4a|
|utang-baru|8|loans: 2 BARU, dari M/LoanModal, LoanRecordModal|4a|
|atur-kategori|6|categories: CategoriesScreen, CategoryGroups|4a|
|satu-kategori|8|transactions (cabang kategori); categories: BARU, dari M/edit/CategoryModal|3b, 4a|
|template|7|templates: TemplatesScreen, TemplateModal + BARU|4a|
|kurs|7|exchange-rates: ExchangeRatesScreen, RateItem, AddRateModal|4b|
|import|14|import-data: csvimport/ImportScreen, flow/, csv/CSVScreen|4b|
|lainnya|3|settings: MoreTab, MenuIcon|4b|
|setting|10|settings: SettingsScreen; features: FeaturesScreen, FeatureText|4b|
|backup|7|settings: AutoBackupRows + BARU|4b|
|notifikasi|4|settings: BARU|4b|
|tentang|4|settings: BARU; attributions: AttributionsScreen|4b|
|app-lock|9|app: ui/applocked/AppLockedScreen + BARU|4b|
|intro|11|onboarding: semua UI; disclaimer: DisclaimerScreen|4b|
|widget|14|widget/: balance, add-transaction, templates|5|
|notifikasi-sistem|7|legacy-code: notification/, android/notification/; app: PaymentTileService, shortcuts.xml|5|
|../07-tablet|17|main; shared/ui/navigation; kit/frame|6|
