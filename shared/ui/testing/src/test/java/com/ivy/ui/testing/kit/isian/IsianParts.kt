@file:Suppress("MagicNumber")

package com.ivy.ui.testing.kit.isian

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.ivy.base.model.TransactionType
import com.ivy.legacy.ui.kit.rememberKitEntry
import com.ivy.ui.R
import com.ivy.ui.kit.model.AccountUi
import com.ivy.ui.kit.model.BillUi
import com.ivy.ui.kit.model.CategoryUi
import com.ivy.ui.kit.model.KitEntry
import com.ivy.ui.kit.model.KitInterval
import com.ivy.ui.kit.model.KitKey
import com.ivy.ui.kit.model.KitUnit
import com.ivy.ui.kit.model.TagUi
import com.ivy.ui.testing.kit.KitFixture
import java.util.UUID

private fun id(name: String): UUID = UUID.nameUUIDFromBytes(name.toByteArray())

val Accounts: List<AccountUi> = KitFixture.Accounts.map {
    AccountUi(id(it.id), it.name, KitFixture.Currency, Color(it.color).toArgb(), it.icon, it.balance.toDouble())
}

fun accountId(name: String): UUID = id(name)

val Categories: List<CategoryUi> = KitFixture.Categories.filterNot { it.income }.map {
    CategoryUi(id(it.id), it.name, it.icon, TransactionType.EXPENSE)
}

fun categoryId(name: String): UUID = id(name)

val Tags: List<TagUi> = KitFixture.Tags.map { TagUi(id(it), it) }

fun tagId(name: String): UUID = id(name)

/** A bill of the story of the mockup, by its name. */
fun bill(name: String): BillUi {
    val bill = KitFixture.Bills.first { it.name == name }
    return BillUi(
        id = id("bill $name"),
        ruleId = id(name),
        name = name,
        due = bill.due,
        amount = bill.amount.toDouble(),
        currency = KitFixture.Currency,
        icon = when (name) {
            "Iuran RT" -> R.drawable.kit_cat_house
            "Gym" -> R.drawable.kit_cat_barbell
            "Freelance" -> R.drawable.kit_cat_gaji
            else -> null
        },
        account = KitFixture.account(bill.account).name,
        every = when (name) {
            "Canva" -> KitInterval(1, KitUnit.Year)
            "Freelance" -> null
            else -> KitInterval(1, KitUnit.Month)
        },
        isIncome = bill.income,
    )
}

/** An amount with [keys] already pressed. */
@Composable
fun entry(
    value: Double,
    currency: String = KitFixture.Currency,
    allowsMinus: Boolean = false,
    keys: KitEntry.() -> Unit = {},
): KitEntry {
    val entry = rememberKitEntry(value = value, currency = currency, replaces = true, allowsMinus = allowsMinus)
    remember(entry) { entry.keys() }
    return entry
}

fun KitEntry.type(digits: String): Unit = digits.forEach {
    press(
        when (it) {
            ',' -> KitKey.Decimal
            '+', '×', '÷', '−', '(', ')' -> KitKey.Operator(it)
            else -> KitKey.Digits(it.toString())
        }
    )
}
