package com.mapsd3.navigation

import com.mapsd3.geo.GeoLatLon
import com.mapsd3.geo.GeoStep
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor

/** Result of snapping a real device position to a route geometry. */
data class RouteMatch(
    /** Fraction of the route covered from the start to the snapped point, 0..1. */
    val progress: Float,
    val distanceAlongMeters: Double,
    val totalMeters: Double,
    /** Distance from the real device position to the route line; used for the off-route state. */
    val distanceToRouteMeters: Double,
    val snappedPoint: GeoLatLon,
    val segmentIndex: Int,
    /** Remaining geometry starting at the snapped point, suitable for drawing. */
    val remainingGeometry: List<GeoLatLon>,
) {
    val remainingMeters: Double get() = (totalMeters - distanceAlongMeters).coerceAtLeast(0.0)
}

/**
 * Pure route matching used by active navigation. Progress is always derived from the real device
 * location (snapped to the route), never from a timer, so standing still or being far away does not
 * advance the route.
 */
object RouteTracker {

    const val OFF_ROUTE_METERS = 70.0
    const val ARRIVAL_METERS = 45.0

    private const val EARTH_METERS_PER_DEGREE = 111_320.0

    fun haversineMeters(a: GeoLatLon, b: GeoLatLon): Double {
        val lat1 = Math.toRadians(a.lat)
        val lat2 = Math.toRadians(b.lat)
        val dLat = lat2 - lat1
        val dLon = Math.toRadians(b.lon - a.lon)
        val sinLat = kotlin.math.sin(dLat / 2)
        val sinLon = kotlin.math.sin(dLon / 2)
        val h = sinLat * sinLat + kotlin.math.cos(lat1) * kotlin.math.cos(lat2) * sinLon * sinLon
        return 2 * 6_371_000.0 * kotlin.math.asin(kotlin.math.sqrt(h.coerceIn(0.0, 1.0)))
    }

    fun cumulativeMeters(points: List<GeoLatLon>): DoubleArray {
        if (points.isEmpty()) return DoubleArray(0)
        val result = DoubleArray(points.size)
        for (i in 1 until points.size) {
            result[i] = result[i - 1] + haversineMeters(points[i - 1], points[i])
        }
        return result
    }

    /** Snaps [position] to the nearest point of [points]; returns null only for an empty geometry. */
    fun match(points: List<GeoLatLon>, position: GeoLatLon): RouteMatch? {
        if (points.isEmpty()) return null
        if (points.size == 1) {
            val distance = haversineMeters(position, points[0])
            return RouteMatch(
                progress = if (distance <= ARRIVAL_METERS) 1f else 0f,
                distanceAlongMeters = 0.0,
                totalMeters = 0.0,
                distanceToRouteMeters = distance,
                snappedPoint = points[0],
                segmentIndex = 0,
                remainingGeometry = listOf(points[0]),
            )
        }
        val cumulative = cumulativeMeters(points)
        val total = cumulative.last()
        var bestDistance = Double.MAX_VALUE
        var bestSegment = 0
        var bestT = 0.0
        var bestSnap = points[0]

        for (i in 0 until points.size - 1) {
            val a = points[i]
            val b = points[i + 1]
            val (t, snapped) = project(position, a, b)
            val distance = haversineMeters(position, snapped)
            if (distance < bestDistance) {
                bestDistance = distance
                bestSegment = i
                bestT = t
                bestSnap = snapped
            }
        }

        val segmentLength = haversineMeters(points[bestSegment], points[bestSegment + 1])
        val along = (cumulative[bestSegment] + segmentLength * bestT).coerceIn(0.0, total)
        val progress = if (total <= 1e-6) 1f else (along / total).toFloat().coerceIn(0f, 1f)

        val remaining = ArrayList<GeoLatLon>(points.size - bestSegment)
        remaining += bestSnap
        if (bestT < 0.999) {
            remaining += points[bestSegment + 1]
        }
        for (i in bestSegment + 2 until points.size) {
            remaining += points[i]
        }
        if (remaining.size == 1 && bestSnap != points.last()) {
            remaining += points.last()
        }
        return RouteMatch(
            progress = progress,
            distanceAlongMeters = along,
            totalMeters = total,
            distanceToRouteMeters = bestDistance,
            snappedPoint = bestSnap,
            segmentIndex = bestSegment,
            remainingGeometry = remaining,
        )
    }

    /** Maps route progress to the current turn-by-turn step using real step distances. */
    fun stepIndex(steps: List<GeoStep>, progress: Float): Int {
        if (steps.isEmpty()) return 0
        if (steps.size == 1) return 0
        val total = steps.sumOf { it.distanceMeters.coerceAtLeast(0.0) }
        if (total <= 1e-6) {
            return floor(progress.coerceIn(0f, 1f) * steps.size).toInt().coerceIn(0, steps.lastIndex)
        }
        val target = progress.coerceIn(0f, 1f) * total
        if (target >= total) return steps.lastIndex
        var accumulated = 0.0
        for (i in steps.indices) {
            accumulated += steps[i].distanceMeters.coerceAtLeast(0.0)
            if (target < accumulated || i == steps.lastIndex) return i
        }
        return steps.lastIndex
    }

    fun isArrived(match: RouteMatch): Boolean =
        match.distanceToRouteMeters <= ARRIVAL_METERS &&
            (match.remainingMeters <= ARRIVAL_METERS || match.progress >= 0.995f)

    fun isOffRoute(match: RouteMatch): Boolean =
        match.distanceToRouteMeters > OFF_ROUTE_METERS && !isArrived(match)

    private fun project(position: GeoLatLon, a: GeoLatLon, b: GeoLatLon): Pair<Double, GeoLatLon> {
        val meanLat = Math.toRadians((a.lat + b.lat) / 2.0)
        val lonScale = EARTH_METERS_PER_DEGREE * cos(meanLat)
        val ax = a.lon * lonScale
        val ay = a.lat * EARTH_METERS_PER_DEGREE
        val bx = b.lon * lonScale
        val by = b.lat * EARTH_METERS_PER_DEGREE
        val px = position.lon * lonScale
        val py = position.lat * EARTH_METERS_PER_DEGREE
        val dx = bx - ax
        val dy = by - ay
        val len2 = dx * dx + dy * dy
        val t = if (len2 <= 1e-9) 0.0 else (((px - ax) * dx + (py - ay) * dy) / len2).coerceIn(0.0, 1.0)
        val snapped = GeoLatLon(
            lat = a.lat + (b.lat - a.lat) * t,
            lon = a.lon + (b.lon - a.lon) * t,
        )
        return t to snapped
    }
}
