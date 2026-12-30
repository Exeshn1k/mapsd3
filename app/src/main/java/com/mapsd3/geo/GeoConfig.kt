package com.mapsd3.geo

import com.mapsd3.BuildConfig
import org.json.JSONObject

/**
 * Compile-time configuration of the OSS geo stack. Values come from BuildConfig
 * (local.properties or environment, see docs/GEO_OSS_MIGRATION.md). No key is committed.
 */
object GeoConfig {
    const val USER_AGENT = "mapsd3/1.3 (Android; https://github.com/Exeshn1k/mapsd3)"
    const val OSM_ATTRIBUTION = "© OpenStreetMap contributors"
    const val DEFAULT_MAP_CENTER_LAT = 55.7539
    const val DEFAULT_MAP_CENTER_LON = 37.6208
    const val DEFAULT_MAP_ZOOM = 10.5f

    val provider: String get() = BuildConfig.GEO_PROVIDER.trim().lowercase().ifBlank { "oss" }
    val useOss: Boolean get() = provider != "yandex"

    val bffBaseUrl: String get() = BuildConfig.GEO_BFF_URL.trim().trimEnd('/')
    val hasBff: Boolean get() = bffBaseUrl.isNotBlank()

    val photonBaseUrl: String get() = BuildConfig.GEO_PHOTON_URL.trim().trimEnd('/').ifBlank { "https://photon.komoot.io" }
    val valhallaBaseUrl: String get() = BuildConfig.GEO_VALHALLA_URL.trim().trimEnd('/').ifBlank { "https://valhalla1.openstreetmap.de" }
    val otpBaseUrl: String get() = BuildConfig.GEO_OTP_URL.trim().trimEnd('/')
    val hasOtp: Boolean get() = otpBaseUrl.isNotBlank()

    val nominatimBaseUrl: String get() = BuildConfig.GEO_NOMINATIM_URL.trim().trimEnd('/').ifBlank { "https://nominatim.openstreetmap.org" }
    val osrmBaseUrl: String get() = BuildConfig.GEO_OSRM_URL.trim().trimEnd('/').ifBlank { "https://router.project-osrm.org" }
    val osrmFootBaseUrl: String get() = BuildConfig.GEO_OSRM_FOOT_URL.trim().trimEnd('/').ifBlank { "https://routing.openstreetmap.de/routed-foot" }
    val osrmBikeBaseUrl: String get() = BuildConfig.GEO_OSRM_BIKE_URL.trim().trimEnd('/').ifBlank { "https://routing.openstreetmap.de/routed-bike" }

    val gtfsFeedUrl: String get() = BuildConfig.GTFS_FEED_URL.trim()
    val hasGtfs: Boolean get() = gtfsFeedUrl.isNotBlank()

    val maptilerApiKey: String get() = BuildConfig.MAPTILER_API_KEY.trim()
    val hasMaptiler: Boolean get() = maptilerApiKey.isNotBlank()

    val styleUrlOverride: String get() = BuildConfig.GEO_STYLE_URL.trim()
    val osmTileUrl: String get() = BuildConfig.OSM_TILE_URL.trim().ifBlank { "https://tile.openstreetmap.org/{z}/{x}/{y}.png" }

    /** Explicit style URL or MapTiler style when the key is present; null means local OSM raster style. */
    fun effectiveStyleUrl(): String? = when {
        styleUrlOverride.isNotBlank() -> styleUrlOverride
        hasMaptiler -> "https://api.maptiler.com/maps/streets-v2/style.json?key=$maptilerApiKey"
        else -> null
    }

    /** Minimal MapLibre raster style backed by OpenStreetMap tiles (test/dev fallback, attribution included). */
    fun osmRasterStyleJson(night: Boolean = false, tileUrl: String = osmTileUrl): String {
        val background = if (night) "#101820" else "#E8ECE9"
        return JSONObject()
            .put("version", 8)
            .put("name", "mapsd3 OSM raster")
            .put("center", org.json.JSONArray().put(DEFAULT_MAP_CENTER_LON).put(DEFAULT_MAP_CENTER_LAT))
            .put("zoom", DEFAULT_MAP_ZOOM)
            .put(
                "sources",
                JSONObject().put(
                    "osm",
                    JSONObject()
                        .put("type", "raster")
                        .put("tiles", org.json.JSONArray().put(tileUrl))
                        .put("tileSize", 256)
                        .put("minzoom", 0)
                        .put("maxzoom", 19)
                        .put("attribution", OSM_ATTRIBUTION),
                ),
            )
            .put(
                "layers",
                org.json.JSONArray()
                    .put(JSONObject().put("id", "background").put("type", "background").put("paint", JSONObject().put("background-color", background)))
                    .put(JSONObject().put("id", "osm").put("type", "raster").put("source", "osm")),
            )
            .toString()
    }

    fun osrmBaseFor(mode: GeoMode): String = when (mode) {
        GeoMode.FOOT -> osrmFootBaseUrl
        GeoMode.BIKE -> osrmBikeBaseUrl
        else -> osrmBaseUrl
    }
}
