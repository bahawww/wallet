package com.ivy.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.ivy.legacy.data.model.MainTab
import com.ivy.ui.R
import com.ivy.ui.motion.Backdrop
import com.ivy.ui.motion.floatsAboveContainers
import com.ivy.wallet.ui.theme.modal.AddModalBackHandling
import java.util.UUID

internal val DockHeight = 64.dp
internal val DockMargin = 16.dp
private val DockSideMargin = 12.dp
private val DockGap = 8.dp
private const val DockShadowAlpha = 0.18f

@Immutable
class AddActions(
    val expense: () -> Unit,
    val income: () -> Unit,
    val transfer: () -> Unit,
    val plannedPayment: () -> Unit,
    /** Null while there is no template. */
    val fromTemplate: (() -> Unit)?,
)

/** The floating tabs with the add button beside them, and the add menu above. */
@Composable
fun BoxScope.BottomBar(
    tab: MainTab,
    backdrop: Backdrop,
    menuExpanded: Boolean,
    menuPrepared: Boolean,
    setMenuExpanded: (Boolean) -> Unit,
    selectTab: (MainTab) -> Unit,
    addActions: AddActions,
    showAddAccountModal: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    AddModalBackHandling(
        modalId = remember { UUID.randomUUID() },
        visible = menuExpanded
    ) {
        setMenuExpanded(false)
    }

    AddMenu(
        expanded = menuExpanded,
        prepared = menuPrepared,
        actions = addActions,
        close = { setMenuExpanded(false) }
    )

    Row(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .floatsAboveContainers()
            .navigationBarsPadding()
            .padding(horizontal = DockSideMargin, vertical = DockMargin),
        horizontalArrangement = Arrangement.spacedBy(DockGap)
    ) {
        DockTabs(
            modifier = Modifier.weight(1f, fill = false),
            selected = tab,
            backdrop = backdrop,
            onSelect = {
                setMenuExpanded(false)
                if (it != tab) {
                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    selectTab(it)
                }
            }
        )
        val addsAccount = tab == MainTab.ACCOUNTS
        AddButton(
            expanded = menuExpanded,
            label = stringResource(
                when {
                    addsAccount -> R.string.add_account
                    menuExpanded -> R.string.close
                    else -> R.string.add_new
                }
            ),
            swipeActions = addActions.takeUnless { addsAccount },
            onClick = {
                if (addsAccount) {
                    showAddAccountModal()
                } else {
                    if (!menuExpanded) {
                        haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                    }
                    setMenuExpanded(!menuExpanded)
                }
            }
        )
    }
}

internal fun Modifier.dockShadow(shape: Shape, color: Color): Modifier = dropShadow(
    shape = shape,
    shadow = Shadow(
        radius = 16.dp,
        color = color,
        offset = DpOffset(x = 0.dp, y = 4.dp),
        alpha = DockShadowAlpha
    )
)
