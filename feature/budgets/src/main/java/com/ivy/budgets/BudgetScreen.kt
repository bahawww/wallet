package com.ivy.budgets

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.budgets.model.BudgetGroup
import com.ivy.budgets.model.DisplayBudget
import com.ivy.data.model.IntervalType
import com.ivy.navigation.BudgetDetailsScreen
import com.ivy.navigation.BudgetScreen
import com.ivy.navigation.NewBudgetScreen
import com.ivy.navigation.Screen
import com.ivy.navigation.isPaneSelected
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.kit.benda.NOTES_ENTER_MS
import com.ivy.ui.kit.component.BigNumber
import com.ivy.ui.kit.component.BigUnit
import com.ivy.ui.kit.component.DayHeader
import com.ivy.ui.kit.frame.BarIcon
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.component.KitOpens
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.KitSide
import com.ivy.ui.kit.frame.LocalKitPane
import com.ivy.ui.kit.frame.paneMark
import com.ivy.ui.kit.frame.KitReorder
import com.ivy.ui.kit.frame.LocalAmountsHidden
import com.ivy.ui.kit.frame.PageAdd
import com.ivy.ui.kit.frame.SortGroup
import com.ivy.ui.kit.frame.SortSheet
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.frame.rememberKitReorder
import com.ivy.ui.kit.frame.rememberKitScroll
import com.ivy.ui.kit.frame.sharedFly
import com.ivy.ui.kit.kitTween
import com.ivy.ui.kit.KitTime
import com.ivy.ui.kit.model.OptionUi
import com.ivy.ui.kit.model.TileUi
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val RowGap = 28.dp
private val LooseGap = 40.dp
private val LooseTop = 10.dp
private val ColumnSpace = 10.dp
private val PaneColumnSpace = 18.dp
private val MarkRadius = 24.dp
private val MarkTop = 10.dp
private val MarkSide = 8.dp
private val MarkBottom = 12.dp
private val WeekTop = 40.dp
private val WeekBottom = 18.dp
private const val LoadingCount = 4
private const val Sortable = 2
private const val LoadingNumber = "000.000"

/** What is open over the page. */
enum class BudgetSheet { None, Calculation, Sort }

/** One group with the order that the finger makes of it. [fixed] envelopes at the start don't move. */
private class Section(
    val group: BudgetGroup,
    val budgets: ImmutableList<DisplayBudget>,
    val fixed: Int,
    val move: (from: Int, to: Int) -> Unit,
    val save: () -> Unit,
    val reorder: KitReorder,
)

/** What all envelopes of the page need. */
private class Cells(
    val state: BudgetScreenState,
    val notes: NoteMemory,
    val isFirstLook: Boolean,
    val isOnly: Boolean,
    val onOpen: (Screen) -> Unit,
)

@Composable
@Suppress("UnusedParameter")
fun BudgetScreen(screen: BudgetScreen) {
    val viewModel: BudgetViewModel = screenScopedViewModel()
    val nav = navigation()
    BudgetPage(
        state = viewModel.uiState(),
        notes = viewModel.notes,
        onEvent = viewModel::onEvent,
        onBack = { nav.back() },
        onOpen = { nav.navigateTo(it) },
    )
}

/** "Budget" (layar/budget.md). */
@Composable
fun BudgetPage(
    state: BudgetScreenState,
    notes: NoteMemory,
    onEvent: (BudgetScreenEvent) -> Unit,
    onBack: () -> Unit,
    onOpen: (Screen) -> Unit,
    modifier: Modifier = Modifier,
    opened: BudgetSheet = BudgetSheet.None,
) {
    var sheet by rememberSaveable { mutableStateOf(opened) }
    var isFirstLook by rememberSaveable { mutableStateOf(true) }
    if (!state.isLoading) {
        LaunchedEffect(Unit) {
            delay(NOTES_ENTER_MS.toLong())
            isFirstLook = false
        }
    }
    val scroll = rememberKitScroll()
    var failures by remember { mutableIntStateOf(0) }
    val toast = rememberFailToast()
    val sections = state.groups.map { group ->
        key(group.period) {
            val sorted = gridOrder(group.budgets)
            val ids = sorted.map { it.budget.id }
            var order by remember(ids, failures) { mutableStateOf(ids) }
            val byId = sorted.associateBy { it.budget.id }
            val fixed = sorted.count { it.isForAll }
            val move = { from: Int, to: Int ->
                order = order.toMutableList().apply { add(to + fixed, removeAt(from + fixed)) }
            }
            val save = {
                onEvent(
                    BudgetScreenEvent.OnReorder(order.drop(fixed)) { retry ->
                        failures++
                        toast(retry)
                    }
                )
            }
            Section(
                group = group,
                budgets = order.mapNotNull(byId::get).toImmutableList(),
                fixed = fixed,
                move = move,
                save = save,
                reorder = rememberKitReorder(scroll, onMove = move, onDrop = save),
            )
        }
    }
    val sortable = sections.filter { it.budgets.size - it.fixed >= Sortable }
    val total = state.groups.firstOrNull()?.let(::calculationOf)
    val cells = Cells(
        state = state,
        notes = notes,
        isFirstLook = isFirstLook,
        isOnly = state.groups.sumOf { it.budgets.size } == 1,
        onOpen = onOpen,
    )
    PageAdd { onOpen(NewBudgetScreen) }
    KitPage(
        bar = {
            KitBar(
                title = stringResource(R.string.k3_common_budget),
                onBack = onBack,
                mini = total?.let { money(it.left, state.currency) },
            ) {
                if (sortable.isNotEmpty()) {
                    BarIcon(
                        icon = R.drawable.kit_sort,
                        description = stringResource(R.string.k3_budget_sort),
                        onClick = { sheet = BudgetSheet.Sort },
                    )
                }
            }
        },
        modifier = modifier,
        scroll = scroll,
    ) {
        item(key = "number") {
            Total(state, total, onClick = { sheet = BudgetSheet.Calculation })
        }
        when {
            state.isLoading -> loading()
            state.groups.isEmpty() -> empty(onOpen)
            else -> grids(sections, cells)
        }
    }

    if (sheet == BudgetSheet.Calculation && total != null) {
        CalculationSheet(
            calculation = total,
            isWeekly = state.groups.first().period == IntervalType.WEEK,
            currency = state.currency,
            onDismiss = { sheet = BudgetSheet.None },
        )
    }
    if (sheet == BudgetSheet.Sort && sortable.isNotEmpty()) {
        Sort(sortable.toImmutableList(), state, onDismiss = { sheet = BudgetSheet.None })
    }
}

@Composable
private fun Total(state: BudgetScreenState, total: Calculation?, onClick: () -> Unit) {
    val isHidden = LocalAmountsHidden.current
    val periods = state.groups.map { it.period }
    val label = when {
        total != null && total.left < 0 && !isHidden -> R.string.k3_budget_over
        periods.size > 1 -> R.string.k3_budget_left_month
        periods.singleOrNull() == IntervalType.WEEK -> R.string.k3_budget_left_week
        else -> R.string.k3_budget_left
    }
    BigNumber(
        value = if (state.isLoading) null else total?.left ?: 0.0,
        label = stringResource(label),
        currency = state.currency,
        unit = BigUnit.Symbol,
        onClick = if (total == null) null else onClick,
        opens = if (total == null) KitOpens.Nothing else KitOpens.Sheet,
        loadingText = LoadingNumber,
        isLabelLoading = state.isLoading,
    )
}

private fun LazyListScope.loading() {
    item(key = "loading") {
        Grid(
            rows = gridRows(LoadingCount, hasAll = false, hasOtherGroup = false).immutable(),
            isLoose = true,
            keys = List(LoadingCount) { it }.toImmutableList(),
        ) { _, width ->
            PaperEnvelope(left = 0.0, limit = 0.0, seed = 0, width = width) { }
        }
    }
}

private fun LazyListScope.empty(onOpen: (Screen) -> Unit) {
    item(key = "empty") {
        val first = stringResource(R.string.k3_budget_first)
        Grid(
            rows = gridRows(1, hasAll = false, hasOtherGroup = false).immutable(),
            isLoose = false,
            keys = persistentListOf(0),
        ) { _, width ->
            PaperEnvelope(
                left = 0.0,
                limit = 0.0,
                seed = 0,
                width = width,
                modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = first },
                onClick = { onOpen(NewBudgetScreen) },
            ) {
                GridFace(
                    name = first,
                    mark = BudgetMark(R.drawable.kit_budget, more = 0),
                    amount = null,
                    width = width,
                    isSingle = true,
                )
            }
        }
    }
}

private fun LazyListScope.grids(sections: List<Section>, cells: Cells) {
    var before = 0
    sections.forEachIndexed { index, section ->
        val start = before
        before += section.budgets.size
        if (index > 0) {
            item(key = "week") { WeekHeader(section.group, cells.state) }
        }
        item(key = section.group.period.name) {
            Grid(
                rows = gridRows(
                    count = section.budgets.size,
                    hasAll = section.fixed > 0,
                    hasOtherGroup = sections.size > 1,
                ).immutable(),
                isLoose = isLooseGrid(section.budgets.size, hasAll = section.fixed > 0),
                keys = section.budgets.map { it.budget.id }.toImmutableList(),
            ) { place, width -> Cell(section, place, start + place, width, cells) }
        }
    }
}

/** One envelope of a group, at [place] of it and [index] of the page. */
@Composable
private fun Cell(section: Section, place: Int, index: Int, width: Dp, cells: Cells) {
    val state = cells.state
    val budget = section.budgets[place]
    val id = budget.budget.id
    val name = budget.budget.name
    val left = budget.left
    val isHidden = LocalAmountsHidden.current
    val spoken = when {
        isHidden -> name
        left < 0 -> stringResource(R.string.k3_budget_a11y_over, name, money(-left, state.currency))
        else -> stringResource(R.string.k3_budget_a11y_left, name, money(left, state.currency))
    }
    val movable = section.budgets.size - section.fixed
    val move = if (movable >= Sortable && !budget.isForAll) {
        with(section.reorder) { Modifier.reorderItem(place - section.fixed, movable, spoken) }
    } else {
        Modifier.semantics(mergeDescendants = true) { contentDescription = spoken }
    }
    val rupiahLeft = left * state.toRupiah
    val rupiahLimit = budget.limit * state.toRupiah
    val animatedWidth by animateDpAsState(width, kitTween(KitTime.Drag), label = "width")
    PaperEnvelope(
        left = rupiahLeft,
        limit = rupiahLimit,
        seed = state.seeds[id] ?: noteSeed(id),
        width = animatedWidth,
        modifier = move
            .sharedFly("ag-$id")
            .paneMark(
                selected = isPaneSelected { it is BudgetDetailsScreen && it.budgetId == id },
                radius = MarkRadius,
                top = MarkTop,
                side = MarkSide,
                bottom = MarkBottom,
            ),
        motion = rememberNotes(
            id = id,
            left = rupiahLeft,
            limit = rupiahLimit,
            memory = cells.notes,
            enterIndex = if (cells.isFirstLook) index else -1,
        ),
        onClick = { cells.onOpen(BudgetDetailsScreen(id)) },
    ) {
        GridFace(
            name = name,
            mark = markOf(budget.budget.parseCategoryIds(), state.categories),
            amount = money(left, state.currency),
            width = width,
            isSingle = cells.isOnly,
        )
    }
}

/** The rows of one group. A single envelope in a row stands in the middle. */
@Composable
private fun Grid(
    rows: ImmutableList<ImmutableList<EnvelopeWidth>>,
    isLoose: Boolean,
    keys: ImmutableList<Any>,
    modifier: Modifier = Modifier,
    cell: @Composable (place: Int, width: Dp) -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val gap = if (isLoose) LooseGap else RowGap
        val columnGap = gapOfColumns()
        val widths = rows.flatten().map { it.of(maxWidth, columnGap) }
        val top = if (isLoose) LooseTop else 0.dp
        Layout(
            content = {
                keys.forEachIndexed { place, id ->
                    key(id) { cell(place, widths[place]) }
                }
            }
        ) { measurables, constraints ->
            val cells = measurables.map { it.measure(Constraints()) }
            val full = constraints.maxWidth
            var place = 0
            var y = top.roundToPx()
            val spots = rows.flatMapIndexed { index, row ->
                if (index > 0) y += gap.roundToPx()
                val at = y
                val wide = row.map { widths[place++].roundToPx() }
                y += wide.maxOf { it * EnvelopeHeight / EnvelopeSpan }
                if (row.size == 1) {
                    listOf((full - wide.single()) / 2 to at)
                } else {
                    listOf(0 to at, wide.first() + columnGap.roundToPx() to at)
                }
            }
            layout(full, y) {
                cells.forEachIndexed { index, cell ->
                    cell.place(spots[index].first, spots[index].second)
                }
            }
        }
    }
}

/** An envelope is 180 wide and 210 high. */
private const val EnvelopeSpan = 180
private const val EnvelopeHeight = 210

@Composable
private fun gapOfColumns(): Dp {
    val pane = LocalKitPane.current
    return if (pane?.side == KitSide.Left) PaneColumnSpace else ColumnSpace
}

@Composable
private fun WeekHeader(group: BudgetGroup, state: BudgetScreenState) {
    val (from, to) = state.week ?: return
    val locale = kitLocale()
    val full = remember(locale) { DateTimeFormatter.ofPattern("d MMM", locale) }
    fun first(day: LocalDate): String =
        if (day.month == to.month) day.dayOfMonth.toString() else day.format(full)
    val left = calculationOf(group).left
    val isOver = left < 0 && !LocalAmountsHidden.current
    DayHeader(
        title = stringResource(R.string.k3_budget_weekly_range, first(from), to.format(full)),
        value = stringResource(
            if (isOver) R.string.k3_budget_over_amount else R.string.k3_budget_left_amount,
            money(if (isOver) -left else left, state.currency),
        ),
        top = WeekTop,
        bottom = WeekBottom,
    )
}

@Composable
private fun Sort(sections: ImmutableList<Section>, state: BudgetScreenState, onDismiss: () -> Unit) {
    val groups = sections.map { section ->
        val period = if (section.group.period == IntervalType.WEEK) {
            R.string.k3_common_weekly
        } else {
            R.string.k3_budget_monthly
        }
        SortGroup(
            title = if (sections.size > 1) stringResource(period) else null,
            rows = section.budgets.drop(section.fixed).map {
                val mark = markOf(it.budget.parseCategoryIds(), state.categories)
                OptionUi(title = it.budget.name, tile = TileUi.Icon(mark.icon), key = it.budget.id)
            },
        )
    }
    SortSheet(
        title = stringResource(R.string.k3_common_sort),
        groups = groups,
        onMove = { group, from, to ->
            sections[group].move(from, to)
            sections[group].save()
        },
        onDismiss = onDismiss,
        done = stringResource(R.string.k3_common_done),
    )
}

private fun List<List<EnvelopeWidth>>.immutable(): ImmutableList<ImmutableList<EnvelopeWidth>> =
    map { it.toImmutableList() }.toImmutableList()
