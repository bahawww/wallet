package com.ivy.wallet.android.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.annotation.StringRes
import com.ivy.ui.R

/** The ids and the importance are those of 2.0: what the user set for a channel stays. */
enum class IvyNotificationChannel(
    val channelId: String,
    @StringRes val channelName: Int,
    val importance: Int,
) {
    TRANSACTION_REMINDER(
        channelId = "transaction_reminder",
        channelName = R.string.k3_notif_daily,
        importance = NotificationManager.IMPORTANCE_HIGH,
    ),
    BILL_REMINDER(
        channelId = "bill_reminder",
        channelName = R.string.k3_common_bills,
        importance = NotificationManager.IMPORTANCE_HIGH,
    ),
    BUDGET_ALERT(
        channelId = "budget_alert",
        channelName = R.string.k3_common_budget,
        importance = NotificationManager.IMPORTANCE_HIGH,
    ),
    AUTO_BACKUP(
        channelId = "auto_backup",
        channelName = R.string.k3_common_auto_backup,
        importance = NotificationManager.IMPORTANCE_DEFAULT,
    );

    fun create(context: Context): NotificationChannel {
        val channel = NotificationChannel(channelId, context.getString(channelName), importance)
        channel.enableVibration(true)
        channel.setBypassDnd(false)
        return channel
    }
}
