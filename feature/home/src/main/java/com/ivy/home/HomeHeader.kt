package com.ivy.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ivy.design.api.LocalTimeConverter
import com.ivy.design.api.LocalTimeFormatter
import com.ivy.design.api.LocalTimeProvider
import com.ivy.design.system.AnimatedAmountText
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.ivyWalletCtx
import com.ivy.legacy.utils.clickableNoIndication
import com.ivy.legacy.utils.horizontalSwipeListener
import com.ivy.legacy.utils.rememberInteractionSource
import com.ivy.legacy.utils.rememberSwipeListenerState
import com.ivy.ui.R
import com.ivy.ui.motion.ContainerKeys
import com.ivy.ui.motion.containerTransform

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun HomeHeader(
    expanded: Boolean,
    name: String,
    period: TimePeriod,
    currency: String,
    balance: Double,
    hideBalance: Boolean,
    onShowMonthModal: () -> Unit,
    onBalanceClick: () -> Unit,
    onHiddenBalanceClick: () -> Unit,
    onSelectNextMonth: () -> Unit,
    onSelectPreviousMonth: () -> Unit,
    onSearch: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(start = 24.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedContent(
            modifier = Modifier.weight(1f),
            targetState = expanded,
            transitionSpec = {
                // Swaps the text in place. A slide here looks like a layout shift at the end of a scroll.
                fadeIn(tween(FadeInMillis, delayMillis = FadeOutMillis))
                    .togetherWith(fadeOut(tween(FadeOutMillis)))
                    .using(null)
            },
            contentAlignment = Alignment.CenterStart,
            label = "Greeting or balance"
        ) { showGreeting ->
            if (showGreeting) {
                Text(
                    modifier = Modifier.testTag("home_greeting_text"),
                    text = if (name.isNotBlank()) {
                        stringResource(R.string.hi_name, name)
                    } else {
                        stringResource(R.string.hi)
                    },
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 1,
                )
            } else {
                AnimatedAmountText(
                    modifier = Modifier.clickableNoIndication(rememberInteractionSource()) {
                        if (hideBalance) onHiddenBalanceClick() else onBalanceClick()
                    },
                    amount = balance,
                    format = { amountText(it, currency) },
                    hidden = "**** $currency".takeIf { hideBalance },
                    style = MaterialTheme.typography.displaySmall.copy(fontSize = 22.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        PeriodButton(
            period = period,
            onClick = onShowMonthModal,
            onSelectNextMonth = onSelectNextMonth,
            onSelectPreviousMonth = onSelectPreviousMonth
        )

        IconButton(
            modifier = Modifier.containerTransform(ContainerKeys.Search, CircleShape),
            shapes = IconButtonDefaults.shapes(),
            onClick = onSearch
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_search),
                contentDescription = stringResource(R.string.search_transactions)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PeriodButton(
    period: TimePeriod,
    onClick: () -> Unit,
    onSelectNextMonth: () -> Unit,
    onSelectPreviousMonth: () -> Unit,
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    FilledTonalButton(
        modifier = Modifier.horizontalSwipeListener(
            sensitivity = 75,
            state = rememberSwipeListenerState(),
            onSwipeLeft = onSelectNextMonth,
            onSwipeRight = onSelectPreviousMonth,
        ),
        shapes = ButtonDefaults.shapes(),
        contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
        onClick = onClick
    ) {
        Icon(
            modifier = Modifier.size(ButtonDefaults.IconSize),
            painter = painterResource(R.drawable.ic_calendar),
            contentDescription = null
        )
        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
        val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
        AnimatedContent(
            targetState = period,
            transitionSpec = {
                // A later month comes in from the end, an earlier one from the start
                val from = initialState.monthIndex()
                val to = targetState.monthIndex()
                val direction = if (from == null || to == null) 0 else to.compareTo(from)
                val sign = if (rtl) -direction else direction
                (slideInHorizontally(spatial) { sign * it / 2 } + fadeIn(effects))
                    .togetherWith(slideOutHorizontally(spatial) { -sign * it / 2 } + fadeOut(effects))
            },
            label = "Period"
        ) { shown ->
            Text(
                text = shown.toDisplayShort(
                    startDateOfMonth = ivyWalletCtx().startDayOfMonth,
                    timeConverter = LocalTimeConverter.current,
                    timeProvider = LocalTimeProvider.current,
                    timeFormatter = LocalTimeFormatter.current,
                )
            )
        }
    }
}

private const val FadeOutMillis = 80
private const val FadeInMillis = 180
private const val MonthsInYear = 12

private fun TimePeriod.monthIndex(): Int? = month?.let { (year ?: 0) * MonthsInYear + it.monthValue }
