package com.sputnik.maps.ui.map

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sputnik.maps.data.MetroData
import com.sputnik.maps.data.MetroLine
import com.sputnik.maps.data.MetroStation
import com.sputnik.maps.ui.components.onColor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private data class StationEntry(val line: MetroLine, val station: MetroStation)

/**
 * Interactive schematic metro map. Lines are drawn in world coordinates; labels and hit-testing
 * work in screen pixels so text stays crisp at any zoom.
 */
@Composable
fun MetroMap(
    camera: MapCameraState,
    activeLineId: String?,
    selectedStationId: String?,
    modifier: Modifier = Modifier,
    onStationClick: (MetroStation) -> Unit,
    onMapTap: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < 0.4f
    val paper = if (dark) Color(0xFF0E1518) else scheme.surfaceContainerLowest
    val textMeasurer = rememberTextMeasurer()
    val entries = remember {
        MetroData.lines.flatMap { line -> line.stations.map { StationEntry(line, it) } }
    }
    val activeLine = remember(activeLineId) { activeLineId?.let { MetroData.lineById(it) } }
    val selectedEntry = remember(selectedStationId) {
        entries.firstOrNull { it.station.id == selectedStationId }
    }
    val pulse by rememberInfiniteTransition(label = "metroPulse").animateFloat(
        initialValue = 0.8f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(tween(1300), RepeatMode.Reverse),
        label = "pulse",
    )

    Box(
        modifier = modifier
            .background(paper)
            .onSizeChanged { camera.viewport = it },
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(camera, activeLineId) {
                    detectTapGestures { tap ->
                        val vp = camera.viewport
                        if (vp.width == 0) {
                            onMapTap()
                            return@detectTapGestures
                        }
                        val s = camera.baseScale(vp) * camera.zoom
                        val world = camera.screenToWorld(tap)
                        val thresholdWorld = with(this) { 26.dp.toPx() } / s
                        val candidate = entries
                            .asSequence()
                            .filter { activeLine == null || it.line.id == activeLine.id || it.station.isInterchange }
                            .minByOrNull { entry ->
                                val d = hypot((entry.station.x - world.x).toDouble(), (entry.station.y - world.y).toDouble())
                                // Slight preference for the active line and interchanges.
                                d - (if (entry.line.id == activeLine?.id) 1.0 else 0.0)
                            }
                        if (candidate != null) {
                            val d = hypot((candidate.station.x - world.x).toDouble(), (candidate.station.y - world.y).toDouble())
                            if (d <= thresholdWorld) onStationClick(candidate.station) else onMapTap()
                        } else {
                            onMapTap()
                        }
                    }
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

            // Paper with a soft vignette and a dotted grid.
            drawRect(paper)
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(scheme.primaryContainer.copy(alpha = if (dark) 0.10f else 0.22f), Color.Transparent),
                    center = Offset(vp.width * 0.5f + camera.offset.x * 0.25f, vp.height * 0.42f),
                    radius = max(vp.width, vp.height) * 0.72f,
                ),
            )
            val dotSpacing = 26.dp.toPx()
            val dotRadius = 1.05.dp.toPx()
            val startX = ((tx % dotSpacing) + dotSpacing) % dotSpacing
            val startY = ((ty % dotSpacing) + dotSpacing) % dotSpacing
            var gx = startX
            while (gx < size.width) {
                var gy = startY
                while (gy < size.height) {
                    drawCircle(scheme.outlineVariant.copy(alpha = if (dark) 0.35f else 0.45f), dotRadius, Offset(gx, gy))
                    gy += dotSpacing
                }
                gx += dotSpacing
            }

            withTransform({
                translate(tx, ty)
                scale(s, s, pivot = Offset.Zero)
            }) {
                // 1. Inactive lines.
                MetroData.lines.forEach { line ->
                    if (line.id == activeLineId) return@forEach
                    val dimmed = activeLineId != null
                    drawMetroLine(line, s, dim = dimmed)
                }
                // 2. Active line on top of everything.
                activeLine?.let { line ->
                    drawLineCasing(line, s, paper)
                    drawMetroLine(line, s, dim = false, lineWidthDp = 10.5f)
                }
                // 3. Station nodes.
                entries.forEach { entry ->
                    val isActiveLine = activeLine == null || entry.line.id == activeLine.id
                    val dimmed = activeLine != null && !isActiveLine && !entry.station.isInterchange
                    val alpha = when {
                        dimmed -> 0.22f
                        activeLine != null && !isActiveLine -> 0.45f
                        else -> 1f
                    }
                    drawStationNode(entry, s, alpha, paper)
                }
                // 4. Selected station pulse + marker.
                selectedEntry?.let { entry ->
                    val color = Color(entry.line.color)
                    val p = Offset(entry.station.x, entry.station.y)
                    drawCircle(color.copy(alpha = 0.24f), radius = (15f * pulse).dp.toPx() / s, center = p)
                }
            }

            // 5. Selected pulse uses screen px so it stays crisp.
            selectedEntry?.let { entry ->
                val color = Color(entry.line.color)
                val sp = Offset(tx + entry.station.x * s, ty + entry.station.y * s)
                drawCircle(color.copy(alpha = 0.20f), radius = 21.dp.toPx() * pulse, center = sp)
                drawCircle(color.copy(alpha = 0.95f), radius = 9.dp.toPx(), center = sp)
                drawCircle(paper, radius = 3.2.dp.toPx(), center = sp)
            }

            // 6. Labels in screen space with collision avoidance.
            drawMetroLabels(
                textMeasurer = textMeasurer,
                entries = entries,
                activeLine = activeLine,
                selectedEntry = selectedEntry,
                camera = camera,
                vp = vp,
                tx = tx,
                ty = ty,
                s = s,
                paper = paper,
                dark = dark,
                scheme = scheme,
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLineCasing(line: MetroLine, s: Float, paper: Color) {
    val path = metroLinePath(line) ?: return
    val widthPx = 14.dp.toPx() / s
    drawPath(
        path = path,
        color = paper,
        style = Stroke(width = widthPx, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMetroLine(
    line: MetroLine,
    s: Float,
    dim: Boolean,
    lineWidthDp: Float = 7.5f,
) {
    val path = metroLinePath(line) ?: return
    val widthPx = lineWidthDp.dp.toPx() / s
    drawPath(
        path = path,
        color = Color(line.color).copy(alpha = if (dim) 0.18f else 1f),
        style = Stroke(width = widthPx, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

private fun metroLinePath(line: MetroLine): Path? {
    val stations = line.stations
    if (stations.isEmpty()) return null
    val path = Path()
    path.moveTo(stations[0].x, stations[0].y)
    for (i in 1 until stations.size) {
        path.lineTo(stations[i].x, stations[i].y)
    }
    if (line.isCircle) path.close()
    return path
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStationNode(
    entry: StationEntry,
    s: Float,
    alpha: Float,
    paper: Color,
) {
    val station = entry.station
    val color = Color(entry.line.color)
    val radius = (if (station.isInterchange) 6.4f else 5.0f).dp.toPx() / s
    val ring = 2.6f.dp.toPx() / s
    val center = Offset(station.x, station.y)
    drawCircle(
        color = paper.copy(alpha = 0.4f * alpha),
        radius = radius + 2.2f.dp.toPx() / s,
        center = center + Offset(0f, 0.7f.dp.toPx() / s),
    )
    drawCircle(
        color = paper.copy(alpha = alpha),
        radius = radius,
        center = center,
    )
    drawCircle(
        color = color.copy(alpha = alpha),
        radius = radius,
        center = center,
        style = Stroke(width = ring),
    )
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMetroLabels(
    textMeasurer: TextMeasurer,
    entries: List<StationEntry>,
    activeLine: MetroLine?,
    selectedEntry: StationEntry?,
    camera: MapCameraState,
    vp: IntSize,
    tx: Float,
    ty: Float,
    s: Float,
    paper: Color,
    dark: Boolean,
    scheme: androidx.compose.material3.ColorScheme,
) {
    val zoom = camera.zoom
    val padH = 5.dp.toPx()
    val padV = 2.5.dp.toPx()
    val placed = mutableListOf<Rect>()
    val bubbles = mutableListOf<Pair<StationEntry, Rect>>()

    fun eligible(entry: StationEntry): Boolean {
        if (selectedEntry != null && entry.station.id == selectedEntry.station.id) return true
        if (activeLine != null) {
            if (entry.line.id != activeLine.id) return false
            return zoom >= 1.05f || entry.station.isInterchange || selectedEntry == null
        }
        return zoom >= 1.38f && entry.station.name in MetroData.interchangeNames && entry.station.isInterchange
    }

    // Selected station label goes last, and gets priority for collisions.
    val candidates = entries.filter { eligible(it) && it.station.id != selectedEntry?.station?.id }
        .sortedWith(compareBy({ if (activeLine != null && it.line.id == activeLine.id) 0 else 1 }, { it.station.id }))

    fun measureAndPlace(entry: StationEntry, force: Boolean): Rect? {
        val station = entry.station
        val isSelected = selectedEntry != null && entry.station.id == selectedEntry.station.id
        val sp = Offset(tx + station.x * s, ty + station.y * s)
        if (!force && (sp.x < -80f || sp.x > vp.width + 80f || sp.y < -40f || sp.y > vp.height + 40f)) return null
        val lineColor = Color(entry.line.color)
        val textColor = if (isSelected) lineColor.onColor() else if (dark) scheme.onSurface else scheme.onSurface
        val layout = textMeasurer.measure(
            text = station.name,
            style = TextStyle(
                fontSize = 10.5.sp,
                lineHeight = 13.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = textColor,
            ),
            maxLines = 1,
        )
        val w = layout.size.width + padH * 2
        val h = layout.size.height + padV * 2
        val gap = 9.dp.toPx()
        val margin = 5.dp.toPx()
        val maxLeft = (vp.width - w - margin).coerceAtLeast(margin)
        val maxTop = (vp.height - h - margin).coerceAtLeast(margin)
        val rawCandidates = listOf(
            Offset(sp.x + gap, sp.y - h / 2f),
            Offset(sp.x - gap - w, sp.y - h / 2f),
            Offset(sp.x - w / 2f, sp.y - gap - h),
            Offset(sp.x - w / 2f, sp.y + gap),
        )
        var chosen: Rect? = null
        for (raw in rawCandidates) {
            val rect = Rect(raw.x, raw.y, raw.x + w, raw.y + h)
            val inside = rect.left >= margin && rect.top >= margin && rect.right <= vp.width - margin && rect.bottom <= vp.height - margin
            if (!inside && !force) continue
            if (placed.any { it.overlaps(rect.inflate(2.5.dp.toPx())) }) continue
            chosen = rect
            break
        }
        if (chosen == null && !force) return null
        val rect = chosen ?: run {
            val left = (sp.x + gap).coerceIn(margin, maxLeft)
            val top = (sp.y - h / 2f).coerceIn(margin, maxTop)
            Rect(left, top, left + w, top + h)
        }
        val bg = when {
            isSelected -> lineColor
            activeLine != null && entry.line.id == activeLine.id -> if (dark) scheme.surfaceContainerHigh.copy(alpha = 0.94f) else paper.copy(alpha = 0.94f)
            else -> if (dark) scheme.surfaceContainerHigh.copy(alpha = 0.9f) else paper.copy(alpha = 0.9f)
        }
        drawRoundRect(
            color = bg,
            topLeft = Offset(rect.left, rect.top),
            size = Size(rect.width, rect.height),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
        )
        if (!isSelected) {
            drawRoundRect(
                color = lineColor.copy(alpha = 0.28f),
                topLeft = Offset(rect.left, rect.top),
                size = Size(rect.width, rect.height),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                style = Stroke(width = 1.dp.toPx()),
            )
        }
        drawText(layout, topLeft = Offset(rect.left + padH, rect.top + padV))
        placed.add(rect)
        bubbles.add(entry to rect)
        return rect
    }

    candidates.forEach { entry -> measureAndPlace(entry, force = false) }
    selectedEntry?.let { entry -> measureAndPlace(entry, force = true) }
}

private fun Color.luminance(): Float {
    fun channel(c: Float): Float = if (c <= 0.03928f) c / 12.92f else Math.pow(((c + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
    return 0.2126f * channel(red) + 0.7152f * channel(green) + 0.0722f * channel(blue)
}

private fun Rect.overlaps(other: Rect): Boolean =
    left < other.right && right > other.left && top < other.bottom && bottom > other.top

private fun Rect.inflate(px: Float): Rect = Rect(left - px, top - px, right + px, bottom + px)
