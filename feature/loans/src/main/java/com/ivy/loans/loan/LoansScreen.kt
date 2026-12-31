package com.ivy.loans.loan

import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight // kit-ok: for Kit.type.style
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.ivy.data.model.LoanType
import com.ivy.loans.SlipHead
import com.ivy.loans.SlipSizes
import com.ivy.loans.SlipText
import com.ivy.loans.couponsOf
import com.ivy.loans.dueDates
import com.ivy.loans.isSlipStacked
import com.ivy.loans.loanTile
import com.ivy.loans.slipSizes
import com.ivy.navigation.EditLoanScreen
import com.ivy.navigation.LoanDetailsScreen
import com.ivy.navigation.LoansScreen
import com.ivy.navigation.Screen
import com.ivy.navigation.isPaneSelected
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.ShadowLayerRoom
import com.ivy.ui.kit.benda.Coupon
import com.ivy.ui.kit.benda.LoanTicket
import com.ivy.ui.kit.benda.PaperInk
import com.ivy.ui.kit.benda.SharedLoanTicket
import com.ivy.ui.kit.component.BigNumber
import com.ivy.ui.kit.component.BigPlace
import com.ivy.ui.kit.component.BigUnit
import com.ivy.ui.kit.component.KitRow
import com.ivy.ui.kit.component.PlainTile
import com.ivy.ui.kit.component.Segmented
import com.ivy.ui.kit.component.bottom
import com.ivy.ui.kit.component.kitPressScale
import com.ivy.ui.kit.frame.BarIcon
import com.ivy.ui.kit.frame.HiddenDots
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.KitReorder
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalAmountsHidden
import com.ivy.ui.kit.frame.LocalKitOverlay
import com.ivy.ui.kit.frame.PageAdd
import com.ivy.ui.kit.frame.Skeleton
import com.ivy.ui.kit.frame.SkeletonRows
import com.ivy.ui.kit.frame.SortGroup
import com.ivy.ui.kit.frame.SortSheet
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.frame.paneMark
import com.ivy.ui.kit.frame.rememberKitReorder
import com.ivy.ui.kit.frame.rememberKitScroll
import com.ivy.ui.kit.frame.sharedFly
import com.ivy.ui.kit.frame.spokenMoney
import com.ivy.ui.kit.kitAmount
import com.ivy.ui.kit.kitFade
import com.ivy.ui.kit.kitShadowLayer
import com.ivy.ui.kit.kitShort
import com.ivy.ui.kit.model.OptionUi
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import java.math.BigDecimal
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlin.math.roundToInt

private const val Gap = 14
private const val FadeMillis = 260
private const val PanelMillis = 320
private const val TurnMillis = 300
private const val TurnedDegrees = 180f
private const val OtherSize = 17f
private const val OtherLine = 1.3f
private const val OtherSpacing = -.03f
private const val Ghosts = 3
private val TicketGap = Gap.dp
private val BeforePaid = 4.dp
private val PaidTop = 6.dp
private val ChevronSize = 18.dp
private val ChevronGap = 8.dp
private val PageSides = 40.dp
private val NarrowContent = 340.dp
private val OthersGap = 8.dp
private val OthersSpace = 16.dp
private val OthersBottom = 26.dp
private val DropFrom = 8.dp

private val Sides = listOf(LoanType.LEND, LoanType.BORROW)

private const val TextOutEnd = .45f

/**
 * Alpha values for an outgoing and incoming layer during a side cross-fade ([progress] 0 -> 1).
 * The sum is always >= 1f so no frame is ever empty. When [bothHaveShape] is true, the outgoing
 * layer stays opaque at 1f underneath so paper never lets the background bleed through.
 */
internal data class CrossfadeAlphas(val outAlpha: Float, val inAlpha: Float)

internal fun sideCrossfadeAlphas(progress: Float, bothHaveShape: Boolean): CrossfadeAlphas {
    val t = progress.coerceIn(0f, 1f)
    return if (bothHaveShape) {
        CrossfadeAlphas(outAlpha = 1f, inAlpha = t)
    } else {
        CrossfadeAlphas(outAlpha = 1f - t, inAlpha = t)
    }
}

/**
 * Non-overlapping text alphas for a side transition ([progress] 0 -> 1): outgoing text finishes
 * fading out before incoming text starts fading in, so two labels never overlap into dirty text.
 */
internal fun nonOverlapTextAlphas(progress: Float): CrossfadeAlphas {
    val t = progress.coerceIn(0f, 1f)
    return CrossfadeAlphas(
        outAlpha = (1f - t / TextOutEnd).coerceIn(0f, 1f),
        inAlpha = ((t - TextOutEnd) / (1f - TextOutEnd)).coerceIn(0f, 1f),
    )
}

/** "Utang" (layar/utang.md). */
@Composable
fun LoansScreen(@Suppress("UnusedParameter") screen: LoansScreen) {
    val viewModel: LoanViewModel = screenScopedViewModel()
    val nav = navigation()
    LoansPage(
        state = viewModel.uiState(),
        onEvent = viewModel::onEvent,
        onOpen = { nav.navigateTo(it) },
        onBack = { nav.back() },
    )
}

@Immutable
private class SideSnapshots(
    val position: State<Float>,
    private val switching: State<Boolean>,
    private val current: LoanScreenState,
    private val saved: Map<LoanType, LoanScreenState>,
) {
    val isSwitching: Boolean
        get() = switching.value

    fun stateOf(side: LoanType): LoanScreenState? =
        if (side == current.side) current else saved[side]

    fun hasEmpty(): Boolean =
        if (isSwitching) {
            Sides.any { side -> isEmptySide(stateOf(side)) }
        } else {
            isEmptySide(current)
        }

    fun hasPaid(): Boolean =
        if (isSwitching) {
            Sides.any { side -> hasPaidSide(stateOf(side)) }
        } else {
            hasPaidSide(current)
        }

    fun hasOthers(): Boolean =
        if (isSwitching) {
            Sides.any { side -> hasOthersSide(stateOf(side)) }
        } else {
            hasOthersSide(current)
        }

    private fun isEmptySide(s: LoanScreenState?): Boolean =
        s != null && !s.isLoading && s.open.isEmpty() && s.paidOff.isEmpty()

    private fun hasPaidSide(s: LoanScreenState?): Boolean =
        s != null && !s.isLoading && s.paidOff.isNotEmpty()

    private fun hasOthersSide(s: LoanScreenState?): Boolean =
        s != null && !s.isLoading && s.totals.size > 1
}

@Composable
private fun rememberSideSnapshots(state: LoanScreenState): SideSnapshots {
    val lastBySide = remember { HashMap<LoanType, LoanScreenState>() }
    if (state.isLoading) lastBySide.clear() else lastBySide[state.side] = state
    val targetPos = if (state.side == LoanType.BORROW) 1f else 0f
    val isCalm = Kit.calm
    val position = animateFloatAsState(
        targetValue = targetPos,
        animationSpec = if (isCalm) snap() else kitFade(FadeMillis),
        label = "loanSidePos",
    )
    // Derive the boolean so reading isSwitching never recomposes the page on every animation frame
    val switching = remember(position, targetPos, isCalm) {
        derivedStateOf { !isCalm && position.value != targetPos }
    }
    return SideSnapshots(
        position = position,
        switching = switching,
        current = state,
        saved = lastBySide,
    )
}

@Composable
fun LoansPage(
    state: LoanScreenState,
    onEvent: (LoanScreenEvent) -> Unit,
    onOpen: (Screen) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    /** For a snapshot. */
    isPaidOpenAtStart: Boolean = false,
    isSortingAtStart: Boolean = false,
) {
    var isPaidOpen by rememberSaveable { mutableStateOf(isPaidOpenAtStart) }
    var isSorting by rememberSaveable { mutableStateOf(isSortingAtStart) }
    var order by remember(state.open) { mutableStateOf(state.open) }
    val save = rememberSaveOrder(onEvent)
    val scroll = rememberKitScroll()
    val reorder = rememberKitReorder(
        scroll = scroll,
        onMove = { from, to -> order = order.moved(from, to) },
        onDrop = { save(order.map { it.loan.id }) },
    )
    val sides = rememberSideSnapshots(state)
    val shown = Shown(state = state, open = order, slips = order.map { it.slip() }.toImmutableList())
    val paid = state.paidOff.map { it.slip() }
    val sizes = slipSizes(Kit.window.size.width - PageSides <= NarrowContent)
    val isStacked = isSlipStacked((shown.slips + paid).toImmutableList(), sizes, Kit.window.size.width - PageSides)
    val look = Look(sizes, isStacked)
    val add = { onOpen(EditLoanScreen(state.side)) }
    val open = { item: LoanItem -> onOpen(LoanDetailsScreen(item.loan.id, item.loan.type)) }

    PageAdd(add)
    KitPage(
        bar = { Bar(state, onBack, { isSorting = true }) },
        modifier = modifier,
        scroll = scroll,
    ) {
        item(key = "side") {
            Segmented(
                items = persistentListOf(
                    stringResource(R.string.k3_loan_lent),
                    stringResource(R.string.k3_loan_borrowed),
                ),
                selected = Sides.indexOf(state.side),
                onSelect = { onEvent(LoanScreenEvent.SetSide(Sides[it])) },
                description = stringResource(R.string.k3_loan_type_a11y),
            )
        }
        item(key = "number") { Total(state, sides) }
        if (sides.isSwitching) {
            switchingTickets(
                lendState = sides.stateOf(LoanType.LEND),
                borrowState = sides.stateOf(LoanType.BORROW),
                targetSide = state.side,
                position = { sides.position.value },
                look = look,
                onOpen = open,
            )
        } else {
            tickets(shown, look, reorder, open)
        }
        if (sides.hasEmpty()) {
            item(key = "empty") { EmptySideRow(state.side, sides, add) }
        }
        if (sides.hasPaid()) {
            item(key = "paid") {
                PaidSideSection(state.side, sides, look, isPaidOpen, { isPaidOpen = !isPaidOpen }, open)
            }
        }
    }
    if (isSorting) {
        Sort(
            open = order,
            onMove = { from, to ->
                order = order.moved(from, to)
                save(order.map { it.loan.id })
            },
            onDismiss = { isSorting = false },
        )
    }
}

/**
 * Shared slot paper invariant: while switching between two sides that both have a slip at index n,
 * exactly one paper object and one shadow are drawn at full rest alpha (1f).
 */
internal const val SharedSlotPaperCount = 1

internal const val SharedSlotShadowAlpha = 1f

/** Smooth height and alpha for a slot that exists on only one side ([visibility] in 0..1). */
internal fun singleSideVisibility(progress: Float, isBorrowSide: Boolean): Float {
    val t = progress.coerceIn(0f, 1f)
    return if (isBorrowSide) t else 1f - t
}

internal fun interpolatedSlotHeight(lendHeight: Float, borrowHeight: Float, progress: Float): Float {
    val t = progress.coerceIn(0f, 1f)
    return lendHeight + (borrowHeight - lendHeight) * t
}

private fun LoanScreenState?.isEmptyLoanSide(): Boolean =
    this != null && !isLoading && open.isEmpty() && paidOff.isEmpty()

@Composable
private fun EmptySideRow(side: LoanType, sides: SideSnapshots, onAdd: () -> Unit) {
    val lendEmpty = sides.stateOf(LoanType.LEND).isEmptyLoanSide()
    val borrowEmpty = sides.stateOf(LoanType.BORROW).isEmptyLoanSide()
    when {
        sides.isSwitching && lendEmpty != borrowEmpty -> {
            SingleEmptySideRow(
                side = side,
                isBorrowOnly = borrowEmpty,
                position = { sides.position.value },
                onAdd = onAdd,
            )
        }
        lendEmpty && borrowEmpty -> {
            KitRow(
                title = stringResource(R.string.k3_loan_first),
                tile = { PlainTile(R.drawable.kit_loan) },
                onClick = onAdd,
            )
        }
        else -> {
            SideCrossfade(target = side, sides = sides, shadowRoom = 0.dp) { shown ->
                if (sides.stateOf(shown).isEmptyLoanSide()) {
                    KitRow(
                        title = stringResource(R.string.k3_loan_first),
                        tile = { PlainTile(R.drawable.kit_loan) },
                        onClick = onAdd,
                    )
                }
            }
        }
    }
}

@Composable
private fun SingleEmptySideRow(
    side: LoanType,
    isBorrowOnly: Boolean,
    position: () -> Float,
    onAdd: () -> Unit,
) {
    val vis = { singleSideVisibility(position(), isBorrowSide = isBorrowOnly) }
    val isInteractive = (isBorrowOnly && side == LoanType.BORROW) || (!isBorrowOnly && side == LoanType.LEND)
    Box(
        Modifier
            .fillMaxWidth()
            .layout { measurable, constraints ->
                val v = vis()
                val placeable = measurable.measure(constraints)
                val height = (placeable.height * v).roundToInt()
                layout(placeable.width, height) { if (height > 0) placeable.place(0, 0) }
            }
            .graphicsLayer { alpha = vis() }
            .then(if (isInteractive) Modifier else Modifier.clearAndSetSemantics {}),
    ) {
        KitRow(
            title = stringResource(R.string.k3_loan_first),
            tile = { PlainTile(R.drawable.kit_loan) },
            onClick = { if (isInteractive) onAdd() },
        )
    }
}

private fun LoanScreenState?.hasPaidLoans(): Boolean =
    this != null && !isLoading && paidOff.isNotEmpty()

@Composable
private fun PaidSideSection(
    side: LoanType,
    sides: SideSnapshots,
    look: Look,
    isOpen: Boolean,
    onToggle: () -> Unit,
    onOpen: (LoanItem) -> Unit,
) {
    val lendState = sides.stateOf(LoanType.LEND)
    val borrowState = sides.stateOf(LoanType.BORROW)
    val lendHasPaid = lendState.hasPaidLoans()
    val borrowHasPaid = borrowState.hasPaidLoans()
    when {
        sides.isSwitching && lendHasPaid != borrowHasPaid -> {
            val isBorrowOnly = borrowHasPaid
            val shownState = (if (isBorrowOnly) borrowState else lendState) ?: return
            SinglePaidSideSection(
                shownState = shownState,
                isBorrowOnly = isBorrowOnly,
                isInteractive = isBorrowOnly == (side == LoanType.BORROW),
                position = { sides.position.value },
                look = look,
                isOpen = isOpen,
                onToggle = onToggle,
                onOpen = onOpen,
            )
        }
        sides.isSwitching && lendState != null && borrowState != null && lendHasPaid && borrowHasPaid -> {
            SwitchingPaidOff(
                lendState = lendState,
                borrowState = borrowState,
                targetSide = side,
                position = { sides.position.value },
                look = look,
                isOpen = isOpen,
                onToggle = onToggle,
                onOpen = onOpen,
            )
        }
        else -> {
            val shown = sides.stateOf(side)
            if (shown.hasPaidLoans()) {
                val paidState = shown ?: return
                PaidOff(
                    items = paidState.paidOff,
                    slips = paidState.paidOff.map { it.slip() }.toImmutableList(),
                    look = look,
                    isOpen = isOpen,
                    hasGap = paidState.open.isNotEmpty(),
                    onToggle = onToggle,
                    onOpen = onOpen,
                )
            }
        }
    }
}

@Composable
@Suppress("LongParameterList")
private fun SinglePaidSideSection(
    shownState: LoanScreenState,
    isBorrowOnly: Boolean,
    isInteractive: Boolean,
    position: () -> Float,
    look: Look,
    isOpen: Boolean,
    onToggle: () -> Unit,
    onOpen: (LoanItem) -> Unit,
) {
    val vis = { singleSideVisibility(position(), isBorrowSide = isBorrowOnly) }
    val sidePaid = shownState.paidOff.map { it.slip() }.toImmutableList()
    Box(
        Modifier
            .fillMaxWidth()
            .layout { measurable, constraints ->
                val v = vis()
                val placeable = measurable.measure(constraints)
                val height = (placeable.height * v).roundToInt()
                layout(placeable.width, height) { if (height > 0) placeable.place(0, 0) }
            }
            .kitShadowLayer(ShadowLayerRoom) { alpha = vis() }
            .then(if (isInteractive) Modifier else Modifier.clearAndSetSemantics {}),
    ) {
        PaidOff(
            items = shownState.paidOff,
            slips = sidePaid,
            look = look,
            isOpen = isOpen,
            hasGap = shownState.open.isNotEmpty(),
            onToggle = { if (isInteractive) onToggle() },
            onOpen = { if (isInteractive) onOpen(it) },
        )
    }
}

/** Keeps the "Lunas" row steady and shares one paper per expanded paid slot when both sides have paid loans. */
@Composable
@Suppress("LongParameterList")
private fun SwitchingPaidOff(
    lendState: LoanScreenState,
    borrowState: LoanScreenState,
    targetSide: LoanType,
    position: () -> Float,
    look: Look,
    isOpen: Boolean,
    onToggle: () -> Unit,
    onOpen: (LoanItem) -> Unit,
) {
    val turn = animateFloatAsState(
        targetValue = if (isOpen) TurnedDegrees else 0f,
        animationSpec = if (Kit.calm) snap() else kitFade(TurnMillis),
        label = "lunasSwitch",
    )
    val state = stringResource(
        if (isOpen) R.string.k3_common_a11y_expanded else R.string.k3_common_a11y_collapsed
    )
    val hasLendGap = lendState.open.isNotEmpty()
    val hasBorrowGap = borrowState.open.isNotEmpty()
    val lendCountMod = Modifier
        .graphicsLayer { alpha = nonOverlapTextAlphas(position()).outAlpha }
        .then(if (targetSide == LoanType.LEND) Modifier else Modifier.clearAndSetSemantics {})
    val borrowCountMod = Modifier
        .graphicsLayer { alpha = nonOverlapTextAlphas(position()).inAlpha }
        .then(if (targetSide == LoanType.BORROW) Modifier else Modifier.clearAndSetSemantics {})
    Column {
        if (hasLendGap || hasBorrowGap) {
            Box(
                Modifier.layout { measurable, constraints ->
                    val gapPx = BeforePaid.roundToPx()
                    val fromH = if (hasLendGap) gapPx else 0
                    val toH = if (hasBorrowGap) gapPx else 0
                    val h = (fromH + (toH - fromH) * position().coerceIn(0f, 1f)).roundToInt()
                    val placeable = measurable.measure(constraints.copy(minHeight = h, maxHeight = h))
                    layout(placeable.width, h) { placeable.place(0, 0) }
                }
            )
        }
        KitRow(
            title = stringResource(R.string.k3_loan_paid_off),
            modifier = Modifier.semantics { stateDescription = state },
            end = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(ChevronGap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(contentAlignment = Alignment.CenterEnd) {
                        BasicText(
                            text = lendState.paidOff.size.toString(),
                            modifier = lendCountMod,
                            style = Kit.type.amount.copy(color = Kit.colors.on2),
                        )
                        BasicText(
                            text = borrowState.paidOff.size.toString(),
                            modifier = borrowCountMod,
                            style = Kit.type.amount.copy(color = Kit.colors.on2),
                        )
                    }
                    Icon(
                        painter = painterResource(R.drawable.kit_down),
                        contentDescription = null,
                        tint = Kit.colors.on2,
                        modifier = Modifier
                            .size(ChevronSize)
                            .rotate(turn.value),
                    )
                }
            },
            onClick = onToggle,
        )
        if (isOpen) {
            val maxSlots = maxOf(lendState.paidOff.size, borrowState.paidOff.size)
            Column(Modifier.padding(top = PaidTop)) {
                for (index in 0 until maxSlots) {
                    SideTicketSlot(
                        lendItem = lendState.paidOff.getOrNull(index),
                        borrowItem = borrowState.paidOff.getOrNull(index),
                        targetSide = targetSide,
                        position = position,
                        look = look,
                        onOpen = onOpen,
                    )
                }
            }
        }
    }
}

private fun ImmutableList<LoanItem>.moved(from: Int, to: Int): ImmutableList<LoanItem> =
    toMutableList().apply { add(to, removeAt(from)) }.toImmutableList()

private class Shown(val state: LoanScreenState, val open: ImmutableList<LoanItem>, val slips: ImmutableList<SlipText>)

private class Look(val sizes: SlipSizes, val isStacked: Boolean)

/** Saves the new order; a failure says so and offers to try again. */
@Composable
private fun rememberSaveOrder(onEvent: (LoanScreenEvent) -> Unit): (List<UUID>) -> Unit {
    val overlay = LocalKitOverlay.current
    val notSaved = stringResource(R.string.k3_common_not_saved)
    val retry = stringResource(R.string.k3_common_retry)
    return remember(overlay, notSaved, retry, onEvent) {
        fun save(ids: List<UUID>) {
            onEvent(
                LoanScreenEvent.Reorder(ids) {
                    overlay.show(KitToast(notSaved, retry, isError = true) { save(ids) })
                }
            )
        }
        ::save
    }
}

/**
 * Transitions content between loan sides in the draw layer without recomposing per frame.
 * Uses non-overlapping text alphas so outgoing and incoming text never mash together, and
 * [kitShadowLayer] so shadows and outlines drawn outside ticket bounds are never clipped.
 */
@Composable
private fun SideCrossfade(
    target: LoanType,
    sides: SideSnapshots,
    shadowRoom: Dp,
    modifier: Modifier = Modifier,
    content: @Composable (LoanType) -> Unit,
) {
    if (!sides.isSwitching) {
        Box(modifier) { content(target) }
        return
    }
    Box(modifier) {
        Sides.forEach { side ->
            val isTarget = side == target
            val layer = if (shadowRoom > 0.dp) {
                Modifier.kitShadowLayer(shadowRoom) {
                    val alphas = nonOverlapTextAlphas(sides.position.value)
                    this.alpha = if (side == LoanType.LEND) alphas.outAlpha else alphas.inAlpha
                }
            } else {
                Modifier.graphicsLayer {
                    val alphas = nonOverlapTextAlphas(sides.position.value)
                    this.alpha = if (side == LoanType.LEND) alphas.outAlpha else alphas.inAlpha
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .zIndex(if (isTarget) 1f else 0f)
                    .then(layer)
                    .then(
                        if (isTarget) {
                            Modifier
                        } else {
                            Modifier
                                .clearAndSetSemantics {}
                                .pointerInput(Unit) {
                                    awaitPointerEventScope {
                                        while (true) {
                                            awaitPointerEvent(PointerEventPass.Initial)
                                                .changes
                                                .forEach { it.consume() }
                                        }
                                    }
                                }
                        }
                    ),
            ) {
                content(side)
            }
        }
    }
}

@Composable
private fun Bar(
    state: LoanScreenState,
    onBack: () -> Unit,
    onSort: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val total = state.totals.firstOrNull()?.takeUnless { state.isLoading }
    val showSort = state.isLoading || state.open.size > 1
    val sortAlpha = animateFloatAsState(
        targetValue = if (showSort) 1f else 0f,
        animationSpec = if (Kit.calm) snap() else kitFade(FadeMillis),
        label = "loanSort",
    )
    KitBar(
        title = stringResource(R.string.k3_common_debts),
        onBack = onBack,
        mini = total?.let { money(it.second, it.first) },
    ) {
        Box(
            modifier
                .graphicsLayer { alpha = sortAlpha.value }
                .then(if (showSort) Modifier else Modifier.clearAndSetSemantics {}),
        ) {
            BarIcon(R.drawable.kit_sort, stringResource(R.string.k3_loan_sort_a11y), onSort, enabled = showSort)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Total(
    state: LoanScreenState,
    sides: SideSnapshots,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(
        if (state.side == LoanType.LEND) R.string.k3_loan_left_lent else R.string.k3_loan_left_borrowed
    )
    val total = state.totals.firstOrNull()?.takeUnless { state.isLoading }
    val hasOthers = sides.hasOthers()
    Column(modifier) {
        BigNumber(
            value = total?.second,
            label = label,
            currency = total?.first ?: state.currency,
            unit = BigUnit.Code,
            place = BigPlace.UnderSegment,
            bottom = if (!hasOthers) BigPlace.UnderSegment.bottom() else OthersGap,
            loadingText = "000.000",
            isLabelLoading = state.isLoading,
            rises = !state.isLoading,
        )
        if (hasOthers) {
            val style = Kit.type.style(
                OtherSize,
                Kit.type.k,
                OtherLine,
                FontWeight.SemiBold, // kit-ok: size of utang.md
                OtherSpacing,
                tabular = true,
            ) // kit-ok: size of utang.md
            SideCrossfade(
                target = state.side,
                sides = sides,
                shadowRoom = 0.dp,
            ) { side ->
                val s = sides.stateOf(side)
                val others = if (s == null || s.isLoading) emptyList() else s.totals.drop(1)
                if (others.isNotEmpty()) {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = OthersBottom),
                        horizontalArrangement = Arrangement.spacedBy(OthersSpace, Alignment.CenterHorizontally),
                    ) {
                        others.forEach { (code, value) ->
                            BasicText(money(value, code), style = style.copy(color = Kit.colors.on))
                        }
                    }
                }
            }
        }
    }
}

private fun LazyListScope.tickets(
    shown: Shown,
    look: Look,
    reorder: KitReorder,
    onOpen: (LoanItem) -> Unit,
) {
    if (shown.state.isLoading) {
        items(Ghosts) { GhostTicket() }
        return
    }
    itemsIndexed(shown.open, key = { _, open -> open.loan.id }) { index, item ->
        val move = with(reorder) { Modifier.reorderItem(index, shown.open.size, item.loan.name) }
        Box(Modifier.padding(bottom = TicketGap)) {
            Ticket(item, shown.slips[index], look, move) { onOpen(item) }
        }
    }
}

private fun LazyListScope.switchingTickets(
    lendState: LoanScreenState?,
    borrowState: LoanScreenState?,
    targetSide: LoanType,
    position: () -> Float,
    look: Look,
    onOpen: (LoanItem) -> Unit,
) {
    val lendOpen = lendState?.open.orEmpty()
    val borrowOpen = borrowState?.open.orEmpty()
    val count = maxOf(lendOpen.size, borrowOpen.size)
    items(count, key = { "side-slot-$it" }) { index ->
        SideTicketSlot(
            lendItem = lendOpen.getOrNull(index),
            borrowItem = borrowOpen.getOrNull(index),
            targetSide = targetSide,
            position = position,
            look = look,
            onOpen = onOpen,
        )
    }
}

@Composable
private fun SideTicketSlot(
    lendItem: LoanItem?,
    borrowItem: LoanItem?,
    targetSide: LoanType,
    position: () -> Float,
    look: Look,
    onOpen: (LoanItem) -> Unit,
) {
    when {
        lendItem != null && borrowItem != null -> Box(Modifier.fillMaxWidth().padding(bottom = TicketGap)) {
            OverlappingTickets(lendItem, borrowItem, targetSide, position, look, onOpen)
        }
        lendItem != null -> SingleSideSlot(
            item = lendItem,
            visibility = { 1f - position() },
            isInteractive = targetSide == LoanType.LEND,
            look = look,
            onOpen = onOpen,
        )
        borrowItem != null -> SingleSideSlot(
            item = borrowItem,
            visibility = position,
            isInteractive = targetSide == LoanType.BORROW,
            look = look,
            onOpen = onOpen,
        )
    }
}

/** Smoothly collapses/expands extra tickets when the two sides have different counts so below items never jump. */
@Composable
private fun SingleSideSlot(
    item: LoanItem,
    visibility: () -> Float,
    isInteractive: Boolean,
    look: Look,
    onOpen: (LoanItem) -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .layout { measurable, constraints ->
                val v = visibility().coerceIn(0f, 1f)
                val placeable = measurable.measure(constraints)
                val height = (placeable.height * v).roundToInt()
                layout(placeable.width, height) { if (height > 0) placeable.place(0, 0) }
            }
            .padding(bottom = TicketGap),
    ) {
        Ticket(
            item = item,
            slip = item.slip(),
            look = look,
            modifier = Modifier
                .kitShadowLayer(ShadowLayerRoom) { alpha = visibility().coerceIn(0f, 1f) }
                .then(if (isInteractive) Modifier else Modifier.clearAndSetSemantics {}),
            onClick = if (isInteractive) ({ onOpen(item) }) else null,
        )
    }
}

@Composable
private fun OverlappingTickets(
    lendItem: LoanItem,
    borrowItem: LoanItem,
    targetSide: LoanType,
    position: () -> Float,
    look: Look,
    onOpen: (LoanItem) -> Unit,
) {
    val locale = kitLocale()
    val lendCoupons = remember(lendItem, locale) {
        if (lendItem.sum.rest.signum() > 0) couponsOf(lendItem.loan, lendItem.sum, locale) { "" } else emptyList()
    }
    val borrowCoupons = remember(borrowItem, locale) {
        if (borrowItem.sum.rest.signum() > 0) couponsOf(borrowItem.loan, borrowItem.sum, locale) { "" } else emptyList()
    }
    val lendSlip = lendItem.slip()
    val borrowSlip = borrowItem.slip()
    val activeItem = if (targetSide == LoanType.BORROW) borrowItem else lendItem
    val said = activeItem.spoken()
    val interaction = remember { MutableInteractionSource() }
    // One paper, one shadow, one outline per shared slot; only header and coupon contents cross-fade
    SharedLoanTicket(
        lendCoupons = lendCoupons,
        lendPaid = lendItem.sum.paidCoupons,
        borrowCoupons = borrowCoupons,
        borrowPaid = borrowItem.sum.paidCoupons,
        ink = PaperInk.of(Kit.colors.isDark),
        text = Kit.type.paint,
        progress = position,
        modifier = Modifier
            .fillMaxWidth()
            .sharedFly("pj-${activeItem.loan.id}")
            .paneMark(
                selected = isPaneSelected { it is LoanDetailsScreen && it.loanId == activeItem.loan.id },
                radius = 22.dp,
                top = 6.dp,
                side = 8.dp,
                bottom = 6.dp,
            )
            .kitPressScale(interaction)
            .clickable(interaction, indication = null) { onOpen(activeItem) }
            .semantics(mergeDescendants = true) { contentDescription = said },
        lendHeader = {
            SlipHead(
                lendSlip,
                look.sizes,
                look.isStacked,
                Modifier
                    .graphicsLayer { alpha = nonOverlapTextAlphas(position()).outAlpha }
                    .clearAndSetSemantics {},
            )
        },
        borrowHeader = {
            SlipHead(
                borrowSlip,
                look.sizes,
                look.isStacked,
                Modifier
                    .graphicsLayer { alpha = nonOverlapTextAlphas(position()).inAlpha }
                    .clearAndSetSemantics {},
            )
        },
    )
}

@Composable
private fun Ticket(
    item: LoanItem,
    slip: SlipText,
    look: Look,
    modifier: Modifier = Modifier,
    headAlpha: (() -> Float)? = null,
    onClick: (() -> Unit)?,
) {
    val interaction = remember { MutableInteractionSource() }
    val locale = kitLocale()
    val coupons = remember(item, locale) {
        if (item.sum.rest.signum() > 0) couponsOf(item.loan, item.sum, locale) { "" } else emptyList()
    }
    val said = item.spoken()
    val headMod = if (headAlpha != null) {
        Modifier.graphicsLayer { alpha = headAlpha() }.clearAndSetSemantics {}
    } else {
        Modifier.clearAndSetSemantics {}
    }
    val clickMod = if (onClick != null) {
        Modifier
            .kitPressScale(interaction)
            .clickable(interaction, indication = null, onClick = onClick)
    } else {
        Modifier
    }
    LoanTicket(
        coupons = coupons,
        paid = item.sum.paidCoupons,
        small = true,
        ink = PaperInk.of(Kit.colors.isDark),
        text = Kit.type.paint,
        modifier = modifier
            .sharedFly("pj-${item.loan.id}")
            .paneMark(
                selected = isPaneSelected { it is LoanDetailsScreen && it.loanId == item.loan.id },
                radius = 22.dp,
                top = 6.dp,
                side = 8.dp,
                bottom = 6.dp,
            )
            .then(clickMod)
            .semantics(mergeDescendants = true) { contentDescription = said },
    ) {
        SlipHead(slip, look.sizes, look.isStacked, headMod)
    }
}

/** Three tickets without words while the loans load. */
@Composable
private fun GhostTicket() {
    Box(Modifier.padding(bottom = TicketGap)) {
        LoanTicket(
            coupons = listOf(Coupon("", "", "")),
            paid = 0,
            small = true,
            ink = PaperInk.of(Kit.colors.isDark),
            text = Kit.type.paint,
        ) {
            Skeleton(Modifier.padding(horizontal = slipSizes(isNarrow = false).side)) { SkeletonRows(1) }
        }
    }
}

@Composable
private fun PaidOff(
    items: ImmutableList<LoanItem>,
    slips: ImmutableList<SlipText>,
    look: Look,
    isOpen: Boolean,
    hasGap: Boolean,
    onToggle: () -> Unit,
    onOpen: (LoanItem) -> Unit,
) {
    val turn = animateFloatAsState(
        targetValue = if (isOpen) TurnedDegrees else 0f,
        animationSpec = if (Kit.calm) snap() else kitFade(TurnMillis),
        label = "lunas",
    )
    val panel = updateTransition(targetState = isOpen, label = "lunasPanel")
    val panelProgress = panel.animateFloat(
        transitionSpec = { if (Kit.calm) snap() else kitFade(PanelMillis) },
        label = "lunasProgress",
    ) { open -> if (open) 1f else 0f }
    val drop = with(LocalDensity.current) { DropFrom.roundToPx() }
    val state = stringResource(
        if (isOpen) R.string.k3_common_a11y_expanded else R.string.k3_common_a11y_collapsed
    )
    Column {
        if (hasGap) Spacer(Modifier.height(BeforePaid))
        KitRow(
            title = stringResource(R.string.k3_loan_paid_off),
            modifier = Modifier.semantics { stateDescription = state },
            end = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(ChevronGap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(items.size.toString(), style = Kit.type.amount.copy(color = Kit.colors.on2))
                    Icon(
                        painter = painterResource(R.drawable.kit_down),
                        contentDescription = null,
                        tint = Kit.colors.on2,
                        modifier = Modifier
                            .size(ChevronSize)
                            .rotate(turn.value),
                    )
                }
            },
            onClick = onToggle,
        )
        if (isOpen || panel.currentState) {
            Column(
                modifier = Modifier
                    .layout { measurable, constraints ->
                        val p = panelProgress.value
                        val placeable = measurable.measure(constraints)
                        val height = (placeable.height * p).roundToInt()
                        layout(placeable.width, height) {
                            placeable.place(0, (-drop * (1f - p)).roundToInt())
                        }
                    }
                    .kitShadowLayer(ShadowLayerRoom) { alpha = panelProgress.value }
                    .padding(top = PaidTop),
                verticalArrangement = Arrangement.spacedBy(TicketGap),
            ) {
                items.forEachIndexed { index, item ->
                    Ticket(item, slips[index], look) { onOpen(item) }
                }
            }
        }
    }
}

@Composable
private fun Sort(
    open: ImmutableList<LoanItem>,
    onMove: (from: Int, to: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    SortSheet(
        title = stringResource(R.string.k3_common_sort),
        groups = listOf(
            SortGroup(
                title = null,
                rows = open.map { OptionUi(title = it.loan.name, tile = loanTile(it.loan.name), key = it.loan.id) },
            )
        ),
        onMove = { _, from, to -> onMove(from, to) },
        onDismiss = onDismiss,
        done = stringResource(R.string.k3_common_done),
    )
}

/** What the small ticket says. */
@Composable
private fun LoanItem.slip(): SlipText {
    val isHidden = LocalAmountsHidden.current
    val locale = kitLocale()
    fun short(value: BigDecimal): String = when {
        isHidden -> HiddenDots
        currency == Rupiah -> kitShort(value.toDouble(), currency, locale)
        else -> kitAmount(value.toDouble(), currency, locale)
    }

    val progress = when {
        sum.rest.signum() < 0 -> stringResource(R.string.k3_loan_overpaid)
        sum.rest.signum() > 0 && sum.paid.signum() > 0 ->
            stringResource(R.string.k3_loan_progress, short(sum.paid), short(sum.total))

        else -> null
    }
    val value = if (sum.rest.signum() == 0) sum.total else sum.rest.abs()
    return SlipText(
        name = loan.name,
        progress = progress,
        amount = if (isHidden) HiddenDots else kitAmount(value.toDouble(), currency, locale),
        isQuiet = sum.rest.signum() == 0,
    )
}

/** "Raka, belum balik 600.000, dibayar 900.000 dari 1.500.000, jatuh tempo 28 Desember, 28 Januari". */
@Composable
@Suppress("ReturnCount")
private fun LoanItem.spoken(): String {
    val name = loan.name
    if (sum.rest.signum() == 0) {
        val total = spokenMoney(money(sum.total.toDouble(), currency))
        return stringResource(
            R.string.k3_common_pair,
            name,
            stringResource(R.string.k3_loan_a11y_paid_off, total),
        )
    }
    val rest = spokenMoney(money(sum.rest.abs().toDouble(), currency))
    if (sum.rest.signum() < 0) {
        return stringResource(
            R.string.k3_common_pair,
            name,
            stringResource(R.string.k3_loan_a11y_overpaid, rest),
        )
    }
    val left = stringResource(
        if (loan.type == LoanType.LEND) R.string.k3_loan_left_lent else R.string.k3_loan_left_borrowed
    )
    var said = stringResource(R.string.k3_loan_a11y_left, name, left.lowercase(kitLocale()), rest)
    if (sum.paid.signum() > 0) {
        val paid = stringResource(
            R.string.k3_loan_a11y_paid,
            spokenMoney(money(sum.paid.toDouble(), currency)),
            spokenMoney(money(sum.total.toDouble(), currency)),
        )
        said = stringResource(R.string.k3_common_pair, said, paid)
    }
    val due = dueDates(loan, sum).drop(sum.paidCoupons)
    if (due.isNotEmpty()) {
        val format = DateTimeFormatter.ofPattern("d MMMM", kitLocale())
        val dates = stringResource(R.string.k3_loan_a11y_due, due.joinToString { it.format(format) })
        said = stringResource(R.string.k3_common_pair, said, dates)
        val late = ChronoUnit.DAYS.between(due.first(), kitNow().toLocalDate()).toInt()
        if (late > 0) {
            val days = pluralStringResource(R.plurals.k3_loan_a11y_overdue, late, late)
            said = stringResource(R.string.k3_common_pair, said, days)
        }
    }
    return said
}

private const val Rupiah = "IDR"
