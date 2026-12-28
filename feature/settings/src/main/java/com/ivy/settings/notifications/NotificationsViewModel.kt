package com.ivy.settings.notifications

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ivy.base.legacy.SharedPrefs
import com.ivy.legacy.ui.kit.NotificationKind
import com.ivy.settings.prefsKey
import com.ivy.ui.ComposeViewModel
import com.ivy.wallet.domain.deprecated.logic.notification.TransactionReminderLogic
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableSet
import javax.inject.Inject

/** [on] = the stored switches, whatever the phone allows. [minute] of the day of the daily reminder. */
data class NotificationsState(
    val on: ImmutableSet<NotificationKind>,
    val minute: Int,
)

sealed interface NotificationsEvent {
    data class Set(val kind: NotificationKind, val isOn: Boolean) : NotificationsEvent
    data class SetTime(val minute: Int) : NotificationsEvent
}

@Stable
@HiltViewModel
class NotificationsViewModel @Inject constructor(
    private val sharedPrefs: SharedPrefs,
    private val transactionReminderLogic: TransactionReminderLogic,
) : ComposeViewModel<NotificationsState, NotificationsEvent>() {

    private var on by mutableStateOf<ImmutableSet<NotificationKind>>(persistentSetOf())
    private var minute by mutableStateOf(SharedPrefs.NOTIF_DAILY_MINUTE_DEFAULT)

    @Composable
    override fun uiState(): NotificationsState {
        LaunchedEffect(Unit) {
            read()
        }
        return NotificationsState(on = on, minute = minute)
    }

    override fun onEvent(event: NotificationsEvent) {
        when (event) {
            is NotificationsEvent.Set -> {
                sharedPrefs.putBoolean(event.kind.prefsKey, event.isOn)
                changed()
            }

            is NotificationsEvent.SetTime -> {
                sharedPrefs.putInt(SharedPrefs.NOTIF_DAILY_MINUTE, event.minute)
                changed()
            }
        }
    }

    /** `show_notifications` is what 2.0 reads: on when one of the four is. */
    private fun changed() {
        read()
        sharedPrefs.putBoolean(SharedPrefs.SHOW_NOTIFICATIONS, on.isNotEmpty())
        transactionReminderLogic.scheduleReminder()
    }

    private fun read() {
        on = NotificationKind.entries
            .filter { sharedPrefs.getBoolean(it.prefsKey, false) }
            .toImmutableSet()
        minute = sharedPrefs.getInt(
            SharedPrefs.NOTIF_DAILY_MINUTE,
            SharedPrefs.NOTIF_DAILY_MINUTE_DEFAULT
        )
    }
}
