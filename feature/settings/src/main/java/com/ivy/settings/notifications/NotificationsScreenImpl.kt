package com.ivy.settings.notifications

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.ivy.wallet.android.notification.IvyNotificationChannel
import com.ivy.legacy.ui.kit.NotificationKind
import com.ivy.legacy.ui.kit.notificationsAllowed
import com.ivy.legacy.ui.kit.rememberNotificationAsk
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.kit.component.KitRow
import com.ivy.ui.kit.component.SwitchRow
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.kitTime
import com.ivy.ui.kit.input.TimeSheet
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableSet
import java.time.LocalTime

private val RowMinHeight = 56.dp
private val TopSpace = 8.dp
private const val MinutesPerHour = 60

/** What the phone allows. [mutedKinds] = their channel is off in the settings of the phone. */
data class NotificationAccess(
    val isAllowed: Boolean,
    val mutedKinds: ImmutableSet<NotificationKind>,
)

private val NotificationKind.channel: IvyNotificationChannel
    get() = when (this) {
        NotificationKind.Daily -> IvyNotificationChannel.TRANSACTION_REMINDER
        NotificationKind.Bills -> IvyNotificationChannel.BILL_REMINDER
        NotificationKind.Budget -> IvyNotificationChannel.BUDGET_ALERT
        NotificationKind.Backup -> IvyNotificationChannel.AUTO_BACKUP
    }

private val NotificationKind.label: Int
    get() = when (this) {
        NotificationKind.Daily -> R.string.k3_notif_daily
        NotificationKind.Bills -> R.string.k3_common_bills
        NotificationKind.Budget -> R.string.k3_notif_budget
        NotificationKind.Backup -> R.string.k3_common_backup_failed
    }

private fun accessOf(context: Context): NotificationAccess {
    val isAllowed = notificationsAllowed(context)
    return NotificationAccess(
        isAllowed = isAllowed,
        mutedKinds = NotificationKind.entries
            .filter { isAllowed && !notificationsAllowed(context, it) }
            .toImmutableSet(),
    )
}

private fun openChannel(context: Context, kind: NotificationKind) {
    context.startActivity(
        Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .putExtra(Settings.EXTRA_CHANNEL_ID, kind.channel.channelId)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
}

@Composable
fun NotificationsScreenImpl() {
    val viewModel: NotificationsViewModel = screenScopedViewModel()
    val nav = navigation()
    val context = LocalContext.current
    val state = viewModel.uiState()
    val ask = rememberNotificationAsk()

    var access by remember { mutableStateOf(accessOf(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        access = accessOf(context)
    }

    NotificationsUi(
        state = state,
        access = access,
        onTap = { kind, isShownOn ->
            val set = { isOn: Boolean -> viewModel.onEvent(NotificationsEvent.Set(kind, isOn)) }
            when {
                isShownOn -> set(false)
                !access.isAllowed -> ask(kind) {
                    set(true)
                    access = accessOf(context)
                }

                kind in access.mutedKinds -> {
                    set(true)
                    openChannel(context, kind)
                }

                else -> set(true)
            }
        },
        onTime = { viewModel.onEvent(NotificationsEvent.SetTime(it)) },
        onBack = { nav.back() },
    )
}

@Composable
fun NotificationsUi(
    state: NotificationsState,
    access: NotificationAccess,
    onTap: (kind: NotificationKind, isShownOn: Boolean) -> Unit,
    onTime: (minute: Int) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    isPickingTimeAtStart: Boolean = false,
) {
    var isPickingTime by rememberSaveable { mutableStateOf(isPickingTimeAtStart) }
    val time = LocalTime.of(state.minute / MinutesPerHour, state.minute % MinutesPerHour)
    val isShownOn = { kind: NotificationKind ->
        access.isAllowed && kind in state.on && kind !in access.mutedKinds
    }

    KitPage(
        bar = { KitBar(title = stringResource(R.string.k3_common_notifications), onBack = onBack) },
        modifier = modifier,
    ) {
        NotificationKind.entries.forEach { kind ->
            item(key = kind.name) {
                val isOn = isShownOn(kind)
                SwitchRow(
                    title = stringResource(kind.label),
                    checked = isOn,
                    onChange = { onTap(kind, isOn) },
                    modifier = if (kind == NotificationKind.Daily) {
                        Modifier.padding(top = TopSpace)
                    } else {
                        Modifier
                    },
                    minHeight = RowMinHeight,
                )
            }
            if (kind == NotificationKind.Daily) {
                item(key = "time") {
                    val isDimmed = !isShownOn(NotificationKind.Daily)
                    KitRow(
                        title = stringResource(R.string.k3_common_time),
                        value = kitTime(time),
                        minHeight = RowMinHeight,
                        isValueQuiet = true,
                        isDimmed = isDimmed,
                        enabled = !isDimmed,
                        onClick = { isPickingTime = true },
                    )
                }
            }
        }
    }

    if (isPickingTime) {
        TimeSheet(
            title = stringResource(R.string.k3_common_time),
            time = time,
            onSave = {
                isPickingTime = false
                onTime(it.hour * MinutesPerHour + it.minute)
            },
            onDismiss = { isPickingTime = false },
        )
    }
}
