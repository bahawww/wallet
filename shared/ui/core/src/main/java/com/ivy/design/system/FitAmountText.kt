package com.ivy.design.system

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.sp

/** An amount on one line. The digits get smaller when a long amount does not fit. */
@Composable
fun FitAmountText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    textAlign: TextAlign? = null,
) {
    Text(
        modifier = modifier,
        text = text,
        style = style.tabularNumbers(),
        color = color,
        textAlign = textAlign,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(
            minFontSize = 10.sp,
            maxFontSize = style.fontSize,
            stepSize = 1.sp
        )
    )
}

@Preview
@Composable
private fun PreviewLongAmount() {
    IvyMaterial3Theme(isTrueBlack = false, dark = false) {
        FitAmountText(
            text = "3,000,000,000,000.00 IDR",
            style = MaterialTheme.typography.displaySmall
        )
    }
}
