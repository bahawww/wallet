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
    fun `a 2_0 modal keeps the app from being at its root`() {
        navigation.navigateTo(MainScreen)
        @Suppress("DEPRECATION")
        val modal = Navigation.ModalBackHandler(UUID.randomUUID()) { true }

        @Suppress("DEPRECATION")
        navigation.modalBackHandling.add(modal)
        navigation.isAtRoot shouldBe false

        @Suppress("DEPRECATION")
        navigation.modalBackHandling.remove(modal)
        navigation.isAtRoot shouldBe true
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
}
