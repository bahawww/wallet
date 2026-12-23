package com.ivy.wallet.ui.theme.wallet

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ivy.design.api.LocalTimeConverter
import com.ivy.design.api.LocalTimeFormatter
import com.ivy.design.api.LocalTimeProvider
import com.ivy.legacy.IvyWalletComponentPreview
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.ivyWalletCtx
import com.ivy.legacy.ui.component.pressScale
import com.ivy.ui.R
import java.time.Instant

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PeriodSelector(
    period: TimePeriod,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onShowChoosePeriodModal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (period.month != null) {
            PeriodArrow(
                icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.previous_period),
                onClick = onPreviousMonth
            )
        }

        FilledTonalButton(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
            onClick = onShowChoosePeriodModal,
            shapes = ButtonDefaults.shapes(),
            contentPadding = ButtonDefaults.ButtonWithIconContentPadding
        ) {
            Icon(
                modifier = Modifier.size(ButtonDefaults.IconSize),
                painter = painterResource(id = R.drawable.ic_calendar),
                contentDescription = null
            )

            Spacer(Modifier.width(ButtonDefaults.IconSpacing))

            PeriodLabel(period)
        }

        if (period.month != null) {
            PeriodArrow(
                icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = stringResource(R.string.next_period),
                onClick = onNextMonth
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PeriodArrow(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    IconButton(
        modifier = Modifier.pressScale(interactionSource),
        onClick = onClick,
        shapes = IconButtonDefaults.shapes(),
        interactionSource = interactionSource
    ) {
        Icon(imageVector = icon, contentDescription = contentDescription)
    }
}

/** The name of the period comes in from the side that the time moves to. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PeriodLabel(period: TimePeriod) {
    val startDayOfMonth = ivyWalletCtx().startDayOfMonth
    val timeConverter = LocalTimeConverter.current
    val timeProvider = LocalTimeProvider.current
    val timeFormatter = LocalTimeFormatter.current
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val forward = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1

    fun startOf(period: TimePeriod) =
        period.toRange(startDayOfMonth, timeConverter, timeProvider).from ?: Instant.MIN

    AnimatedContent(
        targetState = period,
        transitionSpec = {
            val direction =
                if (startOf(targetState) < startOf(initialState)) -forward else forward
            (slideInHorizontally(spatial) { direction * it / 2 } + fadeIn(effects)) togetherWith
                (slideOutHorizontally(spatial) { -direction * it / 2 } + fadeOut(effects))
        },
        contentAlignment = Alignment.Center,
        label = "period"
    ) { shown ->
        Text(
            text = shown.toDisplayShort(
                startDateOfMonth = startDayOfMonth,
                timeConverter = timeConverter,
                timeProvider = timeProvider,
                timeFormatter = timeFormatter,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Preview
@Composable
private fun Preview() {
    IvyWalletComponentPreview {
        PeriodSelector(
            period = TimePeriod.currentMonth(
                startDayOfMonth = 1
            ), // preview
            onPreviousMonth = { },
            onNextMonth = { },
            onShowChoosePeriodModal = {}
        )
    }
}
