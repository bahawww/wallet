package com.ivy.legacy.ui.component.edit

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.data.model.Category
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.ui.component.AccountIcon
import com.ivy.legacy.ui.component.CategoryIcon
import com.ivy.ui.R
import com.ivy.ui.component.IconShapes
import com.ivy.ui.component.ShapedIcon

private const val CategoriesThatFit = 5

/** Every category is one tap away. Long press edits it, a tap on the selected one clears it. */
@Composable
fun CategoryStrip(
    categories: List<Category>,
    selected: Category?,
    onSelect: (Category?) -> Unit,
    onEdit: (Category) -> Unit,
    onAdd: () -> Unit,
    onShowAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val showAll = categories.size > CategoriesThatFit
    val selectedIndex = categories.indexOfFirst { it.id == selected?.id }
    ScrollToHidden(listState, if (selectedIndex != -1 && showAll) selectedIndex + 1 else selectedIndex)

    LazyRow(
        modifier = modifier,
        state = listState,
        contentPadding = PaddingValues(horizontal = 12.dp)
    ) {
        if (showAll) {
            item(key = "all") {
                ActionTile(
                    label = stringResource(R.string.categories),
                    icon = R.drawable.ic_search,
                    onClick = onShowAll
                )
            }
        }
        items(categories, key = { it.id.value }) { category ->
            CategoryTile(
                category = category,
                isSelected = category.id == selected?.id,
                onClick = { onSelect(category.takeIf { it.id != selected?.id }) },
                onLongClick = { onEdit(category) }
            )
        }
        item(key = "add") {
            ActionTile(
                label = stringResource(R.string.add_new),
                icon = R.drawable.ic_plus,
                onClick = onAdd
            )
        }
    }
}

@Composable
internal fun CategoryTile(
    category: Category,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PickerTile(
        modifier = modifier
            .testTag("choose_category_button")
            .semantics { selected = isSelected },
        label = category.name.value,
        isSelected = isSelected,
        onClick = onClick,
        onLongClick = onLongClick,
        icon = {
            CategoryIcon(
                iconName = category.icon?.id,
                color = Color(category.color.value),
                size = 48.dp
            )
        }
    )
}

@Composable
internal fun ActionTile(
    label: String,
    icon: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PickerTile(
        modifier = modifier,
        label = label,
        isSelected = false,
        onClick = onClick,
        icon = {
            ShapedIcon(
                icon = icon,
                shape = IconShapes.category,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurface,
                size = 48.dp
            )
        }
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PickerTile(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .width(80.dp)
            .clip(MaterialTheme.shapes.largeIncreased)
            .background(
                if (isSelected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
            )
            .combinedClickable(
                role = Role.Button,
                onLongClickLabel = stringResource(R.string.edit).takeIf { onLongClick != null },
                onLongClick = onLongClick,
                onClick = onClick
            )
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        icon()
        Text(
            text = label,
            style = if (isSelected) {
                MaterialTheme.typography.labelMediumEmphasized
            } else {
                MaterialTheme.typography.labelMedium
            },
            color = if (isSelected) {
                MaterialTheme.colorScheme.onSecondaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Every account is one tap away. With [onOther] the first choice is someone without an account here. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AccountStrip(
    label: String,
    accounts: List<Account>,
    selected: Account?,
    testTag: String,
    onSelect: (Account) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
    onOther: (() -> Unit)? = null,
) {
    Column(modifier = modifier) {
        val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
        AnimatedContent(
            targetState = label,
            transitionSpec = { fadeIn(effects) togetherWith fadeOut(effects) },
            label = "account label"
        ) { shown ->
            Text(
                modifier = Modifier.padding(horizontal = 24.dp),
                text = shown,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        AccountChips(
            accounts = accounts,
            selected = selected,
            testTag = testTag,
            onSelect = onSelect,
            onAdd = onAdd,
            onOther = onOther
        )
    }
}

@Composable
internal fun AccountChips(
    accounts: List<Account>,
    selected: Account?,
    testTag: String,
    onSelect: (Account) -> Unit,
    onAdd: () -> Unit,
    horizontalPadding: Dp = 16.dp,
    onOther: (() -> Unit)? = null,
) {
    val listState = rememberLazyListState()
    val selectedIndex = accounts.indexOfFirst { it.id == selected?.id }
    ScrollToHidden(
        listState = listState,
        index = if (selectedIndex != -1 && onOther != null) selectedIndex + 1 else selectedIndex
    )

    LazyRow(
        state = listState,
        contentPadding = PaddingValues(horizontal = horizontalPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onOther != null) {
            item(key = "other") {
                ActionChip(
                    modifier = Modifier.testTag("transfer_to_other"),
                    label = stringResource(R.string.someone_else),
                    icon = R.drawable.ic_custom_people_s,
                    onClick = onOther
                )
            }
        }
        items(accounts, key = { it.id }) { account ->
            FilterChip(
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .widthIn(max = 200.dp)
                    .testTag(testTag),
                selected = account.id == selected?.id,
                onClick = { onSelect(account) },
                shape = CircleShape,
                label = {
                    Text(
                        text = account.name,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    AccountIcon(
                        iconName = account.icon,
                        color = Color(account.color),
                        size = 28.dp
                    )
                }
            )
        }
        item(key = "add") {
            ActionChip(
                label = stringResource(R.string.add_account),
                icon = R.drawable.ic_plus,
                onClick = onAdd
            )
        }
    }
}

@Composable
private fun ActionChip(
    label: String,
    @DrawableRes icon: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AssistChip(
        modifier = modifier.heightIn(min = 40.dp),
        onClick = onClick,
        shape = CircleShape,
        label = { Text(text = label) },
        leadingIcon = {
            Icon(
                modifier = Modifier.size(AssistChipDefaults.IconSize),
                painter = painterResource(icon),
                contentDescription = null
            )
        }
    )
}

/** Brings the selected item into view, and leaves the row alone when it already is. */
@Composable
private fun ScrollToHidden(listState: LazyListState, index: Int) {
    LaunchedEffect(listState, index) {
        val info = listState.layoutInfo
        val isVisible = info.visibleItemsInfo.any {
            it.index == index &&
                it.offset >= 0 &&
                it.offset + it.size <= info.viewportEndOffset
        }
        if (index >= 0 && !isVisible) {
            listState.scrollToItem(index)
        }
    }
}
