package com.ivy.importdata.csv

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.ivy.base.threading.DispatchersProvider
import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.backup.BackupDataUseCase
import com.ivy.data.backup.ImportResult
import com.ivy.data.backup.IvyWalletCompleteData
import com.ivy.data.db.dao.read.AccountDao
import com.ivy.data.db.dao.read.BudgetDao
import com.ivy.data.db.dao.read.CategoryDao
import com.ivy.data.db.dao.read.LoanDao
import com.ivy.data.db.dao.read.PlannedPaymentRuleDao
import com.ivy.data.db.dao.read.SavingsGoalDao
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.dao.read.TransactionDao
import com.ivy.data.db.entity.AccountEntity
import com.ivy.data.db.entity.TransactionEntity
import com.ivy.data.model.TransactionId
import com.ivy.data.model.isOpening
import com.ivy.importdata.csv.domain.CSVImporterV2
import com.ivy.importdata.csv.domain.CsvFile
import com.ivy.importdata.csv.domain.ImportUndo
import com.ivy.importdata.csv.domain.PickedFiles
import com.ivy.importdata.csv.domain.UndoEntry
import com.ivy.importdata.csv.domain.dateOrder
import com.ivy.importdata.csv.domain.dotsAreThousands
import com.ivy.importdata.csv.domain.initialMapping
import com.ivy.importdata.csv.domain.movedTo
import com.ivy.importdata.csv.domain.readCsvFile
import com.ivy.legacy.domain.deprecated.logic.csv.CSVImporter
import com.ivy.legacy.domain.deprecated.logic.csv.model.ImportType
import com.ivy.ui.ComposeViewModel
import com.ivy.ui.R
import com.ivy.wallet.domain.deprecated.logic.csv.CSVMapper
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.text.DecimalFormatSymbols
import java.util.Locale
import javax.inject.Inject

/** What the database holds, as far as the steps need it. */
class ImportData @Inject constructor(
    val accounts: AccountDao,
    val categories: CategoryDao,
    val transactions: TransactionDao,
    val rules: PlannedPaymentRuleDao,
    val budgets: BudgetDao,
    val goals: SavingsGoalDao,
    val loans: LoanDao,
    val settings: SettingsDao,
) {
    /** A restore would write over something. */
    suspend fun hasData(): Boolean = transactions.findAll().isNotEmpty() || rules.findAll().isNotEmpty() ||
        budgets.findAll().isNotEmpty() || goals.findAll().isNotEmpty() || loans.findAll().isNotEmpty()

    suspend fun currency(): String = settings.findFirstOrNull()?.currency.orEmpty()
}

private val EmptyLists = ListsUi(
    persistentListOf(),
    persistentListOf(),
    persistentListOf(),
    persistentListOf(),
    persistentListOf(),
)

/** All steps of "Import data" and "Balikin backup". */
@Suppress("LongParameterList", "TooManyFunctions")
@HiltViewModel
class CSVViewModel @Inject constructor(
    @ApplicationContext
    private val context: Context,
    private val files: PickedFiles,
    private val csvImporter: CSVImporter,
    private val csvImporterV2: CSVImporterV2,
    private val csvMapper: CSVMapper,
    private val backupDataUseCase: BackupDataUseCase,
    private val importUndo: ImportUndo,
    private val data: ImportData,
    private val dispatchers: DispatchersProvider,
    private val timeProvider: TimeProvider,
    private val timeConverter: TimeConverter,
) : ComposeViewModel<ImportState, ImportEvent>() {

    private var state by mutableStateOf(
        ImportState(
            step = ImportStep.Source,
            isBackup = false,
            app = null,
            undo = null,
            fileName = "",
            check = null,
            progress = 0f,
            sheet = null,
            result = null,
            lists = EmptyLists,
            popup = null,
            missing = null,
            markedColumn = null,
            message = null,
        )
    )
    private val progress = mutableFloatStateOf(0f)

    private var draft: CsvDraft? = null
    private var backup: IvyWalletCompleteData? = null

    /** The step from which the file was picked, and the one which a failed result goes back to. */
    private var pickedFrom = ImportStep.Source
    private var failedFrom = ImportStep.Source

    /** "Atur sendiri" goes back to the result. */
    private var isAdjusting = false

    /** Opened for a backup right away, from Setting or the intro. */
    private var entersBackup = false
    private var fromIntro = false
    private var isStarted = false

    @Composable
    override fun uiState(): ImportState = state.copy(progress = progress.floatValue)

    fun start(restoreBackup: Boolean, launchedFromOnboarding: Boolean) {
        fromIntro = launchedFromOnboarding
        if (isStarted) return
        isStarted = true
        entersBackup = restoreBackup
        if (restoreBackup) {
            state = state.copy(step = ImportStep.How, isBackup = true)
        }
        refreshUndo()
    }

    override fun onEvent(event: ImportEvent) {
        when (event) {
            is ImportEvent.PickApp -> state = state.copy(step = ImportStep.How, app = event.app, isBackup = false)
            ImportEvent.PickBackupSource -> state = state.copy(step = ImportStep.How, app = null, isBackup = true)
            is ImportEvent.FilePicked -> viewModelScope.launch { open(event.uri) }
            is ImportEvent.OpenList -> state = state.copy(sheet = ImportSheet.Names(event.kind))
            ImportEvent.CloseSheet -> closeSheet()
            ImportEvent.Import -> import()
            ImportEvent.AskUndo -> askUndo()
            ImportEvent.ConfirmPopup -> confirm()
            ImportEvent.DismissPopup -> state = state.copy(popup = null)
            ImportEvent.AdjustColumns -> adjust()
            ImportEvent.MessageShown -> state = state.copy(message = null)
            else -> viewModelScope.launch { onColumnEvent(event) }
        }
    }

    private suspend fun onColumnEvent(event: ImportEvent) {
        val draft = draft ?: return
        val open = (state.sheet as? ImportSheet.Field)?.value?.field
        when (event) {
            is ImportEvent.OpenField -> showField(draft, event.field)
            is ImportEvent.PickColumn -> open?.let { pickColumn(draft, it, event.column) }
            ImportEvent.PickMinus -> change(draft) { it.copy(isMinusType = true) }
            is ImportEvent.PickAccount -> {
                change(draft) { it.copy(accountId = event.id) }
                state = state.copy(sheet = null, markedColumn = null)
            }

            is ImportEvent.Multiplier -> change(draft) {
                if (open == ImportField.Received) {
                    it.copy(receivedMultiplier = event.value)
                } else {
                    it.copy(multiplier = event.value)
                }
            }

            is ImportEvent.DateOrder -> change(draft) { it.copy(date = event.value) }
            is ImportEvent.Word -> change(draft) { it.copy(words = it.words.with(event)) }
            else -> Unit
        }
    }

    private fun TrnTypeMetadata.with(event: ImportEvent.Word): TrnTypeMetadata = when (event.type) {
        com.ivy.base.model.TransactionType.INCOME -> copy(income = event.value)
        com.ivy.base.model.TransactionType.EXPENSE -> copy(expense = event.value)
        com.ivy.base.model.TransactionType.TRANSFER -> copy(transfer = event.value)
    }

    private fun pickColumn(draft: CsvDraft, field: ImportField, column: Int?) {
        val keepsOpen = field == ImportField.Amount || field == ImportField.Received ||
            field == ImportField.Date || field == ImportField.Type
        viewModelScope.launch {
            change(draft) {
                val columns = if (column == null) it.columns - field else it.columns + (field to column)
                it.copy(
                    columns = columns.toImmutableMap(),
                    accountId = it.accountId.takeUnless { field == ImportField.Account },
                    isMinusType = it.isMinusType && field != ImportField.Type,
                    date = if (field == ImportField.Date) dateOrder(draft.rows.drop(1), column) else it.date,
                )
            }
            if (!keepsOpen || column == null && !field.isRequired) closeSheet()
        }
    }

    private suspend fun change(old: CsvDraft, block: (ImportMapping) -> ImportMapping) {
        val mapping = block(old.mapping)
        val isDotted = dotted(old.rows, mapping, old.app)
        val new = old.copy(mapping = mapping, isUntouched = false, hasDottedThousands = isDotted)
        draft = new
        val accounts = data.accounts.findAll()
        val check = withContext(dispatchers.io) { new.check(accounts) }
        val sheet = (state.sheet as? ImportSheet.Field)?.value?.field
        state = state.copy(
            check = check,
            sheet = sheet?.let { ImportSheet.Field(new.fieldSheet(it, accounts, format())) },
        )
    }

    private suspend fun showField(draft: CsvDraft, field: ImportField) {
        val accounts = data.accounts.findAll()
        val sheet = draft.fieldSheet(field, accounts, format())
        state = state.copy(sheet = ImportSheet.Field(sheet), missing = null)
    }

    private fun closeSheet() {
        // The column which was just chosen is marked in the paper
        val field = (state.sheet as? ImportSheet.Field)?.value?.field
        state = state.copy(sheet = null, markedColumn = field?.let { draft?.mapping?.columns?.get(it) })
    }

    private suspend fun format(): ImportFormat = ImportFormat(
        currency = data.currency(),
        locale = Locale.getDefault(),
        today = timeProvider.localDateNow(),
    )

    private fun words(): TrnTypeMetadata = TrnTypeMetadata(
        income = context.getString(R.string.k3_common_income),
        expense = context.getString(R.string.k3_common_expense),
        transfer = context.getString(R.string.k3_common_transfer),
    )

    private fun dotted(rows: List<List<String>>, mapping: ImportMapping, app: ImportType?): Boolean {
        val comma = DecimalFormatSymbols.getInstance(Locale.getDefault()).decimalSeparator == ','
        return comma && app == null && dotsAreThousands(rows.drop(1), mapping.columns[ImportField.Amount])
    }

    // region Reading
    private suspend fun open(uri: Uri) {
        val before = state.step
        val isImage = files.isImage(uri)
        if (isImage && before == ImportStep.Source) {
            state = state.copy(message = ImportMessage.Photo)
            return
        }
        // The pill on the check picks another file: back still leads where it did
        if (before != ImportStep.Check && before != ImportStep.Result) pickedFrom = before
        failedFrom = if (before == ImportStep.Result) failedFrom else before
        if (isImage) {
            fail(ImportError.Photo)
            return
        }
        val old = draft?.takeIf { before == ImportStep.Check }
        state = state.copy(
            step = ImportStep.Check,
            fileName = withContext(dispatchers.io) { files.name(uri) },
            check = null,
            sheet = null,
            markedColumn = null,
        )
        progress.floatValue = 0f
        val app = state.app.takeUnless { state.isBackup }
        val file = withContext(dispatchers.io) { files.bytes(uri)?.let { readCsvFile(it, app) } }
        when {
            file == CsvFile.Backup -> openBackup(uri)
            state.isBackup -> fail(ImportError.NotBackup)
            file is CsvFile.Table -> openTable(file.rows, app, old)
            file == CsvFile.Empty -> fail(ImportError.Empty)
            else -> fail(ImportError.NotCsv)
        }
    }

    @OptIn(ExperimentalStdlibApi::class)
    private suspend fun openTable(rows: List<List<String>>, app: ImportType?, old: CsvDraft?) {
        val appMapping = app?.let { csvMapper.mapping(it, rows.first().joinToString(",")) }
        val words = if (app == null) words() else TrnTypeMetadata("income", "expense", "transfer")
        val initial = initialMapping(rows, app, appMapping, words)
        val mapping = old?.mapping?.movedTo(old.rows.first(), rows.first(), initial) ?: initial
        backup = null
        val opened = CsvDraft(rows, app, mapping, old?.isUntouched ?: true, dotted(rows, mapping, app))
        draft = opened
        val accounts = data.accounts.findAll()
        state = state.copy(check = withContext(dispatchers.io) { opened.check(accounts) })
    }

    private suspend fun openBackup(uri: Uri) {
        state = state.copy(isBackup = true)
        val read = backupDataUseCase.readBackup(uri)
        if (read == null) {
            fail(ImportError.NotBackup)
            return
        }
        backup = read
        draft = null
        val format = format().let { base ->
            base.copy(currency = read.settings.firstOrNull()?.currency ?: base.currency)
        }
        val listed = read.listed()
        val accounts = read.accounts.filterNot { it.isDeleted }
        val categories = read.categories.filterNot { it.isDeleted }
        val words = words()
        val rows = backupRows(
            listed = listed.map { entity ->
                val time = (entity.dateTime ?: entity.dueDate)?.let {
                    with(timeConverter) { it.toLocalDateTime() }
                }
                entity to time
            },
            accounts = accounts,
            categories = categories,
            words = TypeWords(words.income, words.expense, words.transfer.orEmpty()),
            format = format,
        )
        val lists = backupLists(read, accounts, format.currency)
        val details = listOf(
            DetailUi(DetailKind.Accounts, lists.accounts.size),
            DetailUi(DetailKind.Categories, lists.categories.size),
            DetailUi(DetailKind.Bills, lists.bills.size),
        ).filter { it.count != 0 }
        state = state.copy(
            lists = lists,
            check = CheckUi(
                count = listed.size,
                header = persistentListOf(),
                rows = rows.map { it.toImmutableList() }.toImmutableList(),
                rightAligned = backupAligned().toImmutableList(),
                fields = persistentListOf(),
                details = details.toImmutableList(),
            ),
        )
    }

    private fun IvyWalletCompleteData.listed(): List<TransactionEntity> =
        transactions.filter { !it.isDeleted && !TransactionId(it.id).isOpening }

    private fun backupLists(
        read: IvyWalletCompleteData,
        accounts: List<AccountEntity>,
        currency: String,
    ): ListsUi {
        // With the openings, which are not listed as transactions
        val balances = balances(read.transactions.filterNot { it.isDeleted })
        val categories = read.categories.filterNot { it.isDeleted }
        val currencyOf = { account: AccountEntity? -> account?.currency ?: currency }
        return EmptyLists.copy(
            accounts = accounts.sortedBy { it.orderNum }.map {
                NamedUi(it.tile(), it.name, balances[it.id] ?: 0.0, currencyOf(it))
            }.toImmutableList(),
            categories = categories.sortedBy { it.orderNum }.map { it.named(currency) }.toImmutableList(),
            bills = billRows(read.plannedPaymentRules.filterNot { it.isDeleted }, categories) { id ->
                currencyOf(accounts.firstOrNull { it.id == id })
            }.toImmutableList(),
        )
    }
    // endregion

    // region Importing
    private fun import() {
        if (state.step != ImportStep.Check || state.check == null) return
        val draft = draft
        when {
            state.isBackup -> viewModelScope.launch {
                if (data.hasData()) state = state.copy(popup = ImportPopup.Restore) else restore()
            }

            draft != null -> {
                val missing = draft.missing().firstOrNull()
                if (missing == null) {
                    viewModelScope.launch { write(draft) }
                } else {
                    viewModelScope.launch {
                        showField(draft, missing)
                        state = state.copy(missing = missing)
                    }
                }
            }
        }
    }

    private fun running() {
        progress.floatValue = 0f
        state = state.copy(step = ImportStep.Running, sheet = null, popup = null, markedColumn = null)
    }

    @Suppress("TooGenericExceptionCaught")
    @OptIn(ExperimentalStdlibApi::class)
    private suspend fun write(draft: CsvDraft) {
        running()
        val result = try {
            withContext(dispatchers.io) {
                val onProgress: suspend (Double) -> Unit = { progress.floatValue = it.toFloat() }
                val app = draft.app
                if (app != null && draft.isUntouched) {
                    val header = draft.rows.first().joinToString(",")
                    csvImporter.import(draft.rows, csvMapper.mapping(app, header), onProgress)
                } else {
                    csvImporterV2.import(draft.rows, draft.mapping, app, draft.hasDottedThousands, onProgress)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Import failed")
            failedFrom = ImportStep.Check
            fail(ImportError.Failed)
            return
        }
        importUndo.push(result)
        val shown = csvResult(draft, result)
        finish()
        failedFrom = ImportStep.Check
        state = state.copy(step = ImportStep.Result, result = shown.first, lists = shown.second)
        refreshUndo()
    }

    /** The line is seen full before the result takes its place. */
    private suspend fun finish() {
        progress.floatValue = 1f
        delay(FullLineMillis)
    }

    private suspend fun csvResult(draft: CsvDraft, result: ImportResult): Pair<ResultUi, ListsUi> {
        val total = draft.rows.size - 1
        val read = total - result.failedRows.size
        val isRejected = result.transactionsImported == 0 && result.failedRows.isNotEmpty() && read * 2 <= total
        val format = format()
        val accounts = data.accounts.findAll()
        val categories = data.categories.findAll()
        val created = result.createdTransactions.toHashSet()
        val balances = balances(data.transactions.findAll().filter { it.id in created })
        val lists = EmptyLists.copy(
            accounts = accounts.filter { it.id in result.createdAccounts }.map {
                NamedUi(it.tile(), it.name, balances[it.id] ?: 0.0, it.currency ?: format.currency)
            }.toImmutableList(),
            categories = categories.filter { it.id in result.createdCategories }
                .map { it.named(format.currency) }.toImmutableList(),
            skipped = result.duplicates.map { draft.skipped(it.content, categories, format) }.toImmutableList(),
            unread = result.failedRows.mapIndexed { index, row ->
                draft.unread(row.index, row.content, result.failedReasons.getOrElse(index) { "" })
            }.toImmutableList(),
        )
        val details = listOf(
            DetailUi(DetailKind.Accounts, lists.accounts.size),
            DetailUi(DetailKind.Categories, lists.categories.size),
            DetailUi(DetailKind.Skipped, lists.skipped.size),
            DetailUi(DetailKind.Unread, lists.unread.size),
        ).filter { it.count != 0 && (!isRejected || it.kind == DetailKind.Unread) } +
            listOfNotNull(DetailUi(DetailKind.Columns, null).takeIf { lists.unread.isNotEmpty() })
        val ui = ResultUi(
            error = null,
            isRejected = isRejected,
            number = if (isRejected) read else result.transactionsImported,
            total = total,
            reason = result.failedReasons.distinct().singleOrNull(),
            details = details.toImmutableList(),
            canUndo = result.transactionsImported > 0,
        )
        return ui to lists
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun restore() {
        val backup = backup ?: return
        running()
        val undo = try {
            backupDataUseCase.restore(backup) { progress.floatValue = it.toFloat() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Restore failed")
            failedFrom = ImportStep.Check
            fail(ImportError.Failed)
            return
        }
        importUndo.push(undo)
        finish()
        failedFrom = ImportStep.Check
        state = state.copy(
            step = ImportStep.Result,
            result = ResultUi(
                error = null,
                isRejected = false,
                number = state.check?.count ?: 0,
                total = 0,
                reason = null,
                details = state.check?.details ?: persistentListOf(),
                canUndo = true,
            ),
        )
        refreshUndo()
    }

    private fun fail(error: ImportError) {
        state = state.copy(
            step = ImportStep.Result,
            sheet = null,
            popup = null,
            result = ResultUi(
                error = error,
                isRejected = false,
                number = 0,
                total = 0,
                reason = null,
                details = persistentListOf(),
                canUndo = false,
            ),
        )
    }
    // endregion

    // region Undo
    private fun refreshUndo() {
        viewModelScope.launch {
            val entry = importUndo.last()
            state = state.copy(undo = entry?.let { UndoUi(it is UndoEntry.Backup, it.count) })
        }
    }

    private fun askUndo() {
        val undo = state.undo ?: return
        state = state.copy(popup = ImportPopup.Undo(undo.isBackup, undo.count))
    }

    private fun confirm() {
        val popup = state.popup ?: return
        state = state.copy(popup = null)
        viewModelScope.launch {
            when (popup) {
                ImportPopup.Restore -> restore()
                is ImportPopup.Undo -> undo()
            }
        }
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun undo() {
        try {
            withContext(dispatchers.io) { importUndo.undoLast() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Undo failed")
            state = state.copy(message = ImportMessage.UndoFailed)
            return
        }
        toSource()
        state = state.copy(message = ImportMessage.Undone)
        refreshUndo()
    }
    // endregion

    // region Back
    private fun toSource() {
        draft = null
        backup = null
        isAdjusting = false
        entersBackup = false
        state = state.copy(step = ImportStep.Source, app = null, isBackup = false, result = null, check = null)
    }

    private fun adjust() {
        isAdjusting = true
        state = state.copy(step = ImportStep.Check, markedColumn = null)
    }

    /** Whether this page keeps the back. False = it leaves to where it was opened from. */
    fun back(): Boolean = when (state.step) {
        ImportStep.Source -> false
        ImportStep.How -> !entersBackup && run {
            toSource()
            refreshUndo()
            true
        }

        ImportStep.Check -> {
            state = state.copy(
                step = if (isAdjusting) ImportStep.Result else pickedFrom,
                sheet = null,
                markedColumn = null,
            )
            isAdjusting = false
            refreshUndo()
            true
        }

        ImportStep.Running -> true
        ImportStep.Result -> backFromResult()
    }

    private fun backFromResult(): Boolean {
        val result = state.result
        val hasFailed = result != null && (result.error != null || result.isRejected)
        if (hasFailed) {
            state = state.copy(step = failedFrom, result = null)
        }
        // In the intro there is no way back from a successful import: "Lihat transaksi" goes on
        return hasFailed || fromIntro
    }

    private companion object {
        const val FullLineMillis = 260L
    }
}
