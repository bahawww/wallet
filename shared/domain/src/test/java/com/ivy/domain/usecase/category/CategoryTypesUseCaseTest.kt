package com.ivy.domain.usecase.category

import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.domain.usecase.WalletWorld
import com.ivy.domain.usecase.account
import com.ivy.domain.usecase.template.categoryRepository
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.util.UUID

class CategoryTypesUseCaseTest {
    private val world = WalletWorld()
    private val categories = categoryRepository()
    private val useCase = CategoryTypesUseCase(categories, world.transactionDao)
    private val bca = account("BCA", "IDR")

    @Test
    fun `the stored type wins, else the use decides, else it is an expense`() = runTest {
        val stored = category(TransactionType.EXPENSE)
        val earned = category()
        val spent = category()
        val unused = category()
        listOf(stored, earned, spent, unused).forEach { categories.save(it) }
        used(stored, TransactionType.INCOME)
        used(earned, TransactionType.INCOME)
        used(spent, TransactionType.INCOME)
        used(spent, TransactionType.EXPENSE)

        useCase() shouldBe mapOf(
            stored.id to TransactionType.EXPENSE,
            earned.id to TransactionType.INCOME,
            spent.id to TransactionType.EXPENSE,
            unused.id to TransactionType.EXPENSE,
        )
        categories.findById(earned.id)?.type shouldBe null
    }

    private suspend fun used(category: Category, type: TransactionType) {
        world.transactionDao.save(world.entry(bca, 1.0, type).copy(categoryId = category.id.value))
    }

    private fun category(type: TransactionType? = null) = Category(
        id = CategoryId(UUID.randomUUID()),
        name = NotBlankTrimmedString.unsafe("Makan"),
        color = ColorInt(1),
        icon = null,
        orderNum = 0.0,
        type = type,
    )
}
