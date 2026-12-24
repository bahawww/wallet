package com.ivy.widget.templates

import android.app.PendingIntent
import android.content.Context
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.widget.RemoteViewsCompat
import com.ivy.base.model.TransactionType
import com.ivy.design.system.userColor
import com.ivy.ui.R
import com.ivy.wallet.ui.theme.components.getCustomIconId
import com.ivy.widget.templates.R as TemplatesR

private val WithoutCategoryColor = Color(0xFF6B6F7A)

/**
 * Not with Glance: the taps on the rows of its lists go through an activity, and Android leaves a
 * list empty that is not in the outermost views.
 */
internal fun templatesWidgetViews(
    context: Context,
    appWidgetId: Int,
    state: TemplatesWidgetState,
    openApp: PendingIntent,
): RemoteViews = RemoteViews(context.packageName, TemplatesR.layout.widget_templates).apply {
    // The launcher reads the texts of the layout in the language of the system, not of the app
    setTextViewText(TemplatesR.id.templates_title, context.getString(R.string.templates))
    setTextViewText(TemplatesR.id.templates_undo, context.getString(R.string.undo))
    setTextViewText(TemplatesR.id.templates_empty, context.getString(R.string.templates_widget_empty))
    // The launcher keeps the views, so every update sets all of them
    setVisible(TemplatesR.id.templates_title, state.message == null)
    setVisible(TemplatesR.id.templates_message, state.message != null)
    setTextViewText(TemplatesR.id.templates_message, state.message)
    setVisible(TemplatesR.id.templates_undo, state.undoId != null)
    state.undoId?.let {
        setOnClickPendingIntent(
            TemplatesR.id.templates_undo,
            TemplateActionReceiver.undoIntent(context, it)
        )
    }
    setVisible(TemplatesR.id.templates_empty, state.rows.isEmpty())
    setVisible(TemplatesR.id.templates_list, state.rows.isNotEmpty())
    listOf(
        TemplatesR.id.templates_title,
        TemplatesR.id.templates_message,
        TemplatesR.id.templates_empty,
    ).forEach { setOnClickPendingIntent(it, openApp) }

    setPendingIntentTemplate(
        TemplatesR.id.templates_list,
        TemplateActionReceiver.recordIntent(context)
    )
    RemoteViewsCompat.setRemoteAdapter(
        context,
        this,
        appWidgetId,
        TemplatesR.id.templates_list,
        listItems(context, state.rows)
    )
}

private fun RemoteViews.setVisible(viewId: Int, visible: Boolean) {
    setViewVisibility(viewId, if (visible) View.VISIBLE else View.GONE)
}

private fun listItems(
    context: Context,
    rows: List<TemplateRow>,
): RemoteViewsCompat.RemoteCollectionItems = RemoteViewsCompat.RemoteCollectionItems.Builder()
    .setHasStableIds(true)
    .setViewTypeCount(1)
    .apply {
        rows.forEach {
            addItem(it.id.mostSignificantBits, templateRowViews(context, it))
        }
    }
    .build()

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
