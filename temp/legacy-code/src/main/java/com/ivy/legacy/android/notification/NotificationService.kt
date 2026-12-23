package com.ivy.wallet.android.notification

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.ivy.base.legacy.SharedPrefs
import com.ivy.ui.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class NotificationService @Inject constructor(
    @ApplicationContext
    private val context: Context,
    private val sharedPrefs: SharedPrefs,
) {

    fun defaultIvyNotification(
        channel: IvyNotificationChannel,
        autoCancel: Boolean = true,
        priority: Int = NotificationCompat.PRIORITY_HIGH
    ): IvyNotification {
        val ivyNotification = IvyNotification(context, channel)
        val color = ContextCompat.getColor(context, R.color.green)
        ivyNotification.setSmallIcon(R.drawable.ic_notification)
            .setColor(color)
            .setPriority(priority)
            .setColorized(true)
            .setLights(color, 1000, 200)
            .setAutoCancel(autoCancel)
        return ivyNotification
    }

    fun showNotification(
        notification: NotificationCompat.Builder,
        notificationId: Int
    ) {
        try {
            val notificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    ?: return
            // Register the channel with the system
            val channel = (notification as IvyNotification).ivyChannel.create(context)

            notificationManager.createNotificationChannel(channel)
            notificationManager.notify(notificationId, notification.build())
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * A notification about money. The lock screen gets the title alone, and with the app lock or
     * a hidden balance the amount is left out everywhere.
     */
    fun notifyMoney(
        channel: IvyNotificationChannel,
        notificationId: Int,
        title: String,
        amountText: String,
        contentIntent: Intent,
        timeoutMillis: Long = 0, // 0 = stays until it is dismissed
    ) {
        val hideAmount = sharedPrefs.getBoolean(SharedPrefs.APP_LOCK_ENABLED, false) ||
            sharedPrefs.getBoolean(SharedPrefs.HIDE_CURRENT_BALANCE, false)
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            contentIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val publicVersion = defaultIvyNotification(channel)
            .setContentTitle(title)
            .build()

        val notification = defaultIvyNotification(channel)
            .setContentTitle(title)
            .setContentText(amountText.takeUnless { hideAmount })
            .setContentIntent(pendingIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .setTimeoutAfter(timeoutMillis)

        showNotification(notification, notificationId)
    }

    fun dismissNotification(notificationId: Int) {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancel(notificationId)
    }

    fun dismissAll() {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancelAll()
    }
}
