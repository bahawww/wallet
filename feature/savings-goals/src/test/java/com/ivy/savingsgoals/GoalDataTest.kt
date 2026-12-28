package com.ivy.savingsgoals

import com.ivy.ui.kit.model.TileUi
import com.ivy.ui.testing.kit.KitFixtureDomain
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.collections.immutable.persistentMapOf
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

class GoalDataTest {
    private val today = LocalDate.of(2026, 12, 24)
    private val data = GoalsFixture.data()
    private val emergency = data.goals[0]
    private val account = emergency.accountId

    @Test
    fun `the numbers of the pictures`() {
        data.total() shouldBe 2_000_000.0
        data.goals.map { percentOf(it.part()) } shouldBe listOf(20, 7, 8)
        data.free(account) shouldBe 600_000.0
        data.shortfall() shouldBe 0.0
        pace(emergency, "IDR", today) shouldBe Pace.PerMonth(600_000.0)
    }

    @Test
    fun `money that goes in is a note on the balance`() {
        val more = emergency.plus(600_000.0)

        more.saved shouldBe 1_800_000.0
        percentOf(more.part()) shouldBe 30
        more.plus(-5_000_000.0).saved shouldBe 0.0
    }

    @Test
    fun `100 percent only when full`() {
        percentOf(0.999) shouldBe 99
        percentOf(1.2) shouldBe 100
    }

    @Test
    fun `the third number of a full goal`() {
        pace(emergency.copy(saved = 6_000_000.0), "IDR", today) shouldBe Pace.Missing(0.0)
        pace(emergency.copy(saved = 6_500_000.0), "IDR", today) shouldBe Pace.Extra(500_000.0)
        pace(emergency.copy(deadlineEpochDay = null), "IDR", today) shouldBe
            Pace.Missing(4_800_000.0)
    }

    @Test
    fun `an amount per month moves the deadline`() {
        deadlineFor(4_800_000.0, 1_000_000.0, today) shouldBe YearMonth.of(2027, 5)
        deadlineFor(4_800_000.0, 1.0, today) shouldBe YearMonth.of(2037, 12)
        deadlineFor(0.0, 1_000.0, today) shouldBe YearMonth.of(2027, 1)
    }

    @Test
    fun `a goal moves only to an account where its money fits`() {
        val bca = data.account(KitFixtureDomain.accountId("bca"))!!
        val gopay = data.account(KitFixtureDomain.accountId("gopay"))!!

        data.move(emergency, bca) shouldBe Move.Done(emergency.copy(accountId = bca.id))
        data.move(emergency.copy(saved = 2_000_000.0), gopay).shouldBeInstanceOf<Move.NotEnough>()
        data.move(emergency, bca.copy(currency = "USD")) shouldBe Move.NoRate
    }

    @Test
    fun `to another currency and back the amounts stay`() {
        val dollars = data.account(KitFixtureDomain.accountId("bca"))!!.copy(
            currency = "USD",
            balance = 1_000.0,
        )
        val foreign = data.copy(
            rates = persistentMapOf("IDR" to BigDecimal.ONE, "USD" to BigDecimal(16_000)),
        )

        val moved = (foreign.move(emergency, dollars) as Move.Done).goal
        moved.saved shouldBe 75.0
        moved.amount shouldBe 375.0
    }

    @Test
    fun `the transfer brings what is missing from the richest other account`() {
        val source = data.transferSource(account)!!

        source.name shouldBe "BCA"
        data.transferAmount(300_000.0, "IDR", source.currency) shouldBe 300_000.0
        data.transferAmount(0.0, "IDR", source.currency) shouldBe null
    }

    @Test
    fun `a name suggests an icon`() {
        fun icon(name: String) = goalIconOf(name) { "" }

        icon("Dana darurat").shouldBeInstanceOf<TileUi.Icon>()
        icon("Umroh") shouldBe icon("umrah")
        icon("iPhone") shouldBe icon("hp")
        icon("Sepeda").shouldBeInstanceOf<TileUi.Icon>()
        icon("Xyzzy") shouldBe TileUi.Service("Xyzzy")
    }
}
