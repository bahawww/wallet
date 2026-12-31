package com.ivy.home

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.ivy.base.di.AppCoroutineScope
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.threading.DispatchersProvider
import com.ivy.base.time.TimeProvider
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.db.dao.read.PlannedPaymentRuleDao
import com.ivy.data.model.AccountId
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
import com.ivy.domain.money.PeriodRules
import com.ivy.domain.money.currencyDecimals
import com.ivy.domain.usecase.account.AccountOrder
import com.ivy.domain.usecase.account.OpeningBalanceUseCase
import com.ivy.domain.usecase.planned.NextPlannedPayment
import com.ivy.domain.usecase.transaction.MonthlySpendingUseCase
import com.ivy.home.customerjourney.CustomerJourneyCardModel
import com.ivy.home.customerjourney.CustomerJourneyCardsProvider
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.data.model.AccountData
import com.ivy.legacy.data.model.InsightPage
import com.ivy.legacy.data.model.MainTab
import com.ivy.legacy.domain.action.budget.CurrentBudgetsAct
import com.ivy.legacy.domain.action.budget.totals
import com.ivy.legacy.domain.undo.BillsUseCase
import com.ivy.legacy.domain.undo.UndoToken
import com.ivy.legacy.domain.undo.UndoUseCase
import com.ivy.legacy.ui.kit.kitInterval
import com.ivy.legacy.ui.kit.toKit
import com.ivy.legacy.ui.kit.toTimePeriod
import com.ivy.navigation.Navigation
import com.ivy.ui.ComposeViewModel
import com.ivy.ui.kit.kitCardColor
import com.ivy.ui.kit.model.KitPeriod
import com.ivy.wallet.domain.action.account.AccountsAct
import com.ivy.wallet.domain.action.global.StartDayOfMonthAct
import com.ivy.wallet.domain.action.settings.SettingsAct
import com.ivy.wallet.domain.action.viewmodel.home.ShouldHideBalanceAct
import com.ivy.wallet.domain.action.viewmodel.home.UpdateAccCacheAct
import com.ivy.wallet.domain.action.viewmodel.home.UpdateCategoriesCacheAct
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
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

@Stable
@HiltViewModel
class HomeViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val ivyContext: IvyWalletCtx,
    private val accountRepository: AccountRepository,
    private val transactionRepository: TransactionRepository,
    private val categoryRepository: CategoryRepository,
    private val plannedPaymentRuleDao: PlannedPaymentRuleDao,
    private val exchangeRatesRepository: ExchangeRatesRepository,
    private val moneyContext: MoneyContextUseCase,
    private val accountOrder: AccountOrder,
    private val nextPlannedPayment: NextPlannedPayment,
    private val currentBudgets: CurrentBudgetsAct,
    private val monthlySpending: MonthlySpendingUseCase,
    private val customerJourneyLogic: CustomerJourneyCardsProvider,
    private val billsUseCase: BillsUseCase,
    private val undoUseCase: UndoUseCase,
    private val openingBalanceUseCase: OpeningBalanceUseCase,
    private val settingsAct: SettingsAct,
    private val accountsAct: AccountsAct,
    private val updateAccCacheAct: UpdateAccCacheAct,
    private val updateCategoriesCacheAct: UpdateCategoriesCacheAct,
    private val startDayOfMonthAct: StartDayOfMonthAct,
    private val shouldHideBalanceAct: ShouldHideBalanceAct,
    private val dataObserver: DataObserver,
    private val timeProvider: TimeProvider,
    private val features: Features,
    private val sharedPrefs: SharedPrefs,
    private val dispatchers: DispatchersProvider,
    private val navigation: Navigation,
    @AppCoroutineScope private val appScope: CoroutineScope,
) : ComposeViewModel<HomeState, HomeEvent>() {
    private var state by mutableStateOf(initialState())

    /** What the last load read, for the sheet of a bill. */
    private var data: HomeData? = null
    private var reloadJob: Job? = null
    private var homeLoadSeq by mutableLongStateOf(0L)

    @Composable
    override fun uiState(): HomeState {
        LaunchedEffect(Unit) {
            // The viewModel outlives the tab, and a tab that leaves must not take the load along
            viewModelScope.launch { start() }
        }

        LaunchedEffect(Unit) {
            // The rates of a new installation arrive after the first totals are calculated
            exchangeRatesRepository.findAll().distinctUntilChanged().drop(1).collect {
                viewModelScope.launch { reload() }
            }
        }

        LaunchedEffect(Unit) {
            dataObserver.writeEvents.collect { event ->
                if (event is DataWriteEvent.TransactionsChange || event is DataWriteEvent.AccountChange) {
                    viewModelScope.launch { reload() }
                }
            }
        }

        LaunchedEffect(Unit) {
            sharedPrefs.flow(SharedPrefs.HIDE_TOTAL_BALANCE, false).collect { hide ->
                state = state.copy(hideTotalBalance = hide)
            }
        }

        LaunchedEffect(Unit) {
            sharedPrefs.flow(SharedPrefs.HIDE_ACCOUNT_BALANCES, false).collect { hide ->
                state = state.copy(hideAccountBalances = hide)
            }
        }

        val colored = features.showAccountColorsInTransactions.asEnabledState()
        val snapshot = ivyContext.walletSnapshot
        val today = timeProvider.localDateNow()
        val current = state
        val loadSeq = homeLoadSeq
        return remember(current, colored, snapshot, today, loadSeq) {
            val synced = applyWalletSnapshot(current, snapshot, today, loadSeq)
            if (colored) synced.withAccountColors() else synced
        }
    }

    override fun onEvent(event: HomeEvent) {
        viewModelScope.launch {
            when (event) {
                is HomeEvent.Open -> navigation.navigateTo(event.screen)
                HomeEvent.OpenSpendingTrend -> openSpendingTrend()
                is HomeEvent.SetPeriod -> select(event.period)
                HomeEvent.SelectNextMonth -> selectMonthAfter(1L)
                HomeEvent.SelectPreviousMonth -> selectMonthAfter(-1L)
                is HomeEvent.SetHideBalance -> storeHideBalance(event.hide)
                is HomeEvent.SetOverdueExpanded -> state = state.copy(isOverdueExpanded = event.expanded)
                is HomeEvent.PayOrGetPlanned -> write(event.onResult) { billsUseCase.pay(event.id) }
                is HomeEvent.SkipPlanned -> write(event.onResult) { billsUseCase.skip(listOf(event.id)) }
                is HomeEvent.SkipAllPlanned -> write(event.onResult) { billsUseCase.skip(event.ids) }
                is HomeEvent.DismissCustomerJourneyCard -> dismiss(event.card)
                HomeEvent.DismissPickSetup -> dismissPickSetup()
                is HomeEvent.LoadSpending -> loadSpending(event.year)
                is HomeEvent.FillBalance -> fillBalance(event)
                else -> onBillEvent(event)
            }
        }
    }

    private fun openSpendingTrend() {
        ivyContext.insightPage = InsightPage.Trends
        ivyContext.trendSheet = SpendingSheet
        ivyContext.selectMainTab(MainTab.ANALYSIS)
    }

    private fun onBillEvent(event: HomeEvent) {
        when (event) {
            is HomeEvent.OpenBill -> openBill(event.id)
            HomeEvent.CloseBill -> state = state.copy(openBill = null)
            is HomeEvent.SetBillAmount -> setBillAmount(event.amount)
            is HomeEvent.SetBillTime -> changeBill { it.copy(time = event.time) }
            is HomeEvent.SetBillNote -> changeBill { it.copy(note = event.note.takeIf(String::isNotBlank)) }
            is HomeEvent.SetBillAccount -> setBillAccount(event.accountId, event.onNoRate)
            is HomeEvent.PayOpenBill -> payOpenBill(event.onResult)
            else -> Unit
        }
    }

    private fun initialState(): HomeState {
        val startDay = ivyContext.startDayOfMonth
        return HomeState(
            period = ivyContext.selectedPeriod.toKit(startDay),
            startDay = startDay,
            isLoading = true,
            hideBalance = sharedPrefs.getBoolean(SharedPrefs.HIDE_CURRENT_BALANCE, false),
            hideTotalBalance = sharedPrefs.getBoolean(SharedPrefs.HIDE_TOTAL_BALANCE, false),
            hideAccountBalances = sharedPrefs.getBoolean(SharedPrefs.HIDE_ACCOUNT_BALANCES, false),
            isNewApp = false,
            cards = persistentListOf(),
            others = null,
            total = 0.0,
            hasNoBalance = false,
            spent = 0.0,
            income = 0.0,
            budgetLeft = null,
            usual = null,
            dueInPeriod = 0.0,
            overdue = persistentListOf(),
            isOverdueExpanded = false,
            upcoming = persistentListOf(),
            nextBill = null,
            history = persistentListOf(),
            hasTransactions = true,
            accountToFill = null,
            canPickSetup = false,
            customerJourneyCard = null,
            accounts = persistentListOf(),
            openBill = null,
            firstYear = timeProvider.localDateNow().year,
            monthlySpending = persistentMapOf(),
        )
    }

    private suspend fun start() {
        ivyContext.initSelectedPeriodInMemory(startDayOfMonth = startDayOfMonthAct(Unit))
        reload()
    }

    private suspend fun reload() {
        reloadJob?.cancel()
        reloadJob = currentCoroutineContext()[Job]

        val snapshotBefore = ivyContext.walletSnapshot
        val loadSeq = ivyContext.nextLoadSeq()
        val settings = settingsAct(Unit)
        // This method is used to restore the theme when user imports locally backed up data
        ivyContext.switchTheme(theme = settings.theme)
        ivyContext.switchAmoledDark(sharedPrefs.getBoolean(SharedPrefs.AMOLED_DARK_MODE, false))
        // Other screens read them from here
        updateAccCacheAct(accountsAct(Unit))
        val categories = categoryRepository.findAll()
        updateCategoriesCacheAct(categories)

        val startDay = startDayOfMonthAct(Unit)
        val period = ivyContext.selectedPeriod.toKit(startDay)
        val money = moneyContext()
        val accounts = accountRepository.findAll()
        val unfilled = unfilledAccounts()
        val recorded = transactionRepository.countHappenedTransactions().value
        val isNewApp = recorded == 0L || accounts.any { it.id.value in unfilled }
        val frame = HomeData(accounts, categories, emptyList(), money, timeProvider.getZoneId(), emptyMap())
        if (state.isLoading) showFrame(frame, period, startDay, unfilled, isNewApp)

        val loaded = frame.withTransactions()
        val numbers = withContext(dispatchers.default) { loaded.numbers(period, startDay) }
        val wallet = withContext(dispatchers.default) {
            loaded.wallet(accountOrder, unfilled, isNewApp, numbers.days.to, balances = true)
        }
        val isCurrent = period == KitPeriod.Month(PeriodRules(startDay).monthOf(money.today))
        val budgetLeft = if (isCurrent) currentBudgets().totals().first?.left?.toDouble() else null
        val nextBill = nextPlannedPayment()?.let(loaded::bill)
        val card = customerJourneyLogic.loadCard()?.takeIf(::canShow)
        val (balances, firstYear) = withContext(dispatchers.default) {
            knownBalances(loaded) to loaded.firstYear()
        }
        // As late as possible: the eye can be tapped while this loads
        val hide = shouldHideBalanceAct(Unit)
        val hideTotal = sharedPrefs.getBoolean(SharedPrefs.HIDE_TOTAL_BALANCE, false)
        val hideAccounts = sharedPrefs.getBoolean(SharedPrefs.HIDE_ACCOUNT_BALANCES, false)

        ivyContext.updateBalances(balances)
        data = loaded
        // All at once: the screen never mixes the numbers of two loads
        state = state.copy(
            period = period,
            startDay = startDay,
            isLoading = false,
            hideBalance = hide,
            hideTotalBalance = hideTotal,
            hideAccountBalances = hideAccounts,
            isNewApp = isNewApp,
            cards = wallet.cards,
            others = wallet.others,
            total = wallet.total,
            hasNoBalance = wallet.hasNoBalance,
            spent = numbers.spent,
            income = numbers.income,
            budgetLeft = budgetLeft,
            usual = numbers.usual,
            dueInPeriod = numbers.dueInPeriod,
            overdue = numbers.overdue,
            upcoming = numbers.upcoming,
            nextBill = nextBill,
            history = numbers.history,
            hasTransactions = recorded > 0,
            accountToFill = wallet.accountToFill,
            canPickSetup = sharedPrefs.getBoolean(SharedPrefs.INTRO_PICK_PENDING, false),
            customerJourneyCard = card,
            accounts = wallet.accounts,
            firstYear = firstYear,
        )
        homeLoadSeq = loadSeq
        ivyContext.isHomeReady = true
        val currentSnapshot = ivyContext.walletSnapshot
        val supersededByLoad = currentSnapshot != null &&
            currentSnapshot.balancesSeq <= loadSeq &&
            currentSnapshot.orderedIds == wallet.accounts.map { it.id }
        if (currentSnapshot === snapshotBefore || supersededByLoad) {
            ivyContext.updateWalletSnapshot(null)
        }
    }

    /** The first load shows the names before the numbers are there. */
    private suspend fun showFrame(
        frame: HomeData,
        period: KitPeriod,
        startDay: Int,
        unfilled: Set<UUID>,
        isNewApp: Boolean,
    ) {
        val wallet = withContext(dispatchers.default) {
            frame.wallet(accountOrder, unfilled, isNewApp, frame.money.today, balances = false)
        }
        state = state.copy(
            period = period,
            startDay = startDay,
            isNewApp = isNewApp,
            cards = wallet.cards,
            others = wallet.others,
            accounts = wallet.accounts,
        )
    }

    private suspend fun HomeData.withTransactions(): HomeData = HomeData(
        accounts = accounts,
        categories = categories,
        transactions = transactionRepository.findAllWithOpening(),
        money = money,
        zone = zone,
        intervals = plannedPaymentRuleDao.findAll().associate {
            it.id to kitInterval(it.intervalN, it.intervalType, it.oneTime)
        },
    )

    private fun HomeData.firstYear(): Int =
        transactions.minOfOrNull { money.dayOf(it.time) }?.year ?: money.today.year

    private fun unfilledAccounts(): Set<UUID> =
        sharedPrefs.getString(SharedPrefs.ACCOUNTS_WITHOUT_BALANCE, "").orEmpty()
            .split(",")
            .mapNotNull { runCatching { UUID.fromString(it) }.getOrNull() }
            .toSet()

    private fun canShow(card: CustomerJourneyCardModel): Boolean =
        card.id != CustomerJourneyCardsProvider.WidgetCard.id || canPinWidget(context)

    /** An account opens with its number. */
    private fun knownBalances(data: HomeData): List<AccountData> {
        val balances = data.transactions.balancesAt(data.money.today, data.money.dayOf)
        return data.accounts.map { account ->
            val balance = balances[account.id] ?: BigDecimal.ZERO
            AccountData(
                account = account,
                balance = balance.toDouble(),
                balanceBaseCurrency = data.money.inBase(balance, account.asset).toDouble()
                    .takeIf { account.asset != data.money.base },
                monthlyExpenses = 0.0,
                monthlyIncome = 0.0,
            )
        }
    }

    private suspend fun select(period: KitPeriod) {
        ivyContext.updateSelectedPeriodInMemory(period.toTimePeriod(state.startDay))
        reload()
    }

    /** Nothing happens when the period is not a month. */
    private suspend fun selectMonthAfter(months: Long) {
        // A second tap can come before the numbers of the first one
        val selected = ivyContext.selectedPeriod.toKit(state.startDay)
        if (selected is KitPeriod.Month) select(KitPeriod.Month(selected.name.plusMonths(months)))
    }

    private fun storeHideBalance(hide: Boolean) {
        sharedPrefs.putBoolean(SharedPrefs.HIDE_CURRENT_BALANCE, hide)
        state = state.copy(hideBalance = hide)
    }

    private fun dismiss(card: CustomerJourneyCardModel) {
        customerJourneyLogic.dismissCard(card)
        // Without a load: what stands below must not change under the finger
        state = state.copy(customerJourneyCard = null)
    }

    private fun dismissPickSetup() {
        sharedPrefs.putBoolean(SharedPrefs.INTRO_PICK_PENDING, false)
        state = state.copy(canPickSetup = false)
    }

    private suspend fun loadSpending(year: Int) {
        val spending = monthlySpending(year)
        state = state.copy(
            firstYear = spending.firstYear,
            monthlySpending = (state.monthlySpending + spending.months).toImmutableMap(),
        )
    }

    private fun openBill(id: UUID) {
        val bill = (state.overdue + state.upcoming).find { it.id == id } ?: return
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

    private fun fillBalance(event: HomeEvent.FillBalance) {
        val account = data?.accounts?.find { it.id.value == event.accountId } ?: return
        write(event.onResult) {
            openingBalanceUseCase.setBalance(
                account = account,
                target = event.amount.toBigDecimal(),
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

/** The sheet "Pengeluaran" of Tren (tren.md). */
private const val SpendingSheet = 1

private fun canPinWidget(context: Context): Boolean = runCatching {
    AppWidgetManager.getInstance(context)?.isRequestPinAppWidgetSupported == true
}.getOrDefault(false)

/** "Label akun berwarna": the name of the account in the color of its card. */
private fun HomeState.withAccountColors(): HomeState {
    val colors = accounts.associate { it.id to kitCardColor(it.name, it.color).tile }
    return copy(
        history = history.map { day ->
            day.copy(rows = day.rows.map { it.copy(accountColor = colors[it.accountId]) })
        }.toImmutableList()
    )
}
