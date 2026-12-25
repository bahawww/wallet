package com.ivy.accounts

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.ExchangeRatesRepository
import com.ivy.domain.features.Features
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.data.model.AccountData
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.data.model.toCloseTimeRange
import com.ivy.legacy.domain.action.settings.UpdateSettingsAct
import com.ivy.legacy.domain.deprecated.logic.AccountCreator
import com.ivy.ui.ComposeViewModel
import com.ivy.wallet.domain.action.settings.BaseCurrencyAct
import com.ivy.wallet.domain.action.settings.SettingsAct
import com.ivy.wallet.domain.action.viewmodel.account.AccountDataAct
import com.ivy.wallet.domain.action.viewmodel.home.HasTrnsAct
import com.ivy.wallet.domain.action.wallet.CalcWalletBalanceAct
import com.ivy.wallet.domain.deprecated.logic.model.CreateAccountData
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Stable
@SuppressLint("StaticFieldLeak")
@HiltViewModel
class AccountsViewModel @Inject constructor(
    @ApplicationContext
    private val context: Context,
    private val ivyContext: IvyWalletCtx,
    private val calcWalletBalanceAct: CalcWalletBalanceAct,
    private val baseCurrencyAct: BaseCurrencyAct,
    private val accountDataAct: AccountDataAct,
    private val duePaymentsAct: DuePaymentsAct,
    private val hasTrnsAct: HasTrnsAct,
    private val settingsAct: SettingsAct,
    private val updateSettingsAct: UpdateSettingsAct,
    private val accountCreator: AccountCreator,
    private val accountRepository: AccountRepository,
    private val dataObserver: DataObserver,
    private val exchangeRatesRepository: ExchangeRatesRepository,
    private val features: Features,
    private val timeProvider: TimeProvider,
    private val timeConverter: TimeConverter,
) : ComposeViewModel<AccountsState, AccountsEvent>() {
    private var state by mutableStateOf(
        AccountsState(
            isLoading = true,
            baseCurrency = "",
            accountsData = persistentListOf(),
            totalBalance = 0.0,
            duePayments = persistentListOf(),
            balanceAfterDuePayments = 0.0,
            reserve = 0.0,
            hasTransactions = false,
            reorderVisible = false,
            hideTotalBalance = false,
        )
    )
    private var loadJob: Job? = null

    @Composable
    override fun uiState(): AccountsState {
        // Only while the screen is shown: this viewModel outlives it, and after all data is deleted
        // there are no settings to load the base currency from
        LaunchedEffect(Unit) {
            dataObserver.writeEvents.collect { event ->
                when (event) {
                    is DataWriteEvent.AccountChange, DataWriteEvent.TransactionsChange -> onStart()
                    else -> Unit
                }
            }
        }

        LaunchedEffect(Unit) {
            onStart()
        }

        LaunchedEffect(Unit) {
            // The rates of a new installation arrive after the first totals are calculated
            exchangeRatesRepository.findAll().distinctUntilChanged().drop(1).collect { onStart() }
        }

        return state
    }

    override fun onEvent(event: AccountsEvent) {
        when (event) {
            is AccountsEvent.OnReorder -> reorder(event.reorderedList)
            is AccountsEvent.OnReorderModalVisible ->
                state = state.copy(reorderVisible = event.reorderVisible)

            is AccountsEvent.CreateAccount -> createAccount(event.data)
            is AccountsEvent.SetReserve -> setReserve(event.amount)
        }
    }

    /** Saves the whole order at once. The write event of the save reloads the screen. */
    private fun reorder(newOrder: List<AccountData>) {
        viewModelScope.launch {
            accountRepository.saveMany(
                newOrder.mapIndexed { index, accountData ->
                    accountData.account.copy(orderNum = index.toDouble())
                }
            )
        }
    }

    private fun createAccount(data: CreateAccountData) {
        viewModelScope.launch { accountCreator.createAccount(data) { onStart() } }
    }

    private fun setReserve(amount: Double) {
        state = state.copy(reserve = amount)
        viewModelScope.launch {
            updateSettingsAct(settingsAct.getSettings().copy(bufferAmount = amount.toBigDecimal()))
            // A load that began before the save has the old amount
            onStart()
        }
    }

    private fun onStart() {
        // A slower earlier load must not overwrite this one
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val loaded = withContext(Dispatchers.Default) { load() }
            ivyContext.accountsData = loaded.accountsData
            state = loaded.copy(reorderVisible = state.reorderVisible)
        }
    }

    private suspend fun load(): AccountsState {
        val month = TimePeriod.currentMonth(startDayOfMonth = ivyContext.startDayOfMonth)
            .toRange(ivyContext.startDayOfMonth, timeConverter, timeProvider)
        val baseCurrency = baseCurrencyAct(Unit)
        val totalBalance = calcWalletBalanceAct(
            CalcWalletBalanceAct.Input(baseCurrency = baseCurrency)
        ).toDouble()
        val due = duePaymentsAct(until = month.to(), baseCurrency = baseCurrency)

        return AccountsState(
            isLoading = false,
            baseCurrency = baseCurrency,
            accountsData = accountDataAct(
                AccountDataAct.Input(
                    accounts = accountRepository.findAll().toImmutableList(),
                    range = month.toCloseTimeRange(),
                    baseCurrency = baseCurrency
                )
            ),
            totalBalance = totalBalance,
            duePayments = due.payments,
            balanceAfterDuePayments = totalBalance + due.change,
            reserve = settingsAct.getSettings().bufferAmount.toDouble(),
            hasTransactions = hasTrnsAct(Unit),
            reorderVisible = false,
            hideTotalBalance = features.hideTotalBalance.isEnabled(context),
        )
    }
}
