package com.ivy.reports

import androidx.annotation.StringRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ivy.base.model.TransactionType
import com.ivy.data.model.TagId
import com.ivy.design.system.action
import com.ivy.design.system.growsLess
import com.ivy.design.system.numberLabel
import com.ivy.design.system.onActive
import com.ivy.legacy.ui.component.tags.ShowTagModal
import com.ivy.ui.R
import com.ivy.ui.component.OptionChip
import com.ivy.ui.component.PrimaryButton
import com.ivy.ui.component.QuickChip
import com.ivy.wallet.ui.theme.modal.AddKeywordModal
import com.ivy.wallet.ui.theme.modal.IvyModal
import com.ivy.wallet.ui.theme.modal.edit.AmountModal
import java.util.UUID
import kotlinx.collections.immutable.toImmutableList

/** What needs a sheet of its own to be filled in. */
private enum class FilterInput(@param:StringRes val label: Int, val takesMany: Boolean) {
    MinAmount(R.string.filter_min_amount, takesMany = false),
    MaxAmount(R.string.filter_max_amount, takesMany = false),
    Keyword(R.string.keyword, takesMany = true),
    ExcludedKeyword(R.string.filter_exclude_keyword, takesMany = true),
    Tag(R.string.tags, takesMany = true),
    ExcludedTag(R.string.filter_exclude_tag, takesMany = true),
}

private val TypeOrder = listOf(
    TransactionType.EXPENSE,
    TransactionType.INCOME,
    TransactionType.TRANSFER
)

/** Edits a draft of the filter. The button counts what it lets through, and applies it. */
@Composable
internal fun BoxWithConstraintsScope.FilterSheet(
    state: ReportScreenState,
    onEvent: (ReportScreenEvent) -> Unit
) {
    val draft = state.draft ?: return
    var input by remember { mutableStateOf<FilterInput?>(null) }

    IvyModal(
        visible = state.filterSheetVisible,
        dismiss = { onEvent(ReportScreenEvent.OnFilterSheetVisible(false)) },
        scrollState = null,
        PrimaryAction = {
            ShowMatches(matches = state.matches) { onEvent(ReportScreenEvent.OnApplyDraft) }
        }
    ) {
        FilterForm(state = state, draft = draft, onEvent = onEvent) { input = it }
    }

    FilterInputs(state = state, draft = draft, input = input, onEvent = onEvent) { input = null }
}

@Composable
internal fun ShowMatches(matches: Int, onClick: () -> Unit) {
    PrimaryButton(
        modifier = Modifier.fillMaxWidth(),
        text = if (matches > 0) {
            stringResource(
                R.string.filter_show,
                pluralStringResource(R.plurals.transactions_count, matches, matches)
            )
        } else {
            stringResource(R.string.no_matches)
        },
        enabled = matches > 0,
        onClick = onClick
    )
}

/** For screenshots, which cannot show the window of a sheet. */
@Composable
internal fun ColumnScope.FilterForm(
    state: ReportScreenState,
    draft: ReportFilter,
    onEvent: (ReportScreenEvent) -> Unit
) = FilterForm(state, draft, onEvent) {}

@Composable
private fun ColumnScope.FilterForm(
    state: ReportScreenState,
    draft: ReportFilter,
    onEvent: (ReportScreenEvent) -> Unit,
    onInput: (FilterInput) -> Unit
) {
    val onDraft = { changed: ReportFilter -> onEvent(ReportScreenEvent.OnDraft(changed)) }
    FilterTitle(onClear = { onDraft(draft.withoutParts()) })
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f, fill = false)
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, top = 12.dp, end = 20.dp)
    ) {
        val chosen = draft.parts()
        val option = @Composable { part: FilterPart ->
            FilterOption(
                part = part,
                isSelected = part in chosen,
                state = state,
                onClick = { onDraft(draft.toggled(part)) }
            )
        }
        ChipGroup(stringResource(R.string.filter_type)) {
            TypeOrder.forEach { option(FilterPart.OfType(it)) }
        }
        ChipGroup(stringResource(R.string.categories)) {
            state.categories.forEach { option(FilterPart.InCategory(it)) }
        }
        ChipGroup(stringResource(R.string.accounts)) {
            state.accounts.forEach { option(FilterPart.InAccount(it)) }
        }
        ChipGroup(stringResource(R.string.more)) {
            FilterInput.entries.forEach { input ->
                val filled = chosen.filter { it.input() == input }
                filled.forEach { option(it) }
                val isOffered = input.takesMany || filled.isEmpty()
                if (isOffered && (!input.isTag() || state.tags.isNotEmpty())) {
                    InputChip(input) { onInput(input) }
                }
            }
            if (draft.hasTransfers()) option(FilterPart.CountedTransfers)
        }
    }
}

@Composable
private fun FilterTitle(onClear: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
            text = stringResource(R.string.filter),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold).growsLess()
        )
        TextButton(
            contentPadding = PaddingValues(horizontal = 12.dp),
            onClick = onClear
        ) {
            Text(text = stringResource(R.string.clear_all), style = MaterialTheme.typography.action)
        }
    }
}

@Composable
private fun ChipGroup(title: String, chips: @Composable () -> Unit) {
    Column(modifier = Modifier.padding(bottom = 18.dp)) {
        Text(
            modifier = Modifier
                .padding(bottom = 8.dp)
                .semantics { heading() },
            text = title,
            style = MaterialTheme.typography.numberLabel.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        // The chips have an invisible edge for the fingers above and below
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) { chips() }
    }
}

@Composable
private fun FilterOption(
    part: FilterPart,
    isSelected: Boolean,
    state: ReportScreenState,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    OptionChip(
        text = part.text(state.baseCurrency, state.tags),
        isSelected = isSelected,
        onClick = onClick,
        icon = part.icon(tint = if (isSelected) colors.onActive else colors.onSurfaceVariant)
    )
}

@Composable
private fun InputChip(input: FilterInput, onClick: () -> Unit) {
    QuickChip(
        text = stringResource(input.label),
        onClick = onClick,
        icon = {
            Icon(
                modifier = Modifier.size(18.dp),
                painter = painterResource(R.drawable.ic_add),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    )
}

private fun FilterInput.isTag() = this == FilterInput.Tag || this == FilterInput.ExcludedTag

private fun FilterPart.input(): FilterInput? = when (this) {
    is FilterPart.MinAmount -> FilterInput.MinAmount
    is FilterPart.MaxAmount -> FilterInput.MaxAmount
    is FilterPart.Keyword -> if (excluded) FilterInput.ExcludedKeyword else FilterInput.Keyword
    is FilterPart.Tagged -> if (excluded) FilterInput.ExcludedTag else FilterInput.Tag
    else -> null
}

/** The sheets above the filter. */
@Composable
private fun BoxWithConstraintsScope.FilterInputs(
    state: ReportScreenState,
    draft: ReportFilter,
    input: FilterInput?,
    onEvent: (ReportScreenEvent) -> Unit,
    dismiss: () -> Unit
) {
    val onDraft = { changed: ReportFilter -> onEvent(ReportScreenEvent.OnDraft(changed)) }

    FilterAmountModal(
        visible = input == FilterInput.MinAmount,
        currency = state.baseCurrency,
        dismiss = dismiss
    ) { onDraft(draft.copy(minAmount = it)) }

    FilterAmountModal(
        visible = input == FilterInput.MaxAmount,
        currency = state.baseCurrency,
        dismiss = dismiss
    ) { onDraft(draft.copy(maxAmount = it)) }

    AddKeywordModal(
        keyword = "",
        visible = input == FilterInput.Keyword,
        dismiss = dismiss
    ) { onDraft(draft.copy(includeKeywords = (draft.includeKeywords + it).distinct())) }

    AddKeywordModal(
        keyword = "",
        visible = input == FilterInput.ExcludedKeyword,
        dismiss = dismiss
    ) { onDraft(draft.copy(excludeKeywords = (draft.excludeKeywords + it).distinct())) }

    FilterTagModal(
        visible = input == FilterInput.Tag,
        state = state,
        selected = draft.includedTags,
        dismiss = dismiss,
        onEvent = onEvent
    ) { onDraft(draft.toggled(FilterPart.Tagged(it, excluded = false))) }

    FilterTagModal(
        visible = input == FilterInput.ExcludedTag,
        state = state,
        selected = draft.excludedTags,
        dismiss = dismiss,
        onEvent = onEvent
    ) { onDraft(draft.toggled(FilterPart.Tagged(it, excluded = true))) }
}

@Composable
private fun BoxWithConstraintsScope.FilterAmountModal(
    visible: Boolean,
    currency: String,
    dismiss: () -> Unit,
    onChange: (Double?) -> Unit
) {
    AmountModal(
        id = remember(visible) { UUID.randomUUID() },
        visible = visible,
        currency = currency,
        initialAmount = null,
        dismiss = dismiss
    ) { onChange(it.takeIf { amount -> amount > 0 }) }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BoxWithConstraintsScope.FilterTagModal(
    visible: Boolean,
    state: ReportScreenState,
    selected: List<TagId>,
    dismiss: () -> Unit,
    onEvent: (ReportScreenEvent) -> Unit,
    onToggle: (TagId) -> Unit
) {
    ShowTagModal(
        visible = visible,
        selectOnlyMode = true,
        onDismiss = dismiss,
        allTagList = state.foundTags,
        selectedTagList = remember(selected) { selected.toImmutableList() },
        onTagAdd = {},
        onTagEdit = { _, _ -> },
        onTagDelete = {},
        onTagSelected = { onToggle(it.id) },
        onTagDeSelected = { onToggle(it.id) },
        onTagSearch = { onEvent(ReportScreenEvent.OnTagSearch(it)) }
    )
}
