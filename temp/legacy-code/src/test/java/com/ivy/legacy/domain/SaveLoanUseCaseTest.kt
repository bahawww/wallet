package com.ivy.legacy.domain

import androidx.compose.ui.graphics.Color
import com.ivy.base.model.LoanRecordType
import com.ivy.base.model.TransactionType
import com.ivy.data.db.entity.LoanEntity
import com.ivy.data.db.entity.TransactionEntity
import com.ivy.data.model.LoanType
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.datamodel.temp.toLegacyDomain
import com.ivy.wallet.domain.deprecated.logic.LoanCreator
import com.ivy.wallet.domain.deprecated.logic.loantrasactions.LTLoanMapper
import com.ivy.wallet.domain.deprecated.logic.loantrasactions.LTLoanRecordMapper
import com.ivy.wallet.domain.deprecated.logic.model.CreateLoanData
import com.ivy.wallet.domain.deprecated.logic.model.CreateLoanRecordData
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import java.time.LocalDateTime
import java.util.UUID
import kotlinx.coroutines.test.runTest
import org.junit.Test

class SaveLoanUseCaseTest {
    private val world = LoanWorld()
    private val ledger = world.ledger
    private val bank: Account = ledger.bank.toLegacyDomain()

    private fun data(
        name: String = "Raka",
        amount: Double = 300.0,
        type: LoanType = LoanType.LEND,
        note: String? = "for the bike",
        dueMonth: Int? = null,
        account: Account? = bank,
    ) = CreateLoanData(
        name = name,
        amount = amount,
        type = type,
        color = Color.Red,
        icon = null,
        account = account,
        note = note,
        createLoanTransaction = true,
        dateTime = LocalDateTime.parse("2026-12-01T09:00"),
        installments = if (dueMonth == null) 1 else 3,
        dueMonth = dueMonth,
        dueDay = dueMonth?.let { 31 },
    )

    private fun payment(amount: Double, day: Int, type: LoanRecordType = LoanRecordType.DECREASE) =
        CreateLoanRecordData(
            note = "cash",
            amount = amount,
            dateTime = ledger.local("2026-12-%02dT10:00".format(day)),
            account = bank,
            createLoanRecordTransaction = true,
            loanRecordType = type,
        )

    private suspend fun transaction(loanId: UUID, recordId: UUID? = null): TransactionEntity =
        world.transactionsOfLoan(loanId).single { it.loanRecordId == recordId }

    private suspend fun loan(id: UUID): LoanEntity = world.loanDao.findById(id).shouldNotBeNull()

    @Test
    fun `the due date survives every way through the legacy model`() = runTest {
        world.prepare()
        val entity = LoanEntity(
            name = "Car",
            amount = 90.0,
            type = LoanType.LEND,
            installments = 3,
            dueMonth = 24_323,
            dueDay = 31,
        )
        entity.toLegacyDomain().toEntity() shouldBe entity

        val creator = LoanCreator(world.loanDao, world.loanDao)
        val id = creator.create(data(dueMonth = 24_323)) {}.shouldNotBeNull()
        creator.edit(loan(id).toLegacyDomain().copy(name = "Mira")) {}

        with(loan(id)) {
            name shouldBe "Mira"
            installments shouldBe 3
            dueMonth shouldBe 24_323
            dueDay shouldBe 31
        }
    }

    @Test
    fun `a new loan has a transaction and a category for expenses`() = runTest {
        world.prepare()

        val id = world.save.loan(data(dueMonth = 24_323)).shouldNotBeNull()

        loan(id).installments shouldBe 3
        loan(id).dueDay shouldBe 31
        val category = ledger.categoryDao.findAll().single()
        category.name shouldBe "Utang"
        category.icon shouldBe "kit_cat_hand_coins"
        category.type shouldBe TransactionType.EXPENSE
        with(transaction(id)) {
            title shouldBe "Pinjemin Raka"
            description shouldBe "for the bike"
            type shouldBe TransactionType.EXPENSE
            amount shouldBe 300.0
            categoryId shouldBe category.id
            dateTime shouldBe ledger.local("2026-12-01T09:00")
        }

        val second = world.save.loan(data("Mira", type = LoanType.BORROW)).shouldNotBeNull()

        transaction(second).title shouldBe "Ngutang ke Mira"
        ledger.categoryDao.findAll().size shouldBe 1
    }

    @Test
    fun `a new loan stands before the first open one that is due later`() = runTest {
        world.prepare()
        val none = world.save.loan(data("none")).shouldNotBeNull()
        val march = world.save.loan(data("march", dueMonth = 24_326)).shouldNotBeNull()
        val other = world.save.loan(data("other", type = LoanType.BORROW)).shouldNotBeNull()
        val january = world.save.loan(data("january", dueMonth = 24_324)).shouldNotBeNull()

        world.loanDao.findAll().sortedBy { it.orderNum }.map { it.id } shouldBe
            listOf(january, march, none, other)
        world.loanDao.findAll().map { it.orderNum }.sorted() shouldBe listOf(0.0, 1.0, 2.0, 3.0)
    }

    @Test
    fun `the titles of the records say what happened`() = runTest {
        world.prepare()
        val id = world.save.loan(data()).shouldNotBeNull()

        val paid = world.save.record(id, payment(400.0, 2)).shouldNotBeNull()
        val returned = world.save.record(id, payment(100.0, 3, LoanRecordType.INCREASE))
            .shouldNotBeNull()
        val more = world.save.record(id, payment(50.0, 4, LoanRecordType.INCREASE))
            .shouldNotBeNull()

        transaction(id, paid).title shouldBe "Raka bayar"
        transaction(id, paid).type shouldBe TransactionType.INCOME
        transaction(id, paid).description shouldBe "cash"
        transaction(id, returned).title shouldBe "Balikin ke Raka"
        transaction(id, more).title shouldBe "Pinjemin Raka"

        world.save.loan(loan(id).toLegacyDomain().copy(name = "Andi", type = LoanType.BORROW), true)
            .shouldBe(true)

        transaction(id).title shouldBe "Ngutang ke Andi"
        transaction(id, paid).title shouldBe "Bayar ke Andi"
        transaction(id, paid).type shouldBe TransactionType.EXPENSE
        transaction(id, returned).title shouldBe "Andi balikin"
        transaction(id, returned).description shouldBe "cash"
    }

    @Test
    fun `a record is edited and can lose its transaction`() = runTest {
        world.prepare()
        val id = world.save.loan(data()).shouldNotBeNull()
        val record = world.save.record(id, payment(40.0, 2)).shouldNotBeNull()
        val stored = world.recordDao.findById(record)!!.toLegacyDomain()

        world.save.record(stored.copy(amount = 60.0, note = null, interest = true), true) shouldBe true

        with(transaction(id, record)) {
            amount shouldBe 60.0
            title shouldBe "Bunga dari Raka"
            description shouldBe null
        }

        world.save.record(stored.copy(amount = 60.0), false) shouldBe true

        world.transactionsOfLoan(id).map { it.loanRecordId } shouldBe listOf(null)
    }

    @Test
    fun `an account of another currency moves the loan, and nothing without a rate`() = runTest {
        world.prepare()
        val euro = ledger.bank.copy(id = UUID.randomUUID(), name = "Euro", currency = "EUR")
        val yen = ledger.bank.copy(id = UUID.randomUUID(), name = "Yen", currency = "JPY")
        ledger.accountDao.saveMany(listOf(euro, yen))
        val id = world.save.loan(data(amount = 100.0)).shouldNotBeNull()
        val record = world.save.record(id, payment(25.0, 2)).shouldNotBeNull()
        val before = world.rows()

        world.save.loan(loan(id).toLegacyDomain().copy(accountId = yen.id), true) shouldBe false
        world.rows() shouldBe before

        world.save.loan(loan(id).toLegacyDomain().copy(accountId = euro.id), true) shouldBe true

        loan(id).amount shouldBe 80.0
        world.recordDao.findById(record)!!.amount shouldBe 25.0
        world.recordDao.findById(record)!!.convertedAmount shouldBe 20.0
        transaction(id).accountId shouldBe euro.id
        transaction(id).amount shouldBe 80.0
    }

    @Test
    fun `editing a transaction does not rename the loan`() = runTest {
        world.prepare()
        val id = world.save.loan(data()).shouldNotBeNull()
        val record = world.save.record(id, payment(40.0, 2)).shouldNotBeNull()
        val loans = LTLoanMapper(world.core, ledger.timeConverter)
        val records = LTLoanRecordMapper(world.core)
        suspend fun edit(recordId: UUID?, title: String?, description: String?) {
            val edited = transaction(id, recordId).copy(title = title, description = description)
            ledger.transactionDao.save(edited)
            if (recordId == null) {
                loans.updateAssociatedLoan(edited.toLegacyDomain(), accountsChanged = false)
            } else {
                records.updateAssociatedLoanRecord(edited.toLegacyDomain())
            }
        }

        edit(null, "Something else", "new note")
        loan(id).name shouldBe "Raka"
        loan(id).note shouldBe "new note"
        edit(record, "Raka bayar", "transfer")
        world.recordDao.findById(record)!!.note shouldBe "transfer"
        edit(record, "Raka bayar", null)
        world.recordDao.findById(record)!!.note shouldBe null

        // Data of 2.0: the titles are the name of the loan and the note of the record
        world.loanDao.save(loan(id).copy(note = "old note"))
        edit(null, "Raka", null)
        loan(id).note shouldBe "old note"
        world.recordDao.save(world.recordDao.findById(record)!!.copy(note = "old record"))
        edit(record, "old record", null)
        world.recordDao.findById(record)!!.note shouldBe "old record"
    }
}
