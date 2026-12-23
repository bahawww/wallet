package com.ivy.exchangerates.component

import com.ivy.legacy.utils.formatRate
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.ivy.design.system.tabularNumbers
import com.ivy.exchangerates.data.RateUi
import com.ivy.ui.component.GroupedListItem
import com.ivy.legacy.IvyWalletComponentPreview
import com.ivy.ui.R

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RateItem(
    index: Int,
    count: Int,
    rate: RateUi,
    onDelete: (() -> Unit)?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GroupedListItem(
        index = index,
        count = count,
        onClick = onClick,
        modifier = modifier,
        supporting = {
            Text(
                text = "1 ${rate.from} = ${rate.rate.formatRate()} ${rate.to}",
                style = MaterialTheme.typography.bodyMedium.tabularNumbers(),
            )
        },
        trailing = onDelete?.let {
            {
                IconButton(onClick = it, shapes = IconButtonDefaults.shapes()) {
                    Icon(
                        painter = painterResource(R.drawable.ic_delete),
                        contentDescription = stringResource(R.string.delete),
                    )
                }
            }
        },
    ) {
        Text(text = rate.to, style = MaterialTheme.typography.titleMediumEmphasized)
    }
}

@Preview
@Composable
private fun Preview() {
    IvyWalletComponentPreview {
        RateItem(
            index = 0,
            count = 1,
            rate = RateUi(
                from = "BGN",
                to = "EUR",
                rate = 1.95583
            ),
            onDelete = null,
            onClick = {}
        )
    }
}

@Preview
@Composable
private fun Preview_Delete() {
    IvyWalletComponentPreview {
        RateItem(
            index = 0,
            count = 1,
            rate = RateUi(
                from = "BGN",
                to = "EUR",
                rate = 1.95583
            ),
            onDelete = { },
            onClick = {}
        )
    }
}
