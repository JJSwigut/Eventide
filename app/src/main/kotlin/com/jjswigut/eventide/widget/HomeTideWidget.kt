package com.jjswigut.eventide.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.jjswigut.eventide.MainActivity
import com.jjswigut.eventide.R
import com.jjswigut.eventide.analytics.FirebaseEventideAnalytics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.util.concurrent.TimeUnit

class HomeTideWidget : AppWidgetProvider(), KoinComponent {
    private val analytics: FirebaseEventideAnalytics by inject()

    override fun onEnabled(context: Context) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                analytics.recordWidgetAdoption()
            } finally {
                pending.finish()
            }
        }
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        ensurePeriodicRefresh(context)
        refresh(context)
    }

    override fun onDisabled(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(PERIODIC_WORK)
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(REFRESH_WORK)
    }

    companion object {
        private const val PERIODIC_WORK = "home-tide-widget-periodic"
        private const val REFRESH_WORK = "home-tide-widget-refresh"

        fun refresh(context: Context) {
            val appContext = context.applicationContext
            if (!isInstalled(appContext)) return
            WorkManager.getInstance(appContext).enqueueUniqueWork(
                REFRESH_WORK,
                ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<HomeTideWidgetWorker>().build(),
            )
        }

        private fun ensurePeriodicRefresh(context: Context) {
            if (!isInstalled(context)) return
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<HomeTideWidgetWorker>(1, TimeUnit.HOURS)
                    .setInitialDelay(1, TimeUnit.HOURS)
                    .build(),
            )
        }

        private fun isInstalled(context: Context): Boolean =
            AppWidgetManager.getInstance(context)
                .getAppWidgetIds(ComponentName(context, HomeTideWidget::class.java))
                .isNotEmpty()
    }
}

internal fun widgetViews(
    context: Context,
    appWidgetId: Int,
    content: HomeTideWidgetContent,
): RemoteViews = RemoteViews(context.packageName, R.layout.widget_home_tide).apply {
    setTextViewText(R.id.widget_station, content.stationName)
    setTextViewText(R.id.widget_status, content.status)
    setTextViewText(R.id.widget_prediction, content.prediction)
    setTextViewText(R.id.widget_when, content.dateTimeHeight)
    setTextViewText(R.id.widget_source, content.source)

    val launch = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
    }
    val pendingIntent = android.app.PendingIntent.getActivity(
        context,
        appWidgetId,
        launch,
        android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
    )
    setOnClickPendingIntent(R.id.widget_root, pendingIntent)
}
