package com.ivy.transactions

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.ivy.base.di.AppCoroutineScope
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.model.TransactionType
import com.ivy.base.threading.DispatchersProvider
import com.ivy.base.time.TimeProvider
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.db.dao.read.PlannedPaymentRuleDao
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.CategoryId
import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.Transaction
import com.ivy.data.model.Transfer
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.model.primitive.PositiveDouble
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.ExchangeRatesRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.domain.features.Features
import com.ivy.domain.money.MoneyContext
import com.ivy.domain.money.MoneyContextUseCase
import com.ivy.domain.money.currencyDecimals
import com.ivy.legacy.domain.undo.BillsUseCase
import com.ivy.legacy.domain.undo.UndoToken
import com.ivy.legacy.domain.undo.UndoUseCase
import com.ivy.domain.usecase.transaction.MonthlySpendingUseCase
import com.ivy.domain.usecase.account.AccountOrder
import com.ivy.domain.usecase.account.OpeningBalanceUseCase
import com.ivy.domain.usecase.category.CategoryTypesUseCase
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.ui.kit.kitInterval
import com.ivy.legacy.ui.kit.toKit
import com.ivy.legacy.ui.kit.toTimePeriod
import com.ivy.legacy.ui.kit.toUi
import com.ivy.navigation.Navigation
import com.ivy.navigation.TransactionsScreen
import com.ivy.ui.ComposeViewModel
import com.ivy.ui.kit.kitCardColor
import com.ivy.ui.kit.model.KitPeriod
import com.ivy.ui.kit.model.days
import com.ivy.wallet.domain.action.global.StartDayOfMonthAct
import com.ivy.wallet.domain.deprecated.logic.WalletAccountLogic
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.util.UUID
import javax.inject.Inject
import com.ivy.legacy.datamodel.Account as LegacyAccount

@Stable
@HiltViewModel
class TransactionsViewModel @Inject constructor(
    private val ivyContext: IvyWalletCtx,
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val transactionRepository: TransactionRepository,
    private val plannedPaymentRuleDao: PlannedPaymentRuleDao,
    private val exchangeRatesRepository: ExchangeRatesRepository,
    private val moneyContext: MoneyContextUseCase,
    private val categoryTypes: CategoryTypesUseCase,
    private val accountOrder: AccountOrder,
    private val monthlySpending: MonthlySpendingUseCase,
    private val billsUseCase: BillsUseCase,
    private val undoUseCase: UndoUseCase,
    private val openingBalanceUseCase: OpeningBalanceUseCase,
    private val accountLogic: WalletAccountLogic,
    private val startDayOfMonthAct: StartDayOfMonthAct,
    private val dataObserver: DataObserver,
    private val timeProvider: TimeProvider,
    private val features: Features,
    private val sharedPrefs: SharedPrefs,
    private val dispatchers: DispatchersProvider,
    private val navigation: Navigation,
    @AppCoroutineScope private val appScope: CoroutineScope,
) : ComposeViewModel<TransactionsState, TransactionsEvent>() {

    /** What the last load read, for the sheets and for the next screen. */
    private var data: PageData? = null
    private var state by mutableStateOf(initialState())

    /** The screen that was asked for, null before the first one. */
    private var shown: TransactionsScreen? = null
    private var loadJob: Job? = null

    @Composable
    override fun uiState(): TransactionsState {
        LaunchedEffect(Unit) {
            // The rates of a new installation arrive after the first totals are calculated
            exchangeRatesRepository.findAll().distinctUntilChanged().drop(1).collect { reload() }
        }

        LaunchedEffect(Unit) {
            dataObserver.writeEvents.collect { event ->
                if (event is DataWriteEvent.TransactionsChange) reload()
            }
        }

        val colored = features.showAccountColorsInTransactions.asEnabledState()
        val current = state
        return remember(current, colored) { if (colored) current.withAccountColors() else current }
    }

    /** Call it when [screen] comes into view. */
    fun start(screen: TransactionsScreen) {
        shown = screen
        // Coming back to the same screen keeps its content until the fresh one is ready
        if (screen != state.screen || state.isLoading) state = openingState(screen)
        reload()
    }

    /** What is known about the [screen] before it is read: the name and the balance it came from. */
    fun openingState(screen: TransactionsScreen): TransactionsState {
        val previous = state
        val startDay = ivyContext.startDayOfMonth
        val period = ivyContext.selectedPeriod.toKit(startDay)
        return initialState().copy(
            screen = screen,
            account = screen.accountId?.let { openingAccount(it, period, startDay) },
            category = openingCategory(screen),
            isNextOpen = previous.isNextOpen,
            accounts = previous.accounts,
            firstYear = previous.firstYear,
            monthlySpending = previous.monthlySpending,
        )
    }

    private fun initialState(): TransactionsState {
        val startDay = ivyContext.startDayOfMonth
        return TransactionsState(
            screen = TransactionsScreen(),
            period = ivyContext.selectedPeriod.toKit(startDay),
            startDay = startDay,
            isLoading = true,
            account = null,
            category = null,
            late = persistentListOf(),
            next = persistentListOf(),
            isNextFoldable = false,
            isNextOpen = false,
            history = persistentListOf(),
            accounts = persistentListOf(),
            openBill = null,
            firstYear = timeProvider.localDateNow().year,
            monthlySpending = persistentMapOf(),
        )
    }

    private fun openingAccount(id: UUID, period: KitPeriod, startDay: Int): AccountContent? {
        val known = ivyContext.accountsData.find { it.account.id.value == id }
        val account = known?.account
            ?: data?.accounts?.find { it.id.value == id }
            ?: return null
        val unfilled = unfilledAccounts()
        val today = timeProvider.localDateNow()
        val days = period.days(startDay, today, first = null)
        // The balance of the row is the one of today
        val balance = known?.balance?.takeIf { today in days && id !in unfilled }
        val converted = known?.balanceBaseCurrency
        return AccountContent(
            account = account.toUi(),
            number = balance,
            label = when {
                converted != null -> BalanceLabel.Foreign
                !account.includeInBalance -> BalanceLabel.Outside
                else -> BalanceLabel.Balance
            },
            end = days.to,
            converted = converted.takeIf { balance != null },
            balance = known?.balance ?: 0.0,
            income = 0.0,
            expense = 0.0,
            countsTransfers = countsTransfers(),
            isBalanceMissing = id in unfilled,
            isNewApp = unfilled.isNotEmpty(),
            hasNoTransactions = false,
            isCurrent = today in days,
            transferTo = null,
        )
    }

    private fun openingCategory(screen: TransactionsScreen): CategoryContent? {
        if (screen.isAccountPage()) return null
        val kind = screen.categoryKind()
        val id = screen.categoryId?.takeIf { kind == CategoryKind.Normal }
        val category = id?.let { ivyContext.categoryMap[it] ?: data?.categories?.find { c -> c.id.value == it } }
        val type = when (kind) {
            CategoryKind.Transfer -> TransactionType.TRANSFER
            CategoryKind.Unspecified -> TransactionType.EXPENSE
            CategoryKind.Normal -> id?.let { data?.categoryTypes?.get(CategoryId(it)) }
                ?: screen.transactionType
                ?: TransactionType.EXPENSE
        }
        return CategoryContent(
            kind = kind,
            name = category?.name?.value,
            icon = category?.icon?.id,
            type = type,
            total = null,
            income = 0.0,
            expense = 0.0,
        )
    }

    override fun onEvent(event: TransactionsEvent) {
        when (event) {
            is TransactionsEvent.SetPeriod -> select(event.period)
            is TransactionsEvent.MoveMonth -> moveMonth(event.months)
            TransactionsEvent.ToggleNext -> state = state.copy(isNextOpen = !state.isNextOpen)
            is TransactionsEvent.PayBill -> write(event.onResult) { billsUseCase.pay(event.id) }
            is TransactionsEvent.SkipBill -> write(event.onResult) { billsUseCase.skip(listOf(event.id)) }
            is TransactionsEvent.SkipAll -> write(event.onResult) { billsUseCase.skip(event.ids) }
            is TransactionsEvent.EditBalance -> editBalance(event)
            is TransactionsEvent.FillBalance -> fillBalance(event)
            is TransactionsEvent.LoadSpending -> viewModelScope.launch { loadSpending(event.year) }
            else -> onBillEvent(event)
        }
    }

    private fun onBillEvent(event: TransactionsEvent) {
        when (event) {
            is TransactionsEvent.OpenBill -> openBill(event.id)
            TransactionsEvent.CloseBill -> state = state.copy(openBill = null)
            is TransactionsEvent.SetBillAmount -> setBillAmount(event.amount)
            is TransactionsEvent.SetBillTime -> changeBill { it.copy(time = event.time) }
            is TransactionsEvent.SetBillNote -> changeBill { it.copy(note = event.note.takeIf(String::isNotBlank)) }
            is TransactionsEvent.SetBillAccount -> setBillAccount(event.accountId, event.onNoRate)
            is TransactionsEvent.PayOpenBill -> payOpenBill(event.onResult)
            else -> Unit
        }
    }

    private fun select(period: KitPeriod) {
        ivyContext.updateSelectedPeriodInMemory(period.toTimePeriod(state.startDay))
        reload()
    }

    /** Nothing happens when the period is not a month. */
    private fun moveMonth(months: Long) {
        // A second swipe can come before the numbers of the first one
        val selected = ivyContext.selectedPeriod.toKit(state.startDay)
        if (selected is KitPeriod.Month) select(KitPeriod.Month(selected.name.plusMonths(months)))
    }

    /** A slower load of another period or screen never overwrites a newer one. */
    private fun reload() {
        val screen = shown ?: return
        loadJob?.cancel()
        loadJob = viewModelScope.launch { load(screen) }
    }

    private suspend fun load(screen: TransactionsScreen) {
        ivyContext.initSelectedPeriodInMemory(startDayOfMonth = startDayOfMonthAct(Unit))
        val startDay = startDayOfMonthAct(Unit)
        val period = ivyContext.selectedPeriod.toKit(startDay)
        val loaded = read()
        val page = withContext(dispatchers.default) { loaded.page(screen, period, startDay) }
        currentCoroutineContext()[Job]?.takeIf { it.isActive } ?: return
        if (page == null) {
            // Deleted from a screen on top of this one, or before it was opened
            if (navigation.currentScreen == screen) navigation.back()
            return
        }
        data = loaded
        val today = loaded.money.today
        // All at once: the screen never mixes the numbers of two loads
        state = state.copy(
            screen = screen,
            period = period,
            startDay = startDay,
            isLoading = false,
            account = page.account,
            category = page.category,
            late = page.late,
            next = page.next,
            isNextFoldable = page.isNextFoldable,
            history = page.history,
            accounts = loaded.accounts.map { it.toUi() }.toImmutableList(),
            firstYear = loaded.transactions.minOfOrNull { loaded.money.dayOf(it.time) }?.year ?: today.year,
        )
    }

    private suspend fun read(): PageData {
        val accounts = accountRepository.findAll()
        val transactions = transactionRepository.findAllWithOpening()
        val money = moneyContext()
        val unfilled = unfilledAccounts()
        return PageData(
            accounts = accountOrder.sorted(accounts, balances = null, newApp = unfilled.isNotEmpty()),
            categories = categoryRepository.findAll(),
            categoryTypes = categoryTypes(),
            transactions = transactions,
            money = money,
            zone = timeProvider.getZoneId(),
            intervals = plannedPaymentRuleDao.findAll().associate {
                it.id to kitInterval(it.intervalN, it.intervalType, it.oneTime)
            },
            unfilled = unfilled,
            countsTransfers = countsTransfers(),
        )
    }

    private fun countsTransfers(): Boolean = sharedPrefs.getBoolean(
        SharedPrefs.TRANSFERS_AS_INCOME_EXPENSE,
        SharedPrefs.TRANSFERS_AS_INCOME_EXPENSE_DEFAULT,
    )

    private fun unfilledAccounts(): Set<UUID> =
        sharedPrefs.getString(SharedPrefs.ACCOUNTS_WITHOUT_BALANCE, "").orEmpty()
            .split(",")
            .mapNotNull { runCatching { UUID.fromString(it) }.getOrNull() }
            .toSet()

    private suspend fun loadSpending(year: Int) {
        val spending = monthlySpending(year)
        state = state.copy(
            firstYear = spending.firstYear,
            monthlySpending = (state.monthlySpending + spending.months).toImmutableMap(),
        )
    }

    private fun openBill(id: UUID) {
        val bill = (state.late + state.next).find { it.id == id } ?: return
        val transaction = data?.transactions?.find { it.id.value == id } ?: return
        val account = when (transaction) {
            is Income -> transaction.account
            is Expense -> transaction.account
            is Transfer -> transaction.fromAccount
        }
        state = state.copy(
            openBill = BillDraft(bill, account.value, time = null, note = transaction.description?.value),
        )
    }

    private fun changeBill(change: (BillDraft) -> BillDraft) {
        state = state.copy(openBill = state.openBill?.let(change))
    }

    private fun setBillAmount(amount: Double) {
        val money = data?.money ?: return
        changeBill { draft ->
            val asset = AssetCode.unsafe(draft.bill.currency)
            val converted = money.inBase(amount.toBigDecimal(), asset).toDouble()
                .takeIf { asset != money.base }
            draft.copy(bill = draft.bill.copy(amount = amount, converted = converted))
        }
    }

    /** Another currency: the amount at the rate of today. Without a rate the account stays. */
    private fun setBillAccount(accountId: UUID, onNoRate: () -> Unit) {
        val money = data?.money ?: return
        val account = data?.accounts?.find { it.id == AccountId(accountId) }
        val bill = state.openBill?.bill
        if (account == null || bill == null) return
        val amount = money.inCurrency(bill.amount, AssetCode.unsafe(bill.currency), account.asset)
        if (amount == null) {
            onNoRate()
        } else {
            val converted = money.inBase(amount.toBigDecimal(), account.asset).toDouble()
                .takeIf { account.asset != money.base }
            changeBill {
                it.copy(
                    accountId = accountId,
                    bill = it.bill.copy(
                        amount = amount,
                        currency = account.asset.code,
                        account = account.name.value,
                        converted = converted,
                    )
                )
            }
        }
    }

    /** Null without a rate. */
    private fun MoneyContext.inCurrency(amount: Double, from: AssetCode, to: AssetCode): Double? {
        if (from == to) return amount
        val inBase = toBase(value(amount, from))
        val one = toBase(value(1.0, to))
        return if (inBase == null || one == null) {
            null
        } else {
            inBase.divide(one, MathContext.DECIMAL64)
                .setScale(currencyDecimals(to.code), RoundingMode.HALF_UP)
                .toDouble()
        }
    }

    private fun value(amount: Double, asset: AssetCode): PositiveValue =
        PositiveValue(PositiveDouble.unsafe(amount), asset)

    private fun payOpenBill(onResult: (WriteResult) -> Unit) {
        val draft = state.openBill ?: return
        state = state.copy(openBill = null)
        write(onResult) { billsUseCase.pay(draft.bill.id) { it.changedBy(draft) } }
    }

    private fun Transaction.changedBy(draft: BillDraft): Transaction {
        val account = draft.accountId?.let(::AccountId)
        val changed = value(draft.bill.amount, AssetCode.unsafe(draft.bill.currency))
        val note = draft.note?.let { NotBlankTrimmedString.from(it).getOrNull() }
        val date = draft.time?.let { time -> time.atZone(timeProvider.getZoneId()).toInstant() } ?: time
        return when (this) {
            is Income -> copy(value = changed, account = account ?: this.account, description = note, time = date)
            is Expense -> copy(value = changed, account = account ?: this.account, description = note, time = date)
            is Transfer -> copy(
                fromValue = changed,
                // In the same currency the other side gets as much
                toValue = if (toValue.asset == fromValue.asset) changed else toValue,
                fromAccount = account ?: fromAccount,
                description = note,
                time = date,
            )
        }
    }

    /** The difference to what the account has now becomes a transaction. No difference: nothing. */
    private fun editBalance(event: TransactionsEvent.EditBalance) {
        val data = data ?: return
        val account = data.accounts.find { it.id.value == state.screen.accountId } ?: return
        val missing = (data.balanceToday(account.id) - BigDecimal.valueOf(event.balance))
            .setScale(currencyDecimals(account.asset.code), RoundingMode.HALF_UP)
        if (missing.signum() != 0) {
            write(event.onResult) {
                accountLogic.adjustBalance(
                    account = account.toLegacy(),
                    // Only the difference of the two counts, so it is taken exactly
                    actualBalance = missing.toDouble(),
                    newBalance = 0.0,
                    adjustTransactionTitle = event.title,
                )
                null
            }
        }
    }

    private fun Account.toLegacy(): LegacyAccount = LegacyAccount(
        name = name.value,
        color = color.value,
        currency = asset.code,
        icon = icon?.id,
        orderNum = orderNum,
        includeInBalance = includeInBalance,
        id = id.value,
    )

    private fun fillBalance(event: TransactionsEvent.FillBalance) {
        val account = data?.accounts?.find { it.id.value == state.screen.accountId } ?: return
        write(event.onResult) {
            openingBalanceUseCase.setBalance(
                account = account,
                target = BigDecimal.valueOf(event.balance),
                title = NotBlankTrimmedString.unsafe(event.title),
            )
            null
        }
    }

    /** In the scope of the app: it is saved and can be undone also after this screen is gone. */
    private fun write(onResult: (WriteResult) -> Unit, change: suspend () -> UndoToken?) {
        appScope.launch {
            val result = try {
                val token = change()
                WriteResult.Done(token?.let(::undoOf))
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                Timber.e(e)
                WriteResult.Failed { write(onResult, change) }
            }
            withContext(dispatchers.main) { onResult(result) }
        }
    }

    private fun undoOf(token: UndoToken): (onFailed: () -> Unit) -> Unit = { onFailed ->
        undoUseCase.launch(token, onFailed)
    }
}

private fun TransactionsState.withAccountColors(): TransactionsState {
    val colors = accounts.associate { it.id to kitCardColor(it.name, it.color).tile }
    return copy(
        history = history.map { day ->
            day.copy(rows = day.rows.map { it.copy(accountColor = colors[it.accountId]) })
        }.toImmutableList()
    )
}
