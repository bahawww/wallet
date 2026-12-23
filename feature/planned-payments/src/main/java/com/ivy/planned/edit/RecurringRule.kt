package com.ivy.planned.edit

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.ivy.data.model.IntervalType
import com.ivy.design.api.LocalTimeFormatter
import com.ivy.legacy.forDisplay
import com.ivy.legacy.ui.component.edit.DetailRow
import com.ivy.ui.R
import com.ivy.ui.time.TimeFormatter
import java.time.LocalDateTime

/** When the payment is due. Without a [startDate] the row invites to set it. */
@Composable
internal fun RecurringRuleRow(
    index: Int,
    count: Int,
    startDate: LocalDateTime?,
    intervalN: Int?,
    intervalType: IntervalType?,
    oneTime: Boolean,
    onClick: () -> Unit,
) {
    val date = startDate?.let {
        with(LocalTimeFormatter.current) {
            it.format(TimeFormatter.Style.DateOnly(includeWeekDay = true))
        }
    }
    val isRepeating = !oneTime && intervalN != null && intervalType != null
    DetailRow(
        index = index,
        count = count,
        icon = R.drawable.ic_planned_payments,
        text = when {
            date == null -> null
            isRepeating -> stringResource(
                R.string.planned_repeats_every,
                intervalN,
                intervalType.forDisplay(intervalN)
            )

            else -> stringResource(R.string.planned_for_date, date)
        },
        supporting = date?.takeIf { isRepeating }
            ?.let { stringResource(R.string.planned_starts_date, it) },
        placeholder = stringResource(R.string.add_planned_date_payment),
        onClick = onClick
    )
}

fun hasRecurringRule(
    startDate: LocalDateTime?,
    intervalN: Int?,
    intervalType: IntervalType?,
    oneTime: Boolean,
): Boolean {
    return startDate != null &&
        ((intervalN != null && intervalType != null) || oneTime)
}
