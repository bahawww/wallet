package com.ivy.legacy.notification

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.os.Bundle
import android.service.notification.StatusBarNotification
import com.ivy.wallet.android.notification.NotificationService
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.spyk
import io.mockk.verify
import org.junit.Test
import java.time.LocalDate

class NotificationDismissTest {
    private val manager = mockk<NotificationManager>(relaxed = true)
    private val context = mockk<Context> {
        every { getSystemService(Context.NOTIFICATION_SERVICE) } returns manager
    }
    private val service = spyk(NotificationService(context, mockk(), mockk())) {
        every { showBillSummary(any(), any()) } just runs
    }

    private fun shown(id: Int, day: LocalDate?): StatusBarNotification {
        val notification = mockk<Notification> { every { group } returns "bills" }
        notification.extras = mockk<Bundle> {
            every { getLong(any()) } returns (day?.toEpochDay() ?: 0)
        }
        return mockk {
            every { this@mockk.id } returns id
            every { this@mockk.notification } returns notification
        }
    }

    private val day = LocalDate.parse("2027-01-10")

    @Test
    fun `paying one of two bills rewrites the summary quietly`() {
        every { manager.activeNotifications } returns
            arrayOf(shown(3, null), shown(10, day), shown(11, day.plusDays(1)))

        service.dismissNotification(10)

        verify { manager.cancel(10) }
        verify { service.showBillSummary(listOf(day.plusDays(1)), true) }
        verify(exactly = 0) { manager.cancel(3) }
    }

    @Test
    fun `the summary goes with the last bill`() {
        every { manager.activeNotifications } returns arrayOf(shown(3, null), shown(10, day))

        service.dismissNotification(10)

        verify { manager.cancel(3) }
    }

    @Test
    fun `another notification leaves the summary alone`() {
        every { manager.activeNotifications } returns arrayOf(shown(3, null), shown(10, day))

        service.dismissNotification(2)

        verify(exactly = 0) { manager.cancel(3) }
        verify(exactly = 0) { service.showBillSummary(any(), any()) }
    }
}
