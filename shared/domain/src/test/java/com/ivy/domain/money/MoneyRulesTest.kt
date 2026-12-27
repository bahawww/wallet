package com.ivy.domain.money

import com.ivy.data.model.AccountId
import com.ivy.data.model.CategoryId
import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.Transaction
import com.ivy.data.model.TransactionId
import com.ivy.data.model.TransactionMetadata
import com.ivy.data.model.Transfer
import com.ivy.data.model.feeId
import com.ivy.data.model.isOpening
import com.ivy.data.model.openingId
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.PositiveDouble
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.util.UUID

/** Plain JVM test: src/test of shared/domain. */
class MoneyRulesTest {
    private val today = LocalDate.of(2026, 12, 24)
    private val cash = AccountId(UUID.randomUUID())
    private val dollars = AccountId(UUID.randomUUID())
    private val food = UUID.randomUUID()
    private val dayOf = { time: Instant -> time.atOffset(ZoneOffset.UTC).toLocalDate() }
    private val toBase = { value: PositiveValue ->
        val rate = mapOf("IDR" to 1.0, "USD" to 10_000.0)[value.asset.code]
        rate?.let { value.amount.value.toBigDecimal() * it.toBigDecimal() }
    }

    @Test
    fun `an opening balance is known by its id, a fee and a new transaction are not`() {
        openingId(cash) shouldBe openingId(cash)
        openingId(cash).isOpening shouldBe true
        openingId(cash).value.toString()[14] shouldBe '8'
        openingId(cash).feeId().isOpening shouldBe false
        TransactionId(UUID.randomUUID()).isOpening shouldBe false
    }

    @Test
    fun `only what is paid until today counts, in every account`() {
        val transactions = listOf(
            expense(100.0),
            expense(2.0, account = dollars, currency = "USD"),
            expense(7.0, currency = "XAU"),
            income(900.0),
            income(5_000.0, id = openingId(cash)),
            transfer(300.0),
            expense(1_000.0, settled = false),
            expense(1_000.0, day = today.plusDays(1)),
        )
        val entries = transactions.entries(today, setOf(food), dayOf, toBase)
        val december = PeriodRules(1).range(YearMonth.of(2026, 12))

        entries.size shouldBe 4
        entries.expense(december).toDouble() shouldBe 20_100.0
        entries.income(december).toDouble() shouldBe 900.0
        entries.filter(InsightFilter(accounts = setOf(cash.value))::accepts)
            .expense(december).toDouble() shouldBe 100.0
        entries.filter(InsightFilter(categories = setOf(null))::accepts)
            .expense(december).toDouble() shouldBe 20_100.0
    }

    @Test
    fun `a deleted category is no category`() {
        val spent = listOf(expense(1.0, category = food), expense(1.0, category = UUID.randomUUID()))
        spent.entries(today, setOf(food), dayOf, toBase).map { it.category } shouldBe listOf(food, null)
    }

    @Test
    fun `the balance of an earlier day has the opening balance and both sides of a transfer`() {
        val transactions = listOf(
            income(5_000.0, id = openingId(cash)),
            expense(100.0, day = today.minusDays(3)),
            transfer(300.0, day = today.minusDays(1)),
            income(50.0),
        )
        fun at(daysAgo: Long, accounts: Set<AccountId>, now: Int) = transactions.balanceAt(
            today.minusDays(daysAgo),
            BigDecimal(now),
            today,
            accounts.map { it.value }.toSet(),
            dayOf,
            toBase
        ).toDouble()

        at(0, setOf(cash), now = 4_650) shouldBe 4_650.0
        at(1, setOf(cash), now = 4_650) shouldBe 4_600.0
        at(2, setOf(cash), now = 4_650) shouldBe 4_900.0
        at(90, setOf(cash), now = 4_650) shouldBe 5_000.0
        at(2, setOf(cash, dollars), now = 4_950) shouldBe 4_900.0
    }

    @Test
    fun `the usual spending is the average of the finished months that have data`() {
        val spent = listOf(
            expense(300.0, day = LocalDate.of(2026, 11, 2)),
            expense(100.0, day = LocalDate.of(2026, 11, 30)),
            expense(200.0, day = LocalDate.of(2026, 9, 30)),
            expense(999.0, day = LocalDate.of(2026, 8, 1)),
        )
        val entries = spent.entries(today, emptySet(), dayOf, toBase)
        fun usual(month: YearMonth) =
            usualSpending(entries, entries.map { it.day }.toSet(), month, today, PeriodRules(1))

        // October has no transaction, and November has no day 31
        val december = usual(YearMonth.of(2026, 12))!!
        december.size shouldBe 31
        listOf(1, 2, 29, 30, 31).map { december[it - 1].toDouble() } shouldBe
            listOf(0.0, 150.0, 150.0, 300.0, 300.0)
        // December is not finished
        usual(YearMonth.of(2027, 1))!!.last().toDouble() shouldBe 400.0
        usual(YearMonth.of(2026, 8)) shouldBe null
    }

    @Test
    fun `a month starts on the day of the salary`() {
        fun range(start: Int, month: Int) =
            PeriodRules(start).range(YearMonth.of(2026, month)).let { "${it.from} ${it.to}" }

        range(1, 2) shouldBe "2026-02-01 2026-02-28"
        range(5, 12) shouldBe "2026-12-05 2027-01-04"
        range(15, 12) shouldBe "2026-12-15 2027-01-14"
        range(16, 12) shouldBe "2026-11-16 2026-12-15"
        range(25, 12) shouldBe "2026-11-25 2026-12-24"
        range(31, 3) shouldBe "2026-02-28 2026-03-30"
        PeriodRules(25).monthOf(today) shouldBe YearMonth.of(2026, 12)
        PeriodRules(25).monthOf(today.plusDays(1)) shouldBe YearMonth.of(2027, 1)
        PeriodRules(5).monthOf(LocalDate.of(2026, 12, 4)) shouldBe YearMonth.of(2026, 11)
        for (start in 1..31) {
            val periods = PeriodRules(start)
            for (n in 0L..800L) {
                val day = LocalDate.of(2026, 1, 1).plusDays(n)
                (day in periods.range(periods.monthOf(day))) shouldBe true
            }
        }
    }

    @Test
    fun `the last days and months end today`() {
        PeriodRules(1).lastDays(7, today) shouldBe DayRange(LocalDate.of(2026, 12, 18), today)
        PeriodRules(1).lastWeeks(4, today).days shouldBe 28
        PeriodRules(1).lastMonths(6, today).from shouldBe LocalDate.of(2026, 7, 1)
        PeriodRules(25).lastMonths(1, today).from shouldBe LocalDate.of(2026, 11, 25)
    }

    @Test
    fun `a running month is compared until the same day`() {
        fun compared(month: YearMonth) = PeriodRules(1).comparison(month, today)
        compared(YearMonth.of(2026, 12)) shouldBe
            DayRange(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 24))
        compared(YearMonth.of(2026, 11))!!.to shouldBe LocalDate.of(2026, 10, 31)
        compared(YearMonth.of(2027, 1)) shouldBe null
    }

    @Test
    fun `a loan is read in the order of its records`() {
        fun step(amount: Int, more: Boolean = false, interest: Boolean = false) =
            LoanStep(BigDecimal(amount), more, interest)

        val steps = listOf(step(333), step(50, interest = true), step(200, more = true))
        val open = loanSum(BigDecimal(1_000), 3, steps, 0)
        open.coupons.map { it.toInt() } shouldBe listOf(333, 333, 334, 200)
        open.paidCoupons shouldBe 1
        open.rest.toInt() shouldBe 867
        open.interest.toInt() shouldBe 50

        val over = loanSum(BigDecimal(100), 1, listOf(step(150), step(50, more = true)), 0)
        over.kinds shouldBe listOf(LoanStepKind.PAYMENT, LoanStepKind.RETURN)
        over.rest.signum() shouldBe 0
        loanSum(BigDecimal(100), 1, listOf(step(150)), 0).rest.toInt() shouldBe -50

        val many = loanSum(BigDecimal(100), 5, List(4) { step(10, more = true) }, 0)
        many.coupons.map { it.toInt() } shouldBe listOf(20, 20, 20, 20, 20, 40)

        val december = 2026 * 12 + 11
        couponDate(december, 31, 0) shouldBe LocalDate.of(2026, 12, 31)
        couponDate(december, 31, 2) shouldBe LocalDate.of(2027, 2, 28)
    }

    @Test
    fun `a loan in another currency keeps what is left`() {
        val steps = listOf(
            LoanStep(BigDecimal(300_000), isIncrease = false, isInterest = false),
            LoanStep(BigDecimal(30_000), isIncrease = false, isInterest = true),
            LoanStep(BigDecimal(100_000), isIncrease = true, isInterest = false),
        )
        val moved = movedLoan(BigDecimal(900_000), steps, BigDecimal("0.0000598802"), currencyDecimals("USD"))

        moved.records shouldBe listOf("17.96", "1.80", "5.99").map(::BigDecimal)
        val movedSteps = steps.zip(moved.records) { step, amount -> step.copy(amount = amount) }
        // 700.000 x 0,0000598802
        loanSum(moved.amount, 1, movedSteps, 2).rest shouldBe BigDecimal("41.92")
        listOf("IDR", "JPY", "USD", "KWD", "BTC").map(::currencyDecimals) shouldBe listOf(0, 0, 2, 2, 8)
    }

    private fun value(amount: Double, currency: String) =
        PositiveValue(PositiveDouble.unsafe(amount), AssetCode.unsafe(currency))

    private fun expense(
        amount: Double,
        day: LocalDate = today,
        account: AccountId = cash,
        currency: String = "IDR",
        category: UUID? = null,
        settled: Boolean = true,
    ): Transaction = Expense(
        id = TransactionId(UUID.randomUUID()), title = null, description = null,
        category = category?.let(::CategoryId), time = day.noon(), settled = settled,
        metadata = Metadata, tags = emptyList(), value = value(amount, currency), account = account
    )

    private fun income(amount: Double, id: TransactionId = TransactionId(UUID.randomUUID())): Transaction = Income(
        id = id, title = null, description = null, category = null, time = today.noon(), settled = true,
        metadata = Metadata, tags = emptyList(), value = value(amount, "IDR"), account = cash
    )

    private fun transfer(amount: Double, day: LocalDate = today): Transaction = Transfer(
        id = TransactionId(UUID.randomUUID()), title = null, description = null, category = null,
        time = day.noon(), settled = true, metadata = Metadata, tags = emptyList(),
        fromAccount = cash, fromValue = value(amount, "IDR"),
        toAccount = dollars, toValue = value(amount / 10_000, "USD")
    )

    private fun LocalDate.noon(): Instant = atTime(12, 0).toInstant(ZoneOffset.UTC)

    private companion object {
        val Metadata = TransactionMetadata(recurringRuleId = null, paidForDateTime = null, loanRecordId = null)
    }
}
