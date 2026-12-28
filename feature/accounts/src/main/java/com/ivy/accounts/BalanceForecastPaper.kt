package com.ivy.accounts

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitSign
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.benda.PaperInk
import com.ivy.ui.kit.benda.paperPad
import com.ivy.ui.kit.frame.kitCurrencyName
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.frame.spokenMoney
import com.ivy.ui.kit.model.AccountUi

private val RowRoom = 34.dp
private val RowText = 16.dp
private val RowSpacing = (-.02).em

/**
 * The sum behind the big number. [monthBefore] null = this month. [toFill] = no balance is filled in:
 * the first row asks for one and what has to be paid stands only above.
 */
@Composable
internal fun ForecastPaper(
    forecast: ForecastMonth?,
    monthBefore: String?,
    baseCurrency: String,
    toFill: AccountUi?,
    onFill: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .paperPad(PaperInk.of(Kit.colors.isDark))
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        if (toFill != null) {
            FillRow(
                fillOf = stringResource(R.string.k3_account_fill, toFill.name),
                onClick = onFill,
            )
        } else {
            PaperRow(
                label = if (monthBefore == null) {
                    stringResource(R.string.k3_common_balance_now)
                } else {
                    stringResource(R.string.k3_forecast_end_of, monthBefore)
                },
                value = forecast?.let { money(it.before, baseCurrency) },
                baseCurrency = baseCurrency,
                hasLine = false,
            )
            PaperRow(
                label = stringResource(R.string.k3_common_to_pay),
                // Never "−0"
                value = forecast?.let { money(if (it.out > 0) -it.out else 0.0, baseCurrency) },
                baseCurrency = baseCurrency,
            )
        }
        PaperRow(
            label = stringResource(R.string.k3_forecast_incoming),
            value = forecast?.let {
                val sign = if (it.incoming > 0) KitSign.Both else KitSign.None
                money(it.incoming, baseCurrency, sign, isIncome = true)
            },
            baseCurrency = baseCurrency,
        )
    }
}

@Composable
private fun PaperRow(
    label: String,
    value: String?,
    baseCurrency: String,
    hasLine: Boolean = true,
) {
    val said = value?.let {
        val number = spokenMoney(it).replace("\u2212", "minus ")
        "$number ${kitCurrencyName(baseCurrency).lowercase(kitLocale())}"
    }
    val description = if (said == null) label else stringResource(R.string.k3_common_pair, label, said)
    Line(
        label = label,
        modifier = Modifier.clearAndSetSemantics { contentDescription = description },
        hasLine = hasLine,
    ) { end ->
        BasicText(
            text = value.orEmpty(),
            modifier = end,
            style = Kit.type.amount.copy(
                color = Kit.colors.on,
                letterSpacing = RowSpacing, // kit-ok: -.02em of saldo.md
                textAlign = TextAlign.End,
            ),
        )
    }
}

/** "Saldo sekarang, Isi". */
@Composable
private fun FillRow(fillOf: String, onClick: () -> Unit) {
    Line(
        label = stringResource(R.string.k3_common_balance_now),
        modifier = Modifier
            .clickable(onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = fillOf
                role = Role.Button
                onClick {
                    onClick()
                    true
                }
            },
        hasLine = false,
    ) { end ->
        Row(end, Arrangement.End, Alignment.CenterVertically) {
            BasicText(
                text = stringResource(R.string.k3_account_enter),
                modifier = Modifier.padding(end = 4.dp),
                style = Kit.type.amount.copy(color = Kit.colors.on, letterSpacing = RowSpacing), // kit-ok: saldo.md
            )
            Image(
                painter = painterResource(R.drawable.kit_down),
                contentDescription = null,
                modifier = Modifier.size(KitSize.IconGo),
                colorFilter = ColorFilter.tint(Kit.colors.on4),
            )
        }
    }
}

/** The value goes below the label, at the right, when both don't fit on one line. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Line(
    label: String,
    modifier: Modifier = Modifier,
    hasLine: Boolean = true,
    value: @Composable (Modifier) -> Unit,
) {
    val colors = Kit.colors
    // With the k of Kit.type, not with 16 sp, which Android does not scale evenly
    val text = RowText * LocalDensity.current.fontScale
    Box(
        modifier
            .fillMaxWidth()
            .drawBehind {
                if (hasLine) drawRect(colors.ln, size = Size(size.width, 1.dp.toPx()))
            }
            .heightIn(min = RowRoom + text)
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(KitSize.RowGap),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                text = label,
                style = Kit.type.body.copy(color = colors.on2, letterSpacing = RowSpacing), // kit-ok: saldo.md
            )
            value(Modifier.weight(1f))
        }
    }
}
