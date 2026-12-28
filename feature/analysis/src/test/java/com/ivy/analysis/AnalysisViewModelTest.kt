package com.ivy.analysis

import com.ivy.base.model.TransactionType
import com.ivy.data.DataObserver
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import com.ivy.domain.money.DayRange
import com.ivy.domain.money.InsightFilter
import com.ivy.domain.money.TransactionFilter
import com.ivy.domain.usecase.category.CategoryTypesUseCase
import com.ivy.domain.usecase.insight.InsightFilterStore
import com.ivy.domain.usecase.transaction.FilterTransactions
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.data.model.Month
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.reports.ExportRequest
import com.ivy.reports.ReportExports
import com.ivy.ui.kit.filter.FileExporter
import com.ivy.ui.kit.filter.FilterChipKey
import com.ivy.ui.testing.runAsyncTest
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.shouldBe
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.util.UUID
import kotlin.time.Duration.Companion.seconds

class AnalysisViewModelTest {
    private val food = category("Food")
    private val salary = category("Salary")
    private val cash = account("Cash", includeInBalance = true)
    private val savings = account("Savings", includeInBalance = false)
    private val stored = MutableStateFlow(InsightFilter())
    private val exports = mockk<ReportExports>()
    private lateinit var viewModel: AnalysisViewModel

    @Before
    fun setup() {
        val accounts = mockk<AccountRepository>()
        coEvery { accounts.findAll() } returns listOf(cash, savings)
        val categories = mockk<CategoryRepository>()
        coEvery { categories.findAll() } returns listOf(food, salary)
        val types = mockk<CategoryTypesUseCase>()
        coEvery { types() } returns mapOf(salary.id to TransactionType.INCOME)
        val store = mockk<InsightFilterStore>()
        every { store.filter } returns stored
        every { store.set(any()) } answers { stored.value = firstArg() }
        val exporter = mockk<FileExporter>()
        every { exporter.job } returns MutableStateFlow(null)
        every { exports.exporter(any()) } returns exporter

        viewModel = AnalysisViewModel(
            ivyContext = mockk<IvyWalletCtx> {
                every { selectedPeriod } returns TimePeriod(month = Month(2, "February"), year = 2026)
                every { startDayOfMonth } returns 1
            },
            insightFilter = store,
            accountRepository = accounts,
            categoryRepository = categories,
            categoryTypes = types,
            filterTransactions = mockk<FilterTransactions>(),
            exports = exports,
            dataObserver = DataObserver(),
            timeProvider = mockk(),
            timeConverter = mockk(),
        )
    }

    @Test
    fun `the sheet has the categories of expenses and all accounts`() {
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) {
                state().choices.categories.map { it.name } shouldBe listOf("Food")
                state().choices.accounts.map { it.name } shouldBe listOf("Cash", "Savings")
            }
        }
    }

    @Test
    fun `the sheet starts with the filter in use and it changes only when the draft is used`() {
        stored.value = InsightFilter(accounts = setOf(cash.id.value))
        val draft = TransactionFilter(categories = setOf(food.id.value), accounts = setOf(cash.id.value))

        viewModel.runAsyncTest { state ->
            viewModel.onEvent(AnalysisEvent.OnOpenFilter)
            eventually(5.seconds) { state().draft?.accounts shouldBe setOf(cash.id.value) }
            viewModel.onEvent(AnalysisEvent.OnDraft(draft))
            eventually(5.seconds) { state().draft shouldBe draft }
            state().filter shouldBe InsightFilter(accounts = setOf(cash.id.value))

            viewModel.onEvent(AnalysisEvent.OnApplyDraft)

            eventually(5.seconds) {
                state().draft shouldBe null
                state().filter shouldBe
                    InsightFilter(categories = setOf(food.id.value), accounts = setOf(cash.id.value))
            }
        }
    }

    @Test
    fun `everything chosen is no filter`() {
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().choices.accounts.size shouldBe 2 }
            val everything = TransactionFilter(
                categories = setOf<UUID?>(food.id.value, null),
                accounts = setOf(cash.id.value, savings.id.value),
            )
            viewModel.onEvent(AnalysisEvent.OnOpenFilter)
            viewModel.onEvent(AnalysisEvent.OnDraft(everything))
            viewModel.onEvent(AnalysisEvent.OnApplyDraft)

            eventually(5.seconds) { state().filter shouldBe InsightFilter() }
        }
    }

    @Test
    fun `a removed chip leaves the rest of the filter`() {
        stored.value = InsightFilter(categories = setOf(food.id.value, null), accounts = setOf(cash.id.value))

        viewModel.runAsyncTest { state ->
            viewModel.onEvent(AnalysisEvent.OnRemoveChip(FilterChipKey.InCategory(null)))

            eventually(5.seconds) {
                state().filter shouldBe
                    InsightFilter(categories = setOf(food.id.value), accounts = setOf(cash.id.value))
            }
        }
    }

    @Test
    fun `the export takes the days of the period and the filter of the pages`() {
        stored.value = InsightFilter(categories = setOf(food.id.value))
        val taken = slot<TransactionFilter>()
        coEvery { exports.start(any(), any(), capture(taken), any(), any()) } just Runs

        viewModel.runAsyncTest {
            viewModel.onEvent(AnalysisEvent.OnExport(mockk<ExportRequest>()))

            eventually(5.seconds) {
                taken.captured shouldBe TransactionFilter(
                    range = DayRange(LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 28)),
                    categories = setOf(food.id.value),
                )
            }
        }
    }

    private fun category(name: String) = Category(
        id = CategoryId(UUID.randomUUID()),
        name = NotBlankTrimmedString.unsafe(name),
        color = ColorInt(0),
        icon = null,
        orderNum = 0.0,
    )

    private fun account(name: String, includeInBalance: Boolean) = Account(
        id = AccountId(UUID.randomUUID()),
        name = NotBlankTrimmedString.unsafe(name),
        asset = AssetCode.unsafe("USD"),
        color = ColorInt(0),
        icon = null,
        includeInBalance = includeInBalance,
        orderNum = 0.0,
    )
}
