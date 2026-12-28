package com.ivy.widget.templates

import android.app.PendingIntent
import android.content.Context
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import androidx.core.widget.RemoteViewsCompat
import com.ivy.base.model.TransactionType
import com.ivy.ui.kit.kitIconOf
import kotlin.math.roundToInt
import com.ivy.ui.R as UiR
import com.ivy.widget.templates.R as TemplatesR

private const val NarrowBelow = 250

// The lengths in dp that depend on the width or on the font of the phone
private const val RowFixed = 36
private const val RowPerScale = 20
private const val RowPadding = 6
private const val Side = 18
private const val NarrowStart = 14
private const val NarrowEnd = 12
private const val Gap = 12
private const val NarrowGap = 10
private const val HeaderFixed = 34
private const val HeaderPerScale = 16
private const val HeaderTop = 4
private const val UndoSize = 14f
private const val UndoScaleShare = .3f

/**
 * Not with Glance: the taps on the rows of its lists go through an activity, and Android leaves a
 * list empty that is not in the outermost views.
 *
 * [width] in dp, 0 while the launcher has not said it.
 */
internal fun templatesWidgetViews(
    context: Context,
    appWidgetId: Int,
    width: Int,
    state: TemplatesWidgetState,
    openTemplates: PendingIntent,
): RemoteViews = RemoteViews(context.packageName, TemplatesR.layout.widget_templates).apply {
    val isNarrow = width in 1 until NarrowBelow
    header(context, state.header, isNarrow)
    // The launcher reads the texts of the layout in the language of the system, not of the app
    setTextViewText(
        TemplatesR.id.templates_empty_text,
        context.getString(UiR.string.k3_widget_empty)
    )
    setVisible(TemplatesR.id.templates_empty, state.rows.isEmpty())
    setVisible(TemplatesR.id.templates_list, state.rows.isNotEmpty())
    rowPadding(context, TemplatesR.id.templates_empty, isNarrow)
    setOnClickPendingIntent(TemplatesR.id.templates_header, openTemplates)
    setOnClickPendingIntent(TemplatesR.id.templates_empty, openTemplates)

    setPendingIntentTemplate(
        TemplatesR.id.templates_list,
        TemplateActionReceiver.recordIntent(context)
    )
    RemoteViewsCompat.setRemoteAdapter(
        context,
        this,
        appWidgetId,
        TemplatesR.id.templates_list,
        listItems(context, state, isNarrow)
    )
}

/** The launcher keeps the views, so every update sets all of them. */
private fun RemoteViews.header(context: Context, header: WidgetHeader, isNarrow: Boolean) {
    val fontScale = context.resources.configuration.fontScale
    // Always as tall, so a message does not move the rows under the finger
    val height = HeaderFixed + HeaderPerScale * fontScale - HeaderTop
    setViewPadding(TemplatesR.id.templates_header_strut, 0, context.px(height), 0, 0)
    val recorded = header as? WidgetHeader.Recorded
    val failed = header as? WidgetHeader.Failed
    setTextViewText(
        TemplatesR.id.templates_title,
        recorded?.name ?: context.getString(UiR.string.k3_common_template)
    )
    setTextViewText(TemplatesR.id.templates_note, recorded?.note)
    setTextViewText(TemplatesR.id.templates_message, failed?.message)
    setVisible(TemplatesR.id.templates_title, failed == null)
    setVisible(TemplatesR.id.templates_note, recorded != null)
    setVisible(TemplatesR.id.templates_message, failed != null)

    val undoId = recorded?.undoId ?: failed?.undoId
    val label = context.getString(UiR.string.k3_common_undo)
    setVisible(TemplatesR.id.templates_undo, undoId != null)
    setVisible(TemplatesR.id.templates_undo_text, !isNarrow)
    setVisible(TemplatesR.id.templates_undo_round, isNarrow)
    setTextViewText(TemplatesR.id.templates_undo_text, label)
    val size = UndoSize * (1 + (fontScale - 1) * UndoScaleShare)
    setTextViewTextSize(
        TemplatesR.id.templates_undo_text,
        TypedValue.COMPLEX_UNIT_PX,
        size * context.resources.displayMetrics.density
    )
    setContentDescription(TemplatesR.id.templates_undo, label)
    undoId?.let {
        setOnClickPendingIntent(
            TemplatesR.id.templates_undo,
            TemplateActionReceiver.undoIntent(context, it)
        )
    }
}

private fun Context.px(dp: Float): Int = (dp * resources.displayMetrics.density).roundToInt()

private fun RemoteViews.setVisible(viewId: Int, visible: Boolean) {
    setViewVisibility(viewId, if (visible) View.VISIBLE else View.GONE)
}

private fun listItems(
    context: Context,
    state: TemplatesWidgetState,
    isNarrow: Boolean,
): RemoteViewsCompat.RemoteCollectionItems = RemoteViewsCompat.RemoteCollectionItems.Builder()
    .setHasStableIds(true)
    .setViewTypeCount(1)
    .apply {
        state.rows.forEach {
            addItem(
                it.id.mostSignificantBits,
                templateRowViews(context, it, isDone = it.id == state.doneId, isNarrow = isNarrow)
            )
        }
    }
    .build()

private fun templateRowViews(
    context: Context,
    row: TemplateRow,
    isDone: Boolean,
    isNarrow: Boolean,
): RemoteViews = RemoteViews(context.packageName, TemplatesR.layout.widget_template_row).apply {
    val fontScale = context.resources.configuration.fontScale
    val height = RowFixed + RowPerScale * fontScale - 2 * RowPadding
    setViewPadding(TemplatesR.id.template_strut, 0, context.px(height), 0, 0)
    rowPadding(context, TemplatesR.id.template_row, isNarrow)
    val gap = context.px((if (isNarrow) NarrowGap else Gap).toFloat())
    setViewPadding(TemplatesR.id.template_texts, gap, 0, 0, 0)

    setImageViewResource(TemplatesR.id.template_icon, tileIcon(row))
    setVisible(TemplatesR.id.template_icon, !isDone)
    setVisible(TemplatesR.id.template_done, isDone)
    setVisible(TemplatesR.id.template_check, isDone)

    setTextViewText(TemplatesR.id.template_name, row.name)
    // A narrow row has the amount under the name and no account
    val below = if (isNarrow) row.amount else row.accounts
    setTextViewText(TemplatesR.id.template_below, below)
    setVisible(TemplatesR.id.template_below, below.isNotEmpty())
    setTextViewText(TemplatesR.id.template_amount, row.amount)
    setVisible(TemplatesR.id.template_amount, !isNarrow && row.amount.isNotEmpty())
    setOnClickFillInIntent(
        TemplatesR.id.template_row,
        TemplateActionReceiver.recordFillIn(row.id)
    )
}

private fun RemoteViews.rowPadding(context: Context, viewId: Int, isNarrow: Boolean) {
    val vertical = context.px(RowPadding.toFloat())
    setViewPadding(
        viewId,
        context.px((if (isNarrow) NarrowStart else Side).toFloat()),
        vertical,
        context.px((if (isNarrow) NarrowEnd else Side).toFloat()),
        vertical
    )
}

@DrawableRes
internal fun tileIcon(row: TemplateRow): Int = when {
    row.hasCategory && row.name.contains("kopi", ignoreCase = true) -> UiR.drawable.kit_cat_kopi
    row.type == TransactionType.TRANSFER -> UiR.drawable.kit_transfer
    !row.hasCategory -> UiR.drawable.kit_cat_question
    else -> kitIconOf(row.categoryIcon)?.res ?: UiR.drawable.kit_cat_tag
}
