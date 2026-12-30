package com.mapsd3.geo

import org.json.JSONArray
import org.json.JSONObject

/** JSON codec used for the on-device cache and for normalized BFF payloads. */
object GeoCodec {
    fun encodePlaces(places: List<GeoPlace>): String =
        JSONArray().also { arr -> places.forEach { arr.put(encodePlace(it)) } }.toString()

    fun decodePlaces(json: String): List<GeoPlace> = runCatching {
        val arr = JSONArray(json)
        val out = ArrayList<GeoPlace>(arr.length())
        for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { decodePlace(it) }?.let { out += it }
        out
    }.getOrDefault(emptyList())

    fun encodePlace(p: GeoPlace): JSONObject = JSONObject()
        .put("id", p.id)
        .put("name", p.name)
        .put("address", p.address)
        .put("lat", p.lat)
        .put("lon", p.lon)
        .put("category", p.category)
        .put("source", p.source)

    fun decodePlace(o: JSONObject): GeoPlace? {
        val lat = o.optDouble("lat")
        val lon = o.optDouble("lon")
        if (lat.isNaN() || lon.isNaN()) return null
        return GeoPlace(
            id = o.optString("id"),
            name = o.optString("name"),
            address = o.optString("address"),
            lat = lat,
            lon = lon,
            category = o.optString("category"),
            source = o.optString("source"),
        )
    }

    fun encodeRoutes(routes: List<GeoRoute>): String =
        JSONArray().also { arr -> routes.forEach { arr.put(encodeRoute(it)) } }.toString()

    fun decodeRoutes(json: String): List<GeoRoute> = runCatching {
        val arr = JSONArray(json)
        val out = ArrayList<GeoRoute>(arr.length())
        for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { decodeRoute(it) }?.let { out += it }
        out
    }.getOrDefault(emptyList())

    fun encodeRoute(r: GeoRoute): JSONObject = JSONObject()
        .put("id", r.id)
        .put("mode", r.mode.name)
        .put("distanceKm", r.distanceKm)
        .put("durationMinutes", r.durationMinutes)
        .put("summary", r.summary)
        .put("geometry", JSONArray().also { arr -> r.geometry.forEach { arr.put(JSONObject().put("lat", it.lat).put("lon", it.lon)) } })
        .put("steps", JSONArray().also { arr -> r.steps.forEach { arr.put(JSONObject().put("instruction", it.instruction).put("distanceMeters", it.distanceMeters)) } })
        .put("source", r.source)
        .put("degraded", r.degraded)
        .put("degradationReason", r.degradationReason ?: JSONObject.NULL)

    fun decodeRoute(o: JSONObject): GeoRoute? {
        val geometry = ArrayList<GeoLatLon>()
        val rawGeometry = o.optJSONArray("geometry") ?: JSONArray()
        for (i in 0 until rawGeometry.length()) {
            val g = rawGeometry.optJSONObject(i) ?: continue
            geometry += GeoLatLon(g.optDouble("lat"), g.optDouble("lon"))
        }
        if (geometry.isEmpty()) return null
        val steps = ArrayList<GeoStep>()
        val rawSteps = o.optJSONArray("steps") ?: JSONArray()
        for (i in 0 until rawSteps.length()) {
            val s = rawSteps.optJSONObject(i) ?: continue
            steps += GeoStep(s.optString("instruction"), s.optDouble("distanceMeters", 0.0))
        }
        return GeoRoute(
            id = o.optString("id"),
            mode = runCatching { GeoMode.valueOf(o.optString("mode")) }.getOrDefault(GeoMode.CAR),
            distanceKm = o.optDouble("distanceKm", 0.0),
            durationMinutes = o.optInt("durationMinutes", 1).coerceAtLeast(1),
            summary = o.optString("summary"),
            geometry = geometry,
            steps = steps,
            source = o.optString("source"),
            degraded = o.optBoolean("degraded", false),
            degradationReason = if (o.isNull("degradationReason")) null else o.optString("degradationReason").takeIf { it.isNotBlank() },
        )
    }
}
