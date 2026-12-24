package com.ivy.budgets

import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.base.legacy.Theme
import com.ivy.budgets.model.BudgetGroup
import com.ivy.budgets.model.DisplayBudget
import com.ivy.data.model.Category
import com.ivy.data.model.IntervalType
import com.ivy.design.api.LocalTimeFormatter
import com.ivy.design.l0_system.toComposeColor
import com.ivy.design.system.FitAmountText
import com.ivy.design.system.tabularNumbers
import com.ivy.design.system.heroAccent
import com.ivy.design.system.onHero
import com.ivy.design.system.warning
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.data.model.FromToTimeRange
import com.ivy.legacy.datamodel.Budget
import com.ivy.legacy.domain.action.budget.BudgetLevel
import com.ivy.legacy.domain.action.budget.BudgetPeriod
import com.ivy.legacy.domain.action.budget.BudgetSpent
import com.ivy.legacy.domain.action.budget.CurrentBudgets
import com.ivy.legacy.domain.action.budget.budgetLevel
import com.ivy.legacy.ui.component.CategoryIcon
import com.ivy.legacy.utils.format
import com.ivy.navigation.BudgetScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.component.AmountHero
import com.ivy.ui.component.EmptyState
import com.ivy.ui.component.GroupTitle
import com.ivy.ui.component.GroupedListArrangement
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.component.LoadingState
import com.ivy.ui.component.ShapedIcon
import com.ivy.ui.component.WalletScaffold
import com.ivy.ui.motion.animatedLevel
import com.ivy.wallet.ui.theme.components.ReorderModalSingleType
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import java.time.Instant
import java.time.LocalDate
import kotlin.math.abs

private const val TrackAlpha = 0.24f

@Composable
fun BoxWithConstraintsScope.BudgetScreen(screen: BudgetScreen) {
    val viewModel: BudgetViewModel = screenScopedViewModel()
    val uiState = viewModel.uiState()

    UI(
        state = uiState,
        onEvent = viewModel::onEvent
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BoxWithConstraintsScope.UI(
    state: BudgetScreenState,
    onEvent: (BudgetScreenEvent) -> Unit = {}
) {
    val nav = navigation()
    val timeFormatter = LocalTimeFormatter.current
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
        subtitle = state.timeRange.takeIf { state.groups.size < 2 }?.toDisplay(timeFormatter),
        onBack = { nav.back() },
        actions = {
            if (state.groups.isNotEmpty()) {
                IconButton(
                    modifier = Modifier.testTag("reorder_button"),
                    shapes = IconButtonDefaults.shapes(),
                    onClick = { onEvent(BudgetScreenEvent.OnReorderModalVisible(true)) }
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_reorder),
                        contentDescription = stringResource(R.string.reorder)
                    )
                }
            }
        },
        floatingActionButton = {
            if (state.groups.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = { openModal(null) },
                    icon = {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = stringResource(R.string.add_budget)
                        )
                    },
                    text = { Text(text = stringResource(R.string.add_budget)) }
                )
            }
        }
    ) { innerPadding ->
        when {
            state.timeRange == null -> LoadingState(Modifier.padding(innerPadding))
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                // Room for the extended FAB over the last row.
                contentPadding = innerPadding +
                        PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = GroupedListArrangement
            ) {
                if (state.groups.isEmpty()) {
                    item(key = "empty_state") {
                        EmptyState(
                            icon = R.drawable.ic_budget_xl,
                            title = stringResource(R.string.no_budgets),
                            text = stringResource(R.string.no_budgets_text)
                        ) {
                            Button(
                                onClick = { openModal(null) },
                                shapes = ButtonDefaults.shapes()
                            ) {
                                Text(text = stringResource(R.string.add_budget))
                            }
                        }
                    }
                }

                state.groups.forEachIndexed { index, group ->
                    // One item, so that the title of a second group doesn't open above the scroll position
                    item(key = "header-${group.period}") {
                        Column {
                            if (state.groups.size > 1) {
                                val dates = remember(group.range, timeFormatter) {
                                    group.range.toDisplay(timeFormatter)
                                }
                                GroupTitle(text = "${periodName(group.period)} · $dates")
                            }
                            Header(
                                group = group,
                                currency = state.baseCurrency,
                                main = index == 0
                            )
                        }
                    }
                    budgetRows(group, state, onClick = { openModal(it) })
                }
            }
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
            style = MaterialTheme.typography.bodyLarge,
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

private fun LazyListScope.budgetRows(
    group: BudgetGroup,
    state: BudgetScreenState,
    onClick: (Budget) -> Unit,
) {
    itemsIndexed(group.budgets, key = { _, item -> item.budget.id }) { index, item ->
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

/** The [main] group has the brand block, which is there once on a screen. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Header(group: BudgetGroup, currency: String, main: Boolean) {
    val total = group.total
    val left = total.limit - total.spent
    val label = stringResource(
        if (left < 0) R.string.budget_exceeded_by else R.string.left_to_spend
    )
    val amount = "${abs(left).format(currency)} $currency"
    val colors = MaterialTheme.colorScheme

    Column(modifier = Modifier.padding(bottom = 16.dp)) {
        if (main) {
            AmountHero(label = label, amount = amount) {
                TotalLevel(
                    group = group,
                    currency = currency,
                    color = colors.heroAccent,
                    trackColor = colors.onHero.copy(alpha = TrackAlpha)
                )
            }
        } else {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = colors.surfaceContainerHigh,
                shape = MaterialTheme.shapes.extraLarge
            ) {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                    Text(text = label, style = MaterialTheme.typography.titleSmall)
                    FitAmountText(
                        modifier = Modifier.fillMaxWidth(),
                        text = amount,
                        style = MaterialTheme.typography.headlineMediumEmphasized
                    )
                    TotalLevel(
                        group = group,
                        currency = currency,
                        color = if (left < 0) colors.error else colors.primary,
                        trackColor = colors.surfaceContainerHighest
                    )
                }
            }
        }

        BudgetSplit(group, currency)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ColumnScope.TotalLevel(
    group: BudgetGroup,
    currency: String,
    color: Color,
    trackColor: Color,
) {
    val total = group.total
    val level = animatedLevel(
        "budget-total-${group.period}",
        progressOf(total.spent, total.limit)
    )
    Spacer(Modifier.height(12.dp))
    LinearWavyProgressIndicator(
        progress = level,
        modifier = Modifier.fillMaxWidth(),
        color = color,
        trackColor = trackColor,
        waveSpeed = 0.dp
    )
    Spacer(Modifier.height(8.dp))
    Text(
        text = "${total.spent.format(currency)} / ${total.limit.format(currency)} $currency",
        style = MaterialTheme.typography.bodyLarge.tabularNumbers()
    )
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
        modifier = Modifier
            .padding(start = 16.dp, end = 16.dp, top = 12.dp)
            .testTag("budgets_info_text"),
        text = "$categories\n$app",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun BudgetPeriodText(displayBudget: DisplayBudget, categoriesCount: Int) {
    val timeFormatter = LocalTimeFormatter.current
    val dates = remember(displayBudget.dates, timeFormatter) {
        displayBudget.dates?.toDisplay(timeFormatter)
    }
    val periodText = listOfNotNull(periodName(displayBudget.budget.period), dates).joinToString(", ")
    Text(
        text = "${determineBudgetType(categoriesCount)} · $periodText",
        style = MaterialTheme.typography.bodyMedium
    )
}

@Composable
private fun CarriedText(displayBudget: DisplayBudget, baseCurrency: String) {
    if (displayBudget.carried <= 0) return

    Text(
        text = stringResource(
            if (displayBudget.budget.period == IntervalType.WEEK) {
                R.string.budget_carried_week
            } else {
                R.string.budget_carried_month
            },
            "${displayBudget.carried.format(baseCurrency)} $baseCurrency"
        ),
        style = MaterialTheme.typography.bodyMedium
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
    val categoryIds = budget.parseCategoryIds()
    val category = categoryIds.singleOrNull()?.let { id -> categories.find { it.id.value == id } }
    val spent = displayBudget.spentAmount
    val limit = displayBudget.limit
    val left = limit - spent
    val ratio = progressOf(spent, limit)
    val colors = MaterialTheme.colorScheme
    val (color, stateText) = when (budgetLevel(spent, limit)) {
        BudgetLevel.EXCEEDED -> colors.error to stringResource(R.string.budget_exceeded_by)
        BudgetLevel.NEAR -> colors.warning to stringResource(R.string.near_budget_limit)
        null -> colors.primary to stringResource(R.string.left_to_spend)
    }

    val level = animatedLevel("budget-${budget.id}", ratio)

    GroupedListItem(
        modifier = modifier,
        index = index,
        count = count,
        onClick = onClick,
        leading = {
            if (category != null) {
                CategoryIcon(
                    iconName = category.icon?.id,
                    color = category.color.value.toComposeColor()
                )
            } else {
                ShapedIcon(icon = R.drawable.ic_budget_xl)
            }
        },
        supporting = {
            Column(modifier = Modifier.fillMaxWidth()) {
                BudgetPeriodText(displayBudget, categoryIds.size)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stateText,
                    style = MaterialTheme.typography.labelLarge,
                    color = color
                )
                FitAmountText(
                    text = "${abs(left).format(baseCurrency)} $baseCurrency",
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = if (left < 0) colors.error else colors.onSurface
                )
                LinearWavyProgressIndicator(
                    progress = level,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    color = color,
                    trackColor = colors.surfaceContainerHighest,
                    waveSpeed = 0.dp
                )
                Text(
                    text = "${spent.format(baseCurrency)} / ${limit.format(baseCurrency)} $baseCurrency",
                    style = MaterialTheme.typography.bodyMedium.tabularNumbers()
                )
                CarriedText(displayBudget, baseCurrency)
            }
        }
    ) {
        Text(
            text = budget.name,
            style = MaterialTheme.typography.bodyLargeEmphasized,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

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
    previewBudget("Groceries", 600.0, 210.5),
    previewBudget("Eating out with friends and the whole family", 200.0, 178.0),
    previewBudget("Shopping", 1_000_000_000_000.0, 1_200_000_000_000.0),
)

private val previewMixed = persistentListOf(
    previewBudget("Groceries", 600.0, 210.5, carried = 120.0),
    previewBudget("Lunch", 50.0, 62.0, carried = 7.5, period = IntervalType.WEEK),
    previewBudget("Transport", 30.0, 12.0, period = IntervalType.WEEK),
)

@Preview
@Composable
private fun Preview(theme: Theme = Theme.LIGHT, budgets: ImmutableList<BudgetSpent> = previewMonthly) {
    IvyWalletPreview(theme) {
        UI(
            state = BudgetScreenState(
                baseCurrency = "USD",
                groups = budgetGroups(
                    CurrentBudgets(
                        budgets = budgets,
                        month = previewMonth,
                        week = previewWeek,
                        periodStarts = emptySet(),
                        baseCurrency = "USD",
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
fun BudgetScreenUiTest(isDark: Boolean, mixedPeriods: Boolean = false) {
    Preview(
        theme = if (isDark) Theme.DARK else Theme.LIGHT,
        budgets = if (mixedPeriods) previewMixed else previewMonthly
    )
}
