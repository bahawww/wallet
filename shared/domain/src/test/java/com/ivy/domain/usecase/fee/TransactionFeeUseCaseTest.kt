package com.ivy.domain.usecase.fee

import com.ivy.base.TestDispatchersProvider
import com.ivy.base.model.TransactionType
import com.ivy.data.DataObserver
import com.ivy.data.db.dao.fake.FakeCategoryDao
import com.ivy.data.db.dao.fake.FakeTransactionDao
import com.ivy.data.db.entity.CategoryEntity
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.CategoryId
import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.TransactionId
import com.ivy.data.model.TransactionMetadata
import com.ivy.data.model.Transfer
import com.ivy.data.model.feeId
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.model.primitive.PositiveDouble
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.RepositoryMemoFactory
import com.ivy.data.repository.TransactionRepository
import com.ivy.data.repository.mapper.CategoryMapper
import com.ivy.data.repository.mapper.TransactionMapper
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.Instant
import java.util.UUID

class TransactionFeeUseCaseTest {
    private val bca = account("BCA", "IDR")
    private val bni = account("BNI", "IDR")
    private val wallet = account("Cash", "IDR")
    private val wise = account("Wise", "USD")
    private val label = text("Biaya admin")
    private val noMetadata = TransactionMetadata(
        recurringRuleId = null,
        paidForDateTime = null,
        loanRecordId = null,
    )

    private val transactionDao = FakeTransactionDao()
    private val categoryDao = FakeCategoryDao()
    private val transactions = TransactionRepository(
        mapper = TransactionMapper(
            mockk<AccountRepository> {
                listOf(bca, bni, wallet, wise).forEach { account ->
                    coEvery { findById(account.id) } returns account
                }
            }
        ),
        transactionDao = transactionDao,
        writeTransactionDao = transactionDao,
        dispatchersProvider = TestDispatchersProvider,
        tagRepository = mockk(relaxed = true),
    )
    private val categories = CategoryRepository(
        mapper = CategoryMapper(),
        writeCategoryDao = categoryDao,
        categoryDao = categoryDao,
        dispatchersProvider = TestDispatchersProvider,
        memoFactory = RepositoryMemoFactory(DataObserver(), TestDispatchersProvider),
    )
    private val useCase = TransactionFeeUseCase(transactions, categories)

    @Test
    fun `the fee is an expense of the source account at the same time`() = runTest {
        val transfer = transfer()

        useCase.set(transfer, amount(2_500.0), label)

        val category = categories.findAll().single()
        category.type shouldBe TransactionType.EXPENSE
        category.name shouldBe label
        category.icon shouldBe IconAsset.unsafe("bills")
        transactions.findAll() shouldBe listOf(
            Expense(
                id = transfer.id.feeId(),
                title = label,
                description = null,
                category = category.id,
                time = transfer.time,
                settled = true,
                metadata = noMetadata,
                tags = emptyList(),
                value = PositiveValue(amount(2_500.0), AssetCode.unsafe("IDR")),
                account = bca.id,
            )
        )
        transactions.save(transfer)
        useCase.find(transfer.id) shouldBe amount(2_500.0)
    }

    @Test
    fun `a fee in another currency than its transaction is not found`() = runTest {
        val transfer = transfer()
        useCase.set(transfer, amount(2_500.0), label)

        transactions.save(transfer.copy(fromAccount = wise.id))

        useCase.find(transfer.id) shouldBe null
    }

    @Test
    fun `a fee that the user moved to another account is not found`() = runTest {
        val transfer = transfer()
        transactions.save(transfer)
        useCase.set(transfer, amount(2_500.0), label)

        transactions.save(storedFee(transfer.id).copy(account = wallet.id))

        useCase.find(transfer.id) shouldBe null
    }

    @Test
    fun `an income and a transfer with the id of a fee are not found`() = runTest {
        val transfer = transfer()
        transactions.save(transfer)

        transactions.save(income(transfer.id.feeId()))
        useCase.find(transfer.id) shouldBe null

        transactions.save(transfer().copy(id = transfer.id.feeId()))
        useCase.find(transfer.id) shouldBe null
    }

    @Test
    fun `a fee that comes back keeps what the user edited on it`() = runTest {
        val transfer = transfer()
        transactions.save(transfer)
        useCase.set(transfer, amount(2_500.0), label)
        val edited = storedFee(transfer.id).copy(
            title = text("BI-FAST"),
            category = CategoryId(UUID.randomUUID()),
            description = text("Dari HP"),
        )
        transactions.save(edited)

        useCase.set(income(transfer.id), amount(2_500.0), label)
        // Nothing is stored now, and a second delete must not forget it
        useCase.set(income(transfer.id), amount(2_500.0), label)
        useCase.set(transfer, amount(2_500.0), label)

        storedFee(transfer.id) shouldBe edited
    }

    @Test
    fun `a deleted fee does not come back in another transaction or another form`() = runTest {
        val transfer = transfer()
        transactions.save(transfer)
        useCase.set(transfer, amount(2_500.0), label)
        transactions.save(storedFee(transfer.id).copy(title = text("BI-FAST")))
        useCase.set(transfer, null, label)

        val other = transfer()
        useCase.set(other, amount(6_500.0), label)
        storedFee(other.id).title shouldBe label

        // Each form starts with it
        useCase.find(transfer.id)
        useCase.set(transfer, amount(2_500.0), label)
        storedFee(transfer.id).title shouldBe label
    }

    @Test
    fun `a changed fee keeps what the user edited on it`() = runTest {
        val transfer = transfer()
        useCase.set(transfer, amount(2_500.0), label)
        val edited = storedFee(transfer.id).copy(
            title = text("BI-FAST"),
            category = CategoryId(UUID.randomUUID()),
            description = text("Dari HP"),
        )
        transactions.save(edited)

        val moved = transfer.copy(fromAccount = wallet.id, time = Instant.ofEpochSecond(99))
        useCase.set(moved, amount(3_000.0), label)

        transactions.findAll() shouldBe listOf(
            edited.copy(
                value = PositiveValue(amount(3_000.0), AssetCode.unsafe("IDR")),
                account = wallet.id,
                time = Instant.ofEpochSecond(99),
            )
        )
    }

    @Test
    fun `no fee and an income parent delete the fee`() = runTest {
        val transfer = transfer()
        transactions.save(transfer)
        useCase.set(transfer, amount(2_500.0), label)
        useCase.set(transfer, null, label)
        transactions.findAll() shouldBe listOf(transfer)

        val income = income(transfer.id)
        useCase.set(transfer, amount(2_500.0), label)
        useCase.set(income, amount(2_500.0), label)
        transactions.findAll() shouldBe listOf(transfer)

        useCase.set(transfer, amount(2_500.0), label)
        useCase.follow(income)
        transactions.findAll() shouldBe listOf(transfer)
    }

    @Test
    fun `a planned parent has no fee`() = runTest {
        val transfer = transfer()
        useCase.set(transfer, amount(2_500.0), label)

        useCase.set(transfer.copy(settled = false), amount(2_500.0), label)

        transactions.findAll() shouldBe emptyList()
    }

    @Test
    fun `the fee category is created once and found again after a rename`() = runTest {
        useCase.set(transfer(), amount(2_500.0), label)
        useCase.set(transfer(), amount(2_500.0), label)
        val category = categories.findAll().single()
        categories.save(category.copy(name = text("Bank")))

        val transfer = transfer()
        useCase.set(transfer, amount(2_500.0), label)

        categories.findAll() shouldHaveSize 1
        storedFee(transfer.id).category shouldBe category.id
    }

    @Test
    fun `the fee category goes last and comes back after it was deleted`() = runTest {
        categoryDao.save(CategoryEntity(name = "Food", color = 0, orderNum = 4.0))
        useCase.set(transfer(), amount(2_500.0), label)
        val category = categories.findAll().last()
        category.orderNum shouldBe 5.0
        categories.deleteById(category.id)

        val transfer = transfer()
        useCase.set(transfer, amount(2_500.0), label)

        categories.findAll().last() shouldBe category
        storedFee(transfer.id).category shouldBe category.id
    }

    @Test
    fun `an existing category with the same name is used`() = runTest {
        val own = CategoryEntity(name = "biaya admin", color = 0)
        categoryDao.save(own)
        val transfer = transfer()

        useCase.set(transfer, amount(2_500.0), label)

        categories.findAll() shouldHaveSize 1
        storedFee(transfer.id).category shouldBe CategoryId(own.id)
    }

    @Test
    fun `the fee follows its transaction to another account and time`() = runTest {
        val transfer = transfer()
        transactions.save(transfer)
        useCase.set(transfer, amount(2_500.0), label)
        val fee = storedFee(transfer.id)

        useCase.follow(transfer.copy(fromAccount = wallet.id, time = Instant.ofEpochSecond(99)))

        storedFee(transfer.id) shouldBe
            fee.copy(account = wallet.id, time = Instant.ofEpochSecond(99))
    }

    @Test
    fun `the fee stays when the new account has another currency`() = runTest {
        val transfer = transfer()
        transactions.save(transfer)
        useCase.set(transfer, amount(2_500.0), label)
        val fee = storedFee(transfer.id)

        useCase.follow(
            transfer.copy(
                fromAccount = wise.id,
                fromValue = PositiveValue(amount(30.0), AssetCode.USD),
                time = Instant.ofEpochSecond(99),
            )
        )

        storedFee(transfer.id) shouldBe fee
    }

    @Test
    fun `a row that is not the fee any more does not follow`() = runTest {
        val transfer = transfer()
        transactions.save(transfer)
        useCase.set(transfer, amount(2_500.0), label)
        val moved = storedFee(transfer.id).copy(account = bni.id)
        listOf(moved, income(moved.id), transfer().copy(id = moved.id)).forEach { row ->
            transactions.save(row)

            useCase.follow(transfer.copy(fromAccount = wallet.id, time = Instant.ofEpochSecond(99)))
            useCase.follow(income(transfer.id))

            transactions.findById(moved.id) shouldBe row
        }
    }

    @Test
    fun `the fee keeps its own time when its transaction stays where it is`() = runTest {
        val transfer = transfer()
        transactions.save(transfer)
        useCase.set(transfer, amount(2_500.0), label)
        val fee = storedFee(transfer.id).copy(time = Instant.ofEpochSecond(20))
        transactions.save(fee)

        useCase.follow(transfer.copy(title = text("Rent")))

        storedFee(transfer.id) shouldBe fee
    }

    @Test
    fun `a transaction without a fee does not get one when it changes`() = runTest {
        useCase.follow(transfer())

        transactions.findAll() shouldBe emptyList()
    }

    private suspend fun storedFee(parentId: TransactionId): Expense =
        transactions.findById(parentId.feeId()) as Expense

    private fun transfer() = Transfer(
        id = TransactionId(UUID.randomUUID()),
        title = null,
        description = null,
        category = null,
        time = Instant.ofEpochSecond(10),
        settled = true,
        metadata = noMetadata,
        tags = emptyList(),
        fromAccount = bca.id,
        fromValue = PositiveValue(amount(500_000.0), AssetCode.unsafe("IDR")),
        toAccount = bni.id,
        toValue = PositiveValue(amount(500_000.0), AssetCode.unsafe("IDR")),
    )

    private fun income(id: TransactionId) = Income(
        id = id,
        title = null,
        description = null,
        category = null,
        time = Instant.ofEpochSecond(10),
        settled = true,
        metadata = noMetadata,
        tags = emptyList(),
        value = PositiveValue(amount(500_000.0), AssetCode.unsafe("IDR")),
        account = bca.id,
    )

    private fun account(name: String, asset: String) = Account(
        id = AccountId(UUID.randomUUID()),
        name = text(name),
        asset = AssetCode.unsafe(asset),
        color = ColorInt(0),
        icon = null,
        includeInBalance = true,
        orderNum = 0.0,
    )

    private fun amount(value: Double) = PositiveDouble.unsafe(value)

    private fun text(value: String) = NotBlankTrimmedString.unsafe(value)
}
