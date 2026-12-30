package com.mapsd3.geo

/** One scheduled departure from GTFS static data (never generated or interpolated). */
data class GtfsDeparture(
    val stopId: String,
    val routeId: String,
    val routeShortName: String,
    val headsign: String,
    val tripId: String,
    val departureTime: String,
    val minutesUntil: Int,
)

/**
 * Minimal GTFS static schedule index used as the honest degradation path when OTP is not configured.
 * It reads standard stops.txt / routes.txt / trips.txt / stop_times.txt CSV files and only returns
 * real departures that exist in the feed; it never invents trips or times.
 */
class GtfsSchedule internal constructor(
    private val tripsByStop: Map<String, List<TripTime>>,
    val stopNames: Map<String, String>,
) {
    internal data class TripTime(
        val stopId: String,
        val tripId: String,
        val routeId: String,
        val routeShortName: String,
        val headsign: String,
        val departureSeconds: Int,
        val departureTime: String,
    )

    val isEmpty: Boolean get() = tripsByStop.isEmpty()

    fun departures(stopId: String, minuteOfDay: Int, limit: Int = 6): List<GtfsDeparture> {
        if (limit <= 0) return emptyList()
        val nowSeconds = minuteOfDay.coerceAtLeast(0) * 60
        return tripsByStop[stopId].orEmpty()
            .asSequence()
            .filter { it.departureSeconds >= nowSeconds }
            .sortedWith(compareBy({ it.departureSeconds }, { it.routeShortName }, { it.tripId }))
            .take(limit)
            .map { t ->
                GtfsDeparture(
                    stopId = t.stopId,
                    routeId = t.routeId,
                    routeShortName = t.routeShortName,
                    headsign = t.headsign,
                    tripId = t.tripId,
                    departureTime = t.departureTime,
                    minutesUntil = ((t.departureSeconds - nowSeconds) + 59) / 60,
                )
            }
            .toList()
    }

    companion object {
        fun empty(): GtfsSchedule = GtfsSchedule(emptyMap(), emptyMap())

        /** Parse unpacked GTFS text files. Keys are file names such as "stops.txt", "routes.txt". */
        fun parse(files: Map<String, String>): GtfsSchedule {
            val stops = parseCsv(files["stops.txt"].orEmpty())
                .mapNotNull { row ->
                    val id = row["stop_id"].orEmpty().trim()
                    if (id.isEmpty()) null else id to row["stop_name"].orEmpty().trim()
                }
                .toMap()
            val routes = parseCsv(files["routes.txt"].orEmpty())
                .associate { row ->
                    val id = row["route_id"].orEmpty().trim()
                    id to (row["route_short_name"].orEmpty().trim().ifBlank { row["route_long_name"].orEmpty().trim() })
                }
            val trips = parseCsv(files["trips.txt"].orEmpty())
                .associate { row ->
                    val id = row["trip_id"].orEmpty().trim()
                    id to (row["route_id"].orEmpty().trim() to row["trip_headsign"].orEmpty().trim())
                }
            val byStop = HashMap<String, MutableList<TripTime>>()
            for (row in parseCsv(files["stop_times.txt"].orEmpty())) {
                val tripId = row["trip_id"].orEmpty().trim()
                val stopId = row["stop_id"].orEmpty().trim()
                if (tripId.isEmpty() || stopId.isEmpty()) continue
                val timeText = row["departure_time"].orEmpty().trim().ifBlank { row["arrival_time"].orEmpty().trim() }
                val seconds = parseGtfsTime(timeText) ?: continue
                val trip = trips[tripId] ?: continue
                val routeId = trip.first
                val shortName = routes[routeId].orEmpty().ifBlank { routeId }
                byStop.getOrPut(stopId) { ArrayList() } += TripTime(
                    stopId = stopId,
                    tripId = tripId,
                    routeId = routeId,
                    routeShortName = shortName,
                    headsign = trip.second,
                    departureSeconds = seconds,
                    departureTime = timeText.take(5),
                )
            }
            return GtfsSchedule(byStop, stops)
        }

        /** Parses "HH:MM:SS" (hours may be >= 24 for after-midnight trips) into seconds. */
        fun parseGtfsTime(value: String): Int? {
            val parts = value.trim().split(":")
            if (parts.size !in 2..3) return null
            val h = parts[0].toIntOrNull() ?: return null
            val m = parts[1].toIntOrNull() ?: return null
            val s = parts.getOrNull(2)?.toIntOrNull() ?: 0
            if (h < 0 || m !in 0..59 || s !in 0..59) return null
            return h * 3600 + m * 60 + s
        }

        /** Small RFC-4180-style CSV parser (quotes, escaped quotes, CRLF/LF, BOM). */
        internal fun parseCsv(text: String): List<Map<String, String>> {
            val src = text.removePrefix("\uFEFF")
            if (src.isBlank()) return emptyList()
            val rows = ArrayList<List<String>>()
            val row = ArrayList<String>()
            val field = StringBuilder()
            var inQuotes = false
            var i = 0
            while (i < src.length) {
                val c = src[i]
                if (inQuotes) {
                    if (c == '"') {
                        if (i + 1 < src.length && src[i + 1] == '"') {
                            field.append('"')
                            i++
                        } else {
                            inQuotes = false
                        }
                    } else {
                        field.append(c)
                    }
                } else {
                    when (c) {
                        '"' -> inQuotes = true
                        ',' -> {
                            row += field.toString()
                            field.setLength(0)
                        }
                        '\r' -> {
                            if (i + 1 < src.length && src[i + 1] == '\n') i++
                            row += field.toString()
                            field.setLength(0)
                            rows += row.toList()
                            row.clear()
                        }
                        '\n' -> {
                            row += field.toString()
                            field.setLength(0)
                            rows += row.toList()
                            row.clear()
                        }
                        else -> field.append(c)
                    }
                }
                i++
            }
            if (field.isNotEmpty() || row.isNotEmpty()) {
                row += field.toString()
                rows += row.toList()
            }
            if (rows.isEmpty()) return emptyList()
            val header = rows.first().map { it.trim().lowercase() }
            val out = ArrayList<Map<String, String>>(rows.size - 1)
            for (r in 1 until rows.size) {
                val values = rows[r]
                if (values.all { it.isBlank() }) continue
                val map = HashMap<String, String>()
                for (c in header.indices) map[header[c]] = values.getOrElse(c) { "" }
                out += map
            }
            return out
        }
    }
}
