package com.ivy.navigation

import com.ivy.base.model.TransactionType
import io.kotest.matchers.shouldBe
import java.util.UUID
import org.junit.Test

class PanesTest {
    private val meal = EditTransactionScreen(UUID(0, 1), TransactionType.EXPENSE)
    private val coffee = EditTransactionScreen(UUID(0, 2), TransactionType.EXPENSE)
    private val account = TransactionsScreen(accountId = UUID(0, 3))
    private val form = EditTransactionScreen(null, TransactionType.EXPENSE)

    @Test
    fun `a tab root shows its default on the right`() {
        val panes = panesOf(listOf(MainScreen), twoPane = true, default = meal)

        panes.left shouldBe MainScreen
        panes.right shouldBe meal
        panes.rightIsDefault shouldBe true
        panes.empty shouldBe false
    }

    @Test
    fun `a tab root without a default is empty on the right`() {
        val panes = panesOf(listOf(MainScreen), twoPane = true, default = null)

        panes.left shouldBe MainScreen
        panes.right shouldBe null
        panes.empty shouldBe true
    }

    @Test
    fun `a detail sits beside the nearest list`() {
        val panes = panesOf(listOf(MainScreen, meal), twoPane = true)

        panes.left shouldBe MainScreen
        panes.right shouldBe meal
        panes.rightHasBack shouldBe false
    }

    @Test
    fun `a list on top sits beside the list below it`() {
        val panes = panesOf(listOf(MainScreen, AccountsScreen), twoPane = true)

        panes.left shouldBe MainScreen
        panes.right shouldBe AccountsScreen
    }

    @Test
    fun `a detail of a detail keeps the list and shows a back arrow`() {
        val panes = panesOf(listOf(MainScreen, account, meal), twoPane = true)

        panes.left shouldBe MainScreen
        panes.right shouldBe meal
        panes.rightHasBack shouldBe true
    }

    @Test
    fun `dialogs stay above the panes of the pages below them`() {
        val panes = panesOf(listOf(MainScreen, meal, form), twoPane = true)

        panes.left shouldBe MainScreen
        panes.right shouldBe meal
        panes.dialogs shouldBe listOf(form)
    }

    @Test
    fun `a full screen takes the window`() {
        val panes = panesOf(listOf(OnboardingScreen()), twoPane = true)

        panes.full shouldBe OnboardingScreen()
        panes.left shouldBe null
    }

    @Test
    fun `a page without a list asks for the tab root`() {
        val panes = panesOf(listOf(account), twoPane = true)

        panes.needsRoot shouldBe true
        panes.right shouldBe account
    }

    @Test
    fun `import from the intro stays one pane`() {
        val panes = panesOf(
            listOf(OnboardingScreen(), ImportScreen(launchedFromOnboarding = true)),
            twoPane = true,
        )

        panes.full shouldBe ImportScreen(launchedFromOnboarding = true)
        panes.needsRoot shouldBe false
    }

    @Test
    fun `one pane shows only the top page`() {
        val panes = panesOf(listOf(MainScreen, meal), twoPane = false)

        panes.left shouldBe meal
        panes.right shouldBe null
    }

    @Test
    fun `a tap on the left drops what was above the list`() {
        val navigation = Navigation()
        navigation.twoPane = true
        navigation.navigateTo(MainScreen)
        navigation.paneDefault = meal
        navigation.rememberDefault(meal)
        navigation.touchSide = PaneSide.Left
        navigation.navigateTo(coffee)

        navigation.stack shouldBe listOf(MainScreen, coffee)
        navigation.back() shouldBe true
        navigation.currentScreen shouldBe MainScreen
    }

    @Test
    fun `a tap on the left replaces a list on the right`() {
        val navigation = Navigation()
        navigation.twoPane = true
        navigation.navigateTo(MainScreen)
        navigation.touchSide = PaneSide.Left
        navigation.navigateTo(AccountsScreen)
        navigation.touchSide = PaneSide.Left
        navigation.navigateTo(BudgetScreen)

        navigation.stack shouldBe listOf(MainScreen, BudgetScreen)
        panesOf(navigation.stack, twoPane = true).left shouldBe MainScreen
    }

    @Test
    fun `three taps on the left, then one back, return to the list`() {
        val lunch = EditTransactionScreen(UUID(0, 4), TransactionType.EXPENSE)
        val navigation = Navigation()
        navigation.twoPane = true
        navigation.navigateTo(MainScreen)
        navigation.paneDefault = meal
        navigation.rememberDefault(meal)
        navigation.touchSide = PaneSide.Left
        navigation.navigateTo(meal)
        navigation.touchSide = PaneSide.Left
        navigation.navigateTo(coffee)
        navigation.touchSide = PaneSide.Left
        navigation.navigateTo(lunch)

        navigation.stack shouldBe listOf(MainScreen, lunch)
        navigation.back() shouldBe true
        navigation.currentScreen shouldBe MainScreen
        navigation.stack shouldBe listOf(MainScreen)
    }

    @Test
    fun `a discarded form leaves the detail on the right`() {
        val navigation = Navigation()
        navigation.twoPane = true
        navigation.navigateTo(MainScreen)
        navigation.touchSide = PaneSide.Left
        navigation.navigateTo(meal)
        navigation.navigateTo(form)

        navigation.stack shouldBe listOf(MainScreen, meal, form)
        navigation.back() shouldBe true
        navigation.stack shouldBe listOf(MainScreen, meal)
        panesOf(navigation.stack, twoPane = true).right shouldBe meal
    }

    @Test
    fun `accounts, BCA, and back twenty times stay on accounts`() {
        val navigation = Navigation()
        navigation.twoPane = true
        navigation.navigateTo(MainScreen)
        navigation.touchSide = PaneSide.Right
        navigation.navigateTo(AccountsScreen)
        repeat(20) {
            navigation.touchSide = PaneSide.Right
            navigation.navigateTo(account)
            navigation.back() shouldBe true
            navigation.stack shouldBe listOf(MainScreen, AccountsScreen)
        }
        panesOf(navigation.stack, twoPane = true).right shouldBe AccountsScreen
    }

    @Test
    fun `a tap on the right stacks, and the default becomes the same opening`() {
        val navigation = Navigation()
        navigation.twoPane = true
        navigation.navigateTo(MainScreen)
        navigation.paneDefault = meal
        navigation.rememberDefault(meal)
        val kept = navigation.defaultEntry
        navigation.touchSide = PaneSide.Right
        navigation.navigateTo(coffee)

        navigation.stack shouldBe listOf(MainScreen, meal, coffee)
        navigation.entries[1] shouldBe kept
    }
}
