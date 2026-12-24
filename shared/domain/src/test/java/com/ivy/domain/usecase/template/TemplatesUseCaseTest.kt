package com.ivy.domain.usecase.template

import com.ivy.data.db.dao.fake.FakeTransactionTemplateDao
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.util.UUID

class TemplatesUseCaseTest {
    private val dao = FakeTransactionTemplateDao()
    private val categories = categoryRepository()
    private val templates = TemplatesUseCase(dao, dao, accountRepository(), categories)

    @Test
    fun `the same template is not added twice`() = runTest {
        templates.add(coffee) shouldBe true
        templates.add(coffee.copy(id = UUID.randomUUID())) shouldBe false

        dao.findAll() shouldBe listOf(coffee)
    }

    @Test
    fun `a template that differs goes to the end of the list`() = runTest {
        templates.add(coffee)
        dao.save(coffee.copy(orderNum = 4.0))
        val bigCoffee = coffee.copy(amount = 25_000.0, id = UUID.randomUUID())

        templates.add(bigCoffee) shouldBe true

        dao.findAll().map { it.id to it.orderNum } shouldBe
            listOf(coffee.id to 4.0, bigCoffee.id to 5.0)
    }

    @Test
    fun `a template without a title is named after its category`() = runTest {
        categories.save(food)
        dao.save(coffee.copy(title = " "))

        templates.findAll().single().name shouldBe "Makan"

        categories.deleteById(food.id)
        templates.findAll().single().name shouldBe null
    }

    @Test
    fun `a template of a deleted account stays in the list without it`() = runTest {
        dao.save(coffee.copy(accountId = UUID.randomUUID()))

        templates.findAll().single().account shouldBe null
    }
}
