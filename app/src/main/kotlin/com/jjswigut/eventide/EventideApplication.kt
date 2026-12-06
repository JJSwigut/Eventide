package com.jjswigut.eventide

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.jjswigut.eventide.alerts.TideAlertNotificationWorker
import com.jjswigut.eventide.analytics.FirebaseEventideAnalytics
import com.jjswigut.eventide.di.initKoin
import com.jjswigut.eventide.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class EventideApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val koin = initKoin(this).koin
        val settingsRepository = koin.get<SettingsRepository>()
        val analytics = koin.get<FirebaseEventideAnalytics>()
        CoroutineScope(Dispatchers.Main).launch {
            settingsRepository.settings.map { it.analyticsEnabled }.distinctUntilChanged()
                .collect(analytics::setCollectionEnabled)
        }
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val channel = NotificationChannel(
            TideAlertNotificationWorker.CHANNEL_ID,
            TideAlertNotificationWorker.CHANNEL_NAME,
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Alerts before selected high and low tides."
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }
}
