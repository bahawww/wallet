@file:Suppress("DataClassTypedIDs") // the plain ids of the pages and tables

package com.ivy.loans.loandetails

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.ivy.data.model.LoanType
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.db.dao.read.LoanDao
import com.ivy.data.db.dao.read.LoanRecordDao
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.dao.read.TransactionDao
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.PositiveDouble
import com.ivy.domain.money.MoneyContextUseCase
import com.ivy.domain.money.currencyDecimals
import com.ivy.domain.usecase.loan.LoanSideStore
import com.ivy.legacy.datamodel.Loan
import com.ivy.legacy.datamodel.LoanRecord
import com.ivy.legacy.datamodel.temp.toLegacyDomain
import com.ivy.legacy.domain.deprecated.logic.loantrasactions.SaveLoanUseCase
import com.ivy.legacy.domain.undo.DeleteLoanUseCase
import com.ivy.legacy.domain.undo.UndoToken
import com.ivy.legacy.domain.undo.UndoUseCase
import com.ivy.legacy.utils.ioThread
import com.ivy.loans.loanSumOf
import com.ivy.ui.ComposeViewModel
import com.ivy.wallet.domain.action.account.AccountsAct
import com.ivy.base.time.TimeConverter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import timber.log.Timber

/** What the page of one loan does. A failed write calls `onFailed` and changes nothing. */
internal sealed interface LoanPageEvent {
    data class Load(val loanId: UUID) : LoanPageEvent
    data class Rename(val name: String, val onFailed: () -> Unit) : LoanPageEvent
    data class SetNote(val note: String, val onFailed: () -> Unit) : LoanPageEvent
    data class SetType(val type: LoanType, val onFailed: () -> Unit) : LoanPageEvent

    /** The date of the next coupon. */
    data class SetDue(val date: LocalDate, val onFailed: () -> Unit) : LoanPageEvent

    /** [onNoRate] gets the currency that has none. */
    data class PickAccount(
        val accountId: UUID,
        val onNoRate: (String) -> Unit,
        val onFailed: () -> Unit,
    ) : LoanPageEvent

    data class Move(val accountId: UUID, val onFailed: () -> Unit) : LoanPageEvent
    data object KeepAccount : LoanPageEvent

    /** [onDeleted] gets "Batalin". */
    data class Delete(
        val onDeleted: (undo: (onFailed: () -> Unit) -> Unit) -> Unit,
        val onFailed: () -> Unit,
    ) : LoanPageEvent

    data class DeleteRecord(
        val recordId: UUID,
        val onDeleted: (undo: (onFailed: () -> Unit) -> Unit) -> Unit,
        val onFailed: () -> Unit,
    ) : LoanPageEvent
}

@Stable
@HiltViewModel
@Suppress("LongParameterList", "TooManyFunctions")
internal class LoanDetailsViewModel @Inject constructor(
    private val loanDao: LoanDao,
    private val loanRecordDao: LoanRecordDao,
    private val transactionDao: TransactionDao,
    private val settingsDao: SettingsDao,
    private val accountsAct: AccountsAct,
    private val moneyContext: MoneyContextUseCase,
    private val saveLoan: SaveLoanUseCase,
    private val deleteLoan: DeleteLoanUseCase,
    private val undoUseCase: UndoUseCase,
    private val sideStore: LoanSideStore,
    private val timeConverter: TimeConverter,
    private val dataObserver: DataObserver,
) : ComposeViewModel<LoanPageState, LoanPageEvent>() {

    private var page by mutableStateOf<LoanPage?>(null)
    private var ask by mutableStateOf<MoveAsk?>(null)
    private var isMoving by mutableStateOf(false)
    private var isGone by mutableStateOf(false)
    private var loanId: UUID? = null
    private var isBusy = false
    private var loadJob: Job? = null

    @Composable
    override fun uiState(): LoanPageState {
        LaunchedEffect(Unit) {
            // The record form and "Batalin" write while this page is there
            dataObserver.writeEvents.collect { event ->
                if (event is DataWriteEvent.TransactionsChange || event is DataWriteEvent.AccountChange) refresh()
            }
        }
        return LoanPageState(page = page, ask = ask, isMoving = isMoving, isGone = isGone)
    }

    private fun refresh() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch { load() }
    }

    @Suppress("CyclomaticComplexMethod")
    override fun onEvent(event: LoanPageEvent) {
        when (event) {
            is LoanPageEvent.Load -> {
                loanId = event.loanId
                refresh()
            }

            is LoanPageEvent.Rename -> edit(event.onFailed) { it.copy(name = event.name) }
            is LoanPageEvent.SetNote -> edit(event.onFailed) { it.copy(note = event.note.ifBlank { null }) }
            is LoanPageEvent.SetType -> edit(event.onFailed) { it.copy(type = event.type) }
            is LoanPageEvent.SetDue -> setDue(event)
            is LoanPageEvent.PickAccount -> pickAccount(event)
            is LoanPageEvent.Move -> move(event)
            LoanPageEvent.KeepAccount -> ask = null
            is LoanPageEvent.Delete -> delete(event.onDeleted, event.onFailed) { loan ->
                // The list opens on the side of the loan that left it
                sideStore.side.value = loan.type
                deleteLoan.loan(loan.id)
            }

            is LoanPageEvent.DeleteRecord -> delete(event.onDeleted, event.onFailed) {
                deleteLoan.record(event.recordId)
            }
        }
    }

    private suspend fun load() {
        val id = loanId ?: return
        val loan = ioThread { loanDao.findById(id)?.toLegacyDomain() }
        if (loan == null) {
            isGone = true
            return
        }
        val base = ioThread { settingsDao.findFirst().currency }
        val accounts = accountsAct(Unit)
        val byId = accounts.associateBy { it.id }
        val account = byId[loan.accountId]
        val currency = account?.currency ?: base
        page = ioThread {
            val records = loanRecordDao.findAllByLoanId(id)
                .map { it.toLegacyDomain() }
                .sortedBy { it.dateTime }
            val sum = loanSumOf(loan, records, currency)
            val rows = records.mapIndexed { i, record ->
                val from = byId[record.accountId]
                LoanRow(
                    record = record,
                    kind = sum.kinds[i],
                    date = dayOf(record),
                    accountName = from?.name,
                    accountCurrency = from?.currency ?: base,
                    hasTransaction = transactionDao.findLoanRecordTransaction(record.id)?.isDeleted == false,
                )
            }
            LoanPage(
                loan = loan,
                currency = currency,
                sum = sum,
                rows = rows.asReversed().toImmutableList(),
                accounts = accounts,
                account = account,
                baseCurrency = base,
                startDate = loan.dateTime?.toLocalDate(),
                hasTransaction = transactionDao.findAllByLoanId(id)
                    .any { it.loanRecordId == null && !it.isDeleted },
            )
        }
    }

    private fun dayOf(record: LoanRecord): LocalDate = with(timeConverter) { record.dateTime.toLocalDate() }

    private fun setDue(event: LoanPageEvent.SetDue) {
        val paid = page?.sum?.paidCoupons ?: return
        edit(event.onFailed) {
            val month = event.date.year * MonthsPerYear + event.date.monthValue - 1
            it.copy(dueMonth = month - paid, dueDay = event.date.dayOfMonth)
        }
    }

    private fun pickAccount(event: LoanPageEvent.PickAccount) {
        viewModelScope.launch {
            val shown = page ?: return@launch
            // It can be an account that was just made
            val account = accountsAct(Unit).firstOrNull { it.id == event.accountId } ?: return@launch
            if (account.id == shown.loan.accountId) return@launch
            val to = account.currency ?: shown.baseCurrency
            if (to == shown.currency) {
                edit(event.onFailed) { it.copy(accountId = account.id) }
                return@launch
            }
            val money = ioThread { moneyContext() }
            suspend fun inBase(code: String): BigDecimal? = ioThread {
                money.toBase(PositiveValue(PositiveDouble.unsafe(1.0), AssetCode.unsafe(code)))
            }
            val old = inBase(shown.currency)
            val new = inBase(to)
            if (old == null || new == null) {
                event.onNoRate(if (new == null) to else shown.currency)
                return@launch
            }
            val rest = shown.sum.rest.abs()
            val moved = (rest * old)
                .divide(new, MathContext.DECIMAL64)
                .setScale(currencyDecimals(to), RoundingMode.HALF_UP)
            ask = MoveAsk(
                accountId = account.id,
                accountName = account.name,
                rest = rest.toDouble(),
                currency = shown.currency,
                newRest = moved.toDouble(),
                newCurrency = to,
            )
        }
    }

    private fun move(event: LoanPageEvent.Move) {
        ask = null
        isMoving = true
        edit(event.onFailed) { it.copy(accountId = event.accountId) }
    }

    /** Saves the loan of this page with [change], and its transaction if it has one. */
    private fun edit(onFailed: () -> Unit, change: (Loan) -> Loan) {
        val shown = page
        if (shown == null || isBusy) return
        isBusy = true
        viewModelScope.launch {
            val isSaved = ioThread { saveLoan.loan(change(shown.loan), shown.hasTransaction) }
            if (isSaved) load() else onFailed()
            isMoving = false
            isBusy = false
        }
    }

    private fun delete(
        onDeleted: (undo: (onFailed: () -> Unit) -> Unit) -> Unit,
        onFailed: () -> Unit,
        block: suspend (Loan) -> UndoToken?,
    ) {
        val loan = page?.loan
        if (loan == null || isBusy) return
        isBusy = true
        viewModelScope.launch {
            val token = try {
                ioThread { block(loan) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e)
                null
            }
            if (token == null) {
                onFailed()
            } else {
                onDeleted { failed -> undoUseCase.launch(token, failed) }
                load()
            }
            isBusy = false
        }
    }

    private companion object {
        const val MonthsPerYear = 12
    }
}
