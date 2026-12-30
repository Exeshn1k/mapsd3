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

    /** Keyless vector dark style (verified: HTTP 200 application/json). Falls back to OSM raster on failure. */
    const val OPENFREEMAP_DARK_STYLE_URL = "https://tiles.openfreemap.org/styles/dark"
    const val DEFAULT_MAP_CENTER_LAT = 55.7539
    const val DEFAULT_MAP_CENTER_LON = 37.6208
    const val DEFAULT_MAP_ZOOM = 12.0f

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

    /** Raster theme definition: background + optional MapLibre raster paint filters. */
    private data class RasterTheme(
        val id: String,
        val background: String,
        val saturation: Double? = null,
        val contrast: Double? = null,
        val hueRotate: Double? = null,
        val brightnessMin: Double = 0.0,
        val brightnessMax: Double = 1.0,
    )

    private val RASTER_THEMES = listOf(
        RasterTheme("city", "#E8ECE9"),
        RasterTheme(
            id = "night",
            background = "#0B1220",
            saturation = -0.55,
            contrast = 0.15,
            hueRotate = 0.0,
            brightnessMin = 0.0,
            brightnessMax = 0.62,
        ),
        RasterTheme(
            id = "retro",
            background = "#0F2A1A",
            saturation = -0.75,
            contrast = 0.18,
            hueRotate = 75.0,
            brightnessMin = 0.0,
            brightnessMax = 0.85,
        ),
        RasterTheme(
            id = "neon",
            background = "#090716",
            saturation = 0.9,
            contrast = 0.35,
            hueRotate = 205.0,
            brightnessMin = 0.0,
            brightnessMax = 0.62,
        ),
        RasterTheme(
            id = "paper",
            background = "#F2E8D5",
            saturation = -0.65,
            contrast = 0.05,
            hueRotate = 15.0,
            brightnessMin = 0.0,
            brightnessMax = 0.98,
        ),
        RasterTheme(
            id = "schema",
            background = "#F7F7F2",
            saturation = -0.85,
            contrast = -0.08,
            hueRotate = 0.0,
            brightnessMin = 0.0,
            brightnessMax = 0.96,
        ),
    )

    /** Supported map theme ids; unknown ids normalize to "city". */
    val themeIds: List<String> get() = RASTER_THEMES.map { it.id }

    private fun normalizeThemeId(themeId: String): String {
        val key = themeId.trim().lowercase()
        return if (RASTER_THEMES.any { it.id == key }) key else "city"
    }

    /**
     * Style URL for a theme:
     * - explicit [styleUrlOverride] wins;
     * - "night" → keyless OpenFreeMap dark vector style;
     * - "city" → MapTiler streets style when key is present, otherwise null (raster fallback);
     * - "retro"/"neon"/"paper"/"schema" → null (filtered OSM raster tiles from [osmRasterStyleJsonFor]).
     */
    fun styleUrlFor(themeId: String): String? {
        if (styleUrlOverride.isNotBlank()) return styleUrlOverride
        return when (normalizeThemeId(themeId)) {
            "night" -> OPENFREEMAP_DARK_STYLE_URL
            "city" -> if (hasMaptiler) "https://api.maptiler.com/maps/streets-v2/style.json?key=$maptilerApiKey" else null
            else -> null
        }
    }

    /** Required map attribution for a theme (adds OpenFreeMap credit when the night vector style is used). */
    fun attributionFor(themeId: String): String {
        val id = normalizeThemeId(themeId)
        return if (id == "night" && styleUrlOverride.isBlank()) {
            "$OSM_ATTRIBUTION · OpenFreeMap"
        } else {
            OSM_ATTRIBUTION
        }
    }

    /** Minimal MapLibre raster style backed by OpenStreetMap tiles (test/dev fallback, attribution included). */
    fun osmRasterStyleJson(night: Boolean = false, tileUrl: String = osmTileUrl): String =
        buildRasterStyle(
            background = if (night) "#101820" else "#E8ECE9",
            tileUrl = tileUrl,
            osmPaint = null,
        )

    /**
     * Themed OSM raster style for "city", "night", "retro", "neon", "paper", "schema"
     * (unknown ids → "city"). Non-city themes add raster paint filters on the "osm" layer.
     */
    fun osmRasterStyleJsonFor(themeId: String, tileUrl: String = osmTileUrl): String {
        val theme = RASTER_THEMES.first { it.id == normalizeThemeId(themeId) }
        val paint = theme.saturation?.let { saturation ->
            JSONObject()
                .put("raster-saturation", saturation)
                .put("raster-contrast", theme.contrast ?: 0.0)
                .put("raster-hue-rotate", theme.hueRotate ?: 0.0)
                .put("raster-brightness-min", theme.brightnessMin)
                .put("raster-brightness-max", theme.brightnessMax)
        }
        return buildRasterStyle(theme.background, tileUrl, paint)
    }

    private fun buildRasterStyle(background: String, tileUrl: String, osmPaint: JSONObject?): String {
        val osmLayer = JSONObject()
            .put("id", "osm")
            .put("type", "raster")
            .put("source", "osm")
        if (osmPaint != null) osmLayer.put("paint", osmPaint)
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
                    .put(osmLayer),
            )
            .toString()
    }

    fun osrmBaseFor(mode: GeoMode): String = when (mode) {
        GeoMode.FOOT -> osrmFootBaseUrl
        GeoMode.BIKE -> osrmBikeBaseUrl
        else -> osrmBaseUrl
    }
}
