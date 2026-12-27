package com.ivy.domain.money

import com.ivy.base.model.TransactionType
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.CategoryId
import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.TagId
import com.ivy.data.model.Transaction
import com.ivy.data.model.TransactionId
import com.ivy.data.model.TransactionMetadata
import com.ivy.data.model.Transfer
import com.ivy.data.model.openingId
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.model.primitive.PositiveDouble
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.util.UUID

/** Budget totals, the shared filter and the opening balance. Plain JVM test. */
class SharedRulesTest {
    private val today = LocalDate.of(2026, 12, 24)
    private val cash = AccountId(UUID.randomUUID())
    private val dollars = AccountId(UUID.randomUUID())
    private val food = UUID.randomUUID()
    private val school = UUID.randomUUID()
    private val dayOf = { time: Instant -> time.atOffset(ZoneOffset.UTC).toLocalDate() }
    private val toBase = { value: PositiveValue ->
        mapOf("IDR" to 1, "USD" to 16_700)[value.asset.code]
            ?.let { value.amount.value.toBigDecimal() * it.toBigDecimal() }
    }

    @Test
    fun `while the wallet loads it has the cards of the last time`() {
        val all = List(5) { UUID.randomUUID() }
        val (a, b, c) = all
        val (d, e) = all.drop(3)
        val money = mapOf(a to 1, b to 50, c to 40, d to 2, e to 30).mapValues { it.value.toBigDecimal() }

        walletCards(all, money, last = emptyList()) shouldBe WalletCards(listOf(b, c, e), listOf(a, d))
        walletCards(all, balances = null, last = listOf(b, c, e, d, a)) shouldBe
            WalletCards(listOf(b, c, e), listOf(a, d))
        walletCards(all, balances = null, last = emptyList()) shouldBe WalletCards(listOf(a, b, c), listOf(d, e))
        walletCards(all.take(4), money, last = emptyList()) shouldBe WalletCards(all.take(4), emptyList())
    }

    @Test
    fun `the cells of a year have the spending of their own months`() {
        fun spent(day: String, amount: Int, isIncome: Boolean = false) = Entry(
            UUID.randomUUID(),
            LocalDate.parse(day),
            isIncome,
            amount.toBigDecimal(),
            cash.value,
            food,
        )
        val entries = listOf(
            spent("2025-12-25", 1),
            spent("2026-01-24", 2),
            spent("2026-01-25", 4),
            spent("2026-03-01", 8, isIncome = true),
            spent("2025-12-24", 16),
        )

        entries.expenseByMonth(2026, PeriodRules(startDay = 1)).mapValues { it.value.toInt() } shouldBe
            mapOf(YearMonth.of(2026, 1) to 6)
        entries.expenseByMonth(2026, PeriodRules(startDay = 25)).mapValues { it.value.toInt() } shouldBe
            mapOf(YearMonth.of(2026, 1) to 3, YearMonth.of(2026, 2) to 4)
    }

    @Test
    fun `budgets of categories add up, a budget for everything replaces them`() {
        val food = share(limit = 1_500, spent = 1_280)
        val leisure = share(limit = 300, spent = 373)
        emptyList<BudgetShare>().totals() shouldBe BudgetTotals(null, null)

        listOf(food, leisure).totals().first!!.left.toInt() shouldBe 147
        val small = share(limit = 4_000, spent = 4_260, isForAll = true)
        val all = listOf(food, small, share(limit = 5_000, spent = 4_260, isForAll = true))
        all.totals().first!!.left.toInt() shouldBe 740

        val week = share(limit = 100, spent = 120, isWeekly = true)
        listOf(week).totals().first!!.left.toInt() shouldBe -20
        listOf(week, food).totals().let {
            it.first shouldBe it.month
            it.first!!.left.toInt() shouldBe 220
            it.week!!.isWeekly shouldBe true
        }
    }

    @Test
    fun `an empty filter has everything but the opening balance`() {
        val transactions = listOf(expense(1.0), transfer(2.0), expense(3.0, settled = false))
        (transactions + expense(4.0, id = openingId(cash))).found(TransactionFilter()) shouldBe transactions
    }

    @Test
    fun `days, types and accounts`() {
        val old = expense(1.0, day = today.minusDays(30))
        val moved = transfer(2.0)
        val paid = expense(3.0)
        val all = listOf(old, moved, paid)

        all.found(TransactionFilter(range = DayRange(today.minusDays(1), today))) shouldBe listOf(moved, paid)
        all.found(TransactionFilter(types = setOf(TransactionType.TRANSFER))) shouldBe listOf(moved)
        // Both sides of a transfer
        all.found(TransactionFilter(accounts = setOf(dollars.value))) shouldBe listOf(moved)
        all.found(TransactionFilter(accounts = setOf(cash.value))) shouldBe all
    }

    @Test
    fun `without a category means a deleted one too, but not a transfer`() {
        val eaten = expense(1.0, category = food)
        val none = expense(2.0)
        val deleted = expense(3.0, category = UUID.randomUUID())
        val all = listOf(eaten, none, deleted, transfer(4.0))

        all.found(TransactionFilter(categories = setOf(null))) shouldBe listOf(none, deleted)
        all.found(TransactionFilter(categories = setOf(food))) shouldBe listOf(eaten)
        all.found(InsightFilter(categories = setOf(food, null)).within(null)) shouldBe listOf(eaten, none, deleted)
    }

    @Test
    fun `amounts are compared in the base currency and as they are shown`() {
        val low = expense(49_999.4)
        val rounded = expense(49_999.5)
        val asked = expense(5.0, currency = "USD")
        val unknown = expense(9_000_000.0, currency = "XAU")
        val all = listOf(low, rounded, asked, unknown)
        fun between(min: Int?, max: Int?) =
            all.found(TransactionFilter(minAmount = min?.toBigDecimal(), maxAmount = max?.toBigDecimal()))

        between(50_000, null) shouldBe listOf(rounded, asked)
        between(null, 50_000) shouldBe listOf(low, rounded, unknown)
        between(100_000, 50_000) shouldBe listOf(rounded, asked)
        between(0, 0) shouldBe all
        between(50_000, 0) shouldBe listOf(rounded, asked)
    }

    @Test
    fun `words are in the title or in the note, tags are any of the chosen ones`() {
        val coffee = expense(1.0, title = "Kopi Kenangan", tags = listOf(school))
        val lunch = expense(2.0, title = "Makan siang", note = "sama KOPI", tags = listOf(school, food))
        val other = expense(3.0)
        val all = listOf(coffee, lunch, other)

        all.found(TransactionFilter(words = listOf(" kopi ", "bakso"))) shouldBe listOf(coffee, lunch)
        all.found(TransactionFilter(words = listOf("kopi"), withoutWords = listOf("siang"))) shouldBe listOf(coffee)
        all.found(TransactionFilter(words = listOf(" "))) shouldBe all
        all.found(TransactionFilter(tags = setOf(school))) shouldBe listOf(coffee, lunch)
        all.found(TransactionFilter(tags = setOf(school), withoutTags = setOf(food))) shouldBe listOf(coffee)
    }

    @Test
    fun `an opening balance fills what the transactions do not explain`() {
        val account = Account(
            cash,
            NotBlankTrimmedString.unsafe("Tunai"),
            AssetCode.unsafe("IDR"),
            ColorInt(0),
            null,
            true,
            0.0
        )
        val title = NotBlankTrimmedString.unsafe("Saldo awal")
        val time = today.noon()
        val others = listOf(expense(100.0), transfer(50.0), expense(7.0, settled = false))

        val amount = others.openingFor(account, BigDecimal(500), today, dayOf)
        amount.toDouble() shouldBe 650.0
        val opening = openingTransaction(account, amount, title, time) as Income
        opening.id shouldBe openingId(cash)
        opening.title shouldBe title
        // The old one is replaced, not added to
        (others + opening).openingFor(account, BigDecimal(-200), today, dayOf).let {
            it.toDouble() shouldBe -50.0
            (openingTransaction(account, it, title, time) is Expense) shouldBe true
        }
        openingTransaction(account, BigDecimal("0.00"), title, time) shouldBe null
    }

    private fun List<Transaction>.found(filter: TransactionFilter) =
        matching(filter, setOf(food), dayOf, toBase, decimals = 0)

    private fun share(limit: Int, spent: Int, isForAll: Boolean = false, isWeekly: Boolean = false) =
        BudgetShare(isWeekly, isForAll, limit.toBigDecimal(), spent.toBigDecimal())

    private fun value(amount: Double, currency: String) =
        PositiveValue(PositiveDouble.unsafe(amount), AssetCode.unsafe(currency))

    private fun expense(
        amount: Double,
        id: TransactionId = TransactionId(UUID.randomUUID()),
        day: LocalDate = today,
        currency: String = "IDR",
        category: UUID? = null,
        settled: Boolean = true,
        title: String? = null,
        note: String? = null,
        tags: List<UUID> = emptyList(),
    ): Transaction = Expense(
        id = id, title = title?.let(NotBlankTrimmedString::unsafe),
        description = note?.let(NotBlankTrimmedString::unsafe), category = category?.let(::CategoryId),
        time = day.noon(), settled = settled, metadata = Metadata, tags = tags.map(::TagId),
        value = value(amount, currency), account = cash
    )

    private fun transfer(amount: Double): Transaction = Transfer(
        id = TransactionId(UUID.randomUUID()), title = null, description = null, category = null,
        time = today.noon(), settled = true, metadata = Metadata, tags = emptyList(),
        fromAccount = cash, fromValue = value(amount, "IDR"),
        toAccount = dollars, toValue = value(amount, "USD")
    )

    private fun LocalDate.noon(): Instant = atTime(12, 0).toInstant(ZoneOffset.UTC)

    private companion object {
        val Metadata = TransactionMetadata(recurringRuleId = null, paidForDateTime = null, loanRecordId = null)
    }
}
