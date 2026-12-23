package com.ivy.legacy.notification

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.time.TimeProvider
import com.ivy.data.db.dao.read.AccountDao
import com.ivy.data.db.dao.read.CategoryDao
import com.ivy.data.db.dao.read.PlannedPaymentRuleDao
import com.ivy.data.db.dao.read.TransactionDao
import com.ivy.data.model.IntervalType
import com.ivy.data.repository.CurrencyRepository
import com.ivy.domain.AppStarter
import com.ivy.domain.features.Features
import com.ivy.legacy.utils.format
import com.ivy.legacy.utils.hideZeroDecimalsOfIdr
import com.ivy.ui.R
import com.ivy.wallet.android.notification.IvyNotificationChannel
import com.ivy.wallet.android.notification.NotificationService
import com.ivy.wallet.domain.deprecated.logic.notification.TransactionReminderLogic
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.time.Duration

@Suppress("LongParameterList")
class PlannedPaymentReminderWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val transactionDao: TransactionDao,
    private val plannedPaymentRuleDao: PlannedPaymentRuleDao,
    private val accountDao: AccountDao,
    private val categoryDao: CategoryDao,
    private val currencyRepository: CurrencyRepository,
    private val notificationService: NotificationService,
    private val sharedPrefs: SharedPrefs,
    private val appStarter: AppStarter,
    private val timeProvider: TimeProvider,
    private val features: Features,
    private val transactionReminderLogic: TransactionReminderLogic,
) : CoroutineWorker(appContext, params) {

    @AssistedFactory
    interface Factory {
        fun create(appContext: Context, params: WorkerParameters): PlannedPaymentReminderWorker
    }

    @Suppress("TooGenericExceptionCaught")
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            if (sharedPrefs.getBoolean(SharedPrefs.SHOW_NOTIFICATIONS, true)) {
                remind()
            }
        } catch (e: CancellationException) {
            // A stopped run is run again by WorkManager, so it must not move to tomorrow
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Cannot remind of the bills")
        }
        transactionReminderLogic.moveBillReminderToNextMorning()
        Result.success()
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun remind() {
        // The app loads this on start, but WorkManager can run before it has arrived
        hideZeroDecimalsOfIdr = features.hideZeroDecimalsOfIdr.isEnabled(applicationContext)

        val today = timeProvider.localDateNow()
        val zone = timeProvider.getZoneId()
        val transactions = transactionDao.findAllDueToBetween(
            startDate = today.atStartOfDay(zone).toInstant(),
            endDate = today.plusDays(2).atStartOfDay(zone).toInstant().minusMillis(1),
        )
        val dailyRuleIds = plannedPaymentRuleDao.findAll()
            .filter { it.intervalType == IntervalType.DAY && it.intervalN == 1 }
            .map { it.id }
            .toSet()

        dueReminders(transactions, today, zone, dailyRuleIds).forEach { reminder ->
            try {
                notify(reminder)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // One bad row must not hide the other bills
                Timber.e(e, "Cannot remind of transaction ${reminder.transaction.id}")
            }
        }
    }

    private suspend fun notify(reminder: DueReminder) {
        val transaction = reminder.transaction
        val currency = accountDao.findById(transaction.accountId)?.currency
            ?.takeIf { it.isNotBlank() }
            ?: currencyRepository.getBaseCurrency().code
        val name = transaction.title?.takeIf { it.isNotBlank() }
            ?: transaction.categoryId?.let { categoryDao.findById(it) }?.name
            ?: applicationContext.getString(R.string.expense)

        notificationService.notifyMoney(
            channel = IvyNotificationChannel.BILL_REMINDER,
            // The same id on both days: the reminder of the day replaces the one of the day before
            notificationId = transaction.id.hashCode(),
            title = applicationContext.getString(
                if (reminder.isToday) R.string.bill_due_today else R.string.bill_due_tomorrow,
                name,
            ),
            amountText = "${transaction.amount.format(currency)} $currency",
            contentIntent = appStarter.transactionStartIntent(transaction.id),
            timeoutMillis = millisUntilEndOfDueDay(reminder),
        )
    }

    private fun millisUntilEndOfDueDay(reminder: DueReminder): Long {
        val daysAhead = if (reminder.isToday) 1L else 2L
        val end = timeProvider.localDateNow().plusDays(daysAhead)
            .atStartOfDay(timeProvider.getZoneId())
            .toInstant()
        return Duration.between(timeProvider.utcNow(), end).toMillis()
    }
}
