package com.mapsd3.ui.map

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
import androidx.compose.material3.ColorScheme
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mapsd3.data.MetroData
import com.mapsd3.data.MetroLine
import com.mapsd3.data.MetroStation
import com.mapsd3.metro.MetroColorContrast
import com.mapsd3.metro.MetroHitCandidate
import com.mapsd3.metro.MetroHitPolicy
import com.mapsd3.metro.MetroHubLayout
import com.mapsd3.metro.MetroHubNode
import com.mapsd3.metro.MetroReadabilityPolicy
import com.mapsd3.metro.MetroZoomTier
import com.mapsd3.metro.toArgbLong
import kotlin.math.max
import kotlin.math.roundToInt

private const val BASE_LINE_WIDTH_DP = 7.5f

private data class LabelPalette(
    val plate: Color,
    val halo: Color,
    val text: Color,
    val selectedPlate: Color,
    val selectedText: Color,
    val selectedBorder: Color,
)

/**
 * Interactive schematic metro map.
 *
 * Lines are drawn in world coordinates; labels, hit-testing and hub offsets work in screen pixels
 * so text and controls stay crisp at any zoom. Readability is split into zoom tiers
 * ([MetroReadabilityPolicy]) with halos around labels, collision avoidance, line casings and
 * one hub marker + one label per interchange node ([MetroHubLayout]).
 */
@Composable
fun MetroMap(
    camera: MapCameraState,
    activeLineId: String?,
    selectedStationId: String?,
    modifier: Modifier = Modifier,
    onStationClick: (MetroStation) -> Unit,
    onMapTap: () -> Unit,
    lines: List<MetroLine> = MetroData.lines,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MetroColorContrast.isDark(scheme.surface.toArgbLong())
    val paper = if (dark) Color(0xFF0E1518) else scheme.surfaceContainerLowest
    val paperArgb = paper.toArgbLong()
    val textMeasurer = rememberTextMeasurer()

    val hubs = remember(lines) { MetroHubLayout.build(lines) }
    val stationsById = remember(lines) {
        lines.asSequence().flatMap { it.stations.asSequence() }.associateBy { it.id }
    }
    val hubByStationId = remember(hubs) {
        buildMap<String, MetroHubNode> {
            hubs.forEach { hub -> hub.members.forEach { member -> put(member.stationId, hub) } }
        }
    }
    val lineColors = remember(lines, paper, dark) {
        lines.associate { line ->
            line.id to Color(
                MetroColorContrast.ensureContrast(
                    color = line.color,
                    background = paperArgb,
                    minRatio = MetroColorContrast.MIN_LINE_CONTRAST,
                    darkTheme = dark,
                ),
            )
        }
    }
    val activeLine = remember(lines, activeLineId) {
        activeLineId?.let { id -> lines.firstOrNull { it.id == id || it.number == id } }
    }
    val selectedHub = selectedStationId?.let { hubByStationId[it] }
    val selectedMemberIndex = selectedHub?.members?.indexOfFirst { it.stationId == selectedStationId } ?: -1

    val palette = LabelPalette(
        plate = paper.copy(alpha = 0.87f),
        halo = paper,
        text = scheme.onSurface,
        selectedPlate = scheme.primaryContainer.copy(alpha = 0.97f),
        selectedText = scheme.onPrimaryContainer,
        selectedBorder = scheme.primary,
    )
    val labelCache = remember(textMeasurer) { mutableMapOf<Pair<String, Boolean>, TextLayoutResult>() }

    val pulse by rememberInfiniteTransition(label = "metroPulse").animateFloat(
        initialValue = 0.85f,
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
                .pointerInput(camera, activeLineId, lines) {
                    detectTapGestures { tap ->
                        val vp = camera.viewport
                        if (vp.width == 0 || vp.height == 0) {
                            onMapTap()
                            return@detectTapGestures
                        }
                        val s = camera.baseScale(vp) * camera.zoom
                        if (s <= 0f) {
                            onMapTap()
                            return@detectTapGestures
                        }
                        val tx = vp.width / 2f + camera.offset.x - 500f * s
                        val ty = vp.height / 2f + camera.offset.y - 380f * s
                        val tier = MetroReadabilityPolicy.tierFor(camera.zoom)
                        val radiusDp = MetroHubLayout.ringRadiusDp(tier)
                        val candidates = ArrayList<MetroHitCandidate>(hubs.size)
                        hubs.forEach { hub ->
                            val cx = tx + hub.x * s
                            val cy = ty + hub.y * s
                            if (cx < -48f || cx > vp.width + 48f || cy < -48f || cy > vp.height + 48f) {
                                return@forEach
                            }
                            hub.members.forEachIndexed { index, member ->
                                val selectable = activeLineId == null ||
                                    member.lineId == activeLineId ||
                                    hub.isInterchange ||
                                    member.isInterchange ||
                                    member.lineIds.contains(activeLineId)
                                if (!selectable) return@forEachIndexed
                                val (oxDp, oyDp) = MetroHubLayout.memberOffsetDp(index, hub.members.size, radiusDp)
                                candidates += MetroHitCandidate(
                                    member = member,
                                    x = cx + oxDp.dp.toPx(),
                                    y = cy + oyDp.dp.toPx(),
                                )
                            }
                        }
                        val hit = MetroHitPolicy.nearest(
                            candidates = candidates,
                            tapX = tap.x,
                            tapY = tap.y,
                            maxDistancePx = 28.dp.toPx(),
                            activeLineId = activeLineId,
                        )
                        val station = hit?.let { stationsById[it.member.stationId] }
                        if (station != null) onStationClick(station) else onMapTap()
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
            val tier = MetroReadabilityPolicy.tierFor(camera.zoom)
            val hasActiveLine = activeLine != null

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
                // 1. Inactive lines: thinner at overview, dimmed when an active line is chosen.
                lines.forEach { line ->
                    if (line.id == activeLineId) return@forEach
                    val alpha = MetroReadabilityPolicy.lineAlpha(tier, isActiveLine = false, hasActiveLine = hasActiveLine)
                    val widthDp = BASE_LINE_WIDTH_DP * MetroReadabilityPolicy.lineWidthMultiplier(
                        tier = tier,
                        isActiveLine = false,
                        hasActiveLine = hasActiveLine,
                    )
                    drawMetroLineWithCasing(
                        line = line,
                        s = s,
                        color = lineColors[line.id] ?: Color(line.color),
                        alpha = alpha,
                        widthDp = widthDp,
                        paper = paper,
                    )
                }
                // 2. Active line on top of everything.
                activeLine?.let { line ->
                    val widthDp = BASE_LINE_WIDTH_DP * MetroReadabilityPolicy.lineWidthMultiplier(
                        tier = tier,
                        isActiveLine = true,
                        hasActiveLine = true,
                    )
                    drawMetroLineWithCasing(
                        line = line,
                        s = s,
                        color = lineColors[line.id] ?: Color(line.color),
                        alpha = 1f,
                        widthDp = widthDp,
                        paper = paper,
                    )
                }
                // 3. Stations and compact interchange hubs.
                hubs.forEach { hub ->
                    val hubOnActive = activeLineId != null && hub.containsLine(activeLineId)
                    val alpha = when {
                        activeLineId == null -> 1f
                        hubOnActive -> 1f
                        hub.isInterchange -> 0.58f
                        else -> 0.26f
                    }
                    val center = Offset(hub.x, hub.y)
                    if (hub.isInterchange) {
                        val hubColors = hub.lineIds.mapNotNull { lineColors[it] }
                        drawHubMarker(
                            center = center,
                            s = s,
                            alpha = alpha,
                            tier = tier,
                            colors = hubColors,
                            paper = paper,
                            scheme = scheme,
                        )
                        if (tier != MetroZoomTier.OVERVIEW && hub.members.size > 1) {
                            val radiusDp = MetroHubLayout.ringRadiusDp(tier)
                            hub.members.forEachIndexed { index, member ->
                                val (oxDp, oyDp) = MetroHubLayout.memberOffsetDp(index, hub.members.size, radiusDp)
                                val pos = Offset(hub.x + oxDp.dp.toPx() / s, hub.y + oyDp.dp.toPx() / s)
                                val memberAlpha = if (activeLineId == null || member.lineId == activeLineId) 1f else 0.55f
                                drawMemberDot(
                                    center = pos,
                                    s = s,
                                    color = lineColors[member.lineId] ?: Color(member.lineColor),
                                    alpha = memberAlpha,
                                    paper = paper,
                                    tier = tier,
                                )
                            }
                        }
                    } else {
                        val member = hub.members.first()
                        drawStationDot(
                            center = center,
                            s = s,
                            color = lineColors[member.lineId] ?: Color(member.lineColor),
                            alpha = alpha,
                            paper = paper,
                            tier = tier,
                        )
                    }
                }
            }

            // 4. Labels in screen space with halo and collision avoidance (one per hub).
            drawMetroLabels(
                textMeasurer = textMeasurer,
                hubs = hubs,
                activeLineId = activeLineId,
                selectedStationId = selectedStationId,
                selectedHub = selectedHub,
                camera = camera,
                vp = vp,
                tx = tx,
                ty = ty,
                s = s,
                tier = tier,
                palette = palette,
                cache = labelCache,
            )
        }

        // 5. Selected station pulse: separate lightweight Canvas so the pulse animation
        // does not re-run line/label layout every frame.
        if (selectedHub != null && selectedMemberIndex >= 0) {
            val selectedMember = selectedHub.members[selectedMemberIndex]
            val selectedColor = lineColors[selectedMember.lineId] ?: Color(selectedMember.lineColor)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val vp = camera.viewport
                if (vp.width == 0 || vp.height == 0) return@Canvas
                val s = camera.baseScale(vp) * camera.zoom
                if (s <= 0f) return@Canvas
                val tx = vp.width / 2f + camera.offset.x - 500f * s
                val ty = vp.height / 2f + camera.offset.y - 380f * s
                val tier = MetroReadabilityPolicy.tierFor(camera.zoom)
                var pos = Offset(tx + selectedHub.x * s, ty + selectedHub.y * s)
                if (selectedHub.isMultiMember && tier != MetroZoomTier.OVERVIEW) {
                    val radiusDp = MetroHubLayout.ringRadiusDp(tier)
                    val (oxDp, oyDp) = MetroHubLayout.memberOffsetDp(selectedMemberIndex, selectedHub.members.size, radiusDp)
                    pos += Offset(oxDp.dp.toPx(), oyDp.dp.toPx())
                }
                drawCircle(selectedColor.copy(alpha = 0.22f), radius = 18.dp.toPx() * pulse, center = pos)
                drawCircle(paper.copy(alpha = 0.9f), radius = 11.dp.toPx(), center = pos, style = Stroke(width = 1.6.dp.toPx()))
                drawCircle(selectedColor.copy(alpha = 0.97f), radius = 8.5.dp.toPx(), center = pos)
                drawCircle(paper, radius = 3.0.dp.toPx(), center = pos)
            }
        }
    }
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

private fun DrawScope.drawMetroLineWithCasing(
    line: MetroLine,
    s: Float,
    color: Color,
    alpha: Float,
    widthDp: Float,
    paper: Color,
) {
    val path = metroLinePath(line) ?: return
    val widthPx = widthDp.dp.toPx() / s
    val casingWidthPx = (widthDp + 2.8f).dp.toPx() / s
    drawPath(
        path = path,
        color = paper.copy(alpha = if (alpha >= 0.99f) 0.96f else 0.70f),
        style = Stroke(width = casingWidthPx, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    drawPath(
        path = path,
        color = color.copy(alpha = alpha),
        style = Stroke(width = widthPx, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

private fun DrawScope.drawStationDot(
    center: Offset,
    s: Float,
    color: Color,
    alpha: Float,
    paper: Color,
    tier: MetroZoomTier,
) {
    val radiusDp = when (tier) {
        MetroZoomTier.OVERVIEW -> 4.0f
        MetroZoomTier.MID -> 4.8f
        MetroZoomTier.DETAIL -> 5.2f
    }
    val ringDp = if (tier == MetroZoomTier.OVERVIEW) 1.9f else 2.4f
    val radius = radiusDp.dp.toPx() / s
    val ring = ringDp.dp.toPx() / s
    val casing = 1.5f.dp.toPx() / s
    drawCircle(paper.copy(alpha = 0.75f * alpha), radius = radius + casing, center = center)
    drawCircle(paper.copy(alpha = alpha), radius = radius, center = center)
    drawCircle(color.copy(alpha = alpha), radius = radius, center = center, style = Stroke(width = ring))
}

private fun DrawScope.drawHubMarker(
    center: Offset,
    s: Float,
    alpha: Float,
    tier: MetroZoomTier,
    colors: List<Color>,
    paper: Color,
    scheme: ColorScheme,
) {
    val radiusDp = when (tier) {
        MetroZoomTier.OVERVIEW -> 6.2f
        MetroZoomTier.MID -> 6.8f
        MetroZoomTier.DETAIL -> 7.4f
    }
    val radius = radiusDp.dp.toPx() / s
    val ring = 2.2f.dp.toPx() / s
    drawCircle(paper.copy(alpha = 0.72f * alpha), radius = radius + 1.8f.dp.toPx() / s, center = center)
    drawCircle(paper.copy(alpha = alpha), radius = radius, center = center)
    if (colors.isEmpty()) {
        drawCircle(scheme.outline.copy(alpha = alpha), radius = radius, center = center, style = Stroke(width = ring))
        return
    }
    if (colors.size == 1) {
        drawCircle(
            color = colors[0].copy(alpha = alpha),
            radius = radius - ring / 2f,
            center = center,
            style = Stroke(width = ring),
        )
        return
    }
    val arcRadius = radius - ring / 2f
    val topLeft = Offset(center.x - arcRadius, center.y - arcRadius)
    val arcSize = Size(arcRadius * 2f, arcRadius * 2f)
    val gapDeg = 16f
    val sweep = 360f / colors.size - gapDeg
    colors.forEachIndexed { index, color ->
        val start = -90f + index * (360f / colors.size) + gapDeg / 2f
        drawArc(
            color = color.copy(alpha = alpha),
            startAngle = start,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = ring, cap = StrokeCap.Round),
        )
    }
}

private fun DrawScope.drawMemberDot(
    center: Offset,
    s: Float,
    color: Color,
    alpha: Float,
    paper: Color,
    tier: MetroZoomTier,
) {
    val radiusDp = if (tier == MetroZoomTier.DETAIL) 4.0f else 3.3f
    val radius = radiusDp.dp.toPx() / s
    val casing = 1.3f.dp.toPx() / s
    drawCircle(paper.copy(alpha = 0.9f * alpha), radius = radius + casing, center = center)
    drawCircle(color.copy(alpha = alpha), radius = radius, center = center)
}

private fun DrawScope.drawMetroLabels(
    textMeasurer: TextMeasurer,
    hubs: List<MetroHubNode>,
    activeLineId: String?,
    selectedStationId: String?,
    selectedHub: MetroHubNode?,
    camera: MapCameraState,
    vp: IntSize,
    tx: Float,
    ty: Float,
    s: Float,
    tier: MetroZoomTier,
    palette: LabelPalette,
    cache: MutableMap<Pair<String, Boolean>, TextLayoutResult>,
) {
    if (vp.width == 0 || vp.height == 0) return

    data class LabelCandidate(
        val hub: MetroHubNode,
        val text: String,
        val isSelected: Boolean,
        val isInterchange: Boolean,
        val isOnActive: Boolean,
        val priority: Int,
    )

    val gap = 9.dp.toPx()
    val margin = 6.dp.toPx()
    val placed = ArrayList<Rect>(64)
    val primary = ArrayList<LabelCandidate>(96)
    val secondary = ArrayList<LabelCandidate>(32)

    for (hub in hubs) {
        val isSelected = selectedHub?.id == hub.id
        val isOnActive = activeLineId != null && hub.containsLine(activeLineId)
        val isInterchange = hub.isInterchange
        val cx = tx + hub.x * s
        val cy = ty + hub.y * s
        val inView = cx >= -140f && cx <= vp.width + 140f && cy >= -70f && cy <= vp.height + 70f
        if (!inView && !isSelected) continue
        val show = MetroReadabilityPolicy.shouldShowLabel(tier, isInterchange, isOnActive, isSelected)
        val candidate = LabelCandidate(
            hub = hub,
            text = hub.labelFor(selectedStationId, activeLineId),
            isSelected = isSelected,
            isInterchange = isInterchange,
            isOnActive = isOnActive,
            priority = MetroReadabilityPolicy.labelPlacementPriority(isSelected, isInterchange, isOnActive),
        )
        if (show) {
            primary += candidate
        } else if (tier == MetroZoomTier.MID && activeLineId == null && !isInterchange) {
            // MID without an active line: plain stations get labels "по мере места".
            secondary += candidate
        }
    }
    primary.sortWith(compareByDescending<LabelCandidate> { it.priority }.thenBy { it.hub.id })
    secondary.sortWith(compareBy<LabelCandidate> { it.hub.id })

    fun measure(text: String, bold: Boolean): TextLayoutResult {
        val key = text to bold
        return cache.getOrPut(key) {
            textMeasurer.measure(
                text = text,
                style = TextStyle(
                    fontSize = 10.5.sp,
                    lineHeight = 13.sp,
                    fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
                ),
                maxLines = 1,
            )
        }
    }

    fun place(candidate: LabelCandidate, force: Boolean): Rect? {
        val hub = candidate.hub
        val sp = Offset(tx + hub.x * s, ty + hub.y * s)
        if (!force && (sp.x < -80f || sp.x > vp.width + 80f || sp.y < -40f || sp.y > vp.height + 40f)) return null
        val layout = measure(candidate.text, candidate.isSelected)
        val padH = 5.dp.toPx()
        val padV = 2.5.dp.toPx()
        val w = layout.size.width + padH * 2
        val h = layout.size.height + padV * 2
        val maxLeft = (vp.width - w - margin).coerceAtLeast(margin)
        val maxTop = (vp.height - h - margin).coerceAtLeast(margin)
        val inflatePx = 2.5.dp.toPx()
        val rawCandidates = listOf(
            Offset(sp.x + gap, sp.y - h / 2f),
            Offset(sp.x - gap - w, sp.y - h / 2f),
            Offset(sp.x - w / 2f, sp.y - gap - h),
            Offset(sp.x - w / 2f, sp.y + gap),
        )
        var chosen: Rect? = null
        for (raw in rawCandidates) {
            val rect = Rect(raw.x, raw.y, raw.x + w, raw.y + h)
            val inside = rect.left >= margin && rect.top >= margin &&
                rect.right <= vp.width - margin && rect.bottom <= vp.height - margin
            if (!inside && !force) continue
            if (placed.any { it.overlaps(rect.inflate(inflatePx)) }) continue
            chosen = rect
            break
        }
        if (chosen == null && !force) return null
        val rect = chosen ?: run {
            val left = (sp.x + gap).coerceIn(margin, maxLeft)
            val top = (sp.y - h / 2f).coerceIn(margin, maxTop)
            Rect(left, top, left + w, top + h)
        }

        val plateColor = if (candidate.isSelected) palette.selectedPlate else palette.plate
        val textColor = if (candidate.isSelected) palette.selectedText else palette.text
        val haloColor = if (candidate.isSelected) palette.selectedPlate else palette.halo
        val textAlpha = if (activeLineId != null && !candidate.isOnActive && !candidate.isInterchange && !candidate.isSelected) {
            0.78f
        } else {
            1f
        }
        drawRoundRect(
            color = plateColor.copy(alpha = plateColor.alpha * textAlpha),
            topLeft = Offset(rect.left, rect.top),
            size = Size(rect.width, rect.height),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
        )
        if (candidate.isSelected) {
            drawRoundRect(
                color = palette.selectedBorder.copy(alpha = 0.9f),
                topLeft = Offset(rect.left, rect.top),
                size = Size(rect.width, rect.height),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                style = Stroke(width = 1.dp.toPx()),
            )
        }
        val textTopLeft = Offset(rect.left + padH, rect.top + padV)
        val haloShift = 1.2.dp.toPx()
        // Pass 1: halo/outline around the text.
        val haloColorOut = haloColor.copy(alpha = haloColor.alpha * textAlpha)
        drawText(layout, color = haloColorOut, topLeft = Offset(textTopLeft.x - haloShift, textTopLeft.y))
        drawText(layout, color = haloColorOut, topLeft = Offset(textTopLeft.x + haloShift, textTopLeft.y))
        drawText(layout, color = haloColorOut, topLeft = Offset(textTopLeft.x, textTopLeft.y - haloShift))
        drawText(layout, color = haloColorOut, topLeft = Offset(textTopLeft.x, textTopLeft.y + haloShift))
        drawText(layout, color = haloColorOut, topLeft = Offset(textTopLeft.x - haloShift, textTopLeft.y - haloShift))
        drawText(layout, color = haloColorOut, topLeft = Offset(textTopLeft.x + haloShift, textTopLeft.y - haloShift))
        drawText(layout, color = haloColorOut, topLeft = Offset(textTopLeft.x - haloShift, textTopLeft.y + haloShift))
        drawText(layout, color = haloColorOut, topLeft = Offset(textTopLeft.x + haloShift, textTopLeft.y + haloShift))
        // Pass 2: main text.
        drawText(layout, color = textColor.copy(alpha = textColor.alpha * textAlpha), topLeft = textTopLeft)
        placed += rect
        return rect
    }

    // Selected label is placed first so it always stays readable.
    primary.firstOrNull { it.isSelected }?.let { place(it, force = true) }
    primary.forEach { candidate ->
        if (!candidate.isSelected) place(candidate, force = false)
    }
    secondary.forEach { candidate -> place(candidate, force = false) }
}

private fun Rect.overlaps(other: Rect): Boolean =
    left < other.right && right > other.left && top < other.bottom && bottom > other.top

private fun Rect.inflate(px: Float): Rect = Rect(left - px, top - px, right + px, bottom + px)
