package com.jjswigut.eventide.map

import android.animation.ValueAnimator
import android.content.Context
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.MarkerOptions
import com.google.maps.android.clustering.Cluster
import com.google.maps.android.clustering.ClusterManager
import com.google.maps.android.clustering.algo.NonHierarchicalViewBasedAlgorithm
import com.google.maps.android.clustering.view.DefaultClusterRenderer
import com.google.maps.android.compose.GoogleMapComposable
import com.google.maps.android.compose.MapEffect
import com.google.maps.android.compose.MapsComposeExperimentalApi
import com.google.maps.android.compose.clustering.Clustering
import com.google.maps.android.projection.SphericalMercatorProjection
import com.jjswigut.eventide.map.models.StationClusterItem
import com.jjswigut.eventide.ui.components.MapPins
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.pow

@OptIn(MapsComposeExperimentalApi::class)
@Composable
@GoogleMapComposable
internal fun EventideClustering(
    items: Collection<StationClusterItem>,
    viewport: IntSize,
    onClusterClick: (Cluster<StationClusterItem>) -> Boolean,
    onClusterItemClick: (StationClusterItem) -> Boolean,
) {
    if (viewport == IntSize.Zero || items.isEmpty()) return
    val context = LocalContext.current
    val density = LocalDensity.current
    // Maps Utils works in dp. Cover rotated corners and keep a margin for short pans.
    val span = ceil(hypot(viewport.width.toDouble(), viewport.height.toDouble()) / density.density).toInt() + 2 * PAN_BUFFER_DP
    val state = remember(context, density, span) { mutableStateOf<ClusterManager<StationClusterItem>?>(null) }
    MapEffect(state) { map ->
        val manager = BufferedClusterManager(context, map)
        val algorithm = NonHierarchicalViewBasedAlgorithm<StationClusterItem>(span, span)
        algorithm.onCameraChange(map.cameraPosition)
        manager.setAlgorithm(algorithm)
        manager.renderer = StationRenderer(context, map, manager)
        state.value = manager
    }
    val manager = state.value ?: return
    SideEffect {
        manager.setOnClusterClickListener(onClusterClick)
        manager.setOnClusterItemClickListener(onClusterItemClick)
    }
    Clustering(items = items, clusterManager = manager)
}

private const val PAN_BUFFER_DP = 128

private class BufferedClusterManager(
    context: Context,
    private val googleMap: GoogleMap,
) : ClusterManager<StationClusterItem>(context, googleMap) {
    private var lastClusterCamera: CameraPosition? = null

    override fun onCameraIdle() {
        val current = googleMap.cameraPosition
        val previous = lastClusterCamera
        if (previous != null && canReuseClusters(previous, current)) return
        lastClusterCamera = current
        super.onCameraIdle()
    }
}

// Measure cumulative movement from the last clustered center, not from the last gesture.
// Keep half of the extra coverage for labels and cluster neighbors near the screen edge.
internal fun canReuseClusters(previous: CameraPosition, current: CameraPosition): Boolean {
    if (previous.zoom != current.zoom || previous.tilt != 0f || current.tilt != 0f) return false
    val projection = SphericalMercatorProjection(256.0 * 2.0.pow(current.zoom.toDouble()))
    val from = projection.toPoint(previous.target)
    val to = projection.toPoint(current.target)
    return maxOf(abs(from.x - to.x), abs(from.y - to.y)) < PAN_BUFFER_DP / 2
}

private class StationRenderer(
    context: Context,
    private val map: GoogleMap,
    manager: ClusterManager<StationClusterItem>,
) : DefaultClusterRenderer<StationClusterItem>(context, map, manager) {
    private val pins = MapPins(context)
    private val counts = LruCache<Int, BitmapDescriptor>(48)
    private val labels = LruCache<String, BitmapDescriptor>(64)

    private var lastZoom: Float? = null

    init {
        setAnimationDuration(190L)
    }

    override fun onClustersChanged(clusters: Set<Cluster<StationClusterItem>>) {
        // Animate splits and joins after zooming, not initial load or buffered pans.
        val zoom = map.cameraPosition.zoom
        setAnimation(lastZoom != null && lastZoom != zoom && ValueAnimator.areAnimatorsEnabled())
        lastZoom = zoom
        super.onClustersChanged(clusters)
    }

    override fun shouldRenderAsCluster(cluster: Cluster<StationClusterItem>) = cluster.size >= 2

    override fun getDescriptorForCluster(cluster: Cluster<StationClusterItem>): BitmapDescriptor {
        val count = cluster.size
        return counts.get(count) ?: BitmapDescriptorFactory.fromBitmap(pins.cluster(count)).also { counts.put(count, it) }
    }

    override fun onBeforeClusterItemRendered(item: StationClusterItem, markerOptions: MarkerOptions) {
        super.onBeforeClusterItemRendered(item, markerOptions)
        val name = item.station.name
        val descriptor = labels.get(name) ?: BitmapDescriptorFactory.fromBitmap(pins.station(name)).also { labels.put(name, it) }
        markerOptions.icon(descriptor)
    }
}
