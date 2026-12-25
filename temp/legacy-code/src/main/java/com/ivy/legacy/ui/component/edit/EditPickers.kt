package com.ivy.legacy.ui.component.edit

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.data.model.Category
import com.ivy.design.system.active
import com.ivy.design.system.numberLabel
import com.ivy.design.system.onActive
import com.ivy.design.system.rowDetail
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.ui.component.CategoryIcon
import com.ivy.ui.R
import com.ivy.ui.component.ActionChip
import com.ivy.ui.component.IconCircle
import com.ivy.ui.component.OptionChip

private val TileWidth = 80.dp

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
            IconCircle(
                icon = icon,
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
            .width(TileWidth * LocalDensity.current.fontScale.coerceAtLeast(1f))
            .clip(MaterialTheme.shapes.largeIncreased)
            .background(
                if (isSelected) MaterialTheme.colorScheme.active else Color.Transparent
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
            style = MaterialTheme.typography.rowDetail,
            color = if (isSelected) {
                MaterialTheme.colorScheme.onActive
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Every account is one tap away. */
@Composable
fun AccountStrip(
    label: String,
    accounts: List<Account>,
    selected: Account?,
    testTag: String,
    onSelect: (Account) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            modifier = Modifier.padding(horizontal = 20.dp),
            text = label,
            style = MaterialTheme.typography.numberLabel,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        AccountChips(
            accounts = accounts,
            selected = selected,
            testTag = testTag,
            onSelect = onSelect,
            onAdd = onAdd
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
) {
    val listState = rememberLazyListState()
    ScrollToHidden(listState, accounts.indexOfFirst { it.id == selected?.id })

    LazyRow(
        state = listState,
        contentPadding = PaddingValues(horizontal = horizontalPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(accounts, key = { it.id }) { account ->
            OptionChip(
                modifier = Modifier
                    .widthIn(max = 200.dp)
                    .testTag(testTag),
                text = account.name,
                isSelected = account.id == selected?.id,
                onClick = { onSelect(account) }
            )
        }
        item(key = "add") {
            ActionChip(
                text = stringResource(R.string.add_account),
                icon = R.drawable.ic_add,
                onClick = onAdd
            )
        }
    }
}

/** Brings the selected item into view, and leaves the row alone when it already is. */
@Composable
internal fun ScrollToHidden(listState: LazyListState, index: Int) {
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
