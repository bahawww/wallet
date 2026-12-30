package com.ivy.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.ivy.base.model.TransactionType
import com.ivy.data.model.LoanType
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeSameInstanceAs
import java.util.UUID
import org.junit.Test

internal class Tracked : ViewModel() {
    var isEnded = false

    override fun onCleared() {
        isEnded = true
    }
}

class StackTest {
    private val navigation = Navigation()
    private val stores = ScreenStores()

    private val entry get() = checkNotNull(navigation.change.to)

    /** What NavigationRoot does with the stores when one screen follows another. */
    private fun step(go: () -> Unit) {
        val before = navigation.change.to
        go()
        stores.show(entry.id)
        if (before != null && before !== entry) stores.hide(before.id)
        stores.sweep(navigation.openIds())
    }

    private fun model(id: Int): Tracked = ViewModelProvider.create(
        store = stores.of(id),
        factory = ViewModelProvider.NewInstanceFactory(),
    )[Tracked::class]

    @Test
    fun `Beranda to Akun to one account and back, twenty times`() {
        val account = TransactionsScreen(accountId = UUID.randomUUID())
        step { navigation.navigateTo(MainScreen) }
        val main = entry

        repeat(20) {
            step { navigation.navigateTo(AccountsScreen) }
            val accounts = entry
            val accountsModel = model(accounts.id)

            step { navigation.navigateTo(account) }
            val accountModel = model(entry.id)
            accountsModel.isEnded shouldBe false

            step { navigation.back() }
            entry shouldBeSameInstanceAs accounts
            model(accounts.id) shouldBeSameInstanceAs accountsModel
            accountModel.isEnded shouldBe true

            step { navigation.back() }
            entry shouldBeSameInstanceAs main
            accountsModel.isEnded shouldBe true
            navigation.isAtRoot shouldBe true
        }
    }

    /** The gesture only looks: nothing changes until the finger lets go to go back. */
    @Test
    fun `a canceled back gesture leaves the stack as it was`() {
        navigation.navigateTo(MainScreen)
        navigation.navigateTo(AccountsScreen)
        val change = navigation.change

        val below = navigation.previous

        below?.screen shouldBe MainScreen
        navigation.previous shouldBeSameInstanceAs below
        navigation.change shouldBeSameInstanceAs change
    }

    @Test
    fun `back and forward again in the middle of the way keeps the screen below`() {
        step { navigation.navigateTo(MainScreen) }
        step { navigation.navigateTo(AccountsScreen) }
        val accounts = model(entry.id)
        step { navigation.navigateTo(SettingsScreen) }

        // The screen that leaves is still on the display when the next one opens
        val settings = entry
        navigation.back()
        stores.show(entry.id)
        navigation.navigateTo(SettingsScreen)
        stores.sweep(navigation.openIds())

        entry.id shouldBe settings.id + 1
        accounts.isEnded shouldBe false
        navigation.back() shouldBe true
        navigation.currentScreen shouldBe AccountsScreen
    }

    @Test
    fun `a viewModel ends only when its screen left the stack and the display`() {
        step { navigation.navigateTo(MainScreen) }
        step { navigation.navigateTo(TemplatesScreen) }
        val templates = entry
        val model = model(templates.id)

        navigation.back()
        stores.sweep(navigation.openIds()) shouldBe emptyList()
        model.isEnded shouldBe false

        stores.hide(templates.id)
        stores.sweep(navigation.openIds()) shouldContainExactly listOf(templates.id)
        model.isEnded shouldBe true
    }

    @Test
    fun `the result is read once and the next step drops it`() {
        navigation.navigateTo(MainScreen)
        navigation.navigateTo(TemplatesScreen)

        navigation.back(result = "picked")
        navigation.takeResult() shouldBe "picked"
        navigation.takeResult() shouldBe null

        navigation.navigateTo(TemplatesScreen)
        navigation.back(result = "picked")
        navigation.navigateTo(AboutScreen)
        navigation.takeResult() shouldBe null
    }

    @Test
    fun `forgotten screens are not on the way back`() {
        val account = TransactionsScreen(accountId = UUID.randomUUID())
        step { navigation.navigateTo(MainScreen) }
        step { navigation.navigateTo(account) }
        val forgotten = model(entry.id)
        step { navigation.navigateTo(EditAccountScreen(account.accountId)) }

        navigation.forget { it == account }
        step { navigation.back() }

        navigation.currentScreen shouldBe MainScreen
        forgotten.isEnded shouldBe true
        navigation.isAtRoot shouldBe true
    }

    @Test
    fun `backTo goes down to the screen and drops what is asked`() {
        val loan = LoanDetailsScreen(UUID.randomUUID())
        navigation.navigateTo(MainScreen)
        navigation.navigateTo(LoansScreen)
        navigation.navigateTo(loan)
        navigation.navigateTo(EditLoanScreen(LoanType.LEND))

        navigation.backTo(LoansScreen) { it == loan }

        navigation.currentScreen shouldBe LoansScreen
        navigation.change.upper?.screen shouldBe EditLoanScreen(LoanType.LEND)
        navigation.back() shouldBe true
        navigation.currentScreen shouldBe MainScreen
    }

    @Test
    fun `backTo a screen that was not below still comes as a step back`() {
        navigation.navigateTo(MainScreen)
        navigation.navigateTo(EditTransactionScreen(null, TransactionType.EXPENSE))

        navigation.backTo(LoansScreen)

        navigation.currentScreen shouldBe LoansScreen
        navigation.change.upper?.screen shouldBe EditTransactionScreen(null, TransactionType.EXPENSE)
        navigation.back() shouldBe true
        navigation.currentScreen shouldBe MainScreen
        navigation.change.upper?.screen shouldBe LoansScreen
        navigation.back() shouldBe false
    }

    @Test
    fun `the key that flies to a screen`() {
        val id = UUID.randomUUID()

        flyKeyOf(TransactionsScreen(accountId = id)) shouldBe "cd-$id"
        flyKeyOf(EditTransactionScreen(id, TransactionType.EXPENSE)) shouldBe "tx-$id"
        flyKeyOf(EditTransactionScreen(null, TransactionType.EXPENSE)) shouldBe null
        flyKeyOf(TransactionsScreen(unspecifiedCategory = true)) shouldBe "kt-none"
        matchesFlyKey(checkNotNull(flyKeyOf(AccountsScreen)))("cd-$id") shouldBe true
        matchesFlyKey("cal")("cal-1") shouldBe false
    }

    @Test
    fun `row fly keys only fly when one page is the detail of that exact item`() {
        val accountId = UUID.randomUUID()
        val txId = UUID.randomUUID()
        val otherTxId = UUID.randomUUID()
        val ruleId = UUID.randomUUID()
        val otherRuleId = UUID.randomUUID()

        val home = ScreenEntry(MainScreen, depth = 1, id = 1)
        val account = ScreenEntry(TransactionsScreen(accountId = accountId), depth = 2, id = 2)
        val search = ScreenEntry(SearchScreen, depth = 2, id = 3)
        val category = ScreenEntry(TransactionsScreen(categoryId = UUID.randomUUID()), depth = 2, id = 4)
        val subs = ScreenEntry(PlannedPaymentsScreen, depth = 2, id = 5)
        val txDetail = ScreenEntry(EditTransactionScreen(txId, TransactionType.EXPENSE), depth = 3, id = 6)
        val subDetail = ScreenEntry(EditPlannedScreen(ruleId, TransactionType.EXPENSE), depth = 3, id = 7)
        val newTx = ScreenEntry(EditTransactionScreen(null, TransactionType.EXPENSE), depth = 3, id = 8)

        // List -> list and list <- list: row keys never fly; card/hero/calendar/category keys stay allowed
        for (deeper in listOf(account, search, category, subs, newTx)) {
            val forwardKey = activeFlyKey(home, deeper, ScreenChange(home, deeper))
            val backKey = activeFlyKey(deeper, home, ScreenChange(deeper, home))
            backKey shouldBe forwardKey
            isFlyKeyAllowed("tx-$txId", forwardKey) shouldBe false
            isFlyKeyAllowed("sub-$ruleId", forwardKey) shouldBe false
            isFlyKeyAllowed("cd-$accountId", forwardKey) shouldBe true
            isFlyKeyAllowed("hd-Total-IDR-100.0", forwardKey) shouldBe true
            isFlyKeyAllowed("cal", forwardKey) shouldBe true
            isFlyKeyAllowed("kt-none", forwardKey) shouldBe true
        }

        // List -> tx detail and back: only that tx flies
        val txForward = activeFlyKey(account, txDetail, ScreenChange(account, txDetail))
        val txBack = activeFlyKey(txDetail, account, ScreenChange(txDetail, account))
        txForward shouldBe "tx-$txId"
        txBack shouldBe "tx-$txId"
        isFlyKeyAllowed("tx-$txId", txForward) shouldBe true
        isFlyKeyAllowed("tx-$otherTxId", txForward) shouldBe false
        isFlyKeyAllowed("sub-$ruleId", txForward) shouldBe false

        // List -> sub detail and back: only that sub flies
        val subForward = activeFlyKey(subs, subDetail, ScreenChange(subs, subDetail))
        val subBack = activeFlyKey(subDetail, subs, ScreenChange(subDetail, subs))
        subForward shouldBe "sub-$ruleId"
        subBack shouldBe "sub-$ruleId"
        isFlyKeyAllowed("sub-$ruleId", subForward) shouldBe true
        isFlyKeyAllowed("sub-$otherRuleId", subForward) shouldBe false
        isFlyKeyAllowed("tx-$txId", subForward) shouldBe false

        // Before SeekableTransitionState updates (current === target), falls back to navigation.change
        activeFlyKey(account, account, ScreenChange(account, txDetail)) shouldBe "tx-$txId"
        // Settled with no change: row keys stay disallowed
        activeFlyKey(home, home, ScreenChange(null, home)) shouldBe null
    }
}
