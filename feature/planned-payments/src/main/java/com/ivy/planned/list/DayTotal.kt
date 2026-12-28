package com.ivy.planned.list

import androidx.compose.runtime.Composable
import com.ivy.ui.kit.KitSign
import com.ivy.ui.kit.frame.LocalBaseCurrency
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.model.BillUi
import kotlinx.collections.immutable.ImmutableList

/** Money in minus money out of one date, in the currency of the app. Money that only goes out has no minus. */
@Composable
internal fun dayTotal(bills: ImmutableList<BillUi>): String {
    val base = LocalBaseCurrency.current
    // Without a rate it counts as 0
    val amounts = bills.map { it to (if (it.currency == base) it.amount else it.converted ?: 0.0) }
    val value = amounts.sumOf { (bill, amount) -> if (bill.isIncome) amount else -amount }
    return if (bills.none { it.isIncome }) {
        money(-value, base, KitSign.None)
    } else {
        money(value, base, KitSign.Both, isIncome = value > 0)
    }
}
