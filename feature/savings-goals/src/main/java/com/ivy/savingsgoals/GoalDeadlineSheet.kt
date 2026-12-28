package com.ivy.savingsgoals

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight // kit-ok: for the styles below
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.frame.BarIcon
import com.ivy.ui.kit.frame.KitSheet
import com.ivy.ui.kit.frame.SheetLink
import com.ivy.ui.kit.frame.kitLocale
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.TextStyle as DateStyle

private const val MonthColumns = 4
private const val MonthSize = 16
private const val LineHeight = 1.3f
private const val MonthSpacing = -.015f
private const val MonthsInYear = 12
private val HeadHeight = 48.dp
private val HeadRaise = 3.dp
private val SheetEnd = 8.dp
private val ArrowOut = 12.dp
private val MonthHeight = 52.dp
private val MonthGap = 4.dp
private val ColumnGap = 6.dp
private val MonthShape = RoundedCornerShape(26.dp)

private val NoneBeforeSide = 8.dp

/** The month of the deadline. A tap saves and closes. [selected] null = no deadline. */
@Composable
internal fun DeadlineSheet(
    selected: YearMonth?,
    today: LocalDate,
    onPick: (YearMonth?) -> Unit,
    onDismiss: () -> Unit,
) {
    val range = deadlineRange(today)
    var year by rememberSaveable {
        mutableIntStateOf(selected?.takeIf { it in range }?.year ?: range.start.year)
    }
    KitSheet(
        title = stringResource(R.string.k3_goal_deadline),
        onDismiss = onDismiss,
        action = {
            SheetLink(
                text = stringResource(R.string.k3_common_none),
                onClick = { onPick(null) },
                modifier = Modifier.offset(x = -NoneBeforeSide),
                isStrong = selected == null,
            )
        },
    ) {
        YearHead(
            year = year,
            hasEarlier = year > range.start.year,
            hasLater = year < range.endInclusive.year,
            onYear = { year = it }
        )
        Column(
            modifier = Modifier.padding(bottom = SheetEnd),
            verticalArrangement = Arrangement.spacedBy(MonthGap),
        ) {
            List(MonthsInYear) { it + 1 }.chunked(MonthColumns).forEach { months ->
                Row(horizontalArrangement = Arrangement.spacedBy(ColumnGap)) {
                    months.forEach {
                        val month = YearMonth.of(year, it)
                        MonthCell(
                            month = month,
                            isPicked = month == selected && month in range,
                            isEnabled = month in range,
                            onClick = { onPick(month) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun YearHead(
    year: Int,
    hasEarlier: Boolean,
    hasLater: Boolean,
    onYear: (Int) -> Unit,
) {
    Row(
        Modifier
            .offset(y = -HeadRaise)
            .fillMaxWidth()
            .height(HeadHeight),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The arrows stand closer to the edges than the months
        Box(Modifier.offset(x = -ArrowOut)) {
            BarIcon(
                icon = R.drawable.kit_left,
                description = stringResource(R.string.k3_input_date_prev_year),
                onClick = { onYear(year - 1) },
                enabled = hasEarlier,
            )
        }
        BasicText(text = year.toString(), style = Kit.type.bar.copy(color = Kit.colors.on))
        Box(Modifier.offset(x = ArrowOut)) {
            BarIcon(
                icon = R.drawable.kit_right,
                description = stringResource(R.string.k3_input_date_next_year),
                onClick = { onYear(year + 1) },
                enabled = hasLater,
            )
        }
    }
}

@Composable
private fun MonthCell(
    month: YearMonth,
    isPicked: Boolean,
    isEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Kit.colors
    val spoken = fullMonthName(month)
    val color = when {
        isPicked -> colors.onpri
        isEnabled -> colors.on
        else -> colors.on3
    }
    val weight = if (isPicked) FontWeight.SemiBold else FontWeight.Medium // kit-ok: of the picked month
    val style = Kit.type.style(MonthSize, Kit.window.k, LineHeight, weight, MonthSpacing).copy(color = color)
    Box(
        modifier
            .height(MonthHeight)
            .background(if (isPicked) colors.pri else colors.pri.copy(alpha = 0f), MonthShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = isEnabled,
                onClick = onClick,
            )
            .clearAndSetSemantics {
                contentDescription = spoken
                selected = isPicked
                if (isEnabled) {
                    onClick {
                        onClick()
                        true
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = Month.of(month.monthValue).getDisplayName(DateStyle.SHORT, kitLocale()),
            style = style,
        )
    }
}
