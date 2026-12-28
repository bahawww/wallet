package com.ivy.widget.transaction

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.ivy.base.model.TransactionType
import com.ivy.domain.AppStarter
import com.ivy.widgets.SkinWidget
import com.ivy.widgets.StripSkin
import com.ivy.widgets.WidgetButton
import com.ivy.widgets.WidgetButtonGap
import com.ivy.widgets.WidgetButtonHeight
import com.ivy.widgets.WidgetButtonRow
import com.ivy.widgets.dpAsSp
import com.ivy.widgets.entryLabel
import com.ivy.widgets.newEntryAction
import com.ivy.widgets.skinBitmap
import com.ivy.widgets.widgetSizes
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.min

/** Both input widgets are this one, only their size decides what they show. */
internal enum class InputShape {
    /** Income and expense. */
    Pair,

    /** The expense on top, the other two below, filling the widget. */
    Grid,
    Three,
    Labeled,
}

private const val WideFrom = 200
private const val TallFrom = 130
private const val LabeledFrom = 82
private const val LabelSize = 15
private const val LabelDp = 12.5f
private const val LabelOfWidth = .0385f
private const val Edge = 16
private const val LabelGap = 6
private val LabelColor = Color(0xFFD6D6DA)

internal fun inputShape(width: Float, height: Float, fontScale: Float): InputShape = when {
    width < WideFrom && height < TallFrom -> InputShape.Pair
    width < WideFrom -> InputShape.Grid
    height >= LabeledFrom + LabelSize * fontScale -> InputShape.Labeled
    else -> InputShape.Three
}

private val AllTypes = persistentListOf(
    TransactionType.INCOME,
    TransactionType.EXPENSE,
    TransactionType.TRANSFER,
)
private val PairTypes = persistentListOf(TransactionType.INCOME, TransactionType.EXPENSE)

internal class InputWidget(private val appStarter: () -> AppStarter) : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val sizes = widgetSizes(context, GlanceAppWidgetManager(context).getAppWidgetId(id))
        withContext(Dispatchers.Default) {
            sizes.forEach { skinBitmap(context, StripSkin, it, sizes.size) }
        }
        provideContent { InputContent(appStarter(), sizes.size) }
    }
}

@Composable
internal fun InputContent(appStarter: AppStarter, count: Int) {
    val size = LocalSize.current
    val fontScale = LocalContext.current.resources.configuration.fontScale
    val height = size.height.value
    val buttonHeight = min(WidgetButtonHeight, height.toInt())
    SkinWidget(StripSkin, count) {
        when (inputShape(size.width.value, height, fontScale)) {
            InputShape.Grid -> ButtonGrid(appStarter)
            InputShape.Pair -> Centered { Buttons(PairTypes, buttonHeight, appStarter) }
            InputShape.Three -> Centered { Buttons(AllTypes, buttonHeight, appStarter) }
            InputShape.Labeled -> Centered {
                Buttons(AllTypes, buttonHeight, appStarter)
                Spacer(GlanceModifier.height(LabelGap.dp))
                Labels(min(LabelDp * fontScale, LabelOfWidth * size.width.value))
            }
        }
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Column(
        modifier = GlanceModifier.fillMaxSize().padding(horizontal = Edge.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

@Composable
private fun Buttons(
    types: ImmutableList<TransactionType>,
    height: Int,
    appStarter: AppStarter,
) {
    WidgetButtonRow(types, height, appStarter, GlanceModifier.fillMaxWidth())
}

@Composable
private fun Labels(sizeDp: Float) {
    val context = LocalContext.current
    val resources = context.resources
    val style = TextStyle(
        color = ColorProvider(LabelColor),
        fontSize = dpAsSp(sizeDp, resources.displayMetrics, resources.configuration.fontScale),
        fontWeight = FontWeight.Medium,
        textAlign = TextAlign.Center,
    )
    Row(GlanceModifier.fillMaxWidth()) {
        AllTypes.forEachIndexed { index, type ->
            if (index > 0) Spacer(GlanceModifier.width(WidgetButtonGap.dp))
            Text(
                text = context.getString(entryLabel(type)),
                modifier = GlanceModifier.defaultWeight(),
                style = style,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ButtonGrid(appStarter: AppStarter) {
    Column(GlanceModifier.fillMaxSize().padding(Edge.dp)) {
        WidgetButton(
            type = TransactionType.EXPENSE,
            action = newEntryAction(appStarter, TransactionType.EXPENSE),
            modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
        )
        Spacer(GlanceModifier.height(WidgetButtonGap.dp))
        Row(GlanceModifier.fillMaxWidth().defaultWeight()) {
            WidgetButton(
                type = TransactionType.INCOME,
                action = newEntryAction(appStarter, TransactionType.INCOME),
                modifier = GlanceModifier.defaultWeight().fillMaxHeight(),
            )
            Spacer(GlanceModifier.width(WidgetButtonGap.dp))
            WidgetButton(
                type = TransactionType.TRANSFER,
                action = newEntryAction(appStarter, TransactionType.TRANSFER),
                modifier = GlanceModifier.defaultWeight().fillMaxHeight(),
            )
        }
    }
}
