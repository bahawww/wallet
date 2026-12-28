# API kit untuk pekerja layar
Modul `shared/ui/core`, paket `com.ivy.ui.kit.<x>`; **legacy** = `temp/legacy-code`, paket `com.ivy.legacy.ui.kit`. `?` = boleh kosong. Lengkapnya di berkasnya.
Token: `Kit.colors.x`, `Kit.type.x`, `Kit.shadow.x`, `Kit.window.{size,k,pendek,rapat,rendah,lebar,besar,susun}`, `Kit.calm`, `kitTween/kitTap/kitFade` (01).

**Pola.** Lembar dan popup tidak menutup dirinya: halaman menyusunnya selama perlu, `if (x) AmountSheet(...)`. `onSave`, `onPick`, `onUse`, `onConfirm` dipanggil sekali, lalu halaman berhenti menyusun; `onDismiss` = ditutup tanpa simpan (drafnya disimpan kit). Toast: `LocalKitOverlay.current.show(KitToast(teks, aksi?, isError?) { aksi })`. Uang selalu lewat `money(...)` atau BigNumber (Hide saldo di dalamnya). Label, persen, atau gambar sendiri: `LocalAmountsHidden.current`. Isian halaman: `rememberSaveable`, bukan ViewModel atau SavedStateHandle. ViewModel hidup selama halamannya di tumpukan.
```kotlin
KitPage(bar = { KitBar(judul, onBack = nav::back, mini = money(total)) { BarIcon(ikon, "Hapus", onClick) } }) {
    item { BigNumber(total, label) }
    txDays(state.days, onClick = {}, actions = txMenu)
}
```
## frame (02)
|||
|---|---|
|`KitPage(bar, scroll?, bottom?, hasBottomFade?) { LazyListScope }`|sisi 20 dan ruang dock sudah ada; `Modifier.kitBleed()` = tepi ke tepi|
|`KitBar(title, onBack?, left?, mini?, subtitle?, onTitle?, hasArrow?, onSwipeTitle?) { kanan }`|nama barang: `hasArrow = false`|
|`BarIcon(icon, description, onClick, size?, enabled?, isOn?)`||
|`PageAdd { }`, `HideDock(isHidden)`, `Modifier.toastAbove()`|+ milik halaman ini; dock pergi sementara; toast di atas tombol bawah tanpa KitPage|
|`KitSheet(title, onDismiss, height?, scrolls?, onBack?, action?, button?) { Column }`, `SheetLink(text, onClick, isSmall?, isStrong?)`|height Content / Tall|
|`ConfirmPopup(title, confirm, onConfirm, onDismiss, text?, cancel?, item?)`|item: KitTile 60|
|`HoldConfirm(title, text, spoken, onConfirm, onDismiss, confirm?, item?)`, `WaitSheet(title, progress?)`||
|`HoldMenu(title, actions) { baris }`, `HoldAction(label, icon, isApart?) { }`|KitRow dan TxRow: cukup `actions`|
|`Skeleton { SkeletonBox(width, height, radius?); SkeletonRows(count, hasTile?) }`, `KitEmpty(text, action?, onAction?)`, `KitFailed(title, text, onRetry)`||
|`rememberKitReorder(scroll, onMove, onDrop?)`: `reorderItem`, `reorderHandle`|kartu, amplop|
|`SortSheet(title, groups: List<SortGroup>, onMove, onDismiss, done?, action?)`|"Urutkan"|
|`Modifier.sharedFly("tx-<id>")`, `heroKey(label, amount, currency)`|kunci lain: 02-peta; heroKey untuk `BigNumber(flyKey)`|
|`money(value, currency?, sign?, isIncome?): String`, `spokenMoney(text)`, `kitCurrencyName(code)`|kode asing ikut sendiri|
|`kitNow()`, `kitTime(jam)`|di uji gambar 24 Des 17.20|
## navigasi (shared/ui/navigation, `nav = navigation()`)
`navigateTo(Screen)`; `back()`. Form yang dibuka dari pemilih: `back(Picked.Account(id))` atau `Picked.Category(id)`; layar asal membaca `takeResult(): Any?` sekali saat tampil lagi. Menghapus barang: `forget { it is ... }` (layarnya), lalu `back()`. `backTo(screen, drop = { })`: buang yang cocok, lalu balik ke `screen`. Lembar yang harus terbuka lagi: `rememberSaveable` di layar asal.
## component (03)
|||
|---|---|
|`BigNumber(value?, label, currency?, unit?, sign?, onClick?, opens?, place?, top?, bottom?, typed?, hasCursor?, isStrong?, isFailed?, loadingText?, isLabelLoading?, flyKey?, end?)`|value null = memuat. place: Page, UnderSegment, Form, FormTop, Sheet. unit: Code, Symbol, None|
|`Segmented(items, selected, onSelect, enabled?, description?, cap?)`|cap: tabel 03|
|`KitTile(tile: TileUi, size?, selected?, isQuiet?)`, `PlainTile(icon)`||
|`KitRow(title, tile?, subtitle?, value?, subvalue?, opens?, minHeight?, isQuiet?, isValueQuiet?, isValueStrong?, isDimmed?, enabled?, selected?, flyKey?, actions?, end?) { ketuk }`|opens: Nothing, Page (panah kanan), Sheet (bawah). `subtitle` juga AnnotatedString|
|`DetailRow(label, value?, empty?, isStrong?, isOneLine?) { ketuk }`|value null = "Tambah"|
|`SwitchRow(title, checked, onChange, tile?, subtitle?, minHeight?, isQuiet?, isDimmed?, enabled?)`|56; di form `isQuiet`, 54|
|`TxRow(tx, onClick, place?, note?, selected?, actions?, words?)`, `txDays(days, onClick, actions, place?, firstTop?, words?, note?)`|place: Anywhere, Account(id), Category. words = kata cari yang ditandai|
|`DayHeader(title, value?, top?, bottom?, minHeight?, end?, onClick?)`||
|`KitButton(text, onClick, kind?, height?, enabled?)`, `KitButtonPair(left, onLeft, right, onRight)`|kind: Main, Alt, Popup, Plain|
|`KitPill(text, onClick, size?, icon?, endIcon?, color?, minWidth?, selected?, isToggle?, enabled?, side?, others?)`|size: Small 36, Big 44, Choice 44. `others`: selebar teksnya|
|`rememberChartScrub()`, `Modifier.chartScrub(state, points, indexAt, read)`, `chartScrubEnd(state)`||
|`rememberDraftGuard(isChanged, onLeave, title?).leave()`|juga Kembali|
## input (04, 04b)
|||
|---|---|
|`KeypadPanel(entry, rememberKeypadState(), button?, onSave)`|di `KitPage(bottom)`; tombolnya saja: `Keypad(entry, hasUse?)`|
|`AmountSheet(title, entry, onSave, onDismiss, ok?, allowsZero?, allowsMinus?, shortcuts?, action?, above?, below?)`|`entry` = `rememberKitEntry(value = lama, currency, replaces = true)`; `onSave(nilai)`; `above` di bawah judul, `below` di bawah angka, `action` kiri kalkulator, `shortcuts` = `AmountShortcut(label) { }`|
|`TextSheet(title, value, onSave, onDismiss, placeholder?, max?, isOptional?, isNote?, suggest?, ok?, action?, before?)`|`placeholder`: nama `k3_input_name_hint`, catatan `k3_input_note_hint`, kecuali spec menulis lain; kosong ditolak kecuali `isOptional`; `isNote` 4 baris; `suggest(teks)` = nama cepat; `before(teks)` di kiri kotak; `action` kanan judul|
|`NameRow(value, onChange, placeholder, tile, max?, isMissing?, onTile?, onFocus?)`, `QuickNames(names, onPick)`, `SearchField(value, onChange, placeholder, hasIcon?, hasClear?)`||
|`ListSheet(title, options, selected, onPick, onDismiss, action?, below?)`, `PickSheet(title, options, onPick, onDismiss)`|`OptionUi(title, tile?, subtitle?, value?)`|
|`CategorySheet(categories, choice, onDismiss, title?, allowsNone?, first?, onNew?, onEdit?, action?)`, `AccountSheet(accounts, choice, ..., exclude?)`|`KitChoice.One(selected) { }`, `.Many(...)`|
|`TagSheet(tags, selected, onSave, onCreate, onRename, onDelete, onDismiss)`||
|`IconSheet(selected, onPick, onDismiss)`; di halaman: `IconGroupStrip(current, onPick)`, `iconGroups(selected, onPick)`, `iconGroupStart(kelompok)`, `iconGroupAt(item)`||
|`DateSheet(title, date, onSave, onDismiss, min?, max?, action?)`, `TimeSheet(title, time, ..., max?)`, `DateTimeSheet(dateTime, ...)`||
|`CurrencySheet(currencies, selected, onPick, onDismiss, exclude?, allowsFree?)`||
|`PeriodSheet(period, startDay, onPick, onDismiss, firstYear, spending?, onYear?)`, `periodName(period, startDay, today, locale)`, `KitPeriod.days(startDay, today, first)`|firstYear dan spending: `MonthlySpendingUseCase(year)`|
|`IntervalSheet(title, interval, onPick, onDismiss)`, `intervalName(interval)`||
|`scheduleRows(late, next, BillActions, isFolded?, onFold?, hasAccount?, firstTop?, nextTitle?)`, `BillRow(bill, onClick, subtitle?, selected?, actions?)`, `BillPills`, `SkipAllPopup(bills, onSkip, onDismiss)`, `BillSheet(bill, date, note, on..., onOpen?)`||
|`rememberMissingField()`: `ask("amount")`, `field`, `clear()`|tampilnya lewat isStrong / isMissing|
## filter (filter-export.md, dibuat di 3a)
`FilterSheet(filter: TransactionFilter, choices: FilterChoices, button, onChange, onUse, onDismiss, canUse?, report: ReportRows?)`: `report` null di Kategori dan Tren; di Laporan membawa entry Dari dan Sampai. `FilterChips(chips: List<FilterChip>, onRemove)`. `InsightActions(chips, onRemoveChip, onFilter, onExport)`: Kategori dan Tren.
`FileExporter(scope, resolver)`: `job`, `start(root, name, mime, isBackup?) { uri -> tulis }`, `retry(root)`, `share(root)`, `close()`. `FilePopup(job, onCancel, onShare, onRetry)`. `writePdf(context, PdfReport(...), uri)`.
## model
`TileUi` Icon, Plain, Account, Service, Letter. `TxUi`, `DayUi`, `BillUi`, `AccountUi`, `CategoryUi`, `TagUi`, `CurrencyUi`, `KitPeriod` Month, Last, Range, All. `KitInterval(n, unit)`. `KitEntry`: `text`, `value`, `press`, `set`, `calculate`; uji: `FixedEntry("28.000", 28000.0)`.
## legacy: dari model 2.0
`Account.toUi(balance?, converted?)`, `Category.toUi(type)`, `Tag.toUi(uses?)`, `Transaction.toUi(accounts, categories, zone)`, `List<TxUi>.toDays { nilai }`, `Transaction.toBill(every, accounts, categories, zone, converted?)`, `AccountUi.tile()`, `categoryTile(icon, title?)`, `rememberAccountFace(account)`, `TimePeriod.toKit(startDay)`, `KitPeriod.toTimePeriod(startDay)`, `kitInterval(n, type, oneTime)`, `kitCurrencies(selected)`.
`rememberKitEntry(kunci..., value, currency, decimals?, replaces?, allowsMinus?)`: di halaman, bukan di dalam lembar. `DeleteTxPopup(tx, fee?, onConfirm, onDismiss)`. `rememberTxMenu()`: menu tahan transaksi, jadi; parameter layar `txMenu: (TxUi) -> List<HoldAction> = { emptyList() }`. `rememberNotificationAsk()`, `notificationsAllowed(context)`.
## benda (05a, 05b)
`dark = Kit.colors.isDark`, `font = Kit.type.font`, `ink = PaperInk.of(dark)`, `text = Kit.type.paint`, `m = rememberCardMetrics(Kit.window.size.width, Kit.window.size.height)`.

## Tambahan saat tahap 2 (di luar paket)
- `KitFloating.addLabel: Int?` = yang dibaca TalkBack di tombol +. `Floating(dock, tab, add, addLabel, accountId, categoryId)` di feature/main.
- `Modifier.kitFlush()` = isi `KitPage(bottom)` yang mengatur inset navigasi sendiri. `Modifier.toastAbove()` = toast berhenti 12 di atasnya.
- `Modifier.sharedFly(key: String?)`, `LocalKitFly`, `FlyKey`. `kitPlace(screen, ctx)`, `NavigationRoot(navigation, place, navGraph)`.
- `Navigation.back(result: Picked?)`, `takeResult()`, `forget(...)`, `backTo(...)`, `isAtRoot`.
- `Modifier.kitPressRow(interaction, selected)`, `Modifier.kitPressScale(interaction)`.
- `IvyWalletCtx.insightPage: InsightPage`, `trendSheet`.

## Tambahan saat tahap 3 (di luar paket)
- `density.linearSp(x)` = x sp yang tumbuh lurus dengan huruf HP, seperti `KitType`. Jangan `X.sp` mentah di layar maupun benda. `rememberCardMetrics(width, height)`, `ReceiptText(base, ink, density)`.
- `KitSheet(afterBack: Dp)` = jarak judul sesudah tombol kembali. `SearchField(spacing: Float)`. `DetailRow(isOneLine = true)` = nilai lebih rapat, untuk form.
- `kit/filter`: `FilterSheet(filter, FilterChoices, button, onChange, onUse, onDismiss, canUse, report: ReportRows?, page)`, `filterChips(resources, filter, choices, countsTransfers, amount)`, `filter.tidied(choices)`, `filter.without(key)`, `filterAmount(value, currency, locale)`, `FilterChips(chips, onRemove)`, `InsightActions(chips, onRemoveChip, onFilter, onExport)`.
- Export: `ExportSheet(onPick, onDismiss)`, `ExportKind.fileName(now)`, `.mime`, `FileExporter(scope, resolver, io)` dengan `job`, `start(root, name, mime, isBackup, write)`, `retry(root)`, `share(root)`, `close()`; `FilePopup(job, onCancel, onShare, onRetry)`; `writePdf(context, report, uri)` memblokir, panggil di dalam `write`.
- `TrendsPage(pages, actions: InsightActions = InsightActions())`.
- `ConfirmPopup(itemTilts = false)` = benda memiringkan dan membayangi dirinya sendiri, untuk beberapa ubin berjajar.

### Tambahan saat tahap 3b
`ReceiptDayTotal(amount, ink, t, space)`; `com.ivy.reports.ReportPdfUseCase(filter, period, chips, countsTransfers): PdfReport?` (null = kosong); `com.ivy.planned.list.BillsMemory`; `CategoriesPage(pages, actions)`, `TrendsPage(pages, actions)`; satu transaksi: `EntryDetail(screen, state?, onEvent, onLateEvent, isGone, form)`.
`HoldAction(isSpoken = true)` = hanya aksi TalkBack; `LocalIsHeldRow` = salinan baris di atas menu tahan; `iconGroups(selected, onPage)`; `CategoryCreator.editCategory(...): Category?`.
`BigNumber(rises = true)`: nilai baru naik dari bawah (Nabung, Ambil).
`KitChoice.Many(selected, onLeave, onUse)`; `KeypadPanel(hasFade)`; `PaperInk.of(dark, isInSheet)`.
