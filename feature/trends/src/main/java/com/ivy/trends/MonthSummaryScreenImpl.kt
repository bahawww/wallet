package com.ivy.trends

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight // kit-ok: w500 and w600 of layar/bulan
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ivy.navigation.MonthSummaryScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitCurve
import com.ivy.ui.kit.KitSign
import com.ivy.ui.kit.benda.PaperInk
import com.ivy.ui.kit.benda.paperPad
import com.ivy.ui.kit.benda.wireRings
import com.ivy.ui.kit.component.BigNumber
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalKitOverlay
import com.ivy.ui.kit.frame.Skeleton
import com.ivy.ui.kit.frame.SkeletonBox
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.frame.spokenMoney
import com.ivy.ui.kit.input.PeriodSheet
import com.ivy.ui.kit.input.periodName
import com.ivy.ui.kit.model.KitPeriod
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

private val NumberTop = 14.dp
private val NumberBottom = 28.dp
private val PaperTop = 10.dp
private val PaperWidth = 148.dp
private const val PaperRadius = 22f
private val RingSide = 2.dp
private const val Rings = 3
private val PaperPadTop = 22.dp
private val PaperPadBottom = 14.dp
private const val YearSize = 4
private const val YearSizePerScale = 10
private const val YearLine = 1.3f
private const val MonthSize = 58
private const val MonthLine = 76f
private const val MonthSpacing = -.06f
private val RowsTop = 38.dp
private val RowMin = 52.dp
private val RowPadding = 6.dp
private val RowGap = 12.dp
private val LoadingWidth = 64.dp
private val LoadingHeight = 11.dp
private const val FailedWidth = .52f
private const val FailedHeight = .075f
private const val FadeIn = 280
private const val FadeInDelay = 60
private const val FadeOut = 200

@Composable
fun MonthSummaryScreenImpl(screen: MonthSummaryScreen) {
    val model: MonthSummaryViewModel = screenScopedViewModel()
    val viewModel = remember(model, screen) { model.apply { open(screen) } }
    val navigation = navigation()
    MonthSummaryUi(
        state = viewModel.uiState(),
        onEvent = viewModel::onEvent,
        onBack = { navigation.back() },
    )
}

@Composable
internal fun MonthSummaryUi(
    state: MonthSummaryState,
    onEvent: (MonthSummaryEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isPickingPeriod by remember { mutableStateOf(false) }
    val shown = state.content as? MonthSummaryContent.Shown
    FailedToast(state.content == MonthSummaryContent.Failed) { onEvent(MonthSummaryEvent.Retry) }

    KitPage(
        bar = {
            KitBar(
                title = periodName(
                    KitPeriod.Month(state.month),
                    state.startDay,
                    kitNow().toLocalDate(),
                    kitLocale(),
                ),
                onBack = onBack,
                mini = shown?.let { money(it.summary.month.expense) },
                onTitle = {
                    onEvent(MonthSummaryEvent.LoadSpending(state.month.year))
                    isPickingPeriod = true
                },
                onSwipeTitle = { isNext ->
                    val other = state.month.plusMonths(if (isNext) 1L else -1L)
                    onEvent(MonthSummaryEvent.SelectPeriod(KitPeriod.Month(other)))
                },
            )
        },
        modifier = modifier,
    ) {
        item(key = "month") { MonthBody(state) }
    }

    if (isPickingPeriod) {
        PeriodSheet(
            period = KitPeriod.Month(state.month),
            startDay = state.startDay,
            onPick = {
                onEvent(MonthSummaryEvent.SelectPeriod(it))
                if (it !is KitPeriod.Month && !state.isPanel) onBack()
            },
            onDismiss = { isPickingPeriod = false },
            firstYear = state.firstYear,
            spending = state.monthlySpending,
            onYear = { onEvent(MonthSummaryEvent.LoadSpending(it)) },
        )
    }
}

@Composable
private fun FailedToast(isFailed: Boolean, onRetry: () -> Unit) {
    val retry by rememberUpdatedState(onRetry)
    val overlay = LocalKitOverlay.current
    val message = stringResource(R.string.k3_month_failed)
    val action = stringResource(R.string.k3_common_retry)
    if (isFailed) {
        LaunchedEffect(Unit) {
            overlay.show(KitToast(message, action, isError = true) { retry() })
        }
    }
}

/** Another month fades in over the one before, everything keeps its place. */
@Composable
private fun MonthBody(state: MonthSummaryState) {
    AnimatedContent(
        targetState = state.content,
        transitionSpec = {
            val enter = fadeIn(tween(FadeIn, FadeInDelay, KitCurve.Out)) // kit-ok: ease-out of layar/bulan
            val exit = fadeOut(tween(FadeOut, easing = KitCurve.Out)) // kit-ok: ease-out of layar/bulan
            enter togetherWith exit using null
        },
        contentKey = { (it as? MonthSummaryContent.Shown)?.summary?.month?.month },
        label = "month",
    ) { content ->
        val summary = (content as? MonthSummaryContent.Shown)?.summary
        val isFailed = content == MonthSummaryContent.Failed
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            BigNumber(
                value = summary?.month?.expense,
                label = stringResource(R.string.k3_common_expense),
                top = NumberTop,
                bottom = NumberBottom,
                isFailed = isFailed,
            )
            MonthPaper(summary?.month?.month ?: state.month, Modifier.padding(top = PaperTop))
            Spacer(Modifier.height(RowsTop))
            MonthRows(summary, summary?.month?.month ?: state.month, isFailed)
        }
    }
}

/** The name of the month on a small paper with rings. It does not follow the font size of the phone. */
@Composable
private fun MonthPaper(month: YearMonth, modifier: Modifier = Modifier) {
    val ink = PaperInk.of(Kit.colors.isDark)
    val locale = kitLocale()
    val year = Kit.type.style(
        YearSize + YearSizePerScale * Kit.type.k,
        1f,
        YearLine,
        FontWeight.Medium, // kit-ok: w500 of layar/bulan
        0f,
    )
    val name = Kit.type.style(
        MonthSize,
        1f,
        MonthLine / MonthSize,
        FontWeight.SemiBold, // kit-ok: w600 of layar/bulan
        MonthSpacing,
    )
    Column(
        modifier = modifier
            .width(PaperWidth)
            .paperPad(ink, radius = PaperRadius)
            .padding(horizontal = RingSide)
            .wireRings(Rings)
            .padding(top = PaperPadTop, bottom = PaperPadBottom)
            // The title says the month
            .clearAndSetSemantics { },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BasicText(month.year.toString(), style = year.copy(color = ink.on2))
        BasicText(
            text = DateTimeFormatter.ofPattern("LLL", locale).format(month),
            style = name.copy(color = ink.on),
            // Android puts half of the letter spacing on each side of a letter, the design all of it after
            modifier = Modifier.offset(x = (-MonthSpacing * MonthSize / 2).dp),
        )
    }
}

/** What a row says: null is still loading. */
private class MonthRow(val label: String, val value: String?, val spoken: String?)

@Composable
private fun MonthRows(summary: MonthSummary?, month: YearMonth, isFailed: Boolean) {
    val before = month.minusMonths(1).month.getDisplayName(TextStyle.FULL_STANDALONE, kitLocale())
    val none = stringResource(R.string.k3_month_none)
    val noneSpoken = stringResource(R.string.k3_month_none_a11y)
    val data = summary?.month

    fun row(label: String, value: String?, spoken: String? = value) = MonthRow(label, value, spoken)

    val change = summary?.change?.let { money(it, sign = KitSign.Both) }
    val income = data?.let { money(it.income, sign = KitSign.Both, isIncome = true) }
    val difference = data?.let {
        val value = it.income.toBigDecimal().subtract(it.expense.toBigDecimal()).toDouble()
        money(value, sign = KitSign.Both, isIncome = true)
    }
    val balance = data?.let { money(it.balance) }
    val isOver = summary?.isOver == true

    val rows = listOf(
        row(
            label = stringResource(R.string.k3_month_vs, before),
            value = change ?: none.takeIf { summary != null },
            spoken = change ?: noneSpoken,
        ),
        row(stringResource(R.string.k3_common_income), income),
        row(stringResource(R.string.k3_common_difference), difference),
        row(
            label = stringResource(
                if (isOver) R.string.k3_common_balance_month_end else R.string.k3_common_balance_now
            ),
            value = balance,
        ),
    )
    Column {
        rows.forEach { SummaryRow(it, isFailed) }
    }
}

/** The value goes to a line of its own when it does not fit beside the label. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SummaryRow(row: MonthRow, isFailed: Boolean) {
    val spoken = row.spoken?.takeUnless { isFailed }
    val said = if (spoken == null) {
        row.label
    } else {
        stringResource(R.string.k3_common_pair, row.label, spokenMoney(spoken))
    }
    val style = Kit.type.amount
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = RowMin)
            .padding(vertical = RowPadding)
            .clearAndSetSemantics { contentDescription = said },
        horizontalArrangement = Arrangement.spacedBy(RowGap),
        verticalArrangement = Arrangement.Center,
    ) {
        BasicText(row.label, style = Kit.type.body.copy(color = Kit.colors.on2))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            when {
                isFailed -> FailedValue()
                row.value == null -> Skeleton { SkeletonBox(LoadingWidth, LoadingHeight) }
                else -> BasicText(
                    text = row.value,
                    style = style.copy(color = Kit.colors.on, textAlign = TextAlign.End),
                )
            }
        }
    }
}

@Composable
private fun FailedValue() {
    val em = with(LocalDensity.current) { Kit.type.amount.fontSize.toDp() }
    Box(
        Modifier
            .size(em * FailedWidth, em * FailedHeight)
            .background(Kit.colors.on3, RoundedCornerShape(percent = 50))
    )
}
