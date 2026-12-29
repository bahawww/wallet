package com.ivy.planned.list

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.ivy.base.model.TransactionType
import com.ivy.navigation.EditPlannedScreen
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.Screen
import com.ivy.navigation.isPaneSelected
import com.ivy.ui.R
import com.ivy.ui.kit.KitSign
import com.ivy.ui.kit.component.KitRow
import com.ivy.ui.kit.component.KitTile
import com.ivy.ui.kit.frame.HoldAction
import com.ivy.ui.kit.frame.LocalBaseCurrency
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.input.intervalName
import com.ivy.ui.kit.kitBillDay
import com.ivy.ui.kit.model.BillUi
import com.ivy.ui.kit.model.KitInterval
import com.ivy.ui.kit.model.KitUnit
import com.ivy.ui.kit.model.TileUi
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import java.util.Locale

/** Its subscription, or the transaction when the rule is gone. */
internal fun BillUi.screen(): Screen {
    val type = if (isIncome) TransactionType.INCOME else TransactionType.EXPENSE
    return ruleId?.let { EditPlannedScreen(plannedPaymentRuleId = it, type = type) }
        ?: EditTransactionScreen(initialTransactionId = id, type = type)
}

/** Without a name and a category it says which way the money goes. */
@Composable
internal fun billName(bill: BillUi): String = bill.name.ifBlank {
    stringResource(if (bill.isIncome) R.string.k3_common_income else R.string.k3_common_expense)
}

@Composable
internal fun billTile(bill: BillUi): TileUi {
    val tile = bill.tile
    return if (bill.name.isBlank() && tile is TileUi.Service) tile.copy(name = billName(bill)) else tile
}

/** "Senin, 28 Des"; another cycle than a month: "28 Des, tiap tahun". */
@Composable
internal fun billDate(bill: BillUi): String {
    val today = kitNow().toLocalDate()
    val locale = kitLocale()
    val every = bill.every
    return if (every == null || every == KitInterval(1, KitUnit.Month)) {
        kitBillDay(bill.due, today, locale)
    } else {
        "${kitBillDay(bill.due, today, locale, weekday = false)}, ${intervalName(every).lowercased(locale)}"
    }
}

private fun String.lowercased(locale: Locale): String = replaceFirstChar { it.lowercase(locale) }

/**
 * BillRow of the kit, and what Langganan adds: a foreign amount without a rate says so, a blank name. Flies with
 * `sub-<ruleId>`, without a rule with `tx-<id>`.
 */
@Composable
internal fun ScheduleRow(
    bill: BillUi,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    actions: ImmutableList<HoldAction> = persistentListOf(),
    tile: (@Composable (@Composable () -> Unit) -> Unit) = { content -> Box { content() } },
) {
    val base = LocalBaseCurrency.current
    val sign = if (bill.isIncome) KitSign.Both else KitSign.None
    val below = if (bill.currency != base) {
        bill.converted?.let { money(it, base, sign, bill.isIncome) } ?: stringResource(R.string.k3_common_no_rate)
    } else {
        bill.account
    }
    val shown = billTile(bill)
    KitRow(
        title = billName(bill),
        modifier = modifier,
        tile = { tile { KitTile(shown) } },
        subtitle = subtitle,
        value = money(bill.amount, bill.currency, sign, bill.isIncome),
        subvalue = below,
        flyKey = bill.ruleId?.let { "sub-$it" } ?: "tx-${bill.id}",
        selected = isPaneSelected { it == bill.screen() },
        actions = actions,
        onClick = onClick,
    )
}
