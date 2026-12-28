package com.ivy.transactions

import com.ivy.base.model.TransactionType
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.data.model.Expense
import com.ivy.data.model.TransactionId
import com.ivy.navigation.TransactionsScreen
import com.ivy.transactions.TransactionsFixture.account
import com.ivy.transactions.TransactionsFixture.accountId
import com.ivy.transactions.TransactionsFixture.accountScreen
import com.ivy.transactions.TransactionsFixture.categoryId
import com.ivy.transactions.TransactionsFixture.categoryScreen
import com.ivy.transactions.TransactionsFixture.data
import com.ivy.transactions.TransactionsFixture.history
import com.ivy.transactions.TransactionsFixture.month
import com.ivy.transactions.TransactionsFixture.row
import com.ivy.transactions.TransactionsFixture.state
import com.ivy.transactions.TransactionsFixture.unpaid
import com.ivy.ui.testing.kit.KitFixtureDomain
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.Test
import java.math.BigDecimal
import java.util.UUID
import com.ivy.base.legacy.Transaction as LegacyTransaction

class PageDataTest {

    @Test
    fun `the december of an account is the story of the design`() {
        val page = state(accountScreen("bca"))
        val content = checkNotNull(page.account)

        content.number shouldBe 8_465_500.0
        content.label shouldBe BalanceLabel.Balance
        content.income shouldBe 10_000_000.0
        content.expense shouldBe 5_398_500.0
        content.isCurrent shouldBe true
        content.hasNoTransactions shouldBe false
        page.history.first().total shouldBe 8_250_000.0
        page.late.shouldBeEmpty()
        page.next.size shouldBe 4
        page.isNextFoldable shouldBe true
    }

    @Test
    fun `a past month shows what the account had at its end`() {
        val page = state(accountScreen("bca"), period = month(2026, 11))
        val content = checkNotNull(page.account)

        content.number shouldBe 3_864_000.0
        content.label shouldBe BalanceLabel.EndOfMonth
        content.income shouldBe 6_000_000.0
        content.expense shouldBe 4_763_300.0
        content.balance shouldBe 8_465_500.0
        page.next.shouldBeEmpty()
        page.isNextFoldable shouldBe false
    }

    @Test
    fun `with another first day of the month the label names the day`() {
        val page = checkNotNull(data().page(accountScreen("bca"), month(2026, 11), startDay = 25))

        page.account?.label shouldBe BalanceLabel.EndOfDay
    }

    @Test
    fun `a month that did not start yet shows today and its bills`() {
        val page = state(accountScreen("bca"), period = month(2027, 1))

        page.account?.label shouldBe BalanceLabel.Today
        page.account?.number shouldBe 8_465_500.0
        page.isNextFoldable shouldBe false
    }

    @Test
    fun `another currency is shown as it is, with its value in the one of the app`() {
        val data = data(
            accounts = KitFixtureDomain.accounts() + TransactionsFixture.Jenius,
            transactions = history() + TransactionsFixture.jeniusRows(),
        )
        val page = state(accountScreen("jenius"), data)
        val content = checkNotNull(page.account)

        content.number shouldBe 1_347.51
        content.converted shouldBe (22_503_417.0 plusOrMinus 1.0)
        content.label shouldBe BalanceLabel.Foreign
        content.account.isInTotal shouldBe false
        content.account.currency shouldBe "USD"
        page.history.first().rows.single().amount shouldBe 2.99
    }

    @Test
    fun `an account without a balance shows what it spent`() {
        val bca = account("bca").id.value
        val page = state(accountScreen("bca"), data(unfilled = setOf(bca)))
        val content = checkNotNull(page.account)

        content.label shouldBe BalanceLabel.Spending
        content.number shouldBe 5_398_500.0 - TransfersFromBca
        content.isBalanceMissing shouldBe true
        content.isNewApp shouldBe true
        page.next.shouldBeEmpty()
    }

    @Test
    fun `without transfers as income and expense they are in neither number`() {
        val snack = history(listOf(row(23, "Snack", "makan", "bca", -10_000)))

        val rows = history() + unpaid() + snack

        val page = state(accountScreen("bca"), data(transactions = rows, countsTransfers = false))

        page.account?.income shouldBe 10_000_000.0
        page.account?.expense shouldBe 5_398_500.0 - TransfersFromBca + 10_000.0
        page.history.first().total shouldBe 9_990_000.0
    }

    @Test
    fun `the only account has nothing to transfer to`() {
        val bca = account("bca")

        state(accountScreen("bca"), data(accounts = listOf(bca))).account?.transferTo.shouldBeNull()
        state(accountScreen("bca")).account?.transferTo shouldNotBe null
    }

    @Test
    fun `unspecified of one account has its transactions, also of a deleted category`() {
        val gone = history(listOf(row(20, "Deleted category", "gone", "bca", -7_000)))
        val none = history(listOf(row(19, "None", "none", "bca", -5_000)))
        val other = history(listOf(row(18, "Other account", "none", "gopay", -3_000)))
        val screen = TransactionsScreen(
            unspecifiedCategory = true,
            accountIdFilterList = listOf(accountId("bca")),
        )

        val page = state(screen, data(transactions = gone + none + other))

        page.category?.kind shouldBe CategoryKind.Unspecified
        page.category?.total shouldBe 12_000.0
        page.history.flatMap { it.rows }.map { it.title } shouldBe listOf("Deleted category", "None")
    }

    @Test
    fun `unspecified of a report stays a category, also with its list given along`() {
        val screen = TransactionsScreen(
            unspecifiedCategory = true,
            transactions = listOf(mark(TransactionType.EXPENSE)),
        )

        state(screen).category?.kind shouldBe CategoryKind.Unspecified
    }

    @Test
    fun `a category of one account has only the rows and bills of that account`() {
        val everything = state(categoryScreen("hiburan"))
        val bcaOnly = state(
            categoryScreen("hiburan").copy(accountIdFilterList = listOf(accountId("bca")))
        )

        everything.next.map { it.account }.toSet() shouldBe setOf("GoPay", "BCA")
        bcaOnly.next.map { it.account }.toSet() shouldBe setOf("BCA")
        bcaOnly.history.flatMap { it.rows }.map { it.account }.toSet() shouldBe setOf("BCA")
    }

    @Test
    fun `an income category counts what came in less what went out`() {
        val rows = history(
            listOf(
                row(20, "Salary", "gaji", "bca", 100_000),
                row(19, "Returned", "gaji", "bca", -30_000),
            )
        )

        val page = state(categoryScreen("gaji"), data(transactions = rows))

        page.category?.type shouldBe TransactionType.INCOME
        page.category?.total shouldBe 70_000.0
        page.category?.income shouldBe 100_000.0
        page.category?.expense shouldBe 30_000.0
    }

    @Test
    fun `transfers of a chart are the ones of its direction and accounts`() {
        fun transfers(type: TransactionType, account: String): TransactionsState {
            val screen = TransactionsScreen(
                categoryId = UUID.randomUUID(),
                unspecifiedCategory = true,
                transactionType = type,
                accountIdFilterList = listOf(accountId(account)),
                // The charts only mark the screen with them
                transactions = listOf(mark(TransactionType.TRANSFER)),
            )
            return state(screen)
        }

        val out = transfers(TransactionType.EXPENSE, "bca")
        out.category?.kind shouldBe CategoryKind.Transfer
        out.category?.total shouldBe TransfersFromBca
        out.history.flatMap { it.rows }.size shouldBe 2

        transfers(TransactionType.INCOME, "bca").history.shouldBeEmpty()
        transfers(TransactionType.INCOME, "gopay").category?.total shouldBe 500_000.0
    }

    @Test
    fun `an opening balance is no row and no expense`() {
        val page = state(accountScreen("bca"), period = TransactionsFixture.month(2025, 1))

        page.history.shouldBeEmpty()
        page.account?.income shouldBe 0.0
        page.account?.expense shouldBe 0.0
    }

    @Test
    fun `a deleted account or category has no page`() {
        val data = data()

        data.page(TransactionsScreen(accountId = UUID.randomUUID()), TransactionsFixture.December, 1)
            .shouldBeNull()
        data.page(TransactionsScreen(categoryId = UUID.randomUUID()), TransactionsFixture.December, 1)
            .shouldBeNull()
    }

    @Test
    fun `a bill that is past its day is late`() {
        val bill = KitFixture.Bills.first { it.account == "bca" && !it.income }
        val late = TransactionsFixture.due(bill, KitFixture.dec(20)) as Expense
        val rows = history() + unpaid() + late.copy(id = TransactionId(UUID.randomUUID()))

        val page = state(accountScreen("bca"), data(transactions = rows))

        page.late.size shouldBe 1
        page.next.size shouldBe 4
    }

    /** A row of the old type, as the charts pass it. */
    private fun mark(type: TransactionType): LegacyTransaction = LegacyTransaction(
        accountId = accountId("bca"),
        type = type,
        amount = BigDecimal.ONE,
        categoryId = categoryId("makan"),
    )

    private companion object {
        const val TransfersFromBca = 2_250_000.0
    }
}
