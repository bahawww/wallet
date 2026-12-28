package com.ivy.planned.edit

import com.ivy.data.model.AccountId
import com.ivy.data.model.CategoryId
import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.Transaction
import com.ivy.data.model.Transfer
import com.ivy.legacy.datamodel.PlannedPaymentRule
import com.ivy.legacy.ui.kit.kitInterval
import com.ivy.legacy.ui.kit.toUi
import com.ivy.planned.list.BillsData
import com.ivy.planned.list.ScheduleUi
import com.ivy.planned.list.schedules
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.UUID

/** What the state of the screen is made of. [refs] null = it loads. */
internal data class PlannedContent(
    val refs: PlannedRefs?,
    val rule: PlannedPaymentRule,
    val tags: Set<UUID>,
    /** The form of a new subscription. */
    val isNew: Boolean,
    val madeTags: Set<UUID>,
    val draft: PayDraft?,
    val isChanged: Boolean,
    val today: LocalDate,
    val zone: ZoneId,
)

internal fun PlannedContent.toState(): EditPlannedScreenState {
    val bills = refs?.bills
    val account = bills?.accounts?.get(AccountId(rule.accountId))
    val base = bills?.money?.base?.code.orEmpty()
    val currency = account?.asset?.code ?: base
    val category = rule.categoryId?.let { bills?.categories?.get(CategoryId(it)) }
    val every = kitInterval(rule.intervalN, rule.intervalType, rule.oneTime)
    val next = bills?.takeIf { !isNew && !rule.isDeleted }?.next(rule)
    val start = rule.startDate?.atZone(zone)?.toLocalDate()
    val date = if (isNew) start else (next?.bill?.due ?: start).takeIf { !rule.isDeleted }
    val paid = bills?.paid(rule.id).orEmpty()
    val isPaidThisMonth = !isNew && paid.any { YearMonth.from(it.dueDay(zone)) == YearMonth.from(today) }
    val converted = account?.takeIf { it.asset.code != base }
        ?.let { bills.money.inBase(rule.amount, it.asset) }
    val inBase = if (currency == base) rule.amount else converted
    return EditPlannedScreenState(
        isLoading = refs == null,
        type = rule.type,
        title = rule.title.orEmpty(),
        amount = rule.amount,
        currency = currency,
        baseCurrency = base,
        note = rule.description?.takeIf { it.isNotBlank() },
        every = every,
        date = date,
        badge = (date ?: start)?.dayOfMonth.takeIf { !isNew && refs != null },
        today = today,
        isLate = next?.isLate == true,
        isStopped = rule.isDeleted,
        minDate = minDate(today, every, isPaidThisMonth),
        maxDate = maxDate(today),
        converted = converted,
        yearly = every?.let { interval -> inBase?.let { yearly(it, interval) } },
        account = account?.toUi(),
        category = category?.toUi(rule.type),
        accounts = refs?.accounts.orEmpty().map { it.toUi() }.toImmutableList(),
        categories = refs?.categories(rule.type).orEmpty().map { it.toUi(rule.type) }.toImmutableList(),
        tags = refs?.tags.orEmpty().map { it.toUi(refs?.uses?.get(it.id.value) ?: 0) }.toImmutableList(),
        selectedTags = tags.toImmutableSet(),
        madeTags = madeTags.toImmutableSet(),
        paid = paid.map { it.toPaid(zone) }.toImmutableList(),
        bill = next?.bill,
        draft = draft,
        isChanged = isChanged,
    )
}

/** The first date of [rule] that is not paid, as in Semua jadwal. */
internal fun BillsData.next(rule: PlannedPaymentRule): ScheduleUi? {
    val alone = BillsData(
        rules = listOf(rule),
        transactions = transactions,
        skipped = skipped,
        accounts = accounts,
        categories = categories,
        money = money,
        zone = zone,
        occurrences = occurrences,
    ).schedules()
    return (alone.expenses + alone.incomes).firstOrNull()
}

/** What was paid of the rule, the newest first. */
internal fun BillsData.paid(ruleId: UUID): List<Transaction> = transactions
    .filter { it.settled && it.metadata.recurringRuleId == ruleId }
    .sortedByDescending { it.time }

/** The day that a payment was due, which is not always the day it was paid. */
private fun Transaction.dueDay(zone: ZoneId): LocalDate =
    (metadata.paidForDateTime ?: time).atZone(zone).toLocalDate()

private fun Transaction.toPaid(zone: ZoneId): PaidUi {
    val value: PositiveValue = when (this) {
        is Income -> value
        is Expense -> value
        is Transfer -> fromValue
    }
    return PaidUi(id.value, time.atZone(zone).toLocalDate(), value.amount.value, value.asset.code)
}
