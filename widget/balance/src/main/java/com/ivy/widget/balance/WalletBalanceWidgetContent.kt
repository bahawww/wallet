package com.ivy.widget.balance

import android.content.Context
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.text.TextPaint
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.ivy.base.model.TransactionType
import com.ivy.domain.AppStarter
import com.ivy.ui.kit.benda.WidgetLeather
import com.ivy.widgets.SkinWidget
import com.ivy.widgets.StripSkin
import com.ivy.widgets.WidgetButton
import com.ivy.widgets.WidgetButtonGap
import com.ivy.widgets.WidgetButtonHeight
import com.ivy.widgets.WidgetButtonRow
import com.ivy.widgets.WidgetSkin
import com.ivy.widgets.dpAsSp
import com.ivy.widgets.newEntryAction
import com.ivy.widgets.widgetClickable
import kotlinx.collections.immutable.persistentListOf
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import com.ivy.ui.R as UiR

private const val Hidden = "••••••"
private const val ClosedFrom = 150

private val Muted = Color(0xFFA9A9B0)
private val StartColor = Color(0xFFD6D6DA)

private const val LargestA = 26f
private const val LargestB = 30f
private const val LargestD = 32f
private const val LargestE = 38f
private const val VeryNarrowBelow = 150
private const val SideVeryNarrow = 18
private const val SideNarrow = 24
private const val NarrowBelow = 200
private const val SideD = 20
private const val StartB = 22
private const val EndB = 19
private const val RoomB = 45
private const val PerButtonB = 56
private const val TwoButtonsFrom = 300
private const val BoxOfNumber = 1.2f
private const val SymbolOfNumber = .5f
private const val SymbolGap = .14f
private const val SymbolDown = .05f

/** How far below its own top a text view draws the digits, more than the design does. */
private const val FontPadding = .2f
private const val StripGap = 12
private const val Edge = 16
private const val PocketPadding = 30
private const val PocketPaddingE = 32
private const val MonthGap = 14
private const val MonthSide = 24
private const val MonthSpace = 60
private const val LabelSize = 13f
private const val ValueSize = 17f
private const val MinText = 11f
private const val LabelBelowFrom = 60
private const val StartSize = 15f
private const val StartBottom = 20
private const val UnfilledRoom = 18.25f

private val AllTypes = persistentListOf(
    TransactionType.INCOME,
    TransactionType.EXPENSE,
    TransactionType.TRANSFER,
)

internal fun balanceSkin(state: BalanceState, size: DpSize, fontScale: Float): WidgetSkin {
    val height = size.height.value
    if (state.isStart || state.isLocked) {
        return if (height >= ClosedFrom) {
            WidgetSkin(WidgetLeather.Closed, emptyList(), 0f, 0f)
        } else {
            StripSkin
        }
    }
    val layout = balanceLayout(size.width.value, height, state.cards.size, fontScale, state.unfilled)
    return if (layout.isStrip) {
        StripSkin
    } else {
        WidgetSkin(WidgetLeather.Wallet, state.cards.map { Color(it) }, layout.pocketTop, layout.step)
    }
}

@Composable
internal fun WalletBalanceContent(state: BalanceState, appStarter: AppStarter, count: Int) {
    val context = LocalContext.current
    val size = LocalSize.current
    val fontScale = context.resources.configuration.fontScale
    val description = describe(context, state)
    SkinWidget(
        skin = balanceSkin(state, size, fontScale),
        count = count,
        modifier = GlanceModifier
            .widgetClickable(actionStartActivity(appStarter.defaultStartIntent()))
            .semantics { contentDescription = description },
    ) {
        if (state.isStart || state.isLocked) {
            Closed(state.isStart, size.height.value)
        } else {
            Balance(state, appStarter)
        }
    }
}

private fun describe(context: Context, state: BalanceState): String {
    val locale = context.resources.configuration.locales[0]
    val label = context.getString(
        if (state.unfilled) UiR.string.k3_common_expense else UiR.string.k3_common_total_balance
    )
    return when {
        state.isStart -> context.getString(UiR.string.k3_widget_open)
        state.isLocked -> context.getString(UiR.string.k3_widget_locked_open)
        state.hideBalance -> "$label, ${context.getString(UiR.string.k3_common_hidden)}"
        else -> "$label, ${currencySymbol(state.currency)} ${mainNumber(state, locale)}"
    }
}

/** An app that no one has filled yet shows what was spent this month. */
private fun mainNumber(state: BalanceState, locale: Locale): String = when {
    state.hideBalance -> Hidden
    state.unfilled -> widgetMoney(state.expense, state.currency, locale)
    else -> widgetMoney(state.balance, state.currency, locale)
}

@Composable
private fun Closed(isStart: Boolean, height: Float) {
    val context = LocalContext.current
    val closed = height >= ClosedFrom
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .padding(bottom = if (closed) StartBottom.dp else 0.dp),
        contentAlignment = if (closed) Alignment.BottomCenter else Alignment.Center,
    ) {
        Label(
            text = context.getString(
                if (isStart) UiR.string.k3_intro_start else UiR.string.k3_widget_locked
            ),
            sizeDp = StartSize * context.resources.configuration.fontScale,
            color = StartColor,
        )
    }
}

@Composable
private fun Balance(state: BalanceState, appStarter: AppStarter) {
    val context = LocalContext.current
    val size = LocalSize.current
    val width = size.width.value
    val height = size.height.value
    val fontScale = context.resources.configuration.fontScale
    val kb = numberScale(fontScale)
    val layout = balanceLayout(width, height, state.cards.size, fontScale, state.unfilled)
    val side = when {
        width >= NarrowBelow -> SideD
        width < VeryNarrowBelow -> SideVeryNarrow
        else -> SideNarrow
    }
    val buttons = min(WidgetButtonHeight, height.toInt())
    val showLabel = state.unfilled &&
        (layout.shape > BalanceShape.B || height >= LabelBelowFrom * fontScale)
    when (layout.shape) {
        BalanceShape.A -> Box(GlanceModifier.fillMaxSize(), Alignment.Center) {
            val lowSide = if (width < VeryNarrowBelow) SideVeryNarrow else SideNarrow
            Number(state, LargestA * kb, width - 2 * lowSide, showLabel)
        }

        BalanceShape.B -> Low(state, appStarter, showLabel)

        else -> {
            val largest = kb * when (layout.shape) {
                BalanceShape.C -> LargestA
                BalanceShape.D -> LargestD
                else -> LargestE
            }
            val room = width - 2 * side
            when {
                layout.isStrip -> Column(
                    modifier = GlanceModifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Number(state, largest, room, showLabel)
                    Spacer(GlanceModifier.height(StripGap.dp))
                    Buttons(layout.shape, buttons, appStarter)
                }

                else -> Pocket(
                    state = state,
                    layout = layout,
                    largest = largest,
                    number = { Number(state, largest, room, showLabel) },
                    appStarter = appStarter,
                )
            }
        }
    }
}

/** A low and wide widget: the number at the left, round buttons at the right. */
@Composable
private fun Low(state: BalanceState, appStarter: AppStarter, showLabel: Boolean) {
    val context = LocalContext.current
    val size = LocalSize.current
    val width = size.width.value
    val side = min(WidgetButtonHeight, size.height.value.toInt())
    val types = if (width >= TwoButtonsFrom) {
        persistentListOf(TransactionType.INCOME, TransactionType.EXPENSE)
    } else {
        persistentListOf(TransactionType.EXPENSE)
    }
    Row(
        modifier = GlanceModifier.fillMaxSize().padding(start = StartB.dp, end = EndB.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(GlanceModifier.defaultWeight(), Alignment.CenterStart) {
            Number(
                state = state,
                largest = LargestB * numberScale(context.resources.configuration.fontScale),
                room = width - RoomB - PerButtonB * types.size,
                showLabel = showLabel,
            )
        }
        types.forEachIndexed { index, type ->
            if (index > 0) Spacer(GlanceModifier.width(WidgetButtonGap.dp))
            WidgetButton(type, newEntryAction(appStarter, type), GlanceModifier.size(side.dp))
        }
    }
}

/**
 * What lies in the pocket of the wallet. The box of the number keeps its height, so nothing below
 * moves when a long number gets smaller.
 */
@Composable
private fun Pocket(
    state: BalanceState,
    layout: BalanceLayout,
    largest: Float,
    number: @Composable () -> Unit,
    appStarter: AppStarter,
) {
    val fontScale = LocalContext.current.resources.configuration.fontScale
    val isMonth = layout.shape == BalanceShape.E
    val lift = largest * FontPadding
    val top = layout.pocketTop + (if (isMonth) PocketPaddingE else PocketPadding) - lift
    val label = if (state.unfilled) UnfilledRoom * fontScale else 0f
    Column(GlanceModifier.fillMaxSize().padding(top = top.dp, bottom = Edge.dp)) {
        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height((largest * BoxOfNumber + lift + label).dp),
            contentAlignment = Alignment.TopCenter,
        ) { number() }
        if (isMonth) {
            Spacer(GlanceModifier.height(MonthGap.dp))
            Spacer(GlanceModifier.defaultWeight())
            Month(state)
        }
        Spacer(GlanceModifier.defaultWeight())
        Buttons(layout.shape, WidgetButtonHeight, appStarter)
    }
}

/** A narrow wallet has room for the expense only. */
@Composable
private fun Buttons(shape: BalanceShape, height: Int, appStarter: AppStarter) {
    val types = if (shape == BalanceShape.C) {
        persistentListOf(TransactionType.EXPENSE)
    } else {
        AllTypes
    }
    WidgetButtonRow(
        types = types,
        height = height,
        appStarter = appStarter,
        modifier = GlanceModifier.fillMaxWidth().padding(horizontal = Edge.dp),
    )
}

@Composable
private fun Month(state: BalanceState) {
    val context = LocalContext.current
    val locale = context.resources.configuration.locales[0]
    val room = (LocalSize.current.width.value - MonthSpace) / 2
    val income = if (state.hideBalance || state.hideIncome) {
        Hidden
    } else {
        widgetMoney(state.income, state.currency, locale)
    }
    val expense = if (state.hideBalance) {
        Hidden
    } else {
        widgetMoney(state.expense, state.currency, locale)
    }
    Row(GlanceModifier.fillMaxWidth().padding(horizontal = MonthSide.dp)) {
        MonthSide(context.getString(UiR.string.k3_common_income), income, room, Alignment.Start)
        Spacer(GlanceModifier.defaultWeight())
        MonthSide(context.getString(UiR.string.k3_common_expense), expense, room, Alignment.End)
    }
}

@Composable
private fun MonthSide(
    label: String,
    amount: String,
    room: Float,
    alignment: Alignment.Horizontal,
) {
    val fontScale = LocalContext.current.resources.configuration.fontScale
    Column(horizontalAlignment = alignment) {
        Label(label, fitted(LabelSize * fontScale, room, widthAtOne(label)), Muted)
        Label(
            amount,
            fitted(ValueSize * numberScale(fontScale), room, widthAtOne(amount)),
            Color.White,
        )
    }
}

private fun fitted(largest: Float, room: Float, widthAtOne: Float): Float =
    max(MinText, min(largest, room / widthAtOne))

@Composable
private fun Number(state: BalanceState, largest: Float, room: Float, showLabel: Boolean) {
    val context = LocalContext.current
    val resources = context.resources
    val symbol = currencySymbol(state.currency)
    val number = mainNumber(state, resources.configuration.locales[0])
    val widthAtOne = widthAtOne(number) + SymbolOfNumber * widthAtOne(symbol) + SymbolGap
    val size = numberSize(largest, room, widthAtOne)
    // Both tops of the capitals level, then the symbol a little lower
    val symbolTop = size * (capTop() * (1 - SymbolOfNumber) + SymbolDown)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            verticalAlignment = if (state.hideBalance) Alignment.CenterVertically else Alignment.Top
        ) {
            // Each in its own box: a row lines up the baselines of its texts
            Box(
                GlanceModifier.padding(top = if (state.hideBalance) 0.dp else symbolTop.dp)
            ) {
                Label(symbol, size * SymbolOfNumber, Muted)
            }
            Spacer(GlanceModifier.width((size * SymbolGap).dp))
            Box { Label(number, size, Color.White) }
        }
        if (showLabel) {
            Spacer(GlanceModifier.height(2.dp))
            Label(
                text = context.getString(UiR.string.k3_common_expense),
                sizeDp = LabelSize * resources.configuration.fontScale,
                color = Muted,
            )
        }
    }
}

/** A text in the font of the phone. [sizeDp] has the scale of that font already. */
@Composable
private fun Label(
    text: String,
    sizeDp: Float,
    color: Color,
) {
    val resources = LocalContext.current.resources
    Text(
        text = text,
        style = TextStyle(
            color = ColorProvider(color),
            fontSize = dpAsSp(sizeDp, resources.displayMetrics, resources.configuration.fontScale),
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Start,
        ),
        maxLines = 1,
    )
}

private const val MeasureSize = 100f

private fun measurePaint(): Paint = TextPaint().apply {
    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    textSize = MeasureSize
}

/** Width of [text] at a size of 1. */
private fun widthAtOne(text: String): Float = measurePaint().measureText(text) / MeasureSize

/** From the top of a text view to the top of its capitals, at a size of 1. */
private fun capTop(): Float {
    val paint = measurePaint()
    val capital = Rect()
    paint.getTextBounds("H", 0, 1, capital)
    return (-paint.fontMetrics.top - capital.height()) / MeasureSize
}
