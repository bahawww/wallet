# Data dan hitungan
Kalau spec layar berbeda, berkas ini yang benar. `kode/data/` sudah diuji dan dipasang `pasang.sh data`.
Istilah: `core` = shared/data/core, `domain` = shared/domain, `legacy` = temp/legacy-code, U = mata uang utama.

## 1. Migrasi 133 ke 134
`Migration133to134_Wallet3.kt`. Daftarkan di `IvyRoomDatabase.migrations()`, naikkan `version = 134`, commit `134.json` yang dibuat build.
|Tabel|Ubahan|Data lama|
|---|---|---|
|savings_goals|dibuat ulang; kunci dari `accountId` jadi `id TEXT`; `saved REAL` null; `orderNum INTEGER NOT NULL DEFAULT 0`|id = accountId, saved null, orderNum 0, diisi `fillOldGoals`|
|loans|`installments INTEGER NOT NULL DEFAULT 1`, `dueMonth INTEGER`, `dueDay INTEGER`|1, null, null = tanpa jatuh tempo|
|categories|`type TEXT` null|null = ditebak (butir 4)|
Tidak ada kolom lain.
- `SavingsGoalEntity.kt`: ganti seluruhnya. `id` harus tetap sesudah `accountId`.
- `LoanEntity`: 3 medan di `Potongan134.txt`, sama di legacy `Loan` (+ `toEntity`), `toLegacyDomain`, `CreateLoanData`. dueMonth = tahun x 12 + bulan - 1 kupon PERTAMA; dueDay 1-31, tidak dipotong.
- `CategoryEntity`: `type` di `Potongan134.txt`. `Category` (data.model), sesudah orderNum: `val type: TransactionType? = null` (`com.ivy.base.model`). `CategoryMapper` DUA arah, legacy `Category` + `CategoryExt`, `CreateCategoryData`. Terlupa satu = tipe hilang tiap simpan.
- Kategori yang dibuat aplikasi: biaya admin dan "Utang" EXPENSE, intro menurut intro.md (hanya Gaji INCOME), import null.

**DAO**: salin dari `Potongan134.txt`: `typeCounts`, `updateUnpaid`, `findStopped`, `findAnyById`, `deleteById` goal, `deleteByLoanId`; urutan goal; `saveMissingColor` dihapus (juga satu panggilannya di `SavingsGoalsViewModel.items`; warna tetap dihitung, tidak disimpan); `deletedByAccountId` jadwal jadi DELETE. Fake*Dao ikut.

## 2. Saldo awal
Transaksi biasa ber-id tetap `openingId(akun)` (UUID versi 8, `OpeningBalance.kt`): judul = parameter dari pemanggil (`k3_account_opening`; domain tidak melihat teks), tanpa kategori, `dateTime` saat dibuat, INCOME kalau plus, EXPENSE kalau minus, 0 = barisnya dihapus.
**Hanya dihitung di saldo**, saldo hari mana pun. Tidak ada di daftar, cari, jumlah, CSV, PDF, saran nama, "sudah ada transaksi", awal periode "Semua". Disaring di sini saja:
- `TransactionDao`: tambah `AND substr(id, 15, 1) <> '8'` pada `findAll_LIMIT_1`, `findAllBetween`, `findAllByCategory`, `findAllBy...AndBetween` untuk kategori dan tanpa kategori, `countHappenedTransactions`, semua `...TitleMatchingPattern...`.
- `TransactionRepository.findAll()` membuang `id.isOpening`. Baru: `findAllWithOpening()`, hanya untuk saldo: TrendsViewModel, `balances` di Transaksi baru, AccountBalanceUseCase.
- `AccTrnsAct.Input` + `withOpening = false`; hanya CalcAccBalanceAct mengirim true.
- `TrendsCalculator`: masuk ke `change[0]` saja, bukan income, expense, atau `first`.
- `SmartTitleSuggestionsLogic.extractUniqueTitles`: buang `isOpening`, di sebelah `looksLikeFeeId`.
- Tetap utuh: `TransactionDao.findAll`, `findAllByAccount`, `findById`.

`OpeningBalanceUseCase` (domain; rumus di `OpeningRules.kt`):
|Fungsi|Aturan|
|---|---|
|`setBalance(account: Account, target: BigDecimal, title: NotBlankTrimmedString)`|`openingFor` lalu `openingTransaction`: simpan, null = hapus barisnya; lalu buang id dari `accounts_without_balance`|
|`add(account, delta, title)`|saldo awal lama + delta|
`setBalance`: Akun baru, "Isi saldo", intro, ganti mata uang akun. `add`: hapus akun. Mengubah Saldo akun yang sudah ada BUKAN ini, tetapi transaksi biasa "Penyesuaian saldo" (`adjustBalance`).

## 3. Aturan uang (`MoneyRules.kt`)
|Nama|Aturan|
|---|---|
|Pengeluaran, Pemasukan|`entries()` lalu `expense(range)` / `income(range)`: sudah dibayar, bukan saldo awal, tanggalnya <= hari ini, bukan transfer, **SEMUA akun** (juga di luar total), dikurs ke U dengan kurs terakhir, tanpa kurs = 0, barisnya tetap tampil|
|Filter Insight|`InsightFilter(categories, accounts)`: kosong = semua; null = Tanpa kategori. Akun terpilih dihitung walau di luar total|
|Total saldo|akun `includeInBalance`, x kurs, tanpa kurs dilewati; aplikasi baru: hanya akun yang sudah diisi|
|Saldo akhir hari|`balanceAt()` = saldo sekarang - efek sesudah hari itu, transfer per sisi|
|Biasanya|`usualSpending()`: rata-rata kumulatif dari paling banyak 3 bulan tepat sebelumnya yang sudah selesai DAN punya transaksi (dilihat sebelum filter, transfer ikut). Hanya mode bulan. Beranda: hari ke-n = hari yang sudah jalan. null = tidak tampil|
|Pembanding Kategori|`PeriodRules.comparison(bulan, hari ini)`|
|Tagihan|`dueDate` ada, `dateTime` null, tidak di-skip. Telat = tanggal < hari ini. Dikurs hari ini|
|Utang|`loanSum()`, `couponDate()` di `LoanRules.kt`; `v = convertedAmount ?: amount`, urut waktu|
- "Hari ini" sampai 23.59: ganti `to` di `ClosedTimeRange.allTimeIvy` dan `happened` di TrendsCalculator jadi akhir hari ini, supaya saldo dan pengeluaran cocok.
- BigDecimal, dibulatkan hanya saat ditampilkan. "Sekarang" dari TimeProvider.
- Muat ulang: tiap ViewModel yang menampilkan uang memuat lagi di tempat, tanpa Skeleton, saat tampil dan tiap `DataObserver.writeEvents`; Kategori dan Tren juga saat `InsightFilterStore` berganti.

|Layar|Akun yang dihitung|Rentang|
|---|---|---|
|Beranda, Kategori, Tren, Atur kategori, satu kategori, Ringkasan bulan, PeriodSheet, widget|semua (atau filter)|periode bersama; widget dan PeriodSheet bulan|
|Laporan, CSV, PDF|semua (atau `ReportFilter`)|periode Laporan; "Hitung transfer" di laporan.md|
|Budget|semua, `accountIdsSerialized` lama dihormati|periode budget yang jalan|
|Satu akun|akun itu; transfer ikut kalau `transfers_as_inc_exp`|periode bersama|
|Harus dibayar|semua|layarnya|
|Bisa dipakai (Akun), Saldo per bulan, garis saldo Tren|dalam total|layarnya|

2.0 yang harus diganti ke semua akun: CalcIncomeExpenseAct (widget; tahap 1), dan bersama layarnya: HomeViewModel (`accountsInBalance`), TrendsViewModel dan TrendsCalculator (`includeInBalance` tetap hanya untuk saldo), PieChartAct `usableAccounts`. `Spending.kt` dan ujinya dibuang pekerja Beranda.

**Periode** (`PeriodRules.kt`, tabel di 04b). Awal bulan s 1-31: nama bulan = bulan dengan hari terbanyak, jadi s 16-31 mulai di bulan sebelumnya. `TimePeriod` dan backup tetap menyimpan bulan MULAI: ubah dengan `shown()` / `stored()`. `BudgetCalendar`, `TimePeriod.toRange`: tetap, kecuali `lastNRange`: `lastDays/lastWeeks/lastMonths`, dari 00.00 sampai akhir hari ini. Nama bulan di Budget, Laporan, notifikasi, widget lewat `monthOf()`.

## 4. Usecase
Di domain kecuali disebut lain. CancellationException selalu diteruskan. Yang menulis transaksi, akun, atau jadwal (juga `OpeningBalanceUseCase`, `adjustBalance`) diakhiri `dataObserver.post(TransactionsChange)`: repository transaksi tidak mengirimnya. "tx" = satu `DatabaseTransaction`; di dalamnya hanya DAO dan `TransactionRepository` (yang lain, juga `PlannedPaymentsGenerator`, punya kunci sendiri dan bisa macet). Akun yang ditulis di dalam tx: sesudahnya `invalidateMemo()` dan `post(AllDataChange)`.
|Nama|Aturan|Dipakai|
|---|---|---|
|`UpgradeToWallet3()`|butir 5|`RootViewModel`, saat aplikasi dibuka, sebelum layar|
|`GoalsUseCase.fillOldGoals()`|goal `saved` null, urut nama: saved = saldo akun hari ini (`findAllWithOpening()` yang `settled` dan tanggalnya <= hari ini, `effectOn`) dibatasi 0..amount; orderNum 0 = maks + 1. Sekali per goal|sebelum Goals tampil|
|`CategoryTypesUseCase(): Map<CategoryId, TransactionType>`|`type`; null: income > expense = INCOME, selain itu EXPENSE. Tidak ditulis; tertulis saat disimpan dari form|deret kategori, CategorySheet, atur kategori, budget|
|`AccountOrder.sorted(accounts, balances: Map<AccountId, BigDecimal>?, newApp: Boolean)`|Dari depan ke belakang. `accounts_own_order` true: orderNum naik; false: saldo U turun, sama = orderNum naik. `newApp` (beranda.md): orderNum turun, tanpa saldo. `balances` null (belum dihitung): urutan `accounts_last_order`, yang tidak ada di sana paling belakang menurut orderNum; ada: `accounts_last_order` ditulis ulang|Beranda, Akun, AccountSheet, filter, widget|
|`AccountOrder.wallet(sorted: List<Account>, balances): WalletCards(shown, rest)`|akun dompet Beranda, depan ke belakang. Lebih dari 4: `shown` = tiga saldo terbesar dalam urutan `sorted`, `rest` = kartu "Lainnya"; `balances` null: tiga pertama di `accounts_last_order`; `walletCards` di `AccountRules.kt` (jadi)|Beranda|
|`ChangeAccountCurrencyUseCase(account, new, rate, balance, title)`|tx: transfer dan template transfer dari/ke akun ini dengan `toAmount` null, dan catatan utang yang dibayar dari akun ini dengan `convertedAmount` null, diisi `amount` dulu (sisa utang di akun lain tidak boleh berubah); lalu x kurs, bulat ke `currencyDecimals(new)`: `amount` transaksi, jadwal, aturan, template akun ini; `toAmount` transfer dan template masuk; `amount` dan `saved` goal; `amount` catatan itu. Utang yang menempel di akun ini: `movedLoan()` (`LoanRules.kt`, jadi), hasilnya ke `loan.amount`, transaksi awalnya, dan `convertedAmount` semua catatannya. Lalu `currency`, lalu `setBalance(balance)`. Tanpa kurs: hanya kode|Edit akun|
|`DeleteAccountUseCase(id)` (legacy)|tx: tiap transfer dari/ke akun ini, efeknya di akun lawan masuk `OpeningBalance.add`; lalu isi `deleteAccount` 2.0; buang `account_type_<id>` dan idnya di `accounts_without_balance`|Edit akun|
|`LogoutLogic.logout()` (legacy, 2.0)|sesudah `removeAll()` tulis `wallet3_ready` = true: seperti pemasangan baru, `notif_*` tetap false|Setting|
|`PlannedPaymentsGenerator.generate(rule, fresh = false)`, `occurrences()` jadi public|satu-langganan.md; kejadian di luar 72 dihitung di memori, tidak disimpan|satu langganan, Langganan, Saldo|
|`PlannedPaymentsLogic.stop / resume / delete`|stop: `isDeleted = 1` + `deleteUnpaid`. aturan sekali: sama dengan delete. delete: hapus aturan, `deleteUnpaid`, tag aturan; yang sudah dibayar tetap|stop dan delete lewat `BillsUseCase` (butir 10); resume: satu langganan|
|`NextPlannedPayment(): Expense?`|tagihan keluar terdekat >= hari ini|Beranda, Lainnya|
|`SortedCategoriesAct(type: TransactionType?)` (legacy)|kategori menurut `SortOrder` pengguna, aturan tiap urutan: atur-kategori.md; Terbesar dan Paling sering dihitung di `ivyContext.selectedPeriod`; null = pengeluaran lalu pemasukan|deret Transaksi baru, CategorySheet, atur kategori, cari, filter|
|`InsightFilterStore` @Singleton|`StateFlow<InsightFilter>`, memori saja, buang id yang sudah dihapus|Kategori, Tren|
Aturannya di layarnya: `CSVImporterV2` + `fixedAccountId`, `ImportUndo` (import); `BackupDataUseCase.readBackup / restore / undoRestore` (backup); `ChangeBaseCurrency(new)` (setting; kurs lama ke baru belum ada = hanya kodenya; `AllDataChange`); `RecordResult.NeedsAmount` = amount 0 dan semua akunnya ada, diperiksa sebelum ketukan ganda dicatat, tidak menulis apa pun (template, widget); `SortOrder` + `FREQUENT(4)` (atur-kategori).

## 5. Kunci simpanan
SharedPrefs, ditulis pemimpin, juga `fun flow(key: String, default: Boolean): Flow<Boolean>` (`callbackFlow` atas `OnSharedPreferenceChangeListener`; nilai sekarang dulu, kunci null = baca lagi). B = ikut backup.
|Kunci|Tipe, bawaan|B|Isi|
|---|---|---|---|
|`wallet3_ready`|Boolean, false|-|di bawah|
|`accounts_own_order`|Boolean, false|B|urutan geser sendiri|
|`accounts_without_balance`|String, ""|-|id, koma|
|`accounts_last_order`|String, ""|-|id, koma, saldo U terbesar dulu, dari hitungan terakhir|
|`account_type_<id>`|String, tidak ada|-|hanya kalau ikon akun dipilih sendiri|
|`intro_pick_pending`|Boolean, false|-|intro.md|
|`recent_searches`|String JSON, "[]"|-|cari.md|
|`notif_daily`, `notif_bills`, `notif_budget`, `notif_backup`|Boolean, false|B|empat sakelar|
|`notif_daily_minute`|Int, 1200|B|menit sejak 00.00|
|`notif_asked`|Boolean, false|-|notifikasi.md|
|`rates_list`|String, ""|B|kode, koma; kosong = isi awal kurs.md|
|`rates_selected`, `rates_date`|String, ""|-|kode terpilih; yyyy-MM-dd|
|`last_backup_at`|Long, 0|-|backup.md|
|`app_lock_pin`, `app_lock_biometric`, `app_lock_after_seconds`|String ""; Boolean true; Int 60|-|app-lock.md|
|`app_lock_wrong_count`, `app_lock_wait_until`, `app_lock_boot`|Int 0; Long 0; Int -1|-|app-lock.md|
|`hide_income`, `start_date_of_month` (2.0)|tetap|B baru|2.0 lupa memasukkannya|
DataStore: BARU `compact_account_ui` false; `search_categories` bawaan jadi false. Diabaikan: `hide_zero_decimals_of_idr`, `amoled_dark_mode`.

**`UpgradeToWallet3`**, sekali kalau `wallet3_ready` false, lalu true:
1. `onboarding_completed` ada: keempat `notif_*` = `show_notifications` (bawaan true). Pemasangan baru: semua false.
2. `hide_total_balance` true: `hide_current_balance` = true, kunci lama = false.
3. `last_backup_at` = `auto_backup_last_success` kalau ada.
4. `sort_categories_ascending` true dan `categorySortOrder` belum ada: ALPHABETICAL. BALANCE_AMOUNT jadi EXPENSES (angka 3; 1 jadi 2: `SortOrder` ada di legacy).
Tiap `notif_*` berubah: tulis juga `show_notifications` = salah satu menyala. Worker bisa jalan sebelum aplikasi dibuka: selama `wallet3_ready` false ia memakai `show_notifications`, bukan `notif_*`.

## 6. Parameter Screen
Semuanya di 02-peta.md.

## 7. Backup
Format tetap: ZIP berisi satu `.json` UTF-16, `IvyWalletCompleteData`, field lama tidak berubah.
- **2.0 dibuka 3.0**: semua kolom baru punya bawaan di entity. Goal: id = accountId, lalu `fillOldGoals`. `notif_*` tidak ada: pakai `show_notifications`. Kunci lain yang tidak ada: tidak diubah.
- **3.0 dibuka 2.0**: `ignoreUnknownKeys` sudah nyala. Saldo benar; saldo awal tampil sebagai transaksi. Boleh hilang: tipe kategori, jatuh tempo, uang terkumpul, goal kedua di satu akun.
- `plannedPaymentRules` = `findAll() + findStopped()`.
- **Saldo awal saat balikin**: 2.0 mengganti id akun yang namanya sama. Sesudah itu beri tiap transaksi `isOpening` id `openingId(accountId)` yang baru, supaya tidak ada dua saldo awal. Yang dari backup menang.
- `importBackupFile`, `importJson` 2.0 tetap, isinya lewat `restore`.
- Balikin dua kali = hasil sama. Selesai balikin: `intro_pick_pending` false, `accounts_without_balance` kosong. PIN, `auto_backup_*`, `last_backup_at` tidak pernah masuk file.

## 8. Uji wajib
1. `Migration133to134Test`, `MoneyRulesTest`, `SharedRulesTest` (sudah dipasang). Uji 2.0 lolos, kecuali aturan yang diganti di sini.
2. Goal: `fillOldGoals` saldo 2 jt dari 6 jt = 33%, 8 jt dari 5 jt = 100%, saldo minus = 0; dua kali = sama.
3. Kategori: simpan lewat repository tidak menghilangkan `type`; tebakan 0 lawan 0 = EXPENSE.
4. Backup: berkas 2.0 terbaca (+ goal); 3.0 bolak-balik semua kolom baru dan aturan di-stop; balikin ke akun bernama sama = satu saldo awal; dua goal satu akun utuh.
5. Saldo awal: `setBalance(500)` lalu keluar 100 = saldo 400, Pemasukan 0, tidak ada di CSV; tanpa transaksi lain `HasTrnsAct` = false; `setBalance(0)` menghapus barisnya.
6. Akun di luar total: ikut Pengeluaran widget, tidak ikut Total (Beranda, Kategori, Tren: bersama layarnya).
7. Ganti mata uang akun: transaksi, transfer dua sisi, jadwal, template, goal, catatan utang; saldo akun lain tetap; galat di tengah = batal semua.
8. Hapus akun: saldo akun lawan sama sebelum dan sesudah.
9. Jadwal: `fresh`, stop lalu lanjut, Batalin; `updateUnpaid` tidak mengubah id.
10. `UpgradeToWallet3`: dari 2.0, pemasangan baru, dua kali.
11. Hapus lalu Batalin transaksi berbiaya, bertag, dan catatan utang, utang dengan 3 catatan, tagihan sekali bayar: semua baris kembali sama persis.
12. `LastNTimeRange` lawan tabel 04b.

## 9. Urutan dan pemilik
Tahap 1, BERURUTAN.
|No|Pekerja|Isi|Milik|
|---|---|---|---|
|1|Simpanan|butir 1 (entity, DAO, `Category`, mapper), 2 (DAO, repository), 5 (kolom B), 7; `readBackup / restore / undoRestore`; medan baru `ImportResult` (import.md); `rates_date` = tanggal dari server (`response.date`), ditulis `ExchangeRatesRepository.fetchEurExchangeRates`; ujinya `RemoveManualRateTest` dan androidTest `SyncExchangeRatesUseCaseTest` (shared/domain) ikut dibetulkan; `last_backup_at` ditulis `BackupDataUseCase.exportToFile` yang berhasil (bukan simpanan cacheDir)|shared/data/**, dua uji itu; feature/savings-goals: satu panggilan di `SavingsGoalsViewModel`, dan uji "a goal keeps the color it got when another goal is deleted" dihapus|
|2|Hitungan|semua yang di domain dari butir 2, 3, 4, 10; `RootScreen`; panggilan `UpgradeToWallet3`; cabang `NeedsAmount` = `NotRecorded` di dua `when` lama; kategori baru di `TransactionFeeUseCase` bertipe EXPENSE|shared/domain/**, app: RootActivity, RootViewModel; `TemplatesViewModel`, `TemplatesWidgetUpdater` (satu baris)|
|3|Akun, jadwal, kategori|medan `Category` legacy; `AccTrnsAct`, `CalcAccBalanceAct`, `CalcIncomeExpenseAct`, saran nama, "hari ini", periode; `DeleteAccountUseCase`, `adjustBalance`; `PlannedPaymentsGenerator`, `PlannedPaymentsLogic`; `CategoryCreator` (+ `type`, balik `Category?`, null = gagal); `SortOrder`, `SortedCategoriesAct`|temp/legacy-code, kecuali baris 4 dan 5 dan `AccountCreator.kt` (Akun, 3a); feature/categories: cabang `FREQUENT` di tiga `when` (CategoryGroups, CategoriesViewModel, CategoriesScreen; sama dengan DEFAULT) dan `sortOrderItems` tanpa FREQUENT sampai 4a|
|4|Utang dan Batalin|medan `Loan` legacy, `LoanCreator`, `LoanRecordCreator`, `loantrasactions/` (`SaveLoanUseCase` memakai `movedLoan()` dari `LoanRules.kt`); butir 10 di legacy|legacy: berkas Loan*, `loantrasactions/`, `domain/undo/` (baru), `CurrentBudgetsAct.kt`|
|5|Pengingat|`notif_*` di empat worker, jam pilihan, `requestNotificationPermission()` dihapus (notifikasi.md, Data)|legacy `notification/`, `backup/AutoBackupWorker.kt`; app RootActivity|
Sesudah tahap 1 pekerja layar hanya mengubah folder miliknya; butuh ubahan lain di `shared/` atau legacy: TANYA.md. ViewModel di `feature/` pindah ke aturan butir 3 bersama layarnya; sampai itu layar 2.0 memakai hitungan lama.

## 10. Fungsi bersama
Ada sejak tahap 1; layar hanya memanggil. "(jadi)" = kodenya sudah di paket.
|Tanda tangan|Letak|Aturan|
|---|---|---|
|`MoneyContextUseCase(): MoneyContext(today, base: AssetCode, decimals, knownCategories, dayOf, toBase)`|domain `money`|semua masukan `MoneyRules` dan `FilterRules`; kurs dibaca sekali, `toBase` null tanpa kurs; `decimals` = `currencyDecimals(base)` (`MoneyRules.kt`, jadi), dipakai semua pembulatan|
|`List<BudgetShare>.totals(): BudgetTotals(month, week)`, `.first?.left`|domain `money/BudgetRules.kt` (jadi)|angka besar Budget = saku Beranda; < 0 = Over|
|`CurrentBudgets.totals(): BudgetTotals`, `Budget.counts(expense: Expense): Boolean`|legacy `CurrentBudgetsAct.kt`|`CurrentBudgetsAct` 2.0 + di atas; `isForAll` = tanpa kategori; `counts` dipakai juga oleh `expensesByDay`|
|`MonthlySpendingUseCase(year: Int): MonthlySpending(firstYear: Int, months: Map<YearMonth, Double>)`|domain `usecase/transaction`|isi sel PeriodSheet: `entries()` setahun, `expenseByMonth` (`MoneyRules.kt`, jadi), semua akun tanpa filter; `firstYear` = tahun transaksi pertama (tanpa: tahun ini). Di IO|
|`TransactionFilter(range, types, categories, accounts, minAmount, maxAmount, words, withoutWords, tags, withoutTags)`, `InsightFilter.within(range)`, `List<Transaction>.matching(...)`|domain `money/FilterRules.kt` (jadi)|kosong = semua. `ReportFilter` 2.0: filter-export.md, Data|
|`FilterTransactions(filter, from: List<Transaction>? = null): List<Transaction>`|domain `usecase/transaction`|`matching` atas `findAll()`; `from` = daftar yang sudah dibaca. Termasuk yang belum dibayar: CSV memakai semuanya, layar dan PDF menyaring `happened`|
|`OpeningBalanceUseCase.setBalance(account, target, title)`|domain|"Isi saldo" di layar mana pun, `title` = `k3_account_opening` (butir 2); bukan `AccountCreator.editAccount`|
|`DeleteTransactionUseCase(id: UUID): UndoToken?`|legacy `domain/undo`|`plannedPaymentsLogic.skip` (biaya, tanda skip, notifikasi) + catatan utangnya (`loanRecordId`; 2.0 meninggalkannya); transaksi awal utang: utangnya tetap. null = sudah tidak ada|
|`DeleteLoanUseCase.loan(id)`, `.record(id): UndoToken?`|legacy `domain/undo`|catatan, transaksi, biaya, lalu utangnya, satu tx|
|`SaveLoanUseCase.loan(...)`, `.record(...)`|legacy `loantrasactions/`|tambah dan edit utang atau catatan beserta transaksinya, satu tx; tanda tangan: utang-baru.md Data|
|`BillsUseCase.pay(id: UUID, change: (Transaction) -> Transaction = { it }): UndoToken?`, `.skip(ids: List<UUID>): UndoToken`, `.stop(ruleId: UUID): UndoToken?`, `.delete(ruleId: UUID): UndoToken?`|legacy `domain/undo`|`payOrGet` 2.0; `change` dijalankan SESUDAH `settleNow()`, jadi tanggal pilihan menang; `pay` juga menyalin tag aturannya (`tags_association` dengan id aturan) ke transaksi. `stop`, `delete` = `PlannedPaymentsLogic` (butir 4)|
|`UndoUseCase.launch(token, onFailed: () -> Unit)`|legacy `domain/undo`|tulis kembali semua entity `UndoToken` dengan id yang sama (menimpa tanda skip), satu tx|
|`LoanSideStore.side: MutableStateFlow<LoanType?>`|domain `usecase/loan`, @Singleton|awal null (= LEND untuk +); ditulis Utang (utang.md), dibaca + untuk `EditLoanScreen(type)`|
|`RootScreen.createDocument(name, mime, onResult: (Uri?) -> Unit)`, `.shareFile(uri, mime)`|domain, isi di RootActivity|di SAMPING `createNewFile`, `shareCSVFile`, `shareZipFile` 2.0. null = batal. `ACTION_CREATE_DOCUMENT`, tipe = `mime`; bagikan = chooser Android|
- **Batalin dan Coba lagi** jalan di `@AppCoroutineScope`, bukan viewModelScope: halamannya boleh sudah tutup. `UndoToken` hanya di memori, dipegang toast, dan memuat entity asli yang berubah atau terhapus (tagihan, aturan, tag, biaya, catatan utang).
- Semua tulisan di tabel ini diakhiri `dataObserver.post(DataWriteEvent.TransactionsChange)`; ViewModel tiap daftar memuat ulang saat itu.
- Budget, goal, kategori, template: Batalin = simpan lagi entity yang sama (id, orderNum) dari toast, scope yang sama.
