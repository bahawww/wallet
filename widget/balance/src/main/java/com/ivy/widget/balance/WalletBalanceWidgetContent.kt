package com.ivy.widget.balance

import android.annotation.SuppressLint
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.RowScope
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.ivy.ui.R
import com.ivy.widget.R as WidgetR

/** The smallest widget shows the balance and the actions; a taller one adds the month. */
internal val CompactWidget = DpSize(240.dp, 120.dp)
internal val TallWidget = DpSize(240.dp, 200.dp)

@Composable
fun WalletBalanceWidgetContent(
    appLocked: Boolean,
    balance: String,
    currency: String,
    income: String,
    expense: String,
    onIncomeClick: Action,
    onExpenseClick: Action,
    onTransferClick: Action,
    onWidgetClick: Action,
) {
    val resources = LocalContext.current.resources
    val tall = LocalSize.current.height >= TallWidget.height
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(WidgetR.drawable.widget_hero_bg))
            .clickable(onWidgetClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = if (appLocked) Alignment.CenterHorizontally else Alignment.Start
    ) {
        if (appLocked) {
            Text(
                text = resources.getString(R.string.app_locked),
                style = onHeroStyle(20, textAlign = TextAlign.Center)
            )
        } else {
            if (tall) {
                Text(
                    modifier = GlanceModifier.padding(horizontal = 4.dp),
                    text = resources.getString(R.string.total_balance),
                    maxLines = 1,
                    style = onHeroStyle(14)
                )
            }
            Text(
                modifier = GlanceModifier.padding(horizontal = 4.dp),
                text = "$balance $currency",
                maxLines = 1,
                style = onHeroStyle(30, FontWeight.Bold)
            )
            Spacer(GlanceModifier.height(8.dp))
            if (tall) {
                Row(GlanceModifier.fillMaxWidth()) {
                    MonthTile(R.drawable.ic_income, R.string.income, "$income $currency")
                    Spacer(GlanceModifier.width(8.dp))
                    MonthTile(R.drawable.ic_expense, R.string.expense, "$expense $currency")
                }
                Spacer(GlanceModifier.height(8.dp))
            }
            Row(GlanceModifier.fillMaxWidth()) {
                ActionButton(R.drawable.ic_income, R.string.income, onIncomeClick)
                Spacer(GlanceModifier.width(8.dp))
                ActionButton(R.drawable.ic_expense, R.string.expense, onExpenseClick, main = true)
                Spacer(GlanceModifier.width(8.dp))
                ActionButton(R.drawable.ic_transfer, R.string.transfer, onTransferClick)
            }
        }
    }
}

private fun onHeroStyle(
    size: Int,
    weight: FontWeight = FontWeight.Normal,
    textAlign: TextAlign = TextAlign.Start,
) = TextStyle(
    color = colorOf(WidgetR.color.widget_on_hero),
    fontSize = size.sp,
    fontWeight = weight,
    textAlign = textAlign
)

@Composable
private fun RowScope.MonthTile(
    @DrawableRes icon: Int,
    label: Int,
    amount: String,
) {
    Row(
        GlanceModifier
            .defaultWeight()
            .background(ImageProvider(WidgetR.drawable.widget_hero_tile_bg))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            modifier = GlanceModifier.size(18.dp),
            provider = ImageProvider(icon),
            contentDescription = LocalContext.current.getString(label),
            colorFilter = ColorFilter.tint(colorOf(WidgetR.color.widget_on_hero))
        )
        Spacer(GlanceModifier.width(6.dp))
        Text(text = amount, maxLines = 1, style = onHeroStyle(14, FontWeight.Medium))
    }
}

@Composable
private fun RowScope.ActionButton(
    @DrawableRes icon: Int,
    label: Int,
    onClick: Action,
    main: Boolean = false,
) {
    Box(
        GlanceModifier
            .defaultWeight()
            .height(40.dp)
            .background(
                ImageProvider(
                    if (main) {
                        WidgetR.drawable.widget_on_hero_bg
                    } else {
                        WidgetR.drawable.widget_hero_tile_bg
                    }
                )
            )
            .clickable(onClick),
        contentAlignment = Alignment.Center
    ) {
        Image(
            modifier = GlanceModifier.size(20.dp),
            provider = ImageProvider(icon),
            contentDescription = LocalContext.current.getString(label),
            colorFilter = ColorFilter.tint(
                colorOf(
                    if (main) WidgetR.color.widget_hero else WidgetR.color.widget_on_hero
                )
            )
        )
    }
}

/** Glance has no public way to use a color resource, and only that follows the system theme. */
@SuppressLint("RestrictedApi")
private fun colorOf(@ColorRes id: Int): ColorProvider = ColorProvider(id)
