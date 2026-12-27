package com.ivy.categories

import android.content.Context
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.appContext
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.repository.CategoryRepository
import com.ivy.legacy.IvyWalletCtx
import com.ivy.ui.testing.runAsyncTest
import com.ivy.wallet.domain.action.account.AccountsAct
import com.ivy.wallet.domain.action.category.LegacyCategoryIncomeWithAccountFiltersAct
import com.ivy.wallet.domain.action.settings.BaseCurrencyAct
import com.ivy.wallet.domain.action.transaction.TrnsWithRangeAndAccFiltersAct
import com.ivy.wallet.domain.data.SortOrder
import com.ivy.wallet.domain.pure.data.IncomeExpenseTransferPair
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import java.util.UUID
import kotlin.time.Duration.Companion.seconds
import kotlinx.collections.immutable.persistentListOf
import org.junit.Before
import org.junit.Test

class CategoriesViewModelTest {
    private val food = category("Food", orderNum = 0.0)
    private val bills = category("Bills", orderNum = 1.0)
    private val car = category("Car", orderNum = 2.0)

    private val saved = mutableMapOf<CategoryId, Double>()
    private val sharedPrefs = mockk<SharedPrefs>(relaxed = true)

    private val categoryRepository = mockk<CategoryRepository>()

    private lateinit var viewModel: CategoriesViewModel

    @Before
    fun setup() {
        appContext = mockk<Context>(relaxed = true)
        coEvery { categoryRepository.findAll() } returns listOf(food, bills, car)
        coEvery { categoryRepository.save(any<Category>()) } answers {
            firstArg<Category>().let { saved[it.id] = it.orderNum }
        }
        every { sharedPrefs.getInt(any(), any()) } returns SortOrder.DEFAULT.orderNum
        val accountsAct = mockk<AccountsAct>()
        coEvery { accountsAct(Unit) } returns persistentListOf()
        val baseCurrencyAct = mockk<BaseCurrencyAct>()
        coEvery { baseCurrencyAct(Unit) } returns "USD"
        val transactionsAct = mockk<TrnsWithRangeAndAccFiltersAct>()
        coEvery { transactionsAct(any()) } returns emptyList()
        val incomeExpenseAct = mockk<LegacyCategoryIncomeWithAccountFiltersAct>()
        coEvery { incomeExpenseAct(any()) } returns IncomeExpenseTransferPair.zero()

        viewModel = CategoriesViewModel(
            categoryCreator = mockk(),
            categoryRepository = categoryRepository,
            ivyContext = IvyWalletCtx(),
            sharedPrefs = sharedPrefs,
            baseCurrencyAct = baseCurrencyAct,
            accountsAct = accountsAct,
            trnsWithRangeAndAccFiltersAct = transactionsAct,
            categoryIncomeWithAccountFiltersAct = incomeExpenseAct,
            features = mockk(relaxed = true),
            timeProvider = mockk(relaxed = true),
            timeConverter = mockk(relaxed = true),
        )
    }

    private fun CategoriesScreenState.names() = categories.map { it.category.name.value }

    @Test
    fun `reorder keeps the order the user made in a list sorted by name`() {
        every { sharedPrefs.getInt(any(), any()) } returns SortOrder.ALPHABETICAL.orderNum
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().names() shouldBe listOf("Bills", "Car", "Food") }

            val (first, second, third) = state().categories
            viewModel.onEvent(CategoriesScreenEvent.OnReorder(listOf(second, first, third)))

            eventually(5.seconds) {
                state().names() shouldBe listOf("Car", "Bills", "Food")
                saved.toList().sortedBy { it.second }.map { it.first } shouldBe
                    listOf(car.id, bills.id, food.id)
            }
        }
    }

    @Test
    fun `reorder of a searched list keeps the other categories`() {
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().categories.size shouldBe 3 }
            viewModel.onEvent(CategoriesScreenEvent.OnSearchQueryUpdate("o"))
            viewModel.onEvent(CategoriesScreenEvent.OnSearchQueryUpdate("r"))
            eventually(5.seconds) { state().names() shouldBe listOf("Car") }

            viewModel.onEvent(CategoriesScreenEvent.OnReorder(state().categories))
            eventually(5.seconds) { saved.isNotEmpty() shouldBe true }
            viewModel.onEvent(CategoriesScreenEvent.OnSearchQueryUpdate(""))

            eventually(5.seconds) { state().names() shouldBe listOf("Food", "Bills", "Car") }
        }
    }

    @Test
    fun `sorting by name ignores the case`() {
        coEvery { categoryRepository.findAll() } returns listOf(food, category("bus", 1.0), car)
        every { sharedPrefs.getInt(any(), any()) } returns SortOrder.ALPHABETICAL.orderNum
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().names() shouldBe listOf("bus", "Car", "Food") }
        }
    }

    @Test
    fun `the order by frequency is not offered here and shows the custom order`() {
        every { sharedPrefs.getInt(any(), any()) } returns SortOrder.FREQUENT.orderNum
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().names() shouldBe listOf("Food", "Bills", "Car") }
            state().sortOrderItems shouldBe SortOrder.values().toList() - SortOrder.FREQUENT
        }
    }

    @Test
    fun `search matches only the category name`() {
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().categories.size shouldBe 3 }

            viewModel.onEvent(CategoriesScreenEvent.OnSearchQueryUpdate("string"))

            eventually(5.seconds) { state().names() shouldBe emptyList() }
        }
    }

    @Test
    fun `an old search does not filter the list when the screen opens again`() {
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().categories.size shouldBe 3 }
            viewModel.onEvent(CategoriesScreenEvent.OnSearchQueryUpdate("zzz"))
            eventually(5.seconds) { state().categories.size shouldBe 0 }
        }

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().categories.size shouldBe 3 }
        }
    }

    private fun category(name: String, orderNum: Double) = Category(
        name = NotBlankTrimmedString.unsafe(name),
        color = ColorInt(0),
        icon = null,
        orderNum = orderNum,
        id = CategoryId(UUID.randomUUID()),
    )
}
