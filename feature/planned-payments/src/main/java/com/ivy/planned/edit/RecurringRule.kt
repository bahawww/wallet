package com.ivy.planned.edit

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.ivy.data.model.IntervalType
import com.ivy.legacy.forDisplay
import com.ivy.legacy.ui.component.edit.ValueRow
import com.ivy.ui.R
import com.ivy.ui.component.IconCircle
import java.time.LocalDateTime

/** How often the payment comes. Without a rule the row invites to set it. */
@Composable
internal fun RepeatsRow(
    index: Int,
    count: Int,
    hasRule: Boolean,
    intervalN: Int?,
    intervalType: IntervalType?,
    oneTime: Boolean,
    onClick: () -> Unit,
) {
    ValueRow(
        modifier = Modifier.testTag("planned_repeats"),
        index = index,
        count = count,
        label = stringResource(R.string.repeats),
        value = when {
            !hasRule -> null
            oneTime || intervalN == null || intervalType == null -> stringResource(R.string.one_time)
            intervalN == 1 -> stringResource(R.string.planned_every_one, intervalType.forDisplay(1))
            else -> stringResource(R.string.planned_every, intervalN, intervalType.forDisplay(intervalN))
        },
        onClick = onClick
    ) {
        IconCircle(R.drawable.ic_refresh)
    }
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
