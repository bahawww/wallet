package com.ivy.ui.kit.input

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import com.ivy.ui.R
import com.ivy.ui.kit.frame.KitLayer
import com.ivy.ui.kit.frame.KitLayerKind
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** [date] null = nothing chosen, the month of today. [min] and [max] are allowed days. [isMonths] = open on the 12 months. */
@Composable
fun DateSheet(
    title: String,
    date: LocalDate?,
    onSave: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
    min: LocalDate? = null,
    max: LocalDate? = null,
    isMonths: Boolean = false,
    action: @Composable RowScope.() -> Unit = {},
) {
    KitLayer(KitLayerKind.Sheet, onDismiss) { TODO("04 DateSheet") }
}

/** Follows 12 or 24 hours of the phone ([is24Hours] null). [isTyping] = open on the keys. */
@Composable
fun TimeSheet(
    title: String,
    time: LocalTime,
    onSave: (LocalTime) -> Unit,
    onDismiss: () -> Unit,
    max: LocalTime? = null,
    is24Hours: Boolean? = null,
    isTyping: Boolean = false,
) {
    KitLayer(KitLayerKind.Sheet, onDismiss) { TODO("04 TimeSheet") }
}

/** Opens TimeSheet in its own place. [max] null = now. */
@Composable
fun DateTimeSheet(
    dateTime: LocalDateTime,
    onSave: (LocalDateTime) -> Unit,
    onDismiss: () -> Unit,
    title: String = stringResource(R.string.k3_common_date),
    max: LocalDateTime? = null,
) {
    KitLayer(KitLayerKind.Sheet, onDismiss) { TODO("04 DateTimeSheet") }
}

/** One wheel of 5 x 44: hours, "1 to 99", "hari, minggu, bulan, tahun". The gray band behind all wheels belongs to the sheet. */
@Composable
fun KitWheel(
    items: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    width: Dp,
    modifier: Modifier = Modifier,
    onTapSelected: (() -> Unit)? = null
) {
    TODO("04 TimeSheet")
}
