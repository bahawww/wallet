package com.ivy.legacy.notification

import com.ivy.wallet.domain.deprecated.logic.notification.TransactionReminderWorker
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.junit.Test

class ReminderWorkerFactoryTest {
    private val billWorker = mockk<PlannedPaymentReminderWorker>()
    private val dailyWorker = mockk<TransactionReminderWorker>()
    private val factory = ReminderWorkerFactory(
        plannedPayments = mockk { every { create(any(), any()) } returns billWorker },
        transactions = mockk { every { create(any(), any()) } returns dailyWorker },
    )

    @Test
    fun `WorkManager gets every reminder by its class name`() {
        create(PlannedPaymentReminderWorker::class.java.name) shouldBe billWorker
        create(TransactionReminderWorker::class.java.name) shouldBe dailyWorker
        create("com.ivy.Unknown") shouldBe null
    }

    private fun create(name: String) = factory.createWorker(mockk(), name, mockk())
}
