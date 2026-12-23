package com.ivy.legacy.notification

import com.ivy.base.model.TransactionType
import com.ivy.data.db.entity.TransactionEntity
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID

class DueRemindersTest {
    private val jakarta = ZoneId.of("Asia/Jakarta")
    private val today = LocalDate.of(2027, 1, 10)

    private fun bill(
        day: Int,
        hour: Int = 12,
        minute: Int = 0,
        type: TransactionType = TransactionType.EXPENSE,
        ruleId: UUID? = null,
        paid: Boolean = false,
    ): TransactionEntity {
        val due = LocalDateTime.of(2027, 1, day, hour, minute).atZone(jakarta).toInstant()
        return TransactionEntity(
            accountId = UUID.randomUUID(),
            type = type,
            amount = 10.0,
            dueDate = due,
            dateTime = due.takeIf { paid },
            recurringRuleId = ruleId,
        )
    }

    @Test
    fun `a bill is reminded on the day and the day before`() {
        val bills = listOf(bill(9), bill(10), bill(11), bill(12))

        dueReminders(bills, today, jakarta) shouldBe listOf(
            DueReminder(bills[1], isToday = true),
            DueReminder(bills[2], isToday = false),
        )
    }

    @Test
    fun `a daily payment is reminded only on the day`() {
        val ruleId = UUID.randomUUID()
        val bills = listOf(bill(10, ruleId = ruleId), bill(11, ruleId = ruleId))

        dueReminders(bills, today, jakarta) shouldBe
            listOf(DueReminder(bills[0], isToday = true))
    }

    @Test
    fun `a daily payment already paid today is not announced for tomorrow`() {
        val ruleId = UUID.randomUUID()
        val tomorrow = bill(11, ruleId = ruleId)

        dueReminders(listOf(tomorrow), today, jakarta, setOf(ruleId)) shouldBe emptyList()
    }

    @Test
    fun `income and paid payments are not reminded`() {
        val bills = listOf(bill(10, type = TransactionType.INCOME), bill(10, paid = true))

        dueReminders(bills, today, jakarta) shouldBe emptyList()
    }

    @Test
    fun `a bill at half past midnight belongs to its local day`() {
        val bill = bill(10, hour = 0, minute = 30)

        dueReminders(listOf(bill), today, jakarta) shouldBe
            listOf(DueReminder(bill, isToday = true))
    }

    @Test
    fun `the next run is today or tomorrow`() {
        secondsUntil(9, LocalDateTime.of(2027, 1, 10, 8, 0)) shouldBe 3600
        secondsUntil(9, LocalDateTime.of(2027, 1, 10, 9, 0)) shouldBe 86400
    }
}
