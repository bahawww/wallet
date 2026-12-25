package com.ivy.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ivy.design.system.FitAmountText
import com.ivy.design.system.bigNumber
import com.ivy.design.system.exactHeight
import com.ivy.design.system.growsLess
import com.ivy.design.system.numberLabel
import com.ivy.ui.R

/**
 * The number that the screen is about, always at the top and in the same place. A [currency] is only
 * for balances. With an [onClick] the whole header opens something.
 */
@Composable
fun NumberHeader(
    label: String,
    number: String,
    modifier: Modifier = Modifier,
    currency: String? = null,
    onClick: (() -> Unit)? = null,
) {
    NumberHeader(label = label, modifier = modifier, currency = currency, onClick = onClick) { style, place ->
        FitAmountText(modifier = place, text = number, style = style)
    }
}

/** A [NumberHeader] whose [number] is drawn by the caller, in the given style. */
@Composable
fun NumberHeader(
    label: String,
    modifier: Modifier = Modifier,
    currency: String? = null,
    onClick: (() -> Unit)? = null,
    style: TextStyle = MaterialTheme.typography.bigNumber,
    number: @Composable (TextStyle, Modifier) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .exactHeight(MaterialTheme.typography.numberLabel),
                text = label,
                style = MaterialTheme.typography.numberLabel,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (onClick != null) {
                Icon(
                    modifier = Modifier
                        .padding(start = 1.dp)
                        .size(18.dp),
                    painter = painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = colors.onSurfaceVariant
                )
            }
        }
        Row(Modifier.padding(top = 2.dp)) {
            val shownStyle = style.growsLess()
            number(
                shownStyle,
                Modifier
                    .weight(1f, fill = false)
                    .alignByBaseline()
                    .exactHeight(shownStyle)
            )
            currency?.let {
                Text(
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .alignByBaseline(),
                    text = it,
                    style = MaterialTheme.typography.titleMedium.growsLess(),
                    color = colors.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}
