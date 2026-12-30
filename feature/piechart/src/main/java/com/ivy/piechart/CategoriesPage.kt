package com.ivy.piechart

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ivy.base.model.TransactionType
import com.ivy.legacy.ui.kit.toKit
import com.ivy.legacy.ui.kit.toTimePeriod
import com.ivy.legacy.utils.onScreenStart
import com.ivy.navigation.PaneDefault
import com.ivy.navigation.PieChartStatisticScreen
import com.ivy.navigation.Screen
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.ui.kit.filter.InsightActions
import com.ivy.ui.kit.insightEnter
import com.ivy.ui.kit.frame.BarIcon
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.input.PeriodSheet
import com.ivy.ui.kit.input.periodName
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.model.KitPeriod

/** One instance, so that the page keeps what it shows while another tab is open. */
private val AllAccounts = PieChartStatisticScreen(type = TransactionType.EXPENSE)

/** The first page of Insight: how the money of a period is spread over the categories. */
@Composable
fun BoxWithConstraintsScope.CategoriesPage(
    pages: @Composable () -> Unit,
    actions: InsightActions = InsightActions(),
) {
    val viewModel = categoriesViewModel(key = "Categories page", screen = AllAccounts)
    val navigation = navigation()
    val state = viewModel.uiState()
    val first = state.data?.lines?.firstOrNull()
    PaneDefault(
        screen = first?.let { categoryScreen(it.item, state.type, state.data?.accountIds.orEmpty()) },
        emptyIcon = when {
            state.data == null && !state.isFailed -> null
            first == null -> R.drawable.kit_category
            else -> null
        },
    )
    CategoriesUi(
        state = state,
        onEvent = viewModel::onEvent,
        onOpen = navigation::navigateTo,
        actions = actions,
        pages = pages
    )
}

/**
 * The view models of these screens live in the activity. Under one [key] the page of the tab would show
 * the amounts of one account while the screen of that account goes back.
 */
@Composable
internal fun categoriesViewModel(key: String, screen: PieChartStatisticScreen): CategoriesPageViewModel {
    val model: CategoriesPageViewModel = viewModel(key = key)
    val viewModel = remember(model, screen) { model.apply { open(screen) } }
    onScreenStart {
        viewModel.onEvent(CategoriesPageEvent.OnStart(screen))
    }
    return viewModel
}

/** With [pages], the choice between the pages of Insight, it is one of them. Without, it is a screen. */
@Composable
fun CategoriesUi(
    state: CategoriesPageState,
    onEvent: (CategoriesPageEvent) -> Unit,
    onOpen: (Screen) -> Unit,
    modifier: Modifier = Modifier,
    actions: InsightActions = InsightActions(),
    pages: (@Composable () -> Unit)? = null,
    onBack: () -> Unit = {},
) {
    var isPickingPeriod by remember { mutableStateOf(false) }
    val period = state.period.toKit(state.startDay)
    val content = CategoriesContentActions(onEvent, onOpen, actions, isAccountPage = pages == null)

    KitPage(
        bar = {
            CategoriesBar(
                state = state,
                content = content,
                onBack = onBack,
                onPickPeriod = {
                    onEvent(CategoriesPageEvent.OnLoadSpending(period.year() ?: state.firstYear))
                    isPickingPeriod = true
                }
            )
        },
        modifier = modifier,
    ) {
        if (pages != null) item(key = "pages") { pages() }
        item(key = "content") {
            Box(Modifier.fillMaxWidth().insightEnter()) { CategoriesContent(state, content) }
        }
    }

    if (isPickingPeriod) {
        PeriodSheet(
            period = period,
            startDay = state.startDay,
            onPick = { onEvent(CategoriesPageEvent.OnSetPeriod(it.toTimePeriod(state.startDay))) },
            onDismiss = { isPickingPeriod = false },
            firstYear = state.firstYear,
            spending = state.monthlySpending,
            onYear = { onEvent(CategoriesPageEvent.OnLoadSpending(it)) }
        )
    }
}

private fun KitPeriod.year(): Int? = (this as? KitPeriod.Month)?.name?.year

@Composable
private fun CategoriesBar(
    state: CategoriesPageState,
    content: CategoriesContentActions,
    onBack: () -> Unit,
    onPickPeriod: () -> Unit,
) {
    val period = state.period.toKit(state.startDay)
    val shown = shownAmount(state)
    val title = if (state.hasPeriod) {
        periodName(period, state.startDay, kitNow().toLocalDate(), kitLocale())
    } else {
        stringResource(R.string.k3_common_category)
    }
    val swipe = (period as? KitPeriod.Month)?.takeIf { state.hasPeriod }?.let { month ->
        {
                isNext: Boolean ->
            val other = KitPeriod.Month(month.name.plusMonths(if (isNext) 1L else -1L))
            content.onEvent(CategoriesPageEvent.OnSetPeriod(other.toTimePeriod(state.startDay)))
        }
    }
    val actions = content.insight
    KitBar(
        title = title,
        onBack = onBack.takeIf { content.isAccountPage },
        left = if (content.isAccountPage) {
            null
        } else {
            {
                BarIcon(
                    icon = R.drawable.kit_filter,
                    description = stringResource(R.string.k3_common_filter),
                    onClick = actions.onFilter
                )
            }
        },
        mini = shown?.let { money(it, isIncome = state.type == TransactionType.INCOME) },
        onTitle = onPickPeriod.takeIf { state.hasPeriod },
        onSwipeTitle = swipe,
        right = {
            if (!content.isAccountPage) {
                BarIcon(
                    icon = R.drawable.kit_export,
                    description = stringResource(R.string.k3_common_export),
                    onClick = actions.onExport
                )
            }
        },
    )
}
