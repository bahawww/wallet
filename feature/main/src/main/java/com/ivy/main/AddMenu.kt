package com.ivy.main

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.ivy.design.system.incomeContainer
import com.ivy.design.system.onIncomeContainer
import com.ivy.design.system.onWarningContainer
import com.ivy.design.system.warningContainer
import com.ivy.ui.R
import com.ivy.ui.component.ShapedIcon
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val StaggerMillis = 30L
private const val HiddenScale = 0.8f
private val HiddenOffset = 56.dp

private enum class AddMenuItem(
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
    val action: (AddActions) -> (() -> Unit)?,
    val containerColor: (ColorScheme) -> Color,
    val contentColor: (ColorScheme) -> Color,
) {
    FromTemplate(
        label = R.string.from_template,
        icon = R.drawable.ic_vue_edu_bookmark,
        action = { it.fromTemplate },
        containerColor = { it.tertiaryContainer },
        contentColor = { it.onTertiaryContainer }
    ),
    PlannedPayment(
        label = R.string.add_planned_payment,
        icon = R.drawable.ic_planned_payments,
        action = { it.plannedPayment },
        containerColor = { it.warningContainer },
        contentColor = { it.onWarningContainer }
    ),
    Transfer(
        label = R.string.transfer,
        icon = R.drawable.ic_transfer,
        action = { it.transfer },
        containerColor = { it.secondaryContainer },
        contentColor = { it.onSecondaryContainer }
    ),
    Income(
        label = R.string.add_income,
        icon = R.drawable.ic_income,
        action = { it.income },
        containerColor = { it.incomeContainer },
        contentColor = { it.onIncomeContainer }
    ),
    Expense(
        label = R.string.add_expense,
        icon = R.drawable.ic_expense,
        action = { it.expense },
        containerColor = { it.surfaceContainerHighest },
        contentColor = { it.onSurface }
    ),
}

/**
 * The actions spring up from the dock, the closest one first, and go back in reverse. When they are
 * [prepared] they already exist while the menu is closed, so opening it takes less time.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AddMenu(
    expanded: Boolean,
    prepared: Boolean,
    actions: AddActions,
    close: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val items = remember(actions) { AddMenuItem.entries.filter { it.action(actions) != null } }
    val progress = remember(items) { items.map { Animatable(if (expanded) 1f else 0f) } }
    val open = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val dismiss = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    LaunchedEffect(expanded, items) {
        progress.forEachIndexed { index, itemProgress ->
            launch {
                delay(StaggerMillis * if (expanded) items.lastIndex - index else index)
                val target = if (expanded) 1f else 0f
                // An animation to the same place would show the closed menu while the screen comes in
                if (itemProgress.value != target) {
                    itemProgress.animateTo(target, if (expanded) open else dismiss)
                }
            }
        }
    }
    val moving by remember(items) {
        derivedStateOf { progress.any { it.isRunning || it.value != 0f } }
    }
    val shown = expanded || moving
    if (!shown && !prepared) return

    val latestClose by rememberUpdatedState(close)
    Column(
        modifier = modifier
            .fillMaxSize()
            .placedOnlyIf(shown)
            .pointerInput(Unit) { detectTapGestures { latestClose() } }
            .verticalScroll(rememberScrollState(), reverseScrolling = true)
            .systemBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(top = 16.dp, bottom = DockHeight + DockMargin * 2),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Bottom),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier.width(IntrinsicSize.Max),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items.forEachIndexed { index, item ->
                AddMenuPill(
                    item = item,
                    progress = { progress[index].value },
                    enabled = expanded,
                    onClick = {
                        close()
                        item.action(actions)?.invoke()
                    }
                )
            }
        }
    }
}

/** What is not placed is measured, but it is not drawn, touched or read by a screen reader. */
private fun Modifier.placedOnlyIf(shown: Boolean): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, placeable.height) { if (shown) placeable.place(0, 0) }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AddMenuPill(
    item: AddMenuItem,
    progress: () -> Float,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                val shown = progress()
                alpha = shown.coerceIn(0f, 1f)
                translationY = (1f - shown) * HiddenOffset.toPx()
                scaleX = lerp(HiddenScale, 1f, shown)
                scaleY = scaleX
                transformOrigin = TransformOrigin(pivotFractionX = 0.5f, pivotFractionY = 1f)
            },
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = colors.surfaceContainerLow,
        contentColor = colors.onSurface
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 60.dp)
                .padding(start = 10.dp, end = 24.dp, top = 8.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ShapedIcon(
                icon = item.icon,
                containerColor = item.containerColor(colors),
                contentColor = item.contentColor(colors)
            )
            Text(
                text = stringResource(item.label),
                style = MaterialTheme.typography.titleMediumEmphasized
            )
        }
    }
}
