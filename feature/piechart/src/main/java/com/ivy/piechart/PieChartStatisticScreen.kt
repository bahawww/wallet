package com.ivy.piechart

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.design.api.LocalTimeFormatter
import com.ivy.design.system.FitAmountText
import com.ivy.design.system.tabularNumbers
import com.ivy.design.system.warning
import com.ivy.legacy.ui.component.CategoryIcon
import com.ivy.legacy.utils.format
import com.ivy.legacy.utils.horizontalSwipeListener
import com.ivy.legacy.utils.rememberSwipeListenerState
import com.ivy.legacy.utils.shortenAmount
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.PieChartStatisticScreen
import com.ivy.navigation.TransactionsScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.component.EmptyState
import com.ivy.ui.component.GroupedListArrangement
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.component.LoadingState
import com.ivy.ui.component.WalletScaffold
import com.ivy.ui.component.groupedListItemColors
import com.ivy.ui.motion.ContainerKeys
import com.ivy.ui.motion.animatedLevel
import com.ivy.ui.motion.containerTransform
import com.ivy.ui.rememberScrollPositionListState
import com.ivy.wallet.ui.theme.modal.ChoosePeriodModal
import com.ivy.wallet.ui.theme.wallet.PeriodSelector
import kotlinx.collections.immutable.toImmutableList

private const val SpokenCategories = 5
private const val MaxCenterLength = 20
private const val MinPercent = 0.1
private const val TrackAlpha = 0.12f
private const val ClearRisePercent = 20

@ExperimentalFoundationApi
@Composable
fun BoxWithConstraintsScope.PieChartStatisticScreen(
    screen: PieChartStatisticScreen
) {
    val model: PieChartStatisticViewModel = screenScopedViewModel()
    val viewModel = remember(screen) { model.apply { open(screen) } }
    val uiState = viewModel.uiState()

    LaunchedEffect(Unit) {
        viewModel.onEvent(PieChartStatisticEvent.OnStart(screen))
    }

    PieChartStatisticUi(
        state = uiState,
        onEvent = viewModel::onEvent,
        entrance = viewModel.entrance
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun BoxWithConstraintsScope.PieChartStatisticUi(
    state: PieChartStatisticState,
    onEvent: (PieChartStatisticEvent) -> Unit = {},
    entrance: Animatable<Float, AnimationVector1D> = remember { Animatable(0f) }
) {
    val nav = navigation()
    val listState = rememberScrollPositionListState(key = "item_pie_chart_lazy_column")
    val isIncome = state.transactionType == TransactionType.INCOME
    val title = stringResource(if (isIncome) R.string.income else R.string.expenses)
    // The view model puts transfers between accounts in the list but not always in the total,
    // so the shares are taken from what the ring shows
    val slices = remember(state.categoryAmounts) {
        state.categoryAmounts.filter { it.amount > 0.0 }.toImmutableList()
    }
    val slicesTotal = slices.sumOf { it.amount }
    val showTransactions = { slice: CategoryAmount ->
        nav.navigateTo(
            TransactionsScreen(
                categoryId = slice.category?.id?.value,
                unspecifiedCategory = slice.isCategoryUnspecified,
                transactionType = state.transactionType,
                accountIdFilterList = state.accountIdFilterList,
                transactions = slice.associatedTransactions
            )
        )
    }

    val addTransaction = {
        nav.navigateTo(
            EditTransactionScreen(
                initialTransactionId = null,
                type = state.transactionType
            )
        )
    }

    WalletScaffold(
        modifier = Modifier.testTag("piechart_title"),
        title = title,
        onBack = { nav.back() },
        actions = {
            if (!state.showCloseButtonOnly) {
                AddTransactionButton(isIncome = isIncome, onClick = addTransaction)
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = innerPadding + PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = GroupedListArrangement
        ) {
            if (!state.showCloseButtonOnly) {
                item(key = "period") { Period(state, onEvent) }
            }

            if (state.loading) {
                item(key = "loading") { LoadingState(Modifier.height(320.dp)) }
            } else if (slices.isEmpty()) {
                item(key = "empty") {
                    EmptyState(
                        icon = if (isIncome) R.drawable.ic_income else R.drawable.ic_expense,
                        title = stringResource(R.string.no_transactions),
                        text = stringResource(R.string.pie_chart_empty_hint)
                    ) {
                        if (!state.showCloseButtonOnly) {
                            Button(onClick = addTransaction, shapes = ButtonDefaults.shapes()) {
                                Text(
                                    stringResource(
                                        if (isIncome) R.string.add_income else R.string.add_expense
                                    )
                                )
                            }
                        }
                    }
                }
            } else {
                item(key = "donut") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        PieChart(
                            slices = slices,
                            selectedCategory = state.selectedCategory,
                            entrance = entrance,
                            description = donutDescription(title, state, slices, slicesTotal),
                            onSliceClick = { onEvent(PieChartStatisticEvent.OnCategoryClicked(it)) }
                        ) {
                            DonutCenter(
                                state = state,
                                slices = slices,
                                slicesTotal = slicesTotal,
                                onShowTransactions = showTransactions
                            )
                        }
                    }
                }

                state.comparison?.let { comparison ->
                    item(key = "comparison") {
                        TotalComparison(comparison, state.transactionType, state.baseCurrency)
                    }
                }

                itemsIndexed(
                    items = slices,
                    key = { _, slice -> slice.category?.id?.value?.toString() ?: "unspecified" }
                ) { index, slice ->
                    val categoryId = slice.category?.id?.value
                    CategoryRow(
                        modifier = Modifier
                            .animateItem()
                            .containerTransform(
                                key = categoryId?.let(ContainerKeys::category),
                                shape = ListItemDefaults.segmentedShapes(index, slices.size).shape
                            ),
                        barKey = "share-${state.transactionType}-$categoryId",
                        index = index,
                        count = slices.size,
                        slice = slice,
                        type = state.transactionType,
                        share = slice.amount / slicesTotal,
                        currency = state.baseCurrency,
                        comparison = state.comparison,
                        selected = state.selectedCategory?.let { it.category == slice.category } == true,
                        onClick = { onEvent(PieChartStatisticEvent.OnCategoryClicked(slice.category)) },
                        onShowTransactions = { showTransactions(slice) }
                    )
                }
            }
        }
    }

    ChoosePeriodModal(
        modal = state.choosePeriodModal,
        dismiss = {
            onEvent(PieChartStatisticEvent.OnShowMonthModal(null))
        }
    ) {
        onEvent(PieChartStatisticEvent.OnSetPeriod(it))
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AddTransactionButton(isIncome: Boolean, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        shapes = IconButtonDefaults.shapes()
    ) {
        Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = stringResource(
                if (isIncome) R.string.add_income else R.string.add_expense
            )
        )
    }
}

@Composable
private fun Period(
    state: PieChartStatisticState,
    onEvent: (PieChartStatisticEvent) -> Unit
) {
    val previous = { onEvent(PieChartStatisticEvent.OnSelectPreviousMonth) }
    val next = { onEvent(PieChartStatisticEvent.OnSelectNextMonth) }
    PeriodSelector(
        modifier = Modifier.horizontalSwipeListener(
            sensitivity = 75,
            state = rememberSwipeListenerState(),
            onSwipeLeft = next,
            onSwipeRight = previous
        ),
        period = state.period,
        onPreviousMonth = previous,
        onNextMonth = next,
        onShowChoosePeriodModal = {
            onEvent(PieChartStatisticEvent.OnShowMonthModal(state.period))
        }
    )
}

/** The total, or the selected category. A tap on the category opens its transactions. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DonutCenter(
    state: PieChartStatisticState,
    slices: List<CategoryAmount>,
    slicesTotal: Double,
    onShowTransactions: (CategoryAmount) -> Unit
) {
    val selected = state.selectedCategory?.let { selection ->
        slices.firstOrNull { it.category == selection.category }
    }
    Column(
        modifier = Modifier
            .clip(MaterialTheme.shapes.largeIncreased)
            .then(
                if (selected != null) {
                    Modifier.clickable(
                        onClickLabel = stringResource(R.string.show_transactions),
                        onClick = { onShowTransactions(selected) }
                    )
                } else {
                    Modifier
                }
            )
            .width(184.dp)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val scheme = MaterialTheme.motionScheme
        AnimatedContent(
            targetState = CenterText(
                category = selected?.let { categoryName(it.category) },
                amount = centerAmount(selected?.amount ?: state.totalAmount, state.baseCurrency),
                detail = if (selected != null) {
                    percentText(selected.amount / slicesTotal)
                } else {
                    pluralStringResource(R.plurals.categories_count, slices.size, slices.size)
                }
            ),
            transitionSpec = {
                val enter = fadeIn(scheme.defaultEffectsSpec()) +
                    scaleIn(scheme.defaultSpatialSpec(), initialScale = 0.85f)
                enter togetherWith fadeOut(scheme.fastEffectsSpec()) using null
            },
            contentAlignment = Alignment.Center,
            label = "Donut center"
        ) { center ->
            CenterContent(center)
        }
    }
}

private data class CenterText(val category: String?, val amount: String, val detail: String)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CenterContent(center: CenterText) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (center.category != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    modifier = Modifier.weight(1f, fill = false),
                    text = center.category,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    modifier = Modifier.size(20.dp),
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        FitAmountText(
            modifier = if (center.category == null) {
                Modifier.testTag("piechart_total_amount")
            } else {
                Modifier
            },
            text = center.amount,
            style = MaterialTheme.typography.displaySmallEmphasized,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Text(
            text = center.detail,
            style = MaterialTheme.typography.bodyMedium.tabularNumbers(),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CategoryRow(
    barKey: String,
    index: Int,
    count: Int,
    slice: CategoryAmount,
    type: TransactionType,
    share: Double,
    currency: String,
    comparison: ComparisonState?,
    selected: Boolean,
    onClick: () -> Unit,
    onShowTransactions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val color = categoryColor(slice.category)
    GroupedListItem(
        modifier = modifier.semantics { this.selected = selected },
        index = index,
        count = count,
        onClick = onClick,
        colors = groupedListItemColors(
            if (selected) scheme.surfaceContainerHigh else scheme.surfaceContainerLow
        ),
        leading = {
            CategoryIcon(iconName = slice.category?.icon?.id, color = color)
        },
        supporting = {
            Column {
                Row(
                    modifier = Modifier.padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ShareBar(
                        key = barKey,
                        modifier = Modifier.weight(1f),
                        share = share,
                        color = color
                    )
                    Text(
                        modifier = Modifier.widthIn(min = 48.dp),
                        text = percentText(share),
                        style = MaterialTheme.typography.bodyMedium.tabularNumbers(),
                        color = scheme.onSurfaceVariant,
                        textAlign = TextAlign.End
                    )
                }
                if (comparison != null) {
                    val change = comparison.result?.categories?.get(slice.category?.id)
                    ChangeLine(
                        modifier = Modifier.padding(top = 4.dp),
                        change = change,
                        text = change?.let { categoryChangeText(it, comparison.name()) },
                        type = type,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                AnimatedVisibility(visible = selected) {
                    FilledTonalButton(
                        modifier = Modifier.padding(top = 8.dp),
                        onClick = onShowTransactions,
                        shapes = ButtonDefaults.shapes()
                    ) {
                        Text(stringResource(R.string.show_transactions))
                    }
                }
            }
        }
    ) {
        // A long amount goes to its own line instead of squeezing the name
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                modifier = Modifier.padding(end = 12.dp),
                text = categoryName(slice.category),
                style = MaterialTheme.typography.bodyLargeEmphasized,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            FitAmountText(
                text = "${slice.amount.format(currency)} $currency",
                style = MaterialTheme.typography.bodyLargeEmphasized,
                color = scheme.onSurface
            )
        }
    }
}

@Composable
private fun TotalComparison(
    comparison: ComparisonState,
    type: TransactionType,
    currency: String,
) {
    val result = comparison.result
    ChangeLine(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 16.dp),
        change = result?.total,
        text = result?.let {
            totalChangeText(
                change = it.total,
                difference = "${it.difference.format(currency)} $currency",
                than = comparison.name()
            )
        },
        type = type,
        style = MaterialTheme.typography.bodyMedium.copy(lineBreak = LineBreak.Heading),
        // The sentence is long: its room is kept so that the rows do not move when it comes.
        // Beside two centered lines the icon would float on its own.
        minLines = 2,
        showIcon = false
    )
}

/** Takes its room also while there is no [text] yet, so that nothing moves when it comes. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ChangeLine(
    change: AmountChange?,
    text: String?,
    type: TransactionType,
    style: TextStyle,
    modifier: Modifier = Modifier,
    minLines: Int = 1,
    showIcon: Boolean = true,
) {
    val alpha by animateFloatAsState(
        targetValue = if (text == null) 0f else 1f,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "Change"
    )
    // Spending more is not bad by itself: only a clear rise of expenses gets a quiet warning
    val color = if (
        type == TransactionType.EXPENSE &&
        change is AmountChange.Up &&
        change.percent >= ClearRisePercent
    ) {
        MaterialTheme.colorScheme.warning
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        modifier = modifier.graphicsLayer { this.alpha = alpha },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val icon = when (change) {
            is AmountChange.Up -> Icons.Rounded.KeyboardArrowUp
            is AmountChange.Down -> Icons.Rounded.KeyboardArrowDown
            else -> null
        }
        if (icon != null && showIcon) {
            Icon(
                modifier = Modifier.size(18.dp),
                imageVector = icon,
                contentDescription = null,
                tint = color
            )
        }
        Text(
            modifier = Modifier.weight(1f, fill = false),
            text = text.orEmpty(),
            style = style.tabularNumbers(),
            color = color,
            textAlign = TextAlign.Center,
            minLines = minLines
        )
    }
}

/** The month, or the days of it that count while the shown month is still running. */
@Composable
private fun ComparisonState.name(): String =
    if (range.sameDays) range.range.toDisplay(LocalTimeFormatter.current) else monthName

@Composable
private fun categoryChangeText(change: AmountChange, than: String): String = when (change) {
    AmountChange.New -> stringResource(R.string.change_new)
    AmountChange.Same -> stringResource(R.string.change_same, than)
    is AmountChange.Up -> if (change.moreThanTenfold) {
        stringResource(R.string.change_up_tenfold, than)
    } else {
        stringResource(R.string.change_up, change.percent, than)
    }

    is AmountChange.Down -> stringResource(R.string.change_down, change.percent, than)
}

@Composable
private fun totalChangeText(
    change: AmountChange,
    difference: String,
    than: String,
): String = when (change) {
    AmountChange.New -> stringResource(R.string.total_change_new, than)
    AmountChange.Same -> stringResource(R.string.change_same, than)
    is AmountChange.Up -> if (change.moreThanTenfold) {
        stringResource(R.string.total_change_up_tenfold, difference, than)
    } else {
        stringResource(R.string.total_change_up, change.percent, difference, than)
    }

    is AmountChange.Down ->
        stringResource(R.string.total_change_down, change.percent, difference, than)
}

@Composable
private fun ShareBar(key: String, share: Double, color: Color, modifier: Modifier = Modifier) {
    val level = animatedLevel(key, share.toFloat())
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = TrackAlpha)
    Canvas(
        modifier = modifier
            .height(4.dp)
    ) {
        val round = CornerRadius(size.height / 2)
        val filled = (size.width * level()).coerceAtLeast(size.height)
        val left = if (layoutDirection == LayoutDirection.Rtl) size.width - filled else 0f
        drawRoundRect(color = track, cornerRadius = round)
        drawRoundRect(color, Offset(left, 0f), Size(filled, size.height), round)
    }
}

/** The hole of the ring is narrow, so a very long amount is shortened instead of cut. */
private fun centerAmount(amount: Double, currency: String): String {
    val full = "${amount.format(currency)} $currency"
    return if (full.length > MaxCenterLength) "${shortenAmount(amount, currency)} $currency" else full
}

@Composable
private fun categoryName(category: Category?): String =
    category?.name?.value ?: stringResource(R.string.unspecified)

@Composable
private fun percentText(share: Double): String {
    val percent = share * 100
    return stringResource(
        R.string.percent,
        if (percent < MinPercent) "<${MinPercent.format(1)}" else percent.format(1)
    )
}

/** What the ring shows, for screen readers. The rows below it have all categories. */
@Composable
private fun donutDescription(
    title: String,
    state: PieChartStatisticState,
    slices: List<CategoryAmount>,
    slicesTotal: Double
): String {
    val largest = slices.take(SpokenCategories).map {
        "${categoryName(it.category)} ${percentText(it.amount / slicesTotal)}"
    }
    return "$title ${state.totalAmount.format(state.baseCurrency)} ${state.baseCurrency}. " +
        largest.joinToString()
}
