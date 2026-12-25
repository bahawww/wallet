package com.ivy.main

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ivy.design.system.action
import com.ivy.design.system.sheet
import com.ivy.ui.R
import com.ivy.ui.component.floatingShadow
import com.ivy.ui.motion.movement

private const val MenuMillis = 300
private val HiddenOffset = 24.dp

private enum class AddMenuItem(
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
    val action: (AddActions) -> (() -> Unit)?,
) {
    FromTemplate(R.string.from_template, R.drawable.ic_line_bookmark, { it.fromTemplate }),
    PlannedPayment(R.string.planned_payments, R.drawable.ic_planned_payments, { it.plannedPayment }),
    Transfer(R.string.transfer, R.drawable.ic_transfer, { it.transfer }),
    Income(R.string.income, R.drawable.ic_income, { it.income }),
    Expense(R.string.expense, R.drawable.ic_expense, { it.expense }),
}

/**
 * The actions slide up above the add button and go back the same way. When they are [prepared] they
 * already exist while the menu is closed, so opening it takes less time.
 */
@Composable
fun AddMenu(
    state: AddMenuState,
    actions: AddActions,
    modifier: Modifier = Modifier,
    prepared: Boolean = false,
) {
    val expanded = state.expanded
    // Comes after the handlers of the screens, so back closes the menu first
    if (expanded) BackHandler { state.expanded = false }

    val items = remember(actions) { AddMenuItem.entries.filter { it.action(actions) != null } }
    val progress = animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = movement(MenuMillis),
        label = "add menu"
    )
    val visible by remember { derivedStateOf { progress.value > 0f } }
    val shown = expanded || visible
    if (!shown && !prepared) return

    val latestState by rememberUpdatedState(state)
    Column(
        modifier = modifier
            .fillMaxSize()
            .placedOnlyIf { shown }
            .pointerInput(Unit) { detectTapGestures { latestState.expanded = false } }
            .verticalScroll(rememberScrollState(), reverseScrolling = true)
            .systemBarsPadding()
            .padding(start = 24.dp, top = 16.dp, end = 24.dp, bottom = AddButtonSize + AddMargin + 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Bottom),
        horizontalAlignment = Alignment.End
    ) {
        items.forEach { item ->
            AddMenuPill(
                item = item,
                progress = { progress.value },
                enabled = expanded,
                onClick = {
                    state.expanded = false
                    item.action(actions)?.invoke()
                }
            )
        }
    }
}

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
            .graphicsLayer {
                val shown = progress()
                alpha = shown
                translationY = (1f - shown) * HiddenOffset.toPx()
            }
            .floatingShadow(CircleShape),
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = colors.sheet,
        contentColor = colors.onSurface
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 56.dp)
                .padding(start = 18.dp, end = 24.dp, top = 8.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                modifier = Modifier.size(24.dp),
                painter = painterResource(item.icon),
                contentDescription = null
            )
            Text(
                text = stringResource(item.label),
                style = MaterialTheme.typography.action.copy(
                    fontSize = MaterialTheme.typography.titleMedium.fontSize
                )
            )
        }
    }
}
