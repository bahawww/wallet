package com.ivy.piechart

import android.content.Context
import com.ivy.base.legacy.Theme
import com.ivy.base.legacy.Transaction
import com.ivy.base.legacy.appContext
import com.ivy.base.model.TransactionType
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

                eventually(5.seconds) { state().chart?.total shouldBe 6.0 }
                state().period shouldBe monthOfThisYear(6)
                delay(600)
                state().chart?.total shouldBe 6.0
                context.selectedPeriod shouldBe monthOfThisYear(6)
            }
        }
    }

    @Test
    fun `the period and its amounts stay until those of the new one are there`() {
        viewModel().run {
            runAsyncTest { state ->
                onEvent(CategoriesPageEvent.OnSetPeriod(monthOfThisYear(5)))
                eventually(5.seconds) { state().chart?.total shouldBe 5.0 }

                onEvent(CategoriesPageEvent.OnSetPeriod(monthOfThisYear(6)))
                delay(100)
                state().chart?.total shouldBe 5.0
                state().period shouldBe monthOfThisYear(5)
                eventually(5.seconds) { state().chart?.total shouldBe 6.0 }
                state().period shouldBe monthOfThisYear(6)
            }
        }
    }

    @Test
    fun `another screen does not start with the amounts of the last one`() {
        viewModel(food).run {
            runAsyncTest { state ->
                onEvent(CategoriesPageEvent.OnStart(expenses))
                eventually(5.seconds) { state().chart shouldNotBe null }
                onEvent(CategoriesPageEvent.OnSelect(food.key))

                open(expenses)
                state().chart shouldNotBe null
                state().selectedKey shouldBe food.key

                open(PieChartStatisticScreen(TransactionType.INCOME))
                state().chart shouldBe null
                state().selectedKey shouldBe null
                state().transactionType shouldBe TransactionType.INCOME
            }
        }
    }

    @Test
    fun `a second tap clears the selection, and a period without the category too`() {
        viewModel(food).run {
            runAsyncTest { state ->
                onEvent(CategoriesPageEvent.OnStart(expenses))
                eventually(5.seconds) { state().chart shouldNotBe null }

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
                    eventually(5.seconds) { state().chart shouldNotBe null }
                    state().hasTransactions shouldBe expected
                }
            }
        }
    }

    @Test
    fun `a chart without an account filter knows the accounts that it is of`() {
        viewModel().run {
            runAsyncTest { state ->
                onEvent(CategoriesPageEvent.OnStart(expenses))

                eventually(5.seconds) { state().accountIdFilterList shouldBe listOf(accountId) }
            }
        }
    }

    @Test
    fun `the chart of a report follows the edits of its transactions`() {
        val account = Account(
            id = AccountId(accountId),
            name = NotBlankTrimmedString.unsafe("Bank"),
            asset = AssetCode.unsafe("USD"),
            color = ColorInt(0),
            icon = null,
            includeInBalance = true,
            orderNum = 0.0,
        )
        coEvery { accountRepository.findById(any()) } returns account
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
                eventually(5.seconds) { state().chart?.total shouldBe 30.0 }

                saved(edited.copy(amount = 7.toBigDecimal()))
                onEvent(CategoriesPageEvent.OnStart(screen))
                eventually(5.seconds) { state().chart?.total shouldBe 7.0 }

                saved()
                onEvent(CategoriesPageEvent.OnStart(screen))
                eventually(5.seconds) { state().chart?.total shouldBe 0.0 }
            }
        }
    }

    private fun monthOfThisYear(value: Int) =
        TimePeriod(month = Month.fromMonthValue(value), year = LocalDate.now().year)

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
        val pieChartAct = mockk<PieChartAct>()
        coEvery { pieChartAct(any()) } coAnswers {
            delay(300)
            val input = firstArg<PieChartAct.Input>()
            val picked = input.existingTransactions
            // The month is the amount, so that a total tells which month it is of
            val total = if (picked.isEmpty()) {
                monthOf(input).toDouble()
            } else {
                picked.sumOf { it.amount.toDouble() }
            }
            PieChartAct.Output(
                expenses = CategoryTotals(total, categories.toList().toImmutableList()),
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
            shouldHideIncomeAct = mockk { coEvery { this@mockk(Unit) } returns false },
        )
    }
}
