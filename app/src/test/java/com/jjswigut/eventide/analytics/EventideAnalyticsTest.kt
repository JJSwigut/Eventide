package com.jjswigut.eventide.analytics

import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.analytics.FirebaseAnalytics.ConsentStatus.DENIED
import com.google.firebase.analytics.FirebaseAnalytics.ConsentStatus.GRANTED
import com.google.firebase.analytics.FirebaseAnalytics.ConsentType.AD_PERSONALIZATION
import com.google.firebase.analytics.FirebaseAnalytics.ConsentType.AD_STORAGE
import com.google.firebase.analytics.FirebaseAnalytics.ConsentType.AD_USER_DATA
import com.google.firebase.analytics.FirebaseAnalytics.ConsentType.ANALYTICS_STORAGE
import io.mockk.mockk
import io.mockk.verifySequence
import org.junit.Assert.assertEquals
import org.junit.Test

class EventideAnalyticsTest {
    @Test
    fun `collection requires opt in and advertising consent stays denied`() {
        val firebase = mockk<FirebaseAnalytics>(relaxed = true)
        val analytics = FirebaseEventideAnalytics(firebase)
        val adsDenied = mapOf(AD_STORAGE to DENIED, AD_USER_DATA to DENIED, AD_PERSONALIZATION to DENIED)

        AppEvent.entries.forEach(analytics::record)
        analytics.setCollectionEnabled(true)
        analytics.record(AppEvent.StationOpened)
        analytics.setCollectionEnabled(false)
        AppEvent.entries.forEach(analytics::record)

        verifySequence {
            firebase.setConsent(adsDenied + (ANALYTICS_STORAGE to GRANTED))
            firebase.setAnalyticsCollectionEnabled(true)
            firebase.logEvent("station_opened", null)
            firebase.setAnalyticsCollectionEnabled(false)
            firebase.setConsent(adsDenied + (ANALYTICS_STORAGE to DENIED))
        }
    }

    @Test
    fun `custom event schema has only four names and three overlay values`() {
        assertEquals(
            mapOf(
                "station_opened" to listOf(null),
                "marine_conditions_viewed" to listOf(null),
                "overlay_enabled" to listOf("radar", "weather", "clouds"),
                "tide_alert_created" to listOf(null),
            ),
            AppEvent.entries.groupBy(AppEvent::eventName, AppEvent::overlayType),
        )
    }
}
