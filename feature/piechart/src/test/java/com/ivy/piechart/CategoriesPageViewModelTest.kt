package com.ivy.piechart

import android.content.Context
import com.ivy.base.legacy.Theme
import com.ivy.base.legacy.Transaction
import com.ivy.base.legacy.appContext
import com.ivy.base.model.TransactionType
import com.ivy.data.DataObserver
import com.ivy.domain.money.InsightFilter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.entity.SettingsEntity
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NonNegativeLong
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.data.repository.mapper.TransactionMapper
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.data.model.Month
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.datamodel.temp.toDomain
import com.ivy.navigation.PieChartStatisticScreen
import com.ivy.piechart.action.PieChartAct
import com.ivy.ui.testing.runAsyncTest
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import kotlin.time.Duration.Companion.seconds
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import org.junit.Before
import org.junit.Test

class CategoriesPageViewModelTest {
    private val accountId = UUID.randomUUID()
    private val accountRepository = mockk<AccountRepository>()
    private val transactionRepository = mockk<TransactionRepository>()
    private val transactionMapper = TransactionMapper(accountRepository)
    private lateinit var context: IvyWalletCtx
    private val expenses = PieChartStatisticScreen(TransactionType.EXPENSE)
    private val food = categoryAmount("Food", 3.0)
    private val filter = MutableStateFlow(InsightFilter())
    private val bank = Account(
        id = AccountId(accountId),
        name = NotBlankTrimmedString.unsafe("Bank"),
        asset = AssetCode.unsafe("USD"),
        color = ColorInt(0),
        icon = null,
        includeInBalance = true,
        orderNum = 0.0,
    )

    @Before
    fun setup() {
        appContext = mockk<Context>(relaxed = true)
        context = IvyWalletCtx()
    }

    @Test
    fun `a period that is picked while another one loads wins`() {
        viewModel().run {
            runAsyncTest { state ->
                onEvent(CategoriesPageEvent.OnStart(expenses))
                onEvent(CategoriesPageEvent.OnSetPeriod(monthOfThisYear(5)))
                delay(100)
                onEvent(CategoriesPageEvent.OnSetPeriod(monthOfThisYear(6)))

                eventually(5.seconds) { state().data?.chart?.total shouldBe 6.0 }
                state().period shouldBe monthOfThisYear(6)
                delay(600)
                state().data?.chart?.total shouldBe 6.0
                context.selectedPeriod shouldBe monthOfThisYear(6)
            }
        }
    }

    @Test
    fun `the period and its amounts stay until those of the new one are there`() {
        viewModel().run {
            runAsyncTest { state ->
                onEvent(CategoriesPageEvent.OnSetPeriod(monthOfThisYear(5)))
                eventually(5.seconds) { state().data?.chart?.total shouldBe 5.0 }

                onEvent(CategoriesPageEvent.OnSetPeriod(monthOfThisYear(6)))
                delay(100)
                state().data?.chart?.total shouldBe 5.0
                state().period shouldBe monthOfThisYear(5)
                eventually(5.seconds) { state().data?.chart?.total shouldBe 6.0 }
                state().period shouldBe monthOfThisYear(6)
            }
        }
    }

    @Test
    fun `another screen does not start with the amounts of the last one`() {
        viewModel(food).run {
            runAsyncTest { state ->
                onEvent(CategoriesPageEvent.OnStart(expenses))
                eventually(5.seconds) { state().data shouldNotBe null }
                onEvent(CategoriesPageEvent.OnSelect(food.key))

                open(expenses)
                state().data shouldNotBe null
                state().selectedKey shouldBe food.key

                open(PieChartStatisticScreen(TransactionType.INCOME))
                state().data shouldBe null
                state().selectedKey shouldBe null
                state().type shouldBe TransactionType.INCOME
            }
        }
    }

    @Test
    fun `a second tap clears the selection, and a period without the category too`() {
        viewModel(food).run {
            runAsyncTest { state ->
                onEvent(CategoriesPageEvent.OnStart(expenses))
                eventually(5.seconds) { state().data shouldNotBe null }

                onEvent(CategoriesPageEvent.OnSelect(food.key))
                state().selectedKey shouldBe food.key
                onEvent(CategoriesPageEvent.OnSelect(food.key))
                state().selectedKey shouldBe null

                onEvent(CategoriesPageEvent.OnSelect("gone"))
                onEvent(CategoriesPageEvent.OnSetPeriod(monthOfThisYear(6)))
                eventually(5.seconds) { state().selectedKey shouldBe null }
            }
        }
    }

    @Test
    fun `only without any transaction there is a first one to record`() {
        listOf(0L to false, 1L to true).forEach { (count, expected) ->
            viewModel(transactionCount = count).run {
                runAsyncTest { state ->
                    onEvent(CategoriesPageEvent.OnStart(expenses))
                    eventually(5.seconds) { state().data shouldNotBe null }
                    state().data?.hasTransactions shouldBe expected
                }
            }
        }
    }

    @Test
    fun `the page of a category gets the accounts of the filter, none without a filter`() {
        viewModel().run {
            runAsyncTest { state ->
                onEvent(CategoriesPageEvent.OnStart(expenses))
                eventually(5.seconds) { state().data?.accountIds shouldBe emptyList() }

                filter.value = InsightFilter(accounts = setOf(accountId))
                eventually(5.seconds) { state().data?.accountIds shouldBe listOf(accountId) }
            }
        }
    }

    @Test
    fun `the filter leaves only its categories, and another one clears the selection`() {
        val leisure = categoryAmount("Fun", 1.0)
        viewModel(food, leisure).run {
            runAsyncTest { state ->
                onEvent(CategoriesPageEvent.OnStart(expenses))
                eventually(5.seconds) { state().data shouldNotBe null }
                onEvent(CategoriesPageEvent.OnSelect(food.key))
                state().selectedKey shouldBe food.key

                filter.value = InsightFilter(categories = setOf(leisure.category?.id?.value))

                eventually(5.seconds) {
                    state().data?.chart?.rows shouldBe listOf(leisure)
                    state().data?.chart?.total shouldBe 1.0
                    state().selectedKey shouldBe null
                }
            }
        }
    }

    @Test
    fun `a month is compared with the one before when something was recorded then`() {
        val gone = categoryAmount("Fun", 7.0)
        listOf(true, false).forEach { recorded ->
            viewModel(food, before = listOf(gone), recordedBefore = recorded).run {
                runAsyncTest { state ->
                    onEvent(CategoriesPageEvent.OnSetPeriod(monthOfLastYear(5)))

                    eventually(5.seconds) {
                        state().data?.lines?.map { it.item.key to it.change } shouldBe if (recorded) {
                            listOf(food.key to 3.0, gone.key to -7.0)
                        } else {
                            listOf(food.key to null)
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `a failed read says so, and trying again reads once more`() {
        viewModel(food, failures = 1).run {
            runAsyncTest { state ->
                onEvent(CategoriesPageEvent.OnStart(expenses))
                eventually(5.seconds) { state().isFailed shouldBe true }
                state().data shouldBe null

                onEvent(CategoriesPageEvent.OnRetry)

                eventually(5.seconds) { state().data?.chart?.rows shouldBe listOf(food) }
                state().isFailed shouldBe false
            }
        }
    }

    @Test
    fun `the page of an account names it and does not follow the filter of Insight`() {
        filter.value = InsightFilter(categories = setOf(UUID.randomUUID()))
        coEvery { accountRepository.findById(any()) } returns bank
        val screen = PieChartStatisticScreen(
            type = TransactionType.EXPENSE,
            accountList = persistentListOf(accountId),
        )
        viewModel(food).run {
            runAsyncTest { state ->
                onEvent(CategoriesPageEvent.OnStart(screen))

                eventually(5.seconds) { state().data?.chart?.rows shouldBe listOf(food) }
                state().accountName shouldBe "Bank"
                state().data?.accountIds shouldBe listOf(accountId)
            }
        }
    }

    @Test
    fun `the chart of a report follows the edits of its transactions`() {
        coEvery { accountRepository.findById(any()) } returns bank
        val edited = expense(10)
        val deleted = expense(20)
        val screen = PieChartStatisticScreen(
            type = TransactionType.EXPENSE,
            transactions = persistentListOf(edited, deleted),
        )

        viewModel().run {
            runAsyncTest { state ->
                saved(edited, deleted)
                onEvent(CategoriesPageEvent.OnStart(screen))
                state().hasPeriod shouldBe false
                eventually(5.seconds) { state().data?.chart?.total shouldBe 30.0 }

                saved(edited.copy(amount = 7.toBigDecimal()))
                onEvent(CategoriesPageEvent.OnStart(screen))
                eventually(5.seconds) { state().data?.chart?.total shouldBe 7.0 }

                saved()
                onEvent(CategoriesPageEvent.OnStart(screen))
                eventually(5.seconds) { state().data?.chart?.total shouldBe 0.0 }
            }
        }
    }

    private fun monthOfThisYear(value: Int) =
        TimePeriod(month = Month.fromMonthValue(value), year = LocalDate.now().year)

    private fun monthOfLastYear(value: Int) =
        TimePeriod(month = Month.fromMonthValue(value), year = LocalDate.now().year - 1)

    private fun monthOf(input: PieChartAct.Input): Int = with(UtcTimeConverter) {
        input.range.from().toLocalDate().monthValue
    }

    private fun expense(amount: Int) = Transaction(
        accountId = accountId,
        type = TransactionType.EXPENSE,
        amount = amount.toBigDecimal(),
        dateTime = Instant.now(),
    )

    private suspend fun saved(vararg transactions: Transaction) {
        coEvery { transactionRepository.findByIds(any()) } returns
            transactions.map { checkNotNull(it.toDomain(transactionMapper)) }
    }

    private fun viewModel(
        vararg categories: CategoryAmount,
        transactionCount: Long = 1,
        before: List<CategoryAmount> = emptyList(),
        recordedBefore: Boolean = false,
        failures: Int = 0,
    ): CategoriesPageViewModel {
        val settingsDao = mockk<SettingsDao>()
        coEvery { settingsDao.findFirst() } returns SettingsEntity(
            theme = Theme.AUTO,
            currency = "USD",
            bufferAmount = 0.0,
            name = ""
        )
        coEvery { transactionRepository.countHappenedTransactions() } returns
            NonNegativeLong.unsafe(transactionCount)
        coEvery { transactionRepository.findAllBetween(any(), any()) } returns
            if (recordedBefore) listOf(mockk()) else emptyList()
        var failuresLeft = failures
        var calls = 0
        val pieChartAct = mockk<PieChartAct>()
        coEvery { pieChartAct(any()) } coAnswers {
            delay(300)
            if (failuresLeft-- > 0) error("No database")
            val input = firstArg<PieChartAct.Input>()
            val picked = input.existingTransactions
            // The month is the amount, so that a total tells which month it is of
            val total = if (picked.isEmpty()) {
                monthOf(input).toDouble()
            } else {
                picked.sumOf { it.amount.toDouble() }
            }
            // The second read of a comparison is of the month before
            val isBefore = before.isNotEmpty() && recordedBefore && calls++ > 0
            val rows = if (isBefore) before else categories.toList()
            PieChartAct.Output(
                expenses = CategoryTotals(total, rows.toImmutableList()),
                income = CategoryTotals.Nothing,
                accountIds = persistentListOf(accountId)
            )
        }
        return CategoriesPageViewModel(
            settingsDao = settingsDao,
            ivyContext = context,
            pieChartAct = pieChartAct,
            timeProvider = mockk { every { localDateNow() } returns LocalDate.now() },
            timeConverter = UtcTimeConverter,
            transactionRepository = transactionRepository,
            transactionMapper = transactionMapper,
            accountRepository = accountRepository,
            sortedCategoriesAct = mockk { coEvery { this@mockk(any()) } returns emptyList() },
            insightFilter = mockk { every { filter } returns this@CategoriesPageViewModelTest.filter },
            monthlySpendingUseCase = mockk(),
            exchangeRatesRepository = mockk { every { findAll() } returns flowOf(emptyList()) },
            dataObserver = DataObserver(),
        )
    }
}
