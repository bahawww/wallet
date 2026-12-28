package com.ivy.widget.transaction

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import com.ivy.domain.AppStarter
import com.ivy.widgets.WidgetBase
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/** The name stays: a widget that is already on a home screen is found by it. */
@AndroidEntryPoint
class AddTransactionWidgetCompact : GlanceAppWidgetReceiver() {
    @Inject
    lateinit var appStarter: AppStarter

    override val glanceAppWidget: GlanceAppWidget = InputWidget { appStarter }

    companion object {
        fun updateBroadcast(context: Context) {
            WidgetBase.updateBroadcast(context, AddTransactionWidgetCompact::class.java)
        }
    }
}
