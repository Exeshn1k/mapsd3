package com.mapsd3.metro

import com.mapsd3.data.MetroLine
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Одна станция (запись линии) внутри пересадочного узла или одиночного маркера. */
data class MetroHubMember(
    val lineId: String,
    val lineNumber: String,
    val lineColor: Long,
    val stationId: String,
    val stationName: String,
    /** Все линии узла по данным станции (`MetroStation.lines`). */
    val lineIds: List<String>,
    val isInterchange: Boolean,
    val anchorX: Float,
    val anchorY: Float,
)

/** Визуальный узел: одиночная станция или объединённый пересадочный хаб. */
data class MetroHubNode(
    val id: String,
    val name: String,
    val names: List<String>,
    /** Цвета линий узла (id линий из `MetroData`). */
    val lineIds: List<String>,
    val x: Float,
    val y: Float,
    val members: List<MetroHubMember>,
) {
    val isInterchange: Boolean
        get() = members.size > 1 || lineIds.size > 1 || members.any { it.isInterchange }

    val isMultiMember: Boolean get() = members.size > 1

    val uniqueNames: List<String> get() = names

    fun containsStation(stationId: String): Boolean = members.any { it.stationId == stationId }

    fun containsLine(lineId: String): Boolean = members.any { it.lineId == lineId }

    /** Имя для подписи: выбранная станция > станция активной линии > основное имя узла. */
    fun labelFor(selectedStationId: String?, activeLineId: String?): String {
        if (selectedStationId != null) {
            members.firstOrNull { it.stationId == selectedStationId }?.let { return it.stationName }
        }
        if (activeLineId != null) {
            members.firstOrNull { it.lineId == activeLineId }?.let { return it.stationName }
        }
        return name
    }
}

/**
 * Группирует станции в пересадочные узлы, чтобы на схеме не было нагромождения кружков
 * и дублирующихся подписей. Чистые функции, без Compose.
 */
object MetroHubLayout {

    /** Максимальное расстояние между станциями одного узла в координатах схемы (1000×760). */
    const val HUB_LINK_DISTANCE = 45f

    const val RING_RADIUS_DP_OVERVIEW = 8f
    const val RING_RADIUS_DP_MID = 9f
    const val RING_RADIUS_DP_DETAIL = 11f

    fun ringRadiusDp(tier: MetroZoomTier): Float = when (tier) {
        MetroZoomTier.OVERVIEW -> RING_RADIUS_DP_OVERVIEW
        MetroZoomTier.MID -> RING_RADIUS_DP_MID
        MetroZoomTier.DETAIL -> RING_RADIUS_DP_DETAIL
    }

    /** Угол (в градусах) для станции [index] из [count] вокруг центра хаба. */
    fun memberAngleDegrees(index: Int, count: Int): Float {
        if (count <= 1) return 0f
        return -90f + 360f * index / count
    }

    /** Смещение станции вокруг центра хаба в dp (для отрисовки и hit-test). */
    fun memberOffsetDp(
        index: Int,
        count: Int,
        radiusDp: Float = RING_RADIUS_DP_MID,
    ): Pair<Float, Float> {
        if (count <= 1 || radiusDp <= 0f) return 0f to 0f
        val angle = memberAngleDegrees(index, count) * PI / 180.0
        return (cos(angle) * radiusDp).toFloat() to (sin(angle) * radiusDp).toFloat()
    }

    fun build(lines: List<MetroLine>): List<MetroHubNode> {
        val raw = ArrayList<MetroHubMember>()
        lines.forEach { line ->
            line.stations.forEach { station ->
                raw += MetroHubMember(
                    lineId = line.id,
                    lineNumber = line.number,
                    lineColor = line.color,
                    stationId = station.id,
                    stationName = station.name,
                    lineIds = station.lines,
                    isInterchange = station.isInterchange,
                    anchorX = station.x,
                    anchorY = station.y,
                )
            }
        }
        if (raw.isEmpty()) return emptyList()

        val parent = IntArray(raw.size) { it }
        fun find(index: Int): Int {
            var x = index
            while (parent[x] != x) {
                parent[x] = parent[parent[x]]
                x = parent[x]
            }
            return x
        }
        fun union(a: Int, b: Int) {
            val ra = find(a)
            val rb = find(b)
            if (ra != rb) parent[rb] = ra
        }

        val lineSets = raw.map { it.lineIds.toSet() }
        for (i in raw.indices) {
            val a = raw[i]
            for (j in i + 1 until raw.size) {
                val b = raw[j]
                if (a.stationId == b.stationId) continue
                val close = hypot((a.anchorX - b.anchorX).toDouble(), (a.anchorY - b.anchorY).toDouble()) <= HUB_LINK_DISTANCE
                if (!close) continue
                val sameName = normalizeName(a.stationName) == normalizeName(b.stationName)
                val sameHubLines = (a.isInterchange || b.isInterchange) &&
                    lineSets[i].isNotEmpty() &&
                    lineSets[i] == lineSets[j]
                if (sameName || sameHubLines) union(i, j)
            }
        }

        val clusters = LinkedHashMap<Int, MutableList<MetroHubMember>>()
        raw.forEachIndexed { index, member ->
            clusters.getOrPut(find(index)) { mutableListOf() } += member
        }
        return clusters.values.map { buildNode(it) }
    }

    private fun buildNode(members: List<MetroHubMember>): MetroHubNode {
        val centerX = members.map { it.anchorX }.average().toFloat()
        val centerY = members.map { it.anchorY }.average().toFloat()
        val names = members.map { it.stationName }.distinct()
        val counts = LinkedHashMap<String, Int>()
        members.forEach { member ->
            counts[member.stationName] = (counts[member.stationName] ?: 0) + 1
        }
        val primaryName = counts.entries.maxByOrNull { it.value }?.key ?: members.first().stationName
        val lineIds = (members.map { it.lineId } + members.flatMap { it.lineIds }).distinct()
        return MetroHubNode(
            id = "hub:" + members.joinToString("+") { it.stationId },
            name = primaryName,
            names = names,
            lineIds = lineIds,
            x = centerX,
            y = centerY,
            members = members,
        )
    }

    private fun normalizeName(value: String): String =
        value.trim().lowercase().replace('ё', 'е')
}

/** Кандидат для hit-test в экранных пикселях (уже с учётом визуального смещения). */
data class MetroHitCandidate(
    val member: MetroHubMember,
    val x: Float,
    val y: Float,
)

/** Выбор ближайшей станции по тапу: учитывает смещение узлов и активную линию. */
object MetroHitPolicy {

    private const val ACTIVE_LINE_BIAS_PX = 3f
    private const val INTERCHANGE_BIAS_PX = 1.5f

    fun nearest(
        candidates: List<MetroHitCandidate>,
        tapX: Float,
        tapY: Float,
        maxDistancePx: Float,
        activeLineId: String?,
    ): MetroHitCandidate? {
        var best: MetroHitCandidate? = null
        var bestScore = Float.MAX_VALUE
        for (candidate in candidates) {
            val distance = hypot((candidate.x - tapX).toDouble(), (candidate.y - tapY).toDouble()).toFloat()
            if (distance > maxDistancePx) continue
            val bias = (if (activeLineId != null && candidate.member.lineId == activeLineId) ACTIVE_LINE_BIAS_PX else 0f) +
                (if (candidate.member.isInterchange) INTERCHANGE_BIAS_PX else 0f)
            val score = distance - bias
            if (score < bestScore) {
                bestScore = score
                best = candidate
            }
        }
        return best
    }
}
