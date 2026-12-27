package com.ivy.ui.kit.input

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.KitTime
import com.ivy.ui.kit.component.KitRow
import com.ivy.ui.kit.component.KitTile
import com.ivy.ui.kit.frame.KitSheet
import com.ivy.ui.kit.model.OptionUi

/** A tap calls [onPick]; the page then stops composing the sheet. [selected] -1 = none. [hasChecks] false = the options are actions (Lainnya). [below] = after the options. */
@Composable
fun ListSheet(
    title: String,
    options: List<OptionUi>,
    selected: Int,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
    hasChecks: Boolean = true,
    action: @Composable RowScope.() -> Unit = {},
    below: (@Composable ColumnScope.() -> Unit)? = null,
) {
    KitSheet(title = title, onDismiss = onDismiss, action = action) {
        options.forEachIndexed { index, option ->
            val isSelected = hasChecks && index == selected
            KitRow(
                title = option.title,
                modifier = if (hasChecks) {
                    Modifier.semantics {
                        role = Role.RadioButton
                        this.selected = isSelected
                    }
                } else {
                    Modifier
                },
                tile = option.tile?.let { tile -> { KitTile(tile) } },
                subtitle = option.subtitle,
                value = option.value,
                isValueQuiet = true,
                end = if (hasChecks) {
                    { CheckPlace(isSelected) }
                } else {
                    null
                },
                onClick = { onPick(index) },
            )
        }
        below?.invoke(this)
    }
}

/** ListSheet of actions with tiles and no check. */
@Composable
fun PickSheet(title: String, options: List<OptionUi>, onPick: (Int) -> Unit, onDismiss: () -> Unit): Unit =
    ListSheet(title, options, selected = -1, onPick = onPick, onDismiss = onDismiss, hasChecks = false)

/** The place of the check, kept also without one. */
@Composable
internal fun CheckPlace(isChecked: Boolean) {
    Box(Modifier.size(KitSize.Icon)) {
        if (isChecked) {
            Image(
                painter = painterResource(R.drawable.kit_check),
                contentDescription = null,
                modifier = Modifier.size(KitSize.Icon),
                colorFilter = ColorFilter.tint(Kit.colors.on),
            )
        }
    }
}

/** A hold takes 380 ms in [content], not what the phone says. */
@Composable
internal fun KitHoldTime(content: @Composable () -> Unit) {
    val system = LocalViewConfiguration.current
    val hold = remember(system) {
        object : ViewConfiguration by system {
            override val longPressTimeoutMillis: Long = KitTime.Hold
        }
    }
    CompositionLocalProvider(LocalViewConfiguration provides hold, content = content)
}
