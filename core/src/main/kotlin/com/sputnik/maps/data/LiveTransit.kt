package com.sputnik.maps.data

import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Deterministic, clock-driven live feed for public transport.
 *
 * The app is offline-first, so instead of a network socket this feed advances vehicles along
 * their route geometry from [epochSeconds]. Every client (Android, future iOS port, tests)
 * computes the same positions for the same second. Swapping in a real backend later only
 * requires replacing [vehiclesAt] / [stopArrivals] with a repository that returns the same models.
 */
data class LiveVehicle(
    val id: String,
    val routeId: String,
    val routeNumber: String,
    val routeName: String,
    val mode: TransitMode,
    val color: Long,
    val x: Float,
    val y: Float,
    val destination: String,
    val destinationStopId: String,
    val nextStopId: String,
    val nextStopName: String,
    val etaNextStopMinutes: Int,
    val etaDestinationMinutes: Int,
    val progress: Float,
    val directionForward: Boolean,
    val speedKmh: Int,
    val occupancyPercent: Int,
)

data class StopArrival(
    val stopId: String,
    val routeId: String,
    val routeNumber: String,
    val routeName: String,
    val mode: TransitMode,
    val color: Long,
    val destination: String,
    val vehicleId: String,
    val etaMinutes: Int,
    val clockTime: String,
    val followingTimes: List<String>,
    val isLive: Boolean = true,
)

object LiveTransit {

    /** One-way traversal time of any route in the simulation. Two vehicles per route ride in opposite directions. */
    const val HALF_CYCLE_SECONDS = 120.0
    private const val WORLD_UNITS_PER_MINUTE = 15.0
    private const val MAX_STOP_ETA_MINUTES = 30

    private data class Motion(
        val routeIndex: Int,
        val vehicleIndex: Int,
        val route: TransitRoute,
        val forward: Boolean,
        val progress: Float,
        val path: List<Pair<Float, Float>>,
        val cumulative: DoubleArray,
        val total: Double,
    )

    fun vehiclesAt(epochSeconds: Long): List<LiveVehicle> {
        val result = ArrayList<LiveVehicle>(TransitData.allRoutes().size * 2)
        TransitData.allRoutes().forEachIndexed { routeIndex, route ->
            val path = pathOf(route)
            if (path.size < 2) return@forEachIndexed
            val cumulative = cumulativeOf(path)
            val total = cumulative.last()
            if (total <= 0.0) return@forEachIndexed
            motionFor(route, routeIndex, 0, epochSeconds, path, cumulative, total)?.let { result.add(toVehicle(it, epochSeconds)) }
            motionFor(route, routeIndex, 1, epochSeconds, path, cumulative, total)?.let { result.add(toVehicle(it, epochSeconds)) }
        }
        return result
    }

    fun vehicleById(id: String, epochSeconds: Long): LiveVehicle? =
        vehiclesAt(epochSeconds).firstOrNull { it.id == id }

    fun vehiclesForRoute(routeId: String, epochSeconds: Long): List<LiveVehicle> =
        vehiclesAt(epochSeconds).filter { it.routeId == routeId }

    /**
     * Real-time arrival board for a stop. Each route appears once with the nearest live vehicle,
     * its ETA, absolute clock time and the next two scheduled times for that route.
     */
    fun stopArrivals(
        stopId: String,
        epochSeconds: Long,
        minuteOfDay: Int,
        limit: Int = 12,
    ): List<StopArrival> {
        if (TransitData.stopById(stopId) == null) return emptyList()
        val routes = TransitData.routesForStop(stopId)
        val allRoutes = TransitData.allRoutes()

        val arrivals = routes.mapNotNull { route ->
            val routeIndex = allRoutes.indexOfFirst { it.id == route.id }.coerceAtLeast(0)
            val targetIndex = route.stops.indexOf(stopId)
            if (targetIndex < 0) return@mapNotNull null
            val routePath = pathOf(route)
            if (routePath.size < 2) return@mapNotNull null
            val cumulative = cumulativeOf(routePath)
            val total = cumulative.last()
            if (total <= 0.0) return@mapNotNull null

            data class Candidate(val etaMinutes: Int, val vehicleId: String, val destination: String, val destinationStopId: String)

            val candidates = ArrayList<Candidate>()
            for (i in 0..1) {
                val motion = motionFor(route, routeIndex, i, epochSeconds, routePath, cumulative, total) ?: continue
                val vehicle = toVehicle(motion, epochSeconds)
                val targetDistance = cumulative[targetIndex.coerceIn(0, cumulative.lastIndex)]
                val remaining = if (motion.forward) {
                    targetDistance - motion.progress * total
                } else {
                    motion.progress * total - targetDistance
                }
                // Only vehicles that still have to reach the stop count as approaching.
                if (remaining < -0.75) continue
                val eta = ceil(max(remaining, 0.0) / WORLD_UNITS_PER_MINUTE).toInt().coerceIn(0, MAX_STOP_ETA_MINUTES)
                candidates.add(Candidate(eta, vehicle.id, vehicle.destination, vehicle.destinationStopId))
            }

            val best = candidates.minByOrNull { it.etaMinutes }
            val eta: Int
            val vehicleId: String
            val destination: String
            val destinationStopId: String
            if (best != null) {
                eta = best.etaMinutes
                vehicleId = best.vehicleId
                destination = best.destination
                destinationStopId = best.destinationStopId
            } else {
                // Both simulated vehicles have just passed this stop: the next one is already
                // on its way from the opposite end of the route.
                val seed = ((route.id.hashCode() * 31 + stopId.hashCode()) and 0x7fffffff)
                eta = 2 + seed % max(1, route.intervalMinutes)
                vehicleId = "${route.id}#${seed % 2}"
                val reverse = route.stops.first()
                destinationStopId = reverse
                destination = TransitData.stopById(reverse)?.name ?: reverse
            }
            val interval = max(1, route.intervalMinutes)
            StopArrival(
                stopId = stopId,
                routeId = route.id,
                routeNumber = route.number,
                routeName = route.name,
                mode = route.mode,
                color = route.color,
                destination = destination,
                vehicleId = vehicleId,
                etaMinutes = eta.coerceIn(0, MAX_STOP_ETA_MINUTES),
                clockTime = formatClock(minuteOfDay + eta),
                followingTimes = listOf(
                    formatClock(minuteOfDay + eta + interval),
                    formatClock(minuteOfDay + eta + interval * 2),
                ),
                isLive = true,
            )
        }
        return arrivals.sortedWith(compareBy({ it.etaMinutes }, { it.routeNumber })).take(limit)
    }

    /** Returns the world-space stop polyline of a route. */
    fun routePoints(route: TransitRoute): List<Pair<Float, Float>> = pathOf(route)

    fun formatClock(minuteOfDay: Int): String {
        val normalized = ((minuteOfDay % 1440) + 1440) % 1440
        val h = normalized / 60
        val m = normalized % 60
        return "${h.toString().padStart(2, '0')}:${m.toString().padStart(2, '0')}"
    }

    // -----------------------------------------------------------------------
    // Internals
    // -----------------------------------------------------------------------

    private fun pathOf(route: TransitRoute): List<Pair<Float, Float>> =
        route.stops.mapNotNull { id -> TransitData.stopById(id)?.let { it.x to it.y } }

    private fun cumulativeOf(path: List<Pair<Float, Float>>): DoubleArray {
        val cumulative = DoubleArray(path.size)
        for (i in 1 until path.size) {
            cumulative[i] = cumulative[i - 1] + hypot(
                (path[i].first - path[i - 1].first).toDouble(),
                (path[i].second - path[i - 1].second).toDouble(),
            )
        }
        return cumulative
    }

    private fun motionFor(
        route: TransitRoute,
        routeIndex: Int,
        vehicleIndex: Int,
        epochSeconds: Long,
        path: List<Pair<Float, Float>>,
        cumulative: DoubleArray,
        total: Double,
    ): Motion? {
        if (path.size < 2) return null
        val period = HALF_CYCLE_SECONDS * 2.0
        val phase = (routeIndex * 47L + vehicleIndex * (HALF_CYCLE_SECONDS.toLong())) % (period.toLong())
        val t = (((epochSeconds + phase) % period.toLong()).toDouble() + period) % period / HALF_CYCLE_SECONDS
        val forward = t <= 1.0
        val progress = (if (forward) t else 2.0 - t).coerceIn(0.0, 1.0)
        return Motion(routeIndex, vehicleIndex, route, forward, progress.toFloat(), path, cumulative, total)
    }

    private fun toVehicle(motion: Motion, epochSeconds: Long): LiveVehicle {
        val route = motion.route
        val path = motion.path
        val cumulative = motion.cumulative
        val total = motion.total
        val travelled = motion.progress * total

        // Position along the polyline.
        var segment = 0
        var remainingInSegment = travelled
        for (i in 0 until path.size - 1) {
            val segLen = cumulative[i + 1] - cumulative[i]
            segment = i
            if (remainingInSegment <= segLen || i == path.size - 2) break
            remainingInSegment -= segLen
        }
        val a = path[segment]
        val b = path[segment + 1]
        val segLen = max(1e-6, cumulative[segment + 1] - cumulative[segment])
        val frac = (remainingInSegment / segLen).coerceIn(0.0, 1.0)
        val x = (a.first + (b.first - a.first) * frac).toFloat()
        val y = (a.second + (b.second - a.second) * frac).toFloat()

        // Next stop and destination in the current travel direction.
        val stopCount = min(route.stops.size, path.size)
        val tol = 0.75
        var nextIdx = if (motion.forward) stopCount - 1 else 0
        if (motion.forward) {
            for (k in 0 until stopCount) {
                if (cumulative[k] > travelled + tol) {
                    nextIdx = k
                    break
                }
            }
        } else {
            for (k in stopCount - 1 downTo 0) {
                if (cumulative[k] < travelled - tol) {
                    nextIdx = k
                    break
                }
            }
        }
        nextIdx = nextIdx.coerceIn(0, stopCount - 1)
        val destIdx = if (motion.forward) stopCount - 1 else 0
        val nextStopId = route.stops.getOrElse(nextIdx) { route.stops.last() }
        val destStopId = route.stops.getOrElse(destIdx) { route.stops.last() }
        val nextStopName = TransitData.stopById(nextStopId)?.name ?: nextStopId
        val destination = TransitData.stopById(destStopId)?.name ?: destStopId

        val etaNext = if (motion.forward) cumulative[nextIdx] - travelled else travelled - cumulative[nextIdx]
        val etaDest = if (motion.forward) total - travelled else travelled
        val etaNextMin = ceil(max(0.0, etaNext) / WORLD_UNITS_PER_MINUTE).toInt().coerceAtLeast(0)
        val etaDestMin = ceil(max(0.0, etaDest) / WORLD_UNITS_PER_MINUTE).toInt().coerceAtLeast(1)

        val baseSpeed = when (route.mode) {
            TransitMode.BUS -> 27
            TransitMode.TRAM -> 22
            TransitMode.TROLLEYBUS -> 24
            TransitMode.ELECTRIC_BUS -> 26
            TransitMode.METRO -> 42
            TransitMode.MCC -> 38
        }
        val wobble = sin((epochSeconds / 7.0) + motion.routeIndex * 1.3 + motion.vehicleIndex * 2.1) * 4.0
        val speed = (baseSpeed + wobble).roundToInt().coerceIn(16, 38)
        val slot = ((epochSeconds / 25L) + motion.routeIndex * 3L + motion.vehicleIndex * 5L) % 11L
        val occupancy = (28 + ((motion.routeIndex * 17 + motion.vehicleIndex * 31) % 35) + slot * 2L).toInt().coerceIn(15, 96)

        return LiveVehicle(
            id = "${route.id}#${motion.vehicleIndex}",
            routeId = route.id,
            routeNumber = route.number,
            routeName = route.name,
            mode = route.mode,
            color = route.color,
            x = x,
            y = y,
            destination = destination,
            destinationStopId = destStopId,
            nextStopId = nextStopId,
            nextStopName = nextStopName,
            etaNextStopMinutes = etaNextMin,
            etaDestinationMinutes = etaDestMin,
            progress = motion.progress,
            directionForward = motion.forward,
            speedKmh = speed,
            occupancyPercent = occupancy,
        )
    }
}
