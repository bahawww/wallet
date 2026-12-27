package com.ivy.legacy.domain

import com.ivy.base.model.LoanRecordType
import com.ivy.base.model.TransactionType
import com.ivy.data.db.entity.LoanEntity
import com.ivy.data.db.entity.LoanRecordEntity
import com.ivy.data.db.entity.PlannedPaymentRuleEntity
import com.ivy.data.db.entity.TransactionEntity
import com.ivy.data.model.Expense
import com.ivy.data.model.IntervalType
import com.ivy.data.model.LoanType
import com.ivy.data.model.TransactionId
import com.ivy.data.model.feeId
import com.ivy.data.model.primitive.NotBlankTrimmedString
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import java.util.UUID
import kotlinx.coroutines.test.runTest
import org.junit.Test

class UndoTest {
    private val world = LoanWorld()
    private val ledger = world.ledger

    private fun fee(parent: TransactionEntity, amount: Double = 2.0) =
        ledger.entry(amount, id = TransactionId(parent.id).feeId().value)

    private val loan = LoanEntity(name = "Raka", amount = 300.0, type = LoanType.LEND, accountId = ledger.bank.id)

    private fun record(amount: Double, note: String? = null) = LoanRecordEntity(
        loanId = loan.id,
        amount = amount,
        note = note,
        dateTime = ledger.local("2026-12-10T10:00"),
        accountId = ledger.bank.id,
        loanRecordType = LoanRecordType.DECREASE,
    )

    private fun transactionOf(record: LoanRecordEntity?) = ledger.entry(
        amount = record?.amount ?: loan.amount,
        type = if (record == null) TransactionType.EXPENSE else TransactionType.INCOME,
    ).copy(loanId = loan.id, loanRecordId = record?.id, description = record?.note)

    private suspend fun assertUndone(delete: suspend () -> com.ivy.legacy.domain.undo.UndoToken?) {
        val before = world.rows()
        val balance = world.balance()

        val token = delete().shouldNotBeNull()
        (world.rows() == before) shouldBe false

        world.undo(token)
        world.rows() shouldBe before
        world.balance() shouldBe balance

        world.undo(token)
        world.rows() shouldBe before
        world.balance() shouldBe balance
    }

    @Test
    fun `a transaction with its fee, tag and record of a loan comes back`() = runTest {
        world.prepare()
        val record = record(100.0, note = "lunch")
        val transaction = transactionOf(record)
        world.loanDao.save(loan)
        world.recordDao.save(record)
        ledger.transactionDao.saveMany(listOf(ledger.opening(1000.0), transaction, fee(transaction)))
        world.tag(transaction.id)

        assertUndone { world.deleteTransaction(transaction.id) }

        world.deleteTransaction(transaction.id).shouldNotBeNull()
        world.recordDao.findAll() shouldBe emptyList()
        world.loanDao.findAll() shouldHaveSize 1
        ledger.transactionDao.findAll() shouldHaveSize 1
        world.deleteTransaction(transaction.id) shouldBe null
    }

    @Test
    fun `the first transaction of a loan goes alone`() = runTest {
        world.prepare()
        val transaction = transactionOf(null)
        world.loanDao.save(loan)
        ledger.transactionDao.save(transaction)

        assertUndone { world.deleteTransaction(transaction.id) }
        world.deleteTransaction(transaction.id)

        world.loanDao.findAll() shouldHaveSize 1
    }

    @Test
    fun `a loan with three records comes back`() = runTest {
        world.prepare()
        val records = listOf(record(10.0, "a"), record(20.0, "b"), record(30.0))
        val transactions = listOf(transactionOf(null)) + records.map { transactionOf(it) }
        world.loanDao.save(loan)
        world.recordDao.saveMany(records)
        ledger.transactionDao.saveMany(
            transactions + fee(transactions[1]) + ledger.opening(1000.0)
        )
        world.tag(transactions[2].id)

        assertUndone { world.deleteLoan.loan(loan.id) }

        world.deleteLoan.loan(loan.id)
        world.loanDao.findAll() shouldBe emptyList()
        world.recordDao.findAll() shouldBe emptyList()
        ledger.transactionDao.findAll().map { it.title } shouldBe listOf("Opening balance")
        world.deleteLoan.loan(loan.id) shouldBe null
    }

    @Test
    fun `a record goes with its transaction and the fee of it, and comes back`() = runTest {
        world.prepare()
        val record = record(10.0, "a")
        val transaction = transactionOf(record)
        world.loanDao.save(loan)
        world.recordDao.saveMany(listOf(record, record(20.0)))
        ledger.transactionDao.saveMany(listOf(transaction, fee(transaction)))

        assertUndone { world.deleteLoan.record(record.id) }

        world.deleteLoan.record(record.id)
        world.recordDao.findAll() shouldHaveSize 1
        ledger.transactionDao.findAll() shouldBe emptyList()
    }

    private fun rule(oneTime: Boolean) = PlannedPaymentRuleEntity(
        startDate = ledger.local("2026-12-28T10:00"),
        intervalN = if (oneTime) null else 1,
        intervalType = if (oneTime) null else IntervalType.MONTH,
        oneTime = oneTime,
        type = TransactionType.EXPENSE,
        accountId = ledger.bank.id,
        amount = 15.0,
        title = "Netflix",
    )

    private suspend fun bill(oneTime: Boolean): Pair<PlannedPaymentRuleEntity, TransactionEntity> {
        world.prepare()
        val rule = rule(oneTime)
        val bill = TransactionEntity(
            accountId = ledger.bank.id,
            type = TransactionType.EXPENSE,
            amount = 15.0,
            title = "Netflix",
            dueDate = ledger.local("2026-12-28T10:00"),
            recurringRuleId = rule.id,
        )
        world.ruleDao.save(rule)
        ledger.transactionDao.saveMany(listOf(bill, ledger.opening(100.0)))
        return rule to bill
    }

    @Test
    fun `paying saves the change and copies the tags of the rule, and Batalin takes both back`() =
        runTest {
            val (rule, bill) = bill(oneTime = true)
            val own = world.tag(bill.id)
            val copied = world.tag(rule.id)
            val date = ledger.local("2026-12-22T08:00")

            assertUndone {
                world.bills.pay(bill.id) {
                    (it as Expense).copy(time = date, title = NotBlankTrimmedString.unsafe("Paid"))
                }.also { _ ->
                    val paid = ledger.transactionDao.findById(bill.id).shouldNotBeNull()
                    paid.dateTime shouldBe date
                    paid.title shouldBe "Paid"
                    world.tagDao.findAll().filter { it.associatedId == bill.id }
                        .map { it.tagId }.toSet() shouldBe setOf(own.tagId, copied.tagId)
                    world.ruleDao.findAll() shouldBe emptyList()
                }
            }

            world.bills.pay(bill.id).shouldNotBeNull()
            world.bills.pay(bill.id) shouldBe null
            world.balance() shouldBe 85.0
        }

    @Test
    fun `skipped bills come back, also the rule that ran once`() = runTest {
        val (_, bill) = bill(oneTime = true)

        assertUndone { world.bills.skip(listOf(bill.id)) }

        world.bills.skip(listOf(bill.id))
        ledger.transactionDao.findAll().filter { it.dueDate != null } shouldBe emptyList()
        world.ruleDao.findAll() shouldBe emptyList()
        world.balance() shouldBe 100.0
    }

    @Test
    fun `a stopped rule comes back with its unpaid payments`() = runTest {
        val (rule, _) = bill(oneTime = false)
        world.tag(rule.id)

        assertUndone { world.bills.stop(rule.id) }

        world.bills.stop(rule.id)
        world.ruleDao.findStopped() shouldHaveSize 1
        world.bills.stop(rule.id) shouldBe null
    }

    @Test
    fun `a deleted rule comes back with its tags and payments`() = runTest {
        val (rule, _) = bill(oneTime = false)
        world.tag(rule.id)

        assertUndone { world.bills.delete(rule.id) }

        world.bills.delete(rule.id)
        world.ruleDao.findAll() shouldBe emptyList()
        world.tagDao.findAll() shouldBe emptyList()
        world.bills.delete(rule.id) shouldBe null
        world.bills.delete(UUID.randomUUID()) shouldBe null
    }

    @Test
    fun `a one-time bill that is deleted comes back`() = runTest {
        val (rule, _) = bill(oneTime = true)

        // Stop means delete for a rule that runs once
        assertUndone { world.bills.stop(rule.id) }

        world.bills.stop(rule.id)
        world.ruleDao.findAll() shouldBe emptyList()
        world.ruleDao.findStopped() shouldBe emptyList()
    }
}
