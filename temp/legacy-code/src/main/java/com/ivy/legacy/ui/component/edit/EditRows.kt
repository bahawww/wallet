package com.ivy.legacy.ui.component.edit

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.design.api.LocalTimeConverter
import com.ivy.design.api.LocalTimeFormatter
import com.ivy.design.api.LocalTimeProvider
import com.ivy.design.system.tabularNumbers
import com.ivy.legacy.ui.component.CategoryIcon
import com.ivy.legacy.utils.format
import com.ivy.legacy.utils.formatRate
import com.ivy.legacy.utils.selectEndTextFieldValue
import com.ivy.ui.R
import com.ivy.ui.component.GroupedListArrangement
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.time.TimeFormatter
import kotlinx.coroutines.flow.collectLatest
import java.time.Instant

private const val SuggestionsLimit = 10

/** A row that gets its place in the group. */
typealias EditRow = @Composable (index: Int, count: Int) -> Unit

/** The optional details of an entry as one connected group. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EditRows(
    rows: List<EditRow>,
    modifier: Modifier = Modifier,
    /** Less than all while the rows come in one by one */
    shownRows: () -> Int = { rows.size },
) {
    val shown = shownRows().coerceIn(0, rows.size)
    val sizeSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntSize>()
    Column(
        modifier = modifier
            .padding(horizontal = 16.dp)
            // Rows that come in one by one while the screen opens do not wait for the size
            .then(if (shown == rows.size) Modifier.animateContentSize(sizeSpec) else Modifier),
        verticalArrangement = GroupedListArrangement
    ) {
        for (index in 0 until shown) rows[index](index, rows.size)
    }
}

/** @param trailing a small action at the end of the field, at most as high as the field. */
@Suppress("LongParameterList")
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TitleRow(
    index: Int,
    count: Int,
    type: TransactionType,
    title: TextFieldValue,
    suggestions: Set<String>,
    onTitleChange: (TextFieldValue) -> Unit,
    onFocus: () -> Unit,
    onDone: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    var isFocused by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .staysAboveKeyboard(active = isFocused),
        shape = ListItemDefaults.segmentedShapes(index = index, count = count).shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column {
            TextField(
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged {
                        isFocused = it.isFocused
                        if (it.isFocused) onFocus()
                    }
                    .testTag("input_field"),
                value = title,
                onValueChange = onTitleChange,
                placeholder = {
                    Text(
                        text = stringResource(
                            when (type) {
                                TransactionType.INCOME -> R.string.income_title
                                TransactionType.EXPENSE -> R.string.expense_title
                                TransactionType.TRANSFER -> R.string.transfer_title
                            }
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    // Lines the icon up with those of the other rows
                    RowIcon(R.drawable.ic_edit, Modifier.padding(start = 4.dp))
                },
                trailingIcon = trailing,
                textStyle = MaterialTheme.typography.bodyLargeEmphasized,
                singleLine = true,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        focusManager.clearFocus()
                        onDone()
                    }
                )
            )
            if (suggestions.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    suggestions.take(SuggestionsLimit).forEach { suggestion ->
                        SuggestionChip(
                            onClick = { onTitleChange(selectEndTextFieldValue(suggestion)) },
                            label = { Text(text = suggestion) }
                        )
                    }
                }
            }
        }
    }
}

/**
 * A focused field scrolls only its own text into view. This does it for the whole row, again when
 * the keyboard moves or the row grows, but not when the user scrolls away.
 */
@Suppress("ModifierComposable")
@Composable
private fun Modifier.staysAboveKeyboard(active: Boolean): Modifier {
    val requester = remember { BringIntoViewRequester() }
    var height by remember { mutableIntStateOf(0) }
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    LaunchedEffect(active, ime, density) {
        if (!active) return@LaunchedEffect
        snapshotFlow { ime.getBottom(density) to height }.collectLatest {
            // The list gets its new height in the frame after the keyboard moves
            withFrameNanos {}
            requester.bringIntoView()
        }
    }
    return bringIntoViewRequester(requester).onSizeChanged { height = it.height }
}

@Composable
fun DescriptionRow(
    index: Int,
    count: Int,
    description: String?,
    onClick: () -> Unit,
) {
    DetailRow(
        index = index,
        count = count,
        icon = R.drawable.ic_description,
        text = description?.takeIf { it.isNotBlank() },
        placeholder = stringResource(R.string.add_description),
        textModifier = Modifier.testTag("trn_description"),
        onClick = onClick
    )
}

@Composable
fun TagsRow(
    index: Int,
    count: Int,
    tags: List<String>,
    onClick: () -> Unit,
) {
    DetailRow(
        modifier = Modifier.testTag("trn_tags"),
        index = index,
        count = count,
        icon = R.drawable.ic_vue_dev_hashtag,
        text = tags.takeIf { it.isNotEmpty() }?.joinToString(separator = "  ") { "#$it" },
        placeholder = stringResource(R.string.add_tags),
        onClick = onClick
    )
}

/** The fee on top of the amount. The [total] is what leaves the account. */
@Composable
fun FeeRow(
    index: Int,
    count: Int,
    fee: Double?,
    total: Double,
    currency: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(R.string.admin_fee)
    val amount = fee?.let { "${it.format(currency)} $currency" }
    DetailRow(
        modifier = modifier.testTag("trn_fee"),
        index = index,
        count = count,
        icon = R.drawable.ic_custom_bills_s,
        text = amount,
        placeholder = label,
        supporting = amount?.let {
            val totalOut = stringResource(R.string.total_out, "${total.format(currency)} $currency")
            "$label · $totalOut"
        },
        onClick = onClick
    )
}

/** Stands in for an empty [FeeRow] where a fee is rare. Made for the end of the [TitleRow]. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AddFeeButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(R.string.add_admin_fee)
    FilledTonalButton(
        modifier = modifier
            .padding(start = 4.dp, end = 8.dp)
            .testTag("add_fee"),
        shapes = ButtonDefaults.shapes(),
        contentPadding = PaddingValues(start = 12.dp, end = 16.dp),
        onClick = onClick
    ) {
        Icon(
            modifier = Modifier.size(ButtonDefaults.IconSize),
            painter = painterResource(R.drawable.ic_plus),
            contentDescription = null
        )
        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        Text(
            modifier = Modifier.clearAndSetSemantics { contentDescription = description },
            text = stringResource(R.string.fee_short),
            maxLines = 1
        )
    }
}

/** A transfer rarely has a category, so there it is a row and not the strip. */
@Composable
fun CategoryRow(
    index: Int,
    count: Int,
    category: Category?,
    onClick: () -> Unit,
) {
    DetailRow(
        index = index,
        count = count,
        icon = R.drawable.ic_categories,
        text = category?.name?.value,
        placeholder = stringResource(R.string.add_category),
        leading = category?.let {
            {
                CategoryIcon(
                    iconName = it.icon?.id,
                    color = Color(it.color.value),
                    size = 24.dp
                )
            }
        },
        onClick = onClick
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DateTimeRow(
    index: Int,
    count: Int,
    dateTime: Instant?,
    onEditDate: () -> Unit,
    onEditTime: () -> Unit,
) {
    val formatter = LocalTimeFormatter.current
    val local = with(LocalTimeConverter.current) {
        (dateTime ?: LocalTimeProvider.current.utcNow()).toLocalDateTime()
    }
    DetailRow(
        index = index,
        count = count,
        icon = R.drawable.ic_calendar,
        text = with(formatter) { local.format(TimeFormatter.Style.DateOnly(includeWeekDay = true)) },
        onClick = onEditDate,
        trailing = {
            TextButton(onClick = onEditTime, shapes = ButtonDefaults.shapes()) {
                Text(
                    text = with(formatter) { local.toLocalTime().format() },
                    style = MaterialTheme.typography.labelLarge.tabularNumbers()
                )
            }
        }
    )
}

@Composable
fun DueDateRow(
    index: Int,
    count: Int,
    dueDate: Instant,
    onClick: () -> Unit,
) {
    val date = with(LocalTimeFormatter.current) {
        dueDate.formatLocal(TimeFormatter.Style.DateOnly(includeWeekDay = true))
    }
    DetailRow(
        index = index,
        count = count,
        icon = R.drawable.ic_planned_payments,
        text = stringResource(R.string.planned_for_date, date),
        onClick = onClick
    )
}

/** The rate of a transfer between two currencies. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExchangeRateRow(
    index: Int,
    count: Int,
    fromCurrency: String,
    toCurrency: String,
    rate: Double,
    onReset: () -> Unit,
    onClick: () -> Unit,
) {
    DetailRow(
        index = index,
        count = count,
        icon = R.drawable.ic_currency,
        text = "1 $fromCurrency = ${rate.formatRate()} $toCurrency",
        supporting = stringResource(R.string.exchange_rate),
        onClick = onClick,
        trailing = {
            IconButton(onClick = onReset, shapes = IconButtonDefaults.shapes()) {
                Icon(
                    painter = painterResource(R.drawable.ic_refresh),
                    contentDescription = stringResource(R.string.reset_exchange_rate)
                )
            }
        }
    )
}

/** One detail of an entry. Without a [text] it shows the quiet [placeholder] that invites a tap. */
@Suppress("LongParameterList")
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DetailRow(
    index: Int,
    count: Int,
    @DrawableRes icon: Int,
    text: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    textModifier: Modifier = Modifier,
    placeholder: String = "",
    supporting: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    GroupedListItem(
        modifier = modifier,
        index = index,
        count = count,
        onClick = onClick,
        leading = leading ?: { RowIcon(icon) },
        trailing = trailing,
        supporting = supporting?.let { { Text(text = it) } }
    ) {
        if (text != null) {
            Text(
                modifier = textModifier,
                text = text,
                style = MaterialTheme.typography.bodyLargeEmphasized,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        } else {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RowIcon(@DrawableRes icon: Int, modifier: Modifier = Modifier) {
    Icon(
        modifier = modifier,
        painter = painterResource(icon),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
