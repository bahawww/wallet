package com.ivy.budgets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.base.legacy.Theme
import com.ivy.budgets.model.BudgetGroup
import com.ivy.budgets.model.DisplayBudget
import com.ivy.data.model.Category
import com.ivy.data.model.IntervalType
import com.ivy.design.api.LocalTimeFormatter
import com.ivy.design.system.FitAmountText
import com.ivy.design.system.rowAmount
import com.ivy.design.system.rowDetail
import com.ivy.design.system.rowTitle
import com.ivy.design.system.spending
import com.ivy.design.system.tabularNumbers
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.data.model.FromToTimeRange
import com.ivy.legacy.datamodel.Budget
import com.ivy.legacy.domain.action.budget.BudgetLevel
import com.ivy.legacy.domain.action.budget.BudgetPeriod
import com.ivy.legacy.domain.action.budget.BudgetSpent
import com.ivy.legacy.domain.action.budget.CurrentBudgets
import com.ivy.legacy.domain.action.budget.budgetLevel
import com.ivy.legacy.ui.component.CategoryIcon
import com.ivy.legacy.ui.component.transaction.Minus
import com.ivy.legacy.utils.format
import com.ivy.navigation.BudgetScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.component.ActionChip
import com.ivy.ui.component.BarIconButton
import com.ivy.ui.component.EmptyState
import com.ivy.ui.component.GroupTitle
import com.ivy.ui.component.GroupedListArrangement
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.component.IconCircle
import com.ivy.ui.component.LoadingState
import com.ivy.ui.component.NumberHeader
import com.ivy.ui.component.PrimaryButton
import com.ivy.ui.component.WalletScaffold
import com.ivy.ui.motion.animatedLevel
import com.ivy.wallet.ui.theme.components.ReorderModalSingleType
import java.time.Instant
import java.time.LocalDate
import kotlin.math.abs
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Composable
fun BoxWithConstraintsScope.BudgetScreen(screen: BudgetScreen) {
    val viewModel: BudgetViewModel = screenScopedViewModel()
    val uiState = viewModel.uiState()

    UI(
        state = uiState,
        onEvent = viewModel::onEvent
    )
}

@Composable
private fun BoxWithConstraintsScope.UI(
    state: BudgetScreenState,
    onEvent: (BudgetScreenEvent) -> Unit = {}
) {
    val nav = navigation()
    val openModal = { budget: Budget? ->
        onEvent(
            BudgetScreenEvent.OnBudgetModalData(
                BudgetModalData(
                    budget = budget,
                    baseCurrency = state.baseCurrency,
                    categories = state.categories,
                    accounts = state.accounts,
                    autoFocusKeyboard = budget == null
                )
            )
        )
    }

    WalletScaffold(
        title = stringResource(R.string.budgets),
        onBack = { nav.back() },
        actions = {
            if (state.groups.isNotEmpty()) {
                BarIconButton(
                    modifier = Modifier.testTag("reorder_button"),
                    icon = R.drawable.ic_reorder,
                    contentDescription = stringResource(R.string.reorder),
                    onClick = { onEvent(BudgetScreenEvent.OnReorderModalVisible(true)) }
                )
                ActionChip(
                    text = stringResource(R.string.add),
                    icon = R.drawable.ic_add,
                    onClick = { openModal(null) }
                )
            }
        }
    ) { innerPadding ->
        when {
            state.timeRange == null -> LoadingState(Modifier.padding(innerPadding))
            else -> Budgets(
                state = state,
                contentPadding = innerPadding + PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
                onClick = openModal
            )
        }
    }

    ReorderModalSingleType(
        visible = state.reorderModalVisible,
        initialItems = state.groups.flatMap { it.budgets },
        dismiss = {
            onEvent(BudgetScreenEvent.OnReorderModalVisible(false))
        },
        onReordered = { onEvent(BudgetScreenEvent.OnReorder(it)) }
    ) { _, item ->
        Text(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            text = item.budget.name,
            style = MaterialTheme.typography.rowTitle,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }

    BudgetModal(
        modal = state.budgetModalData,
        onCreate = { onEvent(BudgetScreenEvent.OnCreateBudget(it)) },
        onEdit = { budget, rollover ->
            onEvent(BudgetScreenEvent.OnEditBudget(budget, rollover))
        },
        onDelete = { onEvent(BudgetScreenEvent.OnDeleteBudget(it)) },
        dismiss = {
            onEvent(BudgetScreenEvent.OnBudgetModalData(null))
        }
    )
}

@Composable
private fun Budgets(
    state: BudgetScreenState,
    contentPadding: PaddingValues,
    onClick: (Budget?) -> Unit,
) {
    val timeFormatter = LocalTimeFormatter.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = GroupedListArrangement
    ) {
        if (state.groups.isEmpty()) {
            item(key = "empty_state") {
                EmptyState(
                    icon = R.drawable.ic_budget_xl,
                    title = stringResource(R.string.no_budgets),
                    text = stringResource(R.string.no_budgets_text)
                ) {
                    PrimaryButton(
                        text = stringResource(R.string.add_budget),
                        onClick = { onClick(null) }
                    )
                }
            }
        }

        state.groups.forEachIndexed { index, group ->
            // One item, so that the title of a second group doesn't open above the scroll position
            item(key = "header-${group.period}", contentType = "header") {
                Column {
                    if (index == 0) {
                        Header(group = group, currency = state.baseCurrency, only = state.groups.size == 1)
                    }
                    if (state.groups.size > 1) {
                        val dates = remember(group.range, timeFormatter) {
                            group.range.toDisplay(timeFormatter)
                        }
                        PeriodTitle(
                            title = "${periodName(group.period)} · $dates",
                            // The first group has its sums in the header
                            total = group.total.takeIf { index > 0 }?.let {
                                spentOfLimit(it.spent, it.limit, state.baseCurrency)
                            }
                        )
                    }
                }
            }
            budgetRows(group, state, onClick = { onClick(it) })
        }
    }
}

private fun LazyListScope.budgetRows(
    group: BudgetGroup,
    state: BudgetScreenState,
    onClick: (Budget) -> Unit,
) {
    itemsIndexed(
        group.budgets,
        key = { _, item -> item.budget.id },
        contentType = { _, _ -> "budget" }
    ) { index, item ->
        BudgetRow(
            modifier = Modifier.animateItem(),
            index = index,
            count = group.budgets.size,
            displayBudget = item,
            categories = state.categories,
            baseCurrency = state.baseCurrency,
            onClick = { onClick(item.budget) }
        )
    }
}

/** What is left of the first group, which is the one number of the screen. */
@Composable
private fun Header(group: BudgetGroup, currency: String, only: Boolean) {
    val timeFormatter = LocalTimeFormatter.current
    val total = group.total
    val left = total.limit - total.spent
    val colors = MaterialTheme.colorScheme
    val label = stringResource(
        if (left < 0) R.string.budget_exceeded_by else R.string.left_to_spend
    )
    // The month is the one of the whole app, a week needs its dates
    val dates = remember(group.range, timeFormatter) { group.range.toDisplay(timeFormatter) }
    val showDates = only && group.period == IntervalType.WEEK

    Column(modifier = Modifier.padding(top = 8.dp, bottom = if (only) 20.dp else 0.dp)) {
        NumberHeader(label = if (showDates) "$label · $dates" else label) { style, place ->
            FitAmountText(
                modifier = place,
                text = abs(left).format(currency),
                style = style,
                color = if (left < 0) colors.error else colors.onSurface
            )
        }
        Column(modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp)) {
            ProgressBar(
                level = animatedLevel(
                    "budget-total-${group.period}",
                    progressOf(total.spent, total.limit)
                ),
                color = if (left < 0) colors.error else colors.spending
            )
            Text(
                modifier = Modifier.padding(top = 8.dp),
                text = spentOfLimit(total.spent, total.limit, currency),
                style = MaterialTheme.typography.rowDetail.tabularNumbers(),
                color = colors.onSurfaceVariant
            )
            BudgetSplit(group, currency)
        }
    }
}

/** The title of a group when there are two, with its sums when the header doesn't have them. */
@Composable
private fun PeriodTitle(title: String, total: String?) {
    // Sums that do not fit next to the title go below it
    FlowRow(horizontalArrangement = Arrangement.SpaceBetween) {
        GroupTitle(modifier = Modifier.alignByBaseline(), text = title)
        total?.let {
            Text(
                modifier = Modifier
                    .padding(start = 8.dp, end = 8.dp)
                    .alignByBaseline(),
                text = it,
                style = MaterialTheme.typography.rowDetail.tabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** How the budgets are split between categories and the whole app. */
@Composable
private fun BudgetSplit(group: BudgetGroup, currency: String) {
    // With one kind of budget the split would only repeat the total
    if (group.categoryBudgetsTotal <= 0 || group.appBudgetMax <= 0) return

    val categories = stringResource(
        R.string.for_categories,
        group.categoryBudgetsTotal.format(currency),
        currency
    )
    val app = stringResource(R.string.app_budget, group.appBudgetMax.format(currency), currency)
    Text(
        modifier = Modifier.testTag("budgets_info_text"),
        text = "$categories\n$app",
        style = MaterialTheme.typography.rowDetail,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun BudgetRow(
    index: Int,
    count: Int,
    displayBudget: DisplayBudget,
    categories: List<Category>,
    baseCurrency: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val budget = displayBudget.budget
    val category = budget.parseCategoryIds().singleOrNull()
        ?.let { id -> categories.find { it.id.value == id } }
    val spent = displayBudget.spentAmount
    val limit = displayBudget.limit
    val left = limit - spent
    val exceeded = budgetLevel(spent, limit) == BudgetLevel.EXCEEDED
    val colors = MaterialTheme.colorScheme

    GroupedListItem(
        modifier = modifier,
        index = index,
        count = count,
        onClick = onClick,
        leading = {
            if (category != null) {
                CategoryIcon(iconName = category.icon?.id)
            } else {
                IconCircle(icon = R.drawable.ic_budget_xl)
            }
        },
        supporting = {
            Column(modifier = Modifier.fillMaxWidth()) {
                ProgressBar(
                    modifier = Modifier.padding(vertical = 6.dp),
                    level = animatedLevel("budget-${budget.id}", progressOf(spent, limit)),
                    color = if (exceeded) colors.error else colors.spending
                )
                BudgetDetails(displayBudget, baseCurrency)
            }
        }
    ) {
        // An amount that does not fit next to the name goes below it
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(text = budget.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                modifier = Modifier
                    .weight(1f)
                    .width(IntrinsicSize.Max),
                text = (if (left < 0) Minus else "") + abs(left).format(baseCurrency),
                style = MaterialTheme.typography.rowAmount.tabularNumbers(),
                color = if (left < 0) colors.error else colors.onSurface,
                textAlign = TextAlign.End,
                maxLines = 1
            )
        }
    }
}

/** One line, and a second one only for money that was carried over. */
@Composable
private fun BudgetDetails(displayBudget: DisplayBudget, baseCurrency: String) {
    val timeFormatter = LocalTimeFormatter.current
    // A week has its dates in the title of the screen or of its group, a month only when cut short
    val dates = remember(displayBudget.dates, timeFormatter) {
        displayBudget.dates
            ?.takeIf { displayBudget.budget.period == IntervalType.MONTH }
            ?.toDisplay(timeFormatter)
    }
    val sums = spentOfLimit(displayBudget.spentAmount, displayBudget.limit, baseCurrency)
    Text(
        text = listOfNotNull(sums, dates).joinToString(" · "),
        style = MaterialTheme.typography.rowDetail.tabularNumbers()
    )
    if (displayBudget.carried > 0) {
        Text(
            text = stringResource(
                if (displayBudget.budget.period == IntervalType.WEEK) {
                    R.string.budget_carried_week
                } else {
                    R.string.budget_carried_month
                },
                displayBudget.carried.format(baseCurrency)
            )
        )
    }
}

private fun spentOfLimit(spent: Double, limit: Double, currency: String): String =
    "${spent.format(currency)} / ${limit.format(currency)}"

private fun progressOf(spent: Double, limit: Double): Float =
    if (limit > 0) (spent / limit).coerceIn(0.0, 1.0).toFloat() else 0f

private fun previewBudget(
    name: String,
    amount: Double,
    spent: Double,
    carried: Double = 0.0,
    period: IntervalType = IntervalType.MONTH,
): BudgetSpent = BudgetSpent(
    budget = Budget(
        name = name,
        amount = amount,
        accountIdsSerialized = null,
        categoryIdsSerialized = java.util.UUID.randomUUID().toString(),
        orderId = 0.0,
        period = period,
        rolloverSince = null,
        rolloverBase = 0.0
    ),
    spent = spent,
    period = BudgetPeriod(
        start = LocalDate.ofEpochDay(0),
        end = LocalDate.ofEpochDay(0),
        limit = amount + carried,
        carried = carried
    ),
    range = if (period == IntervalType.WEEK) previewWeek else previewMonth
)

private val previewMonth = FromToTimeRange(
    from = Instant.parse("2026-12-01T12:00:00Z"),
    to = Instant.parse("2026-12-31T12:00:00Z")
)

private val previewWeek = FromToTimeRange(
    from = Instant.parse("2026-12-21T12:00:00Z"),
    to = Instant.parse("2026-12-27T12:00:00Z")
)

private val previewMonthly = persistentListOf(
    previewBudget("Makan", 1_500_000.0, 1_280_000.0),
    previewBudget("Belanja", 800_000.0, 945_000.0),
    previewBudget("Jalan-jalan dan liburan bersama keluarga besar", 1_000_000_000.0, 612_000_000.0),
)

private val previewMixed = persistentListOf(
    previewBudget("Belanja", 1_200_000.0, 945_000.0, carried = 150_000.0),
    previewBudget("Makan siang", 250_000.0, 310_000.0, period = IntervalType.WEEK),
    previewBudget("Transport", 200_000.0, 84_000.0, period = IntervalType.WEEK),
)

@Preview
@Composable
private fun Preview(theme: Theme = Theme.LIGHT, budgets: ImmutableList<BudgetSpent> = previewMonthly) {
    IvyWalletPreview(theme) {
        UI(
            state = BudgetScreenState(
                baseCurrency = "IDR",
                groups = budgetGroups(
                    CurrentBudgets(
                        budgets = budgets,
                        month = previewMonth,
                        week = previewWeek,
                        periodStarts = emptySet(),
                        baseCurrency = "IDR",
                        accounts = persistentListOf()
                    )
                ),
                categories = persistentListOf(),
                accounts = persistentListOf(),
                timeRange = previewMonth,
                reorderModalVisible = false,
                budgetModalData = null
            )
        )
    }
}

/** For screenshot testing */
@Composable
fun BudgetScreenUiTest(isDark: Boolean, mixedPeriods: Boolean = false, empty: Boolean = false) {
    Preview(
        theme = if (isDark) Theme.DARK else Theme.LIGHT,
        budgets = when {
            empty -> persistentListOf()
            mixedPeriods -> previewMixed
            else -> previewMonthly
        }
    )
}
