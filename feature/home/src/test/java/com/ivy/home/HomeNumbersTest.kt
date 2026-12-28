package com.ivy.home

import com.ivy.data.model.Expense
import com.ivy.home.customerjourney.CustomerJourneyCardsProvider
import com.ivy.ui.kit.model.KitPeriod
import com.ivy.ui.testing.kit.KitClock
import com.ivy.ui.testing.kit.KitFixture
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** "Beres kalau" of beranda.md, with the story of [KitFixture]. */
class HomeNumbersTest {
    private val today = KitFixture.Today

    private fun amounts(state: HomeState): Map<String, Double?> = state.cards.associate { it.name to it.balance }

    private fun doors(state: HomeState): List<Door> = HomeShown(state, today).doors

    @Test
    fun `december has the numbers of the picture`() {
        val state = HomeFixture.state()

        state.total shouldBe 12_450_000.0
        state.spent shouldBe 4_260_000.0
        state.budgetLeft shouldBe 490_000.0
        state.cards.map { it.name } shouldBe listOf("BCA", "Dana darurat", "GoPay", "Tunai")
    }

    @Test
    fun `an earlier month shows the balances at its end, and no card changes its place`() {
        val state = HomeFixture.state(period = KitPeriod.Month(YearMonth.of(2026, 10)))

        state.total shouldBe 5_460_000.0
        amounts(state) shouldBe mapOf(
            "BCA" to 2_627_300.0,
            "Dana darurat" to 250_000.0,
            "GoPay" to 1_218_500.0,
            "Tunai" to 1_364_200.0,
        )
        state.cards.map { it.name } shouldBe HomeFixture.state().cards.map { it.name }
        state.spent shouldBe 5_100_000.0
        state.income shouldBe 6_000_000.0
        doors(state) shouldBe listOf(Door.Summary)
    }

    @Test
    fun `without a budget the pocket compares with the usual spending until today`() {
        val state = HomeFixture.state(hasBudgets = false)

        state.usual shouldBe KitFixture.usualUntil(today.dayOfMonth).toDouble()
        HomeShown(state, today).pocket shouldBe PocketKind.Usual
    }

    @Test
    fun `paying the late bill adds to the spending and leaves the row of the subscriptions`() {
        val late = HomeFixture.unpaid(late = true)
        val others = HomeFixture.history() + HomeFixture.unpaid(late = false)
        val before = HomeFixture.state(transactions = others + late)
        val paid = (late.single() as Expense).copy(settled = true, time = KitClock.utcNow())

        val after = HomeFixture.state(transactions = others + paid)

        doors(before) shouldBe listOf(Door.Overdue)
        after.spent shouldBe before.spent + 50_000
        after.overdue.shouldBeEmpty()
        doors(after).single().shouldBeInstanceOf<Door.Subscriptions>()
        // Batalin brings the bill back, and with it the same screen
        HomeFixture.state(transactions = others + late) shouldBe before
    }

    @Test
    fun `the next month has what has to be paid in it`() {
        val state = HomeFixture.state(
            transactions = HomeFixture.history() +
                HomeFixture.due(HomeFixture.bill("Netflix"), LocalDate.of(2027, 1, 1)),
            period = KitPeriod.Month(YearMonth.of(2027, 1)),
        )

        val shown = HomeShown(state, today)
        shown.big shouldBe BigKind.Today
        shown.pocket shouldBe PocketKind.ToPay
        state.dueInPeriod shouldBe 120_000.0
        state.upcoming.map { it.name } shouldBe listOf("Netflix")
        shown.doors.shouldBeEmpty()
    }

    @Test
    fun `a new app never has more than two invitations`() {
        val accounts = listOf("bca", "gopay", "tunai").map(HomeFixture::account)
        val state = HomeFixture.state(
            accounts = accounts,
            transactions = emptyList(),
            unfilled = accounts.map { it.id.value }.toSet(),
            isNewApp = true,
            hasBudgets = false,
            canPickSetup = true,
        )

        val shown = HomeShown(state, today)
        shown.big shouldBe BigKind.Spending
        shown.pocket shouldBe PocketKind.Income
        shown.doors.size shouldBe 2
        shown.doors.first() shouldBe Door.FirstTransaction
        // The card that stands the furthest back
        state.accountToFill?.name shouldBe "BCA"
        state.cards.map { it.balance } shouldBe listOf(null, null, null)
    }

    @Test
    fun `the widget is offered only below the row of the subscriptions`() {
        val tip = CustomerJourneyCardsProvider.WidgetCard
        val calm = HomeFixture.history() + HomeFixture.unpaid(late = false)

        doors(HomeFixture.state(transactions = calm, tip = tip)).last() shouldBe Door.Widget
        doors(HomeFixture.state(tip = tip)) shouldBe listOf(Door.Overdue)
        val subscribe = CustomerJourneyCardsProvider.PlannedPaymentCard
        doors(HomeFixture.state(transactions = calm, tip = subscribe)) shouldBe listOf(Door.AddSubscription)
    }
}
