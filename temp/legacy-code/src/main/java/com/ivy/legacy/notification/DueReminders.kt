package com.ivy.legacy.notification

import com.ivy.base.model.TransactionType
import com.ivy.data.db.entity.TransactionEntity
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.UUID

internal data class DueReminder(val transaction: TransactionEntity, val isToday: Boolean)

/**
 * What to remind of: the unpaid bills due today and tomorrow. A daily payment is reminded only on
 * its day. [dailyRuleIds] covers the case where today's one is already paid or skipped.
 */
internal fun dueReminders(
    transactions: List<TransactionEntity>,
    today: LocalDate,
    zone: ZoneId,
    dailyRuleIds: Set<UUID> = emptySet(),
): List<DueReminder> {
    val tomorrow = today.plusDays(1)
    val due = transactions.mapNotNull { transaction ->
        val date = transaction.dueDate?.atZone(zone)?.toLocalDate()
        val isBill = transaction.type != TransactionType.INCOME &&
            transaction.dateTime == null && !transaction.isDeleted
        if (isBill && (date == today || date == tomorrow)) {
            DueReminder(transaction, isToday = date == today)
        } else {
            null
        }
    }
    val ruleIdsOfToday = due.filter { it.isToday }
        .mapNotNull { it.transaction.recurringRuleId }
        .toSet()
    val onlyOnTheDay = ruleIdsOfToday + dailyRuleIds
    return due.filterNot { !it.isToday && it.transaction.recurringRuleId in onlyOnTheDay }
}

/**
 * The next time the clock shows [hour]:[minute] in the zone of [now], also across a clock change.
 * At that time itself it is the one of tomorrow.
 */
internal fun nextTimeAt(hour: Int, now: ZonedDateTime, minute: Int = 0): ZonedDateTime {
    val today = now.toLocalDate().atTime(hour, minute).atZone(now.zone)
    return if (today.isAfter(now)) {
        today
    } else {
        now.toLocalDate().plusDays(1).atTime(hour, minute).atZone(now.zone)
    }
}
