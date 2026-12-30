package com.mapsd3.ui.screens

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mapsd3.AppViewModel
import com.mapsd3.BuildConfig
import com.mapsd3.geo.GeoConfig
import com.mapsd3.ui.components.BrandMark
import com.mapsd3.ui.components.InfoPill
import com.mapsd3.ui.map.MapStyleMode
import com.mapsd3.ui.map.MapThemes
import com.mapsd3.ui.theme.ContrastLevel
import com.mapsd3.ui.theme.ThemeMode
import com.mapsd3.ui.theme.ThemePreset
import com.mapsd3.ui.theme.themePresetById
import com.mapsd3.ui.theme.themePresets
import com.mapsd3.ui.yandex.YandexConfig

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    vm: AppViewModel,
    darkTheme: Boolean,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val preset = themePresetById(vm.themeId)
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    var showAllThemes by remember { mutableStateOf(false) }
    val systemPreview = remember(context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                val s = dynamicLightColorScheme(context)
                listOf(s.primary, s.tertiary, s.primaryContainer)
            }.getOrElse { listOf(Color(0xFF006B5E), Color(0xFF446179), Color(0xFF9FF2E2)) }
        } else {
            listOf(Color(0xFF006B5E), Color(0xFF446179), Color(0xFF9FF2E2))
        }
    }
    val featuredIds = listOf("emerald", "lavender", "sunset")
    val visiblePresets = if (!vm.dynamicColor && vm.themeId !in featuredIds) {
        featuredIds.dropLast(1).mapNotNull { id -> themePresets.firstOrNull { it.id == id } } + preset
    } else {
        featuredIds.mapNotNull { id -> themePresets.firstOrNull { it.id == id } }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = scheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.94f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Оформление", style = MaterialTheme.typography.headlineMediumEmphasized, color = scheme.onSurface)
                    Text(
                        "Material 3 Expressive · темы, контраст и карта",
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Закрыть")
                }
            }
            Spacer(Modifier.height(14.dp))

            ThemeHero(preset = preset, darkTheme = darkTheme, dynamicColor = vm.dynamicColor, contrast = vm.contrast)

            Spacer(Modifier.height(22.dp))
            SectionLabel("Цветовая тема", trailing = if (vm.dynamicColor) "Системная" else "6 тем + система")
            Spacer(Modifier.height(10.dp))
            // M3 Expressive palette picker: large three-tone circular swatches in a soft container,
            // with a double focus ring on the selected theme and a "more" circle for the full list.
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(36.dp),
                color = scheme.surfaceContainerHigh,
                contentColor = scheme.onSurface,
                tonalElevation = 1.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    visiblePresets.forEach { theme ->
                        ThemeSwatch(
                            preview = listOf(theme.preview[0], theme.preview[2], theme.preview[3]),
                            selected = !vm.dynamicColor && vm.themeId == theme.id,
                            description = theme.name,
                            onClick = {
                                vm.updateDynamicColor(false)
                                vm.updateTheme(theme.id)
                            },
                        )
                    }
                    ThemeSwatch(
                        preview = systemPreview,
                        selected = vm.dynamicColor,
                        description = "Системная тема",
                        onClick = { vm.selectSystemTheme() },
                    )
                    MoreThemesSwatch(onClick = { showAllThemes = true })
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (vm.dynamicColor) {
                    "Системная тема: акцентный цвет и палитра из Android (Material You)" +
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) " · нужен Android 12+" else ""
                } else {
                    "Выбрана тема «${preset.name}» · ${preset.tagline}. Нажмите •••, чтобы открыть все темы."
                },
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            Spacer(Modifier.height(22.dp))
            SectionLabel("Режим")
            Spacer(Modifier.height(8.dp))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val modes = listOf(ThemeMode.LIGHT to "Светлая", ThemeMode.DARK to "Тёмная", ThemeMode.SYSTEM to "Авто")
                modes.forEachIndexed { index, (mode, label) ->
                    SegmentedButton(
                        selected = vm.themeMode == mode,
                        onClick = { vm.updateThemeMode(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                        label = { Text(label, maxLines = 1, style = MaterialTheme.typography.labelLarge) },
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            SectionLabel("Контраст", trailing = vm.contrast.label)
            Spacer(Modifier.height(8.dp))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val levels = ContrastLevel.entries
                levels.forEachIndexed { index, level ->
                    SegmentedButton(
                        selected = vm.contrast == level,
                        onClick = { vm.updateContrast(level) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = levels.size),
                        label = { Text(level.label, maxLines = 1, style = MaterialTheme.typography.labelLarge) },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (vm.dynamicColor) {
                    "Контраст применяется к темам «mapsd3». Для системной темы действуют настройки Android."
                } else {
                    "${vm.contrast.hint}. Контраст пересчитывает все цветовые роли темы."
                },
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(14.dp))
            SettingsSwitchRow(
                icon = Icons.Rounded.Palette,
                title = "Системная тема",
                subtitle = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    "Material You: акцентный цвет и палитра из Android (12+)"
                } else {
                    "Доступно на Android 12 и новее"
                },
                checked = vm.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                onCheckedChange = { vm.updateDynamicColor(it) },
            )

            Spacer(Modifier.height(24.dp))
            SectionLabel(
                "Онлайн-карты",
                trailing = if (GeoConfig.useOss) "OSS · MapLibre" else if (YandexConfig.hasApiKey) "Yandex MapKit" else "ключ не задан",
            )
            Spacer(Modifier.height(8.dp))
            SettingsSwitchRow(
                icon = Icons.Rounded.Public,
                title = if (GeoConfig.useOss) "Онлайн-карты (OpenStreetMap)" else "Яндекс Карты (онлайн)",
                subtitle = when {
                    GeoConfig.useOss && GeoConfig.hasBff ->
                        "MapLibre + OSM через ваш BFF (${GeoConfig.bffBaseUrl}). Выключите, чтобы вернуться к офлайн-карте."
                    GeoConfig.useOss ->
                        "MapLibre + OpenStreetMap: Photon/Nominatim, Valhalla/OSRM. Ключ не нужен; выключите для офлайн-карты."
                    YandexConfig.hasApiKey ->
                        "Карта России, поиск мест и маршруты через Yandex MapKit. Выключите, чтобы вернуться к офлайн-демо."
                    else ->
                        "Добавьте MAPKIT_API_KEY в local.properties и пересоберите приложение — сейчас работает офлайн-карта."
                },
                checked = if (GeoConfig.useOss) vm.onlineMapsEnabled else YandexConfig.hasApiKey && vm.onlineMapsEnabled,
                enabled = if (GeoConfig.useOss) true else YandexConfig.hasApiKey,
                onCheckedChange = { vm.updateOnlineMaps(it) },
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = when {
                    GeoConfig.useOss && GeoConfig.hasBff ->
                        "OSS-режим: карта MapLibre, поиск Photon/Nominatim и маршруты Valhalla/OSRM идут через собственный BFF. Слой пробок в OSS-режиме отключён."
                    GeoConfig.useOss ->
                        "OSS-режим: MapLibre + OpenStreetMap, Photon/Nominatim и Valhalla/OSRM (публичные demo-серверы с fallback). Для продакшена укажите GEO_BFF_URL или MAPTILER_API_KEY. Слой пробок в OSS-режиме отключён."
                    YandexConfig.hasApiKey ->
                        "Онлайн-режим: карта, поиск и маршруты загружаются с серверов Яндекса. Офлайн-схема, метро и демо-табло остаются доступны при выключенном переключателе."
                    else ->
                        "Онлайн-карты выключены: выберите GEO_PROVIDER=oss или добавьте MAPKIT_API_KEY. Офлайн-карта, метро и транспортные API работают без ключа."
                },
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            Spacer(Modifier.height(24.dp))
            SectionLabel("Карта", trailing = vm.mapStyle.label)
            Spacer(Modifier.height(8.dp))
            MapThemePicker(
                selected = vm.mapStyle,
                darkTheme = darkTheme,
                onSelect = { vm.updateMapStyle(it) },
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = vm.mapStyle.description,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingsSwitchRow(
                    icon = Icons.Rounded.Layers,
                    title = "Пробки на карте",
                    subtitle = if (GeoConfig.useOss) "В OSS-режиме отключены: нет открытого потока пробок" else "Цветные полосы на магистралях",
                    checked = !GeoConfig.useOss && vm.trafficOnMap,
                    enabled = !GeoConfig.useOss,
                    onCheckedChange = { vm.updateTraffic(it) },
                )
                SettingsSwitchRow(
                    icon = Icons.Rounded.DirectionsBus,
                    title = "Транспорт на карте",
                    subtitle = "Остановки, маршруты и метро на карте: нажмите на остановку или станцию, чтобы увидеть маршруты и ветку",
                    checked = vm.stopsOnMap,
                    onCheckedChange = { vm.updateStops(it) },
                )
            }

            Spacer(Modifier.height(24.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = scheme.surfaceContainerLowest,
                contentColor = scheme.onSurface,
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BrandMark(size = 46.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("mapsd3 · ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMediumEmphasized)
                            Text(
                                "Карты России, маршруты, метро и транспорт онлайн",
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        InfoPill(icon = Icons.Rounded.AutoAwesome, text = "M3 Expressive")
                        InfoPill(icon = Icons.Rounded.Layers, text = "Offline-first")
                    }
                    Spacer(Modifier.height(6.dp))
                    TextButton(onClick = { vm.resetAppearance() }) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Сбросить оформление", style = MaterialTheme.typography.labelLargeEmphasized)
                    }
                    if (YandexConfig.hasApiKey) {
                        TextButton(
                            onClick = { uriHandler.openUri("https://yandex.ru/legal/maps_termsofuse") },
                        ) {
                            Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Условия использования сервиса Яндекс.Карты",
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.primary,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(28.dp))
            Spacer(Modifier.navigationBarsPadding())
        }
    }

    if (showAllThemes) {
        AllThemesSheet(
            vm = vm,
            systemPreview = systemPreview,
            onDismiss = { showAllThemes = false },
        )
    }
}

@Composable
private fun SectionLabel(text: String, trailing: String? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMediumEmphasized,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ThemeHero(
    preset: ThemePreset,
    darkTheme: Boolean,
    dynamicColor: Boolean,
    contrast: ContrastLevel,
) {
    val scheme = MaterialTheme.colorScheme
    val brush = Brush.linearGradient(
        listOf(scheme.primaryContainer, scheme.secondaryContainer, scheme.tertiaryContainer),
    )
    val previewColors = if (dynamicColor) {
        listOf(scheme.primary, scheme.secondary, scheme.tertiary, scheme.primaryContainer)
    } else {
        preset.preview
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(32.dp))
            .background(brush)
            .padding(18.dp),
    ) {
        Column {
            Text(
                text = if (dynamicColor) "Системная тема" else "Тема «${preset.name}»",
                style = MaterialTheme.typography.headlineSmallEmphasized,
                color = scheme.onPrimaryContainer,
            )
            Text(
                text = if (dynamicColor) "Акцентный цвет и палитра из Android (Material You)" else preset.tagline,
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onPrimaryContainer.copy(alpha = 0.8f),
            )
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .width(108.dp)
                        .height(42.dp),
                ) {
                    previewColors.forEachIndexed { index, color ->
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .padding(start = (index * 19).dp)
                                .size(if (index == 0) 42.dp else 32.dp)
                                .clip(CircleShape)
                                .background(color),
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = scheme.surfaceContainerLowest.copy(alpha = 0.9f),
                    contentColor = scheme.onSurface,
                ) {
                    Text(
                        text = "${if (darkTheme) "Тёмная" else "Светлая"} · ${contrast.label.lowercase()}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PaletteCircle(preview: List<Color>, modifier: Modifier = Modifier) {
    val bottomLeft = preview.getOrElse(0) { Color(0xFF006B5E) }
    val bottomRight = preview.getOrElse(1) { Color(0xFF446179) }
    val top = preview.getOrElse(2) { Color(0xFF9FF2E2) }
    Canvas(modifier = modifier) {
        drawArc(color = bottomLeft, startAngle = 90f, sweepAngle = 90f, useCenter = true)
        drawArc(color = bottomRight, startAngle = 0f, sweepAngle = 90f, useCenter = true)
        drawArc(color = top, startAngle = 180f, sweepAngle = 180f, useCenter = true)
    }
}

/**
 * Circular M3 Expressive palette swatch: a three-tone circle split into a light top half and
 * two darker quarters. The selected swatch gets a separated outer focus ring.
 */
@Composable
private fun ThemeSwatch(
    preview: List<Color>,
    selected: Boolean,
    description: String,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(62.dp)
            .clip(CircleShape)
            .clickable(onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Box(
                modifier = Modifier
                    .size(62.dp)
                    .border(2.5.dp, scheme.onSurface, CircleShape),
            )
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape),
            ) {
                PaletteCircle(preview, Modifier.fillMaxSize())
            }
        } else {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape),
            ) {
                PaletteCircle(preview, Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
private fun MoreThemesSwatch(onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(62.dp)
            .clip(CircleShape)
            .clickable(onClickLabel = "Все темы", onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .border(2.5.dp, scheme.outline, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreHoriz,
                contentDescription = "Все темы",
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AllThemesSheet(
    vm: AppViewModel,
    systemPreview: List<Color>,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = scheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Все темы", style = MaterialTheme.typography.headlineSmallEmphasized)
                    Text(
                        "6 фирменных тем и системная палитра Android",
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Закрыть")
                }
            }
            Spacer(Modifier.height(10.dp))
            themePresets.forEach { theme ->
                ThemeOptionRow(
                    name = theme.name,
                    tagline = theme.tagline,
                    preview = listOf(theme.preview[0], theme.preview[2], theme.preview[3]),
                    selected = !vm.dynamicColor && vm.themeId == theme.id,
                    onClick = {
                        vm.updateDynamicColor(false)
                        vm.updateTheme(theme.id)
                        onDismiss()
                    },
                )
                Spacer(Modifier.height(8.dp))
            }
            ThemeOptionRow(
                name = "Системная тема",
                tagline = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    "Акцентный цвет и палитра из Android (Material You)"
                } else {
                    "Нужен Android 12+ · пока используется Изумруд"
                },
                preview = systemPreview,
                selected = vm.dynamicColor,
                onClick = {
                    vm.selectSystemTheme()
                    onDismiss()
                },
            )
        }
    }
}

@Composable
private fun ThemeOptionRow(
    name: String,
    tagline: String,
    preview: List<Color>,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = if (selected) scheme.surfaceContainerHighest else scheme.surfaceContainerLowest,
        contentColor = scheme.onSurface,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) scheme.primary else scheme.outlineVariant,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape),
            ) {
                PaletteCircle(preview, Modifier.fillMaxSize())
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    tagline,
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (selected) {
                Spacer(Modifier.width(8.dp))
                Surface(
                    modifier = Modifier.size(26.dp),
                    shape = CircleShape,
                    color = scheme.primary,
                    contentColor = scheme.onPrimary,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Check, contentDescription = "Выбрано", modifier = Modifier.size(17.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = scheme.surfaceContainerLowest,
        contentColor = scheme.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier.size(42.dp),
                shape = RoundedCornerShape(15.dp),
                color = scheme.secondaryContainer,
                contentColor = scheme.onSecondaryContainer,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(21.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmallEmphasized)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
            )
        }
    }
}

@Composable
fun MapThemePicker(
    selected: MapStyleMode,
    darkTheme: Boolean,
    onSelect: (MapStyleMode) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(end = 4.dp),
    ) {
        items(MapStyleMode.pickerOrder, key = { it.name }) { mode ->
            val isSelected = selected == mode
            val swatch = MapThemes.swatch(mode, darkTheme)
            Surface(
                onClick = { onSelect(mode) },
                selected = isSelected,
                modifier = Modifier.width(118.dp),
                shape = RoundedCornerShape(20.dp),
                color = scheme.surfaceContainerLowest,
                contentColor = scheme.onSurface,
                border = BorderStroke(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = if (isSelected) scheme.primary else scheme.outlineVariant,
                ),
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(swatch.background),
                    ) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            // Stylised mini-map thumbnail: land block, park, river, two roads and a pin.
                            drawRect(
                                color = swatch.land,
                                topLeft = Offset(size.width * 0.10f, size.height * 0.10f),
                                size = Size(size.width * 0.52f, size.height * 0.46f),
                            )
                            drawCircle(
                                color = swatch.accent.copy(alpha = 0.32f),
                                radius = size.minDimension * 0.22f,
                                center = Offset(size.width * 0.74f, size.height * 0.30f),
                            )
                            drawLine(
                                color = swatch.water,
                                start = Offset(-size.width * 0.08f, size.height * 0.78f),
                                end = Offset(size.width * 1.08f, size.height * 0.64f),
                                strokeWidth = size.height * 0.20f,
                                cap = StrokeCap.Round,
                            )
                            drawLine(
                                color = swatch.road,
                                start = Offset(size.width * 0.08f, size.height * 0.68f),
                                end = Offset(size.width * 0.92f, size.height * 0.33f),
                                strokeWidth = size.height * 0.075f,
                                cap = StrokeCap.Round,
                            )
                            drawLine(
                                color = swatch.road.copy(alpha = 0.72f),
                                start = Offset(size.width * 0.28f, size.height * 0.98f),
                                end = Offset(size.width * 0.56f, -size.height * 0.02f),
                                strokeWidth = size.height * 0.045f,
                                cap = StrokeCap.Round,
                            )
                            drawCircle(
                                color = Color.White,
                                radius = size.minDimension * 0.11f,
                                center = Offset(size.width * 0.52f, size.height * 0.50f),
                            )
                            drawCircle(
                                color = swatch.accent,
                                radius = size.minDimension * 0.075f,
                                center = Offset(size.width * 0.52f, size.height * 0.50f),
                            )
                        }
                        if (isSelected) {
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(5.dp)
                                    .size(20.dp),
                                shape = CircleShape,
                                color = scheme.primary,
                                contentColor = scheme.onPrimary,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Выбрано",
                                        modifier = Modifier.size(13.dp),
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(7.dp))
                    Text(
                        text = mode.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = when {
                            mode == MapStyleMode.AUTO -> "за темой"
                            mode.isDark -> "тёмная"
                            else -> "светлая"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
