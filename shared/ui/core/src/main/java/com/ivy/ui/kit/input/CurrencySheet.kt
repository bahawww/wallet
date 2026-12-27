package com.ivy.ui.kit.input

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.component.kitPressRow
import com.ivy.ui.kit.frame.KitSheet
import com.ivy.ui.kit.frame.KitSheetHeight
import com.ivy.ui.kit.frame.kitInsets
import com.ivy.ui.kit.model.CurrencyUi
import kotlinx.coroutines.launch

private val RowHeight = 50.dp
private val FirstGroupTop = 12.dp
private val FoundTop = 10.dp
private val NotFoundTop = 52.dp
private val NotFoundBelowSearch = 18.dp
private val GroupTop = 22.dp
private val TitleTop = 10.dp
private val TitleBottom = 16.dp
private val FadeAbove = 38.dp

/** What KitSheet keeps free below its content, without the inset of the navigation bar. */
private val SheetBottom = 16.dp
private val FreeCode = Regex("[A-Za-z0-9]{2,10}")

/** [currencies] = `kitCurrencies(selected)` of legacy.ui.kit, in the order of the screen. [allowsFree] = "Pakai kode XYZ". [query] for a snapshot. */
@Composable
fun CurrencySheet(
    currencies: List<CurrencyUi>,
    selected: String?,
    onPick: (code: String) -> Unit,
    onDismiss: () -> Unit,
    title: String = stringResource(R.string.k3_common_currency),
    exclude: Set<String> = emptySet(),
    allowsFree: Boolean = false,
    query: String = "",
) {
    var typed by remember { mutableStateOf(query) }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    KitSheet(title = title, onDismiss = onDismiss, height = KitSheetHeight.Tall, scrolls = false) {
        SearchField(
            value = typed,
            onChange = {
                typed = it
                scope.launch { list.scrollToItem(0) }
            },
            placeholder = stringResource(R.string.k3_input_currency_hint),
            hasClear = false,
            modifier = Modifier.searchUp(),
        )

        val search = typed.trim()
        val found = currencies.filter { it.code !in exclude && it.matches(search) }
        val crypto = stringResource(R.string.k3_input_currency_crypto)
        val groups: List<Pair<String?, List<CurrencyUi>>> = if (search.isEmpty()) {
            found.groupBy { it.group }.map { it.key to it.value }
        } else {
            val (coins, rest) = found.partition { it.group == crypto }
            listOfNotNull(
                (null to rest).takeIf { rest.isNotEmpty() },
                (crypto to coins).takeIf { coins.isNotEmpty() },
            )
        }
        val free = search.uppercase().takeIf { code ->
            allowsFree && FreeCode.matches(code) && code !in exclude &&
                currencies.none { it.code.equals(code, ignoreCase = true) }
        }

        if (groups.isEmpty() && free == null) {
            NotFound(Modifier.fillMaxWidth().padding(top = NotFoundBelowSearch))
        } else {
            val bg = Kit.colors.dockS
            val navigation = kitInsets().nav
            val keyboard = with(LocalDensity.current) { WindowInsets.ime.getBottom(this).toDp() }
            val below = maxOf(navigation, keyboard)
            LazyColumn(
                state = list,
                modifier = Modifier
                    .weight(1f)
                    // Down to the edge of the window, over the padding of the sheet
                    .layout { measurable, constraints ->
                        val extra = (below + SheetBottom).roundToPx()
                        val height = constraints.maxHeight + extra
                        val placeable = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
                        layout(placeable.width, constraints.maxHeight) { placeable.place(0, 0) }
                    }
                    .drawWithContent {
                        drawContent()
                        val top = size.height - (below + FadeAbove).toPx()
                        val fade = Brush.verticalGradient(
                            listOf(Color.Transparent, bg),
                            startY = top,
                            endY = size.height,
                        )
                        drawRect(fade)
                    },
            ) {
                groups.forEachIndexed { index, (name, rows) ->
                    if (name != null) {
                        item { Spacer(Modifier.height(if (index == 0) FirstGroupTop else GroupTop)) }
                        stickyHeader(key = "title $name") { GroupName(name) }
                    } else {
                        item { Spacer(Modifier.height(FoundTop)) }
                    }
                    items(rows.size, key = { rows[it].code }) {
                        val currency = rows[it]
                        CurrencyRow(
                            name = currency.name,
                            code = currency.code,
                            isSelected = currency.code == selected,
                            onClick = { onPick(currency.code) },
                        )
                    }
                }
                if (free != null) {
                    item {
                        CurrencyRow(
                            name = stringResource(R.string.k3_input_currency_use_code, free),
                            code = "",
                            isSelected = false,
                            onClick = { onPick(free) },
                        )
                    }
                }
                item { Spacer(Modifier.height(below + FadeAbove)) }
            }
        }
    }
}

/** A code that starts with [search], or a name or another name that has it. */
private fun CurrencyUi.matches(search: String): Boolean =
    search.isEmpty() ||
        code.startsWith(search, ignoreCase = true) ||
        name.contains(search, ignoreCase = true) ||
        words.contains(search, ignoreCase = true)

/** "Nggak ketemu" of a list with a search field. */
@Composable
internal fun NotFound(modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.TopCenter) {
        BasicText(
            text = stringResource(R.string.k3_common_not_found),
            modifier = Modifier.padding(top = NotFoundTop),
            style = Kit.type.row.copy(color = Kit.colors.on),
        )
    }
}

@Composable
private fun GroupName(name: String) {
    BasicText(
        text = name,
        modifier = Modifier
            .fillMaxWidth()
            .background(Kit.colors.dockS)
            .padding(top = TitleTop, bottom = TitleBottom)
            .semantics { heading() },
        style = Kit.type.meta.copy(
            color = Kit.colors.on2,
            fontWeight = FontWeight.SemiBold, // kit-ok: 14 w600 of 04
        ),
    )
}

@Composable
private fun CurrencyRow(name: String, code: String, isSelected: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = RowHeight)
            .kitPressRow(interaction)
            .clickable(interaction, indication = null, role = Role.RadioButton, onClick = onClick)
            .semantics { selected = isSelected },
        horizontalArrangement = Arrangement.spacedBy(KitSize.RowGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = name,
            modifier = Modifier.weight(1f),
            style = Kit.type.row.copy(
                color = Kit.colors.on,
                fontWeight = FontWeight.Medium, // kit-ok: 16 w500 of 04
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (isSelected) CheckPlace(isChecked = true)
        BasicText(code, style = Kit.type.label.copy(color = Kit.colors.on2), maxLines = 1)
    }
}
