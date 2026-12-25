package com.ivy.transactions

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ivy.design.api.LocalTimeConverter
import com.ivy.design.api.LocalTimeFormatter
import com.ivy.design.api.LocalTimeProvider
import com.ivy.design.system.FitAmountText
import com.ivy.design.system.growsLess
import com.ivy.design.system.rowAmount
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.ivyWalletCtx
import com.ivy.legacy.utils.dateNowLocal
import com.ivy.ui.component.ChoiceChip
import com.ivy.ui.motion.movement
import java.time.Month
import java.time.format.TextStyle

/**
 * The [period] gives way to the [total] when the header is scrolled out of sight. Both have their
 * place from the start, so nothing in the bar moves. A list that follows no period has none.
 */
@Composable
internal fun PeriodOrTotal(
    period: TimePeriod?,
    total: String,
    isTotalShown: () -> Boolean,
    onPeriodClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val totalShown = isTotalShown()
    val shown = animateFloatAsState(
        targetValue = if (totalShown) 1f else 0f,
        animationSpec = movement(FadeMillis),
        label = "Total in the bar"
    )
    Box(modifier = modifier, contentAlignment = Alignment.CenterEnd) {
        period?.let {
            ChoiceChip(
                modifier = Modifier
                    .widthIn(max = 160.dp)
                    .graphicsLayer { alpha = 1f - shown.value }
                    .then(if (totalShown) Modifier.clearAndSetSemantics {} else Modifier),
                text = it.chipText(),
                onClick = { if (!totalShown) onPeriodClick() }
            )
        }
        FitAmountText(
            modifier = Modifier
                .widthIn(max = 132.dp)
                .graphicsLayer {
                    alpha = shown.value
                    translationY = (1f - shown.value) * 6.dp.toPx()
                }
                // The header has said it already
                .clearAndSetSemantics {},
            text = total,
            style = MaterialTheme.typography.rowAmount.copy(fontSize = 17.sp).growsLess()
        )
    }
}

/** A month of this year is short, because the chip shares the bar with a name. */
@Composable
private fun TimePeriod.chipText(): String {
    val startDay = ivyWalletCtx().startDayOfMonth
    val month = month
    val thisYear = dateNowLocal().year
    return if (month != null && startDay == 1 && (year ?: thisYear) == thisYear) {
        Month.of(month.monthValue)
            .getDisplayName(TextStyle.SHORT_STANDALONE, LocalConfiguration.current.locales[0])
    } else {
        toDisplayShort(
            startDateOfMonth = startDay,
            timeConverter = LocalTimeConverter.current,
            timeProvider = LocalTimeProvider.current,
            timeFormatter = LocalTimeFormatter.current
        )
    }
}

private const val FadeMillis = 200
