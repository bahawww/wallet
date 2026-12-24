package com.ivy.legacy.ui.component

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ivy.base.legacy.Theme
import com.ivy.ui.R
import com.ivy.ui.component.GroupedSwitchItem
import com.ivy.ui.component.ShapedIcon

/** Light or dark as a connected button group, and below it whether dark means pure black. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ThemePicker(
    theme: Theme,
    amoledDark: Boolean,
    onSelect: (Theme) -> Unit,
    onAmoledDarkChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selected = theme.inEffect(systemDark = isSystemInDarkTheme())
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
        ) {
            ThemeButton(
                label = R.string.light_mode,
                icon = R.drawable.home_more_menu_light_mode,
                checked = selected == Theme.LIGHT,
                leading = true,
                onClick = { onSelect(Theme.LIGHT) },
                modifier = Modifier.weight(1f),
            )
            ThemeButton(
                label = R.string.dark_mode,
                icon = R.drawable.home_more_menu_dark_mode,
                checked = selected == Theme.DARK,
                leading = false,
                onClick = { onSelect(Theme.DARK) },
                modifier = Modifier.weight(1f),
            )
        }
        GroupedSwitchItem(
            index = 0,
            count = 1,
            checked = amoledDark,
            onCheckedChange = onAmoledDarkChange,
            leading = { ShapedIcon(R.drawable.home_more_menu_amoled_dark_mode) },
            supporting = { Text(text = stringResource(R.string.use_amoled_dark_mode_description)) },
        ) {
            Text(
                text = stringResource(R.string.use_amoled_dark_mode),
                style = MaterialTheme.typography.bodyLargeEmphasized
            )
        }
    }
}

/** Who never picked a theme follows the system, and sees the choice that is in effect. */
internal fun Theme.inEffect(systemDark: Boolean): Theme = when (this) {
    Theme.AUTO -> if (systemDark) Theme.DARK else Theme.LIGHT
    else -> this
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ThemeButton(
    label: Int,
    icon: Int,
    checked: Boolean,
    leading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ToggleButton(
        modifier = modifier
            .heightIn(min = 56.dp)
            .semantics { role = Role.RadioButton },
        checked = checked,
        onCheckedChange = { onClick() },
        shapes = if (leading) {
            ButtonGroupDefaults.connectedLeadingButtonShapes()
        } else {
            ButtonGroupDefaults.connectedTrailingButtonShapes()
        }
    ) {
        Icon(
            modifier = Modifier.size(ButtonDefaults.IconSize),
            painter = painterResource(icon),
            contentDescription = null
        )
        Spacer(Modifier.size(ButtonDefaults.IconSpacing))
        Text(text = stringResource(label))
    }
}
