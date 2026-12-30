package com.sputnik.maps.ui.map

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.sputnik.maps.data.MapData
import com.sputnik.maps.ui.components.onColor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pan/zoom camera shared by the city map and the metro scheme.
 * World coordinates are 0..1000 x 0..760, with the world origin centered in the viewport.
 */
@Stable
class MapCameraState(initialZoom: Float = 1.55f, initialOffset: Offset = Offset.Zero) {
    var zoom by mutableFloatStateOf(initialZoom)
    var offset by mutableStateOf(initialOffset)
    var viewport by mutableStateOf(IntSize.Zero)

    fun baseScale(vp: IntSize = viewport): Float {
        if (vp.width <= 0 || vp.height <= 0) return 0.5f
        return min(vp.width / WORLD_WIDTH, vp.height / WORLD_HEIGHT)
    }

    fun screenToWorld(point: Offset, vp: IntSize = viewport): Offset {
        val s = baseScale(vp) * zoom
        if (s <= 0f) return Offset(500f, 380f)
        return Offset(
            (point.x - vp.width / 2f - offset.x) / s + 500f,
            (point.y - vp.height / 2f - offset.y) / s + 380f,
        )
    }

    fun worldToScreen(x: Float, y: Float, vp: IntSize = viewport): Offset {
        val s = baseScale(vp) * zoom
        return Offset(
            vp.width / 2f + offset.x + (x - 500f) * s,
            vp.height / 2f + offset.y + (y - 380f) * s,
        )
    }

    fun onGesture(centroid: Offset, pan: Offset, zoomChange: Float) {
        if (viewport.width == 0 || viewport.height == 0) return
        val vp = viewport
        val oldScale = baseScale(vp) * zoom
        val newZoom = (zoom * zoomChange).coerceIn(MIN_ZOOM, MAX_ZOOM)
        val newScale = baseScale(vp) * newZoom
        val worldX = (centroid.x - vp.width / 2f - offset.x) / oldScale + 500f
        val worldY = (centroid.y - vp.height / 2f - offset.y) / oldScale + 380f
        var newOffset = Offset(
            centroid.x - vp.width / 2f - (worldX - 500f) * newScale + pan.x,
            centroid.y - vp.height / 2f - (worldY - 380f) * newScale + pan.y,
        )
        zoom = newZoom
        newOffset = clampOffset(newOffset, newZoom, vp)
        offset = newOffset
    }

    fun zoomBy(factor: Float) {
        val vp = viewport
        if (vp.width == 0) return
        onGesture(Offset(vp.width / 2f, vp.height / 2f), Offset.Zero, factor)
    }

    fun reset() {
        zoom = 1.45f
        offset = Offset.Zero
    }

    private fun clampOffset(value: Offset, z: Float, vp: IntSize): Offset {
        val s = baseScale(vp) * z
        val maxX = max(0f, (WORLD_WIDTH * s - vp.width) / 2f) + vp.width * 0.32f
        val maxY = max(0f, (WORLD_HEIGHT * s - vp.height) / 2f) + vp.height * 0.32f
        return Offset(value.x.coerceIn(-maxX, maxX), value.y.coerceIn(-maxY, maxY))
    }

    /** Expressive spring flight to a world point. [verticalBias] shifts the target up (-) or down (+). */
    suspend fun focusOn(x: Float, y: Float, targetZoom: Float = 2.15f, verticalBias: Float = -0.06f) {
        val vp = viewport
        if (vp.width == 0 || vp.height == 0) return
        val startZoom = zoom
        val startOffset = offset
        val endZoom = targetZoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
        val s = baseScale(vp) * endZoom
        val rawEnd = Offset(
            -(x - 500f) * s,
            -(y - 380f) * s + verticalBias * vp.height,
        )
        val endOffset = clampOffset(rawEnd, endZoom, vp)
        animate(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.8f, stiffness = 380f),
        ) { t, _ ->
            zoom = lerp(startZoom, endZoom, t)
            offset = Offset(lerp(startOffset.x, endOffset.x, t), lerp(startOffset.y, endOffset.y, t))
        }
    }

    /** Fits a world-space bounding box into the viewport with comfortable padding. */
    suspend fun focusBounds(
        minX: Float,
        minY: Float,
        maxX: Float,
        maxY: Float,
        fillX: Float = 0.74f,
        fillY: Float = 0.68f,
        verticalBias: Float = -0.03f,
    ) {
        val vp = viewport
        if (vp.width == 0 || vp.height == 0) return
        val base = baseScale(vp)
        val bw = (maxX - minX).coerceAtLeast(70f)
        val bh = (maxY - minY).coerceAtLeast(70f)
        val target = min(vp.width * fillX / (bw * base), vp.height * fillY / (bh * base)).coerceIn(MIN_ZOOM, 3.6f)
        focusOn((minX + maxX) / 2f, (minY + maxY) / 2f, target, verticalBias)
    }

    companion object {
        const val WORLD_WIDTH = 1000f
        const val WORLD_HEIGHT = 760f
        const val MIN_ZOOM = 0.9f
        const val MAX_ZOOM = 6f
    }
}

enum class MapMarkerKind { PLACE, STOP, STOP_DOT, START, END, USER, VEHICLE }

data class MapMarker(
    val id: String,
    val x: Float,
    val y: Float,
    val kind: MapMarkerKind,
    val title: String,
    val icon: ImageVector? = null,
    val letter: String? = null,
    val showLabel: Boolean = false,
    val selected: Boolean = false,
    val tint: Color? = null,
)

data class MapRouteOverlay(
    val points: List<Pair<Float, Float>>,
    val color: Color,
    val primary: Boolean = true,
    val dashed: Boolean = false,
)

private data class RouteGeometry(val points: List<Offset>, val length: Float)

/**
 * Offline stylized city map: parks, river, кварталы, roads, labels, route overlays and tappable markers.
 */
@Composable
fun CityMap(
    camera: MapCameraState,
    style: MapRenderStyle,
    modifier: Modifier = Modifier,
    markers: List<MapMarker> = emptyList(),
    routes: List<MapRouteOverlay> = emptyList(),
    showTraffic: Boolean = false,
    showLabels: Boolean = true,
    onMarkerClick: ((MapMarker) -> Unit)? = null,
    onMapTap: ((Float, Float) -> Unit)? = null,
) {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val scheme = MaterialTheme.colorScheme
    val markerList = remember(markers) { markers.sortedBy { if (it.selected) 1 else 0 } }
    val routePaths = remember(routes) {
        routes.map { r -> r to smoothPath(r.points) }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(0.dp))
            .background(style.land)
            .onSizeChanged { camera.viewport = it },
    ) {
        androidx.compose.foundation.Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(camera) {
                    detectTapGestures(
                        onTap = { onMapTap?.invoke(camera.screenToWorld(it).x, camera.screenToWorld(it).y) },
                        onDoubleTap = { camera.onGesture(it, Offset.Zero, 1.55f) },
                    )
                }
                .pointerInput(camera) {
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        camera.onGesture(centroid, pan, zoom)
                    }
                },
        ) {
            val vp = IntSize(size.width.roundToInt(), size.height.roundToInt())
            val s = camera.baseScale(vp) * camera.zoom
            if (s <= 0f) return@Canvas
            val tx = vp.width / 2f + camera.offset.x - 500f * s
            val ty = vp.height / 2f + camera.offset.y - 380f * s

            drawRect(style.land)

            withTransform({
                translate(tx, ty)
                scale(s, s, pivot = Offset.Zero)
            }) {
                drawParks(style)
                drawWater(style)
                if (!style.schematic) drawBlocks(style)
                drawRoads(style, showTraffic)
                routePaths.forEach { (overlay, path) ->
                    drawRouteOverlay(overlay, path, style, s)
                }
            }

            if (showLabels) {
                drawMapLabels(textMeasurer, camera, style, vp, tx, ty, s)
            }
        }

        // Markers live in a custom Layout so only placement (not composition) reacts to pan/zoom.
        Layout(
            modifier = Modifier.fillMaxSize(),
            content = {
                markerList.forEach { marker ->
                    key(marker.id) {
                        MapMarkerView(
                            marker = marker,
                            onClick = { onMarkerClick?.invoke(marker) },
                        )
                    }
                }
            },
        ) { measurables, constraints ->
            val placeables = measurables.map { it.measure(Constraints()) }
            val width = constraints.maxWidth
            val height = constraints.maxHeight
            layout(width, height) {
                val vp = IntSize(width, height)
                val anchorPx = with(density) { 22.dp.roundToPx() }
                placeables.forEachIndexed { index, placeable ->
                    val marker = markerList[index]
                    val pos = camera.worldToScreen(marker.x, marker.y, vp)
                    placeable.place(
                        x = pos.x.roundToInt() - placeable.width / 2,
                        y = pos.y.roundToInt() - anchorPx,
                    )
                }
            }
        }
    }
}

@Composable
private fun MapMarkerView(
    marker: MapMarker,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val selected = marker.selected
    val pinSize by androidx.compose.animation.core.animateDpAsState(
        targetValue = when {
            marker.kind == MapMarkerKind.USER -> 0.dp
            marker.kind == MapMarkerKind.VEHICLE -> if (selected) 46.dp else 32.dp
            marker.kind == MapMarkerKind.STOP_DOT -> if (selected) 24.dp else 14.dp
            selected -> 44.dp
            marker.kind == MapMarkerKind.START || marker.kind == MapMarkerKind.END -> 38.dp
            else -> 34.dp
        },
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 380f),
        label = "pinSize",
    )
    val containerTarget = when (marker.kind) {
        MapMarkerKind.PLACE -> if (selected) scheme.primary else scheme.surfaceContainerLowest
        MapMarkerKind.STOP -> when {
            selected -> scheme.primary
            marker.tint != null -> scheme.surfaceContainerLowest
            else -> scheme.secondaryContainer
        }
        MapMarkerKind.STOP_DOT -> if (selected) scheme.primary else scheme.surfaceContainerLowest
        MapMarkerKind.START -> scheme.primary
        MapMarkerKind.END -> scheme.tertiary
        MapMarkerKind.USER -> scheme.primary
        MapMarkerKind.VEHICLE -> marker.tint ?: scheme.primary
    }
    val contentTarget = when (marker.kind) {
        MapMarkerKind.PLACE -> if (selected) scheme.onPrimary else (marker.tint ?: scheme.onSurface)
        MapMarkerKind.STOP -> when {
            selected -> scheme.onPrimary
            marker.tint != null -> marker.tint
            else -> scheme.onSecondaryContainer
        }
        MapMarkerKind.STOP_DOT -> if (selected) scheme.onPrimary else scheme.primary
        MapMarkerKind.START -> scheme.onPrimary
        MapMarkerKind.END -> scheme.onTertiary
        MapMarkerKind.USER -> scheme.onPrimary
        MapMarkerKind.VEHICLE -> (marker.tint ?: scheme.primary).onColor()
    }
    val container by animateColorAsState(
        targetValue = containerTarget,
        animationSpec = spring(dampingRatio = 1f, stiffness = 1600f),
        label = "pinContainer",
    )
    val content by animateColorAsState(
        targetValue = contentTarget,
        animationSpec = spring(dampingRatio = 1f, stiffness = 1600f),
        label = "pinContent",
    )
    val showLabel = (selected || marker.showLabel) && marker.kind != MapMarkerKind.STOP_DOT

    Column(
        modifier = Modifier.width(IntrinsicSize.Max),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(44.dp),
            contentAlignment = Alignment.Center,
        ) {
            when (marker.kind) {
                MapMarkerKind.USER -> {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(scheme.primary.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(scheme.primary)
                                .padding(3.dp)
                                .clip(CircleShape)
                                .background(scheme.onPrimary),
                        )
                    }
                }

                else -> {
                    Surface(
                        onClick = onClick,
                        selected = selected,
                        modifier = Modifier.size(pinSize),
                        shape = when (marker.kind) {
                            MapMarkerKind.STOP -> RoundedCornerShape(12.dp)
                            MapMarkerKind.VEHICLE -> RoundedCornerShape(14.dp)
                            else -> CircleShape
                        },
                        color = container,
                        contentColor = content,
                        shadowElevation = if (selected) 8.dp else 4.dp,
                        tonalElevation = 0.dp,
                        border = BorderStroke(
                            width = when {
                                marker.kind == MapMarkerKind.VEHICLE -> if (selected) 2.5.dp else 1.5.dp
                                marker.kind == MapMarkerKind.STOP_DOT -> 2.5.dp
                                selected -> 0.dp
                                else -> 1.dp
                            },
                            color = when {
                                marker.kind == MapMarkerKind.VEHICLE -> scheme.surfaceContainerLowest.copy(alpha = 0.95f)
                                marker.kind == MapMarkerKind.STOP_DOT -> if (selected) scheme.surfaceContainerLowest else scheme.primary
                                selected -> Color.Transparent
                                marker.kind == MapMarkerKind.PLACE -> scheme.outlineVariant
                                marker.tint != null -> marker.tint.copy(alpha = 0.45f)
                                else -> scheme.outlineVariant.copy(alpha = 0.7f)
                            },
                        ),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            when {
                                marker.letter != null -> Text(
                                    text = marker.letter,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                                marker.icon != null -> Icon(
                                    imageVector = marker.icon,
                                    contentDescription = marker.title,
                                    modifier = Modifier.size(
                                        when {
                                            marker.kind == MapMarkerKind.VEHICLE -> if (selected) 25.dp else 21.dp
                                            selected -> 23.dp
                                            else -> 18.dp
                                        },
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }
        if (showLabel && marker.kind != MapMarkerKind.USER) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (selected) scheme.inverseSurface else scheme.surfaceContainerLowest.copy(alpha = 0.96f),
                contentColor = if (selected) scheme.inverseOnSurface else scheme.onSurface,
                shadowElevation = 2.dp,
            ) {
                Text(
                    text = marker.title,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .widthIn(max = 148.dp)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// World drawing
// ---------------------------------------------------------------------------

private fun smoothPath(points: List<Pair<Float, Float>>): Path {
    val path = Path()
    if (points.isEmpty()) return path
    val pts = points.map { Offset(it.first, it.second) }
    path.moveTo(pts[0].x, pts[0].y)
    if (pts.size == 1) return path
    if (pts.size == 2) {
        path.lineTo(pts[1].x, pts[1].y)
        return path
    }
    for (i in 1 until pts.size - 1) {
        val mid = Offset((pts[i].x + pts[i + 1].x) / 2f, (pts[i].y + pts[i + 1].y) / 2f)
        path.quadraticTo(pts[i].x, pts[i].y, mid.x, mid.y)
    }
    val last = pts.last()
    path.lineTo(last.x, last.y)
    return path
}

private fun closedSmoothPath(points: List<Pair<Float, Float>>): Path {
    if (points.isEmpty()) return Path()
    val pts = points.map { Offset(it.first, it.second) }
    val path = Path()
    val last = pts.last()
    val first = pts.first()
    path.moveTo((last.x + first.x) / 2f, (last.y + first.y) / 2f)
    for (i in pts.indices) {
        val current = pts[i]
        val next = pts[(i + 1) % pts.size]
        val mid = Offset((current.x + next.x) / 2f, (current.y + next.y) / 2f)
        path.quadraticTo(current.x, current.y, mid.x, mid.y)
    }
    path.close()
    return path
}

private fun DrawScope.drawParks(style: MapRenderStyle) {
    MapData.parks.forEach { park ->
        val path = closedSmoothPath(park.points)
        drawPath(path, style.park)
        drawPath(
            path = path,
            color = style.parkStroke,
            style = Stroke(width = if (style.schematic) 1.6f else 1.2f, join = StrokeJoin.Round),
        )
        if (!style.schematic) {
            // A few stylised tree crowns to give parks texture.
            park.points.forEachIndexed { i, p ->
                if (i % 2 == 0) {
                    drawCircle(
                        color = style.parkStroke.copy(alpha = 0.28f),
                        radius = 3.4f,
                        center = Offset(p.first, p.second),
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawWater(style: MapRenderStyle) {
    MapData.waterBodies.forEach { body ->
        val path = smoothPath(body.points)
        drawPath(
            path = path,
            color = style.waterStroke,
            style = Stroke(width = body.width + 1.4f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawPath(
            path = path,
            color = style.water,
            style = Stroke(width = body.width, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawPath(
            path = path,
            color = style.waterHighlight.copy(alpha = 0.55f),
            style = Stroke(
                width = body.width * 0.32f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}

private fun DrawScope.drawBlocks(style: MapRenderStyle) {
    MapData.blocks.forEach { block ->
        val color = when (block.kind) {
            MapData.BuildingKind.RESIDENTIAL -> style.blockResidential
            MapData.BuildingKind.COMMERCIAL -> style.blockCommercial
            MapData.BuildingKind.INDUSTRIAL -> style.blockIndustrial
            MapData.BuildingKind.CULTURAL -> style.blockCultural
        }
        drawRoundRect(
            color = color,
            topLeft = Offset(block.x, block.y),
            size = Size(block.w, block.h),
            cornerRadius = CornerRadius(2.6f, 2.6f),
        )
        drawRoundRect(
            color = style.blockStroke,
            topLeft = Offset(block.x, block.y),
            size = Size(block.w, block.h),
            cornerRadius = CornerRadius(2.6f, 2.6f),
            style = Stroke(width = 0.6f),
        )
    }
}

private fun DrawScope.drawRoads(style: MapRenderStyle, showTraffic: Boolean) {
    val roads = MapData.roads.filter { road ->
        if (!style.schematic) true
        else road.kind == MapData.RoadKind.HIGHWAY || road.kind == MapData.RoadKind.ARTERIAL ||
            road.kind == MapData.RoadKind.EMBANKMENT
    }
    // 1. Casing pass.
    roads.forEach { road ->
        val width = roadWidth(road.kind, style)
        drawPath(
            path = smoothPath(road.points),
            color = style.roadCasing,
            style = Stroke(width = width + 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
    // 2. Core pass.
    roads.forEach { road ->
        val width = roadWidth(road.kind, style)
        val color = when (road.kind) {
            MapData.RoadKind.HIGHWAY -> style.roadHighway
            MapData.RoadKind.ARTERIAL -> style.roadArterial
            MapData.RoadKind.STREET -> style.roadStreet
            MapData.RoadKind.EMBANKMENT -> style.roadEmbankment
        }
        drawPath(
            path = smoothPath(road.points),
            color = color,
            style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
    // 3. Traffic layer (deterministic per road, like a live feed).
    if (showTraffic) {
        roads.forEachIndexed { index, road ->
            if (road.kind == MapData.RoadKind.STREET || road.kind == MapData.RoadKind.EMBANKMENT) return@forEachIndexed
            val bucket = (road.name.hashCode() and 0x7fffffff) % 5
            val color = when (bucket) {
                0 -> style.trafficHeavy
                1, 2 -> style.trafficMedium
                else -> style.trafficFree
            }
            val width = roadWidth(road.kind, style)
            drawPath(
                path = smoothPath(road.points),
                color = color.copy(alpha = 0.62f),
                style = Stroke(
                    width = (width * 0.24f).coerceAtLeast(0.9f),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 9f), (index * 3f) % 9f),
                ),
            )
        }
    }
}

private fun roadWidth(kind: MapData.RoadKind, style: MapRenderStyle): Float = when (kind) {
    MapData.RoadKind.HIGHWAY -> if (style.schematic) 6.5f else 11f
    MapData.RoadKind.ARTERIAL -> if (style.schematic) 4.8f else 8f
    MapData.RoadKind.STREET -> 4.6f
    MapData.RoadKind.EMBANKMENT -> 5.4f
}

private fun DrawScope.drawRouteOverlay(
    overlay: MapRouteOverlay,
    path: Path,
    style: MapRenderStyle,
    pixelScale: Float,
) {
    if (overlay.points.size < 2) return
    val coreWidth = (if (overlay.primary) 8.5f else 5.5f) / pixelScale
    val casingWidth = coreWidth + 4.5f / pixelScale
    drawPath(
        path = path,
        color = style.routeCasing.copy(alpha = if (overlay.primary) 0.96f else 0.65f),
        style = Stroke(
            width = casingWidth,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
            pathEffect = if (overlay.dashed) PathEffect.dashPathEffect(floatArrayOf(18f / pixelScale, 12f / pixelScale)) else null,
        ),
    )
    drawPath(
        path = path,
        color = overlay.color.copy(alpha = if (overlay.primary) 1f else 0.72f),
        style = Stroke(
            width = coreWidth,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
            pathEffect = if (overlay.dashed) PathEffect.dashPathEffect(floatArrayOf(18f / pixelScale, 12f / pixelScale)) else null,
        ),
    )
}

private fun DrawScope.drawMapLabels(
    textMeasurer: TextMeasurer,
    camera: MapCameraState,
    style: MapRenderStyle,
    vp: IntSize,
    tx: Float,
    ty: Float,
    s: Float,
) {
    fun screen(x: Float, y: Float) = Offset(tx + x * s, ty + y * s)
    val zoom = camera.zoom
    val placed = mutableListOf<Rect>()
    val margin = 6f

    fun drawLabel(
        text: String,
        center: Offset,
        textStyle: TextStyle,
        alpha: Float = 1f,
        yOffset: Float = 0f,
    ): Boolean {
        val layout = textMeasurer.measure(text, textStyle)
        val w = layout.size.width.toFloat()
        val h = layout.size.height.toFloat()
        val left = center.x - w / 2f
        val top = center.y - h / 2f + yOffset
        if (left < margin || top < margin || left + w > vp.width - margin || top + h > vp.height - margin) return false
        val rect = Rect(left, top, left + w, top + h)
        if (placed.any { it.overlaps(rect.inflate(9f)) }) return false
        placed.add(rect)
        drawText(layout, topLeft = Offset(left, top), alpha = alpha)
        return true
    }

    // River.
    if (zoom >= 1.1f) {
        val river = MapData.waterBodies.firstOrNull()
        if (river != null && river.points.size > 13) {
            val a = river.points[10]
            val b = river.points[13]
            val mid = Offset((a.first + b.first) / 2f, (a.second + b.second) / 2f + 1.5f)
            drawLabel(
                text = "Москва-река",
                center = screen(mid.x, mid.y),
                textStyle = TextStyle(
                    color = style.waterLabel.copy(alpha = 0.92f),
                    fontSize = 10.sp,
                    fontStyle = FontStyle.Italic,
                    fontWeight = FontWeight.SemiBold,
                ),
            )
        }
    }

    // Main road names — placed first among equal-priority labels, collisions are skipped.
    if (zoom >= 1.28f) {
        var drawn = 0
        MapData.roads.forEach { road ->
            if (road.kind != MapData.RoadKind.HIGHWAY && road.kind != MapData.RoadKind.ARTERIAL) return@forEach
            if (drawn >= 12) return@forEach
            val pts = road.points
            if (pts.size < 2) return@forEach
            val midIndex = pts.size / 2
            val midX = (pts[midIndex - 1].first + pts[midIndex].first) / 2f
            val midY = (pts[midIndex - 1].second + pts[midIndex].second) / 2f
            val placedOk = drawLabel(
                text = road.name,
                center = screen(midX, midY),
                textStyle = TextStyle(
                    color = style.roadLabel.copy(alpha = 0.88f),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Medium,
                ),
                yOffset = -5f,
            )
            if (placedOk) drawn++
        }
    }

    // Parks.
    if (zoom >= 0.98f) {
        MapData.parks.forEach { park ->
            val cx = park.points.sumOf { it.first.toDouble() }.toFloat() / park.points.size
            val cy = park.points.sumOf { it.second.toDouble() }.toFloat() / park.points.size
            drawLabel(
                text = park.name,
                center = screen(cx, cy),
                textStyle = TextStyle(
                    color = style.parkLabel.copy(alpha = 0.92f),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                alpha = if (zoom < 1.15f) 0.8f else 0.95f,
            )
        }
    }
}

private data class Rect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    fun overlaps(other: Rect): Boolean =
        left < other.right && right > other.left && top < other.bottom && bottom > other.top

    fun inflate(px: Float): Rect = Rect(left - px, top - px, right + px, bottom + px)
}
