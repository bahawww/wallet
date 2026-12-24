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
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.ExchangeRatesRepository
import com.ivy.domain.features.Features
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.data.model.AccountData
import com.ivy.legacy.data.model.toCloseTimeRange
import com.ivy.legacy.utils.format
import com.ivy.ui.ComposeViewModel
import com.ivy.ui.R
import com.ivy.wallet.domain.action.settings.BaseCurrencyAct
import com.ivy.wallet.domain.action.viewmodel.account.AccountDataAct
import com.ivy.wallet.domain.action.wallet.CalcWalletBalanceAct
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@Stable
@SuppressLint("StaticFieldLeak")
@HiltViewModel
class AccountsViewModel @Inject constructor(
    @ApplicationContext
    private val context: Context,
    private val ivyContext: IvyWalletCtx,
    private val sharedPrefs: SharedPrefs,
    private val calcWalletBalanceAct: CalcWalletBalanceAct,
    private val baseCurrencyAct: BaseCurrencyAct,
    private val accountDataAct: AccountDataAct,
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
            totalBalanceWithExcluded = "",
            totalBalanceWithExcludedText = "",
            totalBalanceWithoutExcluded = "",
            totalBalanceWithoutExcludedText = "",
            reorderVisible = false,
            compactAccountsModeEnabled = false,
            hideTotalBalance = false,
        )
    )
    private var loadJob: Job? = null

    @Composable
    override fun uiState(): AccountsState {
        // Only while the tab is shown: this viewModel outlives it, and after all data is deleted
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
        }
    }

    /** Saves the whole order at once. The write event of the save reloads the tab. */
    private fun reorder(newOrder: List<AccountData>) {
        viewModelScope.launch {
            accountRepository.saveMany(
                newOrder.mapIndexed { index, accountData ->
                    accountData.account.copy(orderNum = index.toDouble())
                }
            )
        }
    }

    fun preload() {
        if (loadJob == null) onStart()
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
        val period = com.ivy.legacy.data.model.TimePeriod.currentMonth(
            startDayOfMonth = ivyContext.startDayOfMonth
        ) // this must be monthly
        val range = period.toRange(ivyContext.startDayOfMonth, timeConverter, timeProvider)

        val baseCurrencyCode = baseCurrencyAct(Unit)
        val accounts = accountRepository.findAll().toImmutableList()

        val includeTransfersInCalc =
            sharedPrefs.getBoolean(SharedPrefs.TRANSFERS_AS_INCOME_EXPENSE, false)

        val accountsDataList = accountDataAct(
            AccountDataAct.Input(
                accounts = accounts,
                range = range.toCloseTimeRange(),
                baseCurrency = baseCurrencyCode,
                includeTransfersInCalc = includeTransfersInCalc
            )
        )

        val totalBalanceWithExcludedAccounts = calcWalletBalanceAct(
            CalcWalletBalanceAct.Input(
                baseCurrency = baseCurrencyCode,
                withExcluded = true
            )
        ).toDouble()

        val totalBalanceWithoutExcludedAccounts = calcWalletBalanceAct(
            CalcWalletBalanceAct.Input(
                baseCurrency = baseCurrencyCode
            )
        ).toDouble()

        return AccountsState(
            isLoading = false,
            baseCurrency = baseCurrencyCode,
            accountsData = accountsDataList,
            totalBalanceWithExcluded = totalBalanceWithExcludedAccounts.toString(),
            totalBalanceWithExcludedText = context.getString(
                R.string.total,
                baseCurrencyCode,
                totalBalanceWithExcludedAccounts.format(
                    baseCurrencyCode
                )
            ),
            totalBalanceWithoutExcluded = totalBalanceWithoutExcludedAccounts.toString(),
            totalBalanceWithoutExcludedText = context.getString(
                R.string.total_exclusive,
                baseCurrencyCode,
                totalBalanceWithoutExcludedAccounts.format(
                    baseCurrencyCode
                )
            ),
            reorderVisible = false,
            compactAccountsModeEnabled = features.compactAccountsMode.isEnabled(context),
            hideTotalBalance = features.hideTotalBalance.isEnabled(context),
        )
    }
}
