package com.ivy.accounts

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.component.KitRow
import com.ivy.ui.kit.frame.KitSheet
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.money
import kotlinx.collections.immutable.ImmutableList

/** How far below the top of the list the selected month stands when the sheet opens. */
private val SelectedBelow = 120.dp
private val RowRoom = 36.dp
private val RowText = 18.dp

/** Every month with what is left at its end. */
@Composable
internal fun MonthSheet(
    months: ImmutableList<ForecastMonth>,
    isNothingFilled: Boolean,
    baseCurrency: String,
    selected: Int,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    KitSheet(
        title = stringResource(R.string.k3_common_month),
        onDismiss = onDismiss,
        scrolls = false,
    ) {
        val below = with(LocalDensity.current) { SelectedBelow.roundToPx() }
        val text = RowText * LocalDensity.current.fontScale
        val locale = kitLocale()
        LazyColumn(state = rememberLazyListState(selected, -below)) {
            itemsIndexed(months) { index, month ->
                val isSelected = index == selected
                KitRow(
                    title = monthTitle(month.month, index, locale),
                    modifier = Modifier.semantics {
                        role = Role.RadioButton
                        this.selected = isSelected
                    },
                    value = money(month.shown(isNothingFilled), baseCurrency),
                    minHeight = RowRoom + text,
                    end = { Check(isSelected) },
                    onClick = { onPick(index) },
                )
            }
        }
    }
}

/** The place of the check, kept also without one. */
@Composable
private fun Check(isChecked: Boolean) {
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
