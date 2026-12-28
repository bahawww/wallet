package com.ivy.widget.templates

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.model.TransactionType
import com.ivy.data.model.TransactionId
import com.ivy.data.repository.CurrencyRepository
import com.ivy.domain.AppStarter
import com.ivy.domain.usecase.template.RecordResult
import com.ivy.domain.usecase.template.RecordTemplateUseCase
import com.ivy.domain.usecase.template.Template
import com.ivy.domain.usecase.template.TemplatesUseCase
import com.ivy.widget.balance.WalletBalanceWidgetReceiver
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.inject.Inject
import com.ivy.ui.R as UiR
import com.ivy.widget.templates.R as TemplatesR

/** Answers the taps on the widgets and writes what they show. */
class TemplatesWidgetUpdater @Inject constructor(
    @ApplicationContext
    private val context: Context,
    private val templates: TemplatesUseCase,
    private val recordTemplate: RecordTemplateUseCase,
    private val sharedPrefs: SharedPrefs,
    private val currencies: CurrencyRepository,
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
                val header = WidgetHeader.Recorded(name, noteOf(recorded.times), result.id)
                show(header, recorded)
                WalletBalanceWidgetReceiver.updateBroadcast(context)
            }

            RecordResult.NotRecorded, RecordResult.NeedsAmount -> show(
                WidgetHeader.Failed(
                    message = context.getString(UiR.string.k3_widget_not_recorded, name),
                    undoId = null,
                ),
                recorded = null,
            )

            RecordResult.Ignored -> Unit
        }
    }

    suspend fun undo(id: TransactionId) {
        if (recordTemplate.undo(id)) {
            show()
            WalletBalanceWidgetReceiver.updateBroadcast(context)
        } else {
            val message = context.getString(UiR.string.k3_common_undo_failed)
            show(WidgetHeader.Failed(message, undoId = id), lastRecorded())
        }
    }

    suspend fun show(): Unit = show(WidgetHeader.Title, recorded = null)

    private suspend fun show(header: WidgetHeader, recorded: RecordedTemplate?) {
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
            header = header,
            doneId = recorded?.let { UUID.fromString(it.templateId) },
        )
        val openTemplates = PendingIntent.getActivity(
            context,
            0,
            appStarter.templatesStartIntent(),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        widgetIds.forEach { id ->
            val width = manager.getAppWidgetOptions(id)
                .getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
            manager.updateAppWidget(
                id,
                templatesWidgetViews(context, id, width, state, openTemplates)
            )
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            // There the rows come from a service, which is asked again only after this
            manager.notifyAppWidgetViewDataChanged(widgetIds, TemplatesR.id.templates_list)
        }
    }

    private fun noteOf(times: Int): String = if (times == 1) {
        context.getString(UiR.string.k3_widget_recorded)
    } else {
        context.resources.getQuantityString(UiR.plurals.k3_widget_recorded_times, times, times)
    }

    private fun lastRecorded(): RecordedTemplate? =
        sharedPrefs.getString(SharedPrefs.TEMPLATES_WIDGET_RECORDED, null)
            ?.let { Json.decodeFromString<RecordedTemplate>(it) }

    private suspend fun rows(): List<TemplateRow> {
        val hideAll = sharedPrefs.getBoolean(SharedPrefs.APP_LOCK_ENABLED, false) ||
            sharedPrefs.getBoolean(SharedPrefs.HIDE_CURRENT_BALANCE, false)
        val hideIncome = sharedPrefs.getBoolean(SharedPrefs.HIDE_INCOME, false)
        val words = RowWords(
            locale = context.resources.configuration.locales[0],
            baseCurrency = currencies.getBaseCurrency().code,
            deletedAccount = context.getString(UiR.string.k3_common_account_deleted),
            route = context.getString(UiR.string.k3_common_route),
        )
        return templates.findAll().map {
            templateRow(
                template = it,
                name = nameOf(it),
                hideAmount = hideAll || hideIncome && it.entity.type == TransactionType.INCOME,
                words = words,
            )
        }
    }

    private fun nameOf(template: Template): String = template.name ?: context.getString(
        when (template.entity.type) {
            TransactionType.INCOME -> UiR.string.k3_common_income
            TransactionType.EXPENSE -> UiR.string.k3_common_expense
            TransactionType.TRANSFER -> UiR.string.k3_common_transfer
        }
    )
}
