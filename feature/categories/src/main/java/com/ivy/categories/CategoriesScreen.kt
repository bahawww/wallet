package com.ivy.categories

import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ivy.base.legacy.Theme
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.design.l0_system.toComposeColor
import com.ivy.design.system.FitAmountText
import com.ivy.design.system.income
import com.ivy.design.system.tabularNumbers
import com.ivy.design.system.userColor
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.ui.component.CategoryIcon
import com.ivy.legacy.utils.format
import com.ivy.legacy.utils.shortenAmount
import com.ivy.legacy.utils.shouldShortAmount
import com.ivy.navigation.CategoriesScreen
import com.ivy.navigation.TransactionsScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.component.EmptyState
import com.ivy.ui.component.GroupedListArrangement
import com.ivy.ui.component.SearchField
import com.ivy.ui.component.GroupTitle
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.component.WalletScaffold
import com.ivy.ui.component.groupedListItemColors
import com.ivy.ui.motion.ContainerKeys
import com.ivy.ui.motion.animatedLevel
import com.ivy.ui.motion.containerTransform
import com.ivy.ui.motion.startOrigin
import com.ivy.ui.rememberScrollPositionListState
import com.ivy.wallet.domain.data.SortOrder
import com.ivy.wallet.ui.theme.components.ReorderModalSingleType
import com.ivy.wallet.ui.theme.modal.IvyModal
import com.ivy.wallet.ui.theme.modal.ModalTitle
import com.ivy.wallet.ui.theme.modal.edit.CategoryModal
import com.ivy.wallet.ui.theme.modal.edit.CategoryModalData
import java.util.UUID
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Composable
fun BoxWithConstraintsScope.CategoriesScreen(screen: CategoriesScreen) {
    val viewModel: CategoriesViewModel = screenScopedViewModel()
    val state = viewModel.uiState()

    UI(
        state = state,
        onEvent = viewModel::onEvent
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BoxWithConstraintsScope.UI(
    state: CategoriesScreenState = CategoriesScreenState(
        compactCategoriesModeEnabled = false,
        showCategorySearchBar = false
    ),
    onEvent: (CategoriesScreenEvent) -> Unit = {}
) {
    val nav = navigation()
    val ivyContext = com.ivy.legacy.ivyWalletCtx()
    var listState = rememberLazyListState()
    if (!state.categories.isEmpty()) {
        listState = rememberScrollPositionListState(
            key = "categories_lazy_column",
            initialFirstVisibleItemIndex = ivyContext.categoriesListState?.firstVisibleItemIndex
                ?: 0,
            initialFirstVisibleItemScrollOffset = ivyContext.categoriesListState?.firstVisibleItemScrollOffset
                ?: 0
        )
    }

    var query by remember { mutableStateOf("") }
    val groups = remember(state.categories, state.sortOrder) {
        groupByUse(state.categories, state.sortOrder)
    }
    // A group title brings its own space above it
    val titled = groups.expenses.isNotEmpty() || groups.income.isNotEmpty()
    val openCategory: (CategoryData) -> Unit = {
        nav.navigateTo(
            TransactionsScreen(
                accountId = null,
                categoryId = it.category.id.value
            )
        )
    }

    WalletScaffold(
        title = stringResource(R.string.categories),
        onBack = { nav.back() },
        actions = {
            IconButton(
                shapes = IconButtonDefaults.shapes(),
                onClick = {
                    onEvent(CategoriesScreenEvent.OnSortOrderModalVisible(visible = true))
                }
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_sort_by_alpha_24),
                    contentDescription = stringResource(R.string.sort_by)
                )
            }
            IconButton(
                modifier = Modifier.testTag("reorder_button"),
                shapes = IconButtonDefaults.shapes(),
                onClick = {
                    onEvent(CategoriesScreenEvent.OnReorderModalVisible(true))
                }
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_reorder),
                    contentDescription = stringResource(R.string.reorder)
                )
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    onEvent(
                        CategoriesScreenEvent.OnCategoryModalVisible(
                            CategoryModalData(category = null)
                        )
                    )
                },
                icon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_plus),
                        contentDescription = stringResource(R.string.add_category)
                    )
                },
                text = { Text(text = stringResource(R.string.add_category)) }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            // Room for the extended FAB over the last row.
            contentPadding = innerPadding +
                PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = GroupedListArrangement
        ) {
            if (query.isBlank() && groups.expenses.isNotEmpty()) {
                item(key = "spent") {
                    SpentThisMonth(
                        modifier = Modifier.padding(bottom = if (state.showCategorySearchBar) 24.dp else 0.dp),
                        expenses = groups.expenses,
                        currency = state.baseCurrency
                    )
                }
            }

            if (state.showCategorySearchBar) {
                item(key = "search_bar") {
                    SearchField(
                        modifier = Modifier.padding(bottom = if (titled) 0.dp else 16.dp),
                        query = query,
                        placeholder = stringResource(R.string.search_categories),
                        onQueryChange = {
                            query = it
                            onEvent(CategoriesScreenEvent.OnSearchQueryUpdate(it))
                        }
                    )
                }
            }

            if (state.categories.isEmpty() && !state.loading) {
                item(key = "empty_state") {
                    EmptyCategories(searching = query.isNotBlank())
                }
            }

            categoryGroup(
                titleKey = "title_expenses",
                title = R.string.expenses,
                categories = groups.expenses,
                currency = state.baseCurrency,
                compact = state.compactCategoriesModeEnabled,
                onClick = openCategory
            )
            categoryGroup(
                titleKey = "title_income",
                title = R.string.income,
                categories = groups.income,
                currency = state.baseCurrency,
                compact = state.compactCategoriesModeEnabled,
                onClick = openCategory
            )
            categoryGroup(
                titleKey = "title_unused",
                // Alone, the unused categories are simply the categories
                title = R.string.categories_without_transactions.takeIf { titled },
                categories = groups.unused,
                currency = state.baseCurrency,
                compact = state.compactCategoriesModeEnabled,
                onClick = openCategory
            )
        }
    }

    ReorderModalSingleType(
        visible = state.reorderModalVisible,
        initialItems = remember(groups, state.categories, state.sortOrder) {
            groups.toReorder(state.categories, state.sortOrder)
        },
        dismiss = {
            onEvent(CategoriesScreenEvent.OnReorderModalVisible(false))
        },
        onReordered = {
            onEvent(CategoriesScreenEvent.OnReorder(it))
        }
    ) { _, item ->
        CategoryIcon(
            iconName = item.category.icon?.id,
            color = item.category.color.value.toComposeColor()
        )
        Text(
            modifier = Modifier.padding(start = 16.dp),
            text = item.category.name.value,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }

    CategoryModal(
        modal = state.categoryModalData,
        onCreateCategory = {
            onEvent(CategoriesScreenEvent.OnCreateCategory(it))
        },
        onEditCategory = { },
        dismiss = {
            onEvent(CategoriesScreenEvent.OnCategoryModalVisible(null))
        }
    )

    SortModal(
        initialType = state.sortOrder,
        items = state.sortOrderItems,
        visible = state.sortModalVisible,
        dismiss = {
            onEvent(CategoriesScreenEvent.OnSortOrderModalVisible(visible = false))
        },
        onSortOrderChange = {
            onEvent(CategoriesScreenEvent.OnSortOrderChange(it))
        }
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun LazyListScope.categoryGroup(
    titleKey: String,
    @StringRes title: Int?,
    categories: ImmutableList<CategoryData>,
    currency: String,
    compact: Boolean,
    onClick: (CategoryData) -> Unit,
) {
    if (categories.isEmpty()) return

    if (title != null) {
        item(key = titleKey) {
            GroupTitle(modifier = Modifier.animateItem(), text = stringResource(title))
        }
    }
    itemsIndexed(
        items = categories,
        key = { _, it -> it.category.id.value }
    ) { index, categoryData ->
        CategoryRow(
            modifier = Modifier
                .animateItem()
                .containerTransform(
                    key = ContainerKeys.category(categoryData.category.id.value),
                    shape = ListItemDefaults.segmentedShapes(index, categories.size).shape
                ),
            index = index,
            count = categories.size,
            categoryData = categoryData,
            currency = currency,
            compact = compact,
            onClick = { onClick(categoryData) }
        )
    }
}

/** What the categories cost this month, split by the colors of their icons. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SpentThisMonth(
    expenses: ImmutableList<CategoryData>,
    currency: String,
    modifier: Modifier = Modifier,
) {
    val total = expenses.sumOf { it.monthlyExpenses }
    Column(modifier = modifier.padding(start = 8.dp, end = 8.dp)) {
        Text(
            text = stringResource(R.string.spent_in_categories),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FitAmountText(
            text = "${total.format(currency)} $currency",
            style = MaterialTheme.typography.displaySmallEmphasized
        )
        if (expenses.size > 1) {
            val grown = animatedLevel("categories-spent", 1f)
            val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
            Row(
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = grown()
                        transformOrigin = startOrigin(rtl)
                    }
                    .fillMaxWidth()
                    .padding(top = 16.dp)
                    .height(12.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                spendingShares(expenses, MaxShares).forEach { share ->
                    Share(
                        amount = share.amount,
                        total = total,
                        color = share.category
                            ?.let { userColor(it.category.color.value.toComposeColor()) }
                            ?: MaterialTheme.colorScheme.outlineVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RowScope.Share(amount: Double, total: Double, color: Color) {
    val weight by animateFloatAsState(
        targetValue = (amount / total).toFloat().coerceAtLeast(MinShare),
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "Share"
    )
    Box(
        modifier = Modifier
            .weight(weight)
            .fillMaxHeight()
            .background(color = color, shape = CircleShape)
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CategoryRow(
    index: Int,
    count: Int,
    categoryData: CategoryData,
    currency: String,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val category = categoryData.category
    val spent = categoryData.monthlyExpenses > 0
    val earned = categoryData.monthlyIncome > 0
    // The amount of the group that the category is in
    val amountText: String
    val amountColor: Color
    when {
        spent -> {
            amountText = "${categoryData.monthlyExpenses.format(currency)} $currency"
            amountColor = MaterialTheme.colorScheme.onSurface
        }

        earned -> {
            amountText = "+${categoryData.monthlyIncome.format(currency)} $currency"
            amountColor = MaterialTheme.colorScheme.income
        }

        else -> {
            amountText = "${0.0.format(currency)} $currency"
            amountColor = MaterialTheme.colorScheme.onSurfaceVariant
        }
    }
    val showIncome = !compact && spent && earned
    val longAmount = amountText.length * LocalDensity.current.fontScale > MaxTrailingChars
    val amount: @Composable () -> Unit = {
        MonthAmount(text = amountText, color = amountColor)
    }

    GroupedListItem(
        modifier = modifier,
        index = index,
        count = count,
        onClick = onClick,
        leading = {
            CategoryIcon(
                iconName = category.icon?.id,
                color = category.color.value.toComposeColor(),
                size = if (compact) 40.dp else 48.dp
            )
        },
        supporting = if (showIncome || longAmount) {
            {
                Column {
                    if (longAmount) amount()
                    if (showIncome) {
                        AlsoIncome(income = categoryData.monthlyIncome, currency = currency)
                    }
                }
            }
        } else {
            null
        },
        trailing = amount.takeUnless { longAmount }
    ) {
        Text(
            text = category.name.value,
            style = MaterialTheme.typography.bodyLargeEmphasized,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** A longer amount goes below the name, or it leaves no space for the name. */
private const val MaxTrailingChars = 16

@Composable
private fun MonthAmount(text: String, color: Color) {
    FitAmountText(
        text = text,
        style = MaterialTheme.typography.titleMediumEmphasized,
        color = color
    )
}

/** The income of a category that is listed with the expenses. */
@Composable
private fun AlsoIncome(income: Double, currency: String) {
    val amount = if (shouldShortAmount(income)) {
        shortenAmount(income, currency)
    } else {
        income.format(currency)
    }
    Text(
        text = "+$amount $currency",
        style = MaterialTheme.typography.bodySmall.tabularNumbers(),
        color = MaterialTheme.colorScheme.income
    )
}

@Composable
private fun EmptyCategories(searching: Boolean) {
    if (searching) {
        EmptyState(
            icon = R.drawable.ic_search,
            title = stringResource(R.string.no_matches),
            text = stringResource(R.string.no_matches_description)
        )
    } else {
        EmptyState(
            icon = R.drawable.ic_categories,
            title = stringResource(R.string.no_categories),
            text = stringResource(R.string.no_categories_description)
        )
    }
}

@Composable
fun BoxWithConstraintsScope.SortModal(
    items: ImmutableList<SortOrder>,
    visible: Boolean,
    initialType: SortOrder,
    dismiss: () -> Unit,
    onSortOrderChange: (SortOrder) -> Unit,
) {
    IvyModal(
        visible = visible,
        dismiss = dismiss,
        PrimaryAction = { }
    ) {
        ModalTitle(text = stringResource(R.string.sort_by))

        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = GroupedListArrangement
        ) {
            items.forEachIndexed { index, item ->
                SortOrderRow(
                    index = index,
                    count = items.size,
                    sortOrder = item,
                    selected = item == initialType
                ) {
                    onSortOrderChange(item)
                    dismiss()
                }
            }
        }
    }
}

@Composable
private fun SortOrderRow(
    index: Int,
    count: Int,
    sortOrder: SortOrder,
    selected: Boolean,
    onClick: () -> Unit
) {
    GroupedListItem(
        modifier = Modifier.semantics {
            role = Role.RadioButton
            this.selected = selected
        },
        index = index,
        count = count,
        colors = groupedListItemColors(MaterialTheme.colorScheme.surfaceContainerHigh),
        onClick = onClick,
        leading = {
            Icon(
                modifier = Modifier.size(24.dp),
                painter = painterResource(
                    when (sortOrder) {
                        SortOrder.DEFAULT -> R.drawable.ic_reorder
                        SortOrder.BALANCE_AMOUNT -> R.drawable.ic_vue_money_coins
                        SortOrder.EXPENSES -> R.drawable.ic_expense
                        SortOrder.ALPHABETICAL -> R.drawable.ic_sort_by_alpha_24
                    }
                ),
                contentDescription = null
            )
        },
        trailing = { RadioButton(selected = selected, onClick = null) }
    ) {
        Text(
            text = stringResource(
                when (sortOrder) {
                    SortOrder.DEFAULT -> R.string.custom_order
                    SortOrder.BALANCE_AMOUNT -> R.string.balance_screen_title
                    SortOrder.EXPENSES -> R.string.expenses
                    SortOrder.ALPHABETICAL -> R.string.alphabetical
                }
            )
        )
    }
}

private const val MaxShares = 8
private const val MinShare = 0.02f

@Preview
@Composable
private fun PreviewCategoriesCompactModeEnabled(theme: Theme = Theme.LIGHT) {
    Preview(theme = theme, compactModeEnabled = true)
}

@Preview
@Composable
private fun PreviewCategoriesCompactModeEnabledAndSearchBarEnabled(theme: Theme = Theme.LIGHT) {
    Preview(theme = theme, compactModeEnabled = true, displaySearchBarEnabled = true)
}

@Preview
@Composable
private fun Preview(
    theme: Theme = Theme.LIGHT,
    compactModeEnabled: Boolean = false,
    displaySearchBarEnabled: Boolean = false
) {
    IvyWalletPreview(theme) {
        val state = CategoriesScreenState(
            baseCurrency = "BGN",
            compactCategoriesModeEnabled = compactModeEnabled,
            showCategorySearchBar = displaySearchBarEnabled,
            categories = previewCategories(),
        )
        UI(state = state)
    }
}

@Preview
@Composable
private fun PreviewWithSearchBarEnabled(
    theme: Theme = Theme.LIGHT,
    compactModeEnabled: Boolean = false,
    displaySearchBarEnabled: Boolean = true
) {
    IvyWalletPreview(theme) {
        val state = CategoriesScreenState(
            baseCurrency = "BGN",
            compactCategoriesModeEnabled = compactModeEnabled,
            showCategorySearchBar = displaySearchBarEnabled,
            categories = previewCategories(),
        )
        UI(state = state)
    }
}

@Composable
private fun previewCategories(): ImmutableList<CategoryData> = persistentListOf(
    CategoryData(
        category = Category(
            id = CategoryId(UUID.randomUUID()),
            name = NotBlankTrimmedString.unsafe("Groceries"),
            color = ColorInt(MaterialTheme.colorScheme.primary.toArgb()),
            icon = IconAsset.unsafe("groceries"),
            orderNum = 0.0,
        ),
        monthlyBalance = -920.0,
        monthlyExpenses = 920.0,
        monthlyIncome = 0.0
    ),
    CategoryData(
        category = Category(
            id = CategoryId(UUID.randomUUID()),
            name = NotBlankTrimmedString.unsafe("Fun"),
            color = ColorInt(MaterialTheme.colorScheme.tertiary.toArgb()),
            icon = IconAsset.unsafe("game"),
            orderNum = 0.0,
        ),
        monthlyBalance = -750.0,
        monthlyExpenses = 750.0,
        monthlyIncome = 0.0
    ),
    CategoryData(
        category = Category(
            id = CategoryId(UUID.randomUUID()),
            name = NotBlankTrimmedString.unsafe("Salary"),
            color = ColorInt(MaterialTheme.colorScheme.secondary.toArgb()),
            icon = IconAsset.unsafe("work"),
            orderNum = 0.0,
        ),
        monthlyBalance = 5000.0,
        monthlyExpenses = 0.0,
        monthlyIncome = 5000.0
    ),
    CategoryData(
        category = Category(
            id = CategoryId(UUID.randomUUID()),
            name = NotBlankTrimmedString.unsafe("Food"),
            color = ColorInt(MaterialTheme.colorScheme.error.toArgb()),
            icon = IconAsset.unsafe("restaurant"),
            orderNum = 0.0,
        ),
        monthlyBalance = -1350.5,
        monthlyExpenses = 1350.5,
        monthlyIncome = 0.0
    ),
    CategoryData(
        category = Category(
            id = CategoryId(UUID.randomUUID()),
            name = NotBlankTrimmedString.unsafe("Gifts"),
            color = ColorInt(MaterialTheme.colorScheme.inversePrimary.toArgb()),
            icon = IconAsset.unsafe("gift"),
            orderNum = 0.0,
        ),
        monthlyBalance = 0.0,
        monthlyExpenses = 0.0,
        monthlyIncome = 0.0
    ),
    CategoryData(
        category = Category(
            id = CategoryId(UUID.randomUUID()),
            name = NotBlankTrimmedString.unsafe("Friends"),
            color = ColorInt(MaterialTheme.colorScheme.outline.toArgb()),
            icon = IconAsset.unsafe("people"),
            orderNum = 0.0,
        ),
        monthlyBalance = -250.0,
        monthlyExpenses = 400.0,
        monthlyIncome = 150.0
    ),
)

/** For screenshot testing */
@Composable
fun CategoriesScreenUiTest(isDark: Boolean) {
    val theme = when (isDark) {
        true -> Theme.DARK
        false -> Theme.LIGHT
    }
    Preview(theme)
}

/** For screenshot testing */
@Composable
fun CategoriesScreenWithSearchBarUiTest(isDark: Boolean) {
    val theme = when (isDark) {
        true -> Theme.DARK
        false -> Theme.LIGHT
    }
    Preview(theme = theme, displaySearchBarEnabled = true)
}

/** For screenshot testing */
@Composable
fun CategoriesScreenCompactUiTest(isDark: Boolean) {
    val theme = when (isDark) {
        true -> Theme.DARK
        false -> Theme.LIGHT
    }
    Preview(theme, compactModeEnabled = true)
}

/** For screenshot testing */
@Composable
fun CategoriesScreenWithSearchBarCompactUiTest(isDark: Boolean) {
    val theme = when (isDark) {
        true -> Theme.DARK
        false -> Theme.LIGHT
    }
    Preview(theme, compactModeEnabled = true, displaySearchBarEnabled = true)
}
