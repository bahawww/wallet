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
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.data.repository.mapper.TransactionMapper
import com.ivy.legacy.IvyWalletCtx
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
import kotlin.math.abs
import kotlin.time.Duration.Companion.seconds
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay
import org.junit.Test

class PieChartStatisticViewModelTest {
    private val accountId = UUID.randomUUID()
    private val accountRepository = mockk<AccountRepository>()
    private val transactionRepository = mockk<TransactionRepository>()
    private val transactionMapper = TransactionMapper(accountRepository)

    @Test
    fun `two quick taps on next month move two months`() {
        viewModel().run {
            runAsyncTest { state ->
                onEvent(PieChartStatisticEvent.OnStart(PieChartStatisticScreen(TransactionType.EXPENSE)))
                eventually(5.seconds) { state().loading shouldBe false }
                val start = requireNotNull(state().period.month).monthValue

                onEvent(PieChartStatisticEvent.OnSelectNextMonth)
                delay(100)
                onEvent(PieChartStatisticEvent.OnSelectNextMonth)
                delay(1200)

                state().period.month?.monthValue shouldBe (start + 1) % 12 + 1
            }
        }
    }

    @Test
    fun `the chart comes before the comparison`() {
        viewModel().run {
            runAsyncTest { state ->
                onEvent(PieChartStatisticEvent.OnStart(PieChartStatisticScreen(TransactionType.EXPENSE)))

                eventually(5.seconds) { state().loading shouldBe false }
                state().comparison?.result shouldBe null
                eventually(5.seconds) {
                    val shown = state().totalAmount.toInt()
                    state().comparison?.range?.monthValue shouldBe (shown + 10) % 12 + 1
                    state().comparison?.result?.difference shouldBe
                        abs(shown - ((shown + 10) % 12 + 1)).toDouble()
                }
            }
        }
    }

    @Test
    fun `switching fast never compares with another month`() {
        viewModel().run {
            runAsyncTest { state ->
                onEvent(PieChartStatisticEvent.OnStart(PieChartStatisticScreen(TransactionType.EXPENSE)))
                eventually(5.seconds) { state().comparison?.result shouldNotBe null }

                onEvent(PieChartStatisticEvent.OnSelectPreviousMonth)
                // The chart of this month is loaded, its comparison is not yet
                delay(700)
                onEvent(PieChartStatisticEvent.OnSelectPreviousMonth)
                delay(100)
                state().comparison?.result shouldBe null

                eventually(5.seconds) {
                    val month = requireNotNull(state().period.month).monthValue
                    state().totalAmount shouldBe month.toDouble()
                    state().comparison?.range?.monthValue shouldBe (month + 10) % 12 + 1
                    state().comparison?.result?.difference shouldBe
                        abs(month - ((month + 10) % 12 + 1)).toDouble()
                }
            }
        }
    }

    @Test
    fun `hidden income is not compared`() {
        viewModel(hideIncome = true).run {
            runAsyncTest { state ->
                onEvent(PieChartStatisticEvent.OnStart(PieChartStatisticScreen(TransactionType.INCOME)))

                eventually(5.seconds) { state().loading shouldBe false }
                state().comparison shouldBe null
            }
        }
    }

    @Test
    fun `a chart without an account filter knows the accounts that it is of`() {
        viewModel().run {
            runAsyncTest { state ->
                onEvent(PieChartStatisticEvent.OnStart(PieChartStatisticScreen(TransactionType.EXPENSE)))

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
                onEvent(PieChartStatisticEvent.OnStart(screen))
                eventually(5.seconds) { state().totalAmount shouldBe 30.0 }

                saved(edited.copy(amount = 7.toBigDecimal()))
                onEvent(PieChartStatisticEvent.OnStart(screen))
                eventually(5.seconds) { state().totalAmount shouldBe 7.0 }

                saved()
                onEvent(PieChartStatisticEvent.OnStart(screen))
                eventually(5.seconds) { state().totalAmount shouldBe 0.0 }
            }
        }
    }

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

    private fun viewModel(hideIncome: Boolean = false): PieChartStatisticViewModel {
        appContext = mockk<Context>(relaxed = true)
        val settingsDao = mockk<SettingsDao>()
        coEvery { settingsDao.findFirst() } returns SettingsEntity(
            theme = Theme.AUTO,
            currency = "USD",
            bufferAmount = 0.0,
            name = ""
        )
        val pieChartAct = mockk<PieChartAct>()
        coEvery { pieChartAct(any()) } coAnswers {
            delay(500)
            val input = firstArg<PieChartAct.Input>()
            val picked = input.existingTransactions
            // The month is the amount, so that a total tells which month it is of
            val total = if (picked.isEmpty()) {
                monthOf(input).toDouble()
            } else {
                picked.sumOf { it.amount.toDouble() }
            }
            PieChartAct.Output(total, persistentListOf(), persistentListOf(accountId))
        }
        return PieChartStatisticViewModel(
            settingsDao = settingsDao,
            ivyContext = IvyWalletCtx(),
            pieChartAct = pieChartAct,
            timeProvider = mockk { every { localDateNow() } returns LocalDate.now() },
            timeConverter = UtcTimeConverter,
            transactionRepository = transactionRepository,
            transactionMapper = transactionMapper,
            shouldHideIncomeAct = mockk { coEvery { this@mockk(Unit) } returns hideIncome },
        )
    }
}
