package com.ivy.settings

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ivy.base.legacy.Theme
import com.ivy.legacy.IvyWalletPreview
import com.ivy.navigation.BudgetScreen
import com.ivy.navigation.CategoriesScreen
import com.ivy.navigation.ExchangeRatesScreen
import com.ivy.navigation.ImportScreen
import com.ivy.navigation.LoansScreen
import com.ivy.navigation.PlannedPaymentsScreen
import com.ivy.navigation.SavingsGoalsScreen
import com.ivy.navigation.Screen
import com.ivy.navigation.SettingsScreen
import com.ivy.navigation.TemplatesScreen
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.ui.component.GroupTitle
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.component.TabBottomSpace
import com.ivy.ui.component.TabScaffold
import com.ivy.ui.component.isScrolledPast
import com.ivy.ui.rememberScrollPositionState

@Composable
fun BoxWithConstraintsScope.MoreTab() {
    MoreUi()
}

@Composable
private fun MoreUi() {
    val scroll = rememberScrollPositionState(key = "more")
    TabScaffold(
        title = stringResource(R.string.more),
        isScrolled = scroll.isScrolledPast()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(innerPadding)
                .padding(start = 16.dp, end = 16.dp, bottom = TabBottomSpace)
                .navigationBarsPadding()
        ) {
            LinkGroup(
                stringResource(R.string.plan),
                Link(R.string.budgets, R.drawable.home_more_menu_budgets, BudgetScreen),
                Link(
                    R.string.planned_payments,
                    R.drawable.ic_planned_payments,
                    PlannedPaymentsScreen
                ),
                Link(R.string.loans, R.drawable.home_more_menu_loans, LoansScreen),
                Link(R.string.savings_goal, com.ivy.settings.R.drawable.ic_more_savings, SavingsGoalsScreen),
                Link(R.string.templates, R.drawable.ic_line_bookmark, TemplatesScreen),
                titleModifier = Modifier.firstGroupTitle(),
            )
            LinkGroup(
                stringResource(R.string.organize),
                Link(R.string.categories, R.drawable.home_more_menu_categories, CategoriesScreen),
                Link(R.string.exchange_rates, R.drawable.ic_currency, ExchangeRatesScreen),
                Link(
                    R.string.import_data,
                    R.drawable.ic_import,
                    ImportScreen(launchedFromOnboarding = false)
                ),
                Link(R.string.settings, R.drawable.home_more_menu_settings, SettingsScreen),
            )
        }
    }
}

private class Link(
    val label: Int,
    @DrawableRes val icon: Int,
    val screen: Screen,
)

@Composable
private fun LinkGroup(title: String, vararg links: Link, titleModifier: Modifier = Modifier) {
    val nav = navigation()
    GroupTitle(title, titleModifier)
    links.forEachIndexed { index, link ->
        GroupedListItem(
            index = index,
            count = links.size,
            onClick = { nav.navigateTo(link.screen) },
            leading = { MenuIcon(link.icon) }
        ) {
            Text(text = stringResource(link.label))
        }
    }
}

/** For screenshot testing */
@Composable
fun MoreTabUiTest(isDark: Boolean) {
    IvyWalletPreview(if (isDark) Theme.DARK else Theme.LIGHT) {
        MoreUi()
    }
}
