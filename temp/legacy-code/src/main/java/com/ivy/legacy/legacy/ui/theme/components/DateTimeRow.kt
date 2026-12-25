package com.ivy.legacy.legacy.ui.theme.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ivy.design.api.LocalTimeFormatter
import com.ivy.legacy.utils.formatNicely
import com.ivy.ui.R
import com.ivy.ui.component.NeutralButton
import java.time.LocalDateTime

@Composable
fun DateTimeRow(
    dateTime: LocalDateTime,
    onEditDate: () -> Unit,
    onEditTime: () -> Unit,
    modifier: Modifier = Modifier
) {
    val timeFormatter = LocalTimeFormatter.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NeutralButton(
            // The date is the longer one, and it has an icon
            modifier = Modifier.weight(DateWeight),
            text = dateTime.formatNicely(),
            icon = R.drawable.ic_calendar_line,
            onClick = onEditDate
        )
        NeutralButton(
            modifier = Modifier.weight(1f),
            text = with(timeFormatter) { dateTime.toLocalTime().format() },
            onClick = onEditTime
        )
    }
}

private const val DateWeight = 1.7f
