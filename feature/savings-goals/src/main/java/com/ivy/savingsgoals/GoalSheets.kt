package com.ivy.savingsgoals

import androidx.compose.foundation.layout.offset
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight // kit-ok: for the styles below
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ivy.data.db.entity.SavingsGoalEntity
import com.ivy.legacy.ui.kit.rememberKitEntry
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitRadius
import com.ivy.ui.kit.component.KitPill
import com.ivy.ui.kit.component.KitTile
import com.ivy.ui.kit.frame.ConfirmPopup
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalKitOverlay
import com.ivy.ui.kit.frame.SheetLink
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.input.AccountSheet
import com.ivy.ui.kit.input.AmountSheet
import com.ivy.ui.kit.input.IconSheet
import com.ivy.ui.kit.input.KitChoice
import com.ivy.ui.kit.input.TextSheet
import com.ivy.ui.kit.input.rememberMissingField
import com.ivy.ui.kit.kitFade
import com.ivy.ui.kit.model.AccountUi
import com.ivy.ui.kit.model.KitEntry
import kotlinx.coroutines.launch
import java.util.UUID

/** The link of a sheet stands this much nearer to what is right of it. */
internal val LinkPastSide = 3.dp

private const val NameMax = 26
private const val LineHeight = 1.3f
private const val LineSize = 14.5f
private const val LineSpacing = -.015f
private const val SwapMillis = 180
private const val BlinkMillis = 260
private const val BlinkFrom = .25f
private val PopupTileSize = 60.dp
private val NameTileSize = 56.dp
private val LineMin = 44.dp
private val LineTop = 6.dp
private val LineBottom = 12.dp
private val PillGap = 12.dp
private val PillBelow = 4.dp

/** The sheet or the popup that is open over the page of one goal. */
@Composable
internal fun GoalSheets(
    data: GoalsData,
    goal: SavingsGoalEntity,
    account: AccountUi,
    sheet: GoalSheet,
    isTaking: Boolean,
    prefill: Double,
    actions: GoalActions,
    onSheet: (GoalSheet) -> Unit,
    onSwap: () -> Unit,
    onMoney: () -> Unit,
) {
    val close = { onSheet(GoalSheet.None) }
    var typedName by rememberSaveable { mutableStateOf("") }
    when (sheet) {
        GoalSheet.Money -> {
            val entry = rememberKitEntry(
                value = prefill,
                currency = account.currency,
                replaces = true
            )
            MoneySheet(
                data = data,
                goal = goal,
                account = account,
                isTaking = isTaking,
                entry = entry,
                onSwap = onSwap,
                onTransfer = actions.transfer,
                onSave = { amount ->
                    onMoney()
                    actions.change { it.plus(if (isTaking) -amount else amount) }
                    close()
                    if (isTaking) actions.taken(account.id, amount)
                },
                onDismiss = close
            )
        }

        GoalSheet.Name -> TextSheet(
            title = stringResource(R.string.k3_common_name),
            value = goal.name,
            onSave = { name ->
                actions.change { it.copy(name = name.trim()) }
                close()
            },
            onDismiss = close,
            max = NameMax,
            before = { text ->
                NameIcon(goal) {
                    typedName = text
                    onSheet(GoalSheet.Icon)
                }
            }
        )

        GoalSheet.Icon -> IconSheet(
            selected = goal.icon,
            onPick = { picked ->
                val name = typedName.trim()
                actions.change { it.copy(name = name.ifEmpty { it.name }, icon = picked.id) }
                close()
            },
            onDismiss = close
        )

        GoalSheet.Target -> AmountSheet(
            title = stringResource(R.string.k3_goal_target),
            entry = rememberKitEntry(
                value = goal.amount,
                currency = account.currency,
                replaces = true
            ),
            onSave = { target ->
                actions.change { it.copy(amount = target) }
                close()
            },
            onDismiss = close
        )

        GoalSheet.PerMonth -> PerMonthSheet(goal, account, actions, close)

        GoalSheet.Deadline -> DeadlineSheet(
            selected = goal.month(),
            today = kitNow().toLocalDate(),
            onPick = { month ->
                actions.change { it.copy(deadlineEpochDay = month?.lastEpochDay()) }
                close()
            },
            onDismiss = close
        )

        GoalSheet.Account -> MoveSheet(data, goal, actions, close)
        GoalSheet.Delete -> DeletePopup(
            goal = goal,
            onConfirm = {
                actions.delete(goal)
                close()
            },
            onDismiss = close
        )

        GoalSheet.None -> Unit
    }
}

/** A tap in the sheet of the name opens the icons in its place. */
@Composable
private fun NameIcon(goal: SavingsGoalEntity, onClick: () -> Unit) {
    val description = stringResource(R.string.k3_common_a11y_change_icon)
    KitTile(
        tile = rememberGoalTile(goal.icon, goal.name),
        modifier = Modifier
            .clip(KitRadius.Row)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .semantics { contentDescription = description },
        size = NameTileSize
    )
}

@Composable
private fun PerMonthSheet(
    goal: SavingsGoalEntity,
    account: AccountUi,
    actions: GoalActions,
    onDismiss: () -> Unit,
) {
    val today = kitNow().toLocalDate()
    val now = pace(goal, account.currency, today) as? Pace.PerMonth
    AmountSheet(
        title = stringResource(R.string.k3_common_per_month),
        entry = rememberKitEntry(
            value = now?.value ?: 0.0,
            currency = account.currency,
            replaces = true
        ),
        onSave = { perMonth ->
            val month = deadlineFor(goal.amount - goal.kept, perMonth, today)
            actions.change { it.copy(deadlineEpochDay = month.lastEpochDay()) }
            onDismiss()
        },
        onDismiss = onDismiss
    )
}

@Composable
private fun MoveSheet(
    data: GoalsData,
    goal: SavingsGoalEntity,
    actions: GoalActions,
    onDismiss: () -> Unit,
) {
    val overlay = LocalKitOverlay.current
    val noRate = stringResource(R.string.k3_common_no_rate)
    val freeOnly = stringResource(R.string.k3_goal_free_only)
    val moves = data.accounts.associate { it.id to data.move(goal, it) }
    val free = moves.values.filterIsInstance<Move.NotEnough>()
        .associate { it.account.id to money(it.free, it.account.currency) }
    AccountSheet(
        accounts = data.accounts,
        choice = KitChoice.One(goal.accountId) { id ->
            val move = moves[id]
            if (id != null && id != goal.accountId) {
                when (move) {
                    is Move.Done -> actions.change { move.goal }
                    is Move.NotEnough -> overlay.show(
                        KitToast(
                            freeOnly.format(free[id], move.account.name),
                            isError = true
                        )
                    )

                    else -> overlay.show(KitToast(noRate, isError = true))
                }
            }
            onDismiss()
        },
        onDismiss = onDismiss
    )
}

@Composable
private fun DeletePopup(goal: SavingsGoalEntity, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val tile = rememberGoalTile(goal.icon, goal.name)
    ConfirmPopup(
        title = stringResource(R.string.k3_goal_delete_title, goal.name),
        confirm = stringResource(R.string.k3_common_delete),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        text = if (goal.kept > 0) stringResource(R.string.k3_goal_delete_text) else null,
        item = { KitTile(tile, size = PopupTileSize) }
    )
}

/** Nabung and Ambil. What does not fit stays in the sheet. */
@Composable
internal fun MoneySheet(
    data: GoalsData,
    goal: SavingsGoalEntity,
    account: AccountUi,
    isTaking: Boolean,
    entry: KitEntry,
    onSwap: () -> Unit,
    onTransfer: (UUID, UUID, Double?) -> Unit,
    onSave: (Double) -> Unit,
    onDismiss: () -> Unit,
) {
    val limit = if (isTaking) goal.kept else data.free(account.id)
    val input = entry.value ?: 0.0
    val isShort = input > limit || !isTaking && limit <= 0
    val shake = rememberMissingField()
    val blink = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val save = stringResource(R.string.k3_goal_save)
    val take = stringResource(R.string.k3_goal_take)
    AmountSheet(
        title = if (isTaking) take else save,
        entry = entry,
        onSave = { amount ->
            if (amount > limit) {
                shake.ask(save)
                scope.launch {
                    blink.snapTo(BlinkFrom)
                    blink.animateTo(1f, kitFade(BlinkMillis))
                }
            } else {
                onSave(amount)
            }
        },
        onDismiss = onDismiss,
        ok = if (isTaking) take else stringResource(R.string.k3_common_add),
        action = {
            if (goal.kept > 0) SheetLink(if (isTaking) save else take, onSwap, Modifier.offset(x = LinkPastSide))
        },
        below = {
            val source = data.transferSource(account.id).takeUnless { isTaking }
            FreeLine(
                usual = if (isTaking) "" else usualText(account, limit),
                short = shortText(goal, account, isTaking, limit),
                isShort = isShort,
                alpha = { blink.value },
                onTransfer = source?.let { from ->
                    {
                        val missing = data.transferAmount(
                            missing = input - limit,
                            from = account.currency,
                            to = from.currency
                        )
                        onTransfer(from.id, account.id, missing)
                    }
                }
            )
        }
    )
}

@Composable
private fun usualText(account: AccountUi, free: Double): String = if (free > 0) {
    stringResource(R.string.k3_goal_free, money(free, account.currency), account.name)
} else {
    emptyText(account)
}

@Composable
private fun emptyText(account: AccountUi): String = if ((account.balance ?: 0.0) <= 0) {
    stringResource(R.string.k3_goal_account_empty, account.name)
} else {
    stringResource(R.string.k3_goal_free_none, account.name)
}

@Composable
private fun shortText(
    goal: SavingsGoalEntity,
    account: AccountUi,
    isTaking: Boolean,
    limit: Double,
): String = when {
    isTaking -> stringResource(
        R.string.k3_goal_take_only,
        money(limit, account.currency),
        goal.name
    )

    limit > 0 -> stringResource(
        R.string.k3_goal_free_only,
        money(limit, account.currency),
        account.name
    )

    else -> emptyText(account)
}

/**
 * The two texts lie on each other, so the line is as high as the higher one from the start and
 * does not move while typing.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FreeLine(
    usual: String,
    short: String,
    isShort: Boolean,
    alpha: () -> Float,
    onTransfer: (() -> Unit)?,
) {
    val shown by animateFloatAsState(if (isShort) 1f else 0f, kitFade(SwapMillis), label = "free")
    val k = Kit.window.k
    val usualStyle = Kit.type.style(LineSize, k, LineHeight, FontWeight.Medium, LineSpacing) // kit-ok: the line
    val shortStyle = Kit.type.style(LineSize, k, LineHeight, FontWeight.SemiBold, LineSpacing) // kit-ok: the line
    Box(
        Modifier
            .fillMaxWidth()
            .padding(top = LineTop, bottom = LineBottom)
            .heightIn(min = LineMin)
            .semantics { liveRegion = LiveRegionMode.Polite },
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = usual,
            modifier = Modifier
                .graphicsLayer { this.alpha = 1f - shown }
                .then(if (isShort) Modifier.clearAndSetSemantics {} else Modifier),
            style = usualStyle.copy(color = Kit.colors.on2, textAlign = TextAlign.Center),
        )
        FlowRow(
            modifier = Modifier
                .graphicsLayer { this.alpha = shown * alpha() }
                .then(if (isShort) Modifier else Modifier.clearAndSetSemantics {}),
            horizontalArrangement = Arrangement.spacedBy(PillGap, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(PillBelow),
        ) {
            BasicText(
                text = short,
                modifier = Modifier.align(Alignment.CenterVertically),
                style = shortStyle.copy(color = Kit.colors.on, textAlign = TextAlign.Center),
            )
            if (onTransfer != null) {
                KitPill(
                    text = stringResource(R.string.k3_common_transfer),
                    onClick = onTransfer,
                    modifier = Modifier.align(Alignment.CenterVertically),
                    // Not there for the finger while it is not there for the eye
                    enabled = isShort,
                )
            }
        }
    }
}
