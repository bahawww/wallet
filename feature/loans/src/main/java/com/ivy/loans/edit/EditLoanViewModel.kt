package com.ivy.loans.edit

import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.ivy.base.legacy.SharedPrefs
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.domain.usecase.loan.LoanSideStore
import com.ivy.legacy.domain.deprecated.logic.loantrasactions.SaveLoanUseCase
import com.ivy.wallet.domain.deprecated.logic.model.CreateLoanData
import com.ivy.legacy.utils.ioThread
import com.ivy.ui.ComposeViewModel
import com.ivy.wallet.domain.action.account.AccountsAct
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

sealed interface EditLoanEvent {
    data class Save(val save: NewLoanSave, val onDone: () -> Unit, val onFailed: () -> Unit) : EditLoanEvent
}

@Stable
@HiltViewModel
class EditLoanViewModel @Inject constructor(
    private val accountsAct: AccountsAct,
    private val settingsDao: SettingsDao,
    private val sharedPrefs: SharedPrefs,
    private val saveLoan: SaveLoanUseCase,
    private val sideStore: LoanSideStore,
) : ComposeViewModel<NewLoanState, EditLoanEvent>() {

    private var state by mutableStateOf(
        NewLoanState(isLoading = true, accounts = persistentListOf(), defaultAccountId = null, currency = "")
    )
    private var isSaving = false
    private var loadJob: Job? = null

    @Composable
    override fun uiState(): NewLoanState {
        // Again after the form of an account
        LaunchedEffect(Unit) { refresh() }
        return state
    }

    private fun refresh() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch { load() }
    }

    override fun onEvent(event: EditLoanEvent) {
        when (event) {
            is EditLoanEvent.Save -> save(event)
        }
    }

    private suspend fun load() {
        val currency = ioThread { settingsDao.findFirst().currency }
        val accounts = accountsAct(Unit)
        val last = sharedPrefs.getString(SharedPrefs.LAST_SELECTED_ACCOUNT_ID, null)
        val preferred = accounts.firstOrNull { it.id.toString() == last } ?: accounts.firstOrNull()
        state = NewLoanState(
            isLoading = false,
            accounts = accounts,
            defaultAccountId = preferred?.id,
            currency = currency,
        )
    }

    private fun save(event: EditLoanEvent.Save) {
        if (isSaving) return
        isSaving = true
        viewModelScope.launch {
            val id: UUID? = saveLoan.loan(event.save.toData())
            if (id != null) {
                sideStore.side.value = event.save.draft.type
                event.onDone()
            } else {
                isSaving = false
                event.onFailed()
            }
        }
    }
}

internal fun NewLoanSave.toData(): CreateLoanData = CreateLoanData(
    name = draft.name.trim(),
    amount = amount,
    type = draft.type,
    color = Color(LoanGreen),
    icon = null,
    account = account,
    note = draft.note,
    createLoanTransaction = draft.affectsBalance,
    dateTime = dateTime,
    installments = draft.installments,
    dueMonth = due.year * MonthsInYear + due.monthValue - 1,
    dueDay = due.dayOfMonth,
)

private const val MonthsInYear = 12

/** The colour a new loan of 2.0 gets; 3.0 does not show it. */
private const val LoanGreen = 0xFF14CC9E
