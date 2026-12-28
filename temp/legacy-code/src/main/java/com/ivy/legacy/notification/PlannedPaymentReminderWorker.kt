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
import com.ivy.ui.R
import com.ivy.wallet.android.notification.BillsGroup
import com.ivy.wallet.android.notification.NotificationContent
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
    private val transactionReminderLogic: TransactionReminderLogic,
) : CoroutineWorker(appContext, params) {

    @AssistedFactory
    interface Factory {
        fun create(appContext: Context, params: WorkerParameters): PlannedPaymentReminderWorker
    }

    @Suppress("TooGenericExceptionCaught")
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            if (sharedPrefs.isNotifying(SharedPrefs.NOTIF_BILLS)) {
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

    private suspend fun remind() {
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

        val bills = dueReminders(transactions, today, zone, dailyRuleIds)
            .mapNotNull { contentOrNull(it) }
        val isGroup = bills.size > 1
        // Before the bill is shown: cancelling a summary also removes what it holds
        if (!isGroup) notificationService.dismissBillSummary()
        bills.forEach {
            notificationService.show(if (isGroup) it.copy(group = BillsGroup) else it)
        }
        if (isGroup) {
            notificationService.showBillSummary(bills.mapNotNull { it.dueDay }, isQuiet = false)
        }
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun contentOrNull(reminder: DueReminder): NotificationContent? = try {
        content(reminder)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // One bad row must not hide the other bills
        Timber.e(e, "Cannot remind of transaction ${reminder.transaction.id}")
        null
    }

    private suspend fun content(reminder: DueReminder): NotificationContent {
        val transaction = reminder.transaction
        val today = timeProvider.localDateNow()
        val due = if (reminder.isToday) today else today.plusDays(1)
        val account = accountDao.findById(transaction.accountId)
        val baseCurrency = currencyRepository.getBaseCurrency().code
        val category = transaction.categoryId?.let { categoryDao.findById(it) }
        val name = transaction.title?.takeIf { it.isNotBlank() }
            ?: category?.name
            ?: applicationContext.getString(R.string.expense)

        return NotificationContent(
            channel = IvyNotificationChannel.BILL_REMINDER,
            // The same id on both days: the reminder of the day replaces the one of the day before
            number = transaction.id.hashCode(),
            text = billText(
                strings = AndroidNotificationStrings(applicationContext),
                bill = BillFacts(
                    name = name,
                    due = due,
                    today = today,
                    amount = transaction.amount,
                    currency = account?.currency?.takeIf { it.isNotBlank() } ?: baseCurrency,
                    baseCurrency = baseCurrency,
                    account = account?.name,
                    locale = applicationContext.notificationLocale(),
                ),
                hideMoney = sharedPrefs.hidesMoney(),
            ),
            contentIntent = appStarter.transactionStartIntent(transaction.id),
            picture = billPicture(name, category != null, category?.icon),
            timeoutMillis = millisUntilEndOf(due, timeProvider),
            group = null,
            dueDay = due,
            isGroupSummary = false,
            isQuiet = false,
        )
    }
}
