package com.mapsd3.geo

import kotlin.math.ceil
import org.json.JSONArray
import org.json.JSONObject

/** Parsers for OSS geo providers (Photon, Nominatim, Valhalla, OSRM, OTP2 GraphQL) and BFF JSON. */
object GeoParsers {

    /** Decodes Google/Valhalla encoded polyline. Valhalla uses precision 6, OTP/Google use 5. */
    fun decodePolyline(encoded: String, precision: Int = 6): List<GeoLatLon> {
        if (encoded.isBlank()) return emptyList()
        val result = ArrayList<GeoLatLon>()
        var index = 0
        var lat = 0
        var lon = 0
        val factor = Math.pow(10.0, precision.toDouble())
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
            result += GeoLatLon(lat / factor, lon / factor)
        }
        return result
    }

    // ------------------------------------------------------------------ Photon

    fun parsePhoton(root: JSONObject): List<GeoPlace> {
        val features = root.optJSONArray("features") ?: return emptyList()
        val out = ArrayList<GeoPlace>()
        for (i in 0 until features.length()) {
            features.optJSONObject(i)?.let { parsePhotonFeature(it) }?.let { out += it }
        }
        return out
    }

    fun parsePhotonReverse(root: JSONObject): GeoPlace? {
        val features = root.optJSONArray("features") ?: return null
        for (i in 0 until features.length()) {
            features.optJSONObject(i)?.let { parsePhotonFeature(it) }?.let { return it }
        }
        return null
    }

    private fun parsePhotonFeature(feature: JSONObject): GeoPlace? {
        val geometry = feature.optJSONObject("geometry") ?: return null
        val coords = geometry.optJSONArray("coordinates") ?: return null
        if (coords.length() < 2) return null
        val lon = coords.optDouble(0)
        val lat = coords.optDouble(1)
        if (lat.isNaN() || lon.isNaN()) return null
        val p = feature.optJSONObject("properties") ?: JSONObject()
        val streetLine = listOf(p.optString("street"), p.optString("housenumber"))
            .filter { it.isNotBlank() }.joinToString(" ")
        val cityLine = listOf(p.optString("postcode"), p.optString("city"))
            .filter { it.isNotBlank() }.joinToString(" ")
        val name = p.optString("name").trim().ifBlank { streetLine.ifBlank { p.optString("city").trim() } }
        if (name.isBlank()) return null
        val address = listOfNotNull(
            streetLine.takeIf { it.isNotBlank() && it != name },
            cityLine.takeIf { it.isNotBlank() },
            p.optString("state").trim().takeIf { it.isNotBlank() },
            p.optString("country").trim().takeIf { it.isNotBlank() },
        ).distinct().joinToString(", ")
        val category = listOf(p.optString("osm_key"), p.optString("osm_value"))
            .filter { it.isNotBlank() }.joinToString(":")
        val id = "photon:${p.optString("osm_type")}:${p.optString("osm_id")}"
            .takeIf { p.optString("osm_id").isNotBlank() }
            ?: "photon:$lat,$lon:$name"
        return GeoPlace(id = id, name = name, address = address, lat = lat, lon = lon, category = category, source = "photon")
    }

    // --------------------------------------------------------------- Nominatim

    fun parseNominatim(array: JSONArray): List<GeoPlace> {
        val out = ArrayList<GeoPlace>()
        for (i in 0 until array.length()) {
            array.optJSONObject(i)?.let { parseNominatimObject(it) }?.let { out += it }
        }
        return out
    }

    fun parseNominatimReverse(root: JSONObject): GeoPlace? = parseNominatimObject(root)

    private fun parseNominatimObject(o: JSONObject): GeoPlace? {
        val lat = o.optString("lat").toDoubleOrNull() ?: o.optDouble("lat").takeIf { !it.isNaN() } ?: return null
        val lon = o.optString("lon").toDoubleOrNull() ?: o.optDouble("lon").takeIf { !it.isNaN() } ?: return null
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
        val displayName = o.optString("display_name").trim()
        val name = o.optString("name").trim().ifBlank { displayName.substringBefore(",").trim() }
        if (name.isBlank() && displayName.isBlank()) return null
        val id = when {
            o.optString("place_id").isNotBlank() -> "nominatim:${o.optString("place_id")}"
            o.optString("osm_id").isNotBlank() -> "nominatim:${o.optString("osm_type")}:${o.optString("osm_id")}"
            else -> "nominatim:$lat,$lon"
        }
        val category = listOf(o.optString("category"), o.optString("type"))
            .filter { it.isNotBlank() }.joinToString(":")
        return GeoPlace(
            id = id,
            name = name.ifBlank { displayName.substringBefore(",") },
            address = displayName,
            lat = lat,
            lon = lon,
            category = category,
            source = "nominatim",
        )
    }

    // ---------------------------------------------------------------- Valhalla

    fun parseValhalla(root: JSONObject, mode: GeoMode): List<GeoRoute> {
        if (root.has("error_code") || root.has("error")) {
            throw GeoParseException("valhalla: ${root.optString("error")} ${root.optString("status_message")}".trim())
        }
        val trip = root.optJSONObject("trip") ?: throw GeoParseException("valhalla: no trip")
        val summary = trip.optJSONObject("summary") ?: JSONObject()
        val lengthKm = summary.optDouble("length", 0.0).takeIf { !it.isNaN() } ?: 0.0
        val timeSec = summary.optDouble("time", 0.0).takeIf { !it.isNaN() } ?: 0.0
        val geometry = ArrayList<GeoLatLon>()
        val steps = ArrayList<GeoStep>()
        val legs = trip.optJSONArray("legs") ?: JSONArray()
        for (i in 0 until legs.length()) {
            val leg = legs.optJSONObject(i) ?: continue
            geometry += decodePolyline(leg.optString("shape"), 6)
            val maneuvers = leg.optJSONArray("maneuvers") ?: JSONArray()
            for (m in 0 until maneuvers.length()) {
                val maneuver = maneuvers.optJSONObject(m) ?: continue
                val instruction = maneuver.optString("instruction").trim()
                if (instruction.isNotBlank()) {
                    val length = maneuver.optDouble("length", 0.0).takeIf { !it.isNaN() } ?: 0.0
                    steps += GeoStep(instruction, length * 1000.0)
                }
            }
        }
        if (geometry.size < 2) throw GeoParseException("valhalla: empty geometry")
        val firstStreet = steps.firstOrNull()?.instruction.orEmpty().ifBlank { "Маршрут Valhalla" }
        return listOf(
            GeoRoute(
                id = "valhalla:${mode.name.lowercase()}:${geometry.first().toFixedKey()}:${geometry.last().toFixedKey()}",
                mode = mode,
                distanceKm = lengthKm,
                durationMinutes = ceil(timeSec / 60.0).toInt().coerceAtLeast(1),
                summary = firstStreet,
                geometry = geometry,
                steps = steps,
                source = "valhalla",
            ),
        )
    }

    // -------------------------------------------------------------------- OSRM

    fun parseOsrm(root: JSONObject, mode: GeoMode): List<GeoRoute> {
        if (root.optString("code") != "Ok") {
            throw GeoParseException("osrm: ${root.optString("code")} ${root.optString("message")}".trim())
        }
        val routes = root.optJSONArray("routes") ?: return emptyList()
        val out = ArrayList<GeoRoute>()
        for (i in 0 until routes.length()) {
            val r = routes.optJSONObject(i) ?: continue
            val geometry = ArrayList<GeoLatLon>()
            val coords = r.optJSONObject("geometry")?.optJSONArray("coordinates") ?: JSONArray()
            for (c in 0 until coords.length()) {
                val pair = coords.optJSONArray(c) ?: continue
                if (pair.length() >= 2) geometry += GeoLatLon(pair.optDouble(1), pair.optDouble(0))
            }
            if (geometry.size < 2) continue
            val steps = ArrayList<GeoStep>()
            val legs = r.optJSONArray("legs") ?: JSONArray()
            for (l in 0 until legs.length()) {
                val leg = legs.optJSONObject(l) ?: continue
                val rawSteps = leg.optJSONArray("steps") ?: JSONArray()
                for (s in 0 until rawSteps.length()) {
                    val step = rawSteps.optJSONObject(s) ?: continue
                    val maneuver = step.optJSONObject("maneuver") ?: JSONObject()
                    val action = when (maneuver.optString("type")) {
                        "depart" -> "Начните движение"
                        "arrive" -> "Прибытие"
                        "turn" -> when (maneuver.optString("modifier")) {
                            "left" -> "Поверните налево"
                            "right" -> "Поверните направо"
                            "slight left" -> "Плавно поверните налево"
                            "slight right" -> "Плавно поверните направо"
                            "sharp left" -> "Резко поверните налево"
                            "sharp right" -> "Резко поверните направо"
                            "uturn" -> "Развернитесь"
                            else -> "Поверните"
                        }
                        "new name", "continue" -> "Продолжайте движение"
                        "merge" -> "Вливайтесь в поток"
                        "fork" -> "Держитесь нужного направления"
                        "roundabout", "rotary" -> "Въезжайте на круговое движение"
                        "exit roundabout", "exit rotary" -> "Выезжайте с кругового движения"
                        "end of road" -> "В конце дороги поверните"
                        else -> "Следуйте"
                    }
                    val street = step.optString("name").trim()
                    val instruction = if (street.isBlank()) action else "$action по $street"
                    val distance = step.optDouble("distance", 0.0).takeIf { !it.isNaN() } ?: 0.0
                    steps += GeoStep(instruction, distance)
                }
            }
            val distanceM = r.optDouble("distance", 0.0).takeIf { !it.isNaN() } ?: 0.0
            val durationS = r.optDouble("duration", 0.0).takeIf { !it.isNaN() } ?: 0.0
            out += GeoRoute(
                id = "osrm:${mode.name.lowercase()}:$i:${geometry.first().toFixedKey()}:${geometry.last().toFixedKey()}",
                mode = mode,
                distanceKm = distanceM / 1000.0,
                durationMinutes = ceil(durationS / 60.0).toInt().coerceAtLeast(1),
                summary = "Резервный маршрут OSRM",
                geometry = geometry,
                steps = steps,
                source = "osrm",
                degraded = true,
                degradationReason = "valhalla_fallback_osrm",
            )
        }
        return out
    }

    // -------------------------------------------------------------- OTP2 GraphQL

    fun parseOtpGraphQl(root: JSONObject): List<GeoRoute> {
        val errors = root.optJSONArray("errors")
        if (errors != null && errors.length() > 0) {
            throw GeoParseException("otp: ${errors.optJSONObject(0)?.optString("message").orEmpty()}")
        }
        val plan = root.optJSONObject("data")?.optJSONObject("plan")
            ?: throw GeoParseException("otp: no data.plan")
        val itineraries = plan.optJSONArray("itineraries") ?: return emptyList()
        val out = ArrayList<GeoRoute>()
        for (i in 0 until itineraries.length()) {
            val it = itineraries.optJSONObject(i) ?: continue
            val geometry = ArrayList<GeoLatLon>()
            val steps = ArrayList<GeoStep>()
            var distanceM = 0.0
            val legs = it.optJSONArray("legs") ?: JSONArray()
            for (l in 0 until legs.length()) {
                val leg = legs.optJSONObject(l) ?: continue
                val points = leg.optJSONObject("legGeometry")?.optString("points").orEmpty()
                geometry += decodePolyline(points, 5)
                val legDistance = leg.optDouble("distance", 0.0).takeIf { !it.isNaN() } ?: 0.0
                distanceM += legDistance
                val mode = leg.optString("mode").uppercase()
                val fromName = leg.optJSONObject("from")?.optString("name").orEmpty()
                val toName = leg.optJSONObject("to")?.optString("name").orEmpty()
                val shortName = leg.optJSONObject("route")?.optString("shortName").orEmpty()
                val instruction = when (mode) {
                    "WALK" -> "Пешком до «$toName»"
                    "BUS" -> "Автобус $shortName до «$toName»"
                    "TRAM" -> "Трамвай $shortName до «$toName»"
                    "RAIL", "SUBWAY", "FERRY" -> "Транспорт $shortName до «$toName»"
                    else -> "${mode.lowercase().replaceFirstChar { it.uppercase() }} $shortName: «$fromName» → «$toName»"
                }
                steps += GeoStep(instruction, legDistance)
            }
            if (geometry.size < 2) continue
            val durationSec = it.optDouble("duration", 0.0).takeIf { !it.isNaN() } ?: 0.0
            val start = it.optString("startTime").takeIf { it.isNotBlank() }
            out += GeoRoute(
                id = "otp:$i:${geometry.first().toFixedKey()}:${geometry.last().toFixedKey()}",
                mode = GeoMode.TRANSIT,
                distanceKm = distanceM / 1000.0,
                durationMinutes = ceil(durationSec / 60.0).toInt().coerceAtLeast(1),
                summary = if (start != null) "OTP · отправление $start" else "Маршрут OTP",
                geometry = geometry,
                steps = steps,
                source = "otp",
            )
        }
        return out
    }

    // ---------------------------------------------------------------- BFF JSON

    fun parseBffPlaces(root: JSONObject): List<GeoPlace> {
        val array = root.optJSONArray("places") ?: JSONArray().also { root.optJSONObject("place")?.let { p -> it.put(p) } }
        val out = ArrayList<GeoPlace>()
        for (i in 0 until array.length()) {
            array.optJSONObject(i)?.let { parseGeoPlace(it) }?.let { out += it }
        }
        return out
    }

    fun parseGeoPlace(o: JSONObject): GeoPlace? {
        val lat = o.optDouble("lat")
        val lon = o.optDouble("lon")
        if (lat.isNaN() || lon.isNaN() || lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
        val name = o.optString("name").trim()
        if (name.isBlank()) return null
        return GeoPlace(
            id = o.optString("id").ifBlank { "$lat,$lon:$name" },
            name = name,
            address = o.optString("address").trim(),
            lat = lat,
            lon = lon,
            category = o.optString("category").trim(),
            source = o.optString("source").ifBlank { "photon" },
        )
    }

    fun parseBffRoutes(root: JSONObject): List<GeoRoute> {
        val array = root.optJSONArray("routes") ?: return emptyList()
        val out = ArrayList<GeoRoute>()
        val fallbackDegraded = root.optBoolean("degraded", false)
        val fallbackReason = root.optString("reason").takeIf { it.isNotBlank() }
        val fallbackSource = root.optString("source").takeIf { it.isNotBlank() } ?: "valhalla"
        for (i in 0 until array.length()) {
            val o = array.optJSONObject(i) ?: continue
            val mode = runCatching { GeoMode.valueOf(o.optString("mode").uppercase()) }.getOrDefault(GeoMode.CAR)
            val geometry = ArrayList<GeoLatLon>()
            val rawGeometry = o.optJSONArray("geometry") ?: JSONArray()
            for (g in 0 until rawGeometry.length()) {
                val item = rawGeometry.opt(g)
                when (item) {
                    is JSONObject -> {
                        val lat = item.optDouble("lat")
                        val lon = item.optDouble("lon")
                        if (!lat.isNaN() && !lon.isNaN()) geometry += GeoLatLon(lat, lon)
                    }
                    is JSONArray -> if (item.length() >= 2) geometry += GeoLatLon(item.optDouble(0), item.optDouble(1))
                }
            }
            val steps = ArrayList<GeoStep>()
            val rawSteps = o.optJSONArray("steps") ?: JSONArray()
            for (s in 0 until rawSteps.length()) {
                val step = rawSteps.optJSONObject(s) ?: continue
                steps += GeoStep(step.optString("instruction"), step.optDouble("distanceMeters", 0.0))
            }
            out += GeoRoute(
                id = o.optString("id").ifBlank { "$fallbackSource:$i" },
                mode = mode,
                distanceKm = o.optDouble("distanceKm", 0.0),
                durationMinutes = o.optInt("durationMinutes", 1).coerceAtLeast(1),
                summary = o.optString("summary"),
                geometry = geometry,
                steps = steps,
                source = o.optString("source").ifBlank { fallbackSource },
                degraded = o.optBoolean("degraded", fallbackDegraded),
                degradationReason = o.optString("degradationReason").takeIf { it.isNotBlank() } ?: fallbackReason,
            )
        }
        return out
    }
}
