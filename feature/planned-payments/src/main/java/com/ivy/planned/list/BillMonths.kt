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
import com.ivy.data.model.Transfer
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.model.primitive.PositiveDouble
import com.ivy.legacy.datamodel.PlannedPaymentRule
import com.ivy.legacy.ui.kit.kitInterval
import com.ivy.legacy.ui.kit.toBill
import com.ivy.ui.kit.model.BillUi
import kotlinx.collections.immutable.toImmutableList
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

private const val DaysInYear = 365.0
private const val WeeksInYear = 52.0
private const val MonthsInYear = 12.0

/** A bill of a month. */
private class Entry(
    val bill: BillUi,
    val isDone: Boolean,
    /** Counts for "Harus dibayar": money that goes out and is not paid. */
    val owed: Double,
)

/**
 * What [month] shows: the payments that are not paid, the paid ones at the date they were due, and the dates that the
 * generator has not reached yet. The month of today also has what is left of the months before.
 * Marks and equal dates keep the order in which the data was saved.
 */
fun BillsData.month(month: YearMonth): BillMonth {
    val today = money.today
    val first = month.atDay(1)
    val last = month.atEndOfMonth()
    val days = first..last
    val isNow = month == YearMonth.from(today)
    val entries = unpaid().filter { it.bill.due in days || isNow && it.bill.due < first } +
        paid().filter { it.bill.due in days } +
        planned(maxOf(today, first), last)
    val open = entries.filter { !it.isDone }.sortedBy { it.bill.due }
    val (late, next) = open.partition { it.bill.due < today }
    val marked = entries.filter { it.bill.due in days }.groupBy { it.bill.due.dayOfMonth }
    return BillMonth(
        month = month,
        total = rounded(open.sumOf { it.owed }),
        late = late.map { it.bill }.toImmutableList(),
        next = next.map { it.bill }.toImmutableList(),
        done = entries.filter { it.isDone }.sortedByDescending { it.bill.due }.map { it.bill }.toImmutableList(),
        days = marked.map { (day, list) ->
            BillDay(
                day = day,
                bills = list.map { it.bill }.toImmutableList(),
                isDone = list.all { it.isDone },
                isLate = list.any { !it.isDone && it.bill.due < today },
            )
        }.toImmutableList(),
    )
}

/** Semua jadwal: every running rule with its next date, the stopped ones by name, and what a month costs. */
fun BillsData.schedules(): AllSchedules {
    val (stopped, running) = rules.partition { it.isDeleted }
    val saved = transactions.withIndex().associate { (index, transaction) -> transaction.id.value to index }
    val next = running.mapNotNull { rule -> next(rule)?.let { rule to it } }
        .sortedWith(compareBy({ (_, it) -> it.bill.due }, { (_, it) -> saved[it.bill.id] ?: Int.MAX_VALUE }))
    val (incomes, expenses) = next.partition { (rule, _) -> rule.type == TransactionType.INCOME }
    return AllSchedules(
        average = rounded(
            running.filter { !it.oneTime && it.type == TransactionType.EXPENSE }.sumOf { yearly(it) } / MonthsInYear
        ),
        expenses = expenses.map { it.second }.toImmutableList(),
        incomes = incomes.map { it.second }.toImmutableList(),
        stopped = stopped.mapNotNull { stopped(it) }.sortedBy { it.bill.name.lowercase() }.toImmutableList(),
    )
}

private fun BillsData.unpaid(): List<Entry> {
    val byId = rules.associateBy { it.id }
    return transactions.filter { !it.settled }.mapNotNull { transaction ->
        val rule = transaction.metadata.recurringRuleId?.let(byId::get)
        // What a stopped rule did not pay is gone
        if (rule?.isDeleted == true) {
            null
        } else {
            open(transaction, rule, money.dayOf(transaction.time))
        }
    }
}

private fun BillsData.paid(): List<Entry> {
    val byId = rules.associateBy { it.id }
    return transactions.filter { it.settled }.mapNotNull { transaction ->
        val ruleId = transaction.metadata.recurringRuleId ?: return@mapNotNull null
        val rule = byId[ruleId]
        val named = if (rule == null) transaction else transaction.titled(rule.title)
        Entry(
            bill = bill(named, rule, dueOf(transaction)),
            isDone = true,
            owed = 0.0,
        )
    }
}

/** The dates from [from] to [to] after the last transaction of each running rule. Only shown, never saved. */
private fun BillsData.planned(from: LocalDate, to: LocalDate): List<Entry> =
    rules.filter { !it.isDeleted && !it.oneTime }.flatMap { rule ->
        val after = lastDate(rule)?.plusDays(1) ?: from
        dates(rule, maxOf(from, after))
            .takeWhile { money.dayOf(it) <= to }
            .mapNotNull { time -> expected(rule, time)?.let { open(it, rule, money.dayOf(time)) } }
            .toList()
    }

private fun BillsData.open(transaction: Transaction, rule: PlannedPaymentRule?, due: LocalDate): Entry = Entry(
    bill = bill(transaction, rule, due),
    isDone = false,
    owed = if (transaction is Expense) inBase(transaction.value) else 0.0,
)

/** The first date of [rule] that is not paid. Null when its account is gone or it has no date. */
private fun BillsData.next(rule: PlannedPaymentRule): ScheduleUi? {
    val own = transactions.filter { it.metadata.recurringRuleId == rule.id }
    val waiting = own.filter { !it.settled }.minByOrNull { it.time }
    val transaction = waiting ?: run {
        val time = if (rule.oneTime) {
            rule.startDate
        } else {
            val from = lastDate(rule)?.plusDays(1) ?: rule.startDate?.let(money.dayOf)
            from?.let { dates(rule, it).firstOrNull() }
        }
        time?.let { expected(rule, it) }
    } ?: return null
    val due = money.dayOf(transaction.time)
    return ScheduleUi(
        bill = bill(transaction.titled(rule.title), rule, due),
        isLate = due < money.today,
        hasPaid = own.any { it.settled },
    )
}

private fun BillsData.stopped(rule: PlannedPaymentRule): ScheduleUi? {
    val transaction = rule.startDate?.let { expected(rule, it) } ?: return null
    return ScheduleUi(
        bill = bill(transaction, rule, money.dayOf(transaction.time)),
        isLate = false,
        hasPaid = transactions.any { it.settled && it.metadata.recurringRuleId == rule.id },
    )
}

private fun BillsData.dueOf(transaction: Transaction): LocalDate =
    money.dayOf(transaction.metadata.paidForDateTime?.takeIf { transaction.settled } ?: transaction.time)

private fun BillsData.lastDate(rule: PlannedPaymentRule): LocalDate? =
    transactions.filter { it.metadata.recurringRuleId == rule.id }.maxOfOrNull { dueOf(it) }

/** The dates of [rule] from [from] on that are not skipped, without end. */
private fun BillsData.dates(rule: PlannedPaymentRule, from: LocalDate): Sequence<Instant> {
    val occurrence = occurrences(rule) ?: return emptySequence()
    val skippedDays = skipped[rule.id].orEmpty().map(money.dayOf).toSet()
    return generateSequence(0) { it + 1 }
        .map(occurrence)
        .dropWhile { money.dayOf(it) < from }
        .filter { money.dayOf(it) !in skippedDays }
}

/** The payment of [rule] at [time] that is not saved. */
private fun BillsData.expected(rule: PlannedPaymentRule, time: Instant): Transaction? {
    val account = accounts[AccountId(rule.accountId)]
    val amount = PositiveDouble.from(rule.amount).getOrNull()
    if (account == null || amount == null) return null
    val id = TransactionId(UUID.nameUUIDFromBytes("${rule.id} ${money.dayOf(time)}".toByteArray()))
    val title = rule.title?.let { NotBlankTrimmedString.from(it).getOrNull() }
    val category = rule.categoryId?.let(::CategoryId)
    val metadata = TransactionMetadata(recurringRuleId = rule.id, paidForDateTime = null, loanRecordId = null)
    val value = PositiveValue(amount, account.asset)
    return if (rule.type == TransactionType.INCOME) {
        Income(
            id = id,
            title = title,
            description = null,
            category = category,
            time = time,
            settled = false,
            metadata = metadata,
            tags = emptyList(),
            value = value,
            account = account.id,
        )
    } else {
        Expense(
            id = id,
            title = title,
            description = null,
            category = category,
            time = time,
            settled = false,
            metadata = metadata,
            tags = emptyList(),
            value = value,
            account = account.id,
        )
    }
}

private fun BillsData.bill(transaction: Transaction, rule: PlannedPaymentRule?, due: LocalDate): BillUi {
    val value = transaction.amountValue()
    val converted = money.toBase(value)?.toDouble()?.let { rounded(it) }.takeIf { value.asset != money.base }
    val every = rule?.let { kitInterval(it.intervalN, it.intervalType, it.oneTime) }
    // Without its rule it opens as a transaction
    return transaction.toBill(every, accounts, categories, zone, converted).copy(due = due, ruleId = rule?.id)
}

/** As many decimals as the currency of the app has: none for rupiah. */
private fun BillsData.rounded(amount: Double): Double =
    amount.toBigDecimal().setScale(money.decimals, RoundingMode.HALF_UP).toDouble()

/** Without a rate it counts as 0. */
private fun BillsData.inBase(value: PositiveValue): Double = money.toBase(value)?.toDouble() ?: 0.0

/** "Setahun" of a subscription, in the currency of the app. */
private fun BillsData.yearly(rule: PlannedPaymentRule): Double {
    val transaction = rule.startDate?.let { expected(rule, it) }
    val every = rule.intervalN?.takeIf { it > 0 }
    if (transaction == null || every == null) return 0.0
    val perYear = when (rule.intervalType) {
        IntervalType.DAY -> DaysInYear
        IntervalType.WEEK -> WeeksInYear
        IntervalType.MONTH -> MonthsInYear
        IntervalType.YEAR -> 1.0
        null -> 0.0
    }
    return inBase(transaction.amountValue()) * perYear / every
}

private fun Transaction.amountValue(): PositiveValue = when (this) {
    is Income -> value
    is Expense -> value
    is Transfer -> fromValue
}

/** With the name of the rule, without one it says its category. */
private fun Transaction.titled(name: String?): Transaction {
    val title = name?.let { NotBlankTrimmedString.from(it).getOrNull() }
    return when (this) {
        is Income -> copy(title = title)
        is Expense -> copy(title = title)
        is Transfer -> copy(title = title)
    }
}
