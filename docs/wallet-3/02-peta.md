# Peta navigasi: daftar tunggal semua layar
Nama Screen, parameter, bentuk, tujuan +, dan jenis panel HANYA dari sini. Spec: `layar/<nama>.md`.
- Bentuk: **dock** = dock dan +; **+** = hanya +; **polos** = tanpa keduanya. **form** = polos, `rises = true` (Rise), DraftGuard.
- Tab: B Beranda, I Insight, L Lainnya = tab yang menyala dan tujuan Kembali kalau tidak ada riwayat. Semua selain akar punya Kembali.
- Panel (tablet, 07): D daftar, R rincian, G dialog, P penuh.
- Screen: tanpa tanda = sudah ada di 2.0. **BARU** = tambah. "+ x" = parameter baru, semua punya bawaan.

| S.id | Judul bilah | Tab, bentuk | + | Panel | Screen | Spec |
|---|---|---|---|---|---|---|
| beranda, kosong | periode | B akar, dock | Pengeluaran | D | MainScreen tab HOME | beranda |
| analisis | periode | I akar, dock | Pengeluaran | D | MainScreen ANALYSIS, Kategori | insight-kategori |
| tren | periode | I akar, dock | Pengeluaran | D | MainScreen ANALYSIS, Tren | tren |
| laporan | periode | I akar, dock | Pengeluaran | D | MainScreen ANALYSIS, Laporan | laporan, filter-export |
| lainnya | Lainnya | L akar, dock | Pengeluaran | D | MainScreen tab MORE | lainnya |
| akun | Akun | B dock | Akun baru | D | AccountsScreen | akun |
| (kunci akun) | nama akun, periode | B + | Pengeluaran, akun ini | R | TransactionsScreen(accountId) | satu-akun |
| akunedit | Akun baru / Edit akun | B form | - | G | **BARU** EditAccountScreen(accountId: UUID?) | akun-edit |
| saldo | bulan | B polos | - | R | **BARU** BalanceForecastScreen(month: YearMonth? = null) | saldo |
| katakun | periode | B + | Pengeluaran (INCOME: Pemasukan), akun ini | R | PieChartStatisticScreen(type, accountList, filterExcluded = false, treatTransfersAsIncomeExpense) | kategori-akun |
| bulan | bulan | B polos | - | R | **BARU** MonthSummaryScreen(month: YearMonth? = null): null = periode bersama | bulan |
| hari | tanggal | hanya panel kanan tablet | - | R | **BARU** DayScreen(from: LocalDate, to: LocalDate = from) | ../07-tablet |
| cari | kotak cari | B polos | - | D | SearchScreen | cari |
| tambah | Transaksi baru | B form | - | G | EditTransactionScreen(null, type, accountId, categoryId + toAccountId, amount, templateId, copyOf) | transaksi-baru |
| transaksi | tipe | B polos | - | R | EditTransactionScreen(id, type) | transaksi |
| langganan | Langganan | L dock | Langganan baru | D | PlannedPaymentsScreen | langganan |
| jadwal | Semua jadwal | L polos | - | D | **BARU** AllSchedulesScreen | semua-jadwal |
| sub | Langganan / Pemasukan / Sekali bayar | L polos | - | R | EditPlannedScreen(id, type, title, categoryId): dua yang terakhir untuk ubin dan nama selama memuat | satu-langganan |
| subbaru | Langganan baru | L form | - | G | EditPlannedScreen(null, type, amount, accountId, categoryId, title, description + intervalN, intervalType, oneTime, startDate, tagIds, fromEntry) | langganan-baru |
| anggaran | Budget | L dock | Budget baru | D | BudgetScreen | budget |
| anggaransatu | nama | L polos | - | R | **BARU** BudgetDetailsScreen(budgetId: UUID) | satu-budget |
| anggaranbaru | Budget baru | L form | - | G | **BARU** NewBudgetScreen | budget-baru |
| target | Goals | L dock | Goal baru | D | SavingsGoalsScreen | goals |
| targetsatu | nama | L polos | - | R | **BARU** SavingsGoalDetailsScreen(goalId: UUID) | satu-goal |
| targetbaru | Goal baru | L form | - | G | **BARU** NewSavingsGoalScreen | goal-baru |
| pinjaman | Utang | L dock | Utang baru, tipe sisi yang terbuka (`PageAdd`) | D | LoansScreen | utang |
| pinjamansatu | Aku pinjemin / Aku ngutang | L polos | - | R | LoanDetailsScreen(loanId + type: LoanType? = null, judul selama memuat) | satu-utang |
| pinjamanbaru | Utang baru | L form | - | G | **BARU** EditLoanScreen(type: LoanType) | utang-baru |
| pinjamancatat | nama orang | L form | - | G | **BARU** EditLoanRecordScreen(loanId: UUID, recordId: UUID?, initial: Boolean) | utang-baru |
| aturkat | Kategori | L dock | Kategori baru, tipe yang terbuka (`PageAdd`) | D | CategoriesScreen | atur-kategori |
| katsatu | periode | L + | tipe dan kategori ini; Transfer: Transfer; Tanpa kategori: Pengeluaran | R | TransactionsScreen(categoryId, unspecifiedCategory, transactionType, accountIdFilterList, transactions) | satu-kategori |
| katbaru | Kategori baru / Edit kategori | L form | - | G | **BARU** EditCategoryScreen(categoryId: UUID?, type: TransactionType, name: String?) | satu-kategori |
| template | Template | L dock | Template baru | R | TemplatesScreen | template |
| templatebaru | Template baru / Edit template | L form | - | G | **BARU** EditTemplateScreen(templateId: UUID?, fromTransactionId: UUID?) | template |
| kurs | Kurs | L dock | lembar Tambah mata uang (`PageAdd`) | R | ExchangeRatesScreen | kurs |
| impor, imporcara, imporcek, imporhasil | Import data | L polos | - | R | ImportScreen(launchedFromOnboarding, restoreBackup), langkah di state-nya; CSVScreen dihapus | import, backup |
| pengaturan | Setting | L dock | Pengeluaran | D | SettingsScreen | setting |
| fitur | Fitur ekstra | L polos | - | R | FeaturesScreen | setting |
| notif | Notifikasi | L polos | - | R | **BARU** NotificationsScreen | notifikasi |
| autobackup | Auto backup | L polos | - | R | **BARU** AutoBackupScreen | backup |
| applock | App lock | L polos | - | R | **BARU** AppLockScreen(step: AppLockStep = Settings): Settings, TurnOff, OldPin, NewPin (selain Settings: Push, panel P) | app-lock |
| tentang | Tentang | L polos | - | R | **BARU** AboutScreen | tentang |
| lisensi | Lisensi | L polos | - | R | AttributionsScreen | tentang |
| buka | tanpa | polos, tanpa tab | - | P | OnboardingScreen(+ start: IntroStart = First): First, Accounts, ViewOnly | intro |
| setuju | Sebelum mulai | polos, tanpa tab | - | P | DisclaimerScreen(+ next: AfterAgree = Existing): Existing, Start, Import, Restore, ViewOnly | intro |
| kunci | tanpa | di atas segalanya | - | P | bukan Screen: LockScreen.kt di RootActivity | app-lock |
| terakhir, luar* | - | di luar aplikasi | - | - | recents, widget, notifikasi | app-lock, widget, notifikasi-sistem |

## Memasang
- Tiap Screen baru (`isLegacy = false`, tanpa kecuali): Screens.kt, IvyNavGraph.kt, `floatingOn` (WalletFrame.kt). `Floating` jadi jenis dock / + / polos dengan `add` (tujuan +). `KitPlace` tiap Screen (kolom Tab, `insightPage`) dihitung feature/main dan dikirim: `NavigationRoot(navigation, place = { screen -> ... })`. `canAdd` 2.0 dihapus: TransactionsScreen selalu punya +.
- `data object` yang mendapat parameter jadi `data class`; pemakai lama menulis `()`.
- **Pintu**: tulis navigasi ke Screen yang benar sejak awal. Selama layarnya belum jadi, Screen itu berisi KitPage dengan judulnya saja.
- **+ yang bergantung isi halaman**: halamannya memanggil `PageAdd { ... }` (kit/frame); mengalahkan `add` selama halaman itu tampil. Lainnya dari kolom + lewat WalletFrame.
- **Panel**: `Screen` ditambah `val pane: PaneRole`, diisi sejak awal menurut kolom Panel. Di shared/ui/navigation: `enum class PaneRole { List, Detail, Dialog, Full }` = D, R, G, P; bawaan Detail. EditTransactionScreen dan EditPlannedScreen: id null = Dialog, ada id = Detail. AppLockScreen: Settings Detail, lainnya Full.
- **Navigation.kt, ditambah**: `back(result: Any? = null)`; `takeResult(): Any?` (sekali baca; `navigateTo` dan `back` berikutnya membuang yang belum dibaca); `forget { screen -> Boolean }` = buang dari tumpukan, dipanggil sebelum `back()` saat barangnya dihapus; `backTo(screen, drop: (Screen) -> Boolean = { false })` = buang yang cocok `drop`, taruh `screen` di puncak tumpukan kalau belum di sana, lalu `back()` (form Sink, lainnya Pop).
- **Hasil balik** (`Picked.kt`, shared/ui/navigation): `sealed interface Picked { data class Account(val id: UUID); data class Category(val id: UUID) }`, keduanya turunan `Picked`. Form yang dibuka dari lembar pemilih (akunedit, katbaru) memanggil `nav.back(result = Picked.Account(id))` atau `Picked.Category(id)`; layar asal membacanya sekali saat tampil lagi (`nav.takeResult()`), lalu memilihnya. Batal = tanpa hasil, isian tetap. Lembar yang harus terbuka lagi (Nabung) = state layar asal (`rememberSaveable`), bukan hasil.
- **Umur ViewModel** (Kerangka, `NavigationRoot.kt`, mengganti cara 2.0 yang membuangnya begitu halaman lain ditumpuk): tiap entri `isLegacy = false` punya `ViewModelStore` sendiri, disimpan menurut `entry.id` di satu ViewModel milik activity. Tetap hidup selama entrinya di tumpukan, juga saat HP diputar; dibuang begitu entrinya keluar dari tumpukan (`back`, `forget`, `backTo`, `resetBackStack`) dan sudah tidak tampil. Jadi pulang ke halaman mana pun isinya langsung ada, tanpa Skeleton, lalu disegarkan di tempat. Screen 2.0 tetap `isLegacy = true`: satu ViewModel per kelas di activity.
- **Proses mati**: tumpukan tidak dipulihkan, aplikasi mulai di Beranda dan + membuka form kosong, seperti 2.0. Isian hanya bertahan saat layar diputar dan saat pergi ke halaman lain lalu pulang.
- Tipe: `amount: Double?`, `intervalN: Int?`, `intervalType: IntervalType?`, `oneTime: Boolean?`, `startDate: LocalDate?`, `tagIds: List<UUID>`, `fromEntry: Boolean`; id = `UUID?`. `copyOf`, `templateId`, `fromTransactionId`: ViewModel tujuan membaca datanya dan menyalin ke isian tanpa menautkan.

## Kunci SharedFly (gerak: 02-kerangka.md)
| Kunci | Benda | Antara |
|---|---|---|
| `cd-<akun>` | AccountCard | Beranda, Akun, satu akun. Isi lama memudar .22 s, tinggi terbuka dari atas. Saku dompet: 05a. Ubin transaksi TIDAK ikut |
| `tx-<id>` | Ubin transaksi | daftar mana pun, detail transaksi |
| `heroKey(label, amount, currency)` | BigNumber | Beranda, Akun (total sama) |
| `cal` | Ubin kalender | Beranda atau Lainnya, Langganan |
| `sub-<id>` | Ubin langganan | Beranda, Langganan, Semua jadwal, Saldo, satu langganan |
| `kt-<id kategori>`, `kt-none` (Tanpa kategori), `kt-transfer` | Ubin | Kategori Insight, Kategori satu akun, atau Atur kategori, satu kategori |
| `ag-`, `tg-`, `pj-<id>` | Amplop, toples, tiket | daftar, satu |
