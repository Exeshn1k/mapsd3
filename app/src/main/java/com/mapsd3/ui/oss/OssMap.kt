package com.mapsd3.ui.oss

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mapsd3.geo.GeoConfig
import com.mapsd3.geo.GeoLatLon
import java.util.Locale
import kotlin.math.roundToInt
import org.maplibre.android.MapLibre
import org.maplibre.android.annotations.Icon
import org.maplibre.android.annotations.IconFactory
import org.maplibre.android.annotations.MarkerOptions
import org.maplibre.android.annotations.PolylineOptions
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style

/** Visual style of a map marker. */
enum class OssMarkerKind {
    /** Classic pin with a large label badge (route endpoints, search results). */
    PIN,
    /** Small filled dot with a white ring (selected route stops, minor points). */
    DOT,
    /** White circle with a colored ring and optional short label (metro stations). */
    CIRCLE,
    /** Colored rounded badge with a label (transit stops). */
    STOP,
}

/** Marker drawn on top of the MapLibre map. [color] is ARGB (use 0xFF......). */
data class OssMapMarker(
    val id: String,
    val lat: Double,
    val lon: Double,
    val label: String = "",
    val color: Long = 0xFF006B5E,
    val title: String = "",
    val kind: OssMarkerKind = OssMarkerKind.PIN,
    val sizeDp: Float = 42f,
)

data class OssMapPolyline(
    val id: String,
    val points: List<GeoLatLon>,
    val color: Long = 0xFF006B5E,
    val width: Float = 7f,
    val outlineColor: Long? = null,
)

data class OssBounds(
    val minLat: Double,
    val maxLat: Double,
    val minLon: Double,
    val maxLon: Double,
) {
    companion object {
        fun of(points: List<GeoLatLon>): OssBounds? {
            if (points.isEmpty()) return null
            return OssBounds(
                minLat = points.minOf { it.lat },
                maxLat = points.maxOf { it.lat },
                minLon = points.minOf { it.lon },
                maxLon = points.maxOf { it.lon },
            )
        }
    }
}

/**
 * Imperative bridge to MapLibre Native. Mirrors the YandexMapController surface used by the screens:
 * moveTo / zoomBy / fitBounds / setStyle, markers + polylines, tap and camera callbacks.
 * Safe to call before the style is loaded: all requests are queued.
 */
class OssMapController {
    internal var mapView: MapView? = null
        private set
    internal var map: MapLibreMap? = null
        private set
    private var context: Context? = null
    private var currentStyle: Style? = null
    private var styleUrl: String? = null
    private var styleJson: String? = null
    private var nightMode = false
    private var appliedStyleSignature: String? = null
    private var styleGeneration = 0
    private var fallbackUsed = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private var pendingFallback: Runnable? = null

    private var pendingCamera: PendingCamera? = null
    private var pendingBounds: PendingBounds? = null
    private var currentMarkers: List<OssMapMarker> = emptyList()
    private var currentPolylines: List<OssMapPolyline> = emptyList()
    private val iconCache = HashMap<String, Icon>()

    var isReady by mutableStateOf(false)
        private set

    /** Current camera bearing in degrees; 0 means north is up. */
    var cameraBearing by mutableStateOf(0f)
        private set

    internal var onMarkerTap: ((String) -> Unit)? = null
    internal var onMapTap: ((GeoLatLon) -> Unit)? = null
    internal var onCameraChanged: ((GeoLatLon, Double) -> Unit)? = null

    private data class PendingCamera(val lat: Double, val lon: Double, val zoom: Float, val animate: Boolean)
    private data class PendingBounds(val bounds: OssBounds, val paddingPx: Int, val animate: Boolean)

    internal fun attach(view: MapView, context: Context) {
        if (mapView === view) return
        this.context = context.applicationContext
        mapView = view
        view.getMapAsync { mapInstance ->
            if (mapView !== view) return@getMapAsync
            map = mapInstance
            // The built-in MapLibre compass/logo/attribution are laid out without Android edge-to-edge
            // insets and overlapped the status bar/navigation. Disable them and draw app controls +
            // the required OpenStreetMap attribution inside our own safe-content layout.
            mapInstance.uiSettings.apply {
                setCompassEnabled(false)
                setLogoEnabled(false)
                setAttributionEnabled(false)
                setRotateGesturesEnabled(true)
                setTiltGesturesEnabled(true)
            }
            mapInstance.addOnMapClickListener { latLng ->
                onMapTap?.invoke(GeoLatLon(latLng.latitude, latLng.longitude))
                true
            }
            mapInstance.setOnMarkerClickListener { marker ->
                onMarkerTap?.invoke(marker.title.orEmpty())
                true
            }
            mapInstance.addOnCameraMoveListener {
                val pos = mapInstance.cameraPosition
                pos?.target?.let {
                    cameraBearing = pos.bearing.toFloat()
                    onCameraChanged?.invoke(GeoLatLon(it.latitude, it.longitude), pos.zoom)
                }
            }
            pendingCamera?.let { cam ->
                pendingCamera = null
                mapInstance.moveCamera(
                    CameraUpdateFactory.newCameraPosition(
                        CameraPosition.Builder().target(LatLng(cam.lat, cam.lon)).zoom(cam.zoom.toDouble()).build(),
                    ),
                )
            } ?: mapInstance.moveCamera(
                CameraUpdateFactory.newCameraPosition(
                    CameraPosition.Builder()
                        .target(LatLng(GeoConfig.DEFAULT_MAP_CENTER_LAT, GeoConfig.DEFAULT_MAP_CENTER_LON))
                        .zoom(GeoConfig.DEFAULT_MAP_ZOOM.toDouble())
                        .build(),
                ),
            )
            applyStyleIfNeeded()
        }
    }

    internal fun updateStyle(url: String?, json: String?, night: Boolean) {
        if (styleUrl == url && styleJson == json && nightMode == night) return
        styleUrl = url
        styleJson = json
        nightMode = night
        // New theme/style configuration resets the one-shot URL → raster fallback state.
        fallbackUsed = false
        styleGeneration++
        cancelFallbackTimer()
        applyStyleIfNeeded()
    }

    /**
     * Resolved style for the current state. A URL style is tried first; if it fails (or does not load
     * within [STYLE_LOAD_TIMEOUT_MS]) [fallbackUsed] flips and the raster [styleJson] is applied once.
     * With no URL, [styleJson] is used as before; with both empty the built-in OSM raster style is used.
     */
    private fun effectiveStyle(): Pair<String?, String> {
        val hasUrl = !styleUrl.isNullOrBlank()
        val hasJson = !styleJson.isNullOrBlank()
        if (hasUrl && !fallbackUsed) return styleUrl to ""
        if (hasJson) return null to styleJson!!
        if (hasUrl) return styleUrl to ""
        return null to GeoConfig.osmRasterStyleJson(nightMode)
    }

    private fun cancelFallbackTimer() {
        pendingFallback?.let { mainHandler.removeCallbacks(it) }
        pendingFallback = null
    }

    private fun scheduleFallback(generation: Int) {
        cancelFallbackTimer()
        val task = Runnable {
            if (generation != styleGeneration) return@Runnable
            if (map == null || currentStyle != null || fallbackUsed) return@Runnable
            if (styleJson.isNullOrBlank()) return@Runnable
            fallbackUsed = true
            appliedStyleSignature = null
            applyStyleIfNeeded()
        }
        pendingFallback = task
        mainHandler.postDelayed(task, STYLE_LOAD_TIMEOUT_MS)
    }

    private fun applyStyleIfNeeded() {
        val instance = map ?: return
        val (url, json) = effectiveStyle()
        val signature = if (url != null) "url:$url" else "json:$json"
        if (signature == appliedStyleSignature && currentStyle != null) return
        appliedStyleSignature = signature
        currentStyle = null
        isReady = false
        cancelFallbackTimer()
        val generation = ++styleGeneration
        if (url != null && !styleJson.isNullOrBlank() && !fallbackUsed) {
            scheduleFallback(generation)
        }
        val builder = if (url != null) Style.Builder().fromUrl(url) else Style.Builder().fromJson(json)
        instance.setStyle(builder) { style ->
            if (generation == styleGeneration) {
                cancelFallbackTimer()
                currentStyle = style
                isReady = true
                renderObjects()
                pendingBounds?.let { request ->
                    pendingBounds = null
                    fitBounds(request.bounds, request.paddingPx, request.animate)
                }
            }
        }
    }

    fun moveTo(lat: Double, lon: Double, zoom: Float = 14f, animate: Boolean = true) {
        pendingBounds = null
        val instance = map
        if (instance == null) {
            pendingCamera = PendingCamera(lat, lon, zoom.coerceIn(2f, 19f), animate)
            return
        }
        val update = CameraUpdateFactory.newLatLngZoom(LatLng(lat, lon), zoom.coerceIn(2f, 19f).toDouble())
        if (animate) instance.animateCamera(update, 300) else instance.moveCamera(update)
    }

    fun zoomBy(delta: Float) {
        val pos = map?.cameraPosition ?: return
        val target = pos.target ?: return
        val next = (pos.zoom + delta).coerceIn(2.0, 19.0).toFloat()
        moveTo(target.latitude, target.longitude, next, animate = true)
    }

    /** Resets bearing to north and tilt to zero (the app's compass alignment button). */
    fun resetNorth() {
        val instance = map ?: return
        val pos = instance.cameraPosition ?: return
        val target = pos.target ?: return
        val update = CameraUpdateFactory.newCameraPosition(
            CameraPosition.Builder()
                .target(target)
                .zoom(pos.zoom)
                .bearing(0.0)
                .tilt(0.0)
                .build(),
        )
        instance.animateCamera(update, 300)
    }

    fun fitBounds(bounds: OssBounds, paddingPx: Int = 72, animate: Boolean = true) {
        pendingCamera = null
        val instance = map
        if (instance == null) {
            pendingBounds = PendingBounds(bounds, paddingPx, animate)
            return
        }
        val latLngBounds = LatLngBounds.Builder()
            .include(LatLng(bounds.minLat, bounds.minLon))
            .include(LatLng(bounds.maxLat, bounds.maxLon))
            .build()
        val update = CameraUpdateFactory.newLatLngBounds(latLngBounds, paddingPx.coerceAtLeast(0))
        if (animate) instance.animateCamera(update, 350) else instance.moveCamera(update)
    }

    fun setObjects(markers: List<OssMapMarker>, polylines: List<OssMapPolyline>) {
        currentMarkers = markers
        currentPolylines = polylines
        if (isReady) renderObjects()
    }

    internal fun detach() {
        cancelFallbackTimer()
        styleGeneration++
        fallbackUsed = false
        currentStyle = null
        map = null
        mapView = null
        isReady = false
        appliedStyleSignature = null
        iconCache.clear()
        currentMarkers = emptyList()
        currentPolylines = emptyList()
    }

    companion object {
        /** How long a URL style may stay unloaded before the raster fallback is applied. */
        internal const val STYLE_LOAD_TIMEOUT_MS = 7_000L
    }

    private fun renderObjects() {
        val instance = map ?: return
        if (currentStyle == null) return
        instance.removeAnnotations()
        currentPolylines.forEach { line ->
            if (line.points.size < 2) return@forEach
            val latLngs = line.points.map { LatLng(it.lat, it.lon) }
            if (line.outlineColor != null) {
                instance.addPolyline(
                    PolylineOptions()
                        .addAll(latLngs)
                        .color(line.outlineColor.toInt())
                        .width(line.width + 4f),
                )
            }
            instance.addPolyline(
                PolylineOptions()
                    .addAll(latLngs)
                    .color(line.color.toInt())
                    .width(line.width),
            )
        }
        currentMarkers.forEach { marker ->
            val options = MarkerOptions()
                .position(LatLng(marker.lat, marker.lon))
                .title(marker.id)
                .snippet(marker.title.ifBlank { marker.label })
            iconFor(marker)?.let { options.icon(it) }
            instance.addMarker(options)
        }
    }

    private fun iconFor(marker: OssMapMarker): Icon? {
        val ctx = context ?: return null
        if (marker.kind == OssMarkerKind.PIN && marker.label.isBlank()) {
            return runCatching { IconFactory.getInstance(ctx).defaultMarker() }.getOrNull()
        }
        val key = "${marker.kind}:${marker.color.toString(16)}:${marker.sizeDp}:${marker.label}"
        return iconCache.getOrPut(key) {
            val density = ctx.resources.displayMetrics.density
            val sizeDp = marker.sizeDp.coerceIn(12f, 64f)
            val size = (sizeDp * density).roundToInt().coerceAtLeast(16)
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val cx = size / 2f
            val cy = size / 2f
            val argb = marker.color.toInt()
            val text = marker.label.uppercase(Locale.ROOT)
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            paint.textAlign = Paint.Align.CENTER

            fun drawCenteredText(color: Int, textSize: Float) {
                if (text.isEmpty()) return
                paint.color = color
                paint.textSize = textSize * density
                val fm = paint.fontMetrics
                canvas.drawText(text, cx, cy - (fm.ascent + fm.descent) / 2f, paint)
            }

            when (marker.kind) {
                OssMarkerKind.PIN -> {
                    paint.color = 0x33000000
                    canvas.drawCircle(cx, cy + density, 17f * density, paint)
                    paint.color = 0xFFFFFFFF.toInt()
                    canvas.drawCircle(cx, cy, 17f * density, paint)
                    paint.color = argb
                    canvas.drawCircle(cx, cy, 14f * density, paint)
                    val textSize = when {
                        text.length <= 2 -> 13f
                        text.length == 3 -> 10.5f
                        else -> 8.5f
                    }
                    drawCenteredText(readableOn(argb), textSize)
                }
                OssMarkerKind.DOT -> {
                    val r = sizeDp / 2f
                    paint.color = 0xFFFFFFFF.toInt()
                    canvas.drawCircle(cx, cy, r * density, paint)
                    paint.color = argb
                    canvas.drawCircle(cx, cy, (r - 1.6f).coerceAtLeast(2f) * density, paint)
                }
                OssMarkerKind.CIRCLE -> {
                    val r = sizeDp / 2f
                    paint.color = 0xFFFFFFFF.toInt()
                    canvas.drawCircle(cx, cy, r * density, paint)
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = (r * 0.34f).coerceAtLeast(1.8f) * density
                    paint.color = argb
                    canvas.drawCircle(cx, cy, (r - paint.strokeWidth / density / 2f) * density, paint)
                    paint.style = Paint.Style.FILL
                    val textSize = sizeDp * if (text.length <= 1) 0.44f else 0.34f
                    // Dark label on the white disc; the ring carries the line color.
                    drawCenteredText(0xFF1D2328.toInt(), textSize)
                }
                OssMarkerKind.STOP -> {
                    val r = sizeDp / 2f
                    paint.color = 0x22000000
                    canvas.drawCircle(cx, cy + 0.8f * density, r * density, paint)
                    paint.color = 0xFFFFFFFF.toInt()
                    canvas.drawCircle(cx, cy, r * density, paint)
                    paint.color = argb
                    canvas.drawCircle(cx, cy, (r - 1.5f).coerceAtLeast(2f) * density, paint)
                    val textSize = sizeDp * when {
                        text.length <= 1 -> 0.48f
                        text.length == 2 -> 0.38f
                        else -> 0.30f
                    }
                    drawCenteredText(readableOn(argb), textSize)
                }
            }
            IconFactory.getInstance(ctx).fromBitmap(bitmap)
        }
    }

    private fun readableOn(color: Int): Int {
        val r = (color shr 16) and 0xFF
        val g = (color shr 8) and 0xFF
        val b = color and 0xFF
        val luminance = (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255.0
        return if (luminance > 0.62) 0xFF141414.toInt() else 0xFFFFFFFF.toInt()
    }
}

@Composable
fun rememberOssMapController(): OssMapController = remember { OssMapController() }

/**
 * MapLibre Native map for Compose. In Android Studio layoutlib previews (and any environment
 * without native MapLibre) a lightweight placeholder is shown; overlays stay fully previewable.
 */
@Composable
fun OssMap(
    controller: OssMapController,
    modifier: Modifier = Modifier,
    markers: List<OssMapMarker> = emptyList(),
    polylines: List<OssMapPolyline> = emptyList(),
    styleUrl: String? = GeoConfig.effectiveStyleUrl(),
    styleJson: String? = null,
    nightMode: Boolean = false,
    onMarkerTap: ((String) -> Unit)? = null,
    onMapTap: ((GeoLatLon) -> Unit)? = null,
    onCameraChanged: ((GeoLatLon, Double) -> Unit)? = null,
) {
    val inspection = LocalInspectionMode.current
    val currentMarkerTap by rememberUpdatedState(onMarkerTap)
    val currentMapTap by rememberUpdatedState(onMapTap)
    val currentCameraChanged by rememberUpdatedState(onCameraChanged)

    if (inspection) {
        val placeholderColors = if (nightMode) {
            listOf(Color(0xFF0B1220), Color(0xFF142031), Color(0xFF1E2C3F))
        } else {
            listOf(Color(0xFFD7E5E0), Color(0xFFC3D8D1), Color(0xFFB7D0D8))
        }
        Box(
            modifier = modifier.background(Brush.linearGradient(placeholderColors)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "MapLibre · OpenStreetMap",
                color = if (nightMode) Color(0xFFE6EDF3) else Color(0xFF23433D),
                style = androidx.compose.ui.text.TextStyle(fontWeight = FontWeight.Bold, fontSize = 15.sp),
            )
        }
        return
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mapView = remember(context) {
        runCatching { MapLibre.getInstance(context.applicationContext) }
        MapView(context).apply { onCreate(Bundle()) }
    }

    DisposableEffect(controller) {
        controller.onMarkerTap = { id -> currentMarkerTap?.invoke(id) }
        controller.onMapTap = { point -> currentMapTap?.invoke(point) }
        controller.onCameraChanged = { point, zoom -> currentCameraChanged?.invoke(point, zoom) }
        onDispose {
            controller.onMarkerTap = null
            controller.onMapTap = null
            controller.onCameraChanged = null
        }
    }

    DisposableEffect(lifecycleOwner, mapView, controller) {
        var started = false
        fun start() {
            if (!started) {
                runCatching { mapView.onStart() }
                started = true
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> start()
                Lifecycle.Event.ON_STOP -> if (started) {
                    runCatching { mapView.onStop() }
                    started = false
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) start()
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (started) runCatching { mapView.onStop() }
            runCatching { controller.detach() }
            runCatching { mapView.onDestroy() }
        }
    }

    LaunchedEffect(controller, styleUrl, styleJson, nightMode) {
        controller.updateStyle(styleUrl, styleJson, nightMode)
    }
    LaunchedEffect(controller.isReady, markers, polylines) {
        if (controller.isReady) controller.setObjects(markers, polylines)
    }

    AndroidView(
        factory = { ctx ->
            controller.attach(mapView, ctx)
            mapView
        },
        modifier = modifier,
        update = { view ->
            if (view is MapView && controller.mapView !== view) {
                controller.attach(view, context)
            }
        },
    )
}
