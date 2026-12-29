package com.ivy.planned.edit

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight // kit-ok: for sizes made with Kit.type.style
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.navigation.EditTransactionScreen
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.component.BigNumber
import com.ivy.ui.kit.component.BigUnit
import com.ivy.ui.kit.component.DayHeader
import com.ivy.ui.kit.component.DetailRow
import com.ivy.ui.kit.component.KitButton
import com.ivy.ui.kit.component.KitButtonKind
import com.ivy.ui.kit.component.kitPressScale
import com.ivy.ui.kit.frame.BarIcon
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.LocalAmountsHidden
import com.ivy.ui.kit.frame.SkeletonRows
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.frame.spokenMoney
import com.ivy.ui.kit.input.intervalName
import com.ivy.ui.kit.kitBillDay
import com.ivy.ui.kit.kitIconOf
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

private const val HistoryPage = 24
private const val Rows = 8
private val RowHeight = 54.dp
private val TileSpace = 18.dp
private val PriceTop = 14.dp
private val PencilSide = 30.dp
private val PencilSize = 16.dp
private val NameHeight = 40.dp
private val NameUp = 2.dp
private val NameBottom = 16.dp
private val StopTop = 10.dp
private val EndSpace = 20.dp
private val ButtonGap = 10.dp
private val FadeHeight = 28.dp
private const val NameSize = 17
private const val NameLine = 1.3f
private const val NameTracking = -.02f
private const val Iso = "IDR"
private const val LabelLine = 1.3f
private val LabelGap = 5.dp

/** Name of a subscription, also where the name is empty. */
@Composable
internal fun EditPlannedScreenState.displayName(): String = title.ifBlank {
    category?.name ?: typeName(type)
}

@Composable
internal fun typeName(type: TransactionType): String = stringResource(
    if (type == TransactionType.INCOME) R.string.k3_common_income else R.string.k3_common_expense
)

/** The icon of the category, for where the name has no logo. */
internal fun EditPlannedScreenState.categoryIcon(): Int? = category?.icon?.let { kitIconOf(it)?.res }

/** One subscription (layar/satu-langganan.md). */
@Composable
fun SubPage(
    state: EditPlannedScreenState,
    flyKey: String?,
    onEvent: (EditPlannedScreenEvent) -> Unit,
    onSheet: (SubSheet) -> Unit,
    onResume: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rows = if (state.isLoading) null else subRows(state)
    var shown by rememberSaveable { mutableIntStateOf(HistoryPage) }
    KitPage(
        bar = { SubBar(state, onEvent) },
        modifier = modifier,
        bottom = { SubButtons(state, onSheet, onResume) }
    ) {
        item(key = "tile") {
            Box(Modifier.fillMaxWidth().padding(vertical = TileSpace), contentAlignment = Alignment.Center) {
                BigTile(
                    name = state.displayName(),
                    icon = state.categoryIcon(),
                    day = state.badge,
                    flyKey = flyKey
                )
            }
        }
        item(key = "price") { Price(state) { onSheet(SubSheet.Price) } }
        item(key = "name") { Name(state) { onSheet(SubSheet.Name) } }
        if (rows == null) {
            item(key = "loading") { SkeletonRows(Rows, hasTile = false, minHeight = RowHeight) }
        } else {
            detailRows(rows, onSheet)
            history(state, shown, onEvent) { shown += HistoryPage }
            stop(state, onSheet)
        }
        item(key = "end") { Spacer(Modifier.height(EndSpace)) }
    }
}

@Composable
private fun SubBar(state: EditPlannedScreenState, onEvent: (EditPlannedScreenEvent) -> Unit) {
    val title = when {
        state.type == TransactionType.INCOME -> R.string.k3_common_income
        state.every == null -> R.string.k3_common_once
        else -> R.string.k3_common_subscription
    }
    KitBar(
        title = stringResource(title),
        onBack = { onEvent(EditPlannedScreenEvent.Back) },
        mini = if (state.isLoading) null else money(state.amount, state.currency)
    ) {
        BarIcon(
            icon = R.drawable.kit_b_copy,
            description = stringResource(R.string.k3_sub_copy),
            onClick = { onEvent(EditPlannedScreenEvent.OnCopy) },
            enabled = !state.isLoading
        )
    }
}

@Composable
private fun Pencil(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.kit_b_edit),
        contentDescription = null,
        modifier = modifier.size(PencilSize),
        colorFilter = ColorFilter.tint(Kit.colors.on4)
    )
}

/** A tap edits, it says [description]. */
@Composable
private fun editTouch(description: String, enabled: Boolean, onEdit: () -> Unit): Modifier {
    val interaction = remember { MutableInteractionSource() }
    return Modifier
        .kitPressScale(interaction)
        .clickable(interaction, indication = null, enabled = enabled, onClick = onEdit)
        .clearAndSetSemantics {
            contentDescription = description
            if (enabled) {
                role = Role.Button
                onClick {
                    onEdit()
                    true
                }
            }
        }
}

@Composable
private fun Price(state: EditPlannedScreenState, onEdit: () -> Unit) {
    val currency = state.currency.ifEmpty { Iso }
    val amount = money(state.amount, currency)
    val said = if (currency == Iso && !LocalAmountsHidden.current) {
        "$amount ${stringResource(R.string.k3_common_rupiah)}"
    } else {
        spokenMoney(amount)
    }
    BigNumber(
        value = state.amount.takeUnless { state.isLoading },
        label = "",
        modifier = Modifier
            .withoutLabel(Kit.type.label.fontSize)
            .then(editTouch(stringResource(R.string.k3_sub_a11y_edit_price, said), !state.isLoading, onEdit))
            .padding(horizontal = PencilSide),
        currency = currency,
        unit = BigUnit.Symbol,
        top = PriceTop,
        bottom = 0.dp,
        end = { if (!state.isLoading) Pencil(Modifier.offset(x = PencilSide)) }
    )
}

/** The price has no label: the name stands where BigNumber would write it. */
private fun Modifier.withoutLabel(text: TextUnit): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val label = text.toDp() * LabelLine + LabelGap
    layout(placeable.width, placeable.height - label.roundToPx()) { placeable.place(0, 0) }
}

@Composable
private fun Name(state: EditPlannedScreenState, onEdit: () -> Unit) {
    val name = state.displayName()
    val type = Kit.type
    Box(
        Modifier
            .fillMaxWidth()
            .padding(bottom = NameBottom)
            .then(editTouch(stringResource(R.string.k3_common_a11y_edit_name, name), !state.isLoading, onEdit))
            .heightIn(min = NameHeight)
    ) {
        BasicText(
            text = name,
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = -NameUp)
                .padding(horizontal = PencilSide),
            style = type.style(NameSize, type.k, NameLine, FontWeight.SemiBold, NameTracking) // kit-ok: the name of 03
                .copy(color = Kit.colors.on, textAlign = TextAlign.Center),
            maxLines = if (Kit.window.besar) Int.MAX_VALUE else 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!state.isLoading) {
            Pencil(Modifier.align(Alignment.CenterEnd).offset(y = -NameUp))
        }
    }
}

/** A row of the subscription, [sheet] null = it only tells. */
internal data class SubRow(val label: String, val value: String?, val sheet: SubSheet?)

/** What "Jadwal", "Berikutnya" and so on say. */
@Composable
internal fun dateLabel(state: EditPlannedScreenState): String = stringResource(
    when {
        state.every == null -> R.string.k3_common_date
        state.isLate -> R.string.k3_common_overdue
        else -> R.string.k3_common_upcoming
    }
)

@Composable
private fun subRows(state: EditPlannedScreenState): ImmutableList<SubRow> {
    val schedule = SubRow(
        label = stringResource(R.string.k3_common_schedule),
        value = intervalName(state.every),
        sheet = SubSheet.Schedule.takeUnless { state.isStopped }
    )
    val date = state.date?.takeUnless { state.isStopped }?.let {
        SubRow(dateLabel(state), kitBillDay(it, state.today, kitLocale()), SubSheet.Date)
    }
    val selected = state.tags.filter { it.id in state.selectedTags }.joinToString { it.name }
    val rest = listOf(
        SubRow(stringResource(R.string.k3_common_account), state.account?.name, SubSheet.Account),
        SubRow(stringResource(R.string.k3_common_category), state.category?.name, SubSheet.Category),
        SubRow(stringResource(R.string.k3_common_type), typeName(state.type), SubSheet.Type),
        SubRow(stringResource(R.string.k3_common_note), state.note, SubSheet.Note),
        SubRow(stringResource(R.string.k3_common_tag), selected.ifEmpty { null }, SubSheet.Tags)
    )
    return (listOfNotNull(schedule, date) + equivalents(state) + rest).toImmutableList()
}

/** In the currency of the app, and what a year costs. */
@Composable
private fun equivalents(state: EditPlannedScreenState): List<SubRow> {
    val isForeign = state.account != null && state.currency != state.baseCurrency
    val inBase = if (isForeign) {
        val currency = if (state.baseCurrency == Iso) {
            stringResource(R.string.k3_common_rupiah)
        } else {
            state.baseCurrency
        }
        SubRow(
            label = stringResource(R.string.k3_sub_in_currency, currency),
            value = state.converted?.let { money(it, state.baseCurrency) }
                ?: stringResource(R.string.k3_common_no_rate),
            sheet = null
        )
    } else {
        null
    }
    val yearly = state.yearly?.let {
        SubRow(stringResource(R.string.k3_sub_yearly), money(it, state.baseCurrency), null)
    }
    return listOfNotNull(inBase, yearly)
}

private fun LazyListScope.detailRows(rows: ImmutableList<SubRow>, onSheet: (SubSheet) -> Unit) {
    items(rows, key = { it.label }) { row ->
        DetailRow(
            label = row.label,
            value = row.value,
            onClick = row.sheet?.let { sheet -> { onSheet(sheet) } }
        )
    }
}

private fun LazyListScope.history(
    state: EditPlannedScreenState,
    shown: Int,
    onEvent: (EditPlannedScreenEvent) -> Unit,
    onMore: () -> Unit,
) {
    if (state.paid.isEmpty()) return
    item(key = "history") {
        val title = if (state.type == TransactionType.INCOME) {
            R.string.k3_sub_received
        } else {
            R.string.k3_sub_paid
        }
        DayHeader(title = stringResource(title))
    }
    items(state.paid.take(shown), key = { "tx-${it.id}" }) { paid ->
        HistoryRow(paid, state) {
            onEvent(EditPlannedScreenEvent.Open(EditTransactionScreen(paid.id, state.type)))
        }
    }
    if (state.paid.size > shown) {
        item(key = "more") {
            LaunchedEffect(shown) { onMore() }
            Spacer(Modifier.height(RowHeight))
        }
    }
}

@Composable
private fun HistoryRow(paid: PaidUi, state: EditPlannedScreenState, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val amount = money(paid.amount, paid.currency)
    val spoken = spokenMoney(amount)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .kitPressScale(interaction)
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
            .heightIn(min = RowHeight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        BasicText(
            text = kitBillDay(paid.date, state.today, kitLocale()),
            style = Kit.type.body.copy(color = Kit.colors.on)
        )
        BasicText(
            text = amount,
            modifier = Modifier.semantics { contentDescription = spoken },
            style = Kit.type.amount.copy(color = Kit.colors.on)
        )
    }
}

private fun LazyListScope.stop(state: EditPlannedScreenState, onSheet: (SubSheet) -> Unit) {
    if (state.isStopped) return
    item(key = "stop") {
        val label = when {
            state.every == null -> R.string.k3_sub_stop_once
            state.type == TransactionType.INCOME -> R.string.k3_sub_stop_income
            else -> R.string.k3_sub_stop_subscription
        }
        DetailRow(
            label = stringResource(label),
            value = "",
            modifier = Modifier.padding(top = StopTop),
            onClick = { onSheet(SubSheet.StopAsk) }
        )
    }
}

/** Skip and "Catat bayar", of a stopped one "Lanjutin lagi". The rows fade out above them. */
@Composable
private fun SubButtons(
    state: EditPlannedScreenState,
    onSheet: (SubSheet) -> Unit,
    onResume: () -> Unit,
) {
    val bg = Kit.colors.bg
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                val fade = FadeHeight.toPx()
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(bg.copy(alpha = 0f), bg),
                        startY = -fade,
                        endY = 0f
                    ),
                    topLeft = Offset(0f, -fade),
                    size = Size(size.width, fade)
                )
            },
        horizontalArrangement = Arrangement.spacedBy(ButtonGap)
    ) {
        if (state.isStopped) {
            KitButton(
                text = stringResource(R.string.k3_sub_resume),
                onClick = onResume,
                modifier = Modifier.weight(1f),
                enabled = !state.isLoading
            )
        } else {
            KitButton(
                text = stringResource(R.string.k3_common_skip),
                onClick = { onSheet(SubSheet.SkipAsk) },
                modifier = Modifier.weight(1f),
                kind = KitButtonKind.Alt,
                enabled = state.bill != null
            )
            val pay = if (state.type == TransactionType.INCOME) {
                R.string.k3_input_bill_get
            } else {
                R.string.k3_input_bill_pay
            }
            KitButton(
                text = stringResource(pay),
                onClick = { onSheet(SubSheet.Bill) },
                modifier = Modifier.weight(1f),
                enabled = state.bill != null
            )
        }
    }
}
