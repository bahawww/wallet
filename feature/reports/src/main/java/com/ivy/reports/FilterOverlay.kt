package com.ivy.reports

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ivy.data.model.Category
import com.ivy.data.model.Tag
import com.ivy.data.model.TagId
import com.ivy.design.l0_system.toComposeColor
import com.ivy.design.system.FitAmountText
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.ivyWalletCtx
import com.ivy.legacy.ui.component.AccountIcon
import com.ivy.legacy.ui.component.CategoryIcon
import com.ivy.legacy.ui.component.tags.ShowTagModal
import com.ivy.legacy.utils.capitalizeLocal
import com.ivy.ui.R
import com.ivy.ui.component.GroupTitle
import com.ivy.ui.component.GroupedListArrangement
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.component.WalletScaffold
import com.ivy.wallet.ui.theme.modal.AddKeywordModal
import com.ivy.wallet.ui.theme.modal.AddModalBackHandling
import com.ivy.wallet.ui.theme.modal.ChoosePeriodModal
import com.ivy.wallet.ui.theme.modal.ChoosePeriodModalData
import com.ivy.wallet.ui.theme.modal.edit.AmountModal
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import java.util.UUID

private enum class FilterModal {
    MIN_AMOUNT, MAX_AMOUNT, INCLUDE_KEYWORD, EXCLUDE_KEYWORD, INCLUDE_TAGS, EXCLUDE_TAGS
}

/**
 * Edits a draft of the report filter. Nothing changes in the report until "Apply". The draft of a
 * new report starts with everything selected, so only the wanted limits have to be set.
 */
@Composable
fun BoxWithConstraintsScope.FilterOverlay(
    visible: Boolean,

    baseCurrency: String,
    accounts: List<Account>,
    categories: List<Category>,
    allTags: ImmutableList<Tag>,

    filter: ReportFilter?,
    onClose: () -> Unit,
    onSetFilter: (ReportFilter?) -> Unit,
    onTagSearch: (String) -> Unit
) {
    val selectedPeriod = ivyWalletCtx().selectedPeriod
    var edited by remember(filter, visible) { mutableStateOf<ReportFilter?>(null) }
    val initial = remember(filter, visible, baseCurrency, accounts, categories) {
        filter ?: ReportFilter.everything(baseCurrency, selectedPeriod, accounts, categories)
    }
    val draft = edited ?: initial
    val edit = { newDraft: ReportFilter -> edited = newDraft }

    var periodModal by remember { mutableStateOf<ChoosePeriodModalData?>(null) }
    var modal by remember { mutableStateOf<FilterModal?>(null) }

    AnimatedVisibility(
        modifier = Modifier.fillMaxSize(),
        visible = visible,
        enter = slideInVertically { it / 4 } + fadeIn(),
        exit = slideOutVertically { it / 4 } + fadeOut()
    ) {
        val modalId = remember { UUID.randomUUID() }
        AddModalBackHandling(modalId = modalId, visible = visible, action = onClose)

        WalletScaffold(
            title = stringResource(R.string.filter),
            onBack = onClose,
            bottomBar = {
                FilterActions(
                    canApply = draft.withOrderedAmounts().validate(),
                    onClear = {
                        onSetFilter(null)
                        onClose()
                    },
                    onApply = {
                        onSetFilter(draft.withOrderedAmounts())
                        onClose()
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp)
            ) {
                PeriodFilter(draft) { periodModal = ChoosePeriodModalData(period = draft.period ?: selectedPeriod) }
                TypeFilter(draft, edit)
                AccountsFilter(accounts, draft, edit)
                CategoriesFilter(categories, draft, edit)
                AmountFilter(draft, edit, onShowModal = { modal = it })
                KeywordsFilter(draft, edit, onShowModal = { modal = it })
                TagsFilter(draft, onShowModal = { modal = it })
            }
        }
    }

    ChoosePeriodModal(
        modal = periodModal,
        dismiss = { periodModal = null },
        updateSharedPeriod = false
    ) {
        edit(draft.copy(period = it))
    }

    FilterAmountModal(
        visible = modal == FilterModal.MIN_AMOUNT,
        amount = draft.minAmount,
        currency = baseCurrency,
        dismiss = { modal = null }
    ) { edit(draft.copy(minAmount = it)) }

    FilterAmountModal(
        visible = modal == FilterModal.MAX_AMOUNT,
        amount = draft.maxAmount,
        currency = baseCurrency,
        dismiss = { modal = null }
    ) { edit(draft.copy(maxAmount = it)) }

    AddKeywordModal(
        keyword = "",
        visible = modal == FilterModal.INCLUDE_KEYWORD,
        dismiss = { modal = null }
    ) { edit(draft.copy(includeKeywords = (draft.includeKeywords + it).distinct())) }

    AddKeywordModal(
        keyword = "",
        visible = modal == FilterModal.EXCLUDE_KEYWORD,
        dismiss = { modal = null }
    ) { edit(draft.copy(excludeKeywords = (draft.excludeKeywords + it).distinct())) }

    val dismissTags = {
        modal = null
        // The search must not limit the tags that the next picker shows
        onTagSearch("")
    }
    FilterTagModal(
        visible = modal == FilterModal.INCLUDE_TAGS,
        allTags = allTags,
        selected = draft.includedTags,
        dismiss = dismissTags,
        onTagSearch = onTagSearch
    ) { edit(draft.copy(includedTags = it)) }

    FilterTagModal(
        visible = modal == FilterModal.EXCLUDE_TAGS,
        allTags = allTags,
        selected = draft.excludedTags,
        dismiss = dismissTags,
        onTagSearch = onTagSearch
    ) { edit(draft.copy(excludedTags = it)) }
}

/** "From 100 to 50" means the same amounts as "from 50 to 100". */
private fun ReportFilter.withOrderedAmounts(): ReportFilter =
    if (minAmount != null && maxAmount != null && minAmount > maxAmount) {
        copy(minAmount = maxAmount, maxAmount = minAmount)
    } else {
        this
    }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FilterActions(
    canApply: Boolean,
    onClear: () -> Unit,
    onApply: () -> Unit
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 56.dp),
                onClick = onClear,
                shapes = ButtonDefaults.shapes()
            ) {
                Text(stringResource(R.string.clean_filter))
            }
            Button(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 56.dp),
                onClick = onApply,
                enabled = canApply,
                shapes = ButtonDefaults.shapes()
            ) {
                Text(stringResource(R.string.apply_filter))
            }
        }
    }
}

@Composable
private fun PeriodFilter(draft: ReportFilter, onClick: () -> Unit) {
    GroupTitle(stringResource(R.string.time_period))
    GroupedListItem(
        index = 0,
        count = 1,
        onClick = onClick,
        leading = {
            Icon(
                painter = painterResource(R.drawable.ic_calendar),
                contentDescription = null
            )
        }
    ) {
        Text(
            draft.period?.let { periodText(it) }?.capitalizeLocal()
                ?: stringResource(R.string.select_time_range)
        )
    }
}

@Composable
private fun TypeFilter(draft: ReportFilter, onEdit: (ReportFilter) -> Unit) {
    GroupTitle(
        text = stringResource(R.string.by_type),
        color = titleColor(isMissing = draft.trnTypes.isEmpty())
    )
    Chips {
        TypeLabels.forEach { (type, label) ->
            val selected = type in draft.trnTypes
            FilterChip(
                selected = selected,
                onClick = {
                    onEdit(
                        draft.copy(
                            trnTypes = if (selected) draft.trnTypes - type else draft.trnTypes + type
                        )
                    )
                },
                label = { Text(stringResource(label)) }
            )
        }
    }
}

@Composable
private fun AccountsFilter(
    accounts: List<Account>,
    draft: ReportFilter,
    onEdit: (ReportFilter) -> Unit
) {
    val selectedIds = draft.accounts.map { it.id }.toSet()
    ListTitle(
        text = stringResource(R.string.accounts_number, selectedIds.size),
        isMissing = selectedIds.isEmpty(),
        allSelected = accounts.all { it.id in selectedIds },
        onSelectAll = { onEdit(draft.copy(accounts = accounts)) },
        onClearAll = { onEdit(draft.copy(accounts = emptyList())) }
    )
    Chips {
        accounts.forEach { account ->
            val selected = account.id in selectedIds
            FilterChip(
                selected = selected,
                onClick = {
                    val ids = if (selected) selectedIds - account.id else selectedIds + account.id
                    onEdit(draft.copy(accounts = accounts.filter { it.id in ids }))
                },
                label = { ChipText(account.name) },
                leadingIcon = {
                    AccountIcon(
                        iconName = account.icon,
                        color = account.color.toComposeColor(),
                        size = 24.dp
                    )
                }
            )
        }
    }
}

@Composable
private fun CategoriesFilter(
    categories: List<Category>,
    draft: ReportFilter,
    onEdit: (ReportFilter) -> Unit
) {
    val selectedIds = draft.categories.map { it.id }.toSet()
    ListTitle(
        text = stringResource(R.string.categories_number, selectedIds.size),
        isMissing = selectedIds.isEmpty(),
        allSelected = categories.all { it.id in selectedIds },
        onSelectAll = { onEdit(draft.copy(categories = categories)) },
        onClearAll = { onEdit(draft.copy(categories = emptyList())) }
    )
    Chips {
        categories.forEach { category ->
            val selected = category.id in selectedIds
            FilterChip(
                selected = selected,
                onClick = {
                    val ids = if (selected) selectedIds - category.id else selectedIds + category.id
                    onEdit(draft.copy(categories = categories.filter { it.id in ids }))
                },
                label = { ChipText(category.name.value) },
                leadingIcon = {
                    CategoryIcon(
                        iconName = category.icon?.id,
                        color = category.color.value.toComposeColor(),
                        size = 24.dp
                    )
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ListTitle(
    text: String,
    isMissing: Boolean,
    allSelected: Boolean,
    onSelectAll: () -> Unit,
    onClearAll: () -> Unit
) {
    Row(verticalAlignment = Alignment.Bottom) {
        GroupTitle(
            modifier = Modifier.weight(1f),
            text = text,
            color = titleColor(isMissing)
        )
        TextButton(
            onClick = if (allSelected) onClearAll else onSelectAll,
            shapes = ButtonDefaults.shapes()
        ) {
            Text(stringResource(if (allSelected) R.string.clear_all else R.string.select_all))
        }
    }
}

/** A part of the filter with nothing selected would match nothing, so "Apply" is off. */
@Composable
private fun titleColor(isMissing: Boolean) =
    if (isMissing) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary

@Composable
private fun AmountFilter(
    draft: ReportFilter,
    onEdit: (ReportFilter) -> Unit,
    onShowModal: (FilterModal) -> Unit
) {
    GroupTitle(stringResource(R.string.amount_optional))
    Column(verticalArrangement = GroupedListArrangement) {
        AmountRow(
            index = 0,
            label = stringResource(R.string.from),
            amount = draft.minAmount,
            currency = draft.currency,
            onClick = { onShowModal(FilterModal.MIN_AMOUNT) },
            onClear = { onEdit(draft.copy(minAmount = null)) }
        )
        AmountRow(
            index = 1,
            label = stringResource(R.string.to),
            amount = draft.maxAmount,
            currency = draft.currency,
            onClick = { onShowModal(FilterModal.MAX_AMOUNT) },
            onClear = { onEdit(draft.copy(maxAmount = null)) }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AmountRow(
    index: Int,
    label: String,
    amount: Double?,
    currency: String,
    onClick: () -> Unit,
    onClear: () -> Unit
) {
    GroupedListItem(
        index = index,
        count = 2,
        onClick = onClick,
        supporting = amount?.let {
            {
                FitAmountText(
                    text = amountText(it, currency),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        },
        trailing = {
            if (amount == null) {
                Icon(imageVector = Icons.Rounded.Add, contentDescription = null)
            } else {
                IconButton(onClick = onClear, shapes = IconButtonDefaults.shapes()) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.remove)
                    )
                }
            }
        }
    ) {
        Text(label)
    }
}

@Composable
private fun KeywordsFilter(
    draft: ReportFilter,
    onEdit: (ReportFilter) -> Unit,
    onShowModal: (FilterModal) -> Unit
) {
    GroupTitle(stringResource(R.string.keywords_optional))
    Keywords(
        title = stringResource(R.string.includes),
        keywords = draft.includeKeywords,
        onAdd = { onShowModal(FilterModal.INCLUDE_KEYWORD) },
        onRemove = { onEdit(draft.copy(includeKeywords = draft.includeKeywords - it)) }
    )
    Spacer(Modifier.height(8.dp))
    Keywords(
        title = stringResource(R.string.excludes),
        keywords = draft.excludeKeywords,
        onAdd = { onShowModal(FilterModal.EXCLUDE_KEYWORD) },
        onRemove = { onEdit(draft.copy(excludeKeywords = draft.excludeKeywords - it)) }
    )
}

@Composable
private fun Keywords(
    title: String,
    keywords: List<String>,
    onAdd: () -> Unit,
    onRemove: (String) -> Unit
) {
    Text(
        modifier = Modifier.padding(start = 16.dp),
        text = title,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Chips {
        keywords.forEach { keyword ->
            InputChip(
                selected = true,
                onClick = { onRemove(keyword) },
                label = { ChipText(keyword) },
                trailingIcon = {
                    Icon(
                        modifier = Modifier.size(InputChipDefaults.IconSize),
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.remove)
                    )
                }
            )
        }
        AssistChip(
            onClick = onAdd,
            label = { Text(stringResource(R.string.add_keyword)) },
            leadingIcon = {
                Icon(
                    modifier = Modifier.size(18.dp),
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null
                )
            }
        )
    }
}

@Composable
private fun TagsFilter(draft: ReportFilter, onShowModal: (FilterModal) -> Unit) {
    GroupTitle(stringResource(R.string.tags_optional))
    Column(verticalArrangement = GroupedListArrangement) {
        TagsRow(
            index = 0,
            label = stringResource(R.string.includes),
            count = draft.includedTags.size
        ) { onShowModal(FilterModal.INCLUDE_TAGS) }
        TagsRow(
            index = 1,
            label = stringResource(R.string.excludes),
            count = draft.excludedTags.size
        ) { onShowModal(FilterModal.EXCLUDE_TAGS) }
    }
}

@Composable
private fun TagsRow(index: Int, label: String, count: Int, onClick: () -> Unit) {
    GroupedListItem(
        index = index,
        count = 2,
        onClick = onClick,
        trailing = {
            if (count == 0) {
                Icon(imageVector = Icons.Rounded.Add, contentDescription = null)
            } else {
                Text(
                    text = pluralStringResource(R.plurals.tags_count, count, count),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    ) {
        Text(label)
    }
}

@Composable
private fun Chips(content: @Composable () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

@Composable
private fun ChipText(text: String) {
    Text(
        modifier = Modifier.widthIn(max = 220.dp),
        text = text,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun BoxWithConstraintsScope.FilterAmountModal(
    visible: Boolean,
    amount: Double?,
    currency: String,
    dismiss: () -> Unit,
    onChange: (Double?) -> Unit
) {
    AmountModal(
        id = remember(visible, amount) { UUID.randomUUID() },
        visible = visible,
        currency = currency,
        initialAmount = amount,
        dismiss = dismiss
    ) { onChange(it.takeIf { amount -> amount > 0 }) }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BoxWithConstraintsScope.FilterTagModal(
    visible: Boolean,
    allTags: ImmutableList<Tag>,
    selected: List<TagId>,
    dismiss: () -> Unit,
    onTagSearch: (String) -> Unit,
    onChange: (List<TagId>) -> Unit
) {
    ShowTagModal(
        visible = visible,
        selectOnlyMode = true,
        onDismiss = dismiss,
        allTagList = allTags,
        selectedTagList = remember(selected) { selected.toImmutableList() },
        onTagAdd = {},
        onTagEdit = { _, _ -> },
        onTagDelete = {},
        onTagSelected = { onChange(selected + it.id) },
        onTagDeSelected = { onChange(selected - it.id) },
        onTagSearch = onTagSearch
    )
}
