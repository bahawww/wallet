package com.ivy.accounts

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import arrow.core.raise.either
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.time.TimeConverter
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.model.Account
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.model.primitive.PositiveDouble
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.ExchangeRatesRepository
import com.ivy.domain.money.MoneyContext
import com.ivy.domain.money.MoneyContextUseCase
import com.ivy.domain.usecase.account.AccountOrder
import com.ivy.domain.usecase.account.OpeningBalanceUseCase
import com.ivy.legacy.ui.kit.toUi
import com.ivy.ui.ComposeViewModel
import com.ivy.ui.R
import com.ivy.wallet.domain.action.account.CalcAccBalanceAct
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalTime
import java.time.YearMonth
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.sign

@HiltViewModel
class BalanceForecastViewModel @Inject constructor(
    @ApplicationContext
    private val context: Context,
    private val duePaymentsAct: DuePaymentsAct,
    private val accountRepository: AccountRepository,
    private val calcAccBalanceAct: CalcAccBalanceAct,
    private val openingBalance: OpeningBalanceUseCase,
    private val accountOrder: AccountOrder,
    private val moneyContext: MoneyContextUseCase,
    private val sharedPrefs: SharedPrefs,
    private val dataObserver: DataObserver,
    private val exchangeRatesRepository: ExchangeRatesRepository,
    private val timeConverter: TimeConverter,
) : ComposeViewModel<BalanceForecastState, BalanceForecastEvent>() {
    private var state by mutableStateOf(
        BalanceForecastState(
            baseCurrency = "",
            months = null,
            isNothingFilled = false,
            toFill = null,
            failed = null,
        )
    )
    private var loadJob: Job? = null

    @Composable
    override fun uiState(): BalanceForecastState {
        LaunchedEffect(Unit) {
            dataObserver.writeEvents.collect { event ->
                when (event) {
                    is DataWriteEvent.AccountChange, DataWriteEvent.TransactionsChange -> load()
                    else -> Unit
                }
            }
        }

        // Also when the screen is shown again: what is there stays until the new numbers are
        LaunchedEffect(Unit) {
            load()
        }

        LaunchedEffect(Unit) {
            exchangeRatesRepository.findAll().distinctUntilChanged().drop(1).collect { load() }
        }

        return state
    }

    override fun onEvent(event: BalanceForecastEvent) {
        when (event) {
            is BalanceForecastEvent.FillBalance -> fill(event)
            BalanceForecastEvent.FailureShown -> state = state.copy(failed = null)
        }
    }

    private fun fill(event: BalanceForecastEvent.FillBalance) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.Default) {
                    accountRepository.findById(event.account)?.let { account ->
                        openingBalance.setBalance(
                            account = account,
                            target = event.amount.toBigDecimal(),
                            title = NotBlankTrimmedString.unsafe(
                                context.getString(R.string.k3_account_opening)
                            ),
                        )
                    }
                }
            }.onFailure { state = state.copy(failed = event) }
            load()
        }
    }

    private fun load() {
        // A slower earlier load must not overwrite this one
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val loaded = withContext(Dispatchers.Default) { read() }
            state = loaded.copy(failed = state.failed)
        }
    }

    private suspend fun read(): BalanceForecastState {
        val money = moneyContext()
        val accounts = accountRepository.findAll()
        val withoutBalance = sharedPrefs.getString(SharedPrefs.ACCOUNTS_WITHOUT_BALANCE, "")
            .orEmpty()
            .split(",")
        val (unfilled, filled) = accounts.filter { it.includeInBalance }
            .partition { it.id.value.toString() in withoutBalance }
        val total = filled.sumOf { balanceInBase(it, money) }
        val until = with(timeConverter) {
            YearMonth.from(money.today)
                .plusMonths(ForecastMonths - 1L)
                .atEndOfMonth()
                .atTime(LocalTime.MAX)
                .toUTC()
        }
        val due = duePaymentsAct(until = until, baseCurrency = money.base.code).payments
        return BalanceForecastState(
            baseCurrency = money.base.code,
            months = forecast(total, due, money.today, money.base.code) {
                money.inBase(it.amount, it.currency)
            },
            isNothingFilled = unfilled.isNotEmpty() && filled.isEmpty(),
            // The same as the one of the page of the accounts
            toFill = accountOrder.sorted(accounts, balances = null, newApp = true)
                .lastOrNull { it in unfilled }
                ?.toUi(),
            failed = null,
        )
    }

    /** An account without a rate counts as zero. */
    private suspend fun balanceInBase(account: Account, money: MoneyContext): Double {
        val balance = calcAccBalanceAct(CalcAccBalanceAct.Input(account)).balance.toDouble()
        return (money.inBase(abs(balance), account.asset.code) ?: 0.0) * balance.sign
    }

    private fun MoneyContext.inBase(amount: Double, currency: String): Double? {
        val value = either {
            PositiveValue(
                amount = PositiveDouble.from(amount).bind(),
                asset = AssetCode.from(currency).bind(),
            )
        }.getOrNull()
        return value?.let(toBase)?.toDouble()
    }
}
