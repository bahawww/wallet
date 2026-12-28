package com.ivy.ui.kit.filter

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.component.KitPill
import com.ivy.ui.kit.frame.kitBleed

private val ChipRow = 44.dp
private val ChipGap = 8.dp
private val Closer = 8.dp

/** One chip below the number. [key] says to the ViewModel what goes when the chip is tapped. */
@Immutable
class FilterChip(val text: String, val key: Any)

/** Row 44 from edge to edge, 8 closer to the number, pills with an x. Empty = nothing. For Kategori, Tren and Laporan. */
@Composable
fun FilterChips(chips: List<FilterChip>, onRemove: (FilterChip) -> Unit, modifier: Modifier = Modifier) {
    if (chips.isEmpty()) return
    BoxWithConstraints(
        modifier
            .kitBleed()
            .layout { measurable, constraints ->
                val up = Closer.roundToPx()
                val placeable = measurable.measure(constraints)
                layout(placeable.width, placeable.height - up) { placeable.place(0, -up) }
            }
    ) {
        // In the middle while they fit, from the left edge and scrolling when they don't
        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .widthIn(min = maxWidth)
                .heightIn(min = ChipRow)
                .padding(horizontal = KitSize.Side),
            horizontalArrangement = Arrangement.spacedBy(ChipGap, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            chips.forEach { chip ->
                KitPill(
                    text = chip.text,
                    onClick = { onRemove(chip) },
                    endIcon = R.drawable.kit_x,
                    name = stringResource(R.string.k3_filter_remove_word_a11y, chip.text),
                )
            }
        }
    }
}

/** What feature/analysis gives to Kategori and to Tren. The sheets and the popup stay in feature/analysis. */
@Immutable
class InsightActions(
    val chips: List<FilterChip> = emptyList(),
    val onRemoveChip: (FilterChip) -> Unit = {},
    val onFilter: () -> Unit = {},
    val onExport: () -> Unit = {},
)
