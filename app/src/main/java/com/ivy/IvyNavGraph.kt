package com.ivy

import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.runtime.Composable
import com.ivy.accounts.AccountsScreenImpl
import com.ivy.accounts.BalanceForecastScreenImpl
import com.ivy.accounts.EditAccountScreenImpl
import com.ivy.attributions.AttributionsScreenImpl
import com.ivy.budgets.BudgetDetailsScreenImpl
import com.ivy.budgets.BudgetScreen
import com.ivy.budgets.NewBudgetScreenImpl
import com.ivy.categories.CategoriesScreen
import com.ivy.categories.EditCategoryScreenImpl
import com.ivy.disclaimer.DisclaimerScreenImpl
import com.ivy.exchangerates.ExchangeRatesScreen
import com.ivy.features.FeaturesScreenImpl
import com.ivy.importdata.csvimport.ImportCSVScreen
import com.ivy.loans.edit.EditLoanRecordScreenImpl
import com.ivy.loans.edit.EditLoanScreenImpl
import com.ivy.loans.loan.LoansScreen
import com.ivy.loans.loandetails.LoanDetailsScreen
import com.ivy.main.MainScreen
import com.ivy.navigation.AboutScreen
import com.ivy.navigation.AccountsScreen
import com.ivy.navigation.AllSchedulesScreen
import com.ivy.navigation.AppLockScreen
import com.ivy.navigation.AttributionsScreen
import com.ivy.navigation.AutoBackupScreen
import com.ivy.navigation.BalanceForecastScreen
import com.ivy.navigation.BudgetDetailsScreen
import com.ivy.navigation.BudgetScreen
import com.ivy.navigation.CategoriesScreen
import com.ivy.navigation.DayScreen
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
import com.ivy.navigation.PlannedPaymentsScreen
import com.ivy.navigation.SavingsGoalDetailsScreen
import com.ivy.navigation.SavingsGoalsScreen
import com.ivy.navigation.Screen
import com.ivy.navigation.SearchScreen
import com.ivy.navigation.SettingsScreen
import com.ivy.navigation.TemplatesScreen
import com.ivy.navigation.TransactionsScreen
import com.ivy.onboarding.OnboardingScreen
import com.ivy.piechart.PieChartStatisticScreen
import com.ivy.planned.edit.EditPlannedScreen
import com.ivy.planned.list.PlannedPaymentsScreen
import com.ivy.planned.schedules.AllSchedulesScreenImpl
import com.ivy.savingsgoals.NewSavingsGoalScreenImpl
import com.ivy.savingsgoals.SavingsGoalDetailsScreenImpl
import com.ivy.savingsgoals.SavingsGoalsScreen
import com.ivy.search.SearchScreen
import com.ivy.settings.SettingsScreen
import com.ivy.settings.about.AboutScreenImpl
import com.ivy.settings.backup.AutoBackupScreenImpl
import com.ivy.settings.notifications.NotificationsScreenImpl
import com.ivy.templates.EditTemplateScreenImpl
import com.ivy.templates.TemplatesScreenImpl
import com.ivy.transaction.EditTransactionScreen
import com.ivy.transactions.TransactionsScreen
import com.ivy.trends.MonthSummaryScreenImpl
import com.ivy.wallet.ui.applocked.AppLockScreenImpl

@ExperimentalFoundationApi
@ExperimentalAnimationApi
@Composable
@Suppress("CyclomaticComplexMethod", "FunctionNaming")
fun BoxWithConstraintsScope.IvyNavGraph(screen: Screen?) {
    when (screen) {
        null -> {
            // show nothing
        }

        is MainScreen -> MainScreen(screen = screen)
        is OnboardingScreen -> OnboardingScreen(screen = screen)
        is ExchangeRatesScreen -> ExchangeRatesScreen()
        is EditTransactionScreen -> EditTransactionScreen(screen = screen)
        is TransactionsScreen -> TransactionsScreen(screen = screen)
        is PieChartStatisticScreen -> PieChartStatisticScreen(screen = screen)
        is CategoriesScreen -> CategoriesScreen(screen = screen)
        is SettingsScreen -> SettingsScreen()
        is PlannedPaymentsScreen -> PlannedPaymentsScreen(screen = screen)
        is EditPlannedScreen -> EditPlannedScreen(screen = screen)
        is AccountsScreen -> AccountsScreenImpl()
        is ImportScreen -> ImportCSVScreen(screen = screen)
        is BudgetScreen -> BudgetScreen(screen = screen)
        is SavingsGoalsScreen -> SavingsGoalsScreen(screen = screen)
        is LoansScreen -> LoansScreen(screen = screen)
        is LoanDetailsScreen -> LoanDetailsScreen(screen = screen)
        is SearchScreen -> SearchScreen(screen = screen)
        TemplatesScreen -> TemplatesScreenImpl()
        FeaturesScreen -> FeaturesScreenImpl()
        AttributionsScreen -> AttributionsScreenImpl()
        is DisclaimerScreen -> DisclaimerScreenImpl(screen = screen)
        is EditAccountScreen -> EditAccountScreenImpl(screen = screen)
        is BalanceForecastScreen -> BalanceForecastScreenImpl(screen = screen)
        is MonthSummaryScreen -> MonthSummaryScreenImpl(screen = screen)
        AllSchedulesScreen -> AllSchedulesScreenImpl()
        is BudgetDetailsScreen -> BudgetDetailsScreenImpl(screen = screen)
        NewBudgetScreen -> NewBudgetScreenImpl()
        is SavingsGoalDetailsScreen -> SavingsGoalDetailsScreenImpl(screen = screen)
        NewSavingsGoalScreen -> NewSavingsGoalScreenImpl()
        is EditLoanScreen -> EditLoanScreenImpl(screen = screen)
        is EditLoanRecordScreen -> EditLoanRecordScreenImpl(screen = screen)
        is EditCategoryScreen -> EditCategoryScreenImpl(screen = screen)
        is EditTemplateScreen -> EditTemplateScreenImpl(screen = screen)
        NotificationsScreen -> NotificationsScreenImpl()
        AutoBackupScreen -> AutoBackupScreenImpl()
        AboutScreen -> AboutScreenImpl()
        // Only the right pane of a tablet opens it, which comes with the two panes
        is DayScreen -> Unit
        is AppLockScreen -> AppLockScreenImpl(screen = screen)
    }
}
