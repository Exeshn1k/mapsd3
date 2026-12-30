package com.mapsd3.transport

import com.mapsd3.data.TransitMode
import kotlin.math.ceil
import org.json.JSONArray
import org.json.JSONObject

/**
 * Moscow ground transport from the public Moscow App API (api.moscowapp.mos.ru/v8.2),
 * the backend of the official "Московский транспорт" app.
 *
 * Endpoints used (public, no API key):
 *  - GET /suggest?query=...&types=Route          route search by number / name
 *  - GET /route_v3/{routeId}                     route directions, stops, geometry, colours
 *  - GET /stop_v2/{stopId}                       online arrival forecast for every route at a stop
 */
object MoscowAppApi {
    private const val BASE = "https://api.moscowapp.mos.ru/v8.2"

    suspend fun suggestRoutes(query: String): List<MoscowRouteSuggestion> {
        val raw = HttpJson.get("$BASE/suggest?query=${HttpJson.encode(query)}&types=Route")
        return parseSuggestions(JSONObject(raw))
    }

    internal fun parseSuggestions(root: JSONObject): List<MoscowRouteSuggestion> {
        val data = root.optJSONArray("data") ?: return emptyList()
        val result = ArrayList<MoscowRouteSuggestion>(data.length())
        for (i in 0 until data.length()) {
            val o = data.optJSONObject(i) ?: continue
            if (o.optString("type") != "route") continue
            val route = o.optJSONObject("route")
            val number = route?.optString("number")?.trim().orEmpty().ifBlank { o.optString("name").trim() }
            val typeLabel = o.optString("name").trim()
            result += MoscowRouteSuggestion(
                id = o.optString("id"),
                number = number,
                typeLabel = typeLabel,
                description = o.optString("description").trim(),
                mode = modeFromLabel(typeLabel),
                color = parseColor(route?.optString("color")),
            )
        }
        return result.distinctBy { it.id }
    }

    suspend fun fetchRouteDetail(routeId: String): MoscowRouteDetail {
        val raw = HttpJson.get("$BASE/route_v3/${HttpJson.encode(routeId)}")
        return parseRouteDetail(JSONObject(raw))
    }

    internal fun parseRouteDetail(root: JSONObject): MoscowRouteDetail {
        val type = root.optString("type")
        val mode = modeFromType(type)
        val color = parseColor(root.optString("color"))
        val directions = ArrayList<MoscowDirection>()
        val dirs = root.optJSONArray("directions") ?: JSONArray()
        for (d in 0 until dirs.length()) {
            val direction = dirs.optJSONObject(d) ?: continue
            val paths = ArrayList<MoscowRoutePath>()
            val rawPaths = direction.optJSONArray("routePaths") ?: JSONArray()
            for (p in 0 until rawPaths.length()) {
                val path = rawPaths.optJSONObject(p) ?: continue
                val stops = ArrayList<MoscowStop>()
                val rawStops = path.optJSONArray("stops") ?: JSONArray()
                for (s in 0 until rawStops.length()) {
                    val stop = rawStops.optJSONObject(s) ?: continue
                    val lat = stop.optDouble("lat")
                    val lon = stop.optDouble("lon")
                    if (lat.isNaN() || lon.isNaN()) continue
                    stops += MoscowStop(
                        id = stop.optString("id"),
                        name = stop.optString("name").trim(),
                        lat = lat,
                        lon = lon,
                    )
                }
                if (stops.isEmpty()) continue
                paths += MoscowRoutePath(
                    id = path.optString("id"),
                    stops = stops,
                    shape = decodePolyline(path.optString("encodedPolyline")),
                    color = parseColor(path.optString("lineColor"), fallback = color),
                )
            }
            if (paths.isEmpty()) continue
            directions += MoscowDirection(
                from = direction.optString("firstStopName").trim(),
                to = direction.optString("lastStopName").trim(),
                paths = paths,
            )
        }
        return MoscowRouteDetail(
            id = root.optString("id"),
            number = root.optString("number").trim().ifBlank { "?" },
            mode = mode,
            color = color,
            directions = directions,
        )
    }

    suspend fun fetchStopForecast(stopId: String): MoscowStopForecast {
        val raw = HttpJson.get("$BASE/stop_v2/${HttpJson.encode(stopId)}")
        return parseStopForecast(JSONObject(raw), stopId)
    }

    internal fun parseStopForecast(root: JSONObject, stopId: String): MoscowStopForecast {
        val arrivals = ArrayList<MoscowArrival>()
        val paths = root.optJSONArray("routePath") ?: JSONArray()
        for (i in 0 until paths.length()) {
            val p = paths.optJSONObject(i) ?: continue
            val forecasts = p.optJSONArray("externalForecast") ?: continue
            val minutes = ArrayList<Int>()
            var telemetry = false
            for (f in 0 until forecasts.length()) {
                val forecast = forecasts.optJSONObject(f) ?: continue
                val seconds = forecast.optInt("time", -1)
                if (seconds < 0) continue
                minutes += ceil(seconds / 60.0).toInt().coerceAtLeast(0)
                if (forecast.optInt("byTelemetry", 0) != 0) telemetry = true
            }
            if (minutes.isEmpty()) continue
            arrivals += MoscowArrival(
                routeId = p.optString("id"),
                routeNumber = p.optString("number").trim().ifBlank { "?" },
                mode = modeFromType(p.optString("type")),
                color = parseColor(p.optString("color")),
                destination = p.optString("lastStopName").trim(),
                minutes = minutes.sorted().take(3),
            )
        }
        return MoscowStopForecast(
            stopId = root.optString("id", stopId),
            stopName = root.optString("name").trim(),
            arrivals = arrivals.sortedWith(compareBy({ it.minutes.firstOrNull() ?: 999 }, { it.routeNumber })),
            fetchedAtMillis = System.currentTimeMillis(),
        )
    }

    /** Decodes a Google Encoded Polyline (precision 1e5) into WGS-84 points. */
    fun decodePolyline(encoded: String): List<LatLon> {
        if (encoded.isBlank()) return emptyList()
        val result = ArrayList<LatLon>()
        var index = 0
        var lat = 0
        var lon = 0
        while (index < encoded.length) {
            var shift = 0
            var value = 0
            var byte: Int
            do {
                if (index >= encoded.length) return result
                byte = encoded[index++].code - 63
                value = value or ((byte and 0x1f) shl shift)
                shift += 5
            } while (byte >= 0x20)
            lat += if ((value and 1) != 0) (value shr 1).inv() else value shr 1

            shift = 0
            value = 0
            do {
                if (index >= encoded.length) return result
                byte = encoded[index++].code - 63
                value = value or ((byte and 0x1f) shl shift)
                shift += 5
            } while (byte >= 0x20)
            lon += if ((value and 1) != 0) (value shr 1).inv() else value shr 1

            result += LatLon(lat / 1e5, lon / 1e5)
        }
        return result
    }

    fun parseColor(value: String?, fallback: Long = 0xFF006B5E): Long {
        val raw = value?.trim()?.removePrefix("#") ?: return fallback
        if (raw.length != 6) return fallback
        val rgb = raw.toLongOrNull(16) ?: return fallback
        return 0xFF000000 or rgb
    }

    private fun modeFromLabel(label: String): TransitMode = when {
        label.contains("трамвай", ignoreCase = true) -> TransitMode.TRAM
        label.contains("троллейбус", ignoreCase = true) -> TransitMode.TROLLEYBUS
        label.contains("электробус", ignoreCase = true) -> TransitMode.ELECTRIC_BUS
        else -> TransitMode.BUS
    }

    private fun modeFromType(type: String): TransitMode = when (type.lowercase()) {
        "tram" -> TransitMode.TRAM
        "trolleybus", "trolley" -> TransitMode.TROLLEYBUS
        "electrobus" -> TransitMode.ELECTRIC_BUS
        else -> TransitMode.BUS
    }
}
