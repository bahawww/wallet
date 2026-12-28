package com.ivy.widget.balance

import androidx.compose.ui.graphics.toArgb
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.ui.kit.kitAmount
import com.ivy.ui.kit.kitCardColor
import com.ivy.ui.kit.kitShort
import java.util.Locale
import kotlin.math.abs

/** The keys of 2.0 stay: a widget that was updated keeps its numbers until the next calculation. */
object PrefsKey {
    const val APP_LOCKED = "appLocked"
    const val BALANCE = "balance_v2"
    const val CURRENCY = "currency"
    const val INCOME = "income_v2"
    const val EXPENSE = "expense_v2"
    const val HIDE_BALANCE = "hideBalance"
    const val HIDE_INCOME = "hideIncome"
    const val CARDS = "cards"
    const val SETUP = "setup"
    const val NO_BALANCE = "noBalance"
}

internal data class BalanceState(
    /** True before the intro is done. */
    val isStart: Boolean,
    val isLocked: Boolean,
    val balance: Double,
    val currency: String,
    val income: Double,
    val expense: Double,
    val hideBalance: Boolean,
    val hideIncome: Boolean,
    /** Back to front, as they are drawn. */
    val cards: List<Int>,
    val unfilled: Boolean,
)

internal fun balanceState(prefs: Preferences): BalanceState {
    val setup = prefs[booleanPreferencesKey(PrefsKey.SETUP)]
    val balance = prefs[doublePreferencesKey(PrefsKey.BALANCE)]
    return BalanceState(
        // A widget of 2.0 has a balance and no "setup" yet
        isStart = setup == false || setup == null && balance == null,
        isLocked = prefs[booleanPreferencesKey(PrefsKey.APP_LOCKED)] == true,
        balance = balance ?: 0.0,
        currency = prefs[stringPreferencesKey(PrefsKey.CURRENCY)] ?: "USD",
        income = prefs[doublePreferencesKey(PrefsKey.INCOME)] ?: 0.0,
        expense = prefs[doublePreferencesKey(PrefsKey.EXPENSE)] ?: 0.0,
        hideBalance = prefs[booleanPreferencesKey(PrefsKey.HIDE_BALANCE)] == true,
        hideIncome = prefs[booleanPreferencesKey(PrefsKey.HIDE_INCOME)] == true,
        cards = cardsOf(prefs[stringPreferencesKey(PrefsKey.CARDS)].orEmpty()),
        unfilled = prefs[booleanPreferencesKey(PrefsKey.NO_BALANCE)] == true,
    )
}

private const val MaxCards = 4
private const val Hex = 16
private const val Rgb = 0xFFFFFF
private const val Opaque = 0xFF000000.toInt()

internal fun cardsText(colors: List<Int>): String =
    colors.joinToString(",") { "%06X".format(Locale.ROOT, it and Rgb) }

private fun cardsOf(text: String): List<Int> =
    text.split(",").mapNotNull { it.toIntOrNull(Hex) }.map { it or Opaque }

/**
 * The colors of the cards, back to front. [sorted] are all accounts, front first. Only accounts of
 * the total that have a rate, and so a balance, get a card.
 */
internal fun cardColors(sorted: List<Account>, balances: Set<AccountId>): List<Int> = sorted
    .filter { it.includeInBalance && it.id in balances }
    .take(MaxCards)
    .map { kitCardColor(it.name.value, it.color.value).card.toArgb() }
    .reversed()

private const val Billion = 1e9

/** A number of the widget: short from a billion on, so it stays readable. */
internal fun widgetMoney(value: Double, currency: String, locale: Locale): String =
    if (abs(value) >= Billion) {
        kitShort(value, currency, locale)
    } else {
        kitAmount(value, currency, locale)
    }

internal fun currencySymbol(currency: String): String = if (currency == "IDR") "Rp" else currency
