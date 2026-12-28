package com.ivy.categories

import android.content.Context
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.appContext
import com.ivy.base.model.TransactionType
import com.ivy.data.DataObserver
import com.ivy.data.model.Category
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.domain.money.MoneyContext
import com.ivy.domain.money.MoneyContextUseCase
import com.ivy.domain.usecase.category.CategoryTypesUseCase
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.domain.action.category.SortedCategoriesAct
import com.ivy.legacy.ui.kit.toTimePeriod
import com.ivy.ui.kit.model.KitPeriod
import com.ivy.ui.testing.kit.KitFixtureDomain
import com.ivy.ui.testing.runAsyncTest
import com.ivy.wallet.domain.data.SortOrder
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import kotlin.time.Duration.Companion.seconds
import kotlinx.collections.immutable.toImmutableList
import org.junit.Before
import org.junit.Test

class CategoriesViewModelTest {
    init {
        // The context of the period reads the texts of the app
        appContext = mockk<Context>(relaxed = true)
    }

    private var stored = KitFixtureDomain.categories()
    private val types = stored.associate {
        it.id to if (it.name.value == "Gaji") TransactionType.INCOME else TransactionType.EXPENSE
    }

    private val categoryRepository = mockk<CategoryRepository>()
    private val sharedPrefs = mockk<SharedPrefs>(relaxed = true)
    private val ivyContext = IvyWalletCtx()
    private val memory = CategoriesMemory()

    private lateinit var viewModel: CategoriesViewModel

    @Before
    fun setup() {
        ivyContext.updateSelectedPeriodInMemory(month(12).toTimePeriod(1))
        coEvery { categoryRepository.findAll() } answers { stored }
        coEvery { categoryRepository.saveMany(any()) } answers { stored = firstArg<List<Category>>() }
        every { sharedPrefs.getInt(any(), any()) } returns SortOrder.DEFAULT.orderNum

        val transactions = mockk<TransactionRepository>()
        coEvery { transactions.findAll() } returns KitFixtureDomain.transactions()
        val categoryTypes = mockk<CategoryTypesUseCase>()
        coEvery { categoryTypes() } returns types
        val sorted = mockk<SortedCategoriesAct>()
        coEvery { sorted(any()) } answers {
            stored.filter { types[it.id] == firstArg<TransactionType>() }.sortedBy { it.orderNum }
        }
        val moneyContext = mockk<MoneyContextUseCase>()
        coEvery { moneyContext() } returns MoneyContext(
            today = LocalDate.of(2026, 12, 24),
            base = KitFixtureDomain.accounts().first().asset,
            decimals = 0,
            knownCategories = types.keys.map { it.value }.toSet(),
            dayOf = { it.atZone(ZoneOffset.UTC).toLocalDate() },
            toBase = { it.amount.value.toBigDecimal() },
        )

        viewModel = CategoriesViewModel(
            categoryRepository = categoryRepository,
            transactionRepository = transactions,
            categoryTypes = categoryTypes,
            sortedCategories = sorted,
            moneyContext = moneyContext,
            monthlySpending = mockk(),
            ivyContext = ivyContext,
            sharedPrefs = sharedPrefs,
            memory = memory,
            dataObserver = DataObserver(),
            features = mockk(relaxed = true),
        )
    }

    private fun month(month: Int) = KitPeriod.Month(YearMonth.of(2026, month))

    private fun names(data: List<CategoryData>) = data.map { it.category.name.value }

    @Test
    fun `the amounts of the period, each type on its own page`() {
        viewModel.runAsyncTest { state ->
            viewModel.onEvent(CategoriesScreenEvent.Start)
            eventually(5.seconds) {
                state().total shouldBe 4_260_000.0
                state().used.first().expenses shouldBe 1_280_000.0
                names(state().used).first() shouldBe "Makan"
            }

            viewModel.onEvent(CategoriesScreenEvent.SetType(TransactionType.INCOME))
            eventually(5.seconds) {
                names(state().used) shouldBe listOf("Gaji")
                state().total shouldBe 10_000_000.0
            }
        }
    }

    @Test
    fun `a period without transactions leaves every category unused`() {
        viewModel.runAsyncTest { state ->
            viewModel.onEvent(CategoriesScreenEvent.SetPeriod(KitPeriod.Month(YearMonth.of(2030, 1))))
            eventually(5.seconds) {
                state().isLoading shouldBe false
                state().total shouldBe 0.0
                state().used.size shouldBe 0
                state().unused.size shouldBe 5
            }
        }
    }

    @Test
    fun `a drag writes the order, the dragged type first, and the other type stays`() {
        viewModel.runAsyncTest { state ->
            viewModel.onEvent(CategoriesScreenEvent.Start)
            eventually(5.seconds) { state().used.size shouldBe 5 }

            val ids = state().own.map { it.category.id }
            val moved = listOf(ids[1], ids[0]) + ids.drop(2)
            viewModel.onEvent(CategoriesScreenEvent.Reorder(moved.toImmutableList()))

            eventually(5.seconds) {
                names(state().own).take(2) shouldBe listOf("Belanja", "Makan")
                stored.map { it.name.value }.last() shouldBe "Gaji"
                stored.map { it.orderNum } shouldBe stored.indices.map { it.toDouble() }
            }
            verify { sharedPrefs.putInt(SharedPrefs.CATEGORY_SORT_ORDER, SortOrder.DEFAULT.orderNum) }
        }
    }

    @Test
    fun `after a saved category the page shows its type with an empty search`() {
        viewModel.runAsyncTest { state ->
            viewModel.onEvent(CategoriesScreenEvent.SetQuery("ma"))
            memory.saved(TransactionType.INCOME)
            viewModel.onEvent(CategoriesScreenEvent.Start)

            eventually(5.seconds) {
                state().type shouldBe TransactionType.INCOME
                state().query shouldBe ""
            }
        }
    }
}
