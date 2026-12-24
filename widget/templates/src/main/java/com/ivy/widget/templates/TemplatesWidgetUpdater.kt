package com.ivy.widget.templates

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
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

internal val StateKey = stringPreferencesKey("templates")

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

            RecordResult.NotRecorded -> show(context.getString(R.string.template_not_recorded, name))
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
        val widgetIds = widgetIds()
        if (widgetIds.isEmpty()) return

        val state = Json.encodeToString(
            TemplatesWidgetState(
                rows = rows(),
                message = message,
                undoId = undo?.value?.toString(),
                recorded = recorded,
            )
        )
        val manager = GlanceAppWidgetManager(context)
        val widget = TemplatesWidget(appStarter)
        widgetIds.map(manager::getGlanceIdBy).forEach { id ->
            updateAppWidgetState(context, PreferencesGlanceStateDefinition, id) { prefs ->
                prefs.toMutablePreferences().apply { this[StateKey] = state }
            }
            widget.update(context, id)
        }
    }

    private fun widgetIds(): IntArray = AppWidgetManager.getInstance(context)
        .getAppWidgetIds(ComponentName(context, TemplatesWidgetReceiver::class.java))

    /** All widgets show the same. */
    private suspend fun lastRecorded(): RecordedTemplate? {
        val id = widgetIds().firstOrNull() ?: return null
        val glanceId = GlanceAppWidgetManager(context).getGlanceIdBy(id)
        return getAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId)[StateKey]
            ?.let { Json.decodeFromString<TemplatesWidgetState>(it) }
            ?.recorded
    }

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
