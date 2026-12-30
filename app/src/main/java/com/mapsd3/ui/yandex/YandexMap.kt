package com.mapsd3.ui.yandex

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.yandex.mapkit.Animation
import com.yandex.mapkit.MapKitFactory
import com.yandex.mapkit.geometry.BoundingBox
import com.yandex.mapkit.geometry.Point
import com.yandex.mapkit.geometry.Polyline
import com.yandex.mapkit.map.CameraPosition
import com.yandex.mapkit.map.IconStyle
import com.yandex.mapkit.map.InputListener
import com.yandex.mapkit.map.Map
import com.yandex.mapkit.map.MapObjectTapListener
import com.yandex.mapkit.map.TextStyle
import com.yandex.mapkit.logo.Alignment as LogoAlignment
import com.yandex.mapkit.logo.HorizontalAlignment
import com.yandex.mapkit.logo.Padding as LogoPadding
import com.yandex.mapkit.logo.VerticalAlignment
import com.yandex.mapkit.mapview.MapView
import com.yandex.mapkit.traffic.TrafficLayer
import com.yandex.mapkit.user_location.UserLocationLayer
import com.yandex.runtime.image.ImageProvider
import java.lang.ref.WeakReference
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.tan

/** Camera target for MapKit (degrees + zoom, azimuth/tilt are kept at zero for a clean map). */
data class YandexCamera(val target: GeoPoint, val zoom: Float)

/**
 * Placement of the built-in Yandex logo/copyright. MapKit draws it natively and it must stay visible;
 * screens move it into the free map area above their bottom cards.
 */
data class MapLogoPosition(
    val horizontal: HorizontalAlignment = HorizontalAlignment.LEFT,
    val vertical: VerticalAlignment = VerticalAlignment.BOTTOM,
    val horizontalPaddingDp: Int = 8,
    val verticalPaddingDp: Int = 8,
)

enum class YandexMarkerStyle { PLACE, SELECTED_PLACE, START, END, VEHICLE, STOP, CITY }

data class YandexMapMarker(
    val id: String,
    val point: GeoPoint,
    val style: YandexMarkerStyle = YandexMarkerStyle.PLACE,
    val title: String? = null,
    val showLabel: Boolean = false,
    val label: String? = null,
    val tint: Long? = null,
    val zIndex: Float = 10f,
)

data class YandexMapPolyline(
    val id: String,
    val points: List<GeoPoint>,
    val color: Long,
    val width: Float = 7f,
    val outlineColor: Long? = null,
    val dashed: Boolean = false,
    val zIndex: Float = 5f,
)

/**
 * Imperative bridge to MapKit. Screens create one with [rememberYandexMapController],
 * pass it to [YandexMap], and call [moveTo] / [fitBounds] when search results or routes arrive.
 */
class YandexMapController {
    internal var map: Map? = null
    internal var mapView: MapView? = null
    private var userLocationLayer: UserLocationLayer? = null
    private var trafficLayer: TrafficLayer? = null
    private var pendingCamera: YandexCamera? = null
    private var pendingObjects: Pair<List<YandexMapMarker>, List<YandexMapPolyline>>? = null
    private var pendingBounds: BoundsRequest? = null
    private var night = false
    private var trafficVisible = false
    private var userLayerVisible = false
    private var accentColor: Long? = null
    private var logoPosition = MapLogoPosition()
    private var density = 1f

    var isReady by mutableStateOf(false)
        private set

    internal var onMarkerTap: ((String) -> Unit)? = null
    internal var onMapTap: ((GeoPoint) -> Unit)? = null
    internal var onCameraChanged: ((YandexCamera) -> Unit)? = null

    private val objectTapListeners = ArrayList<MapObjectTapListener>()
    private val inputListener = object : InputListener {
        override fun onMapTap(map: Map, point: Point) {
            onMapTap?.invoke(GeoPoint(point.latitude, point.longitude))
        }

        override fun onMapLongTap(map: Map, point: Point) {
            onMapTap?.invoke(GeoPoint(point.latitude, point.longitude))
        }
    }
    private val cameraListener = com.yandex.mapkit.map.CameraListener { _, camera, _, _ ->
        onCameraChanged?.invoke(YandexCamera(GeoPoint(camera.target.latitude, camera.target.longitude), camera.zoom))
    }

    private data class BoundsRequest(
        val bounds: GeoBounds,
        val paddingTopPx: Int,
        val paddingBottomPx: Int,
        val paddingSidePx: Int,
        val animate: Boolean,
    )

    internal fun attach(view: MapView, accent: Long?) {
        accentColor = accent
        density = view.resources.displayMetrics.density
        mapView = view
        val mapInstance = view.mapWindow.map
        map = mapInstance
        // MapKit gestures are on by default; enable them explicitly so pan, pinch-zoom,
        // double-tap zoom, rotate and tilt always work even if a host changed defaults.
        runCatching {
            mapInstance.isScrollGesturesEnabled = true
            mapInstance.isZoomGesturesEnabled = true
            mapInstance.isRotateGesturesEnabled = true
            mapInstance.isTiltGesturesEnabled = true
            mapInstance.isFastTapEnabled = true
        }
        applyLogoPosition()
        mapInstance.addInputListener(WeakReference(inputListener))
        mapInstance.addCameraListener(WeakReference(cameraListener))
        runCatching {
            userLocationLayer = MapKitFactory.getInstance().createUserLocationLayer(view.mapWindow)
        }
        runCatching {
            trafficLayer = MapKitFactory.getInstance().createTrafficLayer(view.mapWindow)
        }
        mapInstance.setNightModeEnabled(night)
        trafficLayer?.setTrafficVisible(trafficVisible)
        userLocationLayer?.setVisible(userLayerVisible)
        isReady = true
        pendingCamera?.let { camera ->
            pendingCamera = null
            applyCamera(camera, animate = false)
        }
        pendingBounds?.let { request ->
            pendingBounds = null
            fitBounds(request.bounds, request.paddingTopPx, request.paddingBottomPx, request.paddingSidePx, request.animate)
        }
        pendingObjects?.let { (markers, polylines) ->
            pendingObjects = null
            submitObjects(markers, polylines)
        }
    }

    internal fun detach() {
        runCatching { userLocationLayer?.setVisible(false) }
        runCatching { trafficLayer?.setTrafficVisible(false) }
        runCatching { map?.removeInputListener(WeakReference(inputListener)) }
        runCatching { map?.removeCameraListener(WeakReference(cameraListener)) }
        objectTapListeners.clear()
        userLocationLayer = null
        trafficLayer = null
        map = null
        mapView = null
        isReady = false
    }

    fun moveTo(point: GeoPoint, zoom: Float = 15f, animate: Boolean = true) {
        pendingBounds = null
        val camera = YandexCamera(point, zoom.coerceIn(2f, 19f))
        if (map == null) {
            pendingCamera = camera
            return
        }
        applyCamera(camera, animate)
    }

    private fun applyCamera(camera: YandexCamera, animate: Boolean) {
        val mapInstance = map ?: return
        val position = CameraPosition(Point(camera.target.lat, camera.target.lon), camera.zoom, 0f, 0f)
        if (animate) {
            mapInstance.move(position, Animation(Animation.Type.SMOOTH, 0.45f))
        } else {
            mapInstance.move(position)
        }
    }

    fun zoomBy(delta: Float) {
        val current = map?.cameraPosition ?: return
        val next = (current.zoom + delta).coerceIn(2f, 19f)
        applyCamera(
            YandexCamera(GeoPoint(current.target.latitude, current.target.longitude), next),
            animate = true,
        )
    }

    /** Fits [bounds] into the visible part of the map, leaving room for overlay cards. */
    fun fitBounds(
        bounds: GeoBounds,
        paddingTopPx: Int = 140,
        paddingBottomPx: Int = 160,
        paddingSidePx: Int = 48,
        animate: Boolean = true,
    ) {
        val mapInstance = map ?: run {
            pendingBounds = BoundsRequest(bounds, paddingTopPx, paddingBottomPx, paddingSidePx, animate)
            return
        }
        val width = (mapView?.width ?: 1080).coerceAtLeast(320)
        val height = (mapView?.height ?: 1920).coerceAtLeast(480)
        val availableW = (width - paddingSidePx * 2).coerceAtLeast(120)
        val availableH = (height - paddingTopPx - paddingBottomPx).coerceAtLeast(160)
        val centerLat = (bounds.southWest.lat + bounds.northEast.lat) / 2.0
        val centerLon = (bounds.southWest.lon + bounds.northEast.lon) / 2.0
        val lonSpan = max(1e-5, bounds.northEast.lon - bounds.southWest.lon)
        val latSpan = max(1e-5, bounds.northEast.lat - bounds.southWest.lat)
        val zoomLon = log2(availableW * 360.0 / (lonSpan * 256.0))
        val yNorth = mercatorY(bounds.northEast.lat)
        val ySouth = mercatorY(bounds.southWest.lat)
        val zoomLat = log2(availableH * 2.0 * PI / (max(1e-6, yNorth - ySouth) * 256.0))
        val zoom = (min(zoomLon, zoomLat).toFloat() - 0.12f).coerceIn(2f, 17f)
        // If the bottom overlay is taller than the top one, move the camera centre slightly south
        // so the fitted bounds sit in the middle of the actually visible map area.
        val shiftPx = (paddingBottomPx - paddingTopPx) / 2f
        val degreesPerPx = 360.0 / (256.0 * 2.0.pow(zoom.toDouble()))
        val adjustedLat = (centerLat - shiftPx * degreesPerPx * cos(Math.toRadians(centerLat))).coerceIn(-80.0, 80.0)
        pendingCamera = null
        applyCamera(YandexCamera(GeoPoint(adjustedLat, centerLon), zoom), animate)
    }

    fun setNightMode(enabled: Boolean) {
        night = enabled
        runCatching { map?.setNightModeEnabled(enabled) }
    }

    fun setTrafficVisible(visible: Boolean) {
        trafficVisible = visible
        runCatching { trafficLayer?.setTrafficVisible(visible) }
    }

    fun setUserLocationVisible(visible: Boolean) {
        userLayerVisible = visible
        runCatching { userLocationLayer?.setVisible(visible) }
    }

    fun setLogoPosition(position: MapLogoPosition) {
        logoPosition = position
        applyLogoPosition()
    }

    private fun applyLogoPosition() {
        val mapInstance = map ?: return
        val position = logoPosition
        runCatching {
            mapInstance.logo.setAlignment(LogoAlignment(position.horizontal, position.vertical))
            mapInstance.logo.setPadding(
                LogoPadding(
                    (position.horizontalPaddingDp * density).roundToInt(),
                    (position.verticalPaddingDp * density).roundToInt(),
                ),
            )
        }
    }

    internal fun submitObjects(markers: List<YandexMapMarker>, polylines: List<YandexMapPolyline>) {
        val mapInstance = map
        if (mapInstance == null) {
            pendingObjects = markers to polylines
            return
        }
        val objects = mapInstance.mapObjects
        objects.clear()
        objectTapListeners.clear()
        val fallbackAccent = accentColor ?: 0xFF006B5E
        polylines.forEach { line ->
            if (line.points.size < 2) return@forEach
            runCatching {
                val polyline = Polyline(line.points.map { Point(it.lat, it.lon) })
                val obj = objects.addPolyline(polyline)
                obj.strokeWidth = line.width
                obj.setStrokeColor(line.color.toInt())
                obj.outlineWidth = if (line.outlineColor != null) 2.5f else 0f
                obj.outlineColor = (line.outlineColor ?: 0L).toInt()
                obj.zIndex = line.zIndex
                if (line.dashed) {
                    obj.dashLength = 18f
                    obj.gapLength = 12f
                }
                obj.userData = line.id
            }
        }
        val labelColor = if (night) 0xFFFFFFFF.toInt() else 0xFF111111.toInt()
        val labelOutline = if (night) 0xFF0A0F12.toInt() else 0xFFFFFFFF.toInt()
        markers.forEach { marker ->
            val ctx = contextRef ?: return@forEach
            runCatching {
                val tint = marker.tint ?: when (marker.style) {
                    YandexMarkerStyle.START -> 0xFF2E9B62
                    YandexMarkerStyle.END -> 0xFFD9433F
                    else -> fallbackAccent
                }
                val provider = iconFactory.provider(context = ctx, style = marker.style, label = marker.label, tint = tint)
                val iconStyle = IconStyle()
                    .setAnchor(PointF(0.5f, 0.5f))
                    .setScale(1f)
                    .setZIndex(if (marker.style == YandexMarkerStyle.SELECTED_PLACE) 100f else marker.zIndex)
                val placemark = objects.addPlacemark(Point(marker.point.lat, marker.point.lon), provider, iconStyle)
                if (!marker.title.isNullOrBlank() && marker.showLabel) {
                    placemark.setText(
                        marker.title,
                        TextStyle()
                            .setSize(12f)
                            .setColor(labelColor)
                            .setOutlineColor(labelOutline)
                            .setOutlineWidth(3f)
                            .setPlacement(TextStyle.Placement.RIGHT)
                            .setOffset(8f),
                    )
                }
                val id = marker.id
                val listener = MapObjectTapListener { _, _ ->
                    onMarkerTap?.invoke(id)
                    true
                }
                objectTapListeners.add(listener)
                placemark.addTapListener(WeakReference(listener))
            }
        }
    }

    private var contextRef: Context? = null
    private val iconFactory = YandexIconFactory()

    internal fun setContext(context: Context) {
        contextRef = context
    }
}

@Composable
fun rememberYandexMapController(): YandexMapController = remember { YandexMapController() }

@Composable
fun YandexMap(
    controller: YandexMapController,
    modifier: Modifier = Modifier,
    markers: List<YandexMapMarker> = emptyList(),
    polylines: List<YandexMapPolyline> = emptyList(),
    showUserLocation: Boolean = false,
    showTraffic: Boolean = false,
    nightMode: Boolean = false,
    accentColor: Long? = null,
    logoPosition: MapLogoPosition = MapLogoPosition(),
    onMarkerTap: ((String) -> Unit)? = null,
    onMapTap: ((GeoPoint) -> Unit)? = null,
    onCameraChanged: ((YandexCamera) -> Unit)? = null,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentMarkerTap by rememberUpdatedState(onMarkerTap)
    val currentMapTap by rememberUpdatedState(onMapTap)
    val currentCameraChanged by rememberUpdatedState(onCameraChanged)

    // MapKit's native renderer cannot run inside Android Studio's layoutlib preview.
    // Render a lightweight placeholder so the surrounding Compose UI can still be previewed.
    if (LocalInspectionMode.current) {
        Box(
            modifier = modifier.background(
                Brush.linearGradient(
                    listOf(
                        Color(0xFFD7E5E0),
                        Color(0xFFC3D8D1),
                        if (nightMode) Color(0xFF16262B) else Color(0xFFB7D0D8),
                    ),
                ),
            ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Yandex MapKit · онлайн-карта",
                color = Color(0xFF23433D),
                style = androidx.compose.ui.text.TextStyle(
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    fontSize = 15.sp,
                ),
            )
        }
        return
    }

    val mapView = remember(context) {
        controller.setContext(context)
        MapView(context)
    }

    DisposableEffect(controller, context) {
        controller.onMarkerTap = { id -> currentMarkerTap?.invoke(id) }
        controller.onMapTap = { point -> currentMapTap?.invoke(point) }
        controller.onCameraChanged = { camera -> currentCameraChanged?.invoke(camera) }
        onDispose {
            controller.onMarkerTap = null
            controller.onMapTap = null
            controller.onCameraChanged = null
        }
    }

    DisposableEffect(lifecycleOwner, mapView, controller) {
        var started = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    if (!started) {
                        MapKitFactory.getInstance().onStart()
                        mapView.onStart()
                        started = true
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    if (started) {
                        mapView.onStop()
                        MapKitFactory.getInstance().onStop()
                        started = false
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (started) {
                runCatching { mapView.onStop() }
                runCatching { MapKitFactory.getInstance().onStop() }
            }
            runCatching { controller.detach() }
            runCatching { mapView.destroy() }
        }
    }

    LaunchedEffect(nightMode) { controller.setNightMode(nightMode) }
    LaunchedEffect(showTraffic) { controller.setTrafficVisible(showTraffic) }
    LaunchedEffect(showUserLocation) { controller.setUserLocationVisible(showUserLocation) }
    LaunchedEffect(logoPosition) { controller.setLogoPosition(logoPosition) }
    LaunchedEffect(controller.isReady, markers, polylines, nightMode) {
        if (controller.isReady) controller.submitObjects(markers, polylines)
    }

    AndroidView(
        factory = {
            mapView.also { view ->
                controller.setLogoPosition(logoPosition)
                runCatching { controller.attach(view, accentColor) }
            }
        },
        modifier = modifier,
        update = { view ->
            if (controller.map == null) {
                controller.setLogoPosition(logoPosition)
                runCatching { controller.attach(view, accentColor) }
            }
        },
    )
}

// ---------------------------------------------------------------------------
// Marker bitmaps
// ---------------------------------------------------------------------------

private data class IconKey(val style: YandexMarkerStyle, val label: String?, val tint: Long)

private class YandexIconFactory {
    private val cache = HashMap<IconKey, ImageProvider>()

    fun provider(context: Context, style: YandexMarkerStyle, label: String?, tint: Long): ImageProvider {
        val key = IconKey(style, label, tint)
        return cache.getOrPut(key) {
            val bitmap = drawIcon(context, style, label, tint)
            ImageProvider.fromBitmap(bitmap, false, "mapsd3_${style.name}_${label ?: ""}_${tint.toString(16)}")
        }
    }

    private fun drawIcon(context: Context, style: YandexMarkerStyle, label: String?, tint: Long): Bitmap {
        val density = context.resources.displayMetrics.density
        val sizeDp = when (style) {
            YandexMarkerStyle.PLACE -> 40
            YandexMarkerStyle.SELECTED_PLACE -> 52
            YandexMarkerStyle.START, YandexMarkerStyle.END -> 42
            YandexMarkerStyle.VEHICLE -> 46
            YandexMarkerStyle.STOP -> 22
            YandexMarkerStyle.CITY -> 28
        }
        val widthDp = sizeDp
        val heightDp = if (style == YandexMarkerStyle.VEHICLE) 36 else sizeDp
        val width = (widthDp * density).roundToInt().coerceAtLeast(8)
        val height = (heightDp * density).roundToInt().coerceAtLeast(8)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val cx = width / 2f
        val cy = height / 2f
        val color = tint.toInt()
        val white = 0xFFFFFFFF.toInt()
        val softShadow = 0x33000000

        when (style) {
            YandexMarkerStyle.PLACE, YandexMarkerStyle.SELECTED_PLACE, YandexMarkerStyle.START, YandexMarkerStyle.END -> {
                val outer = (if (style == YandexMarkerStyle.SELECTED_PLACE) 23f else 18f) * density
                val inner = outer - 3.2f * density
                paint.color = softShadow
                canvas.drawCircle(cx, cy + density, outer, paint)
                paint.color = white
                canvas.drawCircle(cx, cy, outer, paint)
                paint.color = color
                canvas.drawCircle(cx, cy, inner, paint)
                val letter = when (style) {
                    YandexMarkerStyle.START -> if (label.isNullOrBlank()) "А" else label
                    YandexMarkerStyle.END -> if (label.isNullOrBlank()) "Б" else label
                    else -> label
                }
                if (!letter.isNullOrBlank()) {
                    paint.color = readableOn(color)
                    paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    paint.textAlign = Paint.Align.CENTER
                    paint.textSize = (if (letter.length > 2) 12f else 16f) * density
                    val fm = paint.fontMetrics
                    canvas.drawText(letter, cx, cy - (fm.ascent + fm.descent) / 2f, paint)
                } else {
                    paint.color = white
                    canvas.drawCircle(cx, cy, 4.6f * density, paint)
                }
            }

            YandexMarkerStyle.VEHICLE -> {
                val radius = 11f * density
                val rect = RectF(2f * density, 2f * density, width - 2f * density, height - 2f * density)
                paint.color = softShadow
                canvas.drawRoundRect(RectF(rect.left, rect.top + density, rect.right, rect.bottom + density), radius, radius, paint)
                paint.color = white
                canvas.drawRoundRect(rect, radius, radius, paint)
                val inner = RectF(rect.left + 2.4f * density, rect.top + 2.4f * density, rect.right - 2.4f * density, rect.bottom - 2.4f * density)
                paint.color = color
                canvas.drawRoundRect(inner, radius - 2f * density, radius - 2f * density, paint)
                val text = (label ?: "•").uppercase(Locale.ROOT)
                paint.color = readableOn(color)
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                paint.textAlign = Paint.Align.CENTER
                paint.textSize = when {
                    text.length <= 2 -> 16f * density
                    text.length == 3 -> 13.5f * density
                    else -> 11f * density
                }
                val fm = paint.fontMetrics
                canvas.drawText(text, cx, cy - (fm.ascent + fm.descent) / 2f, paint)
            }

            YandexMarkerStyle.STOP -> {
                paint.color = softShadow
                canvas.drawCircle(cx, cy + density, 8.5f * density, paint)
                paint.color = white
                canvas.drawCircle(cx, cy, 8.5f * density, paint)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2.6f * density
                paint.color = color
                canvas.drawCircle(cx, cy, 6.2f * density, paint)
                paint.style = Paint.Style.FILL
                canvas.drawCircle(cx, cy, 2.2f * density, paint)
            }

            YandexMarkerStyle.CITY -> {
                paint.color = softShadow
                canvas.drawCircle(cx, cy + density, 11f * density, paint)
                paint.color = white
                canvas.drawCircle(cx, cy, 11f * density, paint)
                paint.color = color
                canvas.drawCircle(cx, cy, 6.5f * density, paint)
                paint.color = white
                canvas.drawCircle(cx, cy, 2.2f * density, paint)
            }
        }
        return bitmap
    }

    private fun readableOn(color: Int): Int {
        val r = (color shr 16) and 0xFF
        val g = (color shr 8) and 0xFF
        val b = color and 0xFF
        val luminance = (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255.0
        return if (luminance > 0.62) 0xFF141414.toInt() else 0xFFFFFFFF.toInt()
    }
}

private fun mercatorY(lat: Double): Double {
    val clamped = lat.coerceIn(-85.0, 85.0)
    return ln(tan(PI / 4.0 + Math.toRadians(clamped) / 2.0))
}

/** Compose Color -> ARGB long for [YandexMapMarker.tint] / [YandexMapPolyline.color]. */
fun androidx.compose.ui.graphics.Color.toArgbLong(): Long = toArgb().toLong() and 0xFFFFFFFFL

fun yandexMarkerFromPlace(place: YandexPlace, accent: Long, selected: Boolean): YandexMapMarker = YandexMapMarker(
    id = "place:${place.id}",
    point = place.point,
    style = if (selected) YandexMarkerStyle.SELECTED_PLACE else YandexMarkerStyle.PLACE,
    title = place.name,
    showLabel = selected,
    tint = accent,
)

fun boundsOf(points: List<GeoPoint>): GeoBounds? {
    if (points.isEmpty()) return null
    var minLat = Double.MAX_VALUE
    var minLon = Double.MAX_VALUE
    var maxLat = -Double.MAX_VALUE
    var maxLon = -Double.MAX_VALUE
    points.forEach {
        minLat = min(minLat, it.lat)
        maxLat = max(maxLat, it.lat)
        minLon = min(minLon, it.lon)
        maxLon = max(maxLon, it.lon)
    }
    // A tiny padding avoids MapKit zooming too aggressively for a single point / short street.
    val padLat = max(0.0015, (maxLat - minLat) * 0.08)
    val padLon = max(0.0025, (maxLon - minLon) * 0.08)
    return GeoBounds(GeoPoint(minLat - padLat, minLon - padLon), GeoPoint(maxLat + padLat, maxLon + padLon))
}
