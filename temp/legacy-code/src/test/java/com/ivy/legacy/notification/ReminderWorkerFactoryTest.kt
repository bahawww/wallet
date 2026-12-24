package com.ivy.legacy.notification

import com.ivy.legacy.backup.AutoBackupWorker
import com.ivy.wallet.domain.deprecated.logic.notification.TransactionReminderWorker
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.junit.Test

class ReminderWorkerFactoryTest {
    private val billWorker = mockk<PlannedPaymentReminderWorker>()
    private val dailyWorker = mockk<TransactionReminderWorker>()
    private val backupWorker = mockk<AutoBackupWorker>()
    private val factory = ReminderWorkerFactory(
        plannedPayments = mockk { every { create(any(), any()) } returns billWorker },
        transactions = mockk { every { create(any(), any()) } returns dailyWorker },
        autoBackup = mockk { every { create(any(), any()) } returns backupWorker },
    )

    @Test
    fun `WorkManager gets every worker by its class name`() {
        create(PlannedPaymentReminderWorker::class.java.name) shouldBe billWorker
        create(TransactionReminderWorker::class.java.name) shouldBe dailyWorker
        create(AutoBackupWorker::class.java.name) shouldBe backupWorker
        create("com.ivy.Unknown") shouldBe null
    }

    private fun create(name: String) = factory.createWorker(mockk(), name, mockk())
}
