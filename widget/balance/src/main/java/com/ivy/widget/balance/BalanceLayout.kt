package com.ivy.widget.balance

import kotlin.math.max
import kotlin.math.min

/** What the balance widget shows, by its size. All lengths are in dp. */
internal enum class BalanceShape {
    /** A low and narrow widget: the number only. */
    A,

    /** A low and wide widget: the number and round buttons. */
    B,

    /** A narrow wallet with the button of the expense. */
    C,

    /** A wallet with three buttons. */
    D,

    /** A wallet with the month above the buttons. */
    E,
}

/** [isStrip] has no wallet: a [BalanceShape.C] or [BalanceShape.D] that is too low for cards. */
internal data class BalanceLayout(
    val shape: BalanceShape,
    val isStrip: Boolean,
    val step: Float,
    val pocketTop: Float,
)

private const val LowBelow = 130
private const val NarrowBelow = 200
private const val MaxCards = 4
private const val MinStep = 6f
private const val MaxStep = 40f
private const val CardsFrom = 10f
private const val MinPocket = 8f

// Heights of the pocket: the fixed part, the part that grows with the number, and with the texts
private const val PocketFixed = 106f
private const val PocketC = 31.2f
private const val PocketD = 38.4f
private const val MonthFixed = 124f
private const val MonthNumber = 45.6f
private const val MonthLabel = 16.25f
private const val MonthValue = 21.25f
private const val UnfilledLabel = 2f

/** How much the number grows with the font of the phone: less than the texts. */
internal fun numberScale(fontScale: Float): Float = 1 + (fontScale - 1) * NumberShare

private const val NumberShare = .3f

/** [unfilled]: no account has a balance yet, a label stands below the number. */
internal fun balanceLayout(
    width: Float,
    height: Float,
    cards: Int,
    fontScale: Float,
    unfilled: Boolean,
): BalanceLayout {
    val narrow = width < NarrowBelow
    val kb = numberScale(fontScale)
    val count = min(cards, MaxCards)
    val needed = MinStep * max(count, 1)
    val month = MonthFixed + (MonthNumber + MonthValue) * kb + MonthLabel * fontScale
    val isMonth = !narrow && !unfilled && height - CardsFrom - month >= needed
    val isLow = height < LowBelow
    val shape = when {
        isLow && narrow -> BalanceShape.A
        isLow -> BalanceShape.B
        narrow -> BalanceShape.C
        isMonth -> BalanceShape.E
        else -> BalanceShape.D
    }
    val label = if (unfilled) MonthLabel * fontScale + UnfilledLabel else 0f
    val pocket = when (shape) {
        BalanceShape.E -> month
        BalanceShape.C -> PocketFixed + PocketC * kb + label
        else -> PocketFixed + PocketD * kb + label
    }
    val room = height - CardsFrom - pocket
    return if (isLow || room < needed) {
        BalanceLayout(shape, true, 0f, 0f)
    } else {
        val step = if (count == 0) 0f else min(MaxStep, room / count)
        BalanceLayout(shape, false, step, CardsFrom + max(count * step, MinPocket))
    }
}

private const val MinNumber = 14f

/** Size of the number: as large as [largest] while it fits in [room]. [widthAtOne] is its width at 1. */
internal fun numberSize(largest: Float, room: Float, widthAtOne: Float): Float =
    max(MinNumber, min(largest, room / widthAtOne))
