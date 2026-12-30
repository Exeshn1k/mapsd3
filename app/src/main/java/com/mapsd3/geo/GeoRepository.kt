package com.mapsd3.geo

import android.content.Context
import java.io.File

/**
 * Single entry point for the UI: live OSS backend → TTL cache (fresh or stale) → structured failure.
 * Transit degrades to [GtfsSchedule] when OTP is not configured or unavailable; it never invents trips.
 */
class GeoRepository(
    val backend: GeoBackend,
    val cache: GeoCache = GeoCache(),
    val gtfsSchedule: GtfsSchedule = GtfsSchedule.empty(),
) {
    val scheduleAvailable: Boolean get() = !gtfsSchedule.isEmpty

    suspend fun search(query: String, limit: Int = 10, bias: GeoLatLon? = null): GeoResult<List<GeoPlace>> {
        val text = query.trim()
        if (text.isEmpty()) return GeoResult.Success(emptyList())
        val capped = limit.coerceIn(1, 20)
        val key = "search:${text.lowercase()}:$capped:${bias?.toFixedKey() ?: "-"}"
        val live = backend.search(text, capped, bias)
        if (live is GeoResult.Success && live.value.isNotEmpty()) {
            cache.put(key, GeoCodec.encodePlaces(live.value), SEARCH_TTL_MS)
            return live
        }
        if (live is GeoResult.Failure) {
            cachePlacesFallback(key, live)?.let { return it }
            return live
        }
        return live
    }

    suspend fun reverse(lat: Double, lon: Double): GeoResult<GeoPlace> {
        val key = "reverse:${GeoLatLon(lat, lon).toFixedKey()}"
        val live = backend.reverse(lat, lon)
        if (live is GeoResult.Success) {
            cache.put(key, GeoCodec.encodePlaces(listOf(live.value)), SEARCH_TTL_MS)
            return live
        }
        val failure = live as GeoResult.Failure
        val hit = cache.get(key)
        if (hit != null) {
            val cached = GeoCodec.decodePlaces(hit.payload).firstOrNull()
            if (cached != null) {
                return GeoResult.Success(cached, degraded = true, reason = if (hit.stale) "cache_stale" else "cache_fallback")
            }
        }
        return failure
    }

    suspend fun route(from: GeoLatLon, to: GeoLatLon, mode: GeoMode): GeoResult<List<GeoRoute>> {
        if (mode == GeoMode.TRANSIT) return transit(from, to)
        val key = "route:${mode.name}:${from.toFixedKey()}:${to.toFixedKey()}"
        val live = backend.route(from, to, mode)
        if (live is GeoResult.Success && live.value.isNotEmpty()) {
            cache.put(key, GeoCodec.encodeRoutes(live.value), ROUTE_TTL_MS)
            return live
        }
        if (live is GeoResult.Failure) {
            cacheRoutesFallback(key, live)?.let { return it }
            return live
        }
        return live
    }

    suspend fun transit(from: GeoLatLon, to: GeoLatLon): GeoResult<List<GeoRoute>> {
        val key = "transit:${from.toFixedKey()}:${to.toFixedKey()}"
        val live = backend.transit(from, to)
        if (live is GeoResult.Success && live.value.isNotEmpty()) {
            cache.put(key, GeoCodec.encodeRoutes(live.value), TRANSIT_TTL_MS)
            return live
        }
        if (live is GeoResult.Failure) {
            cacheRoutesFallback(key, live, prefixReason = true)?.let { return it }
            // Honest degradation: no cached itinerary — report schedule availability to the UI.
            val suffix = if (scheduleAvailable) "otp_unavailable_schedule_only" else "otp_not_configured"
            return GeoResult.Failure(
                code = if (live.code == GeoErrorCode.NOT_CONFIGURED) GeoErrorCode.NOT_CONFIGURED else live.code,
                message = if (live.code == GeoErrorCode.NOT_CONFIGURED) suffix else "${live.message}; $suffix",
            )
        }
        return live
    }

    /** Real GTFS departures for a stop (empty when no feed is loaded). */
    fun scheduleAt(stopId: String, minuteOfDay: Int, limit: Int = 6): List<GtfsDeparture> =
        gtfsSchedule.departures(stopId, minuteOfDay, limit)

    suspend fun health(): GeoBackendHealth = backend.health()

    private fun cachePlacesFallback(key: String, failure: GeoResult.Failure): GeoResult<List<GeoPlace>>? {
        val hit = cache.get(key) ?: return null
        val places = GeoCodec.decodePlaces(hit.payload)
        if (places.isEmpty()) return null
        return GeoResult.Success(
            value = places,
            degraded = true,
            reason = if (hit.stale) "cache_stale" else "cache_fallback",
        )
    }

    private fun cacheRoutesFallback(
        key: String,
        failure: GeoResult.Failure,
        prefixReason: Boolean = false,
    ): GeoResult<List<GeoRoute>>? {
        val hit = cache.get(key) ?: return null
        val routes = GeoCodec.decodeRoutes(hit.payload)
        if (routes.isEmpty()) return null
        return GeoResult.Success(
            value = routes,
            degraded = true,
            reason = if (hit.stale) "cache_stale" else "cache_fallback",
        )
    }

    companion object {
        const val SEARCH_TTL_MS = 24L * 60 * 60 * 1000
        const val ROUTE_TTL_MS = 60L * 60 * 1000
        const val TRANSIT_TTL_MS = 15L * 60 * 1000
    }
}

object GeoRepositoryFactory {
    fun create(
        context: Context? = null,
        backend: GeoBackend? = null,
        cache: GeoCache? = null,
        gtfs: GtfsSchedule = GtfsSchedule.empty(),
    ): GeoRepository {
        val actualBackend = backend ?: if (GeoConfig.hasBff) BffBackend() else DirectOssBackend()
        val actualCache = cache ?: GeoCache(context?.let { File(it.cacheDir, "geo") })
        return GeoRepository(actualBackend, actualCache, gtfs)
    }
}
