package com.ivy.savingsgoals

import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.ivy.base.legacy.Theme
import com.ivy.design.api.LocalTimeFormatter
import com.ivy.design.system.FitAmountText
import com.ivy.design.system.OnUserColor
import com.ivy.design.system.userColor
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.utils.format
import com.ivy.navigation.SavingsGoalsScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.component.EmptyState
import com.ivy.ui.component.GroupedListArrangement
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.component.LoadingState
import com.ivy.ui.component.ShapedIcon
import com.ivy.ui.component.WalletScaffold
import com.ivy.ui.motion.animatedLevel
import com.ivy.ui.time.TimeFormatter
import com.ivy.wallet.ui.theme.components.getCustomIconIdS
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import java.time.LocalDate
import java.util.UUID

@Suppress("UnusedParameter")
@Composable
fun BoxWithConstraintsScope.SavingsGoalsScreen(screen: SavingsGoalsScreen) {
    val viewModel: SavingsGoalsViewModel = screenScopedViewModel()

    UI(
        state = viewModel.uiState(),
        onEvent = viewModel::onEvent
    )

    // After uiState: it must know that the screen is shown
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.onEvent(SavingsGoalsEvent.Resume)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BoxWithConstraintsScope.UI(
    state: SavingsGoalsState,
    onEvent: (SavingsGoalsEvent) -> Unit,
) {
    val nav = navigation()
    // Kept while loading, so a rotation does not lose the place in the list
    val listState = rememberLazyListState()
    val goals = state.goals

    WalletScaffold(
        title = stringResource(R.string.savings_goal),
        onBack = { nav.back() },
        floatingActionButton = {
            if (!goals.isNullOrEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = { onEvent(SavingsGoalsEvent.Edit(null)) },
                    icon = { Icon(imageVector = Icons.Filled.Add, contentDescription = null) },
                    text = { Text(text = stringResource(R.string.add_savings_goal)) }
                )
            }
        }
    ) { innerPadding ->
        if (goals == null) {
            LoadingState(Modifier.padding(innerPadding))
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                // Room for the extended FAB over the last row.
                contentPadding = innerPadding +
                        PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = GroupedListArrangement
            ) {
                if (goals.isEmpty()) {
                    item(key = "empty_state") { NoGoals(onEvent) }
                }

                itemsIndexed(goals, key = { _, goal -> goal.accountId }) { index, goal ->
                    GoalRow(
                        modifier = Modifier.animateItem(),
                        index = index,
                        count = goals.size,
                        goal = goal,
                        hideBalance = state.hideBalance,
                        onClick = { onEvent(SavingsGoalsEvent.Edit(goal)) }
                    )
                }
            }
        }
    }

    SavingsGoalModal(state = state, onEvent = onEvent)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NoGoals(onEvent: (SavingsGoalsEvent) -> Unit) {
    EmptyState(
        icon = R.drawable.ic_custom_safe_l,
        title = stringResource(R.string.no_savings_goals),
        text = stringResource(R.string.no_savings_goals_text)
    ) {
        Button(
            onClick = { onEvent(SavingsGoalsEvent.Edit(null)) },
            shapes = ButtonDefaults.shapes()
        ) {
            Text(text = stringResource(R.string.add_savings_goal))
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun GoalRow(
    index: Int,
    count: Int,
    goal: SavingsGoalItem,
    hideBalance: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GroupedListItem(
        modifier = modifier,
        index = index,
        count = count,
        onClick = onClick,
        leading = { GoalIcon(icon = goal.icon, color = Color(goal.color)) },
        supporting = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = goal.accountName,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val target = "${goal.target.format(goal.currency)} ${goal.currency}"
                FitAmountText(
                    text = if (hideBalance) {
                        stringResource(R.string.goal_target, target)
                    } else {
                        "${goal.saved.format(goal.currency)} / $target"
                    },
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface
                )
                // Everything below follows from the balance
                if (!hideBalance) {
                    Progress(goal)
                }
            }
        }
    ) {
        Text(
            text = goal.name,
            style = MaterialTheme.typography.bodyLargeEmphasized,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** A goal is neither an account nor a category, so it does not take the shape of one. */
@Composable
internal fun GoalIcon(
    icon: String?,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
) {
    ShapedIcon(
        icon = getCustomIconIdS(icon, R.drawable.ic_custom_safe_s),
        modifier = modifier,
        containerColor = userColor(color),
        contentColor = OnUserColor,
        size = size
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Progress(goal: SavingsGoalItem) {
    val colors = MaterialTheme.colorScheme
    val reached = goal.saved >= goal.target
    // Without something to save each month, an unreached deadline is in the past
    val passed = !reached && goal.deadline != null && goal.perMonth == null
    val ratio = if (goal.target > 0) {
        (goal.saved / goal.target).coerceIn(0.0, 1.0).toFloat()
    } else {
        0f
    }

    Column {
        LinearWavyProgressIndicator(
            progress = animatedLevel("savings-goal-${goal.accountId}", ratio),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            color = if (passed) colors.error else colors.primary,
            trackColor = colors.surfaceContainerHighest,
            waveSpeed = 0.dp
        )
        Text(
            text = statusOf(goal, reached),
            style = MaterialTheme.typography.bodyMedium,
            color = when {
                passed -> colors.error
                reached -> colors.primary
                else -> colors.onSurfaceVariant
            }
        )
    }
}

@Composable
private fun statusOf(goal: SavingsGoalItem, reached: Boolean): String {
    val left = "${(goal.target - goal.saved).format(goal.currency)} ${goal.currency}"
    val deadline = goal.deadline
    val perMonth = goal.perMonth
    return when {
        reached -> stringResource(R.string.goal_reached)
        deadline == null -> stringResource(R.string.goal_left, left)
        perMonth == null -> stringResource(R.string.goal_deadline_passed, left)
        else -> stringResource(
            R.string.goal_per_month,
            "${perMonth.format(goal.currency)} ${goal.currency}",
            formatDeadline(deadline)
        )
    }
}

@Composable
internal fun formatDeadline(deadline: LocalDate): String = with(LocalTimeFormatter.current) {
    deadline.atStartOfDay().format(TimeFormatter.Style.DateOnly(includeWeekDay = false))
}

private fun previewGoal(
    name: String,
    icon: String?,
    color: Int,
    saved: Double,
    deadline: LocalDate?,
    perMonth: Double?,
    target: Double = 12_000_000.0,
): SavingsGoalItem = SavingsGoalItem(
    accountId = UUID.randomUUID(),
    name = name,
    color = color,
    icon = icon,
    accountName = "Bank Central Asia savings account",
    currency = "IDR",
    target = target,
    saved = saved,
    deadline = deadline,
    perMonth = perMonth,
)

// Far from today, so the dates always carry their year and the screenshots stay the same
private val PreviewFuture = LocalDate.of(2099, 12, 31)
private val PreviewPast = LocalDate.of(2020, 6, 30)

private val PreviewGoals = persistentListOf(
    previewGoal("Emergency fund", null, GoalPalette[0], 3_000_000.0, PreviewFuture, 750_000.0),
    previewGoal("New phone", "camera", GoalPalette[1], 12_500_000.0, null, null),
    previewGoal("Holiday", "travel", GoalPalette[2], 4_000_000.0, PreviewPast, null),
    previewGoal(
        name = "A house with a garden for the whole family",
        icon = "house",
        color = GoalPalette[3],
        saved = -250_000.0,
        deadline = null,
        perMonth = null,
        target = 9_999_999_999_999.0
    ),
)

@Composable
private fun SavingsGoalsPreview(
    theme: Theme,
    goals: ImmutableList<SavingsGoalItem>,
    hideBalance: Boolean,
) {
    IvyWalletPreview(theme) {
        UI(
            state = SavingsGoalsState(
                goals = goals,
                accounts = persistentListOf(),
                hideBalance = hideBalance,
                editing = null,
                baseCurrency = "IDR",
            ),
            onEvent = {}
        )
    }
}

@Preview
@Composable
private fun Preview() {
    SavingsGoalsPreview(Theme.LIGHT, PreviewGoals, hideBalance = false)
}

/** For screenshot testing */
@Composable
fun SavingsGoalsScreenUiTest(isDark: Boolean, empty: Boolean = false, hideBalance: Boolean = false) {
    SavingsGoalsPreview(
        theme = if (isDark) Theme.DARK else Theme.LIGHT,
        goals = if (empty) persistentListOf() else PreviewGoals,
        hideBalance = hideBalance
    )
}
