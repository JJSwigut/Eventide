package com.jjswigut.eventide.map

import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClusterViewportTest {
    private fun camera(lng: Double, zoom: Float = 10f, tilt: Float = 0f) =
        CameraPosition(LatLng(41.0, lng), zoom, tilt, 0f)

    @Test
    fun smallPansReuseMarkersUntilTheBufferIsConsumed() {
        val origin = camera(-72.0)
        assertTrue(canReuseClusters(origin, camera(-71.95)))
        assertFalse(canReuseClusters(origin, camera(-71.90)))
        assertFalse(canReuseClusters(camera(-72.0, 12f), camera(-71.95, 12f)))
    }

    @Test
    fun zoomAndTiltMustRefreshTheViewport() {
        val origin = camera(-72.0)
        assertFalse(canReuseClusters(origin, camera(-72.0, 10.5f)))
        assertFalse(canReuseClusters(origin, camera(-72.0, tilt = 30f)))
    }
}
