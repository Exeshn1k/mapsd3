package com.mapsd3.ui.screens

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mapsd3.AppViewModel
import com.mapsd3.ui.components.BrandMark
import com.mapsd3.ui.components.InfoPill
import com.mapsd3.ui.map.MapStyleMode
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
            SectionLabel("Цветовая тема", trailing = if (vm.dynamicColor) "Сейчас: цвета обоев" else "6 тем")
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                themePresets.chunked(2).forEach { rowPresets ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rowPresets.forEach { theme ->
                            ThemePresetCard(
                                preset = theme,
                                selected = !vm.dynamicColor && vm.themeId == theme.id,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    vm.updateDynamicColor(false)
                                    vm.updateTheme(theme.id)
                                },
                            )
                        }
                        if (rowPresets.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }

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
                    "Контраст применяется к темам «mapsd3». Для цветов обоев действуют системные настройки Android."
                } else {
                    "${vm.contrast.hint}. Контраст пересчитывает все цветовые роли темы."
                },
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(14.dp))
            SettingsSwitchRow(
                icon = Icons.Rounded.Palette,
                title = "Цвета обоев",
                subtitle = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    "Material You: палитра из ваших обоев (Android 12+)"
                } else {
                    "Доступно на Android 12 и новее"
                },
                checked = vm.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                onCheckedChange = { vm.updateDynamicColor(it) },
            )

            Spacer(Modifier.height(24.dp))
            SectionLabel("Онлайн-карты", trailing = if (YandexConfig.hasApiKey) "Yandex MapKit" else "ключ не задан")
            Spacer(Modifier.height(8.dp))
            SettingsSwitchRow(
                icon = Icons.Rounded.Public,
                title = "Яндекс Карты (онлайн)",
                subtitle = if (YandexConfig.hasApiKey) {
                    "Карта России, поиск мест и маршруты через Yandex MapKit. Выключите, чтобы вернуться к офлайн-демо."
                } else {
                    "Добавьте MAPKIT_API_KEY в local.properties и пересоберите приложение — сейчас работает офлайн-карта."
                },
                checked = YandexConfig.hasApiKey && vm.onlineMapsEnabled,
                enabled = YandexConfig.hasApiKey,
                onCheckedChange = { vm.updateOnlineMaps(it) },
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (YandexConfig.hasApiKey) {
                    "Онлайн-режим: карта, поиск и маршруты загружаются с серверов Яндекса. Офлайн-схема, метро и демо-табло остаются доступны при выключенном переключателе."
                } else {
                    "Онлайн-карты Яндекса выключены: ключ MapKit не найден. Офлайн-карта, метро и расписания работают без интернета."
                },
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            Spacer(Modifier.height(24.dp))
            SectionLabel("Карта")
            Spacer(Modifier.height(8.dp))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val styles = MapStyleMode.entries
                styles.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = vm.mapStyle == mode,
                        onClick = { vm.updateMapStyle(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = styles.size),
                        label = { Text(mode.label, maxLines = 1, style = MaterialTheme.typography.labelMedium) },
                    )
                }
            }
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
                    subtitle = "Цветные полосы на магистралях",
                    checked = vm.trafficOnMap,
                    onCheckedChange = { vm.updateTraffic(it) },
                )
                SettingsSwitchRow(
                    icon = Icons.Rounded.DirectionsBus,
                    title = "Транспорт на карте",
                    subtitle = "Живые автобусы, трамваи и электробусы",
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
                            Text("mapsd3 · 1.0.0", style = MaterialTheme.typography.titleMediumEmphasized)
                            Text(
                                "Офлайн-карта, навигатор, расписания и метро",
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
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(32.dp))
            .background(brush)
            .padding(18.dp),
    ) {
        Column {
            Text(
                text = if (dynamicColor) "Цвета обоев" else "Тема «${preset.name}»",
                style = MaterialTheme.typography.headlineSmallEmphasized,
                color = scheme.onPrimaryContainer,
            )
            Text(
                text = if (dynamicColor) "Палитра Material You из ваших обоев" else preset.tagline,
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
                    preset.preview.forEachIndexed { index, color ->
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
private fun ThemePresetCard(
    preset: ThemePreset,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        selected = selected,
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = if (selected) scheme.surfaceContainerHighest else scheme.surfaceContainerLowest,
        contentColor = scheme.onSurface,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) scheme.primary else scheme.outlineVariant,
        ),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.weight(1f)) {
                    preset.preview.forEachIndexed { index, color ->
                        Box(
                            modifier = Modifier
                                .padding(start = (index * 15).dp)
                                .size(if (index == 0) 28.dp else 22.dp)
                                .clip(CircleShape)
                                .background(color),
                        )
                    }
                }
                if (selected) {
                    Surface(
                        modifier = Modifier.size(24.dp),
                        shape = CircleShape,
                        color = scheme.primary,
                        contentColor = scheme.onPrimary,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Check, contentDescription = "Выбрано", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = preset.name,
                style = MaterialTheme.typography.titleMediumEmphasized,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = preset.tagline,
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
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
