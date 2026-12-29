package com.ivy.main

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.ivy.base.model.TransactionType
import com.ivy.data.model.LoanType
import com.ivy.legacy.data.model.InsightPage
import com.ivy.legacy.data.model.MainTab
import com.ivy.navigation.DayScreen
import com.ivy.navigation.AccountsScreen
import com.ivy.navigation.AllSchedulesScreen
import com.ivy.navigation.AppLockScreen
import com.ivy.navigation.AttributionsScreen
import com.ivy.navigation.AutoBackupScreen
import com.ivy.navigation.AboutScreen
import com.ivy.navigation.BalanceForecastScreen
import com.ivy.navigation.BudgetDetailsScreen
import com.ivy.navigation.BudgetScreen
import com.ivy.navigation.CategoriesScreen
import com.ivy.navigation.DisclaimerScreen
import com.ivy.navigation.EditAccountScreen
import com.ivy.navigation.EditCategoryScreen
import com.ivy.navigation.EditLoanRecordScreen
import com.ivy.navigation.EditLoanScreen
import com.ivy.navigation.EditPlannedScreen
import com.ivy.navigation.EditTemplateScreen
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.ExchangeRatesScreen
import com.ivy.navigation.FeaturesScreen
import com.ivy.navigation.ImportScreen
import com.ivy.navigation.LoanDetailsScreen
import com.ivy.navigation.LoansScreen
import com.ivy.navigation.MainScreen
import com.ivy.navigation.MonthSummaryScreen
import com.ivy.navigation.NewBudgetScreen
import com.ivy.navigation.NewSavingsGoalScreen
import com.ivy.navigation.NotificationsScreen
import com.ivy.navigation.OnboardingScreen
import com.ivy.navigation.PieChartStatisticScreen
import com.ivy.navigation.PaneRole
import com.ivy.navigation.panesOf
import com.ivy.navigation.PlannedPaymentsScreen
import com.ivy.navigation.SavingsGoalDetailsScreen
import com.ivy.navigation.SavingsGoalsScreen
import com.ivy.navigation.Screen
import com.ivy.navigation.SearchScreen
import com.ivy.navigation.SettingsScreen
import com.ivy.navigation.TemplatesScreen
import com.ivy.navigation.TransactionsScreen
import com.ivy.ui.R
import com.ivy.ui.kit.KitPlace
import com.ivy.ui.kit.KitRoot
import com.ivy.ui.kit.frame.KitDock
import com.ivy.ui.kit.frame.KitTab
import java.util.UUID

/** What floats above a screen: columns "Tab, bentuk" and "+" of 02-peta. */
@Suppress("DataClassDefaultValues", "DataClassTypedIDs")
@Immutable
data class Floating(
    val dock: KitDock,
    /** The tab that is lit. */
    val tab: KitTab? = null,
    /** Where a tap on the add button goes. Null: the page says it with PageAdd. */
    val add: Screen? = null,
    /** What TalkBack reads for the add button, null = "Catat pengeluaran". */
    @StringRes val addLabel: Int? = null,
    /** What the rows of the add menu start in. */
    val accountId: UUID? = null,
    val categoryId: UUID? = null,
) {
    companion object {
        val Nothing = Floating(KitDock.None)
    }
}

internal fun floatingOn(screen: Screen?, tab: MainTab): Floating = when (screen) {
    null -> Floating.Nothing
    MainScreen -> expenseButton(KitDock.Tabs, KitTab.entries[tab.ordinal])
    AccountsScreen -> dock(KitTab.Home, EditAccountScreen(null), R.string.k3_common_new_account)
    is TransactionsScreen -> onTransactions(screen)
    is PieChartStatisticScreen -> onAccountCategories(screen)
    SettingsScreen -> expenseButton(KitDock.Tabs, KitTab.More)
    PlannedPaymentsScreen -> dock(
        KitTab.More,
        EditPlannedScreen(null, TransactionType.EXPENSE),
        R.string.k3_common_new_subscription
    )

    BudgetScreen -> dock(KitTab.More, NewBudgetScreen, R.string.k3_common_new_budget)
    SavingsGoalsScreen -> dock(KitTab.More, NewSavingsGoalScreen, R.string.k3_common_new_goal)
    // The page opens the form for the side that it shows
    LoansScreen -> dock(KitTab.More, EditLoanScreen(LoanType.LEND), R.string.k3_common_new_debt)
    CategoriesScreen -> dock(
        KitTab.More,
        EditCategoryScreen(null, TransactionType.EXPENSE, null),
        R.string.k3_common_new_category
    )

    TemplatesScreen -> dock(KitTab.More, EditTemplateScreen(null, null), R.string.k3_common_new_template)
    // The add button opens a sheet of the page
    ExchangeRatesScreen -> dock(KitTab.More, null, R.string.k3_frame_add_currency)
    else -> Floating.Nothing
}

private fun dock(tab: KitTab, add: Screen?, @StringRes label: Int): Floating =
    Floating(KitDock.Tabs, tab, add, label)

private fun expenseButton(
    dock: KitDock,
    tab: KitTab,
    accountId: UUID? = null,
    categoryId: UUID? = null,
): Floating = Floating(
    dock = dock,
    tab = tab,
    add = EditTransactionScreen(null, TransactionType.EXPENSE, accountId, categoryId),
    accountId = accountId,
    categoryId = categoryId,
)

private fun TransactionsScreen.isOfCategory(): Boolean =
    categoryId != null || unspecifiedCategory == true || (accountId == null && transactionType != null)

private fun onTransactions(screen: TransactionsScreen): Floating {
    if (!screen.isOfCategory()) {
        return expenseButton(KitDock.AddOnly, KitTab.Home, screen.accountId)
    }
    // Without a category: an expense with none chosen
    val category = screen.categoryId.takeUnless { screen.unspecifiedCategory == true }
    val type = screen.transactionType ?: TransactionType.EXPENSE
    return Floating(
        dock = KitDock.AddOnly,
        tab = KitTab.More,
        add = EditTransactionScreen(null, type, categoryId = category),
        addLabel = labelOf(type),
        categoryId = category,
    )
}

private fun onAccountCategories(screen: PieChartStatisticScreen): Floating {
    val account = screen.accountList.singleOrNull()
    return Floating(
        dock = KitDock.AddOnly,
        tab = KitTab.Home,
        add = EditTransactionScreen(null, screen.type, accountId = account),
        addLabel = labelOf(screen.type),
        accountId = account,
    )
}

@StringRes
private fun labelOf(type: TransactionType): Int? = when (type) {
    TransactionType.INCOME -> R.string.k3_common_income
    TransactionType.TRANSFER -> R.string.k3_common_transfer
    TransactionType.EXPENSE -> null
}

/**
 * What floats in a wide window (07): the rail is there on every page but a full one, and its button does what "+" of
 * the topmost screen does that has one, dialogs not counted. [stack] goes from the bottom to the current screen.
 */
internal fun floatingOnRail(stack: List<Screen>, tab: MainTab, twoPane: Boolean = false): Floating {
    val pages = stack.filter { it.pane != PaneRole.Dialog }
    val shown = pages.lastOrNull() ?: stack.lastOrNull()
    if (shown == null || shown.pane == PaneRole.Full) return Floating.Nothing
    val source = pages.asReversed()
        .map { floatingOn(it, tab) }
        .firstOrNull { it.dock != KitDock.None }
        ?: expenseButton(KitDock.AddOnly, KitTab.More)
    val left = if (twoPane) panesOf(stack, twoPane = true).left ?: shown else shown
    val lit = if (left == MainScreen) KitTab.entries[tab.ordinal] else tabOf(left)
    // Templates are offered at the root of a tab
    val isRoot = source.dock == KitDock.Tabs && floatingOn(shown, tab) == source
    return source.copy(dock = if (isRoot) KitDock.Tabs else KitDock.AddOnly, tab = lit)
}

internal fun placeOn(screen: Screen, tab: MainTab, insight: InsightPage): KitPlace {
    if (screen == MainScreen) {
        val root = when (tab) {
            MainTab.HOME -> KitRoot.Home
            MainTab.ANALYSIS -> when (insight) {
                InsightPage.Categories -> KitRoot.Category
                InsightPage.Trends -> KitRoot.Trend
                InsightPage.Report -> KitRoot.Report
            }

            MainTab.MORE -> KitRoot.More
        }
        return KitPlace(root = root, dockTab = root.dockTab)
    }
    return KitPlace(root = null, dockTab = tabOf(screen).ordinal, rises = screen.rises)
}

/** Column "Tab" of 02-peta. */
private fun tabOf(screen: Screen): KitTab = when (screen) {
    MainScreen, AccountsScreen, is EditAccountScreen, is BalanceForecastScreen, is PieChartStatisticScreen,
    is MonthSummaryScreen, SearchScreen, is EditTransactionScreen, is OnboardingScreen,
    is DisclaimerScreen -> KitTab.Home

    is TransactionsScreen -> if (screen.isOfCategory()) KitTab.More else KitTab.Home

    PlannedPaymentsScreen, AllSchedulesScreen, is EditPlannedScreen, BudgetScreen, is BudgetDetailsScreen,
    NewBudgetScreen, SavingsGoalsScreen, is SavingsGoalDetailsScreen, NewSavingsGoalScreen, LoansScreen,
    is LoanDetailsScreen, is EditLoanScreen, is EditLoanRecordScreen, CategoriesScreen, is EditCategoryScreen,
    TemplatesScreen, is EditTemplateScreen, ExchangeRatesScreen, is ImportScreen, SettingsScreen,
    FeaturesScreen, NotificationsScreen, AutoBackupScreen, is AppLockScreen, AboutScreen,
    AttributionsScreen -> KitTab.More

    is DayScreen -> KitTab.Insight
}
