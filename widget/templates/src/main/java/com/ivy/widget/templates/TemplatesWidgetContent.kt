package com.ivy.widget.templates

import android.annotation.SuppressLint
import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Build
import android.widget.RemoteViews
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.widget.RemoteViewsCompat
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.action.actionSendBroadcast
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.ivy.base.model.TransactionType
import com.ivy.design.system.userColor
import com.ivy.ui.R
import com.ivy.wallet.ui.theme.components.getCustomIconId
import java.util.UUID
import com.ivy.widget.R as WidgetR
import com.ivy.widget.templates.R as TemplatesR

private val WithoutCategoryColor = Color(0xFF6B6F7A)

@Composable
internal fun TemplatesWidgetContent(
    /** Null before the first update. */
    state: TemplatesWidgetState?,
    appWidgetId: Int,
    openApp: Action,
) {
    val context = LocalContext.current
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(WidgetR.drawable.widget_surface_bg))
            .padding(12.dp)
    ) {
        Header(state, openApp)
        when {
            state == null -> Unit
            state.rows.isEmpty() -> Box(
                modifier = GlanceModifier.fillMaxSize().clickable(openApp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = context.getString(R.string.templates_widget_empty),
                    style = textStyle(
                        color = WidgetR.color.widget_on_surface_variant,
                        textAlign = TextAlign.Center
                    )
                )
            }

            else -> AndroidRemoteViews(
                modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                remoteViews = templateList(context, appWidgetId, state.rows)
            )
        }
    }
}

/** Always as tall as the button, so a message does not move the rows under the finger. */
@Composable
private fun Header(state: TemplatesWidgetState?, openApp: Action) {
    val context = LocalContext.current
    Row(
        modifier = GlanceModifier.fillMaxWidth().height(48.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = GlanceModifier
                .defaultWeight()
                .height(48.dp)
                .clickable(openApp)
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            val message = state?.message
            Text(
                text = message ?: context.getString(R.string.templates),
                maxLines = 2,
                style = if (message == null) {
                    textStyle(WidgetR.color.widget_on_surface, size = 16, weight = FontWeight.Bold)
                } else {
                    textStyle(WidgetR.color.widget_on_surface, weight = FontWeight.Medium)
                }
            )
        }
        state?.undoId?.let { id ->
            Box(
                modifier = GlanceModifier
                    .height(48.dp)
                    .background(ImageProvider(WidgetR.drawable.widget_transfer_bg))
                    .clickable(actionSendBroadcast(TemplateActionReceiver.undoIntent(context, id)))
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = context.getString(R.string.undo),
                    maxLines = 1,
                    style = textStyle(
                        color = WidgetR.color.widget_on_transfer_container,
                        weight = FontWeight.Medium
                    )
                )
            }
        }
    }
}

private fun templateList(
    context: Context,
    appWidgetId: Int,
    rows: List<TemplateRow>,
): RemoteViews {
    val list = RemoteViews(context.packageName, TemplatesR.layout.widget_templates_list)
    val items = RemoteViewsCompat.RemoteCollectionItems.Builder()
        .setHasStableIds(true)
        .setViewTypeCount(1)
    rows.forEach {
        items.addItem(UUID.fromString(it.id).mostSignificantBits, templateRowViews(context, it))
    }
    val listId = TemplatesR.id.templates_list
    list.setPendingIntentTemplate(listId, TemplateActionReceiver.recordIntent(context))
    RemoteViewsCompat.setRemoteAdapter(context, list, appWidgetId, listId, items.build())
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        // There the rows come from a service, which is asked again only after this
        AppWidgetManager.getInstance(context).notifyAppWidgetViewDataChanged(appWidgetId, listId)
    }
    return list
}

private fun templateRowViews(context: Context, row: TemplateRow): RemoteViews =
    RemoteViews(context.packageName, TemplatesR.layout.widget_template_row).apply {
        val color = row.categoryColor?.let { userColor(Color(it)) } ?: WithoutCategoryColor
        setInt(TemplatesR.id.template_icon_bg, "setColorFilter", color.toArgb())
        setImageViewResource(TemplatesR.id.template_icon, iconOf(context, row))
        setTextViewText(TemplatesR.id.template_name, row.name)
        setTextViewText(TemplatesR.id.template_detail, row.detail)
        setOnClickFillInIntent(
            TemplatesR.id.template_row,
            TemplateActionReceiver.recordFillIn(row.id)
        )
    }

@DrawableRes
private fun iconOf(context: Context, row: TemplateRow): Int = when {
    row.categoryColor != null -> getCustomIconId(context, row.categoryIcon, "s")?.iconId
        ?: R.drawable.ic_custom_category_s

    row.type == TransactionType.TRANSFER -> R.drawable.ic_transfer
    row.type == TransactionType.INCOME -> R.drawable.ic_income
    else -> R.drawable.ic_expense
}

@SuppressLint("RestrictedApi") // Only a color resource follows the system theme
private fun textStyle(
    @ColorRes color: Int,
    size: Int = 14,
    weight: FontWeight = FontWeight.Normal,
    textAlign: TextAlign = TextAlign.Start,
): TextStyle = TextStyle(
    color = ColorProvider(color),
    fontSize = size.sp,
    fontWeight = weight,
    textAlign = textAlign
)
