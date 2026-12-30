package com.mapsd3.transport

import com.mapsd3.data.TransitMode
import org.json.JSONArray
import org.json.JSONObject

/**
 * Real-time public transport of Saint Petersburg from the official city portal
 * "Портал общественного транспорта Санкт-Петербурга" (transport.orgp.spb.ru).
 *
 * Endpoints used (public, no API key):
 *  - GET /api/visary/geometry/vehicle?transports=0,1,2&bbox=...  live vehicle coordinates
 *  - GET /api/visary/route/all?skip=0&take=9999&desc=false       route directory
 *  - GET /api/visary/stop/byRoute?routeId=...                    route stops + shape
 *  - GET /api/visary/stop/{stopId}                               next scheduled arrival board
 */
object SpbOrgpApi {
    private const val BASE = "https://transport.orgp.spb.ru"
    // bbox = minLon,maxLat,maxLon,minLat? The portal expects lonEast,latNorth,lonWest,latSouth.
    private const val SPB_BBOX = "30.90,60.20,29.30,59.45"

    suspend fun fetchVehicles(): List<SpbVehicle> {
        val raw = HttpJson.get("$BASE/api/visary/geometry/vehicle?transports=0,1,2&bbox=$SPB_BBOX")
        return parseVehicles(JSONArray(raw))
    }

    internal fun parseVehicles(array: JSONArray): List<SpbVehicle> {
        val result = ArrayList<SpbVehicle>(array.length())
        for (i in 0 until array.length()) {
            val o = array.optJSONObject(i) ?: continue
            val loc = o.optJSONObject("Location") ?: continue
            if (!loc.has("Latitude") || !loc.has("Longitude")) continue
            val mode = when (o.optString("TransportType").lowercase()) {
                "tram" -> TransitMode.TRAM
                "trolley", "trolleybus" -> TransitMode.TROLLEYBUS
                else -> TransitMode.BUS
            }
            val routeId = o.optInt("RouteId")
            val vehicleId = o.optString("VehicleId")
            val number = o.optString("RouteShortName").ifBlank { "?" }
            val label = o.optString("VehicleLabel").ifBlank { o.optString("LicencePlate") }
            result += SpbVehicle(
                id = "$routeId:$vehicleId",
                routeId = routeId,
                routeNumber = number,
                mode = mode,
                lat = loc.optDouble("Latitude"),
                lon = loc.optDouble("Longitude"),
                vehicleLabel = label,
                direction = o.optInt("Direction"),
                updatedAt = o.optString("DateTime"),
                speedRaw = o.optInt("Velocity"),
            )
        }
        return result.sortedWith(compareBy({ it.routeNumber.length }, { it.routeNumber }, { it.vehicleLabel }))
    }

    suspend fun fetchRoutes(): List<SpbRoute> {
        val raw = HttpJson.get("$BASE/api/visary/route/all?skip=0&take=9999&desc=false")
        return parseRoutes(JSONArray(raw))
    }

    internal fun parseRoutes(array: JSONArray): List<SpbRoute> {
        val result = ArrayList<SpbRoute>(array.length())
        for (i in 0 until array.length()) {
            val o = array.optJSONObject(i) ?: continue
            val id = o.optInt("Id")
            val number = o.optString("ShortName").trim()
            if (id <= 0 || number.isBlank()) continue
            result += SpbRoute(id = id, number = number, name = o.optString("LongName").trim())
        }
        return result.distinctBy { it.id }
    }

    suspend fun fetchRouteDetail(routeId: Int): SpbRouteDetail {
        val raw = HttpJson.get("$BASE/api/visary/stop/byRoute?routeId=$routeId")
        return parseRouteDetail(JSONObject(raw), routeId)
    }

    internal fun parseRouteDetail(root: JSONObject, routeId: Int): SpbRouteDetail {
        val number = root.optString("Number").trim().ifBlank { routeId.toString() }
        val mode = modeOf(root.optString("TransportType"))
        val price = root.optDouble("Price").takeIf { !it.isNaN() && it > 0.0 }?.let { formatPrice(it) }
        val direction = root.optJSONArray("Directions")?.optJSONObject(0)
        val items = direction?.optJSONArray("Items") ?: JSONArray()
        val stops = ArrayList<SpbStop>()
        val shape = ArrayList<LatLon>()
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            if (i == 0) {
                addStop(
                    stops,
                    SpbStop(
                        id = item.optInt("StartStopId"),
                        name = item.optString("StartStopName").trim(),
                        lat = item.optDouble("StartStopLatitude"),
                        lon = item.optDouble("StartStopLongitude"),
                        road = item.optString("StartStopRoad").trim(),
                    ),
                )
            }
            addStop(
                stops,
                SpbStop(
                    id = item.optInt("FinishStopId"),
                    name = item.optString("FinishStopName").trim(),
                    lat = item.optDouble("FinishStopLatitude"),
                    lon = item.optDouble("FinishStopLongitude"),
                    road = item.optString("FinishStopRoad").trim(),
                ),
            )
            parseShape(item.optString("Shape"), shape)
        }
        return SpbRouteDetail(routeId = routeId, number = number, mode = mode, price = price, stops = stops, shape = shape)
    }

    suspend fun fetchStopBoard(stopId: Int): SpbStopBoard {
        val raw = HttpJson.get("$BASE/api/visary/stop/$stopId")
        return parseStopBoard(JSONObject(raw), stopId)
    }

    internal fun parseStopBoard(root: JSONObject, stopId: Int): SpbStopBoard {
        val routes = root.optJSONArray("Routes") ?: JSONArray()
        val arrivals = ArrayList<SpbStopArrival>()
        for (i in 0 until routes.length()) {
            val r = routes.optJSONObject(i) ?: continue
            val time = r.optString("ArrivalTime").trim()
            if (time.isBlank()) continue
            arrivals += SpbStopArrival(
                routeNumber = r.optString("ShortName").trim().ifBlank { "?" },
                mode = modeOf(r.optString("TransportType")),
                destination = r.optString("FinishStopName").trim(),
                arrivalTime = time.take(5),
            )
        }
        return SpbStopBoard(
            stopId = root.optInt("Id", stopId),
            name = root.optString("Name").trim(),
            arrivals = arrivals.sortedWith(compareBy({ it.arrivalTime }, { it.routeNumber })),
        )
    }

    private fun addStop(list: MutableList<SpbStop>, stop: SpbStop) {
        if (stop.id == 0 || stop.name.isBlank()) return
        if (list.lastOrNull()?.id != stop.id) list += stop
    }

    private fun parseShape(shape: String, out: MutableList<LatLon>) {
        if (shape.isBlank()) return
        shape.split(",").forEach { pair ->
            val parts = pair.trim().split(" ")
            if (parts.size < 2) return@forEach
            val lon = parts[0].toDoubleOrNull() ?: return@forEach
            val lat = parts[1].toDoubleOrNull() ?: return@forEach
            val point = LatLon(lat, lon)
            if (out.lastOrNull() != point) out += point
        }
    }

    private fun formatPrice(value: Double): String =
        if (value % 1.0 == 0.0) value.toInt().toString() else String.format(java.util.Locale.US, "%.2f", value)

    private fun modeOf(raw: String): TransitMode = when (raw.lowercase()) {
        "tram" -> TransitMode.TRAM
        "trolley", "trolleybus" -> TransitMode.TROLLEYBUS
        else -> TransitMode.BUS
    }
}
