package com.ivy.main

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButtonDefaults.animateIcon
import androidx.compose.material3.animateFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ivy.legacy.data.model.MainTab
import com.ivy.legacy.utils.clickableNoIndication
import com.ivy.legacy.utils.rememberInteractionSource
import com.ivy.ui.R
import com.ivy.wallet.ui.theme.modal.AddModalBackHandling
import java.util.UUID
import kotlin.math.abs

private const val ScrimAlpha = 0.32f
private const val PlusToCrossDegrees = 45f

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BoxScope.BottomBar(
    tab: MainTab,
    addButtonVisible: Boolean,
    selectTab: (MainTab) -> Unit,

    onAddIncome: () -> Unit,
    onAddExpense: () -> Unit,
    onAddTransfer: () -> Unit,
    onAddPlannedPayment: () -> Unit,

    showAddAccountModal: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    AddModalBackHandling(
        modalId = remember { UUID.randomUUID() },
        visible = expanded
    ) {
        expanded = false
    }

    AnimatedVisibility(
        visible = expanded,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = ScrimAlpha))
                .clickableNoIndication(rememberInteractionSource()) {
                    expanded = false
                }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .align(Alignment.BottomCenter),
    ) {
        when (tab) {
            MainTab.HOME -> AddTransactionMenu(
                expanded = expanded,
                buttonVisible = addButtonVisible || expanded,
                setExpanded = { expanded = it },
                onAddIncome = onAddIncome,
                onAddExpense = onAddExpense,
                onAddTransfer = onAddTransfer,
                onAddPlannedPayment = onAddPlannedPayment,
            )

            MainTab.ACCOUNTS -> HideableButton(
                modifier = Modifier
                    .align(Alignment.End)
                    .padding(16.dp),
                visible = addButtonVisible
            ) {
                FloatingActionButton(
                    modifier = Modifier.testTag("fab_add"),
                    onClick = showAddAccountModal
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = stringResource(R.string.add_account)
                    )
                }
            }

            MainTab.MORE -> {}
        }

        ShortNavigationBar {
            Tab(
                icon = R.drawable.ic_home,
                name = stringResource(R.string.home),
                selected = tab == MainTab.HOME
            ) {
                expanded = false
                selectTab(MainTab.HOME)
            }
            Tab(
                icon = R.drawable.ic_accounts,
                name = stringResource(R.string.accounts),
                selected = tab == MainTab.ACCOUNTS
            ) {
                expanded = false
                selectTab(MainTab.ACCOUNTS)
            }
            Tab(
                icon = R.drawable.ic_more,
                name = stringResource(R.string.more),
                selected = tab == MainTab.MORE
            ) {
                expanded = false
                selectTab(MainTab.MORE)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ColumnScope.AddTransactionMenu(
    expanded: Boolean,
    buttonVisible: Boolean,
    setExpanded: (Boolean) -> Unit,
    onAddIncome: () -> Unit,
    onAddExpense: () -> Unit,
    onAddTransfer: () -> Unit,
    onAddPlannedPayment: () -> Unit,
) {
    val toggleLabel = stringResource(if (expanded) R.string.close else R.string.add_new)

    FloatingActionButtonMenu(
        modifier = Modifier.align(Alignment.End),
        expanded = expanded,
        button = {
            HideableButton(visible = buttonVisible) {
                ToggleFloatingActionButton(
                    modifier = Modifier
                        .quickAddGestures(
                            onSwipeUp = onAddExpense,
                            onSwipeUpLeft = onAddIncome,
                            onSwipeUpRight = onAddTransfer
                        )
                        .testTag("fab_add"),
                    checked = expanded,
                    onCheckedChange = setExpanded
                ) {
                    Icon(
                        modifier = Modifier
                            .rotate(checkedProgress * PlusToCrossDegrees)
                            .animateIcon({ checkedProgress }),
                        imageVector = Icons.Filled.Add,
                        contentDescription = toggleLabel
                    )
                }
            }
        }
    ) {
        val menuItem: @Composable (Int, Int, () -> Unit) -> Unit = { label, icon, action ->
            FloatingActionButtonMenuItem(
                onClick = {
                    setExpanded(false)
                    action()
                },
                text = { Text(stringResource(label)) },
                icon = {
                    Icon(
                        modifier = Modifier.size(24.dp),
                        painter = painterResource(icon),
                        contentDescription = null
                    )
                }
            )
        }
        menuItem(R.string.add_planned_payment, R.drawable.ic_planned_payments, onAddPlannedPayment)
        menuItem(R.string.transfer, R.drawable.ic_transfer, onAddTransfer)
        menuItem(R.string.add_income, R.drawable.ic_income, onAddIncome)
        menuItem(R.string.add_expense, R.drawable.ic_expense, onAddExpense)
    }
}

/**
 * [animateFloatingActionButton] shrinks a hidden button to zero size, but taps and TalkBack still
 * reach it. This layout does not place the hidden button, so they do not.
 */
@Composable
private fun HideableButton(
    visible: Boolean,
    modifier: Modifier = Modifier,
    button: @Composable () -> Unit,
) {
    Layout(
        modifier = modifier,
        content = {
            Box(Modifier.animateFloatingActionButton(visible, Alignment.BottomEnd)) {
                button()
            }
        }
    ) { measurables, constraints ->
        val placeable = measurables.single().measure(constraints)
        layout(placeable.width, placeable.height) {
            if (placeable.width > 0) placeable.place(0, 0)
        }
    }
}

/** Swipe up from the button to skip the menu: straight up, up-left or up-right. */
@Composable
private fun Modifier.quickAddGestures(
    onSwipeUp: () -> Unit,
    onSwipeUpLeft: () -> Unit,
    onSwipeUpRight: () -> Unit,
): Modifier {
    val swipeUp by rememberUpdatedState(onSwipeUp)
    val swipeUpLeft by rememberUpdatedState(onSwipeUpLeft)
    val swipeUpRight by rememberUpdatedState(onSwipeUpRight)

    return pointerInput(Unit) {
        val horizontalThreshold = 40
        val verticalThreshold = 60
        var dragOffset = Offset.Zero
        var handled = false

        detectDragGestures(
            onDragStart = {
                dragOffset = Offset.Zero
                handled = false
            },
            onDrag = { _, dragAmount ->
                dragOffset += dragAmount
                if (!handled && dragOffset.y < -verticalThreshold) {
                    handled = true
                    when {
                        abs(dragOffset.x) <= horizontalThreshold -> swipeUp()
                        dragOffset.x < 0 -> swipeUpLeft()
                        else -> swipeUpRight()
                    }
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Tab(
    @DrawableRes icon: Int,
    name: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    ShortNavigationBarItem(
        modifier = Modifier.testTag(name.lowercase()),
        selected = selected,
        onClick = onClick,
        icon = {
            Icon(
                modifier = Modifier.size(24.dp),
                painter = painterResource(icon),
                contentDescription = null
            )
        },
        label = { Text(name) }
    )
}
