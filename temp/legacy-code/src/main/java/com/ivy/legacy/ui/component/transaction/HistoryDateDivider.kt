package com.ivy.legacy.ui.component.transaction

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.design.system.FitAmountText
import com.ivy.design.system.HiddenAmount
import com.ivy.design.system.LocalAmountsHidden
import com.ivy.legacy.IvyWalletComponentPreview
import com.ivy.legacy.utils.dateNowLocal
import com.ivy.legacy.utils.format
import com.ivy.ui.R
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs

/** The [total] of a day is only there when it says more than the rows below it. */
@Composable
fun HistoryDateDivider(
    date: LocalDate,
    baseCurrency: String,
    total: Double?,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.titleSmall
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 24.dp, top = 25.dp, end = 24.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            modifier = Modifier
                .weight(1f)
                .alignByBaseline()
                .semantics { heading() },
            text = dayName(date),
            style = style,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        total?.takeIf { it != 0.0 }?.let {
            val sign = if (it > 0) "+" else Minus
            FitAmountText(
                modifier = Modifier.alignByBaseline(),
                text = if (LocalAmountsHidden.current) HiddenAmount else sign + abs(it).format(baseCurrency),
                style = style.copy(fontWeight = FontWeight.Normal),
                color = colors.onSurfaceVariant
            )
        }
    }
}

/** Today, yesterday, or the day of the week and the date. */
@Composable
private fun dayName(date: LocalDate): String {
    val today = dateNowLocal()
    return when (date) {
        today -> stringResource(R.string.today)
        today.minusDays(1) -> stringResource(R.string.yesterday)
        today.plusDays(1) -> stringResource(R.string.tomorrow)
        else -> date.format(shortDate(weekday = true, year = date.year != today.year))
    }
}

/** A date in the order that the language uses. */
@Composable
fun shortDate(weekday: Boolean = false, year: Boolean = false): DateTimeFormatter {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale, weekday, year) {
        val parts = "${if (weekday) "EEEE" else ""}dMMM${if (year) "y" else ""}"
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, parts), locale)
    }
}

@Preview
@Composable
private fun Preview_Today() {
    IvyWalletComponentPreview {
        HistoryDateDivider(
            date = dateNowLocal(),
            baseCurrency = "BGN",
            total = 13.50 - 256.13
        )
    }
}

@Preview
@Composable
private fun Preview_Yesterday() {
    IvyWalletComponentPreview {
        HistoryDateDivider(
            date = dateNowLocal().minusDays(1),
            baseCurrency = "BGN",
            total = 13.50 - 256.13
        )
    }
}

@Preview
@Composable
private fun Preview_OneYear_Ago() {
    IvyWalletComponentPreview {
        HistoryDateDivider(
            date = dateNowLocal().minusYears(1),
            baseCurrency = "BGN",
            total = 13.50 - 256.13
        )
    }
}
