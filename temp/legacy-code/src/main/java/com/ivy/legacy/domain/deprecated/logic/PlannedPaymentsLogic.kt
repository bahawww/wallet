package com.ivy.wallet.domain.deprecated.logic

import com.ivy.base.legacy.Transaction
import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeProvider
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.db.dao.read.AccountDao
import com.ivy.data.db.dao.read.PlannedPaymentRuleDao
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.dao.read.TransactionDao
import com.ivy.data.db.dao.write.WritePlannedPaymentRuleDao
import com.ivy.data.model.IntervalType
import com.ivy.data.model.TransactionId
import com.ivy.data.model.primitive.AssociationId
import com.ivy.data.repository.TagRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.data.repository.mapper.TransactionMapper
import com.ivy.data.temp.migration.settleNow
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.datamodel.PlannedPaymentRule
import com.ivy.legacy.datamodel.temp.toDomain
import com.ivy.legacy.datamodel.temp.toLegacyDomain
import com.ivy.legacy.utils.ioThread
import com.ivy.wallet.android.notification.NotificationService
import com.ivy.wallet.domain.deprecated.logic.currency.ExchangeRatesLogic
import com.ivy.wallet.domain.deprecated.logic.currency.sumByDoublePlannedInBaseCurrency
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject

@Deprecated("Migrate to FP Style")
class PlannedPaymentsLogic @Inject constructor(
    private val plannedPaymentRuleDao: PlannedPaymentRuleDao,
    private val transactionDao: TransactionDao,
    private val settingsDao: SettingsDao,
    private val exchangeRatesLogic: ExchangeRatesLogic,
    private val accountDao: AccountDao,
    private val transactionMapper: TransactionMapper,
    private val plannedPaymentRuleWriter: WritePlannedPaymentRuleDao,
    private val transactionRepository: TransactionRepository,
    private val timeProvider: TimeProvider,
    private val notificationService: NotificationService,
    private val plannedPaymentsGenerator: PlannedPaymentsGenerator,
    private val tagRepository: TagRepository,
    private val dataObserver: DataObserver,
) {
    companion object {
        private const val AVG_DAYS_IN_MONTH = 30.436875
    }

    suspend fun plannedPaymentsAmountFor(range: com.ivy.legacy.data.model.FromToTimeRange): Double {
        val baseCurrency = settingsDao.findFirst().currency
        val accounts = accountDao.findAll()

        return transactionDao.findAllDueToBetween(
            startDate = range.from(),
            endDate = range.to()
        ).sumOf {
            val amount = exchangeRatesLogic.amountBaseCurrency(
                transaction = it.toLegacyDomain(),
                baseCurrency = baseCurrency,
                accounts = accounts.map { it.toLegacyDomain() }
            )

            when (it.type) {
                TransactionType.INCOME -> amount
                TransactionType.EXPENSE -> -amount
                TransactionType.TRANSFER -> 0.0
            }
        }
    }

    suspend fun oneTime(): List<PlannedPaymentRule> {
        return plannedPaymentRuleDao.findAllByOneTime(oneTime = true).map { it.toLegacyDomain() }
    }

    suspend fun oneTimeIncome(): Double {
        return oneTime()
            .filter { it.type == TransactionType.INCOME }
            .sumByDoublePlannedInBaseCurrency(
                exchangeRatesLogic = exchangeRatesLogic,
                settingsDao = settingsDao,
                accountDao = accountDao
            )
    }

    suspend fun oneTimeExpenses(): Double {
        return oneTime()
            .filter { it.type == TransactionType.EXPENSE }
            .sumByDoublePlannedInBaseCurrency(
                exchangeRatesLogic = exchangeRatesLogic,
                settingsDao = settingsDao,
                accountDao = accountDao
            )
    }

    suspend fun recurring(): List<PlannedPaymentRule> =
        plannedPaymentRuleDao.findAllByOneTime(oneTime = false).map { it.toLegacyDomain() }

    suspend fun recurringIncome(): Double {
        return recurring()
            .filter { it.type == TransactionType.INCOME }
            .sumByDoubleRecurringForMonthInBaseCurrency()
    }

    suspend fun recurringExpenses(): Double {
        return recurring()
            .filter { it.type == TransactionType.EXPENSE }
            .sumByDoubleRecurringForMonthInBaseCurrency()
    }

    private suspend fun Iterable<PlannedPaymentRule>.sumByDoubleRecurringForMonthInBaseCurrency(): Double {
        val accounts = accountDao.findAll()
        val baseCurrency = settingsDao.findFirst().currency

        return sumOf {
            amountForMonthInBaseCurrency(
                plannedPayment = it,
                baseCurrency = baseCurrency,
                accounts = accounts.map { it.toLegacyDomain() }
            )
        }
    }

    private suspend fun amountForMonthInBaseCurrency(
        plannedPayment: PlannedPaymentRule,
        baseCurrency: String,
        accounts: List<Account>
    ): Double {
        val amountBaseCurrency = exchangeRatesLogic.amountBaseCurrency(
            plannedPayment = plannedPayment,
            baseCurrency = baseCurrency,
            accounts = accounts,
        )

        if (plannedPayment.oneTime) {
            return amountBaseCurrency
        }

        val intervalN = plannedPayment.intervalN ?: return amountBaseCurrency
        if (intervalN <= 0) {
            return amountBaseCurrency
        }

        return when (plannedPayment.intervalType) {
            IntervalType.DAY -> {
                val monthDiff = 1 / AVG_DAYS_IN_MONTH // 0.03%

                (amountBaseCurrency / monthDiff) / intervalN
            }

            IntervalType.WEEK -> {
                val monthDiff = 7 / AVG_DAYS_IN_MONTH // 0.22%

                (amountBaseCurrency / monthDiff) / intervalN
            }

            IntervalType.MONTH -> {
                amountBaseCurrency / intervalN
            }

            IntervalType.YEAR -> {
                amountBaseCurrency / (12 * intervalN)
            }

            null -> amountBaseCurrency
        }
    }

    /**
     * No more payments until [resume]. The rule stays, marked as deleted, and so does what was paid.
     * A one-time rule has nothing to resume, so it is deleted.
     */
    suspend fun stop(ruleId: UUID) {
        val rule = ioThread { plannedPaymentRuleDao.findById(ruleId) } ?: return
        if (rule.oneTime) {
            delete(ruleId)
            return
        }
        ioThread {
            plannedPaymentRuleWriter.save(rule.copy(isDeleted = true))
            plannedPaymentsGenerator.deleteUnpaid(ruleId)
        }
        dataObserver.post(DataWriteEvent.TransactionsChange)
    }

    /** A stopped rule goes on with its first due date from today on. */
    suspend fun resume(ruleId: UUID) {
        val stored = ioThread { plannedPaymentRuleDao.findAnyById(ruleId) } ?: return
        if (!stored.isDeleted) return

        val stopped = stored.toLegacyDomain()
        val rule = stopped.copy(isDeleted = false, startDate = resumeDate(stopped))
        val today = timeProvider.localDateNow()
        ioThread {
            plannedPaymentRuleWriter.save(rule.toEntity())
            plannedPaymentsGenerator.generate(rule, fresh = true)
            // Only there when the start date had to be before today, see resumeDate
            transactionRepository.findAllByRecurringRuleId(recurringRuleId = ruleId)
                .filter { !it.settled && it.time.localDate() < today }
                .forEach { transactionRepository.skipById(it.id) }
        }
        dataObserver.post(DataWriteEvent.TransactionsChange)
    }

    /** Deletes the rule, what is not paid of it, and its tags. What was paid stays. */
    suspend fun delete(ruleId: UUID) {
        ioThread {
            plannedPaymentsGenerator.deleteUnpaid(ruleId)
            plannedPaymentRuleWriter.deleteById(ruleId)
            val association = AssociationId(ruleId)
            tagRepository.findByAssociatedId(association)
                .forEach { tagRepository.removeTagAssociation(association, it.id) }
        }
        dataObserver.post(DataWriteEvent.TransactionsChange)
    }

    private fun resumeDate(rule: PlannedPaymentRule): Instant? {
        // Without a start date or an interval there is nothing to move
        val occurrence = plannedPaymentsGenerator.occurrences(rule) ?: return rule.startDate
        val start = occurrence(0)
        val today = timeProvider.localDateNow()
        var n = 0
        while (occurrence(n).localDate() < today) n++

        // A schedule that starts on a shortened day, as 28 February for the 31st, would keep it
        val isByMonth = rule.intervalType == IntervalType.MONTH ||
            rule.intervalType == IntervalType.YEAR
        val day = start.localDate().dayOfMonth
        while (n > 0 && isByMonth && occurrence(n).localDate().dayOfMonth != day) n--

        return occurrence(n)
    }

    private fun Instant.localDate(): LocalDate = atZone(timeProvider.getZoneId()).toLocalDate()

    /** Skips a planned payment, or deletes a transaction that isn't one. */
    suspend fun skip(id: TransactionId) {
        transactionRepository.skipById(id)
        dismissReminder(id.value)
    }

    /** Before the transactions of the account are deleted: their notifications would stay. */
    suspend fun dismissRemindersOfAccount(accountId: UUID) {
        (transactionDao.findAllByAccount(accountId) + transactionDao.findAllTransfersToAccount(accountId))
            .filter { it.dueDate != null }
            .forEach { dismissReminder(it.id) }
    }

    // The bill reminder uses this id. A notification that stays invites a second payment
    private fun dismissReminder(transactionId: UUID) {
        notificationService.dismissNotification(transactionId.hashCode())
    }

    @Deprecated("Uses legacy Transaction")
    suspend fun payOrGetLegacy(
        transaction: Transaction,
        syncTransaction: Boolean = true,
        skipTransaction: Boolean = false,
        onUpdateUI: suspend (paidTransaction: Transaction) -> Unit
    ) {
        if (transaction.dueDate == null || transaction.dateTime != null) return

        val paidTransaction = transaction.copy(
            paidFor = transaction.dueDate,
            dueDate = null,
            dateTime = timeProvider.utcNow(),
            isSynced = false,
        )

        val plannedPaymentRule = ioThread {
            paidTransaction.recurringRuleId?.let {
                plannedPaymentRuleDao.findById(it)
            }
        }

        ioThread {
            if (skipTransaction) {
                transactionRepository.skipById(TransactionId(paidTransaction.id))
            } else {
                paidTransaction.toDomain(transactionMapper)?.let {
                    transactionRepository.save(it)
                }
            }
            dismissReminder(paidTransaction.id)

            if (plannedPaymentRule != null && plannedPaymentRule.oneTime) {
                // delete paid oneTime planned payment rules
                plannedPaymentRuleWriter.deleteById(plannedPaymentRule.id)
            }
        }

        onUpdateUI(paidTransaction)
    }

    suspend fun payOrGet(
        transaction: com.ivy.data.model.Transaction,
        syncTransaction: Boolean = true,
        skipTransaction: Boolean = false,
        onUpdateUI: suspend (paidTransaction: com.ivy.data.model.Transaction) -> Unit
    ) {
        if (transaction.settled) return

        val paidTransaction = transaction.settleNow()

        val plannedPaymentRule = ioThread {
            paidTransaction.metadata.recurringRuleId?.let {
                plannedPaymentRuleDao.findById(it)
            }
        }

        ioThread {
            if (skipTransaction) {
                transactionRepository.skipById(paidTransaction.id)
            } else {
                transactionRepository.save(paidTransaction)
            }
            dismissReminder(paidTransaction.id.value)

            if (plannedPaymentRule != null && plannedPaymentRule.oneTime) {
                // delete paid oneTime planned payment rules
                plannedPaymentRuleWriter.deleteById(plannedPaymentRule.id)
            }
        }

        onUpdateUI(paidTransaction)
    }

    suspend fun payOrGet(
        transactions: List<com.ivy.data.model.Transaction>,
        syncTransaction: Boolean = true,
        skipTransaction: Boolean = false,
        onUpdateUI: suspend (paidTransactions: List<com.ivy.data.model.Transaction>) -> Unit
    ) {
        val paidTransactions: List<com.ivy.data.model.Transaction> =
            transactions.filter { !it.settled }.map { it.settleNow() }

        if (paidTransactions.isEmpty()) return

        val plannedPaymentRules = ioThread {
            paidTransactions.map { transaction ->
                transaction.metadata.recurringRuleId?.let {
                    plannedPaymentRuleDao.findById(it)
                }
            }
        }

        ioThread {
            if (skipTransaction) {
                paidTransactions.forEach { paidTransaction ->
                    transactionRepository.skipById(paidTransaction.id)
                }
            } else {
                paidTransactions.forEach { paidTransaction ->
                    transactionRepository.save(paidTransaction)
                }
            }
            paidTransactions.forEach { dismissReminder(it.id.value) }

            plannedPaymentRules.forEach { plannedPaymentRule ->
                if (plannedPaymentRule != null && plannedPaymentRule.oneTime) {
                    // delete paid oneTime planned payment rules
                    plannedPaymentRuleWriter.deleteById(plannedPaymentRule.id)
                }
            }
        }

        onUpdateUI(paidTransactions)
    }

    @Deprecated("Uses legacy Transaction")
    suspend fun payOrGetLegacy(
        transactions: List<Transaction>,
        syncTransaction: Boolean = true,
        skipTransaction: Boolean = false,
        onUpdateUI: suspend (paidTransactions: List<Transaction>) -> Unit
    ) {
        val paidTransactions =
            transactions.filter { (it.dueDate == null || it.dateTime != null).not() }
                .map {
                    it.copy(
                        paidFor = it.dueDate,
                        dueDate = null,
                        dateTime = timeProvider.utcNow(),
                        isSynced = false
                    )
                }

        if (paidTransactions.count() == 0) return

        val plannedPaymentRules = ioThread {
            paidTransactions.map { transaction ->
                transaction.recurringRuleId?.let {
                    plannedPaymentRuleDao.findById(it)
                }
            }
        }

        ioThread {
            if (skipTransaction) {
                paidTransactions.forEach { paidTransaction ->
                    transactionRepository.skipById(TransactionId(paidTransaction.id))
                }
            } else {
                paidTransactions.forEach { paidTransaction ->
                    paidTransaction.toDomain(transactionMapper)?.let {
                        transactionRepository.save(it)
                    }
                }
            }
            paidTransactions.forEach { dismissReminder(it.id) }

            plannedPaymentRules.forEach { plannedPaymentRule ->
                if (plannedPaymentRule != null && plannedPaymentRule.oneTime) {
                    // delete paid oneTime planned payment rules
                    plannedPaymentRuleWriter.deleteById(plannedPaymentRule.id)
                }
            }
        }

        onUpdateUI(paidTransactions)
    }
}