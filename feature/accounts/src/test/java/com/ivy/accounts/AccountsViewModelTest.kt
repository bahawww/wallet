package com.ivy.accounts

import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.Theme
import com.ivy.base.legacy.appContext
import com.ivy.base.model.TransactionType
import com.ivy.base.time.impl.DeviceTimeProvider
import com.ivy.base.time.impl.TestTimeConverter
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.dao.write.WriteSettingsDao
import com.ivy.data.db.entity.SettingsEntity
import com.ivy.data.model.Account
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.repository.AccountRepository
import com.ivy.domain.money.MoneyContext
import com.ivy.domain.usecase.account.AccountOrder
import com.ivy.domain.usecase.account.OpeningBalanceUseCase
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.data.model.AccountData
import com.ivy.legacy.domain.action.settings.UpdateSettingsAct
import com.ivy.ui.testing.runAsyncTest
import com.ivy.wallet.domain.action.settings.SettingsAct
import com.ivy.wallet.domain.action.viewmodel.account.AccountDataAct
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.setMain
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AccountsViewModelTest {
    private val dataObserver = DataObserver()
    private val loads = AtomicInteger()
    private var currency = "IDR"
    private var due = DuePayments(payments = persistentListOf(), change = 0.0)
    private var settings =
        SettingsEntity(theme = Theme.LIGHT, currency = "IDR", bufferAmount = 0.0, name = "")

    // In the order of the database: the front card is not the first one
    private val cash = account("Cash")
    private val bank = account("BCA").copy(orderNum = 1.0)
    private val away = account("Away", includeInBalance = false).copy(orderNum = 2.0)
    private var accounts = listOf(cash, bank, away)
    private val balances = mapOf(cash.id to 100.0, bank.id to 900.0, away.id to 500.0)

    private val preferences = mutableMapOf<String, Any?>()
    private val sharedPrefs = mockk<SharedPrefs> {
        every { getString(any(), any()) } answers {
            preferences[firstArg()] as String? ?: secondArg()
        }
        every { getBoolean(any(), any()) } answers {
            preferences[firstArg()] as Boolean? ?: secondArg()
        }
        every { putString(any(), any()) } answers { preferences[firstArg()] = secondArg<String?>() }
        every { putBoolean(any(), any()) } answers { preferences[firstArg()] = secondArg<Boolean>() }
    }
    private val accountRepository = mockk<AccountRepository> {
        coEvery { findAll() } answers { accounts }
        coEvery { saveMany(any()) } answers {
            val saved = firstArg<List<Account>>().associateBy { it.id }
            accounts = accounts.map { saved[it.id] ?: it }
        }
    }
    private val openingBalance = mockk<OpeningBalanceUseCase>(relaxed = true)
    private var hasTransactions = true
    private lateinit var ivyContext: IvyWalletCtx
    private lateinit var viewModel: AccountsViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        // The default names of the months come from the resources
        appContext = mockk(relaxed = true)
        ivyContext = IvyWalletCtx()
        val accountDataAct = mockk<AccountDataAct>()
        coEvery { accountDataAct(any()) } answers {
            accounts.map {
                AccountData(
                    account = it,
                    balance = balances.getValue(it.id),
                    balanceBaseCurrency = null,
                    monthlyIncome = 0.0,
                    monthlyExpenses = 0.0,
                )
            }.toImmutableList()
        }
        val duePaymentsAct = mockk<DuePaymentsAct>()
        coEvery { duePaymentsAct(any(), any()) } answers { due }
        val settingsDao = mockk<SettingsDao>()
        coEvery { settingsDao.findFirst() } answers { settings }
        val writeSettingsDao = mockk<WriteSettingsDao>()
        coEvery { writeSettingsDao.save(any()) } answers { settings = firstArg() }
        viewModel = AccountsViewModel(
            context = mockk { every { getString(any()) } returns "Saldo awal" },
            ivyContext = ivyContext,
            accountRepository = accountRepository,
            transactionRepository = mockk { coEvery { findAll() } returns emptyList() },
            accountDataAct = accountDataAct,
            duePaymentsAct = duePaymentsAct,
            hasTrnsAct = mockk { coEvery { this@mockk(Unit) } answers { hasTransactions } },
            settingsAct = SettingsAct(settingsDao),
            updateSettingsAct = UpdateSettingsAct(writeSettingsDao),
            openingBalance = openingBalance,
            accountOrder = AccountOrder(sharedPrefs),
            moneyContext = mockk {
                coEvery { this@mockk() } answers {
                    loads.incrementAndGet()
                    MoneyContext(
                        today = LocalDate.of(2026, 12, 23),
                        base = AssetCode.unsafe(currency),
                        decimals = 0,
                        knownCategories = emptySet(),
                        dayOf = { LocalDate.of(2026, 12, 23) },
                        toBase = { it.amount.value.toBigDecimal() },
                    )
                }
            },
            sharedPrefs = sharedPrefs,
            dataObserver = dataObserver,
            exchangeRatesRepository = mockk { every { findAll() } returns emptyFlow() },
            features = mockk(relaxed = true),
            timeProvider = DeviceTimeProvider(),
            timeConverter = TestTimeConverter(),
        )
    }

    private fun planned(amount: Double, type: TransactionType) = DuePayment(
        id = cash.id.value,
        type = type,
        title = null,
        category = null,
        dueDate = LocalDate.of(2026, 12, 28),
        amount = amount,
        currency = "IDR",
    )

    private fun AccountsState.names(): List<String> = accounts.map { it.name }

    @Test
    fun `a change of the accounts reloads the screen`() {
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().baseCurrency shouldBe "IDR" }

            currency = "USD"
            dataObserver.post(DataWriteEvent.AllDataChange)

            eventually(5.seconds) { state().baseCurrency shouldBe "USD" }
        }
    }

    @Test
    fun `a screen that is not shown does not load after all data is deleted`() {
        runBlocking {
            dataObserver.post(DataWriteEvent.AllDataChange)
            delay(300.milliseconds)
        }

        loads.get() shouldBe 0
    }

    @Test
    fun `the largest balance stands in front and only the accounts in the total count`() {
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().isLoading shouldBe false }

            state().names() shouldBe listOf("BCA", "Away", "Cash")
            state().total shouldBe 1_000.0
        }
    }

    @Test
    fun `the planned payments until the end of the month change its balance`() {
        due = DuePayments(
            payments = persistentListOf(
                planned(300.0, TransactionType.EXPENSE),
                planned(50.0, TransactionType.INCOME),
            ),
            change = -250.0,
        )

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().isLoading shouldBe false }

            state().monthEnd shouldBe 750.0
            state().dueOut shouldBe 300.0
        }
    }

    @Test
    fun `a new reserve is saved`() {
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().isLoading shouldBe false }

            viewModel.onEvent(AccountsEvent.SetReserve(250.0))

            state().reserve shouldBe 250.0
            eventually(5.seconds) { settings.bufferAmount shouldBe 250.0 }
        }
    }

    @Test
    fun `an order by hand is kept, the front card first`() {
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().isLoading shouldBe false }

            viewModel.onEvent(
                AccountsEvent.Reorder(persistentListOf(cash.id.value, bank.id.value, away.id.value))
            )

            // Available synchronously for Home's return frame before the DB save finishes
            ivyContext.walletSnapshot?.orderedIds shouldBe listOf(cash.id.value, bank.id.value, away.id.value)
            ivyContext.walletSnapshot?.isOwnOrder shouldBe true

            eventually(5.seconds) {
                accounts.map { it.orderNum } shouldBe listOf(0.0, 1.0, 2.0)
                state().names() shouldBe listOf("Cash", "BCA", "Away")
                state().isOwnOrder shouldBe true
            }

            viewModel.onEvent(AccountsEvent.OrderByBalance)

            ivyContext.walletSnapshot?.orderedIds shouldBe listOf(bank.id.value, away.id.value, cash.id.value)
            ivyContext.walletSnapshot?.isOwnOrder shouldBe false

            eventually(5.seconds) {
                state().names() shouldBe listOf("BCA", "Away", "Cash")
                state().isOwnOrder shouldBe false
            }
        }
    }

    @Test
    fun `an order that cannot be saved goes back`() {
        coEvery { accountRepository.saveMany(any()) } throws IllegalStateException("full")

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().isLoading shouldBe false }
            val event = AccountsEvent.Reorder(
                persistentListOf(cash.id.value, bank.id.value, away.id.value)
            )

            viewModel.onEvent(event)

            eventually(5.seconds) {
                state().failed shouldBe event
                state().isOwnOrder shouldBe false
                state().names() shouldBe listOf("BCA", "Away", "Cash")
                ivyContext.walletSnapshot?.orderedIds shouldBe listOf(bank.id.value, away.id.value, cash.id.value)
            }
        }
    }

    @Test
    fun `a new app shows its accounts by their number and asks for the back one`() {
        hasTransactions = false
        coEvery { accountRepository.findById(cash.id) } returns cash
        preferences[SharedPrefs.ACCOUNTS_WITHOUT_BALANCE] =
            accounts.joinToString(",") { it.id.value.toString() }

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().isLoading shouldBe false }

            state().isNewApp shouldBe true
            state().names() shouldBe listOf("Away", "BCA", "Cash")
            state().toFill?.name shouldBe "Cash"
            state().accounts.map { it.balance } shouldBe listOf(null, null, null)
            // Nothing is filled: the number is the spending
            state().spent shouldNotBe null

            viewModel.onEvent(AccountsEvent.FillBalance(cash.id.value, 500_000.0))

            coVerify(timeout = 5_000) {
                openingBalance.setBalance(cash, 500_000.0.toBigDecimal(), any())
            }
        }
    }
}
