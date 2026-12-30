package com.mapsd3.ui.map

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * Map skins. The first four entries keep their historical ordinals (SharedPreferences stores the
 * ordinal of "map_style"), new game-like themes are appended. [osmThemeId] is understood by
 * [com.mapsd3.geo.GeoConfig.osmRasterStyleJsonFor].
 */
enum class MapStyleMode(
    val label: String,
    val description: String,
    val osmThemeId: String,
    val isDark: Boolean,
) {
    AUTO("Авто", "Следует светлой или тёмной теме приложения", "", false),
    CITY("Город", "Тёплая дневная карта с парками и водой", "city", false),
    NIGHT("Тёмная", "Тёмная карта для навигации ночью и в машине", "night", true),
    SCHEMA("Схема", "Минималистичная светлая схема без лишних деталей", "schema", false),
    RETRO("Ретро-игра", "Пиксельная палитра в духе 8-битных игр", "retro", true),
    NEON("Неон", "Киберпанк: тёмный фон и неоновые магистрали", "neon", true),
    PAPER("Пергамент", "Старинная карта-пергамент для атмосферы приключений", "paper", false);

    companion object {
        /** Order shown in the theme picker: light -> dark -> game-like -> minimal. */
        val pickerOrder: List<MapStyleMode> = listOf(AUTO, CITY, PAPER, NIGHT, RETRO, NEON, SCHEMA)
    }
}

/** Result of resolving AUTO against the current app light/dark mode. */
fun resolveMapStyleMode(mode: MapStyleMode, darkTheme: Boolean): MapStyleMode = when (mode) {
    MapStyleMode.AUTO -> if (darkTheme) MapStyleMode.NIGHT else MapStyleMode.CITY
    else -> mode
}

/** Color chips used by the game-like theme picker and previews. */
data class MapThemeSwatch(
    val background: Color,
    val land: Color,
    val road: Color,
    val water: Color,
    val accent: Color,
)

object MapThemes {
    fun swatch(mode: MapStyleMode, darkTheme: Boolean): MapThemeSwatch = when (resolveMapStyleMode(mode, darkTheme)) {
        MapStyleMode.CITY -> MapThemeSwatch(
            background = Color(0xFFE8ECE9), land = Color(0xFFF1F0E9), road = Color(0xFFFFFFFF),
            water = Color(0xFFB7D9E2), accent = Color(0xFF006B5E),
        )
        MapStyleMode.NIGHT -> MapThemeSwatch(
            background = Color(0xFF0B1220), land = Color(0xFF121C2A), road = Color(0xFF5D7085),
            water = Color(0xFF123A5A), accent = Color(0xFF7CC4FF),
        )
        MapStyleMode.RETRO -> MapThemeSwatch(
            background = Color(0xFF0F2417), land = Color(0xFF14301E), road = Color(0xFF9BBC0F),
            water = Color(0xFF0E3D35), accent = Color(0xFFFFD166),
        )
        MapStyleMode.NEON -> MapThemeSwatch(
            background = Color(0xFF090714), land = Color(0xFF100D22), road = Color(0xFFFF3EA5),
            water = Color(0xFF19E3FF), accent = Color(0xFFFFE66D),
        )
        MapStyleMode.PAPER -> MapThemeSwatch(
            background = Color(0xFFF2E8D5), land = Color(0xFFF3EAD8), road = Color(0xFFC9A867),
            water = Color(0xFFB8D4D2), accent = Color(0xFFB84A2A),
        )
        MapStyleMode.SCHEMA, MapStyleMode.AUTO -> MapThemeSwatch(
            background = Color(0xFFF7F7F2), land = Color(0xFFFAFAF6), road = Color(0xFFD8D8D0),
            water = Color(0xFFCFE3EA), accent = Color(0xFF2F5D62),
        )
    }
}

data class MapRenderStyle(
    val dark: Boolean,
    val schematic: Boolean,
    val land: Color,
    val landAlt: Color,
    val blockResidential: Color,
    val blockCommercial: Color,
    val blockIndustrial: Color,
    val blockCultural: Color,
    val blockStroke: Color,
    val park: Color,
    val parkStroke: Color,
    val water: Color,
    val waterHighlight: Color,
    val waterStroke: Color,
    val roadCasing: Color,
    val roadHighway: Color,
    val roadArterial: Color,
    val roadStreet: Color,
    val roadEmbankment: Color,
    val roadLabel: Color,
    val parkLabel: Color,
    val waterLabel: Color,
    val districtLabel: Color,
    val routeMain: Color,
    val routeAlt: Color,
    val routeTransit: Color,
    val routeCasing: Color,
    val trafficFree: Color,
    val trafficMedium: Color,
    val trafficHeavy: Color,
)

@Composable
fun rememberMapRenderStyle(
    scheme: ColorScheme,
    darkTheme: Boolean,
    mode: MapStyleMode,
): MapRenderStyle = remember(scheme, darkTheme, mode) {
    val resolved = resolveMapStyleMode(mode, darkTheme)
    when (resolved) {
        MapStyleMode.CITY, MapStyleMode.AUTO -> cityStyle(scheme)
        MapStyleMode.NIGHT -> nightStyle()
        MapStyleMode.SCHEMA -> schemaStyle(scheme)
        MapStyleMode.RETRO -> retroStyle()
        MapStyleMode.NEON -> neonStyle()
        MapStyleMode.PAPER -> paperStyle()
    }
}

private fun cityStyle(scheme: ColorScheme): MapRenderStyle {
    val land = lerp(scheme.surfaceContainerLow, scheme.surfaceContainer, 0.35f)
    val park = lerp(scheme.surface, scheme.secondaryContainer, 0.72f)
    val water = lerp(scheme.surface, scheme.primaryContainer, 0.86f)
    return MapRenderStyle(
        dark = false,
        schematic = false,
        land = land,
        landAlt = lerp(land, scheme.surfaceContainerHigh, 0.55f),
        blockResidential = lerp(scheme.surfaceContainerHighest, scheme.outlineVariant, 0.16f),
        blockCommercial = lerp(scheme.tertiaryContainer, scheme.surfaceContainerHighest, 0.38f),
        blockIndustrial = lerp(scheme.surfaceVariant, scheme.surfaceContainerHighest, 0.3f),
        blockCultural = lerp(scheme.primaryContainer, scheme.surfaceContainerHighest, 0.46f),
        blockStroke = scheme.outlineVariant.copy(alpha = 0.35f),
        park = park,
        parkStroke = lerp(park, scheme.secondary, 0.28f),
        water = water,
        waterHighlight = lerp(water, scheme.surface, 0.34f),
        waterStroke = lerp(water, scheme.primary, 0.3f),
        roadCasing = lerp(scheme.outlineVariant, scheme.outline, 0.35f),
        roadHighway = lerp(scheme.surfaceContainerLowest, scheme.tertiaryContainer, 0.2f),
        roadArterial = scheme.surfaceContainerLowest,
        roadStreet = lerp(scheme.surfaceContainerLowest, scheme.surfaceContainerLow, 0.45f),
        roadEmbankment = lerp(scheme.surfaceContainerLowest, scheme.primaryContainer, 0.18f),
        roadLabel = scheme.onSurfaceVariant,
        parkLabel = lerp(scheme.onSecondaryContainer, scheme.onSurfaceVariant, 0.35f),
        waterLabel = lerp(scheme.onPrimaryContainer, scheme.onSurfaceVariant, 0.2f),
        districtLabel = scheme.onSurfaceVariant.copy(alpha = 0.55f),
        routeMain = scheme.primary,
        routeAlt = scheme.outline,
        routeTransit = scheme.tertiary,
        routeCasing = scheme.surfaceContainerLowest,
        trafficFree = Color(0xFF2E9B62),
        trafficMedium = Color(0xFFF2A93B),
        trafficHeavy = Color(0xFFD9433F),
    )
}

private fun schemaStyle(scheme: ColorScheme): MapRenderStyle {
    val base = cityStyle(scheme)
    return base.copy(
        schematic = true,
        land = lerp(scheme.surfaceContainerLowest, Color.White, 0.35f),
        landAlt = scheme.surfaceContainerLow,
        blockResidential = scheme.surfaceContainerLow,
        blockCommercial = scheme.surfaceContainerLow,
        blockIndustrial = scheme.surfaceContainerLow,
        blockCultural = scheme.surfaceContainerLow,
        park = lerp(scheme.surfaceContainerLow, scheme.secondaryContainer, 0.35f),
        parkStroke = scheme.outlineVariant,
        water = lerp(scheme.surfaceContainerLow, scheme.primaryContainer, 0.45f),
        waterHighlight = scheme.primaryContainer.copy(alpha = 0.35f),
        waterStroke = scheme.primary.copy(alpha = 0.45f),
        roadCasing = scheme.outlineVariant,
        roadHighway = scheme.surfaceContainerLowest,
        roadArterial = scheme.surfaceContainerLowest,
        roadStreet = scheme.surfaceContainerLow,
        roadEmbankment = scheme.surfaceContainerLowest,
        roadLabel = scheme.onSurfaceVariant.copy(alpha = 0.75f),
        districtLabel = scheme.onSurfaceVariant.copy(alpha = 0.40f),
    )
}

private fun nightStyle(): MapRenderStyle = MapRenderStyle(
    dark = true,
    schematic = false,
    land = Color(0xFF0B1220),
    landAlt = Color(0xFF101A2B),
    blockResidential = Color(0xFF172338),
    blockCommercial = Color(0xFF20243D),
    blockIndustrial = Color(0xFF1B2638),
    blockCultural = Color(0xFF1A2E45),
    blockStroke = Color(0xFF27364E),
    park = Color(0xFF123326),
    parkStroke = Color(0xFF245A45),
    water = Color(0xFF0B2542),
    waterHighlight = Color(0xFF123A60),
    waterStroke = Color(0xFF2C6A9E),
    roadCasing = Color(0xFF060B12),
    roadHighway = Color(0xFF79C7FF),
    roadArterial = Color(0xFF4C7CA6),
    roadStreet = Color(0xFF263B55),
    roadEmbankment = Color(0xFF3F6E8E),
    roadLabel = Color(0xFFC7D6EA),
    parkLabel = Color(0xFF93D8B4),
    waterLabel = Color(0xFF9BCBEF),
    districtLabel = Color(0xFF9EB2CA).copy(alpha = 0.55f),
    routeMain = Color(0xFF7CC4FF),
    routeAlt = Color(0xFF8FA3BC),
    routeTransit = Color(0xFFFFC66B),
    routeCasing = Color(0xFF05090F),
    trafficFree = Color(0xFF4FC58A),
    trafficMedium = Color(0xFFFFC15C),
    trafficHeavy = Color(0xFFFF6B65),
)

private fun retroStyle(): MapRenderStyle = MapRenderStyle(
    dark = true,
    schematic = false,
    land = Color(0xFF0F2417),
    landAlt = Color(0xFF14301E),
    blockResidential = Color(0xFF1B3B25),
    blockCommercial = Color(0xFF234A2C),
    blockIndustrial = Color(0xFF1F3A28),
    blockCultural = Color(0xFF2B5633),
    blockStroke = Color(0xFF07140E),
    park = Color(0xFF123B22),
    parkStroke = Color(0xFF4E9A4B),
    water = Color(0xFF0E3A32),
    waterHighlight = Color(0xFF165247),
    waterStroke = Color(0xFF3BC9A0),
    roadCasing = Color(0xFF06120C),
    roadHighway = Color(0xFFC6E36D),
    roadArterial = Color(0xFF9BBC0F),
    roadStreet = Color(0xFF5E8C3A),
    roadEmbankment = Color(0xFF8FAF4A),
    roadLabel = Color(0xFFDFF7B0),
    parkLabel = Color(0xFF9FE08A),
    waterLabel = Color(0xFF6FE0C4),
    districtLabel = Color(0xFFB7D994).copy(alpha = 0.65f),
    routeMain = Color(0xFFFFD166),
    routeAlt = Color(0xFF9BBC0F),
    routeTransit = Color(0xFFFF9F1C),
    routeCasing = Color(0xFF07140E),
    trafficFree = Color(0xFF8BE06B),
    trafficMedium = Color(0xFFFFD166),
    trafficHeavy = Color(0xFFFF7043),
)

private fun neonStyle(): MapRenderStyle = MapRenderStyle(
    dark = true,
    schematic = false,
    land = Color(0xFF090714),
    landAlt = Color(0xFF100D22),
    blockResidential = Color(0xFF17122E),
    blockCommercial = Color(0xFF22153A),
    blockIndustrial = Color(0xFF14192A),
    blockCultural = Color(0xFF241A3D),
    blockStroke = Color(0xFF2E2552),
    park = Color(0xFF0D272B),
    parkStroke = Color(0xFF1DE9B6),
    water = Color(0xFF0A1D3A),
    waterHighlight = Color(0xFF123B6B),
    waterStroke = Color(0xFF19E3FF),
    roadCasing = Color(0xFF05040B),
    roadHighway = Color(0xFFFF3EA5),
    roadArterial = Color(0xFF19E3FF),
    roadStreet = Color(0xFF4A3A9A),
    roadEmbankment = Color(0xFF8B6BFF),
    roadLabel = Color(0xFFE8E6FF),
    parkLabel = Color(0xFF7CFFCB),
    waterLabel = Color(0xFF7BE7FF),
    districtLabel = Color(0xFFB9B3E8).copy(alpha = 0.58f),
    routeMain = Color(0xFFFF3EA5),
    routeAlt = Color(0xFF19E3FF),
    routeTransit = Color(0xFFFFE66D),
    routeCasing = Color(0xFF05040B),
    trafficFree = Color(0xFF39F5A2),
    trafficMedium = Color(0xFFFFE66D),
    trafficHeavy = Color(0xFFFF3EA5),
)

private fun paperStyle(): MapRenderStyle = MapRenderStyle(
    dark = false,
    schematic = false,
    land = Color(0xFFF3EAD8),
    landAlt = Color(0xFFEADFC8),
    blockResidential = Color(0xFFE4D5B8),
    blockCommercial = Color(0xFFDCC9A5),
    blockIndustrial = Color(0xFFD6C4AE),
    blockCultural = Color(0xFFD9C08E),
    blockStroke = Color(0xFFB59B72),
    park = Color(0xFFDDE2C1),
    parkStroke = Color(0xFFA4B37E),
    water = Color(0xFFB8D4D2),
    waterHighlight = Color(0xFFD3E8E5),
    waterStroke = Color(0xFF7FA9A6),
    roadCasing = Color(0xFFB7A587),
    roadHighway = Color(0xFFC9A867),
    roadArterial = Color(0xFFF7F0E2),
    roadStreet = Color(0xFFEADFC8),
    roadEmbankment = Color(0xFFE3D2B1),
    roadLabel = Color(0xFF5A4632),
    parkLabel = Color(0xFF5F7047),
    waterLabel = Color(0xFF3F6663),
    districtLabel = Color(0xFF8B775E).copy(alpha = 0.62f),
    routeMain = Color(0xFFB84A2A),
    routeAlt = Color(0xFF7A6A55),
    routeTransit = Color(0xFF2A7F86),
    routeCasing = Color(0xFFFBF6EC),
    trafficFree = Color(0xFF3E8E5E),
    trafficMedium = Color(0xFFD99A2B),
    trafficHeavy = Color(0xFFC4452E),
)
