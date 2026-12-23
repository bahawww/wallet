package com.ivy.legacy.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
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

/** The four themes as one connected button group, with the name of the chosen one below. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ThemePicker(
    theme: Theme,
    onSelect: (Theme) -> Unit,
    modifier: Modifier = Modifier,
) {
    val options = listOf(
        Triple(Theme.AUTO, R.string.auto_mode, R.drawable.home_more_menu_auto_mode),
        Triple(Theme.LIGHT, R.string.light_mode, R.drawable.home_more_menu_light_mode),
        Triple(Theme.DARK, R.string.dark_mode, R.drawable.home_more_menu_dark_mode),
        Triple(
            Theme.AMOLED_DARK,
            R.string.amoled_mode,
            R.drawable.home_more_menu_amoled_dark_mode
        ),
    )
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
        ) {
            options.forEachIndexed { index, (option, label, icon) ->
                ToggleButton(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp)
                        .semantics { role = Role.RadioButton },
                    checked = option == theme,
                    onCheckedChange = { onSelect(option) },
                    shapes = when (index) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    }
                ) {
                    Icon(
                        modifier = Modifier.size(24.dp),
                        painter = painterResource(icon),
                        contentDescription = stringResource(label)
                    )
                }
            }
        }
        Text(
            modifier = Modifier.padding(horizontal = 16.dp),
            text = stringResource(options.first { it.first == theme }.second),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
