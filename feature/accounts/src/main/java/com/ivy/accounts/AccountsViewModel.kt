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
import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeProvider
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.model.primitive.PositiveDouble
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.ExchangeRatesRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.domain.features.Features
import com.ivy.domain.money.MoneyContext
import com.ivy.domain.money.MoneyContextUseCase
import com.ivy.domain.money.entries
import com.ivy.domain.money.expense
import com.ivy.domain.usecase.account.AccountOrder
import com.ivy.domain.usecase.account.OpeningBalanceUseCase
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.WalletSnapshot
import com.ivy.legacy.data.model.AccountData
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.data.model.toCloseTimeRange
import com.ivy.legacy.domain.action.settings.UpdateSettingsAct
import com.ivy.legacy.ui.kit.toKit
import com.ivy.legacy.ui.kit.toUi
import com.ivy.ui.ComposeViewModel
import com.ivy.ui.R
import com.ivy.ui.kit.model.AccountUi
import com.ivy.ui.kit.model.days
import com.ivy.wallet.domain.action.viewmodel.account.AccountDataAct
import com.ivy.wallet.domain.action.settings.SettingsAct
import com.ivy.wallet.domain.action.viewmodel.home.HasTrnsAct
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.LocalTime
import java.time.YearMonth
import java.util.UUID
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class AccountsViewModel @Inject constructor(
    @ApplicationContext
    private val context: Context,
    private val ivyContext: IvyWalletCtx,
    private val accountRepository: AccountRepository,
    private val transactionRepository: TransactionRepository,
    private val accountDataAct: AccountDataAct,
    private val duePaymentsAct: DuePaymentsAct,
    private val hasTrnsAct: HasTrnsAct,
    private val settingsAct: SettingsAct,
    private val updateSettingsAct: UpdateSettingsAct,
    private val openingBalance: OpeningBalanceUseCase,
    private val accountOrder: AccountOrder,
    private val moneyContext: MoneyContextUseCase,
    private val sharedPrefs: SharedPrefs,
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
            accounts = persistentListOf(),
            isNewApp = false,
            toFill = null,
            total = 0.0,
            spent = null,
            monthEnd = 0.0,
            dueOut = 0.0,
            reserve = 0.0,
            isOwnOrder = false,
            isCompact = false,
            failed = null,
        )
    )
    private var loadJob: Job? = null
    private var lastByBalanceIds: List<UUID>? = null
    private var lastSnapshot: WalletSnapshot? = null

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
            is AccountsEvent.FillBalance -> fill(event)
            is AccountsEvent.SetReserve -> setReserve(event)
            is AccountsEvent.Reorder -> reorder(event)
            AccountsEvent.OrderByBalance -> orderByBalance()
            AccountsEvent.FailureShown -> state = state.copy(failed = null)
        }
    }

    private fun fill(event: AccountsEvent.FillBalance) {
        save(event) {
            val account = accountRepository.findById(AccountId(event.accountId)) ?: return@save
            openingBalance.setBalance(
                account = account,
                target = event.amount.toBigDecimal(),
                title = NotBlankTrimmedString.unsafe(context.getString(R.string.k3_account_opening)),
            )
        }
    }

    private fun setReserve(event: AccountsEvent.SetReserve) {
        state = state.copy(reserve = event.amount)
        save(event) {
            val settings = settingsAct.getSettings()
            updateSettingsAct(settings.copy(bufferAmount = event.amount.toBigDecimal()))
        }
    }

    private fun reorder(event: AccountsEvent.Reorder) {
        val previousSnapshot = ivyContext.walletSnapshot
        val previousLastSnapshot = lastSnapshot
        val known = state.accounts.associateBy { it.id }
        val reordered = event.ids.mapNotNull(known::get).toImmutableList()
        state = state.copy(
            accounts = reordered,
            isOwnOrder = true,
        )
        publishSnapshot(
            WalletSnapshot(
                orderedIds = event.ids,
                isOwnOrder = true,
                accounts = lastSnapshot?.accounts?.let { old ->
                    val byId = old.associateBy { it.id }
                    event.ids.mapNotNull(byId::get)
                },
                baseCurrency = lastSnapshot?.baseCurrency,
                unfilled = lastSnapshot?.unfilled.orEmpty(),
                isNewApp = lastSnapshot?.isNewApp ?: state.isNewApp,
                ratedIds = lastSnapshot?.ratedIds,
                balancesSeq = lastSnapshot?.balancesSeq ?: 0L,
            )
        )
        save(
            event,
            onFailure = {
                lastSnapshot = previousLastSnapshot
                ivyContext.updateWalletSnapshot(previousSnapshot)
            },
        ) {
            val wasOwn = sharedPrefs.getBoolean(SharedPrefs.ACCOUNTS_OWN_ORDER, false)
            // Before the accounts: their write reloads the screen, which has to read it
            sharedPrefs.putBoolean(SharedPrefs.ACCOUNTS_OWN_ORDER, true)
            runCatching { saveOrder(event.ids) }
                .onFailure { sharedPrefs.putBoolean(SharedPrefs.ACCOUNTS_OWN_ORDER, wasOwn) }
                .getOrThrow()
        }
    }

    /** The front card has 0. */
    private suspend fun saveOrder(ids: List<UUID>) {
        val accounts = accountRepository.findAll().associateBy { it.id.value }
        accountRepository.saveMany(
            ids.mapNotNull(accounts::get)
                .mapIndexed { index, account -> account.copy(orderNum = index.toDouble()) }
        )
    }

    private fun orderByBalance() {
        val previousSnapshot = ivyContext.walletSnapshot
        val previousLastSnapshot = lastSnapshot
        val nextIds = lastByBalanceIds ?: state.accounts.map { it.id }
        val known = state.accounts.associateBy { it.id }
        state = state.copy(
            accounts = nextIds.mapNotNull(known::get).toImmutableList(),
            isOwnOrder = false,
        )
        publishSnapshot(
            WalletSnapshot(
                orderedIds = nextIds,
                isOwnOrder = false,
                accounts = lastSnapshot?.accounts?.let { old ->
                    val byId = old.associateBy { it.id }
                    nextIds.mapNotNull(byId::get)
                },
                baseCurrency = lastSnapshot?.baseCurrency,
                unfilled = lastSnapshot?.unfilled.orEmpty(),
                isNewApp = lastSnapshot?.isNewApp ?: state.isNewApp,
                ratedIds = lastSnapshot?.ratedIds,
                balancesSeq = lastSnapshot?.balancesSeq ?: 0L,
            )
        )
        save(
            AccountsEvent.OrderByBalance,
            onFailure = {
                lastSnapshot = previousLastSnapshot
                ivyContext.updateWalletSnapshot(previousSnapshot)
            },
        ) {
            sharedPrefs.putBoolean(SharedPrefs.ACCOUNTS_OWN_ORDER, false)
            dataObserver.post(DataWriteEvent.TransactionsChange)
        }
    }

    private fun publishSnapshot(snapshot: WalletSnapshot) {
        lastSnapshot = snapshot
        ivyContext.updateWalletSnapshot(snapshot)
    }

    /** A save that fails leaves what was there before, which the next load shows again. */
    private fun save(
        event: AccountsEvent,
        onFailure: () -> Unit = {},
        write: suspend () -> Unit,
    ) {
        viewModelScope.launch {
            runCatching { withContext(Dispatchers.Default) { write() } }
                .onFailure {
                    onFailure()
                    state = state.copy(failed = event)
                }
            // A load that began before the save has the old values
            onStart()
        }
    }

    private fun onStart() {
        // A slower earlier load must not overwrite this one
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val basics = withContext(Dispatchers.Default) { readBasics() }
            // Only the first time: a reload keeps the numbers until the new ones are there
            if (state.isLoading) {
                state = basics.cards().copy(failed = state.failed)
            }
            val loaded = withContext(Dispatchers.Default) { count(basics) }
            state = loaded.copy(failed = state.failed)
        }
    }

    /** What is known before any balance is calculated. */
    private suspend fun readBasics(): Basics {
        val loadSeq = ivyContext.nextLoadSeq()
        val accounts = accountRepository.findAll()
        val withoutBalance = sharedPrefs.getString(SharedPrefs.ACCOUNTS_WITHOUT_BALANCE, "")
            .orEmpty()
            .split(",")
        val unfilled = accounts.map { it.id }.filter { it.value.toString() in withoutBalance }.toSet()
        return Basics(
            accounts = accounts,
            unfilled = unfilled,
            isNewApp = !hasTrnsAct(Unit) || unfilled.isNotEmpty(),
            money = moneyContext(),
            isCompact = features.compactAccountsMode.isEnabled(context),
            loadSeq = loadSeq,
        )
    }

    private fun Basics.cards(): AccountsState {
        val sorted = accountOrder.sorted(accounts, balances = null, newApp = isNewApp)
        return state.copy(
            baseCurrency = money.base.code,
            accounts = sorted.map { it.toUi() }.toImmutableList(),
            isNewApp = isNewApp,
            toFill = toFill(sorted),
            isOwnOrder = isOwnOrder(),
            isCompact = isCompact,
        )
    }

    private suspend fun count(basics: Basics): AccountsState {
        val money = basics.money
        val balances = balances(basics)
        ivyContext.accountsData = balances
        val data = balances.associateBy { it.account.id }
        val inBase = data.mapNotNull { (id, account) ->
            val balance = if (account.account.asset == money.base) {
                account.balance
            } else {
                account.balanceBaseCurrency
            }
            balance?.let { id to it }
        }.toMap()
        val byBalance = basics.accounts.sortedWith(
            compareByDescending<Account> { inBase[it.id] ?: 0.0 }
                .thenBy { it.orderNum }
        )
        val sorted = accountOrder.sorted(
            accounts = basics.accounts,
            balances = inBase.mapValues { it.value.toBigDecimal() },
            newApp = basics.isNewApp,
        )
        val total = sorted
            .filter { it.includeInBalance && it.id !in basics.unfilled }
            .sumOf { inBase[it.id] ?: 0.0 }
        val due = duePaymentsAct(until = endOfMonth(), baseCurrency = money.base.code).payments
        val dueOut = money.sum(due.filter { it.type == TransactionType.EXPENSE })
        val dueIn = money.sum(due.filter { it.type == TransactionType.INCOME })
        val nothingFilled = sorted.isNotEmpty() && sorted.all { it.id in basics.unfilled }
        val accountUis = sorted.map { account ->
            val loaded = data[account.id]?.takeIf { account.id !in basics.unfilled }
            account.toUi(
                balance = loaded?.balance,
                converted = loaded?.balanceBaseCurrency,
            )
        }.toImmutableList()
        lastByBalanceIds = byBalance.map { it.id.value }
        publishSnapshot(
            WalletSnapshot(
                orderedIds = sorted.map { it.id.value },
                isOwnOrder = isOwnOrder(),
                accounts = accountUis,
                baseCurrency = money.base.code,
                unfilled = basics.unfilled.map { it.value }.toSet(),
                isNewApp = basics.isNewApp,
                ratedIds = inBase.keys.map { it.value }.toSet(),
                balancesSeq = basics.loadSeq,
            )
        )

        return basics.cards().copy(
            isLoading = false,
            accounts = accountUis,
            total = total,
            spent = if (nothingFilled) spentInPeriod(money) else null,
            monthEnd = total + dueIn - dueOut,
            dueOut = dueOut,
            reserve = settingsAct.getSettings().bufferAmount.toDouble(),
        )
    }

    private suspend fun balances(basics: Basics): ImmutableList<AccountData> {
        val month = TimePeriod.currentMonth(startDayOfMonth = ivyContext.startDayOfMonth)
            .toRange(ivyContext.startDayOfMonth, timeConverter, timeProvider)
        return accountDataAct(
            AccountDataAct.Input(
                accounts = basics.accounts.toImmutableList(),
                range = month.toCloseTimeRange(),
                baseCurrency = basics.money.base.code,
            )
        )
    }

    private fun isOwnOrder(): Boolean =
        sharedPrefs.getBoolean(SharedPrefs.ACCOUNTS_OWN_ORDER, false)

    /** The last moment of this calendar month, whatever day the period of the user starts on. */
    private fun endOfMonth(): Instant = with(timeConverter) {
        YearMonth.from(timeProvider.localDateNow()).atEndOfMonth().atTime(LocalTime.MAX).toUTC()
    }

    /** In the base currency. An amount without a rate counts as zero. */
    private fun MoneyContext.sum(payments: List<DuePayment>): Double = payments.sumOf { payment ->
        val value = either {
            PositiveValue(
                amount = PositiveDouble.from(payment.amount).bind(),
                asset = AssetCode.from(payment.currency).bind(),
            )
        }.getOrNull()
        value?.let(toBase)?.toDouble() ?: 0.0
    }

    private suspend fun spentInPeriod(money: MoneyContext): Double {
        val transactions = transactionRepository.findAll()
        val startDay = ivyContext.startDayOfMonth
        val period = ivyContext.selectedPeriod.toKit(startDay).days(
            startDay = startDay,
            today = money.today,
            first = transactions.minOfOrNull { money.dayOf(it.time) },
        )
        return transactions
            .entries(money.today, money.knownCategories, money.dayOf, money.toBase)
            .expense(period)
            .toDouble()
    }
}

/** The back card of those without a balance, but none that is kept out of the total. */
private fun Basics.toFill(sorted: List<Account>): AccountUi? =
    sorted.lastOrNull { it.includeInBalance && it.id in unfilled }?.toUi()

private class Basics(
    val accounts: List<Account>,
    val unfilled: Set<AccountId>,
    val isNewApp: Boolean,
    val money: MoneyContext,
    val isCompact: Boolean,
    val loadSeq: Long,
)
