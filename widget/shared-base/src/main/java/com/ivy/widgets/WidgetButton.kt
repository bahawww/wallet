package com.ivy.widgets

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.height
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.unit.ColorProvider
import com.ivy.base.model.TransactionType
import com.ivy.domain.AppStarter
import com.ivy.widget.R
import kotlinx.collections.immutable.ImmutableList
import com.ivy.ui.R as UiR

/** Height of a button, and the side of a round one. A lower widget makes it lower. */
const val WidgetButtonHeight: Int = 48
const val WidgetButtonGap: Int = 8
private const val IconSide = 22
private val OnMain = Color(0xFF111112)

/** A tap without the ripple of the system. */
fun GlanceModifier.widgetClickable(action: Action): GlanceModifier =
    clickable(action, R.drawable.widget_no_ripple) // kit-ok: spec, an empty shape instead of the ripple

/** Opens a new entry. The activity starts directly: Android 15 may block it after a broadcast. */
fun newEntryAction(appStarter: AppStarter, type: TransactionType): Action =
    actionStartActivity(appStarter.addTransactionStartIntent(type))

fun entryLabel(type: TransactionType): Int = when (type) {
    TransactionType.INCOME -> UiR.string.k3_common_income
    TransactionType.EXPENSE -> UiR.string.k3_common_expense
    TransactionType.TRANSFER -> UiR.string.k3_common_transfer
}

@DrawableRes
private fun entryIcon(type: TransactionType): Int = when (type) {
    TransactionType.INCOME -> UiR.drawable.kit_in
    TransactionType.EXPENSE -> UiR.drawable.kit_out
    TransactionType.TRANSFER -> UiR.drawable.kit_transfer
}

/** The button of one type. The expense is the white one. */
@Composable
fun WidgetButton(
    type: TransactionType,
    action: Action,
    modifier: GlanceModifier = GlanceModifier,
) {
    val main = type == TransactionType.EXPENSE
    val label = LocalContext.current.getString(entryLabel(type))
    val shape = if (main) {
        R.drawable.widget_button_main // kit-ok: a shape, Glance rounds no corner below API 31
    } else {
        R.drawable.widget_button // kit-ok: a shape, Glance rounds no corner below API 31
    }
    Box(
        modifier = modifier
            .background(ImageProvider(shape))
            .widgetClickable(action)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            provider = ImageProvider(entryIcon(type)),
            contentDescription = null,
            modifier = GlanceModifier.size(IconSide.dp),
            colorFilter = ColorFilter.tint(ColorProvider(if (main) OnMain else Color.White)),
        )
    }
}

/** Buttons of equal width side by side. */
@Composable
fun WidgetButtonRow(
    types: ImmutableList<TransactionType>,
    height: Int,
    appStarter: AppStarter,
    modifier: GlanceModifier = GlanceModifier,
) {
    Row(modifier.height(height.dp)) {
        types.forEachIndexed { index, type ->
            if (index > 0) Spacer(GlanceModifier.width(WidgetButtonGap.dp))
            WidgetButton(
                type = type,
                action = newEntryAction(appStarter, type),
                modifier = GlanceModifier.defaultWeight().height(height.dp),
            )
        }
    }
}
