package com.ivy.ui.kit.model

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable

/**
 * A number while it is typed: what Keypad presses and BigNumber shows. The app gets it from
 * `rememberKitEntry` (legacy.ui.kit, over AmountEntry), a snapshot uses [FixedEntry].
 */
@Stable
interface KitEntry {
    /** As it is shown: "28.000", "12," or "28.000 × (3 + 2". Empty = nothing typed. */
    val text: String

    /** Empty = 0. Null = a calculation without a result. */
    val value: Double?
    val currency: String

    /** The left key is the decimal separator and not 000. */
    val hasDecimals: Boolean
    val isCalculating: Boolean
    val isNegative: Boolean

    /** True from the first key on: from then Hide saldo no longer covers it. */
    val isTouched: Boolean

    fun press(key: KitKey)
    fun flipSign()

    /** Another number from outside: a template, a rate. With `replaces` the next digit starts a new number again. */
    fun set(value: Double)

    /** Opens the calculator or closes it with its result. False = no valid result, it stays open. */
    fun calculate(on: Boolean): Boolean
}

@Immutable
sealed interface KitKey {
    /** "7" or "000". */
    data class Digits(val text: String) : KitKey
    data object Decimal : KitKey
    data object Backspace : KitKey

    /** Hold on backspace, C of the calculator. */
    data object Clear : KitKey

    /** One of `÷ × − + ( )`. */
    data class Operator(val sign: Char) : KitKey
    data object Equals : KitKey
}

/** For snapshots and previews. Keys do nothing. */
class FixedEntry(
    override val text: String = "",
    override val value: Double? = 0.0,
    override val currency: String = "IDR",
    override val hasDecimals: Boolean = false,
    override val isCalculating: Boolean = false,
    override val isNegative: Boolean = false,
    override val isTouched: Boolean = true,
) : KitEntry {
    override fun press(key: KitKey): Unit = Unit
    override fun flipSign(): Unit = Unit
    override fun set(value: Double): Unit = Unit
    override fun calculate(on: Boolean): Boolean = true
}
