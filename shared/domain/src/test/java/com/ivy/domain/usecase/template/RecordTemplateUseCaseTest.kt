package com.ivy.domain.usecase.template

import app.cash.turbine.test
import com.ivy.base.TestDispatchersProvider
import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeProvider
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.db.dao.fake.FakeTransactionDao
import com.ivy.data.db.dao.fake.FakeTransactionTemplateDao
import com.ivy.data.db.dao.read.TransactionTemplateDao
import com.ivy.data.db.entity.TransactionTemplateEntity
import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.model.Transaction
import com.ivy.data.model.Transfer
import com.ivy.data.repository.TransactionRepository
import com.ivy.data.repository.mapper.TransactionMapper
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.Instant
import java.util.UUID

class RecordTemplateUseCaseTest {
    private val templates = FakeTransactionTemplateDao()
    private val transactionDao = FakeTransactionDao()
    private val accounts = accountRepository()
    private val categories = categoryRepository()
    private val mapper = TransactionMapper(accounts)
    private val transactions = TransactionRepository(
        mapper = mapper,
        transactionDao = transactionDao,
        writeTransactionDao = transactionDao,
        dispatchersProvider = TestDispatchersProvider,
        tagRepository = mockk(relaxed = true),
    )
    private val observer = DataObserver()
    private var now = Instant.parse("2026-12-24T03:00:00Z")
    private val useCase = useCase()

    private fun useCase(templateDao: TransactionTemplateDao = templates) = RecordTemplateUseCase(
        templateDao = templateDao,
        accountRepository = accounts,
        categoryRepository = categories,
        transactionRepository = transactions,
        transactionMapper = mapper,
        dataObserver = observer,
        timeProvider = mockk<TimeProvider> { every { utcNow() } answers { now } },
    )

    private suspend fun recorded(template: TransactionTemplateEntity): Transaction {
        templates.save(template)
        val result = useCase.record(template.id).shouldBeInstanceOf<RecordResult.Recorded>()
        return transactions.findAll().single().also { it.id shouldBe result.id }
    }

    @Test
    fun `an expense is recorded as paid now`() = runTest {
        categories.save(food)

        val expense = recorded(coffee).shouldBeInstanceOf<Expense>()

        expense.title?.value shouldBe "Kopi"
        expense.description?.value shouldBe "Tanpa gula"
        expense.value.amount.value shouldBe 18_000.0
        expense.value.asset shouldBe goPay.asset
        expense.account shouldBe goPay.id
        expense.category shouldBe food.id
        expense.time shouldBe now
        expense.settled shouldBe true
    }

    @Test
    fun `an income is recorded`() = runTest {
        val income = recorded(coffee.copy(type = TransactionType.INCOME))

        income.shouldBeInstanceOf<Income>().value.amount.value shouldBe 18_000.0
    }

    @Test
    fun `a transfer in one currency arrives in full`() = runTest {
        val transfer = recorded(transferTo(bank.id.value, toAmount = 5.0))

        transfer.shouldBeInstanceOf<Transfer>()
        transfer.fromAccount shouldBe goPay.id
        transfer.toAccount shouldBe bank.id
        transfer.toValue shouldBe transfer.fromValue
    }

    @Test
    fun `a transfer to another currency arrives as it was saved`() = runTest {
        val transfer = recorded(transferTo(wise.id.value, toAmount = 1.1))

        transfer.shouldBeInstanceOf<Transfer>()
        transfer.toValue.amount.value shouldBe 1.1
        transfer.toValue.asset shouldBe wise.asset
    }

    @Test
    fun `a transfer to another currency is never recorded one to one`() = runTest {
        notRecorded(transferTo(wise.id.value, toAmount = null))
        notRecorded(transferTo(wise.id.value, toAmount = 0.0))
    }

    @Test
    fun `a template without an amount writes nothing and asks for it`() = runTest {
        templates.save(coffee.copy(amount = 0.0))

        useCase.record(coffee.id) shouldBe RecordResult.NeedsAmount
        // Not remembered as a tap
        useCase.record(coffee.id) shouldBe RecordResult.NeedsAmount

        transactions.findAll().shouldBeEmpty()
    }

    @Test
    fun `without its account a template needs no amount, it is gone`() = runTest {
        notRecorded(coffee.copy(amount = 0.0, accountId = UUID.randomUUID()))
        notRecorded(transferTo(UUID.randomUUID(), toAmount = null).copy(amount = 0.0))
    }

    @Test
    fun `a deleted category is dropped`() = runTest {
        categories.save(food)
        categories.deleteById(food.id)

        recorded(coffee).category shouldBe null
    }

    @Test
    fun `nothing is recorded without the account or the template`() = runTest {
        notRecorded(coffee.copy(accountId = UUID.randomUUID()))
        notRecorded(transferTo(UUID.randomUUID(), toAmount = 1.0))
        useCase.record(UUID.randomUUID()) shouldBe RecordResult.NotRecorded
    }

    @Test
    fun `a failure of the database is reported and the next tap works`() = runTest {
        val broken = mockk<TransactionTemplateDao>()
        coEvery { broken.findById(any()) } throws IllegalStateException() andThen coffee
        val useCase = useCase(broken)

        useCase.record(coffee.id) shouldBe RecordResult.NotRecorded
        useCase.record(coffee.id).shouldBeInstanceOf<RecordResult.Recorded>()
    }

    @Test
    fun `taps at the same moment record once`() = runTest {
        templates.save(coffee)

        val results = List(3) { async { useCase.record(coffee.id) } }.awaitAll()

        results.count { it is RecordResult.Recorded } shouldBe 1
        transactions.findAll() shouldHaveSize 1
    }

    @Test
    fun `a second tap counts after one second`() = runTest {
        templates.save(coffee)
        useCase.record(coffee.id)

        now = now.plusMillis(999)
        useCase.record(coffee.id) shouldBe RecordResult.Ignored
        now = now.plusMillis(1)
        useCase.record(coffee.id).shouldBeInstanceOf<RecordResult.Recorded>()

        transactions.findAll() shouldHaveSize 2
    }

    @Test
    fun `another template can be recorded right away`() = runTest {
        val tea = coffee.copy(title = "Teh", id = UUID.randomUUID())
        templates.saveMany(listOf(coffee, tea))

        useCase.record(coffee.id)
        useCase.record(tea.id)

        transactions.findAll() shouldHaveSize 2
    }

    @Test
    fun `a clock that was set back does not block the template`() = runTest {
        templates.save(coffee)
        useCase.record(coffee.id)

        now = now.minusSeconds(3600)

        useCase.record(coffee.id).shouldBeInstanceOf<RecordResult.Recorded>()
    }

    @Test
    fun `undo removes only its own entry`() = runTest {
        templates.save(coffee)
        val first = useCase.record(coffee.id) as RecordResult.Recorded
        now = now.plusSeconds(5)
        val second = useCase.record(coffee.id) as RecordResult.Recorded

        useCase.undo(second.id) shouldBe true
        useCase.undo(second.id) shouldBe true

        transactions.findAll().map { it.id } shouldBe listOf(first.id)
    }

    @Test
    fun `the second tap of a double tap on undo does not record again`() = runTest {
        templates.save(coffee)
        val entry = useCase.record(coffee.id) as RecordResult.Recorded
        now = now.plusSeconds(5)

        useCase.undo(entry.id)

        useCase.record(coffee.id) shouldBe RecordResult.Ignored
        transactions.findAll().shouldBeEmpty()
    }

    @Test
    fun `open screens hear of the entry and of its undo`() = runTest {
        templates.save(coffee)
        observer.writeEvents.test {
            val entry = useCase.record(coffee.id) as RecordResult.Recorded
            awaitItem() shouldBe DataWriteEvent.TransactionsChange

            useCase.undo(entry.id)
            awaitItem() shouldBe DataWriteEvent.TransactionsChange
        }
    }

    private suspend fun notRecorded(template: TransactionTemplateEntity) {
        templates.save(template)
        useCase.record(template.id) shouldBe RecordResult.NotRecorded
        transactions.findAll().shouldBeEmpty()
    }

    private fun transferTo(accountId: UUID, toAmount: Double?) = coffee.copy(
        type = TransactionType.TRANSFER,
        toAccountId = accountId,
        toAmount = toAmount,
    )
}
