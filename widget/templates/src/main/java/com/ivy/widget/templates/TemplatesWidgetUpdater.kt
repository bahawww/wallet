package com.ivy.widget.templates

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.model.TransactionType
import com.ivy.data.model.TransactionId
import com.ivy.domain.AppStarter
import com.ivy.domain.features.Features
import com.ivy.domain.usecase.template.RecordResult
import com.ivy.domain.usecase.template.RecordTemplateUseCase
import com.ivy.domain.usecase.template.Template
import com.ivy.domain.usecase.template.TemplatesUseCase
import com.ivy.legacy.ui.component.transaction.label
import com.ivy.legacy.utils.hideZeroDecimalsOfIdr
import com.ivy.ui.R
import com.ivy.widget.balance.WalletBalanceWidgetReceiver
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.inject.Inject
import com.ivy.widget.templates.R as TemplatesR

/** Answers the taps on the widgets and writes what they show. */
class TemplatesWidgetUpdater @Inject constructor(
    @ApplicationContext
    private val context: Context,
    private val templates: TemplatesUseCase,
    private val recordTemplate: RecordTemplateUseCase,
    private val sharedPrefs: SharedPrefs,
    private val features: Features,
    private val appStarter: AppStarter,
) {
    suspend fun record(templateId: UUID) {
        // A deleted template leaves the list, which says enough
        val template = templates.findAll().find { it.entity.id == templateId } ?: return show()
        val name = nameOf(template)
        when (val result = recordTemplate.record(templateId)) {
            is RecordResult.Recorded -> {
                // The same message again would hide that the second tap was recorded too
                val recorded = lastRecorded().andNow(templateId.toString())
                val message = if (recorded.times == 1) {
                    context.getString(R.string.template_recorded, name)
                } else {
                    context.getString(R.string.template_recorded_times, name, recorded.times)
                }
                show(message, undo = result.id, recorded = recorded)
                WalletBalanceWidgetReceiver.updateBroadcast(context)
            }

            RecordResult.NotRecorded, RecordResult.NeedsAmount ->
                show(context.getString(R.string.template_not_recorded, name))
            RecordResult.Ignored -> Unit
        }
    }

    suspend fun undo(id: TransactionId) {
        if (recordTemplate.undo(id)) {
            show()
            WalletBalanceWidgetReceiver.updateBroadcast(context)
        } else {
            show(context.getString(R.string.template_undo_failed), undo = id)
        }
    }

    suspend fun show(): Unit = show(message = null)

    private suspend fun show(
        message: String?,
        undo: TransactionId? = null,
        recorded: RecordedTemplate? = null,
    ) {
        if (recorded == null) {
            sharedPrefs.remove(SharedPrefs.TEMPLATES_WIDGET_RECORDED)
        } else {
            sharedPrefs.putString(
                SharedPrefs.TEMPLATES_WIDGET_RECORDED,
                Json.encodeToString(recorded)
            )
        }
        val manager = AppWidgetManager.getInstance(context)
        val widgetIds =
            manager.getAppWidgetIds(ComponentName(context, TemplatesWidgetReceiver::class.java))
        if (widgetIds.isEmpty()) return

        val state = TemplatesWidgetState(
            rows = rows(),
            message = message,
            undoId = undo,
        )
        val openApp = PendingIntent.getActivity(
            context,
            0,
            appStarter.defaultStartIntent(),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        widgetIds.forEach { id ->
            manager.updateAppWidget(id, templatesWidgetViews(context, id, state, openApp))
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            // There the rows come from a service, which is asked again only after this
            manager.notifyAppWidgetViewDataChanged(widgetIds, TemplatesR.id.templates_list)
        }
    }

    private fun lastRecorded(): RecordedTemplate? =
        sharedPrefs.getString(SharedPrefs.TEMPLATES_WIDGET_RECORDED, null)
            ?.let { Json.decodeFromString<RecordedTemplate>(it) }

    private suspend fun rows(): List<TemplateRow> {
        // This process may have started for the widget alone
        hideZeroDecimalsOfIdr = features.hideZeroDecimalsOfIdr.isEnabled(context)
        val hideAll = sharedPrefs.getBoolean(SharedPrefs.APP_LOCK_ENABLED, false) ||
                sharedPrefs.getBoolean(SharedPrefs.HIDE_CURRENT_BALANCE, false)
        val hideIncome = sharedPrefs.getBoolean(SharedPrefs.HIDE_INCOME, false)
        return templates.findAll().map {
            templateRow(
                template = it,
                name = nameOf(it),
                hideAmount = hideAll || hideIncome && it.entity.type == TransactionType.INCOME
            )
        }
    }

    private fun nameOf(template: Template): String =
        template.name ?: context.getString(template.entity.type.label())
}
