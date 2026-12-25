package com.ivy.legacy.ui.component.edit

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ivy.data.model.Category
import com.ivy.design.system.active
import com.ivy.design.system.chip
import com.ivy.design.system.exactHeight
import com.ivy.design.system.iconCircle
import com.ivy.design.system.onActive
import com.ivy.design.system.onIconCircle
import com.ivy.design.system.rowDetail
import com.ivy.design.system.rowTitle
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.ui.component.AccountIcon
import com.ivy.ui.R
import com.ivy.wallet.ui.theme.components.ItemIconSDefaultIcon

private const val ItemsThatFit = 5
private val CircleSize = 54.dp
private val CircleIconSize = 25.dp
private val EdgePadding = 12.dp

/** The space of the categories and of the two accounts of a transfer. It only grows with the text. */
@Composable
private fun choiceHeight(): Dp = (58 + 26 * LocalDensity.current.fontScale).dp

/**
 * Every category is one tap away. A long press edits it, a tap on the selected one clears it.
 * The last place adds a category.
 */
@Composable
fun CategoryChoice(
    categories: List<Category>,
    selected: Category?,
    onSelect: (Category?) -> Unit,
    onEdit: (Category) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
    isKnown: Boolean = true,
) {
    val listState = rememberLazyListState()
    ScrollToHidden(listState, categories.indexOfFirst { it.id == selected?.id })
    BoxWithConstraints(
        modifier = modifier
            .padding(top = 12.dp, bottom = 20.dp)
            .fillMaxWidth()
            .height(choiceHeight())
    ) {
        val itemWidth = maxOf(
            (maxWidth - EdgePadding * 2) / ItemsThatFit,
            74.dp * LocalDensity.current.fontScale
        )
        LazyRow(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(horizontal = EdgePadding)
        ) {
            items(categories, key = { it.id.value }) { category ->
                val isSelected = category.id == selected?.id
                ChoiceItem(
                    modifier = Modifier
                        .width(itemWidth)
                        .testTag("choose_category_button"),
                    label = category.name.value,
                    isSelected = isSelected,
                    onClick = { onSelect(category.takeIf { !isSelected }) },
                    onLongClick = { onEdit(category) }
                ) { tint ->
                    ItemIconSDefaultIcon(
                        modifier = Modifier.size(CircleIconSize),
                        iconName = category.icon?.id,
                        defaultIcon = R.drawable.ic_custom_category,
                        tint = tint
                    )
                }
            }
            if (isKnown) {
                item(key = "add") {
                    ChoiceItem(
                        modifier = Modifier
                            .width(itemWidth)
                            .testTag("add_category_button"),
                        label = stringResource(R.string.add),
                        isSelected = false,
                        onClick = onAdd
                    ) { tint -> CircleIcon(R.drawable.ic_add, tint) }
                }
            }
        }
    }
}

@Composable
private fun CircleIcon(@DrawableRes icon: Int, tint: Color) {
    Icon(
        modifier = Modifier.size(CircleIconSize),
        painter = painterResource(icon),
        contentDescription = null,
        tint = tint
    )
}

@Composable
private fun ChoiceItem(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    icon: @Composable (tint: Color) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(20.dp))
            .combinedClickable(
                role = Role.Button,
                onLongClickLabel = stringResource(R.string.edit).takeIf { onLongClick != null },
                onLongClick = onLongClick,
                onClick = onClick
            )
            .semantics { selected = isSelected },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(CircleSize)
                .background(if (isSelected) colors.active else colors.iconCircle, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            icon(if (isSelected) colors.onActive else colors.onIconCircle)
        }
        Text(
            modifier = Modifier.padding(horizontal = 2.dp),
            text = label,
            style = MaterialTheme.typography.rowDetail.copy(
                fontSize = 13.sp,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (isSelected) colors.onSurface else colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Where the money of a transfer comes from and where it goes, in the space of the categories. */
@Composable
fun TransferChoice(
    from: Account?,
    to: Account?,
    onFrom: () -> Unit,
    onTo: () -> Unit,
    modifier: Modifier = Modifier,
    isKnown: Boolean = true,
) {
    Row(
        modifier = modifier
            .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 20.dp)
            .fillMaxWidth()
            .height(choiceHeight()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AccountBox(
            modifier = Modifier
                .weight(1f)
                .testTag("from_account"),
            label = stringResource(R.string.from),
            account = from,
            isKnown = isKnown,
            onClick = onFrom
        )
        AccountBox(
            modifier = Modifier
                .weight(1f)
                .testTag("to_account"),
            label = stringResource(R.string.to),
            account = to,
            isKnown = isKnown,
            onClick = onTo
        )
    }
}

@Composable
private fun AccountBox(
    label: String,
    account: Account?,
    isKnown: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(24.dp))
            .background(colors.chip)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AccountIcon(iconName = account?.icon)
        val labelStyle = MaterialTheme.typography.rowDetail
        val nameStyle = MaterialTheme.typography.rowTitle.copy(fontWeight = FontWeight.SemiBold)
        Column {
            Text(
                modifier = Modifier.exactHeight(labelStyle),
                text = label,
                style = labelStyle,
                color = colors.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                modifier = Modifier.exactHeight(nameStyle),
                text = account?.name ?: if (isKnown) stringResource(R.string.choose) else "",
                style = nameStyle,
                color = if (account != null) colors.onSurface else colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
