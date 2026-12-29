package com.ivy.categories

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.navigation.CategoriesScreen
import com.ivy.navigation.EditCategoryScreen
import com.ivy.navigation.Screen
import com.ivy.navigation.TransactionsScreen
import com.ivy.navigation.isPaneSelected
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.kit.KitSign
import com.ivy.ui.kit.component.BigNumber
import com.ivy.ui.kit.component.DayHeader
import com.ivy.ui.kit.component.KitRow
import com.ivy.ui.kit.component.KitTile
import com.ivy.ui.kit.component.Segmented
import com.ivy.ui.kit.frame.BarIcon
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitEmpty
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.KitReorder
import com.ivy.ui.kit.frame.PageAdd
import com.ivy.ui.kit.frame.SortGroup
import com.ivy.ui.kit.frame.SortSheet
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.frame.rememberKitReorder
import com.ivy.ui.kit.frame.rememberKitScroll
import com.ivy.ui.kit.frame.sharedFly
import com.ivy.ui.kit.frame.spokenMoney
import com.ivy.ui.kit.input.ListSheet
import com.ivy.ui.kit.input.PeriodSheet
import com.ivy.ui.kit.input.SearchField
import com.ivy.ui.kit.input.periodName
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.kitTween
import com.ivy.ui.kit.component.KitOpens
import com.ivy.ui.kit.model.OptionUi
import com.ivy.ui.kit.model.TileUi
import com.ivy.legacy.ui.kit.categoryTile
import com.ivy.wallet.domain.data.SortOrder
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** With more categories of a type than this the search field is always there. */
private const val SearchFrom = 12
private const val SwapMillis = 240

private val TotalTop = 26.dp
private val TotalBottom = 28.dp
private val SearchTop = 16.dp
private val SearchBottom = 26.dp
private val GridTop = 8.dp
private val UnusedTop = 14.dp
private val ListTop = 12.dp
private val FirstTop = 30.dp

/** The order of the sheet "Urutkan". */
private val SortChoices = listOf(
    SortOrder.DEFAULT to R.string.k3_category_order_own,
    SortOrder.EXPENSES to R.string.k3_category_order_biggest,
    SortOrder.FREQUENT to R.string.k3_category_order_often,
    SortOrder.ALPHABETICAL to R.string.k3_category_order_az,
)

/** The sheet that is open above the page. */
enum class CategoriesPopup { None, Sort, Arrange, Period }

@Composable
fun BoxWithConstraintsScope.CategoriesScreen(screen: CategoriesScreen) {
    val viewModel: CategoriesViewModel = screenScopedViewModel()
    val state = viewModel.uiState()
    val nav = navigation()
    LaunchedEffect(Unit) {
        viewModel.onEvent(CategoriesScreenEvent.Start)
    }
    CategoriesPage(
        state = state,
        onEvent = viewModel::onEvent,
        onBack = { nav.back() },
        onOpen = { nav.navigateTo(it) },
    )
}

/** [opened] is for a snapshot: the sheet that is open. */
@Composable
fun CategoriesPage(
    state: CategoriesScreenState,
    onEvent: (CategoriesScreenEvent) -> Unit,
    onBack: () -> Unit,
    onOpen: (Screen) -> Unit,
    modifier: Modifier = Modifier,
    opened: CategoriesPopup = CategoriesPopup.None,
) {
    var popup by rememberSaveable { mutableStateOf(opened) }
    val scroll = rememberKitScroll()
    val title = stringResource(R.string.k3_common_categories)
    val sortLabel = stringResource(R.string.k3_common_sort)
    val mini = if (state.isLoading) null else money(state.total, state.baseCurrency)
    val fade = typeFade(state.type)
    PageAdd { onOpen(EditCategoryScreen(null, state.type, state.query)) }

    KitPage(
        bar = {
            KitBar(
                title = title,
                onBack = onBack,
                mini = mini,
                right = {
                    if (state.own.size > 1) {
                        BarIcon(
                            icon = R.drawable.kit_sort,
                            description = sortLabel,
                            onClick = { popup = CategoriesPopup.Sort },
                        )
                    }
                },
            )
        },
        modifier = modifier,
        scroll = scroll,
    ) {
        head(state, fade, onEvent) { popup = CategoriesPopup.Period }
        body(state, scroll, fade, onEvent, onOpen)
    }

    CategoriesSheets(popup, state, onEvent) { popup = it }
}

/** A change of the type swaps number and grid in place. */
@Composable
private fun typeFade(type: TransactionType): () -> Float {
    val alpha = remember { Animatable(1f) }
    val first = remember { type }
    var isSwapped by remember { mutableStateOf(false) }
    LaunchedEffect(type) {
        if (type != first || isSwapped) {
            isSwapped = true
            alpha.snapTo(0f)
            alpha.animateTo(1f, kitTween(SwapMillis))
        }
    }
    return { alpha.value }
}

private fun LazyListScope.head(
    state: CategoriesScreenState,
    fade: () -> Float,
    onEvent: (CategoriesScreenEvent) -> Unit,
    onPeriod: () -> Unit,
) {
    item(key = "type") {
        Segmented(
            items = listOf(
                stringResource(R.string.k3_common_expense),
                stringResource(R.string.k3_common_income),
            ),
            selected = if (state.type == TransactionType.INCOME) 1 else 0,
            onSelect = {
                onEvent(
                    CategoriesScreenEvent.SetType(
                        if (it == 1) TransactionType.INCOME else TransactionType.EXPENSE
                    )
                )
            },
        )
    }
    item(key = "total") {
        BigNumber(
            value = state.total.takeUnless { state.isLoading },
            label = periodName(state.period, state.startDay, kitNow().toLocalDate(), kitLocale()),
            modifier = Modifier.graphicsLayer { alpha = fade() },
            currency = state.baseCurrency,
            isLabelLoading = state.isLoading,
            opens = KitOpens.Sheet,
            onClick = onPeriod,
            top = TotalTop,
            bottom = TotalBottom,
        )
    }
    if (state.isSearchOn || state.own.size > SearchFrom) {
        item(key = "search") {
            SearchField(
                value = state.query,
                onChange = { onEvent(CategoriesScreenEvent.SetQuery(it)) },
                placeholder = stringResource(R.string.k3_category_search),
                modifier = Modifier.padding(top = SearchTop, bottom = SearchBottom),
                hasIcon = false,
                hasClear = false,
            )
        }
    }
}

private fun LazyListScope.body(
    state: CategoriesScreenState,
    scroll: LazyListState,
    fade: () -> Float,
    onEvent: (CategoriesScreenEvent) -> Unit,
    onOpen: (Screen) -> Unit,
) {
    val query = state.query.trim()
    fun List<CategoryData>.found(): ImmutableList<CategoryData> =
        filter { it.category.name.value.contains(query, ignoreCase = true) }.toImmutableList()

    val used = state.used.found()
    val unused = state.unused.found()
    val modifier = Modifier.graphicsLayer { alpha = fade() }
    // A drag is only for the whole list
    val canMove = query.isEmpty() && !state.isLoading
    val reorder = { ids: List<CategoryData> ->
        onEvent(CategoriesScreenEvent.Reorder(ids.map { it.category.id }.toImmutableList()))
    }

    if (state.own.isEmpty()) {
        if (!state.isLoading) {
            item(key = "first") {
                FirstCategoryCell(
                    onClick = { onOpen(EditCategoryScreen(null, state.type, state.query)) },
                    modifier = modifier.padding(top = FirstTop),
                )
            }
        }
        return
    }
    if (used.isEmpty() && unused.isEmpty()) {
        item(key = "none") { KitEmpty(stringResource(R.string.k3_common_not_found)) }
        return
    }
    if (used.isNotEmpty()) {
        item(key = "used ${state.type}") {
            Box(modifier.padding(top = if (state.isCompact) ListTop else GridTop)) {
                Group(
                    state = state,
                    categories = used,
                    isUnused = false,
                    scroll = scroll.takeIf { canMove },
                    onMove = { reorder(it + unused) },
                    onOpen = onOpen,
                )
            }
        }
    }
    if (unused.isNotEmpty()) {
        if (used.isNotEmpty()) {
            item(key = "unused") { DayHeader(stringResource(R.string.k3_category_unused), modifier) }
        }
        item(key = "unused ${state.type}") {
            val top = if (state.isCompact) ListTop else if (used.isEmpty()) GridTop else UnusedTop
            Box(modifier.padding(top = top)) {
                Group(
                    state = state,
                    categories = unused,
                    isUnused = true,
                    scroll = scroll.takeIf { canMove },
                    onMove = { reorder(used + it) },
                    onOpen = onOpen,
                )
            }
        }
    }
}

/** One group: a grid, or a list with the feature of compact cards. [scroll] null = no drag. */
@Composable
private fun Group(
    state: CategoriesScreenState,
    categories: ImmutableList<CategoryData>,
    isUnused: Boolean,
    scroll: LazyListState?,
    onMove: (List<CategoryData>) -> Unit,
    onOpen: (Screen) -> Unit,
) {
    var order by remember(categories) { mutableStateOf<List<CategoryData>>(categories) }
    val reorder = rememberKitReorder(
        scroll = scroll,
        onMove = { from, to -> order = order.toMutableList().apply { add(to, removeAt(from)) } },
        onDrop = { onMove(order) },
    )
    val open = { data: CategoryData ->
        onOpen(TransactionsScreen(categoryId = data.category.id.value))
    }
    val items: @Composable () -> Unit = {
        order.forEachIndexed { index, data ->
            key(data.category.id) {
                Category(
                    state = state,
                    data = data,
                    isUnused = isUnused,
                    reorder = reorder.takeIf { scroll != null },
                    index = index,
                    count = order.size,
                    onClick = { open(data) },
                )
            }
        }
    }
    if (state.isCompact) {
        Column(Modifier.fillMaxWidth()) { items() }
    } else {
        CellGrid(categoryColumns()) { items() }
    }
}

@Composable
private fun Category(
    state: CategoriesScreenState,
    data: CategoryData,
    isUnused: Boolean,
    reorder: KitReorder?,
    index: Int,
    count: Int,
    onClick: () -> Unit,
) {
    val name = data.category.name.value
    val icon = (categoryTile(data.category.icon?.id, name) as TileUi.Icon).res
    val isIncome = state.type == TransactionType.INCOME
    val main = if (isIncome) data.income else data.expenses
    val other = if (isIncome) data.expenses else data.income
    val mainText = money(main, state.baseCurrency, isIncome = isIncome)
    // "+50.000" among the expenses, "-50.000" among the incomes
    val otherText = other.takeIf { it != 0.0 }?.let {
        if (isIncome) {
            money(-it, state.baseCurrency)
        } else {
            money(it, state.baseCurrency, sign = KitSign.Both, isIncome = true)
        }
    }
    val amounts = when {
        isUnused -> null
        state.isLoading -> Amounts(main = " ", other = null)
        else -> Amounts(mainText, otherText)
    }
    val spoken = when {
        state.isLoading -> name
        isUnused -> "$name, " + stringResource(R.string.k3_category_unused).lowercase()
        else -> listOfNotNull(
            name,
            spokenMoney(mainText),
            otherText?.let {
                val side = if (isIncome) R.string.k3_common_expense else R.string.k3_common_income
                stringResource(side) + " " + spokenMoney(money(other, state.baseCurrency))
            },
        ).joinToString()
    }
    val move = reorder?.run { Modifier.reorderItem(index, count, spoken) } ?: Modifier
    val fly = "kt-${data.category.id.value}"
    if (state.isCompact) {
        KitRow(
            title = name,
            modifier = move,
            tile = { KitTile(TileUi.Icon(icon)) },
            value = mainText.takeUnless { state.isLoading },
            subvalue = otherText.takeUnless { state.isLoading },
            flyKey = fly,
            selected = isPaneSelected {
                it is TransactionsScreen && it.categoryId == data.category.id.value
            },
            onClick = onClick,
        )
    } else {
        CategoryCell(
            name = name,
            icon = icon,
            amounts = amounts,
            spoken = spoken.takeIf { reorder == null },
            onClick = onClick,
            modifier = move,
            tileModifier = Modifier.sharedFly(fly),
            selected = isPaneSelected {
                it is TransactionsScreen && it.categoryId == data.category.id.value
            },
        )
    }
}

@Composable
private fun CategoriesSheets(
    popup: CategoriesPopup,
    state: CategoriesScreenState,
    onEvent: (CategoriesScreenEvent) -> Unit,
    onPopup: (CategoriesPopup) -> Unit,
) {
    val close = { onPopup(CategoriesPopup.None) }
    when (popup) {
        CategoriesPopup.None -> Unit
        CategoriesPopup.Sort -> ListSheet(
            title = stringResource(R.string.k3_common_sort),
            options = SortChoices.map { OptionUi(title = stringResource(it.second)) },
            selected = SortChoices.indexOfFirst {
                // The balance of 2.0 counts as the biggest
                val shown = if (state.sortOrder == SortOrder.BALANCE_AMOUNT) SortOrder.EXPENSES else state.sortOrder
                it.first == shown
            },
            onPick = {
                val picked = SortChoices[it].first
                onEvent(CategoriesScreenEvent.SetSortOrder(picked))
                onPopup(if (picked == SortOrder.DEFAULT) CategoriesPopup.Arrange else CategoriesPopup.None)
            },
            onDismiss = close,
        )

        CategoriesPopup.Arrange -> ArrangeSheet(state, onEvent, close)

        CategoriesPopup.Period -> PeriodSheet(
            period = state.period,
            startDay = state.startDay,
            onPick = {
                onEvent(CategoriesScreenEvent.SetPeriod(it))
                close()
            },
            onDismiss = close,
            firstYear = state.firstYear,
            spending = state.spending,
            onYear = { onEvent(CategoriesScreenEvent.LoadSpending(it)) },
        )
    }
}

/** "Urutan sendiri": all categories of the type, every move is saved at once. */
@Composable
private fun ArrangeSheet(
    state: CategoriesScreenState,
    onEvent: (CategoriesScreenEvent) -> Unit,
    onDismiss: () -> Unit,
) {
    var order by remember(state.own) { mutableStateOf<List<CategoryData>>(state.own) }
    SortSheet(
        title = stringResource(R.string.k3_category_order_own),
        groups = listOf(
            SortGroup(
                title = null,
                rows = order.map {
                    val name = it.category.name.value
                    OptionUi(
                        title = name,
                        tile = categoryTile(it.category.icon?.id, name),
                        key = it.category.id.value,
                    )
                },
            )
        ),
        onMove = { _, from, to ->
            order = order.toMutableList().apply { add(to, removeAt(from)) }
            onEvent(CategoriesScreenEvent.Reorder(order.map { it.category.id }.toImmutableList()))
        },
        onDismiss = onDismiss,
        done = stringResource(R.string.k3_common_done),
    )
}
