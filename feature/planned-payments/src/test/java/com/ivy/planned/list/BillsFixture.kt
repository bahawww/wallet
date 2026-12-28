@file:Suppress("MagicNumber", "LongParameterList", "DataClassDefaultValues")

package com.ivy.planned.list

import com.ivy.base.model.TransactionType
import com.ivy.data.model.AccountId
import com.ivy.data.model.CategoryId
import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.model.IntervalType
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.Transaction
import com.ivy.data.model.TransactionId
import com.ivy.data.model.TransactionMetadata
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.model.primitive.PositiveDouble
import com.ivy.domain.money.MoneyContext
import com.ivy.legacy.datamodel.PlannedPaymentRule
import com.ivy.legacy.incrementDate
import com.ivy.ui.testing.kit.FxBill
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFixtureDomain
import kotlinx.collections.immutable.toImmutableList
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.util.UUID

/** The bills of the pictures as the data of the app. */
object BillsFixture {
    val December: YearMonth = YearMonth.of(2026, 12)
    private val Rupiah = AssetCode.unsafe(KitFixture.Currency)

    /** Paid in December, and what is not paid yet. Later months come from the rules. */
    fun transactions(): List<Transaction> =
        KitFixtureDomain.transactions().filter { it.metadata.recurringRuleId != null } +
            KitFixture.Bills.filter { it.paidBy == null }.map { unpaid(it) }

    fun data(
        rules: List<PlannedPaymentRule> = KitFixtureDomain.rules(),
        transactions: List<Transaction> = transactions(),
        skipped: Map<UUID, List<Instant>> = emptyMap(),
        rates: Map<String, Double> = emptyMap(),
    ): BillsData {
        val categories = KitFixtureDomain.categories()
        return BillsData(
            rules = rules,
            transactions = transactions,
            skipped = skipped,
            accounts = KitFixtureDomain.accounts().associateBy { it.id },
            categories = categories.associateBy { it.id },
            money = MoneyContext(
                today = KitFixture.Today,
                base = Rupiah,
                decimals = 0,
                knownCategories = categories.map { it.id.value }.toSet(),
                dayOf = { it.atZone(KitFixture.Zone).toLocalDate() },
                toBase = { value ->
                    val rate = if (value.asset == Rupiah) 1.0 else rates[value.asset.code]
                    rate?.let { (value.amount.value * it).toBigDecimal() }
                },
            ),
            zone = KitFixture.Zone,
            occurrences = ::occurrences,
        )
    }

    /** As PlannedPaymentsGenerator.occurrences does it. */
    private fun occurrences(rule: PlannedPaymentRule): ((Int) -> Instant)? {
        val start = rule.startDate
        val every = rule.intervalN?.toLong()
        val type = rule.intervalType
        if (start == null || every == null || type == null) return null
        return { n -> type.incrementDate(start, n * every, KitFixture.Zone) }
    }

    fun instant(date: LocalDate): Instant = date.atTime(LocalTime.NOON).atZone(KitFixture.Zone).toInstant()

    fun unpaid(bill: FxBill, date: LocalDate = bill.due): Transaction {
        val id = TransactionId(UUID.nameUUIDFromBytes("due:${bill.name}:$date".toByteArray()))
        val value = PositiveValue(PositiveDouble.unsafe(bill.amount.toDouble()), Rupiah)
        val account = AccountId(KitFixtureDomain.accountId(bill.account))
        val category = CategoryId(KitFixtureDomain.categoryId(bill.category))
        val title = NotBlankTrimmedString.unsafe(bill.name)
        val metadata = TransactionMetadata(KitFixtureDomain.billId(bill), paidForDateTime = null, loanRecordId = null)
        return if (bill.income) {
            Income(
                id, title, null, category, instant(date), false, metadata, emptyList(), value, account,
            )
        } else {
            Expense(
                id, title, null, category, instant(date), false, metadata, emptyList(), value, account,
            )
        }
    }

    /** A monthly or weekly expense that the pictures add. */
    fun rule(
        name: String,
        category: String,
        account: String,
        amount: Double,
        start: LocalDate,
        every: IntervalType = IntervalType.MONTH,
        type: TransactionType = TransactionType.EXPENSE,
    ): PlannedPaymentRule = PlannedPaymentRule(
        id = UUID.nameUUIDFromBytes("bill:$name".toByteArray()),
        startDate = instant(start),
        intervalN = 1,
        intervalType = every,
        oneTime = false,
        type = type,
        accountId = KitFixtureDomain.accountId(account),
        amount = amount,
        categoryId = KitFixtureDomain.categoryId(category),
        title = name,
    )

    fun stopped(name: String): List<PlannedPaymentRule> =
        KitFixtureDomain.rules().map { if (it.title == name) it.copy(isDeleted = true) else it }

    fun state(
        data: BillsData = data(),
        month: YearMonth = December,
        day: LocalDate? = null,
        isByAmount: Boolean = false,
        isDoneOpen: Boolean = false,
    ): PlannedPaymentsScreenState = PlannedPaymentsScreenState(
        isLoading = false,
        today = KitFixture.Today,
        month = month,
        months = listOf(month.minusMonths(1), month, month.plusMonths(1))
            .filter { it >= December }
            .map { data.month(it) }
            .toImmutableList(),
        day = day,
        isByAmount = isByAmount,
        isDoneOpen = isDoneOpen,
        goesToTop = false,
        asksNotification = false,
    )
}
