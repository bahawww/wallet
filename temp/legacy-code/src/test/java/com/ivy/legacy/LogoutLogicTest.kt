package com.ivy.legacy

import com.ivy.wallet.android.notification.NotificationService
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Test

class LogoutLogicTest {
    @Test
    fun `deleting all data cancels the notifications`() = runTest {
        val notificationService = mockk<NotificationService>(relaxed = true)

        LogoutLogic(
            sharedPrefs = mockk(relaxed = true),
            ivyContext = mockk(relaxed = true),
            navigation = mockk(relaxed = true),
            dataObserver = mockk(relaxed = true),
            dataStore = mockk(relaxed = true),
            accountRepository = mockk(relaxed = true),
            transactionRepository = mockk(relaxed = true),
            categoryRepository = mockk(relaxed = true),
            tagRepository = mockk(relaxed = true),
            userDao = mockk(relaxed = true),
            writeSettingsDao = mockk(relaxed = true),
            writePlannedPaymentRuleDao = mockk(relaxed = true),
            writeBudgetDao = mockk(relaxed = true),
            writeLoanDao = mockk(relaxed = true),
            writeLoanRecordDao = mockk(relaxed = true),
            exchangeRatesRepository = mockk(relaxed = true),
            notificationService = notificationService,
        ).logout()

        verify { notificationService.dismissAll() }
    }
}
