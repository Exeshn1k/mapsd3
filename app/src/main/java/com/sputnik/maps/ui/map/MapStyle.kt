package com.sputnik.maps.ui.map

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

enum class MapStyleMode(val label: String, val description: String) {
    AUTO("Авто", "Подстраивается под тему"),
    CITY("Город", "Максимум деталей и парков"),
    NIGHT("Ночь", "Тёмная карта для вечера"),
    SCHEMA("Схема", "Контрастные линии без кварталов"),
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
    val night = mode == MapStyleMode.NIGHT || (mode != MapStyleMode.CITY && mode != MapStyleMode.SCHEMA && darkTheme)
    val schema = mode == MapStyleMode.SCHEMA
    val base = buildMapStyle(scheme, night, schema)
    if (mode == MapStyleMode.CITY && darkTheme) {
        // "Город" stays bright and warm even when the app chrome is dark.
        buildMapStyle(scheme, night = false, schema = false)
    } else {
        base
    }
}

private fun buildMapStyle(scheme: ColorScheme, night: Boolean, schema: Boolean): MapRenderStyle {
    return if (!night) {
        val land = lerp(scheme.surfaceContainerLow, scheme.surfaceContainer, 0.35f)
        val park = lerp(scheme.surface, scheme.secondaryContainer, 0.72f)
        val water = lerp(scheme.surface, scheme.primaryContainer, 0.86f)
        MapRenderStyle(
            dark = false,
            schematic = schema,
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
    } else {
        val land = lerp(Color(0xFF121A1D), scheme.surfaceContainerLow, 0.25f)
        val park = lerp(land, Color(0xFF1D4739), 0.9f)
        val water = lerp(land, Color(0xFF153F5A), 0.95f)
        MapRenderStyle(
            dark = true,
            schematic = schema,
            land = land,
            landAlt = lerp(land, Color(0xFF1B262B), 0.6f),
            blockResidential = Color(0xFF253136),
            blockCommercial = lerp(Color(0xFF3B3038), scheme.tertiaryContainer, 0.16f),
            blockIndustrial = Color(0xFF2D3238),
            blockCultural = lerp(Color(0xFF24323C), scheme.primaryContainer, 0.12f),
            blockStroke = Color(0xFF3A474D).copy(alpha = 0.6f),
            park = park,
            parkStroke = Color(0xFF3A7A60),
            water = water,
            waterHighlight = Color(0xFF28688F),
            waterStroke = Color(0xFF3C87B5),
            roadCasing = Color(0xFF0A1012),
            roadHighway = Color(0xFFE7B65E),
            roadArterial = Color(0xFFB7C5CA),
            roadStreet = Color(0xFF66767D),
            roadEmbankment = Color(0xFF8CA3AC),
            roadLabel = Color(0xFFC5D2D6),
            parkLabel = Color(0xFFA9DCC1),
            waterLabel = Color(0xFFA8D5F0),
            districtLabel = Color(0xFFB8C8CD).copy(alpha = 0.5f),
            routeMain = scheme.primary,
            routeAlt = Color(0xFFB8C7CD),
            routeTransit = scheme.tertiary,
            routeCasing = Color(0xFF0A1012),
            trafficFree = Color(0xFF4FC58A),
            trafficMedium = Color(0xFFFFC15C),
            trafficHeavy = Color(0xFFFF6B65),
        )
    }
}
