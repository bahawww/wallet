package com.ivy.piechart

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ivy.base.model.TransactionType
import com.ivy.design.api.LocalTimeConverter
import com.ivy.design.api.LocalTimeFormatter
import com.ivy.design.api.LocalTimeProvider
import com.ivy.design.system.FitAmountText
import com.ivy.design.system.income
import com.ivy.design.system.rowAmount
import com.ivy.design.system.rowDetail
import com.ivy.design.system.tabularNumbers
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.ivyWalletCtx
import com.ivy.legacy.ui.component.CategoryIcon
import com.ivy.legacy.utils.format
import com.ivy.legacy.utils.onScreenStart
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.PieChartStatisticScreen
import com.ivy.navigation.TransactionsScreen
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.ui.component.ChoiceChip
import com.ivy.ui.component.FirstTransactionRow
import com.ivy.ui.component.GroupTitle
import com.ivy.ui.component.GroupedListArrangement
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.component.LoadingState
import com.ivy.ui.component.NumberHeader
import com.ivy.ui.component.TabBottomSpace
import com.ivy.ui.component.TabScaffold
import com.ivy.ui.component.WalletScaffold
import com.ivy.ui.component.groupedShape
import com.ivy.ui.motion.movement
import com.ivy.wallet.ui.theme.modal.ChoosePeriodModal
import com.ivy.wallet.ui.theme.modal.ChoosePeriodModalData
import kotlin.math.roundToInt

/** One instance, so that the page keeps what it shows while another tab is open. */
private val AllAccounts = PieChartStatisticScreen(type = TransactionType.EXPENSE)

/** The first page of the analysis: how the money of a month is spread over the categories. */
@Composable
fun BoxWithConstraintsScope.CategoriesPage(pages: @Composable () -> Unit) {
    val viewModel = categoriesViewModel(key = "Categories page", screen = AllAccounts)
    CategoriesUi(state = viewModel.uiState(), onEvent = viewModel::onEvent, pages = pages)
}

/**
 * The view models of these screens live in the activity. Under one [key] the page of the tab would show
 * the amounts of one account while the screen of that account goes back.
 */
@Composable
internal fun categoriesViewModel(key: String, screen: PieChartStatisticScreen): CategoriesPageViewModel {
    val model: CategoriesPageViewModel = viewModel(key = key)
    val viewModel = remember(model, screen) { model.apply { open(screen) } }
    onScreenStart {
        viewModel.onEvent(CategoriesPageEvent.OnStart(screen))
    }
    return viewModel
}

/** With [pages], the choice between the pages of the tab, it is one of them. Without, it is a screen. */
@Composable
internal fun BoxWithConstraintsScope.CategoriesUi(
    state: CategoriesPageState,
    onEvent: (CategoriesPageEvent) -> Unit,
    pages: (@Composable () -> Unit)? = null,
) {
    val nav = navigation()
    var periodToChange by remember { mutableStateOf<ChoosePeriodModalData?>(null) }
    val periodChip = @Composable {
        if (state.hasPeriod) {
            ChoiceChip(
                text = state.period.shortName(),
                onClick = { periodToChange = ChoosePeriodModalData(period = state.period) }
            )
        }
    }
    val content = @Composable { innerPadding: PaddingValues ->
        CategoriesList(state, onEvent, pages, innerPadding)
    }
    if (pages != null) {
        TabScaffold(
            modifier = Modifier.testTag("piechart_title"),
            title = stringResource(R.string.analysis),
            actions = { periodChip() },
            content = content
        )
    } else {
        WalletScaffold(
            modifier = Modifier.testTag("piechart_title"),
            title = stringResource(R.string.categories),
            onBack = { nav.back() },
            actions = { periodChip() },
            content = content
        )
    }

    ChoosePeriodModal(
        modal = periodToChange,
        dismiss = { periodToChange = null }
    ) {
        onEvent(CategoriesPageEvent.OnSetPeriod(it))
    }
}

@Composable
private fun CategoriesList(
    state: CategoriesPageState,
    onEvent: (CategoriesPageEvent) -> Unit,
    pages: (@Composable () -> Unit)?,
    innerPadding: PaddingValues,
) {
    val nav = navigation()
    val showTransactions = { shown: CategoryAmount, type: TransactionType ->
        nav.navigateTo(
            TransactionsScreen(
                categoryId = shown.category?.id?.value,
                unspecifiedCategory = shown.isCategoryUnspecified,
                transactionType = type,
                accountIdFilterList = state.accountIdFilterList,
                transactions = shown.associatedTransactions
            )
        )
    }
    val chart = state.chart
    val selected = remember(chart, state.selectedKey) { chart?.find(state.selectedKey) }
    // On a screen of its own only what the screen is about is shown
    val showsIncome = pages != null && state.income.isNotEmpty()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            top = innerPadding.calculateTopPadding(),
            end = 16.dp,
            bottom = innerPadding.calculateBottomPadding() + if (pages != null) TabBottomSpace else 24.dp
        ),
        verticalArrangement = GroupedListArrangement
    ) {
        if (pages != null) item(key = "pages") { pages() }
        if (chart == null) {
            item(key = "loading") { LoadingState(Modifier.fillParentMaxHeight(LoadingPart)) }
            return@LazyColumn
        }
        item(key = "number") {
            ShownAmount(
                modifier = Modifier.padding(top = if (pages != null) 20.dp else 8.dp),
                state = state,
                chart = chart,
                selected = selected,
                onShowTransactions = { showTransactions(it, state.transactionType) }
            )
        }
        if (chart.rows.isNotEmpty()) {
            val select = { share: ChartShare -> onEvent(CategoriesPageEvent.OnSelect(share.key)) }
            chartRows(chart, selected, state.baseCurrency, select)
        }
        if (showsIncome) {
            incomeRows(state) { showTransactions(it, TransactionType.INCOME) }
        }
        if (!state.hasTransactions) {
            item(key = "first") {
                FirstTransactionRow(
                    modifier = Modifier.padding(top = 20.dp),
                    onClick = {
                        nav.navigateTo(
                            EditTransactionScreen(initialTransactionId = null, type = TransactionType.EXPENSE)
                        )
                    }
                )
            }
        } else if (chart.rows.isEmpty() && !showsIncome) {
            item(key = "nothing") {
                Text(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 20.dp),
                    text = stringResource(R.string.no_transactions),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun LazyListScope.chartRows(
    chart: CategoryChart,
    selected: ChartShare?,
    currency: String,
    onSelect: (ChartShare) -> Unit,
) {
    item(key = "strip") {
        CategoryStrip(
            modifier = Modifier.padding(8.dp),
            parts = chart.parts,
            selected = selected,
            onSelect = onSelect
        )
    }
    itemsIndexed(
        items = chart.rows,
        key = { _, row -> row.key },
        contentType = { _, _ -> "category" }
    ) { index, row ->
        ShareRow(
            index = index,
            count = chart.rows.size,
            share = row,
            currency = currency,
            isSelected = selected != null && row.overlaps(selected),
            onClick = { onSelect(row) }
        )
    }
}

private fun LazyListScope.incomeRows(state: CategoriesPageState, onClick: (CategoryAmount) -> Unit) {
    item(key = "income") { GroupTitle(stringResource(R.string.income)) }
    itemsIndexed(
        items = state.income,
        key = { _, shown -> "income ${shown.key}" },
        contentType = { _, _ -> "income" }
    ) { index, shown ->
        CategoryRow(
            index = index,
            count = state.income.size,
            category = shown,
            onClick = { onClick(shown) },
            leading = { CategoryIcon(iconName = shown.category?.icon?.id) }
        ) {
            FitAmountText(
                text = if (state.hideIncome) HiddenAmount else "+${shown.amount.format(state.baseCurrency)}",
                style = MaterialTheme.typography.rowAmount,
                color = MaterialTheme.colorScheme.income
            )
        }
    }
}

/** The total, or what is selected. A selected category opens its transactions. */
@Composable
private fun ShownAmount(
    state: CategoriesPageState,
    chart: CategoryChart,
    selected: ChartShare?,
    onShowTransactions: (CategoryAmount) -> Unit,
    modifier: Modifier = Modifier,
) {
    val total = chart.total.format(state.baseCurrency)
    val change = rememberChange(selected?.key)
    val openLabel = stringResource(R.string.show_transactions)
    val category = selected?.category
    NumberHeader(
        modifier = modifier
            .graphicsLayer {
                alpha = lerp(ChangeOpacity, 1f, change())
                translationY = (1f - change()) * ChangeShift.toPx()
            }
            .semantics {
                liveRegion = LiveRegionMode.Polite
                if (category != null) onClick(label = openLabel, action = null)
            },
        label = selected?.name() ?: stringResource(
            if (state.transactionType == TransactionType.INCOME) R.string.income else R.string.expenses
        ),
        onClick = category?.let { { onShowTransactions(it) } }
    ) { style, place ->
        FitAmountText(
            modifier = if (selected == null) place.testTag("piechart_total_amount") else place,
            text = selected?.amount?.format(state.baseCurrency) ?: total,
            style = style,
            // The digits keep their size when a category is selected
            fitText = total
        )
    }
}

/** From 0 to 1 each time that the [key] changes, but not when it is there from the start. */
@Composable
private fun rememberChange(key: String?): () -> Float {
    val shown = remember { ShownKey(key) }
    val progress = remember(key) { Animatable(if (shown.key == key) 1f else 0f) }
    LaunchedEffect(progress) {
        shown.key = key
        progress.animateTo(1f, movement(SelectMillis))
    }
    return progress::value
}

private class ShownKey(var key: String?)

@Composable
private fun ShareRow(
    index: Int,
    count: Int,
    share: ChartShare,
    currency: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val category = share.category ?: return
    val color = share.tone.on(MaterialTheme.colorScheme)
    CategoryRow(
        modifier = Modifier
            .semantics { selected = isSelected }
            .tinted(isSelected, color, remember(index, count) { groupedShape(index, count) }),
        index = index,
        count = count,
        category = category,
        onClick = onClick,
        leading = { CategoryIcon(iconName = category.category?.icon?.id, tint = color) }
    ) {
        FitAmountText(
            text = category.amount.format(currency),
            style = MaterialTheme.typography.rowAmount,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = percentText(share.share),
            style = MaterialTheme.typography.rowDetail.tabularNumbers(),
            maxLines = 1
        )
    }
}

@Composable
private fun CategoryRow(
    index: Int,
    count: Int,
    category: CategoryAmount,
    onClick: () -> Unit,
    leading: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    amount: @Composable () -> Unit,
) {
    GroupedListItem(
        modifier = modifier,
        index = index,
        count = count,
        onClick = onClick,
        leading = leading,
        trailing = {
            Column(
                // A very long amount gets smaller and does not squeeze the name
                modifier = Modifier.widthIn(max = 136.dp),
                horizontalAlignment = Alignment.End
            ) { amount() }
        }
    ) {
        Text(
            text = category.name(),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Fades over the row, so that the row itself is not drawn with another card for each step. */
@Composable
private fun Modifier.tinted(isTinted: Boolean, color: Color, shape: Shape): Modifier {
    val strength = animateFloatAsState(
        targetValue = if (isTinted) SelectedTint else 0f,
        animationSpec = movement(SelectMillis),
        label = "Selected row"
    )
    return drawWithContent {
        drawContent()
        if (strength.value > 0f) {
            drawOutline(shape.createOutline(size, layoutDirection, this), color, alpha = strength.value)
        }
    }
}

@Composable
private fun TimePeriod.shortName(): String = toDisplayShort(
    startDateOfMonth = ivyWalletCtx().startDayOfMonth,
    timeConverter = LocalTimeConverter.current,
    timeProvider = LocalTimeProvider.current,
    timeFormatter = LocalTimeFormatter.current
)

@Composable
private fun CategoryAmount.name(): String = category?.name?.value ?: stringResource(R.string.unspecified)

@Composable
internal fun ChartShare.name(): String = category?.name() ?: stringResource(R.string.other)

@Composable
internal fun percentText(share: Double): String {
    val percent = (share * 100).roundToInt()
    return stringResource(R.string.percent, if (percent == 0) "<${1.0.format(0)}" else percent.toDouble().format(0))
}

private const val HiddenAmount = "****"
private const val LoadingPart = 0.5f
private const val ChangeOpacity = 0.15f
private const val SelectedTint = 0.12f
private val ChangeShift = 5.dp
