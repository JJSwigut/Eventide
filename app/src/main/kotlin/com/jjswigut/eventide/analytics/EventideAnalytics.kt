package com.jjswigut.eventide.analytics

import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.analytics.FirebaseAnalytics.ConsentStatus
import com.google.firebase.analytics.FirebaseAnalytics.ConsentType

fun interface EventideAnalytics {
    fun record(event: AppEvent)
}

// No caller-provided strings, identifiers, or location can cross this boundary.
enum class AppEvent(val eventName: String, val overlayType: String? = null) {
    StationOpened("station_opened"),
    MarineConditionsViewed("marine_conditions_viewed"),
    RadarEnabled("overlay_enabled", "radar"),
    WeatherEnabled("overlay_enabled", "weather"),
    CloudsEnabled("overlay_enabled", "clouds"),
    TideAlertCreated("tide_alert_created"),
}

class FirebaseEventideAnalytics(private val firebase: FirebaseAnalytics) : EventideAnalytics {
    private var enabled = false

    @Synchronized
    fun setCollectionEnabled(allow: Boolean) {
        if (!allow) {
            enabled = false
            firebase.setAnalyticsCollectionEnabled(false)
        }
        firebase.setConsent(
            mapOf(
                ConsentType.ANALYTICS_STORAGE to if (allow) ConsentStatus.GRANTED else ConsentStatus.DENIED,
                ConsentType.AD_STORAGE to ConsentStatus.DENIED,
                ConsentType.AD_USER_DATA to ConsentStatus.DENIED,
                ConsentType.AD_PERSONALIZATION to ConsentStatus.DENIED,
            ),
        )
        if (allow) {
            firebase.setAnalyticsCollectionEnabled(true)
            enabled = true
        }
    }

    @Synchronized
    override fun record(event: AppEvent) {
        if (!enabled) return

        val params = event.overlayType?.let { Bundle().apply { putString("overlay_type", it) } }
        firebase.logEvent(event.eventName, params)
    }
}
