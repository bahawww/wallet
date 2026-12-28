package com.ivy.widget.templates

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle
import com.ivy.widgets.WidgetBase
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@AndroidEntryPoint
class TemplatesWidgetReceiver : AppWidgetProvider() {
    companion object {
        fun updateBroadcast(context: Context) {
            WidgetBase.updateBroadcast(context, TemplatesWidgetReceiver::class.java)
        }
    }

    @Inject
    lateinit var updater: TemplatesWidgetUpdater

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ): Unit = showAgain()

    /** Another width is another row. */
    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ): Unit = showAgain()

    @Suppress("TooGenericExceptionCaught")
    private fun showAgain() {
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
