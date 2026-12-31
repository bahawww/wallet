package com.ivy.home

import com.ivy.legacy.WalletSnapshot
import com.ivy.ui.kit.model.AccountUi
import com.ivy.ui.kit.model.KitPeriod
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeSameInstanceAs
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

class HomeOrderTest {
    private val today = LocalDate.of(2026, 12, 23)
    private val a = account("A", 100.0)
    private val b = account("B", 200.0)
    private val c = account("C", 300.0)
    private val d = account("D", 400.0)
    private val e = account("E", 500.0)

    private fun account(
        name: String,
        balance: Double,
        isInTotal: Boolean = true,
        currency: String = "IDR",
        converted: Double? = null,
    ) = AccountUi(
        id = UUID.randomUUID(),
        name = name,
        color = 0,
        icon = null,
        currency = currency,
        balance = balance,
        converted = converted,
        isInTotal = isInTotal,
    )

    private fun state(
        cards: List<AccountUi>,
        accounts: List<AccountUi> = cards,
        others: OtherCards? = null,
        total: Double = cards.sumOf { it.balance ?: 0.0 },
        period: KitPeriod = KitPeriod.Month(YearMonth.of(2026, 12)),
    ) = HomeState(
        period = period,
        startDay = 1,
        isLoading = false,
        hideBalance = false,
        hideTotalBalance = false,
        hideAccountBalances = false,
        isNewApp = false,
        cards = cards.toImmutableList(),
        others = others,
        total = total,
        hasNoBalance = false,
        spent = 0.0,
        income = 0.0,
        budgetLeft = null,
        usual = null,
        dueInPeriod = 0.0,
        overdue = persistentListOf(),
        isOverdueExpanded = false,
        upcoming = persistentListOf(),
        nextBill = null,
        history = persistentListOf(),
        hasTransactions = true,
        accountToFill = null,
        canPickSetup = false,
        customerJourneyCard = null,
        accounts = accounts.toImmutableList(),
        openBill = null,
        firstYear = 2026,
        monthlySpending = persistentMapOf(),
    )

    @Test
    fun `reordering updates card and account order synchronously`() {
        val initial = state(cards = listOf(c, b, a))
        val snapshot = WalletSnapshot(
            orderedIds = listOf(a.id, c.id, b.id),
            isOwnOrder = true,
            accounts = null,
            baseCurrency = null,
            unfilled = emptySet(),
            isNewApp = false,
            ratedIds = null,
        )

        val updated = applyWalletSnapshot(initial, snapshot, today)

        updated.cards.map { it.name } shouldBe listOf("A", "C", "B")
        updated.accounts.map { it.name } shouldBe listOf("A", "C", "B")
        updated.total shouldBe initial.total
    }

    @Test
    fun `unchanged order returns the exact same state instance`() {
        val initial = state(cards = listOf(c, b, a))
        val snapshot = WalletSnapshot(
            orderedIds = listOf(c.id, b.id, a.id),
            isOwnOrder = false,
            accounts = null,
            baseCurrency = null,
            unfilled = emptySet(),
            isNewApp = false,
            ratedIds = null,
        )

        val updated = applyWalletSnapshot(initial, snapshot, today)

        updated shouldBeSameInstanceAs initial
    }

    @Test
    fun `hiding a card updates Home membership and total on current period`() {
        val hiddenB = b.copy(isInTotal = false)
        val initial = state(cards = listOf(c, b, a), total = 600.0)
        val snapshot = WalletSnapshot(
            orderedIds = listOf(c.id, a.id, hiddenB.id),
            isOwnOrder = true,
            accounts = listOf(c, a, hiddenB),
            baseCurrency = "IDR",
            unfilled = emptySet(),
            isNewApp = false,
            ratedIds = setOf(c.id, a.id, hiddenB.id),
        )

        val updated = applyWalletSnapshot(initial, snapshot, today)

        updated.cards.map { it.name } shouldBe listOf("C", "A")
        updated.total shouldBe 400.0
        updated.others.shouldBeNull()
    }

    @Test
    fun `adding a fifth card keeps top three by balance in the new order with others`() {
        val initial = state(cards = listOf(d, c, b, a), total = 1_000.0)
        val snapshot = WalletSnapshot(
            orderedIds = listOf(c.id, e.id, d.id, b.id, a.id),
            isOwnOrder = true,
            accounts = listOf(c, e, d, b, a),
            baseCurrency = "IDR",
            unfilled = emptySet(),
            isNewApp = false,
            ratedIds = setOf(a.id, b.id, c.id, d.id, e.id),
        )

        val updated = applyWalletSnapshot(initial, snapshot, today)

        updated.cards.map { it.name } shouldBe listOf("C", "E", "D")
        updated.others shouldBe OtherCards(300.0)
        updated.total shouldBe 1_500.0
    }

    @Test
    fun `past period only reorders without overwriting historical balances`() {
        val initial = state(
            cards = listOf(c, b, a),
            total = 123.0,
            others = OtherCards(50.0),
            period = KitPeriod.Month(YearMonth.of(2026, 10)),
        )
        val snapshot = WalletSnapshot(
            orderedIds = listOf(a.id, b.id, c.id),
            isOwnOrder = true,
            accounts = listOf(a.copy(balance = 999.0), b, c),
            baseCurrency = "IDR",
            unfilled = emptySet(),
            isNewApp = false,
            ratedIds = setOf(a.id, b.id, c.id),
        )

        val updated = applyWalletSnapshot(initial, snapshot, today)

        updated.cards.map { it.name } shouldBe listOf("A", "B", "C")
        updated.total shouldBe 123.0
        updated.others shouldBe OtherCards(50.0)
        updated.cards.first().balance shouldBe 100.0
    }

    @Test
    fun `stale balance snapshot only reorders and never overwrites newer Home balances`() {
        val initial = state(
            cards = listOf(c.copy(balance = 500.0), b.copy(balance = 250.0), a.copy(balance = 100.0)),
            total = 850.0,
        )
        val staleSnapshot = WalletSnapshot(
            orderedIds = listOf(a.id, c.id, b.id),
            isOwnOrder = true,
            accounts = listOf(a.copy(balance = 10.0), c.copy(balance = 30.0), b.copy(balance = 20.0)),
            baseCurrency = "IDR",
            unfilled = emptySet(),
            isNewApp = false,
            ratedIds = setOf(a.id, b.id, c.id),
            balancesSeq = 2L,
        )

        val updated = applyWalletSnapshot(initial, staleSnapshot, today, homeLoadSeq = 5L)

        updated.cards.map { it.name } shouldBe listOf("A", "C", "B")
        updated.cards.map { it.balance } shouldBe listOf(100.0, 500.0, 250.0)
        updated.total shouldBe 850.0
    }

    @Test
    fun `fresh snapshot updates individual card balances even when order and total stay the same`() {
        val initial = state(
            cards = listOf(c.copy(balance = 300.0), b.copy(balance = 200.0), a.copy(balance = 100.0)),
            total = 600.0,
        )
        val freshSnapshot = WalletSnapshot(
            orderedIds = listOf(c.id, b.id, a.id),
            isOwnOrder = true,
            accounts = listOf(c.copy(balance = 250.0), b.copy(balance = 250.0), a.copy(balance = 100.0)),
            baseCurrency = "IDR",
            unfilled = emptySet(),
            isNewApp = false,
            ratedIds = setOf(a.id, b.id, c.id),
            balancesSeq = 6L,
        )

        val updated = applyWalletSnapshot(initial, freshSnapshot, today, homeLoadSeq = 5L)

        updated.cards.map { it.balance } shouldBe listOf(250.0, 250.0, 100.0)
        updated.total shouldBe 600.0
    }
}
