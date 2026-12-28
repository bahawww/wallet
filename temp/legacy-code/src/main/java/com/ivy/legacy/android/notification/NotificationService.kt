package com.ivy.wallet.android.notification

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import com.ivy.base.time.TimeProvider
import com.ivy.domain.AppStarter
import com.ivy.legacy.notification.AndroidNotificationStrings
import com.ivy.legacy.notification.NotificationText
import com.ivy.legacy.notification.billSummaryText
import com.ivy.legacy.notification.millisUntilEndOf
import com.ivy.legacy.notification.notificationPicture
import com.ivy.legacy.notification.notificationLocale
import com.ivy.ui.R
import com.ivy.ui.kit.KitLogo
import dagger.hilt.android.qualifiers.ApplicationContext
import timber.log.Timber
import java.time.LocalDate
import javax.inject.Inject

/** All bills that are active at the same time, with a summary above them. */
internal const val BillsGroup = "bills"
internal const val BudgetsGroup = "budgets"

private const val BillSummaryId = 3
private const val ExtraDueDay = "com.ivy.wallet.notification.DUE_DAY"
private const val Accent = 0xFF111112.toInt()

/**
 * One notification. [timeoutMillis] 0 = stays until it is dismissed. [group] and [dueDay] may be
 * null. [isQuiet]: a rewrite of what is already shown, without a sound.
 */
data class NotificationContent(
    val channel: IvyNotificationChannel,
    val number: Int,
    val text: NotificationText,
    val contentIntent: Intent,
    val picture: KitLogo?,
    val timeoutMillis: Long,
    val group: String?,
    val dueDay: LocalDate?,
    val isGroupSummary: Boolean,
    val isQuiet: Boolean,
)

class NotificationService @Inject constructor(
    @ApplicationContext
    private val context: Context,
    private val appStarter: AppStarter,
    private val timeProvider: TimeProvider,
) {

    @Suppress("TooGenericExceptionCaught")
    fun show(content: NotificationContent) {
        try {
            val manager = manager() ?: return
            manager.createNotificationChannel(content.channel.create(context))
            manager.notify(content.number, build(content))
        } catch (e: Exception) {
            Timber.e(e, "Cannot show the notification ${content.number}")
        }
    }

    /** The summary of the bills due on [dueDays], one entry per bill. Only it makes a sound. */
    fun showBillSummary(dueDays: List<LocalDate>, isQuiet: Boolean) {
        val nearest = dueDays.minOrNull() ?: return
        val text = billSummaryText(
            strings = AndroidNotificationStrings(context),
            nearest = nearest,
            count = dueDays.size,
            today = timeProvider.localDateNow(),
            locale = context.notificationLocale(),
        )
        show(
            NotificationContent(
                channel = IvyNotificationChannel.BILL_REMINDER,
                number = BillSummaryId,
                text = text,
                contentIntent = appStarter.plannedStartIntent(),
                picture = null,
                timeoutMillis = millisUntilEndOf(dueDays.max(), timeProvider),
                group = BillsGroup,
                dueDay = null,
                isGroupSummary = true,
                isQuiet = isQuiet,
            )
        )
    }

    fun dismissBillSummary() {
        manager()?.cancel(BillSummaryId)
    }

    /** Also rewrites the summary when a bill of a group leaves it. */
    fun dismissNotification(notificationId: Int) {
        val manager = manager() ?: return
        val grouped = manager.activeNotifications.orEmpty()
            .filter { it.notification.group == BillsGroup }
        manager.cancel(notificationId)

        val bills = grouped.filter { it.id != BillSummaryId }
        val wasBill = bills.any { it.id == notificationId }
        if (wasBill && grouped.any { it.id == BillSummaryId }) {
            rewriteSummary(bills.filter { it.id != notificationId })
        }
    }

    fun dismissAll() {
        manager()?.cancelAll()
    }

    private fun rewriteSummary(bills: List<StatusBarNotification>) {
        // Cancelling the summary also removes what it holds, so only when nothing is left
        if (bills.isEmpty()) {
            dismissBillSummary()
        } else {
            val dueDays = bills.map {
                LocalDate.ofEpochDay(it.notification.extras.getLong(ExtraDueDay))
            }
            showBillSummary(dueDays, isQuiet = true)
        }
    }

    private fun manager(): NotificationManager? =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

    private fun builder(channel: IvyNotificationChannel): NotificationCompat.Builder =
        NotificationCompat.Builder(context, channel.channelId)
            .setSmallIcon(R.drawable.kit_notification)
            .setColor(Accent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)

    private fun build(content: NotificationContent): android.app.Notification {
        val text = content.text
        val builder = builder(content.channel)
            .setContentTitle(text.title)
            .setContentText(text.body)
            .setContentIntent(
                PendingIntent.getActivity(
                    context,
                    content.number,
                    content.contentIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            .setOnlyAlertOnce(content.isQuiet)
            .setTimeoutAfter(content.timeoutMillis)
        text.body?.let { builder.setStyle(NotificationCompat.BigTextStyle().bigText(it)) }
        content.picture?.let { builder.setLargeIcon(notificationPicture(context, it)) }
        if (text.publicTitle == null) {
            builder.setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        } else {
            builder.setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(builder(content.channel).setContentTitle(text.publicTitle).build())
        }
        content.group?.let { builder.setGroup(it).setGroupSummary(content.isGroupSummary) }
        if (content.group == BillsGroup) {
            builder.setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_SUMMARY)
        }
        content.dueDay?.let {
            builder.addExtras(Bundle().apply { putLong(ExtraDueDay, it.toEpochDay()) })
        }
        return builder.build()
    }
}
