package com.ivy.ui.kit.input

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.ivy.ui.R
import com.ivy.ui.kit.frame.KitLayer
import com.ivy.ui.kit.frame.KitLayerKind

/**
 * [isOptional] false: empty can't be saved. [isNote] = 4 to 8 lines, up to 500, also saved when it is closed.
 * [suggest] = QuickNames above the field, asked again for each text. [before] = left of the field, with what is typed now (icon of a goal).
 * [onSave] gets the text without spaces at the ends; the page then stops composing the sheet.
 */
@Composable
fun TextSheet(
    title: String,
    value: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
    placeholder: String = "",
    max: Int = 40,
    isOptional: Boolean = false,
    isNote: Boolean = false,
    suggest: ((text: String) -> List<String>)? = null,
    ok: String = stringResource(R.string.k3_common_save),
    isMissing: Boolean = false,
    action: @Composable RowScope.() -> Unit = {},
    before: (@Composable (text: String) -> Unit)? = null,
) {
    KitLayer(KitLayerKind.Sheet, onDismiss) { TODO("04 TextSheet") }
}

/** From edge to edge, fixed height 52. */
@Composable
fun QuickNames(names: List<String>, onPick: (String) -> Unit, modifier: Modifier = Modifier) {
    TODO("04 QuickNames")
}

/** Name in a form: 64 high, tile and a field without a background, text w600, placeholder w500 on2. [onTile] = icon that can be changed. */
@Composable
fun NameRow(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    tile: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    max: Int = 40,
    isMissing: Boolean = false,
    onTile: (() -> Unit)? = null,
    onFocus: () -> Unit = {},
) {
    TODO("04 NameRow")
}

/** 46 high, r 23, sf. [hasIcon] = the glass at the left. The x comes with the first letter, unless [hasClear] is false. */
@Composable
fun SearchField(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    max: Int = 40,
    hasIcon: Boolean = true,
    hasClear: Boolean = true,
    onSearch: () -> Unit = {},
) {
    TODO("04 SearchField")
}
