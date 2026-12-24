package com.ivy.widget.templates

import android.annotation.SuppressLint
import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.annotation.Keep
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.currentState
import androidx.datastore.preferences.core.Preferences
import com.ivy.domain.AppStarter
import com.ivy.widgets.WidgetBase
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import timber.log.Timber
import javax.inject.Inject

class TemplatesWidget(private val appStarter: AppStarter) : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        provideContent {
            TemplatesWidgetContent(
                state = currentState<Preferences>()[StateKey]
                    ?.let { Json.decodeFromString<TemplatesWidgetState>(it) },
                appWidgetId = appWidgetId,
                openApp = actionStartActivity(appStarter.defaultStartIntent()),
            )
        }
    }
}

@Keep
@AndroidEntryPoint
class TemplatesWidgetReceiver : GlanceAppWidgetReceiver() {
    companion object {
        fun updateBroadcast(context: Context) {
            WidgetBase.updateBroadcast(context, TemplatesWidgetReceiver::class.java)
        }
    }

    @Inject
    lateinit var appStarter: AppStarter

    @Inject
    lateinit var updater: TemplatesWidgetUpdater

    override val glanceAppWidget: GlanceAppWidget get() = TemplatesWidget(appStarter)

    @Suppress("TooGenericExceptionCaught")
    @SuppressLint("MissingSuperCall")
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        // Not super.onUpdate: it takes the one goAsync() of this broadcast and finishes it
        // before the templates are loaded, and then the process may be killed.
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                updater.show()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Templates widget update failed")
            } finally {
                pendingResult?.finish()
            }
        }
    }
}
