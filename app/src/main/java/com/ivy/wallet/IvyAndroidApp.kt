package com.ivy.wallet

import android.app.Application
import androidx.work.Configuration
import com.ivy.base.legacy.appContext
import com.ivy.domain.features.Features
import com.ivy.legacy.backup.AutoBackup
import com.ivy.legacy.notification.BudgetAlerts
import com.ivy.legacy.notification.ReminderWorkerFactory
import com.ivy.legacy.utils.hideZeroDecimalsOfIdr
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import timber.log.Timber
import timber.log.Timber.DebugTree
import javax.inject.Inject
import javax.inject.Provider

/**
 * Created by iliyan on 24.02.18.
 */
@HiltAndroidApp
class IvyAndroidApp : Application(), Configuration.Provider {
    @Inject
    lateinit var workerFactory: ReminderWorkerFactory

    @Inject
    lateinit var features: Features

    // A provider, so that the database and the rest are not built on the main thread
    @Inject
    lateinit var budgetAlerts: Provider<BudgetAlerts>

    @Inject
    lateinit var autoBackup: Provider<AutoBackup>

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        appContext = this

        if (BuildConfig.DEBUG) {
            Timber.plant(DebugTree())
        }

        MainScope().launch {
            features.hideZeroDecimalsOfIdr.enabledFlow(this@IvyAndroidApp).collect {
                hideZeroDecimalsOfIdr = it == true
            }
        }
        MainScope().launch(Dispatchers.Default) {
            budgetAlerts.get().watch()
        }
        MainScope().launch(Dispatchers.IO) {
            autoBackup.get().keepScheduled()
        }
    }
}
