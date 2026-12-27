package com.ivy.ui.kit.component

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import com.ivy.ui.kit.KitSize

/** Main = pri, Alt = sf, Popup = the gray one of a popup or a pair in a sheet (on 7%), Plain = only text (Batal below HoldConfirm). */
enum class KitButtonKind { Main, Alt, Popup, Plain }

@Composable
fun KitButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: KitButtonKind = KitButtonKind.Main,
    height: Dp = KitSize.Button,
    enabled: Boolean = true,
) {
    TODO("03 KitButton")
}

/** Two of the same width, gap 8, the main one at the right. */
@Composable
fun KitButtonPair(
    left: String,
    onLeft: () -> Unit,
    right: String,
    onRight: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    TODO("03 KitButton")
}

/** Small = 36 on a page. Big = 44, 15 sp: names, shortcuts, tags. Choice = 44, side 17, 14,5 sp: Filter, Awal bulan. */
enum class KitPillSize { Small, Big, Choice }

/** [icon] before the text, [endIcon] after it (x of a filter, arrow). [isToggle]: read as a checkbox. [color] other than sf: `sel` on paper. [name] = other text for TalkBack.
 * [side] = other padding at both sides: 11 on the paper of Tren. [others] = the other texts this pill can show (sort of Langganan): it is always as wide as
 * the longest one, the text at the start, [endIcon] at the end. */
@Composable
fun KitPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: KitPillSize = KitPillSize.Small,
    @DrawableRes icon: Int? = null,
    @DrawableRes endIcon: Int? = null,
    color: Color? = null,
    minWidth: Dp = Dp.Unspecified,
    selected: Boolean = false,
    isToggle: Boolean = false,
    enabled: Boolean = true,
    name: String? = null,
    side: Dp = Dp.Unspecified,
    others: List<String> = emptyList(),
) {
    TODO("03 KitPill")
}
