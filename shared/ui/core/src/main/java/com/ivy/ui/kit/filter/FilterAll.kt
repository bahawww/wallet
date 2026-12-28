package com.ivy.ui.kit.filter

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight // kit-ok: for the size of the Choice pill
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import com.ivy.domain.money.TransactionFilter
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.component.SwitchRow
import com.ivy.ui.kit.component.advanceWidth
import com.ivy.ui.kit.component.kitPressRow
import com.ivy.ui.kit.component.kitPressScale
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.kitFade

private val ChoiceGap = 8.dp
private val SectionGap = 20.dp
private val SectionBottom = 10.dp
private val RowsTop = 14.dp
private val RowHeight = 52.dp
private val ChoiceHeight = 44.dp
private val ChoiceSide = 17.dp

/** The value and the arrow end this far past the edge, so the tip of the arrow and not its box is on it. */
private val ArrowReach = 4.dp
private const val ColorFade = 180

/** The first page of the sheet: what is chosen right here, then the rows of Laporan. */
@Composable
internal fun FilterAll(
    filter: TransactionFilter,
    choices: FilterChoices,
    report: ReportRows?,
    scroll: ScrollState,
    onChange: (TransactionFilter) -> Unit,
    onOpen: (FilterPage) -> Unit,
) {
    Column(Modifier.fillMaxWidth().verticalScroll(scroll)) {
        if (report != null) {
            Types(filter, onChange)
            Spacer(Modifier.height(SectionGap))
        }
        Categories(filter, choices, onChange)
        Spacer(Modifier.height(SectionGap))
        ChoiceSection(stringResource(R.string.k3_common_account)) {
            choices.accounts.forEach { account ->
                val isChosen = account.id in filter.accounts
                ChoicePill(account.name, isChosen) {
                    onChange(filter.copy(accounts = filter.accounts.toggled(account.id)))
                }
            }
        }
        if (report != null) ReportOnly(filter, choices, report, onOpen)
    }
}

@Composable
private fun Types(filter: TransactionFilter, onChange: (TransactionFilter) -> Unit) {
    ChoiceSection(stringResource(R.string.k3_common_type)) {
        TypeOrder.forEach { type ->
            ChoicePill(stringResource(type.filterName()), type in filter.types) {
                onChange(filter.copy(types = filter.types.toggled(type)))
            }
        }
    }
}

@Composable
private fun Categories(
    filter: TransactionFilter,
    choices: FilterChoices,
    onChange: (TransactionFilter) -> Unit,
) {
    val none = stringResource(R.string.k3_common_no_category)
    ChoiceSection(stringResource(R.string.k3_common_category)) {
        choices.categoryChoices().forEach { (id, name) ->
            ChoicePill(name ?: none, id in filter.categories) {
                onChange(filter.copy(categories = filter.categories.toggled(id)))
            }
        }
    }
}

@Composable
private fun ReportOnly(
    filter: TransactionFilter,
    choices: FilterChoices,
    report: ReportRows,
    onOpen: (FilterPage) -> Unit,
) {
    val resources = LocalContext.current.resources
    val locale = kitLocale()
    val currency = report.from.currency
    Spacer(Modifier.height(RowsTop))
    FilterRow(stringResource(R.string.k3_common_period), report.period, report.onPeriod)
    // Hide saldo does not cover the limits here
    FilterRow(
        stringResource(R.string.k3_common_amount),
        amountWords(resources, filter) { filterAmount(it, currency, locale) },
    ) { onOpen(FilterPage.Amount) }
    FilterRow(stringResource(R.string.k3_filter_words), wordWords(resources, filter)) {
        onOpen(FilterPage.Words)
    }
    if (choices.tags.isNotEmpty()) {
        FilterRow(stringResource(R.string.k3_common_tag), tagRowWords(resources, filter, choices)) {
            onOpen(FilterPage.Tags)
        }
    }
    SwitchRow(
        title = stringResource(R.string.k3_filter_count_transfers),
        checked = report.countsTransfers,
        onChange = report.onCountsTransfers,
        minHeight = RowHeight,
        isQuiet = true,
        enabled = filter.hasTransfers(),
    )
}

/** Label on2, value at the right in one line, null = "Semua" in on2. */
@Composable
private fun FilterRow(label: String, value: String?, onClick: () -> Unit) {
    val colors = Kit.colors
    val interaction = remember { MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxWidth()
            .kitPressRow(interaction)
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
            .heightIn(min = RowHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(label, style = Kit.type.body.copy(color = colors.on2), maxLines = 1)
        Spacer(Modifier.width(KitSize.RowGap))
        BasicText(
            text = value ?: stringResource(R.string.k3_common_all),
            modifier = Modifier.weight(1f).offset(x = ArrowReach),
            style = Kit.type.body.copy(
                fontFeatureSettings = "calt,tnum", // digits as in the pictures
                color = if (value == null) colors.on2 else colors.on,
                textAlign = TextAlign.End,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(ChoiceGap))
        Image(
            painter = painterResource(R.drawable.kit_right),
            contentDescription = null,
            modifier = Modifier.offset(x = ArrowReach).size(KitSize.IconGo),
            colorFilter = ColorFilter.tint(colors.on4),
        )
    }
}

/** A title and pills that wrap; TalkBack takes them as one group. */
@Composable
internal fun ChoiceSection(title: String, content: @Composable FlowRowScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().semantics { isTraversalGroup = true }) {
        BasicText(
            text = title,
            modifier = Modifier.padding(bottom = SectionBottom).semantics { heading() },
            style = Kit.type.meta.copy(color = Kit.colors.on2),
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(ChoiceGap),
            verticalArrangement = Arrangement.spacedBy(ChoiceGap),
            content = content,
        )
    }
}

/**
 * KitPill `Choice` as a checkbox. Its own, because the name of a category or an account can be longer than the sheet:
 * one line with an ellipsis. [spoken] = other words for TalkBack.
 */
@Composable
internal fun ChoicePill(text: String, isChosen: Boolean, spoken: String? = null, onClick: () -> Unit) {
    val colors = Kit.colors
    val type = Kit.type
    val fill by animateColorAsState(if (isChosen) colors.pri else colors.sf, kitFade(ColorFade), label = "choice")
    val ink by animateColorAsState(if (isChosen) colors.onpri else colors.on, kitFade(ColorFade), label = "word")
    val style = type.style(14.5f, type.k, 1.3f, FontWeight.SemiBold, -.016f) // kit-ok: Choice of 03
        .copy(color = ink)
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier
            .kitPressScale(interaction)
            .heightIn(min = ChoiceHeight)
            .background(fill, RoundedCornerShape(percent = 50))
            .clickable(interaction, indication = null, role = Role.Checkbox, onClick = onClick)
            .semantics {
                if (spoken != null) contentDescription = spoken
                toggleableState = if (isChosen) ToggleableState.On else ToggleableState.Off
            }
            .padding(vertical = 4.dp)
            .bothSides(ChoiceSide),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = text,
            modifier = Modifier.advanceWidth(text, style),
            style = style,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** [side] left and right, rounded to pixels as one length: rounded twice the pill is a pixel wider than drawn. */
private fun Modifier.bothSides(side: Dp): Modifier = layout { measurable, constraints ->
    val both = (side * 2).roundToPx()
    val placeable = measurable.measure(constraints.offset(horizontal = -both))
    layout(constraints.constrainWidth(placeable.width + both), placeable.height) {
        placeable.placeRelative(both / 2, 0)
    }
}

internal fun <T> Set<T>.toggled(item: T): Set<T> =
    if (item in this) filterTo(mutableSetOf()) { it != item } else this + item
