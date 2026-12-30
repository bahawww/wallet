package com.ivy.accounts

import android.view.View
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ivy.navigation.TransactionsScreen
import com.ivy.navigation.isPaneSelected
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitHaptic
import com.ivy.ui.kit.benda.AccountStack
import com.ivy.ui.kit.component.DayHeader
import com.ivy.ui.kit.frame.sharedFly
import com.ivy.ui.kit.kitHaptic
import com.ivy.ui.kit.model.AccountUi
import java.util.UUID
import kotlinx.collections.immutable.ImmutableList

private val OutsideTop = 36.dp
private val EmptyRadius = 20.dp
private val EmptyLine = 1.5.dp
private val EmptyDash = 3.dp
private val EmptyDashGap = 2.dp
private val EmptyIcon = 24.dp
private val EmptyIconGap = 8.dp

/** How long a finger rests on a card before "Urutkan" opens, and how far it may move until then. */
private const val HoldCard = 420L
private val HoldSlop = 8.dp

/** The accounts in the total, and under them those that are kept out of it. */
@Composable
internal fun AccountStacks(
    state: AccountsState,
    onAccount: (UUID) -> Unit,
    onHold: (() -> Unit)?,
) {
    val (inTotal, outside) = sortRows(state.accounts)
    Column {
        if (inTotal.isNotEmpty()) {
            Stack(inTotal, state, onAccount, onHold)
        }
        if (outside.isNotEmpty()) {
            DayHeader(title = stringResource(R.string.k3_account_outside), top = OutsideTop)
            Stack(outside, state, onAccount, onHold)
        }
    }
}

/** [accounts] from back to front. */
@Composable
private fun Stack(
    accounts: ImmutableList<AccountUi>,
    state: AccountsState,
    onAccount: (UUID) -> Unit,
    onHold: (() -> Unit)?,
) {
    val sortLabel = stringResource(R.string.k3_common_sort)
    val view = LocalView.current
    val hold by rememberUpdatedState(onHold)
    AccountStack(
        cards = accounts.map { accountFace(it, state.baseCurrency) },
        m = cardMetrics(state.isCompact),
        dark = Kit.colors.isDark,
        font = Kit.type.font,
        onCard = { onAccount(UUID.fromString(it.key)) },
        cardModifier = { face ->
            val fly = Modifier.sharedFly("cd-${face.key}", above = false)
            val lifted = isPaneSelected {
                it is TransactionsScreen && it.accountId?.toString() == face.key
            }
            val mark = if (lifted) fly.offset(y = (-4).dp) else fly
            if (onHold == null) mark else mark.holdToSort(sortLabel, view) { hold?.invoke() }
        },
    )
}

/**
 * Seen before the tap of the card: once the hold counts, the rest of the gesture is taken, so the
 * card does not open.
 */
private fun Modifier.holdToSort(label: String, view: View, onHold: () -> Unit): Modifier =
    pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val ended = withTimeoutOrNull(HoldCard) {
                do {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes
                        .firstOrNull { it.id == down.id }
                    val stays = change != null && change.pressed && !change.isConsumed &&
                        (change.position - down.position).getDistance() <= HoldSlop.toPx()
                } while (stays)
            }
            if (ended == null) {
                view.kitHaptic(KitHaptic.Hold)
                onHold()
                do {
                    val changes = awaitPointerEvent(PointerEventPass.Initial).changes
                    changes.forEach { it.consume() }
                } while (changes.any { it.pressed })
            }
        }
    }.semantics {
        customActions = listOf(
            CustomAccessibilityAction(label) {
                onHold()
                true
            }
        )
    }

/** Without any account: the place of the first card, as high as a whole one. */
@Composable
internal fun AddAccountCard(isCompact: Boolean, onClick: () -> Unit) {
    val colors = Kit.colors
    val metrics = cardMetrics(isCompact)
    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    Box(
        Modifier
            .fillMaxWidth()
            .height(metrics.full)
            .drawBehind {
                val line = EmptyLine.toPx()
                val radius = CornerRadius(EmptyRadius.toPx())
                if (isPressed) drawRoundRect(colors.sf, cornerRadius = radius)
                drawRoundRect(
                    color = colors.on4,
                    topLeft = Offset(line / 2, line / 2),
                    size = Size(size.width - line, size.height - line),
                    cornerRadius = radius,
                    style = Stroke(
                        width = line,
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(EmptyDash.toPx(), EmptyDashGap.toPx())
                        ),
                    ),
                )
            }
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(EmptyIconGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(R.drawable.kit_card),
                contentDescription = null,
                modifier = Modifier.size(EmptyIcon),
                colorFilter = ColorFilter.tint(colors.on2),
            )
            BasicText(
                text = stringResource(R.string.k3_account_add),
                style = Kit.type.row.copy(color = colors.on2),
            )
        }
    }
}
