package com.ivy.ui.kit.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitSign
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.frame.HiddenDots
import com.ivy.ui.kit.frame.HoldAction
import com.ivy.ui.kit.frame.LocalBaseCurrency
import com.ivy.ui.kit.frame.holdActions
import com.ivy.ui.kit.frame.kitCurrencyName
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.frame.spokenMoney
import com.ivy.ui.kit.kitAmount
import com.ivy.ui.kit.kitDay
import com.ivy.ui.kit.model.DayUi
import com.ivy.ui.kit.model.TxPlace
import com.ivy.ui.kit.model.TxUi

private val DayTop = 30.dp
private val DayBottom = 6.dp
private val DayHeight = 32.dp

/** One transaction, the table in 03. Flies with `tx-<id>`. [note] takes the place of the line below the name: "Udah ada".
 * [words] = what is searched, any case: a text of the row with one of them shows the matches in on and the rest in on2, the others stay as they are. */
@Suppress("CyclomaticComplexMethod")
@Composable
fun TxRow(
    tx: TxUi,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    place: TxPlace = TxPlace.Anywhere,
    note: String? = null,
    selected: Boolean = false,
    actions: List<HoldAction> = emptyList(),
    words: List<String> = emptyList(),
) {
    val isTransfer = tx.type == TransactionType.TRANSFER
    val title = tx.title?.takeIf { it.isNotBlank() }
    val category = tx.category?.takeIf { it.isNotBlank() }
    val noCategory = stringResource(R.string.k3_common_no_category)
    val name = title ?: if (isTransfer) stringResource(R.string.k3_common_transfer) else category ?: noCategory
    val below = note ?: when {
        isTransfer -> {
            val old = stringResource(R.string.k3_common_old_account)
            stringResource(R.string.k3_common_route, tx.account ?: old, tx.toAccount ?: old)
        }
        place == TxPlace.Category || title == null || title == category -> null
        else -> category ?: noCategory
    }
    val amount = txAmount(tx, place)
    // The page of an account does not repeat its name
    val account = tx.account.takeIf { !isTransfer && place !is TxPlace.Account }
    // A transfer between two currencies: what arrives, in the general list
    val arrived = tx.toAmount?.takeIf { isTransfer && place !is TxPlace.Account }
    val under = if (arrived != null) money(arrived, tx.toCurrency ?: tx.currency, KitSign.None) else account

    val spoken = listOfNotNull(
        name,
        below,
        amount.spoken(),
        if (arrived != null) spokenMoney(under.orEmpty()) else under,
    )
        .joinToString(", ")

    val colors = Kit.colors
    val rowWords = RowWords(
        title = marked(name, words),
        titleStyle = rowTitle(),
        subtitle = below?.let { marked(it, words) },
        value = marked(amount.text, words),
        valueStyle = Kit.type.amount.copy(color = colors.on),
        subvalue = under?.let { marked(it, words) },
        dot = tx.accountColor.takeIf { account != null },
    )
    val tile: @Composable () -> Unit = { KitTile(tx.tile) }
    Holdable(name, actions, modifier) { outer ->
        RowFrame(
            words = rowWords,
            // The click stays, the texts of the row are read as one sentence
            modifier = outer
                .rowTouch(onClick, enabled = true, selected = selected)
                .holdActions()
                .clearAndSetSemantics { contentDescription = spoken },
            tile = tile.flying("tx-${tx.id}"),
            opens = KitOpens.Nothing,
            minHeight = KitSize.Row,
            end = null,
        )
    }
}

private class TxAmount(val value: Double, val currency: String, val sign: KitSign, val text: String)

@Composable
private fun txAmount(tx: TxUi, place: TxPlace): TxAmount {
    var value = tx.amount
    var currency = tx.currency
    var sign = KitSign.Both
    when (tx.type) {
        TransactionType.INCOME -> Unit
        TransactionType.EXPENSE -> value = -tx.amount
        TransactionType.TRANSFER -> when {
            place !is TxPlace.Account -> sign = KitSign.None
            place.id == tx.toAccountId -> {
                value = tx.toAmount ?: tx.amount
                currency = tx.toCurrency ?: tx.currency
            }
            else -> value = -tx.amount
        }
    }
    val isIncome = sign == KitSign.Both && value > 0
    return TxAmount(value, currency, sign, money(value, currency, sign, isIncome))
}

/** "minus 28.000 rupiah" or "disembunyikan". */
@Composable
private fun TxAmount.spoken(): String {
    if (text == HiddenDots) return spokenMoney(text)
    val digits = kitAmount(value, currency, kitLocale(), KitSign.None)
    val unit = if (currency == "IDR") {
        stringResource(R.string.k3_common_rupiah)
    } else {
        kitCurrencyName(currency)
    }
    val number = "$digits $unit"
    return when {
        sign == KitSign.None || value == 0.0 -> number
        value < 0 -> stringResource(R.string.k3_common_a11y_minus, number)
        else -> "+$number"
    }
}

/** [text] with what matches one of [words] in on and the rest in on2. */
@Composable
private fun marked(text: String, words: List<String>): AnnotatedString {
    val found = words.filter { it.isNotBlank() }.flatMap { word ->
        generateSequence(text.indexOf(word, ignoreCase = true).takeIf { it >= 0 }) { from ->
            text.indexOf(word, from + word.length, ignoreCase = true).takeIf { it >= 0 }
        }.map { it until it + word.length }.toList()
    }
    if (found.isEmpty()) return AnnotatedString(text)
    val colors = Kit.colors
    return buildAnnotatedString {
        append(text)
        addStyle(SpanStyle(color = colors.on2), 0, text.length)
        found.forEach { addStyle(SpanStyle(color = colors.on), it.first, it.last + 1) }
    }
}

/** [value] at the right in on2. [onClick] makes the whole title a button (folded "Berikutnya"). [end] = arrow, pill or a link. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DayHeader(
    title: String,
    modifier: Modifier = Modifier,
    value: String? = null,
    top: Dp = DayTop,
    bottom: Dp = DayBottom,
    minHeight: Dp = DayHeight,
    end: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    Box(
        modifier
            .fillMaxWidth()
            .padding(top = top, bottom = bottom)
            .then(if (onClick != null) Modifier.rowTouch(onClick, enabled = true, selected = false) else Modifier)
            .heightIn(min = minHeight),
        contentAlignment = Alignment.CenterStart,
    ) {
        // With a large font the total may go to a second line
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(KitSize.RowGap),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                text = title,
                modifier = Modifier.semantics { heading() },
                style = Kit.type.section.copy(color = Kit.colors.on),
            )
            val spoken = value?.let { spokenMoney(it) }
            BasicText(
                text = value.orEmpty(),
                modifier = Modifier
                    .weight(1f)
                    .then(if (spoken != null) Modifier.semantics { contentDescription = spoken } else Modifier),
                style = Kit.type.meta.copy(color = Kit.colors.on2, textAlign = TextAlign.End),
                maxLines = 1,
                softWrap = false,
            )
            end?.invoke()
        }
    }
}

/** DayHeader and rows of each day. [firstTop] = above the first title. [actions] = [com.ivy.ui.kit.frame.txActions] of the page. [words], [note]: see TxRow. */
fun LazyListScope.txDays(
    days: List<DayUi>,
    onClick: (TxUi) -> Unit,
    actions: @Composable (TxUi) -> List<HoldAction>,
    place: TxPlace = TxPlace.Anywhere,
    firstTop: Dp = 30.dp,
    words: List<String> = emptyList(),
    note: (TxUi) -> String? = { null },
    selected: @Composable (TxUi) -> Boolean = { false },
) {
    days.forEachIndexed { index, day ->
        item(key = "day-${day.date}", contentType = "day") {
            val total = day.total
            DayHeader(
                title = kitDay(
                    date = day.date,
                    now = kitNow().toLocalDate(),
                    locale = kitLocale(),
                    today = stringResource(R.string.k3_common_today),
                    yesterday = stringResource(R.string.k3_common_yesterday),
                ),
                value = total?.let { money(it, LocalBaseCurrency.current, KitSign.Both, isIncome = it > 0) },
                top = if (index == 0) firstTop else DayTop,
            )
        }
        items(day.rows, key = { "tx-${it.id}" }, contentType = { "tx" }) { tx ->
            TxRow(
                tx = tx,
                onClick = { onClick(tx) },
                place = place,
                note = note(tx),
                actions = actions(tx),
                words = words,
                selected = selected(tx),
            )
        }
    }
}
