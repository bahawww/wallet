package com.ivy.savingsgoals

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight // kit-ok: for the styles below
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.data.db.entity.SavingsGoalEntity
import com.ivy.navigation.NewSavingsGoalScreen
import com.ivy.navigation.SavingsGoalDetailsScreen
import com.ivy.navigation.SavingsGoalsScreen
import com.ivy.navigation.isPaneSelected
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.component.BigNumber
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.LocalAmountsHidden
import com.ivy.ui.kit.frame.PageAdd
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.frame.paneMark
import com.ivy.ui.kit.frame.sharedFly
import com.ivy.ui.kit.kitTap
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import java.util.UUID

private const val SingleWidth = 284
private const val SingleShrink = 130
private const val PairWidth = 206
private const val PairShrink = 60
private const val GridJarPart = .88f
private const val Columns = 2
private const val GridFrom = 3
private const val LoadingJars = 3
private const val PressedScale = .98f
private val ColumnGap = 12.dp
private val RowGap = 22.dp
private val PairGap = 20.dp
private val JarTop = 8.dp
private val NameTop = 8.dp
private val SingleNameTop = 14.dp
private val ValueTop = 1.dp
private const val SingleNameSize = 18
private const val NameLine = 1.3f
private const val NameSpacing = -.02f
private const val LoadingSample = "0.000.000"

@Suppress("UnusedParameter")
@Composable
fun SavingsGoalsScreen(screen: SavingsGoalsScreen) {
    val viewModel: SavingsGoalsViewModel = screenScopedViewModel()
    val goals by viewModel.goals.collectAsState()
    val nav = navigation()
    PageAdd { nav.navigateTo(NewSavingsGoalScreen) }
    SavingsGoalsPage(
        data = goals,
        onBack = { nav.back() },
        onOpen = { nav.navigateTo(SavingsGoalDetailsScreen(goalId = it)) },
        onNew = { nav.navigateTo(NewSavingsGoalScreen) },
    )
}

/** [data] null = still loading. */
@Composable
fun SavingsGoalsPage(
    data: GoalsData?,
    onBack: () -> Unit,
    onOpen: (UUID) -> Unit,
    onNew: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val total = data?.total()
    KitPage(
        bar = {
            KitBar(
                title = stringResource(R.string.k3_common_goals),
                onBack = onBack,
                mini = data?.let { money(it.total(), it.base) },
            )
        },
        modifier = modifier,
    ) {
        item(key = "total") { Total(data, total) }
        val goals = data?.goals
        when {
            goals == null -> rows(persistentListOf(), data, LoadingJars, onOpen)
            goals.isEmpty() -> item(key = "empty") { SingleGoal(null, data, onNew) }
            goals.size == 1 -> item(key = "one") {
                val goal = goals.first()
                SingleGoal(goal, data) { onOpen(goal.id) }
            }

            goals.size == Columns -> pair(goals, data, onOpen)
            else -> rows(goals, data, goals.size, onOpen)
        }
    }
}

@Composable
private fun Total(data: GoalsData?, total: Double?) {
    val short = data?.shortfall() ?: 0.0
    val label = if (data != null && short >= 1 && !LocalAmountsHidden.current) {
        stringResource(R.string.k3_goal_short_total, money(short, data.base))
    } else {
        stringResource(R.string.k3_goal_saved)
    }
    if (data == null) {
        BigNumber(
            value = null,
            label = label,
            loadingText = LoadingSample,
            isLabelLoading = true
        )
    } else {
        BigNumber(value = total, label = label, currency = data.base)
    }
}

private fun LazyListScope.pair(
    goals: ImmutableList<SavingsGoalEntity>,
    data: GoalsData,
    onOpen: (UUID) -> Unit,
) {
    goals.forEachIndexed { index, goal ->
        item(key = goal.id) {
            val fontScale = LocalDensity.current.fontScale
            val width = (PairWidth - PairShrink * (fontScale - 1)).dp
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = if (index == 0) 0.dp else PairGap),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                GoalItem(goal, data, width, stickerScale(width.value, fontScale)) {
                    onOpen(goal.id)
                }
            }
        }
    }
}

/** Two in a row. With an odd count the first one is alone, in the middle. [count] also while loading. */
private fun LazyListScope.rows(
    goals: ImmutableList<SavingsGoalEntity>,
    data: GoalsData?,
    count: Int,
    onOpen: (UUID) -> Unit,
) {
    val places = (0 until count).toList()
    val alone = if (count % Columns == 1 && count >= GridFrom) 1 else 0
    val lines = listOf(places.take(alone)).filter { it.isNotEmpty() } +
        places.drop(alone).chunked(Columns)
    lines.forEachIndexed { index, line ->
        item(key = "row$index") {
            val row = line.map { goals.getOrNull(it) }.toImmutableList()
            JarRow(row, data, isFirst = index == 0, onOpen = onOpen)
        }
    }
}

@Composable
private fun JarRow(
    goals: ImmutableList<SavingsGoalEntity?>,
    data: GoalsData?,
    isFirst: Boolean,
    onOpen: (UUID) -> Unit,
) {
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .padding(top = if (isFirst) 0.dp else RowGap)
    ) {
        val column = (maxWidth - ColumnGap) / Columns
        val jar = column * GridJarPart
        val z = stickerScale(jar.value, LocalDensity.current.fontScale)
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ColumnGap, Alignment.CenterHorizontally),
        ) {
            goals.forEach { goal ->
                Column(Modifier.width(column), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (goal == null || data == null) {
                        LoadingItem(jar, z)
                    } else {
                        GoalItem(goal, data, jar, z) { onOpen(goal.id) }
                    }
                }
            }
        }
    }
}

/** Its name and amount keep their place, empty. */
@Composable
private fun ColumnScope.LoadingItem(width: Dp, z: Float) {
    GoalJar(goal = null, z = z, modifier = Modifier.width(width))
    Spacer(Modifier.height(NameTop))
    BasicText(text = " ", style = Kit.type.row)
    Spacer(Modifier.height(ValueTop))
    BasicText(text = " ", style = Kit.type.label)
}

@Composable
private fun GoalItem(
    goal: SavingsGoalEntity,
    data: GoalsData,
    width: Dp,
    z: Float,
    onClick: () -> Unit,
) {
    val currency = data.account(goal.accountId)?.currency ?: data.base
    val saved = money(goal.kept, currency)
    val spoken = if (LocalAmountsHidden.current) {
        goal.name
    } else {
        stringResource(
            R.string.k3_goal_a11y_item,
            goal.name,
            percentOf(goal.part()),
            saved,
            money(goal.amount, currency),
        )
    }
    Pressed(spoken, onClick) {
        GoalJar(
            goal = goal,
            z = z,
            modifier = Modifier
                .width(width)
                .sharedFly("tg-${goal.id}")
                .paneMark(
                    selected = isPaneSelected {
                        it is SavingsGoalDetailsScreen && it.goalId == goal.id
                    },
                    radius = 24.dp,
                    top = 10.dp,
                    side = 8.dp,
                    bottom = 12.dp,
                ),
        )
        Spacer(Modifier.height(NameTop))
        Centered(goal.name, Kit.type.row.copy(color = Kit.colors.on))
        Spacer(Modifier.height(ValueTop))
        Centered(saved, Kit.type.label.copy(color = Kit.colors.on2))
    }
}

/** No goal yet, or only one: a big jar. */
@Composable
private fun SingleGoal(goal: SavingsGoalEntity?, data: GoalsData, onClick: () -> Unit) {
    val fontScale = LocalDensity.current.fontScale
    val name = goal?.name ?: stringResource(R.string.k3_goal_first)
    val spoken = if (goal == null || LocalAmountsHidden.current) {
        name
    } else {
        val currency = data.account(goal.accountId)?.currency ?: data.base
        stringResource(
            R.string.k3_goal_a11y_item,
            name,
            percentOf(goal.part()),
            money(goal.kept, currency),
            money(goal.amount, currency),
        )
    }
    val named = Kit.type.style(SingleNameSize, fontScale, NameLine, FontWeight.SemiBold, NameSpacing) // kit-ok: 18
    val style = named.copy(color = Kit.colors.on)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = JarTop),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Pressed(spoken, onClick) {
            GoalJar(
                goal = goal,
                z = singleStickerScale(fontScale),
                modifier = Modifier
                    .width((SingleWidth - SingleShrink * (fontScale - 1)).dp)
                    .sharedFly(goal?.let { "tg-${it.id}" })
                    .paneMark(
                        selected = goal != null && isPaneSelected {
                            it is SavingsGoalDetailsScreen && it.goalId == goal.id
                        },
                        radius = 24.dp,
                        top = 10.dp,
                        side = 8.dp,
                        bottom = 12.dp,
                    ),
            )
            Spacer(Modifier.height(SingleNameTop))
            Centered(name, style)
        }
    }
}

/** The jar and its texts are one button. */
@Composable
private fun Pressed(spoken: String, onClick: () -> Unit, content: @Composable () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) PressedScale else 1f,
        animationSpec = kitTap(),
        label = "press",
    )
    Column(
        Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = spoken
                onClick {
                    onClick()
                    true
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) { content() }
}

@Composable
private fun Centered(text: String, style: TextStyle) {
    BasicText(text = text, style = style.copy(textAlign = TextAlign.Center))
}
