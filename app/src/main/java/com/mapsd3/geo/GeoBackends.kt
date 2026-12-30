package com.mapsd3.geo

import java.io.IOException
import java.net.SocketTimeoutException
import org.json.JSONArray
import org.json.JSONObject

interface GeoBackend {
    suspend fun search(query: String, limit: Int = 10, bias: GeoLatLon? = null): GeoResult<List<GeoPlace>>
    suspend fun reverse(lat: Double, lon: Double): GeoResult<GeoPlace>
    suspend fun route(from: GeoLatLon, to: GeoLatLon, mode: GeoMode): GeoResult<List<GeoRoute>>
    suspend fun transit(from: GeoLatLon, to: GeoLatLon): GeoResult<List<GeoRoute>>
    suspend fun health(): GeoBackendHealth
}

/**
 * Direct keyless OSS backend for test/dev builds (GEO_BFF_URL is empty).
 *
 * Primary providers follow the migration contract: Photon for geocoding and Valhalla for routing.
 * Since the public demo instances of Photon/Valhalla are not reachable from every network (and
 * have no SLA), search/reverse transparently fall back to the public Nominatim instance and
 * routing falls back to OSRM (router.project-osrm.org for car, routing.openstreetmap.de for
 * foot/bike) — all official keyless demo services. Results carry degraded=true + reason.
 * Production builds must use a BFF or self-hosted URLs (see docs/GEO_OSS_MIGRATION.md).
 */
class DirectOssBackend(
    private val photonBaseUrl: String = GeoConfig.photonBaseUrl,
    private val nominatimBaseUrl: String = GeoConfig.nominatimBaseUrl,
    private val valhallaBaseUrl: String = GeoConfig.valhallaBaseUrl,
    private val osrmBaseUrl: String = GeoConfig.osrmBaseUrl,
    private val osrmFootBaseUrl: String = GeoConfig.osrmFootBaseUrl,
    private val osrmBikeBaseUrl: String = GeoConfig.osrmBikeBaseUrl,
    private val otpBaseUrl: String = GeoConfig.otpBaseUrl,
) : GeoBackend {

    override suspend fun search(query: String, limit: Int, bias: GeoLatLon?): GeoResult<List<GeoPlace>> {
        if (query.isBlank()) return GeoResult.Success(emptyList())
        val capped = limit.coerceIn(1, 20)
        var photonError: GeoResult.Failure? = null
        try {
            val biasQuery = bias?.let {
                "&lat=${fmt(it.lat)}&lon=${fmt(it.lon)}&zoom=12&location_bias_scale=0.25"
            }.orEmpty()
            val raw = GeoHttp.get("$photonBaseUrl/api/?q=${GeoHttp.encode(query)}&limit=$capped&lang=ru$biasQuery")
            val places = GeoParsers.parsePhoton(JSONObject(raw))
            if (places.isNotEmpty()) return GeoResult.Success(places)
            photonError = GeoResult.Failure(GeoErrorCode.EMPTY, "Photon: ничего не найдено")
        } catch (t: Throwable) {
            photonError = t.toGeoFailure("Photon")
        }
        return try {
            val raw = GeoHttp.get(
                "$nominatimBaseUrl/search?format=jsonv2&limit=$capped&accept-language=ru&q=${GeoHttp.encode(query)}",
            )
            val places = GeoParsers.parseNominatim(JSONArray(raw))
            if (places.isEmpty()) GeoResult.Failure(GeoErrorCode.EMPTY, "Ничего не найдено")
            else GeoResult.Success(places, degraded = true, reason = "photon_fallback_nominatim")
        } catch (t: Throwable) {
            val fallback = t.toGeoFailure("Nominatim")
            if (photonError?.code == GeoErrorCode.OFFLINE && fallback.code == GeoErrorCode.OFFLINE) fallback else fallback
        }
    }

    override suspend fun reverse(lat: Double, lon: Double): GeoResult<GeoPlace> {
        try {
            val raw = GeoHttp.get("$photonBaseUrl/reverse?lat=${fmt(lat)}&lon=${fmt(lon)}&limit=1&lang=ru")
            GeoParsers.parsePhotonReverse(JSONObject(raw))?.let { return GeoResult.Success(it) }
        } catch (_: Throwable) {
            // fall through to Nominatim
        }
        return try {
            val raw = GeoHttp.get("$nominatimBaseUrl/reverse?format=jsonv2&lat=${fmt(lat)}&lon=${fmt(lon)}&accept-language=ru")
            val place = GeoParsers.parseNominatimReverse(JSONObject(raw))
                ?: return GeoResult.Failure(GeoErrorCode.EMPTY, "Адрес не найден")
            GeoResult.Success(place, degraded = true, reason = "photon_fallback_nominatim")
        } catch (t: Throwable) {
            t.toGeoFailure("Nominatim")
        }
    }

    override suspend fun route(from: GeoLatLon, to: GeoLatLon, mode: GeoMode): GeoResult<List<GeoRoute>> {
        if (mode == GeoMode.TRANSIT) return transit(from, to)
        val valhallaBody = JSONObject()
            .put("locations", JSONArray().put(latLonJson(from)).put(latLonJson(to)))
            .put("costing", mode.valhallaCosting)
            .put("directions_options", JSONObject().put("units", "kilometers").put("language", "ru-RU"))
        try {
            val raw = GeoHttp.postJson("$valhallaBaseUrl/route", valhallaBody)
            val routes = GeoParsers.parseValhalla(JSONObject(raw), mode)
            if (routes.isNotEmpty()) return GeoResult.Success(routes)
        } catch (_: Throwable) {
            // fall through to OSRM fallback
        }
        return try {
            val base = when (mode) {
                GeoMode.FOOT -> osrmFootBaseUrl
                GeoMode.BIKE -> osrmBikeBaseUrl
                else -> osrmBaseUrl
            }
            val coordinates = "${fmt(from.lon)},${fmt(from.lat)};${fmt(to.lon)},${fmt(to.lat)}"
            val url = "$base/route/v1/${mode.osrmProfile}/$coordinates?overview=full&geometries=geojson&steps=true&alternatives=false"
            val raw = GeoHttp.get(url)
            val routes = GeoParsers.parseOsrm(JSONObject(raw), mode)
            if (routes.isEmpty()) GeoResult.Failure(GeoErrorCode.EMPTY, "Маршрут не найден")
            else GeoResult.Success(routes, degraded = true, reason = "valhalla_fallback_osrm")
        } catch (t: Throwable) {
            t.toGeoFailure("OSRM")
        }
    }

    override suspend fun transit(from: GeoLatLon, to: GeoLatLon): GeoResult<List<GeoRoute>> {
        if (otpBaseUrl.isBlank()) {
            return GeoResult.Failure(GeoErrorCode.NOT_CONFIGURED, "otp_not_configured")
        }
        return try {
            val root = otpGraphQl(otpBaseUrl, from, to)
            val routes = GeoParsers.parseOtpGraphQl(root)
            if (routes.isEmpty()) GeoResult.Failure(GeoErrorCode.EMPTY, "OTP не нашёл маршрутов общественного транспорта")
            else GeoResult.Success(routes)
        } catch (t: Throwable) {
            t.toGeoFailure("OTP")
        }
    }

    override suspend fun health(): GeoBackendHealth = GeoBackendHealth(
        ok = true,
        providers = linkedMapOf(
            "photon" to true,
            "nominatim_fallback" to true,
            "valhalla" to true,
            "osrm_fallback" to true,
            "otp" to otpBaseUrl.isNotBlank(),
        ),
    )

    companion object {
        internal fun otpGraphQlUrl(base: String): String {
            val trimmed = base.trimEnd('/')
            return if (trimmed.endsWith("/gtfs/v1")) trimmed else "$trimmed/gtfs/v1"
        }

        internal suspend fun otpGraphQl(base: String, from: GeoLatLon, to: GeoLatLon): JSONObject {
            val query = """
                query Plan(${'$'}fromLat: Float!, ${'$'}fromLon: Float!, ${'$'}toLat: Float!, ${'$'}toLon: Float!) {
                  plan(from: {lat: ${'$'}fromLat, lon: ${'$'}fromLon}, to: {lat: ${'$'}toLat, lon: ${'$'}toLon},
                       transportModes: [{mode: WALK}, {mode: TRANSIT}]) {
                    itineraries {
                      duration
                      startTime
                      legs {
                        mode
                        startTime
                        endTime
                        duration
                        distance
                        legGeometry { points }
                        from { name }
                        to { name }
                        route { shortName longName }
                      }
                    }
                  }
                }
            """.trimIndent()
            val body = JSONObject()
                .put("query", query)
                .put(
                    "variables",
                    JSONObject()
                        .put("fromLat", from.lat)
                        .put("fromLon", from.lon)
                        .put("toLat", to.lat)
                        .put("toLon", to.lon),
                )
            return JSONObject(GeoHttp.postJson(otpGraphQlUrl(base), body))
        }

        private fun latLonJson(p: GeoLatLon): JSONObject = JSONObject().put("lat", p.lat).put("lon", p.lon)
        private fun fmt(v: Double): String = String.format(java.util.Locale.US, "%.6f", v)
    }
}

/** Backend that talks to our own BFF (geo-bff/server.mjs) using the contract in docs/GEO_OSS_MIGRATION.md. */
class BffBackend(private val baseUrl: String = GeoConfig.bffBaseUrl) : GeoBackend {
    private val base = baseUrl.trimEnd('/')

    override suspend fun search(query: String, limit: Int, bias: GeoLatLon?): GeoResult<List<GeoPlace>> {
        if (query.isBlank()) return GeoResult.Success(emptyList())
        val capped = limit.coerceIn(1, 20)
        val biasQuery = bias?.let { "&lat=${fmt(it.lat)}&lon=${fmt(it.lon)}" }.orEmpty()
        val url = "$base/api/geo/search?q=${GeoHttp.encode(query)}&limit=$capped&lang=ru$biasQuery"
        return try {
            val root = JSONObject(GeoHttp.get(url))
            val places = GeoParsers.parseBffPlaces(root)
            if (places.isEmpty()) GeoResult.Failure(GeoErrorCode.EMPTY, "Ничего не найдено")
            else GeoResult.Success(places, root.optBoolean("degraded", false), root.optString("reason").takeIf { it.isNotBlank() })
        } catch (t: Throwable) {
            t.toGeoFailure("BFF поиск")
        }
    }

    override suspend fun reverse(lat: Double, lon: Double): GeoResult<GeoPlace> {
        val url = "$base/api/geo/reverse?lat=${fmt(lat)}&lon=${fmt(lon)}&lang=ru"
        return try {
            val root = JSONObject(GeoHttp.get(url))
            val place = GeoParsers.parseBffPlaces(root).firstOrNull()
                ?: return GeoResult.Failure(GeoErrorCode.EMPTY, "Адрес не найден")
            GeoResult.Success(place, root.optBoolean("degraded", false), root.optString("reason").takeIf { it.isNotBlank() })
        } catch (t: Throwable) {
            t.toGeoFailure("BFF reverse")
        }
    }

    override suspend fun route(from: GeoLatLon, to: GeoLatLon, mode: GeoMode): GeoResult<List<GeoRoute>> {
        if (mode == GeoMode.TRANSIT) return transit(from, to)
        val modeName = when (mode) {
            GeoMode.BIKE -> "bike"
            GeoMode.FOOT -> "foot"
            else -> "car"
        }
        val body = JSONObject()
            .put("mode", modeName)
            .put("from", JSONObject().put("lat", from.lat).put("lon", from.lon))
            .put("to", JSONObject().put("lat", to.lat).put("lon", to.lon))
        return try {
            val root = JSONObject(GeoHttp.postJson("$base/api/geo/route", body))
            val routes = GeoParsers.parseBffRoutes(root)
            if (routes.isEmpty()) GeoResult.Failure(GeoErrorCode.EMPTY, "Маршрут не найден")
            else GeoResult.Success(routes, root.optBoolean("degraded", false), root.optString("reason").takeIf { it.isNotBlank() })
        } catch (t: Throwable) {
            t.toGeoFailure("BFF маршруты")
        }
    }

    override suspend fun transit(from: GeoLatLon, to: GeoLatLon): GeoResult<List<GeoRoute>> {
        val body = JSONObject()
            .put("from", JSONObject().put("lat", from.lat).put("lon", from.lon))
            .put("to", JSONObject().put("lat", to.lat).put("lon", to.lon))
        return try {
            val root = JSONObject(GeoHttp.postJson("$base/api/geo/transit", body))
            val routes = GeoParsers.parseBffRoutes(root)
            if (routes.isEmpty()) GeoResult.Failure(GeoErrorCode.EMPTY, "Маршрут общественного транспорта не найден")
            else GeoResult.Success(routes, root.optBoolean("degraded", false), root.optString("reason").takeIf { it.isNotBlank() })
        } catch (e: GeoHttpException) {
            if (e.statusCode == 503) GeoResult.Failure(GeoErrorCode.NOT_CONFIGURED, "otp_not_configured")
            else e.toGeoFailure("BFF транспорт")
        } catch (t: Throwable) {
            t.toGeoFailure("BFF транспорт")
        }
    }

    override suspend fun health(): GeoBackendHealth = try {
        val root = JSONObject(GeoHttp.get("$base/healthz"))
        val providers = LinkedHashMap<String, Boolean>()
        root.optJSONObject("providers")?.let { p ->
            val keys = p.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                providers[k] = p.optBoolean(k, false)
            }
        }
        GeoBackendHealth(ok = root.optString("status") == "ok", providers = providers)
    } catch (t: Throwable) {
        GeoBackendHealth(ok = false, message = t.message ?: t.javaClass.simpleName)
    }

    private fun fmt(v: Double): String = String.format(java.util.Locale.US, "%.6f", v)
}
