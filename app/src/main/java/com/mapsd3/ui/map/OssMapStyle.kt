package com.mapsd3.ui.map

import com.mapsd3.geo.GeoConfig

/** Everything MapLibre needs for the selected map skin, including its offline raster fallback. */
data class OssMapStyleSpec(
    val mode: MapStyleMode,
    val styleUrl: String?,
    val fallbackStyleJson: String,
    val night: Boolean,
    val attribution: String,
)

fun ossMapStyleSpec(mode: MapStyleMode, darkTheme: Boolean): OssMapStyleSpec {
    val resolved = resolveMapStyleMode(mode, darkTheme)
    val themeId = resolved.osmThemeId.ifBlank { "city" }
    return OssMapStyleSpec(
        mode = resolved,
        styleUrl = GeoConfig.styleUrlFor(themeId),
        fallbackStyleJson = GeoConfig.osmRasterStyleJsonFor(themeId),
        night = resolved.isDark,
        attribution = GeoConfig.attributionFor(themeId),
    )
}
