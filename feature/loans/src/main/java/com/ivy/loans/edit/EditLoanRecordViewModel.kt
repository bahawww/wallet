package com.ivy.loans.edit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.ivy.base.legacy.SharedPrefs
import com.ivy.data.db.dao.read.LoanDao
import com.ivy.data.db.dao.read.LoanRecordDao
import com.ivy.data.db.dao.read.TransactionDao
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.PositiveDouble
import com.ivy.domain.money.MoneyContextUseCase
import com.ivy.legacy.datamodel.temp.toLegacyDomain
import com.ivy.legacy.domain.deprecated.logic.loantrasactions.SaveLoanUseCase
import com.ivy.legacy.domain.undo.DeleteLoanUseCase
import com.ivy.legacy.domain.undo.UndoUseCase
import com.ivy.legacy.utils.ioThread
import com.ivy.navigation.EditLoanRecordScreen
import com.ivy.ui.ComposeViewModel
import com.ivy.wallet.domain.action.account.AccountsAct
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.UUID
import javax.inject.Inject

sealed interface EditLoanRecordEvent {
    /** Also after the form of an account. [onGone] = the loan or the record is no more. */
    data class Load(val screen: EditLoanRecordScreen, val onGone: () -> Unit) : EditLoanRecordEvent
    data class Save(val save: RecordSave, val onDone: () -> Unit, val onFailed: () -> Unit) : EditLoanRecordEvent

    /** [onDeleted] gets "Batalin". */
    @Suppress("DataClassTypedIDs") // the ids of the pages
    data class Delete(
        val recordId: UUID,
        val onDeleted: (undo: (onFailed: () -> Unit) -> Unit) -> Unit,
        val onFailed: () -> Unit,
    ) : EditLoanRecordEvent
}

@Stable
@HiltViewModel
@Suppress("LongParameterList")
class EditLoanRecordViewModel @Inject constructor(
    private val loanDao: LoanDao,
    private val loanRecordDao: LoanRecordDao,
    private val transactionDao: TransactionDao,
    private val accountsAct: AccountsAct,
    private val sharedPrefs: SharedPrefs,
    private val moneyContext: MoneyContextUseCase,
    private val saveLoan: SaveLoanUseCase,
    private val deleteLoan: DeleteLoanUseCase,
    private val undoUseCase: UndoUseCase,
) : ComposeViewModel<RecordLoad, EditLoanRecordEvent>() {

    private var state by mutableStateOf<RecordState?>(null)
    private var isBusy = false

    @Composable
    override fun uiState(): RecordLoad = RecordLoad(state)

    override fun onEvent(event: EditLoanRecordEvent) {
        when (event) {
            is EditLoanRecordEvent.Load -> viewModelScope.launch {
                // A saved or deleted one is on its way out
                if (!isBusy) load(event.screen)?.let { state = it } ?: event.onGone()
            }

            is EditLoanRecordEvent.Save -> write(event.onDone, event.onFailed) { save(event.save) }
            is EditLoanRecordEvent.Delete -> delete(event)
        }
    }

    @Suppress("ReturnCount")
    private suspend fun load(screen: EditLoanRecordScreen): RecordState? {
        val loan = ioThread { loanDao.findById(screen.loanId)?.toLegacyDomain() } ?: return null
        val records = ioThread { loanRecordDao.findAllByLoanId(loan.id).map { it.toLegacyDomain() } }
        val edited = records.firstOrNull { it.id == screen.recordId }
        if (screen.recordId != null && edited == null) return null

        val accounts = accountsAct(Unit)
        val money = ioThread { moneyContext() }
        val rates = accounts.mapNotNull { it.currency }.distinct().mapNotNull { code ->
            money.toBase(PositiveValue(PositiveDouble.unsafe(1.0), AssetCode.unsafe(code)))
                ?.let { code to it }
        }.toMap()
        val last = sharedPrefs.getString(SharedPrefs.LAST_SELECTED_ACCOUNT_ID, null)
        val preferred = accounts.firstOrNull { it.id.toString() == last } ?: accounts.firstOrNull()
        val hasTransaction = ioThread {
            when {
                edited != null -> transactionDao.findLoanRecordTransaction(edited.id)?.isDeleted == false
                screen.initial ->
                    transactionDao.findAllByLoanId(loan.id).any { it.loanRecordId == null && !it.isDeleted }

                else -> false
            }
        }
        return RecordState(
            loan = loan,
            records = records.toImmutableList(),
            edited = edited,
            isInitial = screen.initial,
            accounts = accounts,
            defaultAccountId = preferred?.id,
            rates = LoanRates(money.base.code, rates),
            hasTransaction = hasTransaction,
        )
    }

    private suspend fun save(save: RecordSave): Boolean = when (save) {
        is RecordSave.New -> {
            val loanId = checkNotNull(state).loan.id
            saveLoan.record(loanId, save.data) != null
        }

        is RecordSave.Record -> saveLoan.record(save.record, save.hasTransaction)
        is RecordSave.Initial -> saveLoan.loan(
            save.state.loan.copy(
                amount = save.edit.amount,
                accountId = save.accountId,
                note = save.edit.note,
                dateTime = save.edit.dateTime,
            ),
            save.edit.hasTransaction,
        )
    }

    private fun write(onDone: () -> Unit, onFailed: () -> Unit, block: suspend () -> Boolean) {
        if (isBusy) return
        isBusy = true
        viewModelScope.launch {
            if (block()) {
                onDone()
            } else {
                isBusy = false
                onFailed()
            }
        }
    }

    private fun delete(event: EditLoanRecordEvent.Delete) {
        if (isBusy) return
        isBusy = true
        viewModelScope.launch {
            val token = runCatching { deleteLoan.record(event.recordId) }
                .onFailure { Timber.e(it) }
                .getOrNull()
            if (token != null) {
                event.onDeleted { onFailed -> undoUseCase.launch(token, onFailed) }
            } else {
                isBusy = false
                event.onFailed()
            }
        }
    }
}

/** Null until loaded. */
data class RecordLoad(val state: RecordState?)
