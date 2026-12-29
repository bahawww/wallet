package com.ivy.piechart

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.ivy.base.model.TransactionType
import com.ivy.legacy.ui.kit.categoryTile
import com.ivy.navigation.TransactionsScreen
import com.ivy.navigation.isPaneSelected
import com.ivy.ui.R
import com.ivy.ui.kit.KitSign
import com.ivy.ui.kit.component.KitRow
import com.ivy.ui.kit.component.KitTile
import com.ivy.ui.kit.frame.HiddenDots
import com.ivy.ui.kit.frame.LocalAmountsHidden
import com.ivy.ui.kit.frame.LocalBaseCurrency
import com.ivy.ui.kit.frame.LocalIncomeHidden
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.frame.sharedFly
import com.ivy.ui.kit.kitShort
import com.ivy.ui.kit.model.KitPeriod
import com.ivy.ui.kit.model.TileUi
import java.time.format.DateTimeFormatter
import kotlin.math.abs

/** A change that rounds to nothing is no change. */
private const val SameBelow = .005

@Composable
internal fun CategoryRow(
    line: CategoryLine,
    type: TransactionType,
    since: String?,
    hasPlus: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isIncome = type == TransactionType.INCOME
    KitRow(
        title = categoryName(line.item),
        modifier = modifier,
        tile = { KitTile(categoryTileOf(line.item), Modifier.sharedFly(flyKeyOf(line.item))) },
        subtitle = comparisonText(line.change, isIncome, since),
        value = money(
            line.amount,
            sign = if (hasPlus && line.amount > 0.0) KitSign.Both else KitSign.Minus,
            isIncome = isIncome
        ),
        selected = isSelected || isPaneSelected {
            it is TransactionsScreen && it.categoryId == line.item.category?.id?.value &&
                it.transactionType == type
        },
        onClick = onClick
    )
}

@Composable
internal fun categoryName(item: CategoryAmount): String = if (item.isTransfer) {
    stringResource(R.string.k3_common_transfer)
} else {
    item.category?.name?.value ?: stringResource(R.string.k3_common_no_category)
}

private fun categoryTileOf(item: CategoryAmount): TileUi = when {
    item.isTransfer -> TileUi.Icon(R.drawable.kit_cat_transfer)
    item.category == null -> TileUi.Icon(R.drawable.kit_cat_question)
    else -> categoryTile(item.category.icon?.id)
}

private fun flyKeyOf(item: CategoryAmount): String = when {
    item.isTransfer -> "kt-transfer"
    else -> "kt-${item.category?.id?.value ?: "none"}"
}

/** The name of a stack: its category, or "Lainnya" for the small ones together. */
@Composable
internal fun partName(part: ChartPart): String =
    part.category?.let { categoryName(it) } ?: stringResource(R.string.k3_common_more)

internal fun partTile(part: ChartPart): TileUi =
    part.category?.let(::categoryTileOf) ?: TileUi.Plain(R.drawable.kit_more)

/** "Nov", with the year when it is another one than of the period, or "bulan sebelumnya". */
@Composable
internal fun comparedName(period: KitPeriod, startDay: Int): String {
    val month = (period as? KitPeriod.Month)?.name
    val before = month?.minusMonths(1)
    return if (startDay != 1 || before == null) {
        stringResource(R.string.k3_insight_previous_month)
    } else {
        val pattern = if (before.year == month.year) "MMM" else "MMM yyyy"
        DateTimeFormatter.ofPattern(pattern, kitLocale()).format(before)
    }
}

/** "+324 rb dari Nov", "−214 rb", "Sama". [since] only on the first row of the page. */
@Composable
private fun comparisonText(change: Double?, isIncome: Boolean, since: String?): String? {
    if (change == null || isIncome && LocalIncomeHidden.current) return null
    val isSame = abs(change) < SameBelow
    val amount = if (LocalAmountsHidden.current) {
        HiddenDots
    } else {
        val sign = if (change > 0) "+" else "\u2212"
        sign + kitShort(abs(change), LocalBaseCurrency.current, kitLocale())
    }
    return when {
        since == null -> if (isSame) stringResource(R.string.k3_insight_same) else amount
        isSame -> stringResource(R.string.k3_insight_same_as, since)
        else -> stringResource(R.string.k3_common_from_of, amount, since)
    }
}
