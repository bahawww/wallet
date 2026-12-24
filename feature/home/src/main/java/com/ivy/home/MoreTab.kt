package com.ivy.home

import androidx.annotation.DrawableRes
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ivy.base.legacy.Theme
import com.ivy.base.model.TransactionType
import com.ivy.design.system.FitAmountText
import com.ivy.home.Constants.SWIPE_HORIZONTAL_THRESHOLD
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.data.model.MainTab
import com.ivy.legacy.ivyWalletCtx
import com.ivy.legacy.ui.component.ThemePicker
import com.ivy.legacy.utils.format
import com.ivy.legacy.utils.horizontalSwipeListener
import com.ivy.legacy.utils.rememberSwipeListenerState
import com.ivy.navigation.BudgetScreen
import com.ivy.navigation.CategoriesScreen
import com.ivy.navigation.ExchangeRatesScreen
import com.ivy.navigation.ImportScreen
import com.ivy.navigation.LoansScreen
import com.ivy.navigation.PieChartStatisticScreen
import com.ivy.navigation.PlannedPaymentsScreen
import com.ivy.navigation.ReportScreen
import com.ivy.navigation.SavingsGoalsScreen
import com.ivy.navigation.Screen
import com.ivy.navigation.SettingsScreen
import com.ivy.navigation.TemplatesScreen
import com.ivy.navigation.TrendsScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.component.GroupTitle
import com.ivy.ui.component.GroupedListArrangement
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.component.ShapedIcon
import com.ivy.ui.component.pressMorphShape
import com.ivy.ui.rememberScrollPositionState
import com.ivy.wallet.ui.theme.components.BufferBattery
import com.ivy.wallet.ui.theme.modal.BufferModal
import com.ivy.wallet.ui.theme.modal.BufferModalData

@Composable
fun BoxWithConstraintsScope.MoreTab() {
    val viewModel: HomeViewModel = screenScopedViewModel()
    MoreUi(viewModel.uiState(), viewModel::onEvent)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BoxWithConstraintsScope.MoreUi(
    uiState: HomeState,
    onEvent: (HomeEvent) -> Unit,
) {
    val ivyContext = ivyWalletCtx()
    val currency = uiState.baseData.baseCurrency
    val balance = uiState.balance.toDouble()
    val buffer = uiState.buffer.amount.toDouble()
    var bufferModalData: BufferModalData? by remember { mutableStateOf(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(
                WindowInsets.systemBars.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)
            )
            .horizontalSwipeListener(
                sensitivity = SWIPE_HORIZONTAL_THRESHOLD,
                state = rememberSwipeListenerState(),
                onSwipeLeft = { ivyContext.selectMainTab(MainTab.HOME) },
                onSwipeRight = { ivyContext.selectMainTab(MainTab.ACCOUNTS) }
            )
            .verticalScroll(rememberScrollPositionState(key = "more"))
            // The main screen draws its navigation bar over the bottom of this list
            .padding(start = 16.dp, end = 16.dp, bottom = 160.dp)
    ) {
        Row(
            modifier = Modifier.heightIn(min = 64.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                modifier = Modifier.padding(start = 8.dp),
                text = stringResource(R.string.more),
                style = MaterialTheme.typography.headlineSmallEmphasized
            )
        }

        SavingsGoal(
            buffer = buffer,
            currency = currency,
            balance = balance,
            hideBalance = uiState.hideBalance,
            onClick = {
                bufferModalData = BufferModalData(
                    balance = balance,
                    currency = currency,
                    buffer = buffer
                )
            }
        )

        LinkGroup(
            title = stringResource(R.string.plan),
            links = listOf(
                Link(R.string.budgets, R.drawable.home_more_menu_budgets, BudgetScreen),
                Link(
                    R.string.planned_payments,
                    R.drawable.home_more_menu_planned_payments,
                    PlannedPaymentsScreen
                ),
                Link(R.string.loans, R.drawable.home_more_menu_loans, LoansScreen),
                Link(R.string.savings_goal, R.drawable.ic_custom_safe_s, SavingsGoalsScreen),
                Link(R.string.templates, R.drawable.ic_vue_edu_bookmark, TemplatesScreen),
            )
        )
        LinkGroup(
            title = stringResource(R.string.insights),
            links = listOf(
                Link(R.string.trends, R.drawable.ic_vue_chart_trend_up, TrendsScreen),
                Link(R.string.reports, R.drawable.home_more_menu_reports, ReportScreen),
                Link(
                    R.string.expenses,
                    R.drawable.ic_expense,
                    PieChartStatisticScreen(type = TransactionType.EXPENSE)
                ),
                Link(
                    R.string.income,
                    R.drawable.ic_income,
                    PieChartStatisticScreen(type = TransactionType.INCOME)
                ),
            )
        )
        LinkGroup(
            title = stringResource(R.string.organize),
            links = listOf(
                Link(R.string.categories, R.drawable.home_more_menu_categories, CategoriesScreen),
                Link(R.string.exchange_rates, R.drawable.ic_currency, ExchangeRatesScreen),
                Link(
                    R.string.import_data,
                    R.drawable.ic_import,
                    ImportScreen(launchedFromOnboarding = false)
                ),
                Link(R.string.settings, R.drawable.home_more_menu_settings, SettingsScreen),
            )
        )

        GroupTitle(stringResource(R.string.appearance))
        ThemePicker(
            theme = uiState.theme,
            amoledDark = uiState.amoledDark,
            onSelect = { onEvent(HomeEvent.SetTheme(it)) },
            onAmoledDarkChange = { onEvent(HomeEvent.SetAmoledDark(it)) },
        )
    }

    BufferModal(
        modal = bufferModalData,
        hideBalance = uiState.hideBalance,
        dismiss = { bufferModalData = null },
        onBufferChanged = { onEvent(HomeEvent.SetBuffer(it)) }
    )
}

private class Link(
    val label: Int,
    @DrawableRes val icon: Int,
    val screen: Screen,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LinkGroup(
    title: String,
    links: List<Link>,
) {
    val nav = navigation()
    GroupTitle(title)
    Column(verticalArrangement = GroupedListArrangement) {
        links.forEachIndexed { index, link ->
            GroupedListItem(
                index = index,
                count = links.size,
                onClick = { nav.navigateTo(link.screen) },
                leading = { ShapedIcon(link.icon) }
            ) {
                Text(
                    text = stringResource(link.label),
                    style = MaterialTheme.typography.bodyLargeEmphasized
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SavingsGoal(
    buffer: Double,
    currency: String,
    balance: Double,
    hideBalance: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("savings_goal_row"),
        shape = pressMorphShape(interactionSource, resting = 28.dp, pressed = 16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        interactionSource = interactionSource,
        onClick = onClick
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            Text(
                text = stringResource(R.string.reserve_balance),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FitAmountText(
                text = "${buffer.format(currency)} $currency",
                style = MaterialTheme.typography.headlineMediumEmphasized
            )
            // The rest is computed from the balance
            if (!hideBalance) {
                BufferBattery(
                    buffer = buffer,
                    currency = currency,
                    balance = balance
                )
            }
        }
    }
}

/** For screenshot testing */
@Composable
fun MoreTabUiTest(isDark: Boolean) {
    IvyWalletPreview(if (isDark) Theme.DARK else Theme.LIGHT) {
        MoreUi(uiState = previewHomeState(), onEvent = {})
    }
}
