package com.ivy.wallet.domain.deprecated.logic

import com.ivy.base.legacy.Transaction
import com.ivy.base.time.TimeProvider
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.db.dao.read.TransactionDao
import com.ivy.data.model.TransactionId
import com.ivy.data.repository.TransactionRepository
import com.ivy.data.repository.mapper.TransactionMapper
import com.ivy.legacy.datamodel.PlannedPaymentRule
import com.ivy.legacy.datamodel.temp.toDomain
import com.ivy.legacy.incrementDate
import com.ivy.wallet.android.notification.NotificationService
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlannedPaymentsGenerator @Inject constructor(
    private val transactionMapper: TransactionMapper,
    private val transactionRepository: TransactionRepository,
    private val timeProvider: TimeProvider,
    private val notificationService: NotificationService,
    private val transactionDao: TransactionDao,
    private val dataObserver: DataObserver,
) {
    companion object {
        private const val GENERATED_INSTANCES_LIMIT = 72
        private const val GENERATED_PERIOD_SECONDS = 94_608_000L // 3 years
    }

    private val mutex = Mutex()

    /**
     * With [fresh] the start date of [rule] begins a new schedule: payments for a day before it don't
     * count, and the skips from it on are forgotten.
     */
    suspend fun generate(rule: PlannedPaymentRule, fresh: Boolean = false) {
        mutex.withLock {
            // delete all not happened transactions
            erasePayments(rule.id)
            if (fresh) {
                eraseSkips(rule)
            }

            if (rule.oneTime) {
                generateOneTime(rule, fresh)
            } else {
                generateRecurring(rule, fresh)
            }
        }
        // Outside of the lock: a listener can call back
        dataObserver.post(DataWriteEvent.TransactionsChange)
    }

    /** Deletes the payments of a rule that did not happen. */
    suspend fun deleteUnpaid(ruleId: UUID): Unit = mutex.withLock { erasePayments(ruleId) }

    private suspend fun erasePayments(ruleId: UUID) {
        transactionRepository.findAllByRecurringRuleId(recurringRuleId = ruleId)
            .filter { !it.settled }
            .forEach {
                // Its notification would stay and open nothing
                notificationService.dismissNotification(it.id.value.hashCode())
                // A payment that a restored backup made unpaid again can have a fee
                transactionRepository.deleteById(it.id)
            }
        transactionRepository.deletedByRecurringRuleIdAndNoDateTime(recurringRuleId = ruleId)
    }

    private suspend fun eraseSkips(rule: PlannedPaymentRule) {
        val start = rule.startDate?.localDate() ?: return
        transactionDao.findByIsSyncedAndIsDeleted(synced = false, deleted = true)
            .filter { it.recurringRuleId == rule.id }
            .filter { skip -> skip.paidForDateTime?.let { it.localDate() >= start } == true }
            .forEach { transactionRepository.deleteById(TransactionId(it.id)) }
    }

    private fun isBeforeStart(rule: PlannedPaymentRule, paidFor: Instant?): Boolean =
        paidFor != null && paidFor.localDate() < rule.startDate!!.localDate()

    private suspend fun generateOneTime(rule: PlannedPaymentRule, fresh: Boolean) {
        val trns = transactionRepository.findAllByRecurringRuleId(recurringRuleId = rule.id)
            .filterNot { fresh && isBeforeStart(rule, it.metadata.paidForDateTime) }

        if (trns.isEmpty()) {
            generateTransaction(rule, rule.startDate!!)
        }
    }

    private suspend fun generateRecurring(rule: PlannedPaymentRule, fresh: Boolean) {
        val startDate = rule.startDate!!
        val endDate = maxOf(startDate, timeProvider.utcNow()).plusSeconds(GENERATED_PERIOD_SECONDS)
        val occurrence = occurrences(rule) ?: return
        val skippedDays = skippedDays(rule)

        // Payments made before the start date was moved forward aren't part of the new schedule
        val paidFor = transactionRepository.findAllByRecurringRuleId(recurringRuleId = rule.id)
            .map { it.metadata.paidForDateTime }
            .filter { it == null || rule.next(it).isAfter(startDate) }
            .filterNot { fresh && isBeforeStart(rule, it) }

        // Paid out of order or not, each payment takes the closest due date that is still free
        val paid = mutableSetOf<Int>()
        paidFor.sortedWith(nullsFirst()).forEach { date ->
            var n = if (date == null) 0 else occurrence.closestTo(date)
            while (n in paid) n++
            paid += n
        }

        generateSequence(0) { it + 1 }
            .filter { it !in paid }
            .map(occurrence)
            .filter { it.localDate() !in skippedDays }
            .take(GENERATED_INSTANCES_LIMIT)
            .takeWhile { it.isBefore(endDate) }
            .toList()
            .forEach { generateTransaction(rule = rule, dueDate = it) }
    }

    /**
     * Only a limited number of payments is generated up front (72 days for a daily one).
     * Adds the next ones after the last known payment, so a recurring rule never runs dry.
     */
    suspend fun topUp(rule: PlannedPaymentRule): Unit = mutex.withLock {
        if (rule.oneTime || rule.startDate == null) return@withLock
        val occurrence = occurrences(rule) ?: return@withLock

        val transactions = transactionRepository.findAllByRecurringRuleId(recurringRuleId = rule.id)
        val pending = transactions.filter { !it.settled }
        val now = timeProvider.utcNow()
        val last = transactions.maxOfOrNull {
            if (it.settled) it.metadata.paidForDateTime ?: it.time else it.time
        } ?: now
        val endDate = now.plusSeconds(GENERATED_PERIOD_SECONDS)
        val skippedDays = skippedDays(rule)

        generateSequence(0) { it + 1 }
            .map(occurrence)
            .dropWhile { !it.isAfter(last) }
            .filter { it.localDate() !in skippedDays }
            .takeWhile { it.isBefore(endDate) }
            .take((GENERATED_INSTANCES_LIMIT - pending.size).coerceAtLeast(0))
            .toList()
            .forEach { generateTransaction(rule = rule, dueDate = it) }
    }

    // Whole days, because editing the start date can change only its time
    private suspend fun skippedDays(rule: PlannedPaymentRule): Set<LocalDate> =
        transactionRepository.findSkippedDueDates(recurringRuleId = rule.id)
            .mapTo(mutableSetOf()) { it.localDate() }

    private fun Instant.localDate(): LocalDate = atZone(timeProvider.getZoneId()).toLocalDate()

    /**
     * The due date number n of a recurring [rule], 0 is the start date. Null without a start date or
     * an interval. Skips and payments are not looked at.
     */
    // Counted from the start date, so a payment on the 31st returns to the 31st after a shorter month
    fun occurrences(rule: PlannedPaymentRule): ((Int) -> Instant)? {
        val start = rule.startDate
        val interval = rule.intervalN?.toLong()?.takeIf { it > 0 }
        val type = rule.intervalType
        if (start == null || interval == null || type == null) return null
        val zone = timeProvider.getZoneId()
        return { n -> type.incrementDate(date = start, intervalN = n * interval, zone = zone) }
    }

    private fun PlannedPaymentRule.next(date: Instant): Instant = intervalType!!.incrementDate(
        date = date,
        intervalN = intervalN!!.toLong(),
        zone = timeProvider.getZoneId()
    )

    private fun ((Int) -> Instant).closestTo(date: Instant): Int {
        var n = 0
        while (!this(n + 1).isAfter(date)) n++
        val toPrevious = Duration.between(this(n), date)
        val toNext = Duration.between(date, this(n + 1))
        return if (toNext < toPrevious) n + 1 else n
    }

    private suspend fun generateTransaction(rule: PlannedPaymentRule, dueDate: Instant) {
        Transaction(
            type = rule.type,
            accountId = rule.accountId,
            recurringRuleId = rule.id,
            categoryId = rule.categoryId,
            amount = rule.amount.toBigDecimal(),
            title = rule.title,
            description = rule.description,
            dueDate = dueDate,
            dateTime = null,
            toAccountId = null,
            isSynced = false
        ).toDomain(transactionMapper)?.let {
            transactionRepository.save(it)
        }
    }
}
