package com.ivy.budgets

import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.base.legacy.Theme
import com.ivy.budgets.model.DisplayBudget
import com.ivy.data.model.Category
import com.ivy.design.api.LocalTimeFormatter
import com.ivy.design.l0_system.toComposeColor
import com.ivy.design.system.FitAmountText
import com.ivy.design.system.tabularNumbers
import com.ivy.design.system.heroAccent
import com.ivy.design.system.onHero
import com.ivy.design.system.warning
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.datamodel.Budget
import com.ivy.legacy.domain.action.budget.BudgetLevel
import com.ivy.legacy.domain.action.budget.budgetLevel
import com.ivy.legacy.ui.component.CategoryIcon
import com.ivy.legacy.utils.format
import com.ivy.navigation.BudgetScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.component.AmountHero
import com.ivy.ui.component.EmptyState
import com.ivy.ui.component.GroupedListArrangement
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.component.LoadingState
import com.ivy.ui.component.ShapedIcon
import com.ivy.ui.component.WalletScaffold
import com.ivy.ui.motion.animatedLevel
import com.ivy.wallet.ui.theme.components.ReorderModalSingleType
import kotlinx.collections.immutable.persistentListOf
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
        subtitle = state.timeRange?.toDisplay(timeFormatter),
        onBack = { nav.back() },
        actions = {
            if (state.budgets.isNotEmpty()) {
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
            if (state.budgets.isNotEmpty()) {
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
                if (state.budgets.isEmpty()) {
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
                } else {
                    item(key = "header") {
                        Header(state)
                    }
                }

                itemsIndexed(state.budgets, key = { _, item -> item.budget.id }) { index, item ->
                    BudgetRow(
                        modifier = Modifier.animateItem(),
                        index = index,
                        count = state.budgets.size,
                        displayBudget = item,
                        categories = state.categories,
                        baseCurrency = state.baseCurrency,
                        onClick = { openModal(item.budget) }
                    )
                }
            }
        }
    }

    ReorderModalSingleType(
        visible = state.reorderModalVisible,
        initialItems = state.budgets,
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
        onEdit = { onEvent(BudgetScreenEvent.OnEditBudget(it)) },
        onDelete = { onEvent(BudgetScreenEvent.OnDeleteBudget(it)) },
        dismiss = {
            onEvent(BudgetScreenEvent.OnBudgetModalData(null))
        }
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Header(state: BudgetScreenState) {
    val currency = state.baseCurrency
    val period = periodBudget(state.budgets)
    val left = period.limit - period.spent
    val level = animatedLevel("budget-total", progressOf(period.spent, period.limit))

    Column(modifier = Modifier.padding(bottom = 16.dp)) {
        AmountHero(
            label = stringResource(
                if (left < 0) R.string.budget_exceeded_by else R.string.left_to_spend
            ),
            amount = "${abs(left).format(currency)} $currency"
        ) {
            Spacer(Modifier.height(16.dp))
            LinearWavyProgressIndicator(
                progress = level,
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.heroAccent,
                trackColor = MaterialTheme.colorScheme.onHero.copy(alpha = TrackAlpha),
                waveSpeed = 0.dp
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "${period.spent.format(currency)} / ${period.limit.format(currency)} $currency",
                style = MaterialTheme.typography.bodyLarge.tabularNumbers()
            )
        }

        BudgetSplit(state)
    }
}

/** How the budgets are split between categories and the whole app. */
@Composable
private fun BudgetSplit(state: BudgetScreenState) {
    // With one kind of budget the split would only repeat the total
    if (state.categoryBudgetsTotal <= 0 || state.appBudgetMax <= 0) return

    val currency = state.baseCurrency
    val categories = stringResource(
        R.string.for_categories,
        state.categoryBudgetsTotal.format(currency),
        currency
    )
    val app = stringResource(R.string.app_budget, state.appBudgetMax.format(currency), currency)
    Text(
        modifier = Modifier
            .padding(start = 16.dp, end = 16.dp, top = 12.dp)
            .testTag("budgets_info_text"),
        text = "$categories\n$app",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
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
    val left = budget.amount - spent
    val ratio = progressOf(spent, budget.amount)
    val colors = MaterialTheme.colorScheme
    val (color, stateText) = when (budgetLevel(spent, budget.amount)) {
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
                Text(
                    text = determineBudgetType(categoryIds.size),
                    style = MaterialTheme.typography.bodyMedium
                )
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
                    text = "${spent.format(baseCurrency)} / ${budget.amount.format(baseCurrency)} $baseCurrency",
                    style = MaterialTheme.typography.bodyMedium.tabularNumbers()
                )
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

private fun previewBudget(name: String, amount: Double, spent: Double) = DisplayBudget(
    budget = Budget(
        name = name,
        amount = amount,
        accountIdsSerialized = null,
        categoryIdsSerialized = java.util.UUID.randomUUID().toString(),
        orderId = 0.0
    ),
    spentAmount = spent
)

@Preview
@Composable
private fun Preview(theme: Theme = Theme.LIGHT) {
    IvyWalletPreview(theme) {
        UI(
            state = BudgetScreenState(
                baseCurrency = "USD",
                budgets = persistentListOf(
                    previewBudget("Groceries", 600.0, 210.5),
                    previewBudget("Eating out with friends and the whole family", 200.0, 178.0),
                    previewBudget("Shopping", 1_000_000_000_000.0, 1_200_000_000_000.0),
                ),
                categories = persistentListOf(),
                accounts = persistentListOf(),
                categoryBudgetsTotal = 800.0,
                appBudgetMax = 0.0,
                timeRange = com.ivy.legacy.data.model.FromToTimeRange(
                    from = java.time.Instant.parse("2026-12-01T12:00:00Z"),
                    to = java.time.Instant.parse("2026-12-31T12:00:00Z")
                ),
                reorderModalVisible = false,
                budgetModalData = null
            )
        )
    }
}

/** For screenshot testing */
@Composable
fun BudgetScreenUiTest(isDark: Boolean) {
    Preview(if (isDark) Theme.DARK else Theme.LIGHT)
}
