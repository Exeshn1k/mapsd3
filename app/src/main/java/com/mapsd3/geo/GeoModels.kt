package com.mapsd3.geo

/** Latitude/longitude pair used by the OSS geo layer (degrees, WGS-84). */
data class GeoLatLon(val lat: Double, val lon: Double)

enum class GeoMode(val valhallaCosting: String, val osrmProfile: String) {
    CAR("auto", "driving"),
    BIKE("bicycle", "bike"),
    FOOT("pedestrian", "foot"),
    TRANSIT("multimodal", "driving"),
}

data class GeoPlace(
    val id: String,
    val name: String,
    val address: String,
    val lat: Double,
    val lon: Double,
    val category: String = "",
    val source: String = "photon",
)

data class GeoStep(
    val instruction: String,
    val distanceMeters: Double,
)

data class GeoRoute(
    val id: String,
    val mode: GeoMode,
    val distanceKm: Double,
    val durationMinutes: Int,
    val summary: String = "",
    val geometry: List<GeoLatLon>,
    val steps: List<GeoStep> = emptyList(),
    val source: String = "valhalla",
    val degraded: Boolean = false,
    val degradationReason: String? = null,
)

sealed interface GeoResult<out T> {
    data class Success<T>(
        val value: T,
        val degraded: Boolean = false,
        val reason: String? = null,
    ) : GeoResult<T>

    data class Failure(
        val code: GeoErrorCode,
        val message: String,
    ) : GeoResult<Nothing>
}

enum class GeoErrorCode { OFFLINE, TIMEOUT, UPSTREAM_ERROR, NOT_CONFIGURED, PARSE_ERROR, EMPTY }

data class GeoBackendHealth(
    val ok: Boolean,
    val providers: Map<String, Boolean> = emptyMap(),
    val message: String? = null,
)

internal class GeoHttpException(val statusCode: Int, message: String) : Exception(message)

internal class GeoParseException(message: String) : Exception(message)

internal fun GeoLatLon.toFixedKey(): String =
    java.lang.String.format(java.util.Locale.US, "%.5f,%.5f", lat, lon)
