package com.ivy.accounts

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.toArgb
import com.ivy.domain.money.currencyDecimals
import com.ivy.ui.R
import com.ivy.ui.kit.KitCardColor
import com.ivy.ui.kit.KitCardColors
import com.ivy.ui.kit.kitBankOf
import com.ivy.ui.kit.kitCardColor
import com.ivy.ui.kit.kitIconOf
import java.math.RoundingMode
import java.util.UUID

/** The longest name, and the part of it that a number after it leaves. */
internal const val NameMax = 20
private const val NameBase = 17

/** The indices of [KitCardColors]. */
private const val Red = 0
private const val Yellow = 1
private const val Green = 2
private const val Teal = 3
private const val Blue = 4
private const val Purple = 5
private const val Gray = 6
private const val Black = 7

/** A new account takes the first of them that no other one has. */
private val ColorsForNew = listOf(Purple, Green, Red, Black, Blue, Teal, Yellow, Gray)

private val Ewallets = setOf("GoPay", "OVO", "DANA", "ShopeePay")

/** It only decides the icon that an account starts with. */
internal enum class AccountType(val icon: String, @StringRes val label: Int) {
    Bank("kit_cat_bank", R.string.k3_accountedit_type_bank),
    Ewallet("kit_cat_dompet", R.string.k3_accountedit_type_ewallet),
    Cash("kit_cat_koin", R.string.k3_common_cash),
    Savings("kit_cat_tabungan", R.string.k3_accountedit_type_savings),
    Credit("kit_cat_credit_card", R.string.k3_accountedit_type_credit),
}

/** An account as the form of "Edit akun" got it. */
@Suppress("DataClassTypedIDs") // the ids of the pages
@Immutable
internal data class StoredAccount(
    val id: UUID,
    val name: String,
    val color: Int,
    val icon: String?,
    val currency: String,
    /** Null: the user did not give it yet. */
    val balance: Double?,
    val isInTotal: Boolean,
    /** The type that was saved beside an icon of its own. */
    val savedType: AccountType?,
)

/** What stands in the form. */
@Immutable
internal data class AccountForm(
    val name: String,
    /** The color that the user picked, an index of [KitCardColors]. */
    val picked: Int?,
    /** The name was a brand once: without it the card does not go back to where it started. */
    val wasBranded: Boolean,
    val pickedIcon: String?,
    val pickedType: AccountType?,
    val currency: String,
    val balance: Double?,
    val isBalanceTyped: Boolean,
    val isInTotal: Boolean,
    /** Saved custom name/color/type before a bank template pill was chosen, so tapping it again goes back. */
    val previousName: String?,
    val previousPicked: Int?,
    val previousType: AccountType?,
)

/** What "Simpan" saves. */
@Immutable
internal data class AccountDraft(
    val name: String,
    /** The name was taken: a number was added. */
    val isRenamed: Boolean,
    val color: Int,
    val icon: String?,
    /** Set for an icon that does not tell the type. */
    val typeToKeep: AccountType?,
    val currency: String,
    val balance: Double?,
    val isInTotal: Boolean,
)

internal fun formOf(stored: StoredAccount?, baseCurrency: String): AccountForm = AccountForm(
    name = stored?.name.orEmpty(),
    picked = stored?.let { paletteIndex(it.color) },
    wasBranded = stored != null && kitBankOf(stored.name) != null,
    pickedIcon = null,
    pickedType = null,
    currency = stored?.currency ?: baseCurrency,
    balance = if (stored == null) 0.0 else stored.balance,
    isBalanceTyped = false,
    isInTotal = stored?.isInTotal ?: true,
    previousName = null,
    previousPicked = null,
    previousType = null,
)

/** True when "Kembali" would lose something. */
internal fun AccountForm.isChanged(start: AccountForm): Boolean =
    copy(
        wasBranded = start.wasBranded,
        isBalanceTyped = start.isBalanceTyped,
        previousName = start.previousName,
        previousPicked = start.previousPicked,
        previousType = start.previousType,
    ) != start

private fun paletteIndex(color: Int): Int? =
    KitCardColors.indexOfFirst { it.card.toArgb() == color }.takeIf { it >= 0 }

/** A new brand brings its own color. */
internal fun AccountForm.named(new: String): AccountForm {
    val brand = kitBankOf(new)
    return copy(
        name = new.take(NameMax),
        picked = if (brand != null && brand != kitBankOf(name)) null else picked,
        wasBranded = wasBranded || brand != null,
    )
}

/**
 * Picks a bank template pill, or removes the template when the currently selected pill is tapped again.
 * Restores the previous non-brand name/color/type when returning from a template chosen in this session.
 */
internal fun AccountForm.toggleTemplate(template: String): AccountForm {
    val current = kitBankOf(name)
    val chosen = kitBankOf(template)
    if (current != null && chosen != null && current.name.equals(chosen.name, ignoreCase = true)) {
        return copy(
            name = previousName.orEmpty(),
            picked = if (previousName != null) previousPicked else Purple,
            wasBranded = previousName == null,
            pickedType = if (previousName != null) previousType else pickedType,
            previousName = null,
            previousPicked = null,
            previousType = null,
        )
    }
    return named(template).copy(
        previousName = if (current == null) name else previousName,
        previousPicked = if (current == null) picked else previousPicked,
        previousType = if (current == null) pickedType else previousType,
    )
}

/** A second tap on the color of a brand gives the brand its own color back. */
internal fun AccountForm.tapColor(index: Int): AccountForm =
    copy(picked = index.takeUnless { it == picked && kitBankOf(name) != null })

/** The color of the card. [others] are the other accounts, name and saved color. */
internal fun AccountForm.cardColor(
    stored: StoredAccount?,
    others: List<Pair<String, Int>>,
): KitCardColor {
    val brand = kitBankOf(name)
    return when {
        picked != null -> KitCardColors[picked]
        brand != null -> KitCardColor(brand.card, brand = true)
        wasBranded -> KitCardColors[Purple]
        stored != null -> kitCardColor(stored.name, stored.color)
        else -> {
            val used = others.map { (name, color) -> kitCardColor(name, color).card }
            KitCardColors[ColorsForNew.firstOrNull { KitCardColors[it].card !in used } ?: Purple]
        }
    }
}

/** The color with a ring around it, none for the color of a brand. */
internal fun ringOf(card: KitCardColor): Int? =
    if (card.brand) null else paletteIndex(card.card.toArgb())

/** What is saved: an old value stays when neither the color nor the brand was changed. */
internal fun AccountForm.savedColor(stored: StoredAccount?, others: List<Pair<String, Int>>): Int {
    val isUntouched = stored != null &&
        picked == paletteIndex(stored.color) &&
        kitBankOf(name) == kitBankOf(stored.name)
    return if (stored != null && isUntouched) {
        stored.color
    } else {
        cardColor(stored, others).card.toArgb()
    }
}

private fun typeOfIcon(icon: String?): AccountType? {
    val id = kitIconOf(icon)?.id
    return AccountType.entries.firstOrNull { it.icon == id }
}

private fun typeOfName(name: String): AccountType? = kitBankOf(name)?.let { bank ->
    when (bank.name) {
        in Ewallets -> AccountType.Ewallet
        "Tunai" -> AccountType.Cash
        else -> AccountType.Bank
    }
}

private fun typeOfStored(stored: StoredAccount): AccountType? =
    typeOfIcon(stored.icon) ?: stored.savedType ?: typeOfName(stored.name)

/** The chosen one, else it follows a brand that is typed, else what the account had. */
internal fun AccountForm.type(stored: StoredAccount?): AccountType {
    val named = typeOfName(name)
    return pickedType
        ?: named.takeIf { name != stored?.name }
        ?: stored?.let(::typeOfStored)
        ?: named
        ?: AccountType.Bank
}

/** The icon to save. An old one stays until another one is chosen. */
internal fun AccountForm.icon(stored: StoredAccount?): String? {
    val old = stored?.icon
    val isOwn = old != null && typeOfIcon(old) == null
    val isSameType = stored != null && type(stored) == (typeOfStored(stored) ?: AccountType.Bank)
    return pickedIcon ?: if (isOwn || isSameType) old else type(stored).icon
}

/** "BCA 2" when "BCA" is taken, whatever the case of the letters. */
internal fun uniqueName(name: String, others: List<String>): String {
    val taken = others.map { it.trim().lowercase() }.toSet()
    if (name.lowercase() !in taken) return name
    val base = name.take(NameBase).trimEnd()
    return generateSequence(2) { it + 1 }
        .map { "$base $it" }
        .first { it.lowercase() !in taken }
}

/**
 * [amount] of [from] in [to], null without a rate. [rates] is what one of the [base] currency is in
 * another one.
 */
internal fun exchanged(
    amount: Double,
    from: String,
    to: String,
    base: String,
    rates: Map<String, Double>,
): Double? {
    val rate = rateOf(from, to, base, rates)
    return rate?.let {
        (amount * it).toBigDecimal()
            .setScale(currencyDecimals(to), RoundingMode.HALF_UP)
            .toDouble()
    }
}

/** What one of [from] is in [to]. */
internal fun rateOf(from: String, to: String, base: String, rates: Map<String, Double>): Double? {
    fun ofBase(currency: String): Double? = if (currency == base) 1.0 else rates[currency]
    val old = ofBase(from)?.takeIf { it > 0 }
    val new = ofBase(to)?.takeIf { it > 0 }
    return if (old != null && new != null) new / old else null
}

/** The number follows the currency when it is that of an account that is there already. */
internal fun AccountForm.inCurrency(
    new: String,
    stored: StoredAccount?,
    base: String,
    rates: Map<String, Double>,
): AccountForm {
    val isOld = stored != null && !isBalanceTyped
    val from = if (isOld) stored?.currency else currency
    val amount = if (isOld) stored?.balance else balance
    val converted = if (stored == null || amount == null || from == null) {
        amount
    } else if (from == new) {
        amount
    } else {
        exchanged(amount, from, new, base, rates) ?: amount
    }
    return copy(currency = new, balance = converted)
}

internal fun AccountForm.draft(
    stored: StoredAccount?,
    others: List<Pair<String, Int>>,
): AccountDraft {
    val typed = name.trim()
    val unique = if (typed == stored?.name) {
        typed
    } else {
        uniqueName(typed, others.map { it.first })
    }
    val saved = named(unique)
    val icon = saved.icon(stored)
    val type = saved.type(stored)
    val isOwnIcon = typeOfIcon(icon) == null
    return AccountDraft(
        name = unique,
        isRenamed = unique != typed,
        color = saved.savedColor(stored, others),
        icon = icon,
        typeToKeep = type.takeIf { isOwnIcon && (pickedIcon != null || pickedType != null) },
        currency = currency,
        balance = balance,
        isInTotal = isInTotal,
    )
}
