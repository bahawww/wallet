package com.ivy.domain.usecase.account

import app.cash.turbine.test
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.model.LoanRecordType
import com.ivy.base.model.TransactionType
import com.ivy.data.DataWriteEvent
import com.ivy.data.db.entity.LoanEntity
import com.ivy.data.db.entity.LoanRecordEntity
import com.ivy.data.db.entity.PlannedPaymentRuleEntity
import com.ivy.data.db.entity.SavingsGoalEntity
import com.ivy.data.db.entity.TransactionEntity
import com.ivy.data.db.entity.TransactionTemplateEntity
import com.ivy.data.model.LoanType
import com.ivy.data.model.openingId
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.domain.usecase.Snapshot
import com.ivy.domain.usecase.WalletWorld
import com.ivy.domain.usecase.account
import com.ivy.domain.usecase.now
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.bigdecimal.shouldBeEqualIgnoringScale
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.io.IOException
import java.math.BigDecimal
import java.util.UUID

class ChangeAccountCurrencyUseCaseTest {
    private val world = WalletWorld(base = "IDR")

    /** Becomes IDR, 16.000 for one USD. */
    private val changed = account("Wise", "USD")
    private val rupiah = account("BCA", "IDR")
    private val dollar = account("Payoneer", "USD")

    private val rate = BigDecimal("16000")
    private val idr = AssetCode.unsafe("IDR")
    private val title = NotBlankTrimmedString.unsafe("Saldo awal")

    private lateinit var expense: TransactionEntity
    private lateinit var income: TransactionEntity
    private lateinit var bill: TransactionEntity
    private lateinit var toRupiah: TransactionEntity
    private lateinit var fromRupiah: TransactionEntity
    private lateinit var toDollar: TransactionEntity
    private lateinit var fromDollar: TransactionEntity
    private lateinit var elsewhere: TransactionEntity
    private lateinit var loanStart: TransactionEntity

    private val rule = rule(changed.id.value, 5.0)
    private val stopped = rule(changed.id.value, 7.0).copy(isDeleted = true)
    private val otherRule = rule(rupiah.id.value, 9.0)

    private val coffee = template(changed.id.value, 2.0)
    private val noAmount = template(changed.id.value, 0.0)
    private val out = template(changed.id.value, 4.0, to = dollar.id.value)
    private val inward = template(rupiah.id.value, 1_000.0, to = changed.id.value, toAmount = 0.1)
    private val otherTemplate = template(rupiah.id.value, 3.0)

    private val goal = SavingsGoalEntity("Laptop", 500.0, accountId = changed.id.value, saved = 50.0)
    private val oldGoal = SavingsGoalEntity(
        name = "Motor",
        amount = 100.0,
        accountId = changed.id.value,
        id = UUID.randomUUID(),
    )
    private val otherGoal = SavingsGoalEntity("Rumah", 900.0, accountId = rupiah.id.value, saved = 9.0)

    private val loanHere = loan(changed.id.value, 100.0)
    private val loanInRupiah = loan(rupiah.id.value, 500_000.0)
    private val loanInDollar = loan(dollar.id.value, 20.0)
    private val paidFromHere = record(loanHere, 30.0, changed.id.value)
    private val paidFromRupiah = record(loanHere, 160_000.0, rupiah.id.value, converted = 10.0)
    private val rupiahLoanFromHere = record(loanInRupiah, 2.0, changed.id.value, converted = 32_000.0)
    private val dollarLoanFromHere = record(loanInDollar, 1.0, changed.id.value)

    private suspend fun fill() = with(world) {
        add(changed, rupiah, dollar)
        income = entry(changed, 1_000.0, TransactionType.INCOME)
        expense = entry(changed, 10.0)
        bill = entry(changed, 5.0).copy(dateTime = null, dueDate = now)
        transactionDao.save(bill)
        toRupiah = entry(changed, 10.0, TransactionType.TRANSFER, to = rupiah, toAmount = 150_000.0)
        fromRupiah = entry(rupiah, 16_000.0, TransactionType.TRANSFER, to = changed, toAmount = 1.0)
        toDollar = entry(changed, 3.0, TransactionType.TRANSFER, to = dollar)
        fromDollar = entry(dollar, 2.0, TransactionType.TRANSFER, to = changed)
        elsewhere = entry(rupiah, 7_000.0)
        loanStart = entry(changed, 100.0).copy(loanId = loanHere.id)
        transactionDao.save(loanStart)

        ruleDao.saveMany(listOf(rule, stopped, otherRule))
        templateDao.saveMany(listOf(coffee, noAmount, out, inward, otherTemplate))
        goalDao.saveMany(listOf(goal, oldGoal, otherGoal))
        loanDao.saveMany(listOf(loanHere, loanInRupiah, loanInDollar))
        loanRecordDao.saveMany(
            listOf(paidFromHere, paidFromRupiah, rupiahLoanFromHere, dollarLoanFromHere)
        )
    }

    private suspend fun change(balance: BigDecimal = BigDecimal("13000000")) =
        world.changeCurrency(changed, idr, rate, balance, title)

    private suspend fun stored(row: TransactionEntity) = world.transactionDao.findById(row.id)!!

    @Test
    fun `every amount of the account is converted once`() = runTest {
        fill()

        change()

        stored(income).amount shouldBe 16_000_000.0
        stored(expense).amount shouldBe 160_000.0
        stored(bill).amount shouldBe 80_000.0
        stored(elsewhere).amount shouldBe 7_000.0

        // What the other accounts give and get stays
        stored(toRupiah).let { it.amount to it.toAmount } shouldBe (160_000.0 to 150_000.0)
        stored(fromRupiah).let { it.amount to it.toAmount } shouldBe (16_000.0 to 16_000.0)
        stored(toDollar).let { it.amount to it.toAmount } shouldBe (48_000.0 to 3.0)
        stored(fromDollar).let { it.amount to it.toAmount } shouldBe (2.0 to 32_000.0)

        val rules = world.snapshot().rules.associate { it.id to it.amount }
        rules shouldBe mapOf(rule.id to 80_000.0, stopped.id to 112_000.0, otherRule.id to 9.0)

        val templates = world.snapshot().templates.associate { it.id to (it.amount to it.toAmount) }
        templates shouldBe mapOf(
            coffee.id to (32_000.0 to null),
            noAmount.id to (0.0 to null),
            out.id to (64_000.0 to 4.0),
            inward.id to (1_000.0 to 1_600.0),
            otherTemplate.id to (3.0 to null),
        )

        val goals = world.snapshot().goals.associate { it.id to (it.amount to it.saved) }
        goals shouldBe mapOf(
            goal.id to (8_000_000.0 to 800_000.0),
            oldGoal.id to (1_600_000.0 to null),
            otherGoal.id to (900.0 to 9.0),
        )

        world.accountDao.findById(changed.id.value)?.currency shouldBe "IDR"
        world.accountRepository.findById(changed.id)?.asset shouldBe idr
    }

    @Test
    fun `loans keep what is left`() = runTest {
        fill()

        change()

        val loans = world.snapshot().loans.associate { it.id to it.amount }
        // 100 - 30 - 10 = 60 USD = 960.000 left, with 480.000 and 160.000 paid
        loans shouldBe mapOf(
            loanHere.id to 1_600_000.0,
            loanInRupiah.id to 500_000.0,
            loanInDollar.id to 20.0,
        )
        stored(loanStart).amount shouldBe 1_600_000.0
        val records = world.snapshot().records.associate { it.id to (it.amount to it.convertedAmount) }
        records shouldBe mapOf(
            paidFromHere.id to (480_000.0 to 480_000.0),
            paidFromRupiah.id to (160_000.0 to 160_000.0),
            rupiahLoanFromHere.id to (32_000.0 to 32_000.0),
            dollarLoanFromHere.id to (16_000.0 to 1.0),
        )
    }

    @Test
    fun `the account has the given balance and the others keep theirs`() = runTest {
        fill()
        val rupiahBefore = world.balance(rupiah)
        val dollarBefore = world.balance(dollar)
        world.preferences[SharedPrefs.ACCOUNTS_WITHOUT_BALANCE] = changed.id.value.toString()

        world.observer.writeEvents.test {
            change()
            awaitItem() shouldBe DataWriteEvent.AllDataChange
            awaitItem() shouldBe DataWriteEvent.TransactionsChange
        }

        world.balance(changed) shouldBeEqualIgnoringScale BigDecimal("13000000")
        world.balance(rupiah) shouldBeEqualIgnoringScale rupiahBefore
        world.balance(dollar) shouldBeEqualIgnoringScale dollarBefore
        world.preferences[SharedPrefs.ACCOUNTS_WITHOUT_BALANCE] shouldBe ""
    }

    @Test
    fun `a second call with the old account does not convert again`() = runTest {
        fill()
        change()
        val once = world.snapshot()

        change()

        world.snapshot() shouldBe once
    }

    @Test
    fun `a failure at any write changes nothing, and the next try converts once`() = runTest {
        fill()
        world.preferences[SharedPrefs.ACCOUNTS_WITHOUT_BALANCE] = changed.id.value.toString()
        world.failAt = -1
        change()
        val writes = world.writes
        val expected = world.snapshot()

        // Loans, records, transactions, rules, templates, goals, opening balance, account
        writes shouldBe 8
        for (failing in 1..writes) {
            val other = ChangeAccountCurrencyUseCaseTest()
            other.fill()
            other.world.preferences[SharedPrefs.ACCOUNTS_WITHOUT_BALANCE] = "kept"
            val start = other.world.snapshot()
            other.world.failAt = failing

            shouldThrow<IOException> { other.change() }

            other.world.snapshot() shouldBe start
            other.world.accountRepository.findById(other.changed.id)?.asset?.code shouldBe "USD"
            other.world.preferences[SharedPrefs.ACCOUNTS_WITHOUT_BALANCE] shouldBe "kept"

            other.world.failAt = 0
            other.change()
            other.world.snapshot().amounts() shouldBe expected.amounts()
        }
    }

    /** Every number of the database, so two worlds with other ids can be compared. */
    private fun Snapshot.amounts(): List<String> = listOf(
        transactions.map { "${it.amount} ${it.toAmount}" },
        rules.map { "${it.amount}" },
        templates.map { "${it.amount} ${it.toAmount}" },
        goals.map { "${it.amount} ${it.saved}" },
        loans.map { "${it.amount}" },
        records.map { "${it.amount} ${it.convertedAmount}" },
    ).flatMap { it.sorted() }

    @Test
    fun `without a rate only the code changes`() = runTest {
        fill()
        val before = world.snapshot()
        val balance = world.balance(changed)

        world.changeCurrency(changed, idr, null, balance, title)

        val after = world.snapshot()
        after.copy(accounts = before.accounts) shouldBe before
        after.accounts.single { it.id == changed.id.value }.currency shouldBe "IDR"
    }

    @Test
    fun `a template between two currencies does not get an amount that nobody gave it`() = runTest {
        fill()
        val outward = template(changed.id.value, 4.0, to = rupiah.id.value)
        val arriving = template(rupiah.id.value, 1_000.0, to = changed.id.value)
        world.templateDao.saveMany(listOf(outward, arriving))

        change()

        val templates = world.snapshot().templates.associate { it.id to (it.amount to it.toAmount) }
        templates[outward.id] shouldBe (64_000.0 to null)
        templates[arriving.id] shouldBe (1_000.0 to null)
    }

    @Test
    fun `an amount never rounds away to nothing`() = runTest {
        world.add(changed)
        val small = world.entry(changed, 0.2)

        world.changeCurrency(changed, idr, BigDecimal.ONE, BigDecimal("-1"), title)

        stored(small).amount shouldBe 1.0
        world.transactionDao.findById(openingId(changed.id).value) shouldBe null
    }

    private fun rule(accountId: UUID, amount: Double) = PlannedPaymentRuleEntity(
        startDate = now,
        intervalN = 1,
        intervalType = null,
        oneTime = false,
        type = TransactionType.EXPENSE,
        accountId = accountId,
        amount = amount,
    )

    private fun template(
        accountId: UUID,
        amount: Double,
        to: UUID? = null,
        toAmount: Double? = null,
    ) = TransactionTemplateEntity(
        type = if (to == null) TransactionType.EXPENSE else TransactionType.TRANSFER,
        amount = amount,
        accountId = accountId,
        toAccountId = to,
        toAmount = toAmount,
        id = UUID.randomUUID(),
    )

    private fun loan(accountId: UUID, amount: Double) =
        LoanEntity(name = "Budi", amount = amount, type = LoanType.LEND, accountId = accountId)

    private fun record(
        loan: LoanEntity,
        amount: Double,
        accountId: UUID,
        converted: Double? = null,
    ) = LoanRecordEntity(
        loanId = loan.id,
        amount = amount,
        dateTime = now,
        accountId = accountId,
        convertedAmount = converted,
        loanRecordType = LoanRecordType.DECREASE,
    )
}
