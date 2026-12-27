package com.ivy.legacy.domain

import androidx.compose.ui.graphics.Color
import com.ivy.base.model.TransactionType
import com.ivy.data.db.entity.CategoryEntity
import com.ivy.legacy.datamodel.temp.toLegacyDomain
import com.ivy.wallet.domain.deprecated.logic.CategoryCreator
import com.ivy.wallet.domain.deprecated.logic.model.CreateCategoryData
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.Test

class CategoryTypeTest {
    private val fixture = LedgerFixture()
    private val creator = CategoryCreator(fixture.categoryRepository)

    private fun data(name: String) = CreateCategoryData(
        name = name,
        color = Color.Black,
        icon = null,
        type = TransactionType.INCOME,
    )

    @Test
    fun `the type stays when a category goes through the legacy model`() {
        val stored = CategoryEntity(name = "Salary", color = 0, type = TransactionType.INCOME)

        stored.toLegacyDomain().toEntity() shouldBe stored
    }

    @Test
    fun `a new category is returned and saved with its type`() = runTest {
        val category = creator.createCategory(data("Salary"))!!

        category.type shouldBe TransactionType.INCOME
        fixture.categoryDao.findAll().single().type shouldBe TransactionType.INCOME
    }

    @Test
    fun `a category without a name is not created`() = runTest {
        creator.createCategory(data("  ")) shouldBe null

        fixture.categoryDao.findAll() shouldBe emptyList()
    }
}
