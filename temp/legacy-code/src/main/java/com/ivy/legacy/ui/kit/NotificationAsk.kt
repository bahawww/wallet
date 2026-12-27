package com.ivy.legacy.ui.kit

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.ivy.base.legacy.SharedPrefs
import com.ivy.ui.R
import com.ivy.ui.kit.component.KitTile
import com.ivy.ui.kit.frame.ConfirmPopup
import com.ivy.ui.kit.model.TileUi
import com.ivy.wallet.android.notification.IvyNotificationChannel

/** Set when the dialog of Android is opened (08). */
private const val AskedKey = "notif_asked"

private val PopupTileSize = 60.dp

private val NotificationKind.channel: IvyNotificationChannel
    get() = when (this) {
        NotificationKind.Daily -> IvyNotificationChannel.TRANSACTION_REMINDER
        NotificationKind.Bills -> IvyNotificationChannel.BILL_REMINDER
        NotificationKind.Budget -> IvyNotificationChannel.BUDGET_ALERT
        NotificationKind.Backup -> IvyNotificationChannel.AUTO_BACKUP
    }

internal fun areAllowed(context: Context, kind: NotificationKind?): Boolean {
    val manager = NotificationManagerCompat.from(context)
    if (!manager.areNotificationsEnabled()) return false
    // A channel that was never made counts as on
    val channel = kind?.let { manager.getNotificationChannel(it.channel.channelId) }
    return channel?.importance != NotificationManager.IMPORTANCE_NONE
}

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

/** False: only the settings of the phone can turn them on. */
private fun canShowDialog(context: Context, prefs: SharedPrefs): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
    val permission = Manifest.permission.POST_NOTIFICATIONS
    val isGranted = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    val isRefused = prefs.getBoolean(AskedKey, false) &&
        context.activity()?.let { ActivityCompat.shouldShowRequestPermissionRationale(it, permission) } == false
    return !isGranted && !isRefused
}

private class Ask(val kind: NotificationKind, val onGranted: () -> Unit, val canShowDialog: Boolean)

@Composable
internal fun notificationAsk(): (kind: NotificationKind, onGranted: () -> Unit) -> Unit {
    val context = LocalContext.current
    val prefs = remember { SharedPrefs(context.applicationContext) }
    var ask by remember { mutableStateOf<Ask?>(null) }
    // Waiting for the dialog of Android or for the way back from its settings
    var waiting by remember { mutableStateOf<(() -> Unit)?>(null) }
    var isInSettings by remember { mutableStateOf(false) }

    val dialog = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) waiting?.invoke()
        waiting = null
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (isInSettings) {
            isInSettings = false
            if (areAllowed(context, null)) waiting?.invoke()
            waiting = null
        }
    }

    ask?.let { asked ->
        ConfirmPopup(
            title = stringResource(
                if (asked.canShowDialog) R.string.k3_notif_allow_title else R.string.k3_notif_blocked_title
            ),
            confirm = stringResource(
                if (asked.canShowDialog) R.string.k3_notif_allow else R.string.k3_common_open_settings
            ),
            onConfirm = {
                ask = null
                waiting = asked.onGranted
                if (asked.canShowDialog && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    prefs.putBoolean(AskedKey, true)
                    dialog.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    isInSettings = true
                    context.startActivity(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            },
            onDismiss = { ask = null },
            text = stringResource(
                when (asked.kind) {
                    NotificationKind.Daily -> R.string.k3_notif_why_daily
                    NotificationKind.Bills -> R.string.k3_notif_why_bills
                    NotificationKind.Budget -> R.string.k3_notif_why_budget
                    NotificationKind.Backup -> R.string.k3_notif_why_backup
                }
            ),
            cancel = stringResource(R.string.k3_notif_later),
            item = { KitTile(TileUi.Icon(R.drawable.kit_bell), size = PopupTileSize) },
        )
    }

    return remember(context, prefs) {
        val request: (NotificationKind, () -> Unit) -> Unit = { kind, onGranted ->
            if (areAllowed(context, null)) {
                onGranted()
            } else {
                ask = Ask(kind, onGranted, canShowDialog(context, prefs))
            }
        }
        request
    }
}
