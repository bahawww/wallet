@file:Suppress("CompositionLocalAllowlist")

package com.ivy.ui.kit.frame

import android.annotation.SuppressLint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.ivy.ui.R
import com.ivy.ui.kit.KitSign
import com.ivy.ui.kit.kitAmount
import java.util.Currency
import java.util.Locale

/** What stands for an amount while Hide saldo is on. */
const val HiddenDots = "••••••"

@SuppressLint("ComposeCompositionLocalUsage")
val LocalAmountsHidden = staticCompositionLocalOf { false }

/** "Hide pemasukan" of Setting. */
@SuppressLint("ComposeCompositionLocalUsage")
val LocalIncomeHidden = staticCompositionLocalOf { false }

@SuppressLint("ComposeCompositionLocalUsage")
val LocalBaseCurrency = staticCompositionLocalOf { "IDR" }

@Composable
@ReadOnlyComposable
fun kitLocale(): Locale = LocalConfiguration.current.locales[0]

/**
 * Every amount of the app goes through here, or through BigNumber: "28.000", "−USD 2,99", or [HiddenDots]. The code stands
 * there only for another currency than the one of the app. [isIncome] = also hidden by Hide pemasukan.
 */
@Suppress("ReturnCount")
@Composable
@ReadOnlyComposable
fun money(
    value: Double,
    currency: String = LocalBaseCurrency.current,
    sign: KitSign = KitSign.Minus,
    isIncome: Boolean = false,
): String {
    if (LocalAmountsHidden.current || isIncome && LocalIncomeHidden.current) return HiddenDots
    val amount = kitAmount(value, currency, kitLocale(), sign)
    if (currency == LocalBaseCurrency.current) return amount
    val digits = amount.trimStart('+', '\u2212')
    return amount.dropLast(digits.length) + "$currency $digits"
}

/** "Dolar AS": the ten popular ones from `k3_input_currency_*`, others from the phone, an unknown code stays the code. */
@Composable
fun kitCurrencyName(code: String): String {
    val popular = PopularNames[code]
    if (popular != null) return stringResource(popular)
    val locale = kitLocale()
    return remember(
        code,
        locale
    ) { runCatching { Currency.getInstance(code).getDisplayName(locale) }.getOrDefault(code) }
}

private val PopularNames = mapOf(
    "IDR" to R.string.k3_input_currency_idr,
    "USD" to R.string.k3_input_currency_usd,
    "SGD" to R.string.k3_input_currency_sgd,
    "MYR" to R.string.k3_input_currency_myr,
    "EUR" to R.string.k3_input_currency_eur,
    "JPY" to R.string.k3_input_currency_jpy,
    "SAR" to R.string.k3_input_currency_sar,
    "AUD" to R.string.k3_input_currency_aud,
    "CNY" to R.string.k3_input_currency_cny,
    "GBP" to R.string.k3_input_currency_gbp,
)

/** The same text for TalkBack: the dots are read as "disembunyikan". The kit does it for its own texts. */
@Composable
@ReadOnlyComposable
fun spokenMoney(text: String): String = text.replace(HiddenDots, stringResource(R.string.k3_common_hidden))
