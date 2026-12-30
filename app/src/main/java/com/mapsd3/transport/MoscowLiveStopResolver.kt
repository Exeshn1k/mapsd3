package com.mapsd3.transport

import com.mapsd3.data.TransitData
import com.mapsd3.data.TransitRoute
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Resolves a local curated map stop to a real stop of the public Moscow transport API:
 *  - finds the matching real route by exact route number via /suggest?types=Route;
 *  - reads its real stop list (/route_v3) and picks the stop nearest to the local coordinates;
 *  - requests the online arrival forecast (/stop_v2) for that real stop.
 *
 * Everything is best-effort: unknown routes, network errors or missing forecasts return null and
 * the UI keeps showing the local schedule instead of inventing live data.
 */
object MoscowLiveStopResolver {

    const val MAX_STOP_DISTANCE_METERS = 550.0
    private const val CACHE_TTL_MS = 30_000L

    private data class Cached(val forecast: MoscowStopForecast, val atMillis: Long)

    private val cache = ConcurrentHashMap<String, Cached>()

    suspend fun resolveStopForecast(stopId: String, lat: Double, lon: Double, nowMillis: Long = System.currentTimeMillis()): MoscowStopForecast? {
        val cached = cache[stopId]
        if (cached != null && nowMillis - cached.atMillis in 0..CACHE_TTL_MS) return cached.forecast
        val stop = TransitData.stopById(stopId) ?: return null
        val routes = TransitData.routesForStop(stop.id)
            .filter { it.mode != com.mapsd3.data.TransitMode.METRO && it.mode != com.mapsd3.data.TransitMode.MCC }
            .distinctBy { it.number.lowercase() }
            .take(4)

        var bestStop: MoscowStop? = null
        var bestDistance = Double.MAX_VALUE
        for (route in routes) {
            val realRoute = resolveRoute(route) ?: continue
            val detail = runCatching { MoscowAppApi.fetchRouteDetail(realRoute.id) }.getOrNull() ?: continue
            val nearest = findNearestStop(detail, lat, lon, MAX_STOP_DISTANCE_METERS) ?: continue
            val distance = haversineMeters(lat, lon, nearest.stop.lat, nearest.stop.lon)
            if (distance < bestDistance) {
                bestDistance = distance
                bestStop = nearest.stop
            }
            if (bestDistance <= 80.0) break
        }
        val target = bestStop ?: return null
        val forecast = runCatching { MoscowAppApi.fetchStopForecast(target.id) }.getOrNull() ?: return null
        cache[stopId] = Cached(forecast, nowMillis)
        return forecast
    }

    private suspend fun resolveRoute(route: TransitRoute): MoscowRouteSuggestion? {
        val suggestions = runCatching { MoscowAppApi.suggestRoutes(route.number) }.getOrNull() ?: return null
        return suggestions.firstOrNull { it.number.equals(route.number, ignoreCase = true) && it.mode == route.mode }
            ?: suggestions.firstOrNull { it.number.equals(route.number, ignoreCase = true) }
    }

    data class NearestStop(val stop: MoscowStop, val distanceMeters: Double)

    /** Pure helper: nearest real stop in every direction/path of a route detail. */
    internal fun findNearestStop(detail: MoscowRouteDetail, lat: Double, lon: Double, maxMeters: Double = MAX_STOP_DISTANCE_METERS): NearestStop? {
        var best: NearestStop? = null
        detail.directions.forEach { direction ->
            direction.paths.forEach { path ->
                path.stops.forEach { stop ->
                    val distance = haversineMeters(lat, lon, stop.lat, stop.lon)
                    if (distance <= maxMeters && (best == null || distance < best!!.distanceMeters)) {
                        best = NearestStop(stop, distance)
                    }
                }
            }
        }
        return best
    }

    fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6_371_000.0
        val p1 = Math.toRadians(lat1)
        val p2 = Math.toRadians(lat2)
        val dp = Math.toRadians(lat2 - lat1)
        val dl = Math.toRadians(lon2 - lon1)
        val a = sin(dp / 2) * sin(dp / 2) + cos(p1) * cos(p2) * sin(dl / 2) * sin(dl / 2)
        return 2 * r * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }

    internal fun clearCache() = cache.clear()
}
