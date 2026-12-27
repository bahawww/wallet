package com.ivy.ui.kit.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** [selected] -1 = none, no marker. [enabled] false = on3 and no marker (Auto backup is off). [description] = name of the group for TalkBack. [cap] = the text is at most this percent of the page width (03). */
@Composable
fun Segmented(
    items: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    description: String? = null,
    cap: Float = 5f,
) {
    TODO("03 Segmented")
}
