package com.ivy.categories

import com.ivy.base.model.TransactionType
import com.ivy.data.db.dao.read.TransactionDao
import com.ivy.data.model.Category
import com.ivy.data.repository.CategoryRepository
import com.ivy.domain.usecase.category.CategoryTypesUseCase
import com.ivy.ui.testing.runAsyncTest
import com.ivy.wallet.domain.deprecated.logic.CategoryCreator
import com.ivy.ui.testing.kit.KitFixtureDomain
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Before
import org.junit.Test

class EditCategoryViewModelTest {
    private val categories = KitFixtureDomain.categories()
    private val food = categories.first { it.name.value == "Makan" }

    private val repository = mockk<CategoryRepository>(relaxed = true)
    private val memory = CategoriesMemory()

    private lateinit var viewModel: EditCategoryViewModel

    @Before
    fun setup() {
        coEvery { repository.findAll() } returns categories
        val types = mockk<CategoryTypesUseCase>()
        coEvery { types() } returns categories.associate { it.id to TransactionType.EXPENSE }
        val transactions = mockk<TransactionDao>()
        coEvery { transactions.typeCounts() } returns emptyList()
        viewModel = EditCategoryViewModel(
            categoryRepository = repository,
            categoryCreator = CategoryCreator(repository),
            categoryTypes = types,
            transactionDao = transactions,
            memory = memory,
            appScope = CoroutineScope(Dispatchers.Unconfined),
        )
    }

    private fun save(name: String) = EditCategoryEvent.Save(name, icon = null, type = TransactionType.EXPENSE)

    @Test
    fun `a name that is there already makes no second category`() {
        viewModel.runAsyncTest { state ->
            viewModel.onEvent(EditCategoryEvent.Start(null, TransactionType.EXPENSE))
            eventually(5.seconds) { state().isLoading shouldBe false }
            viewModel.onEvent(save("makan "))

            eventually(5.seconds) {
                state().done shouldBe EditCategoryDone.Exists(food.id, "Makan")
            }
            coVerify(exactly = 0) { repository.save(any()) }
        }
    }

    @Test
    fun `an untouched icon stays as it was saved`() {
        viewModel.runAsyncTest { state ->
            viewModel.onEvent(EditCategoryEvent.Start(food.id.value, TransactionType.EXPENSE))
            eventually(5.seconds) { state().isLoading shouldBe false }
            viewModel.onEvent(save("Jajan"))

            eventually(5.seconds) { state().done.shouldBeInstanceOf<EditCategoryDone.Saved>() }
            coVerify { repository.save(match<Category> { it.name.value == "Jajan" && it.icon == food.icon }) }
        }
    }

    @Test
    fun `a failed save is told and can be tried again`() {
        coEvery { repository.save(any()) } throws IllegalStateException()
        viewModel.runAsyncTest { state ->
            viewModel.onEvent(EditCategoryEvent.Start(food.id.value, TransactionType.EXPENSE))
            eventually(5.seconds) { state().isLoading shouldBe false }
            viewModel.onEvent(save("Jajan"))

            eventually(5.seconds) { state().failed shouldBe save("Jajan") }
        }
    }

    @Test
    fun `a delete can be taken back with the same category`() {
        viewModel.runAsyncTest { state ->
            viewModel.onEvent(EditCategoryEvent.Start(food.id.value, TransactionType.EXPENSE))
            eventually(5.seconds) { state().isLoading shouldBe false }
            viewModel.onEvent(EditCategoryEvent.Delete)
            eventually(5.seconds) { state().done shouldBe EditCategoryDone.Deleted(food) }

            viewModel.restore(food)

            coVerify { repository.deleteById(food.id) }
            coVerify { repository.save(food) }
        }
    }
}
