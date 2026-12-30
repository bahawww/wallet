package com.ivy.loans.loan

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.db.dao.read.LoanRecordDao
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.dao.write.WriteLoanDao
import com.ivy.domain.usecase.loan.LoanSideStore
import com.ivy.legacy.datamodel.temp.toLegacyDomain
import com.ivy.legacy.utils.ioThread
import com.ivy.loans.loanSumOf
import com.ivy.ui.ComposeViewModel
import com.ivy.wallet.domain.action.account.AccountsAct
import com.ivy.wallet.domain.action.loan.LoansAct
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.UUID
import javax.inject.Inject

@Stable
@HiltViewModel
class LoanViewModel @Inject constructor(
    private val loansAct: LoansAct,
    private val accountsAct: AccountsAct,
    private val loanRecordDao: LoanRecordDao,
    private val settingsDao: SettingsDao,
    private val loanWriter: WriteLoanDao,
    private val sideStore: LoanSideStore,
    private val dataObserver: DataObserver,
) : ComposeViewModel<LoanScreenState, LoanScreenEvent>() {

    private var loans by mutableStateOf(emptyList<LoanItem>())
    private var currency by mutableStateOf("")
    private var isLoading by mutableStateOf(true)
    private var loadJob: Job? = null

    @Composable
    override fun uiState(): LoanScreenState {
        LaunchedEffect(Unit) {
            // "Batalin" of a deleted loan happens while this screen is there
            dataObserver.writeEvents.collect { event ->
                if (event is DataWriteEvent.TransactionsChange || event is DataWriteEvent.AccountChange) refresh()
            }
        }
        LaunchedEffect(Unit) { refresh() }
        val side by sideStore.side.collectAsState()
        return loanScreenState(loans, side, currency, isLoading)
    }

    private fun refresh() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch { load() }
    }

    override fun onEvent(event: LoanScreenEvent) {
        when (event) {
            is LoanScreenEvent.SetSide -> sideStore.side.value = event.side
            is LoanScreenEvent.Reorder -> reorder(event.ids, event.onFailed)
        }
    }

    private suspend fun load() {
        val main = ioThread { settingsDao.findFirst().currency }
        val accounts = accountsAct(Unit).associateBy { it.id }
        val loaded = ioThread {
            loansAct(Unit).map { loan ->
                val code = accounts[loan.accountId]?.currency ?: main
                val records = loanRecordDao.findAllByLoanId(loan.id).map { it.toLegacyDomain() }
                LoanItem(loan, code, loanSumOf(loan, records, code))
            }
        }
        currency = main
        loans = loaded
        isLoading = false
        // The side that opens first stays while the app lives
        sideStore.side.compareAndSet(null, loanScreenState(loaded, null, main, false).side)
    }

    private fun reorder(ids: List<UUID>, onFailed: () -> Unit) {
        val before = loans
        val after = reordered(before, ids)
        loans = after
        viewModelScope.launch {
            try {
                ioThread {
                    loanWriter.saveMany(
                        after.mapIndexed { i, item ->
                            item.loan.toEntity().copy(orderNum = i.toDouble(), isSynced = false)
                        }
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e)
                loans = before
                onFailed()
            }
        }
    }
}
