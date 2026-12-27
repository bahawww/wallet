package com.ivy.categories

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.base.legacy.Theme
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.design.l0_system.toComposeColor
import com.ivy.design.system.income
import com.ivy.design.system.onIconCircle
import com.ivy.design.system.rowAmount
import com.ivy.design.system.rowDetail
import com.ivy.design.system.rowTitle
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
import com.ivy.ui.component.ActionChip
import com.ivy.ui.component.BarIconButton
import com.ivy.ui.component.EmptyState
import com.ivy.ui.component.GroupTitle
import com.ivy.ui.component.GroupedListArrangement
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.component.IconCircleSize
import com.ivy.ui.component.NeutralButton
import com.ivy.ui.component.NumberHeader
import com.ivy.ui.component.PartsStrip
import com.ivy.ui.component.SearchField
import com.ivy.ui.component.StripPart
import com.ivy.ui.component.WalletScaffold
import com.ivy.ui.component.isScrolledPast
import com.ivy.ui.component.visibleShares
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
import kotlinx.collections.immutable.toImmutableList

@Composable
fun BoxWithConstraintsScope.CategoriesScreen(screen: CategoriesScreen) {
    val viewModel: CategoriesViewModel = screenScopedViewModel()
    val state = viewModel.uiState()

    UI(
        state = state,
        onEvent = viewModel::onEvent
    )
}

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
    // The colors are needed only to tell the parts of the strip apart
    val shares = remember(groups.expenses) {
        if (groups.expenses.size > 1) spendingShares(groups.expenses, MaxShares) else emptyList()
    }
    val tinted = remember(shares) { shares.mapNotNull { it.category?.category?.id }.toSet() }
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
        isScrolled = listState.isScrolledPast(),
        actions = {
            BarIconButton(
                icon = R.drawable.ic_sort_by_alpha_24,
                contentDescription = stringResource(R.string.sort_by),
                onClick = {
                    onEvent(CategoriesScreenEvent.OnSortOrderModalVisible(visible = true))
                }
            )
            ActionChip(
                text = stringResource(R.string.add),
                icon = R.drawable.ic_add,
                onClick = {
                    onEvent(
                        CategoriesScreenEvent.OnCategoryModalVisible(
                            CategoryModalData(category = null)
                        )
                    )
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = innerPadding + PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = GroupedListArrangement
        ) {
            if (query.isBlank() && groups.expenses.isNotEmpty()) {
                item(key = "spent") {
                    SpentThisMonth(
                        modifier = Modifier.padding(bottom = if (state.showCategorySearchBar) 20.dp else 0.dp),
                        expenses = groups.expenses,
                        shares = shares,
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
                tinted = tinted,
                onClick = openCategory
            )
            categoryGroup(
                titleKey = "title_income",
                title = R.string.income,
                categories = groups.income,
                currency = state.baseCurrency,
                compact = state.compactCategoriesModeEnabled,
                tinted = tinted,
                onClick = openCategory
            )
            categoryGroup(
                titleKey = "title_unused",
                // Alone, the unused categories are simply the categories
                title = R.string.categories_without_transactions.takeIf { titled },
                categories = groups.unused,
                currency = state.baseCurrency,
                compact = state.compactCategoriesModeEnabled,
                tinted = tinted,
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
        CategoryIcon(iconName = item.category.icon?.id)
        Text(
            modifier = Modifier.padding(start = 14.dp),
            text = item.category.name.value,
            style = MaterialTheme.typography.rowTitle,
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
        },
        onReorder = {
            onEvent(CategoriesScreenEvent.OnReorderModalVisible(true))
        }
    )
}

private fun LazyListScope.categoryGroup(
    titleKey: String,
    @StringRes title: Int?,
    categories: ImmutableList<CategoryData>,
    currency: String,
    compact: Boolean,
    tinted: Set<CategoryId>,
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
        key = { _, it -> it.category.id.value },
        contentType = { _, _ -> "category" }
    ) { index, categoryData ->
        CategoryRow(
            modifier = Modifier
                .animateItem(),
            index = index,
            count = categories.size,
            categoryData = categoryData,
            currency = currency,
            compact = compact,
            tinted = categoryData.category.id in tinted,
            onClick = { onClick(categoryData) }
        )
    }
}

/** What the categories cost this month, split by the colors of their icons. */
@Composable
private fun SpentThisMonth(
    expenses: ImmutableList<CategoryData>,
    shares: List<SpendingShare>,
    currency: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.padding(top = 8.dp)) {
        NumberHeader(
            label = stringResource(R.string.spent_in_categories),
            number = expenses.sumOf { it.monthlyExpenses }.format(currency)
        )
        if (shares.isNotEmpty()) {
            val others = MaterialTheme.colorScheme.outlineVariant
            val widths = visibleShares(shares.map { it.amount })
            PartsStrip(
                modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 12.dp),
                parts = shares.mapIndexed { index, share ->
                    StripPart(
                        key = share.category?.category?.id?.value?.toString().orEmpty(),
                        share = widths[index],
                        color = share.category
                            ?.let { userColor(it.category.color.value.toComposeColor()) }
                            ?: others
                    )
                }.toImmutableList()
            )
        }
    }
}

@Composable
private fun CategoryRow(
    index: Int,
    count: Int,
    categoryData: CategoryData,
    currency: String,
    compact: Boolean,
    tinted: Boolean,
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
            amountText = categoryData.monthlyExpenses.format(currency)
            amountColor = MaterialTheme.colorScheme.onSurface
        }

        earned -> {
            amountText = "+${categoryData.monthlyIncome.format(currency)}"
            amountColor = MaterialTheme.colorScheme.income
        }

        else -> {
            amountText = 0.0.format(currency)
            amountColor = MaterialTheme.colorScheme.onSurfaceVariant
        }
    }
    val showIncome = !compact && spent && earned
    val longAmount = amountText.length * LocalDensity.current.fontScale > MaxTrailingChars
    val amount: @Composable () -> Unit = {
        MonthAmount(text = amountText, color = amountColor)
    }
    val income: @Composable () -> Unit = {
        if (showIncome) {
            AlsoIncome(income = categoryData.monthlyIncome, currency = currency)
        }
    }

    GroupedListItem(
        modifier = modifier,
        index = index,
        count = count,
        onClick = onClick,
        leading = {
            CategoryIcon(
                iconName = category.icon?.id,
                size = if (compact) 40.dp else IconCircleSize,
                tint = if (tinted) {
                    userColor(category.color.value.toComposeColor())
                } else {
                    MaterialTheme.colorScheme.onIconCircle
                }
            )
        },
        supporting = if (longAmount) {
            {
                Column {
                    amount()
                    income()
                }
            }
        } else {
            null
        },
        trailing = if (longAmount) {
            null
        } else {
            {
                Column(horizontalAlignment = Alignment.End) {
                    amount()
                    income()
                }
            }
        }
    ) {
        Text(
            text = category.name.value,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** A longer amount goes below the name, or it leaves no space for the name. */
private const val MaxTrailingChars = 16

@Composable
private fun MonthAmount(text: String, color: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.rowAmount.tabularNumbers(),
        color = color,
        maxLines = 1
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
        text = "+$amount",
        style = MaterialTheme.typography.rowDetail.tabularNumbers(),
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
    onReorder: () -> Unit,
) {
    IvyModal(
        visible = visible,
        dismiss = dismiss,
        PrimaryAction = {
            NeutralButton(
                modifier = Modifier.testTag("reorder_button"),
                text = stringResource(R.string.reorder),
                icon = R.drawable.ic_reorder,
                onClick = {
                    dismiss()
                    onReorder()
                }
            )
        }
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
        onSheet = true,
        onClick = onClick,
        trailing = if (selected) {
            {
                Icon(
                    painter = painterResource(R.drawable.ic_done),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        } else {
            null
        }
    ) {
        Text(
            text = stringResource(
                when (sortOrder) {
                    SortOrder.DEFAULT, SortOrder.FREQUENT -> R.string.custom_order
                    SortOrder.BALANCE_AMOUNT -> R.string.balance_screen_title
                    SortOrder.EXPENSES -> R.string.expenses
                    SortOrder.ALPHABETICAL -> R.string.alphabetical
                }
            )
        )
    }
}

private const val MaxShares = 8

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
            baseCurrency = "IDR",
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
            baseCurrency = "IDR",
            compactCategoriesModeEnabled = compactModeEnabled,
            showCategorySearchBar = displaySearchBarEnabled,
            categories = previewCategories(),
        )
        UI(state = state)
    }
}

private fun previewCategory(
    name: String,
    icon: String,
    color: Long,
    expenses: Double,
    income: Double = 0.0,
) = CategoryData(
    category = Category(
        id = CategoryId(UUID.nameUUIDFromBytes(name.toByteArray())),
        name = NotBlankTrimmedString.unsafe(name),
        color = ColorInt(color.toInt()),
        icon = IconAsset.unsafe(icon),
        orderNum = 0.0,
    ),
    monthlyBalance = income - expenses,
    monthlyExpenses = expenses,
    monthlyIncome = income
)

private fun previewCategories(): ImmutableList<CategoryData> = persistentListOf(
    previewCategory("Makan", "restaurant", 0xFFD65F27, expenses = 1_280_000.0),
    previewCategory("Belanja", "groceries", 0xFF14935F, expenses = 945_000.0),
    previewCategory("Tagihan", "bills", 0xFF7048D8, expenses = 850_000.0),
    previewCategory("Transport", "transport", 0xFF2F6BE0, expenses = 612_000.0, income = 50_000.0),
    previewCategory("Gaji", "work", 0xFF2F8F4E, expenses = 0.0, income = 10_000_000.0),
    previewCategory("Hadiah untuk keluarga besar", "gift", 0xFFD43D7C, expenses = 0.0),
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

/** For screenshot testing */
@Composable
fun CategoriesScreenEmptyUiTest(isDark: Boolean) {
    IvyWalletPreview(if (isDark) Theme.DARK else Theme.LIGHT) {
        UI(
            state = CategoriesScreenState(
                baseCurrency = "IDR",
                compactCategoriesModeEnabled = false,
                showCategorySearchBar = false,
                categories = persistentListOf(),
            )
        )
    }
}
