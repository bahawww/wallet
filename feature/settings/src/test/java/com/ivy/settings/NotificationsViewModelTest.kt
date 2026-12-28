package com.ivy.settings

import com.ivy.base.legacy.SharedPrefs
import com.ivy.legacy.ui.kit.NotificationKind
import com.ivy.settings.notifications.NotificationsEvent
import com.ivy.settings.notifications.NotificationsViewModel
import com.ivy.wallet.domain.deprecated.logic.notification.TransactionReminderLogic
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import io.mockk.verifyOrder
import org.junit.Test

class NotificationsViewModelTest {
    private val prefs = mockk<SharedPrefs>(relaxed = true)
    private val reminder = mockk<TransactionReminderLogic>(relaxed = true)
    private val viewModel = NotificationsViewModel(prefs, reminder)

    @Test
    fun `a switch is stored, mirrored to the 2 point 0 key and schedules again`() {
        every { prefs.getBoolean(SharedPrefs.NOTIF_BILLS, false) } returns true

        viewModel.onEvent(NotificationsEvent.Set(NotificationKind.Bills, isOn = true))

        verifyOrder {
            prefs.putBoolean(SharedPrefs.NOTIF_BILLS, true)
            prefs.putBoolean(SharedPrefs.SHOW_NOTIFICATIONS, true)
            reminder.scheduleReminder()
        }
    }

    @Test
    fun `the last switch off turns the 2 point 0 key off`() {
        every { prefs.getBoolean(any(), false) } returns false

        viewModel.onEvent(NotificationsEvent.Set(NotificationKind.Bills, isOn = false))

        verify { prefs.putBoolean(SharedPrefs.SHOW_NOTIFICATIONS, false) }
    }

    @Test
    fun `a new time is stored and schedules again`() {
        viewModel.onEvent(NotificationsEvent.SetTime(minute = 450))

        verifyOrder {
            prefs.putInt(SharedPrefs.NOTIF_DAILY_MINUTE, 450)
            reminder.scheduleReminder()
        }
    }
}
