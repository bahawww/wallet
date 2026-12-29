package com.ivy.budgets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight // kit-ok: layar/satu-budget.md
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.budgets.model.DisplayBudget
import com.ivy.data.model.IntervalType
import com.ivy.legacy.datamodel.Budget
import com.ivy.legacy.ui.kit.rememberKitEntry
import com.ivy.navigation.EditCategoryScreen
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.Screen
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.component.BigNumber
import com.ivy.ui.kit.component.BigUnit
import com.ivy.ui.kit.component.DetailRow
import com.ivy.ui.kit.component.KitOpens
import com.ivy.ui.kit.component.KitTile
import com.ivy.ui.kit.component.SwitchRow
import com.ivy.ui.kit.component.kitPressRow
import com.ivy.ui.kit.component.txDays
import com.ivy.ui.kit.frame.BarIcon
import com.ivy.ui.kit.frame.ConfirmPopup
import com.ivy.ui.kit.frame.HoldAction
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalAmountsHidden
import com.ivy.ui.kit.frame.LocalKitOverlay
import com.ivy.ui.kit.frame.Skeleton
import com.ivy.ui.kit.frame.SkeletonRows
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.frame.sharedFly
import com.ivy.ui.kit.input.AmountSheet
import com.ivy.ui.kit.input.ListSheet
import com.ivy.ui.kit.input.TextSheet
import com.ivy.ui.kit.model.OptionUi
import com.ivy.ui.kit.model.TileUi
import com.ivy.ui.kit.model.TxUi
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import java.util.UUID

private val CellsTop = 20.dp
private val CellsReach = 6.dp
private val CellHeight = 52.dp
private val CellSide = 6.dp
private val CarriedTop = 10.dp
private val FirstDayTop = 30.dp
private val DayTopAfterRow = 18.dp
private val PeriodLineTop = 8.dp
private val PeriodLineBottom = 4.dp
private val LineSize = 1.dp
private val SwitchHeight = 62.dp
private val PopupTile = 60.dp
private const val CellLabelSize = 13.5f
private const val CellValueSize = 16f
private const val CellLabelCap = .044f
private const val CellValueCap = .049f
private const val CellLine = 1.3f
private const val StackedScale = 1.5f
private const val SkeletonCount = 3
private const val CellCount = 3

/** What is open over the page. */
enum class DetailSheet { None, Calculation, Name, Limit, Period, Category, Delete }

/** "Satu budget" (layar/satu-budget.md). Each value is changed here, there is no form. */
@Composable
fun BudgetDetailsPage(
    state: BudgetDetailsState,
    notes: NoteMemory,
    onEvent: (BudgetDetailsEvent) -> Unit,
    onBack: () -> Unit,
    onOpen: (Screen) -> Unit,
    modifier: Modifier = Modifier,
    made: String? = null,
    onUseNew: () -> Unit = {},
    opened: DetailSheet = DetailSheet.None,
    txMenu: (TxUi) -> List<HoldAction> = { emptyList() },
) {
    var sheet by rememberSaveable { mutableStateOf(opened) }
    var isFirstLook by rememberSaveable { mutableStateOf(true) }
    val budget = state.budget
    val left = budget?.left
    val mark = markOf(budget?.budget?.parseCategoryIds().orEmpty(), state.categories)

    KitPage(
        bar = {
            KitBar(
                title = budget?.budget?.name.orEmpty(),
                onBack = onBack,
                mini = left?.let { money(it, state.currency) },
                onTitle = if (budget == null) null else ({ sheet = DetailSheet.Name }),
                hasArrow = false,
            ) {
                if (budget != null) {
                    BarIcon(
                        icon = R.drawable.kit_b_trash,
                        description = stringResource(
                            R.string.k3_budget_a11y_delete,
                            budget.budget.name,
                        ),
                        onClick = { sheet = DetailSheet.Delete },
                    )
                }
            }
        },
        modifier = modifier,
    ) {
        item(key = "number") {
            val isOver = left != null && left < 0 && !LocalAmountsHidden.current
            BigNumber(
                value = left,
                label = stringResource(
                    if (isOver) R.string.k3_budget_over else R.string.k3_budget_left
                ),
                currency = state.currency,
                unit = BigUnit.Symbol,
                onClick = budget?.let { { sheet = DetailSheet.Calculation } },
                opens = if (budget == null) KitOpens.Nothing else KitOpens.Sheet,
            )
        }
        item(key = "envelope") {
            Pocket(state, notes, mark, isFirstLook, onOpen)
            if (budget != null) {
                LaunchedEffect(Unit) { isFirstLook = false }
            }
        }
        if (budget != null) {
            item(key = "cells") {
                BudgetCells(
                    budget = budget,
                    state = state,
                    onOpen = { sheet = it },
                )
            }
            if (budget.carried > 0) {
                item(key = "carried") {
                    DetailRow(
                        label = stringResource(carriedLabel(budget.budget.period)),
                        value = money(budget.carried, state.currency),
                        modifier = Modifier.padding(top = CarriedTop),
                        onClick = { sheet = DetailSheet.Calculation },
                    )
                }
            }
        }
        val firstTop = if ((budget?.carried ?: 0.0) > 0) DayTopAfterRow else FirstDayTop
        val days = state.days
        if (days == null) {
            item(key = "loading") {
                Skeleton(Modifier.padding(top = firstTop)) { SkeletonRows(SkeletonCount) }
            }
        } else {
            txDays(
                days = days,
                onClick = { onOpen(EditTransactionScreen(it.id, it.type)) },
                actions = { txMenu(it) },
                firstTop = firstTop,
            )
        }
    }
    if (budget != null) {
        DetailSheets(
            sheet = sheet,
            budget = budget,
            state = state,
            made = made,
            onUseNew = onUseNew,
            onEvent = onEvent,
            onOpen = onOpen,
            onClose = { sheet = DetailSheet.None },
        )
    }
}

private fun carriedLabel(period: IntervalType): Int = if (period.isWeek) {
    R.string.k3_budget_from_last_week
} else {
    R.string.k3_budget_from_last_month
}

/** The envelope. A tap writes an expense of this budget. */
@Composable
private fun Pocket(
    state: BudgetDetailsState,
    notes: NoteMemory,
    mark: BudgetMark,
    isFirstLook: Boolean,
    onOpen: (Screen) -> Unit,
) {
    val budget = state.budget
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val width = EnvelopeWidth.Big.of(maxWidth)
        if (budget == null) {
            PaperEnvelope(left = 0.0, limit = 0.0, seed = 0, width = width) { }
            return@BoxWithConstraints
        }
        val id = budget.budget.id
        val isHidden = LocalAmountsHidden.current
        val isOver = budget.left < 0 && !isHidden
        val perDay = money(state.perDay, state.currency).takeUnless { isOver }
        val spent = money(budget.spentAmount, state.currency)
        val name = budget.budget.name
        val spoken = when {
            isHidden -> stringResource(R.string.k3_budget_a11y_detail_hidden, name)
            isOver -> stringResource(
                R.string.k3_budget_a11y_detail_over,
                stringResource(R.string.k3_budget_a11y_over, name, money(-budget.left, state.currency)),
                spent,
            )

            else -> stringResource(
                R.string.k3_budget_a11y_detail,
                stringResource(R.string.k3_budget_a11y_left, name, money(budget.left, state.currency)),
                perDay.orEmpty(),
                spent,
            )
        }
        val rupiahLeft = budget.left * state.toRupiah
        val rupiahLimit = budget.limit * state.toRupiah
        val category = budget.budget.parseCategoryIds()
            .firstOrNull { category -> state.categories.any { it.id == category } }
        PaperEnvelope(
            left = rupiahLeft,
            limit = rupiahLimit,
            seed = state.seed,
            width = width,
            modifier = Modifier
                .sharedFly("ag-$id")
                .semantics(mergeDescendants = true) { contentDescription = spoken },
            motion = rememberNotes(
                id = id,
                left = rupiahLeft,
                limit = rupiahLimit,
                memory = notes,
                enterIndex = if (isFirstLook) 0 else -1,
            ),
            onClick = {
                onOpen(
                    EditTransactionScreen(
                        initialTransactionId = null,
                        type = TransactionType.EXPENSE,
                        categoryId = category,
                    )
                )
            },
        ) {
            DetailFace(icon = mark.icon, perDay = perDay, spent = spent, width = width)
        }
    }
}

/** Limit, period and category side by side; with large letters below each other. */
@Composable
private fun BudgetCells(
    budget: DisplayBudget,
    state: BudgetDetailsState,
    onOpen: (DetailSheet) -> Unit,
) {
    val ids = budget.budget.parseCategoryIds()
    val category = when {
        ids.isEmpty() -> stringResource(R.string.k3_common_all)
        ids.size > 1 -> pluralStringResource(R.plurals.k3_budget_category_count, ids.size, ids.size)
        else -> state.categories.find { it.id == ids.single() }?.name
            ?: stringResource(R.string.k3_budget_category_deleted)
    }
    val period = if (budget.budget.period.isWeek) {
        R.string.k3_common_weekly
    } else {
        R.string.k3_budget_monthly
    }
    val cells = listOf(
        Triple(
            stringResource(R.string.k3_budget_limit),
            money(budget.budget.amount, state.currency),
            DetailSheet.Limit,
        ),
        Triple(stringResource(R.string.k3_common_period), stringResource(period), DetailSheet.Period),
        Triple(stringResource(R.string.k3_common_category), category, DetailSheet.Category),
    )
    if (Kit.type.k >= StackedScale) {
        Column(Modifier.padding(top = CellsTop)) {
            cells.forEach { (label, value, sheet) ->
                Row(
                    modifier = cellModifier { onOpen(sheet) }.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(label, style = Kit.type.body.copy(color = Kit.colors.on2))
                    BasicText(value, style = Kit.type.amount.copy(color = Kit.colors.on))
                }
            }
        }
    } else {
        Layout(
            modifier = Modifier.padding(top = CellsTop).widen(),
            content = {
                cells.forEach { (label, value, sheet) ->
                    Column(
                        modifier = cellModifier { onOpen(sheet) }.padding(horizontal = CellSide),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        CellLabel(label, CellLabelSize, CellLabelCap)
                        CellValue(value, CellValueCap)
                    }
                }
            }
        ) { measurables, constraints ->
            val full = constraints.maxWidth
            // The first is as wide as its words need, at least a third; the others share the rest
            val first = measurables[0].maxIntrinsicWidth(Constraints.Infinity)
                .coerceIn(full / CellCount, full / 2)
            val other = (full - first) / 2
            val placed = measurables.mapIndexed { index, cell ->
                val width = if (index == 0) first else other
                cell.measure(Constraints(minWidth = width, maxWidth = width))
            }
            layout(full, placed.maxOf { it.height }) {
                var x = 0
                placed.forEach {
                    it.place(x, 0)
                    x += it.width
                }
            }
        }
    }
}

/** 6 wider than the content on both sides. */
private fun Modifier.widen(): Modifier = layout { measurable, constraints ->
    val reach = CellsReach.roundToPx()
    val wide = constraints.maxWidth + reach * 2
    val placed = measurable.measure(constraints.copy(minWidth = wide, maxWidth = wide))
    layout(constraints.maxWidth, placed.height) { placed.place(-reach, 0) }
}

@Composable
private fun cellModifier(onClick: () -> Unit): Modifier {
    val interaction = remember { MutableInteractionSource() }
    return Modifier
        .heightIn(min = CellHeight)
        .kitPressRow(interaction, selected = false)
        .clickable(interactionSource = interaction, indication = null, onClick = onClick)
        .semantics(mergeDescendants = true) { }
}

@Composable
private fun CellLabel(text: String, size: Float, cap: Float) {
    val type = Kit.type
    BasicText(
        text = text,
        style = type.style(size, type.k, CellLine, FontWeight.Medium, 0f, cap = cap) // kit-ok: layar/satu-budget.md
            .copy(color = Kit.colors.on2, textAlign = TextAlign.Center),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun CellValue(text: String, cap: Float) {
    val type = Kit.type
    BasicText(
        text = text,
        style = type.style(
            CellValueSize,
            type.k,
            CellLine,
            FontWeight.Medium, // kit-ok: layar/satu-budget.md
            0f,
            cap = cap,
            tabular = true,
        ).copy(color = Kit.colors.on, textAlign = TextAlign.Center),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun DetailSheets(
    sheet: DetailSheet,
    budget: DisplayBudget,
    state: BudgetDetailsState,
    made: String?,
    onUseNew: () -> Unit,
    onEvent: (BudgetDetailsEvent) -> Unit,
    onOpen: (Screen) -> Unit,
    onClose: () -> Unit,
) {
    val useMade by rememberUpdatedState(onUseNew)
    val close by rememberUpdatedState(onClose)
    val saved = budget.budget
    val isRollover = saved.rolloverSince != null
    val toast = rememberFailToast()
    fun change(to: Budget, rollover: Boolean = isRollover) {
        onEvent(BudgetDetailsEvent.OnChange(to, rollover, toast))
    }

    val ids = saved.parseCategoryIds().toImmutableList()
    val ownName = autoNameOf(ids, state.categories)
    val forAll = stringResource(R.string.k3_budget_all)
    val many = stringResource(R.string.k3_budget_category_many_name)

    /** A name that the budget got by itself follows its categories. */
    fun withCategories(picked: List<UUID>): Budget {
        val name = if (saved.name == ownName) {
            autoName(
                categories = picked.mapNotNull { id -> state.categories.find { it.id == id }?.name },
                forAll = forAll,
                many = many,
            )
        } else {
            saved.name
        }
        return saved.copy(
            name = name,
            categoryIdsSerialized = if (picked.isEmpty()) "" else Budget.serialize(picked),
        )
    }

    // A category made from "Satu aja" is the budget's at once. From "Beberapa" it is only marked.
    var marked by rememberSaveable { mutableStateOf<String?>(null) }
    var isFromMany by rememberSaveable { mutableStateOf(false) }
    if (made != null && state.categories.any { it.id.toString() == made }) {
        LaunchedEffect(made) {
            if (isFromMany) {
                marked = marked.with(made)
            } else {
                change(withCategories(listOf(UUID.fromString(made))))
                close()
            }
            useMade()
        }
    }

    val entry = rememberKitEntry(value = saved.amount, currency = state.currency, replaces = true)
    when (sheet) {
        DetailSheet.None -> Unit
        DetailSheet.Calculation -> CalculationSheet(
            calculation = calculationOf(budget),
            isWeekly = saved.period.isWeek,
            currency = state.currency,
            onDismiss = onClose,
        )

        DetailSheet.Name -> TextSheet(
            title = stringResource(R.string.k3_common_name),
            value = saved.name,
            onSave = {
                change(saved.copy(name = it.trim()))
                onClose()
            },
            onDismiss = onClose,
            placeholder = ownName,
            max = NameMax,
        )

        DetailSheet.Limit -> AmountSheet(
            title = stringResource(R.string.k3_budget_limit),
            entry = entry,
            onSave = {
                change(saved.copy(amount = it))
                onClose()
            },
            onDismiss = onClose,
        )

        DetailSheet.Period -> PeriodOfBudget(
            isWeekly = saved.period.isWeek,
            isRollover = isRollover,
            onPick = {
                change(saved.copy(period = it))
                onClose()
            },
            onRollover = { change(saved, rollover = it) },
            onDismiss = onClose,
        )

        DetailSheet.Category -> BudgetCategorySheet(
            categories = state.categories.expenses(),
            selected = withMarked(ids.toImmutableList(), marked),
            onPick = {
                change(withCategories(it))
                marked = null
                onClose()
            },
            onMark = { marked = it.joinToString(",") },
            onNew = {
                isFromMany = it
                onOpen(
                    EditCategoryScreen(
                        categoryId = null,
                        type = TransactionType.EXPENSE,
                        name = null,
                    )
                )
            },
            onDismiss = {
                marked = null
                onClose()
            },
        )

        DetailSheet.Delete -> DeletePopup(saved, state, onEvent, onClose)
    }
}

@Composable
private fun PeriodOfBudget(
    isWeekly: Boolean,
    isRollover: Boolean,
    onPick: (IntervalType) -> Unit,
    onRollover: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val periods = listOf(IntervalType.MONTH, IntervalType.WEEK)
    val colors = Kit.colors
    ListSheet(
        title = stringResource(R.string.k3_common_period),
        options = persistentListOf(
            OptionUi(stringResource(R.string.k3_budget_monthly)),
            OptionUi(stringResource(R.string.k3_common_weekly)),
        ),
        selected = if (isWeekly) 1 else 0,
        onPick = { onPick(periods[it]) },
        onDismiss = onDismiss,
        below = {
            Spacer(Modifier.height(PeriodLineTop))
            Box(Modifier.fillMaxWidth().height(LineSize).background(colors.ln))
            Spacer(Modifier.height(PeriodLineBottom))
            SwitchRow(
                title = stringResource(rolloverLabel(isWeekly)),
                checked = isRollover,
                onChange = onRollover,
                minHeight = SwitchHeight,
            )
        },
    )
}

internal fun rolloverLabel(isWeekly: Boolean): Int = if (isWeekly) {
    R.string.k3_budget_rollover_week
} else {
    R.string.k3_budget_rollover_month
}

@Composable
private fun DeletePopup(
    budget: Budget,
    state: BudgetDetailsState,
    onEvent: (BudgetDetailsEvent) -> Unit,
    onClose: () -> Unit,
) {
    val overlay = LocalKitOverlay.current
    val toast = rememberFailToast()
    val deleted = stringResource(R.string.k3_common_deleted)
    val undo = stringResource(R.string.k3_common_undo)
    val mark = markOf(budget.parseCategoryIds(), state.categories)
    ConfirmPopup(
        title = stringResource(R.string.k3_budget_delete_title, budget.name),
        confirm = stringResource(R.string.k3_common_delete),
        onConfirm = {
            onClose()
            val done = {
                overlay.show(
                    KitToast(deleted, undo) {
                        onEvent(BudgetDetailsEvent.OnRestore(budget, toast))
                    }
                )
            }
            onEvent(BudgetDetailsEvent.OnDelete(budget, toast, done))
        },
        onDismiss = onClose,
        item = { KitTile(TileUi.Icon(mark.icon), size = PopupTile) },
    )
}
