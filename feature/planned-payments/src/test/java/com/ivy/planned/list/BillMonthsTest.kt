@file:Suppress("MagicNumber")

package com.ivy.planned.list

import com.ivy.data.model.AccountId
import com.ivy.data.model.Expense
import com.ivy.data.model.IntervalType
import com.ivy.data.model.primitive.AssetCode
import com.ivy.ui.testing.kit.FxBill
import com.ivy.ui.testing.kit.KitClock
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFixtureDomain
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

class BillMonthsTest {
    private val january = YearMonth.of(2027, 1)

    @Test
    fun `what is to pay in December and January`() {
        val data = BillsFixture.data()

        val december = data.month(BillsFixture.December)

        december.total shouldBe 550_000.0
        december.late.map { it.name } shouldBe listOf("Iuran RT")
        december.next.map { it.name } shouldBe
            listOf("YouTube", "ChatGPT", "Canva", "Gym", "Freelance")
        december.done.map { it.name } shouldBe
            listOf("Gaji", "IndiHome", "Listrik PLN", "Telkomsel", "Spotify", "Netflix")
        data.month(january).total shouldBe 1_688_000.0
    }

    @Test
    fun `a weekly rule marks every week, a daily one also fills the last month`() {
        val weekly = BillsFixture.rule("Les", "hiburan", "bca", 75_000.0, KitFixture.dec(25), IntervalType.WEEK)
        val daily = BillsFixture.rule("Parkir", "transport", "bca", 2_000.0, KitFixture.dec(25), IntervalType.DAY)

        BillsFixture.data(rules = listOf(weekly), transactions = emptyList())
            .month(january).days.map { it.day } shouldBe listOf(1, 8, 15, 22, 29)

        val last = BillsFixture.December.plusMonths(MonthsAhead)
        BillsFixture.data(rules = listOf(daily), transactions = emptyList()).month(last).days.size shouldBe 31
    }

    @Test
    fun `what is left of a month before belongs to this month`() {
        val old = BillsFixture.unpaid(
            FxBill("Iuran RT", "tagihan", "tunai", 50_000, LocalDate.of(2026, 11, 20))
        )
        val data = BillsFixture.data(transactions = BillsFixture.transactions() + old)

        val december = data.month(BillsFixture.December)

        december.late.map { it.due } shouldBe listOf(LocalDate.of(2026, 11, 20), KitFixture.dec(20))
        december.total shouldBe 600_000.0
        december.days.map { it.day }.contains(20) shouldBe true
        data.month(january).late shouldBe emptyList()
    }

    @Test
    fun `a skipped date is not shown`() {
        val youTube = KitFixtureDomain.rules().first { it.title == "YouTube" }
        val skipped = BillsFixture.instant(LocalDate.of(2027, 1, 26))

        val month = BillsFixture.data(skipped = mapOf(youTube.id to listOf(skipped))).month(january)

        month.next.map { it.name }.contains("YouTube") shouldBe false
        month.total shouldBe 1_629_000.0
    }

    @Test
    fun `a stopped rule keeps what was paid and nothing else`() {
        val data = BillsFixture.data(rules = BillsFixture.stopped("Netflix"))

        data.month(BillsFixture.December).done.first { it.name == "Netflix" }.ruleId shouldBe
            KitFixtureDomain.rules().first { it.title == "Netflix" }.id
        data.month(january).next.map { it.name }.contains("Netflix") shouldBe false

        val youTube = BillsFixture.data(rules = BillsFixture.stopped("YouTube"))
        youTube.month(BillsFixture.December).next.map { it.name }.contains("YouTube") shouldBe false
    }

    @Test
    fun `a paid payment whose rule is gone opens as a transaction`() {
        val data = BillsFixture.data(rules = KitFixtureDomain.rules().filter { it.title != "Netflix" })

        val netflix = data.month(BillsFixture.December).done.first { it.name == "Netflix" }

        netflix.ruleId shouldBe null
        netflix.every shouldBe null
    }

    @Test
    fun `without a rate a foreign amount counts as zero`() {
        val account = KitFixtureDomain.accountId("gopay")
        val data = BillsFixture.data()
        val dollars = BillsData(
            rules = data.rules,
            transactions = data.transactions,
            skipped = data.skipped,
            accounts = data.accounts.mapValues { (id, it) ->
                if (id == AccountId(account)) it.copy(asset = AssetCode.unsafe("USD")) else it
            },
            categories = data.categories,
            money = data.money,
            zone = data.zone,
            occurrences = data.occurrences,
        )
        val youTube = dollars.month(january).next.first { it.name == "YouTube" }

        youTube.currency shouldBe "USD"
        youTube.converted shouldBe null
        dollars.month(january).total shouldBe 1_629_000.0
    }

    @Test
    fun `the average of a month and the order of the schedules`() {
        val schedules = BillsFixture.data().schedules()

        schedules.average shouldBe 1_417_667.0
        schedules.expenses.first().bill.name shouldBe "Iuran RT"
        schedules.expenses.first().isLate shouldBe true
        schedules.expenses.last().bill.name shouldBe "IndiHome"
        schedules.expenses.map { it.bill.name }.subList(2, 4) shouldBe listOf("ChatGPT", "Canva")
        schedules.incomes.map { it.bill.name } shouldBe listOf("Freelance", "Gaji")
        schedules.stopped shouldBe emptyList()
    }

    @Test
    fun `a stopped rule leaves the average and stands on its own`() {
        val schedules = BillsFixture.data(rules = BillsFixture.stopped("Netflix")).schedules()

        schedules.average shouldBe 1_297_667.0
        schedules.stopped.map { it.bill.name } shouldBe listOf("Netflix")
        schedules.stopped.single().hasPaid shouldBe true
        schedules.expenses.map { it.bill.name }.contains("Netflix") shouldBe false
    }

    @Test
    fun `dates far away are listed`() {
        val yearly = BillsFixture.rule(
            "Domain",
            "tagihan",
            "bca",
            200_000.0,
            LocalDate.of(2027, 11, 20),
            IntervalType.YEAR,
        )
        val once = BillsFixture.rule("Paspor", "tagihan", "bca", 650_000.0, LocalDate.of(2030, 3, 1))
            .copy(oneTime = true, intervalN = null, intervalType = null)

        val names = BillsFixture.data(rules = listOf(yearly, once), transactions = emptyList())
            .schedules().expenses.map { it.bill.name }

        names shouldContain "Domain"
        names shouldContain "Paspor"
    }

    @Test
    fun `computed payments are only shown, with the same id every time`() {
        val netflix = KitFixtureDomain.rules().first { it.title == "Netflix" }

        val first = BillsFixture.data().month(january).next.first { it.name == "Netflix" }

        first.id shouldBe UUID.nameUUIDFromBytes("${netflix.id} 2027-01-01".toByteArray())
        BillsFixture.data().transactions.filterIsInstance<Expense>().none { it.id.value == first.id } shouldBe true
    }

    @Test
    fun `a new subscription is shown at its date`() {
        val memory = BillsMemory(KitClock)
        memory.isByAmount = true

        memory.show(LocalDate.of(2027, 1, 5), asksNotification = true)

        memory.month shouldBe january
        memory.day shouldBe LocalDate.of(2027, 1, 5)
        memory.isByAmount shouldBe false
        memory.goesToTop shouldBe true
        memory.asksNotification shouldBe true

        memory.clearDay()
        memory.day shouldBe null
    }
}
