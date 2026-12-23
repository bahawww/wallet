package com.ivy.wallet.ui.theme.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.legacy.IvyWalletPreview

@Suppress("ParameterNaming")
@Composable
fun <T> WrapContentRow(
    modifier: Modifier = Modifier,
    items: List<T>,
    verticalMarginBetweenRows: Dp = 8.dp,
    horizontalMarginBetweenItems: Dp = 8.dp,
    ItemContent: @Composable (item: T) -> Unit
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(horizontalMarginBetweenItems),
        verticalArrangement = Arrangement.spacedBy(verticalMarginBetweenRows)
    ) {
        items.forEach { item ->
            ItemContent(item)
        }
    }
}

@Preview
@Composable
private fun PreviewWrapContentRow() {
    IvyWalletPreview {
        WrapContentRow(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp),
            items = listOf("Todo", "Ivy", "Qredo", "Home", "Inspiration", "Business and marketing"),
            verticalMarginBetweenRows = 8.dp
        ) { name ->
            FilterChip(
                selected = name == "Ivy",
                onClick = {},
                label = { Text(name) }
            )
        }
    }
}
