package com.mapsd3.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mapsd3.geo.GeoPlace
import com.mapsd3.geo.GeoResult
import com.mapsd3.ui.components.pluralRu
import com.mapsd3.ui.yandex.RussiaCity
import com.mapsd3.ui.yandex.russiaCities
import kotlinx.coroutines.delay

/**
 * OSS place search sheet (Photon / Nominatim via [search]). It is UI-only and receives the
 * suspend search function from the caller, so it stays testable and previewable without network.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OssPlaceSearchSheet(
    title: String,
    subtitle: String,
    initialQuery: String = "",
    search: suspend (String) -> GeoResult<List<GeoPlace>>,
    onSelect: (GeoPlace) -> Unit,
    onDismiss: () -> Unit,
    previewPlaces: List<GeoPlace> = emptyList(),
    onSelectCity: ((RussiaCity) -> Unit)? = null,
    onUseMyLocation: (() -> Unit)? = null,
    myLocationAvailable: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val inspection = LocalInspectionMode.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusRequester = remember { FocusRequester() }
    var query by rememberSaveable { mutableStateOf(initialQuery) }
    var results by remember { mutableStateOf(if (inspection) previewPlaces else emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var degradation by remember { mutableStateOf<String?>(null) }
    var searchNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(query, searchNonce, inspection) {
        if (inspection) return@LaunchedEffect
        val text = query.trim()
        if (text.length < 2) {
            results = emptyList()
            loading = false
            error = null
            degradation = null
            return@LaunchedEffect
        }
        delay(900) // Nominatim policy allows at most 1 request/second when Photon is unavailable
        loading = true
        error = null
        when (val outcome = search(text)) {
            is GeoResult.Success -> {
                results = outcome.value
                degradation = if (outcome.degraded) outcome.reason ?: "кэш" else null
            }
            is GeoResult.Failure -> {
                results = emptyList()
                degradation = null
                error = outcome.message
            }
        }
        loading = false
    }

    LaunchedEffect(Unit) {
        delay(300)
        runCatching { focusRequester.requestFocus() }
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
                .fillMaxHeight(0.92f)
                .imePadding()
                .padding(horizontal = 20.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.headlineSmallEmphasized)
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                }
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "Закрыть") }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
                placeholder = { Text("Город, адрес или место") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Очистить")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = scheme.primary,
                    unfocusedBorderColor = scheme.outlineVariant,
                    focusedContainerColor = scheme.surfaceContainerLowest,
                    unfocusedContainerColor = scheme.surfaceContainerLowest,
                ),
            )

            if (onUseMyLocation != null) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    onClick = onUseMyLocation,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = scheme.primaryContainer,
                    contentColor = scheme.onPrimaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Моё местоположение", style = MaterialTheme.typography.titleSmallEmphasized)
                            Text(
                                if (myLocationAvailable) "Определить координаты по устройству" else "Разрешите геолокацию — координаты определятся автоматически",
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.onPrimaryContainer.copy(alpha = 0.8f),
                            )
                        }
                    }
                }
            }

            if (onSelectCity != null) {
                Spacer(Modifier.height(12.dp))
                Text("Быстрый переход по городам", style = MaterialTheme.typography.titleSmallEmphasized, color = scheme.primary)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    russiaCities.take(8).forEach { city ->
                        Surface(
                            onClick = { onSelectCity(city) },
                            shape = RoundedCornerShape(50),
                            color = scheme.surfaceContainerLowest,
                            contentColor = scheme.onSurface,
                        ) {
                            Text(
                                city.name,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            when {
                query.trim().length < 2 && inspection -> {
                    Text(
                        "Введите минимум 2 символа: поиск идёт через OpenStreetMap (Photon / Nominatim).",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                query.trim().length < 2 -> {
                    Text(
                        "Введите минимум 2 символа: поиск идёт через OpenStreetMap (Photon / Nominatim).",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                loading -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(32.dp), strokeWidth = 3.dp)
                    Spacer(Modifier.height(10.dp))
                    Text("Ищем в OpenStreetMap…", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                }
                error != null -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Surface(modifier = Modifier.size(72.dp), shape = CircleShape, color = scheme.surfaceContainerHigh, contentColor = scheme.onSurfaceVariant) {
                        Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.SearchOff, contentDescription = null, modifier = Modifier.size(32.dp)) }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Поиск недоступен", style = MaterialTheme.typography.titleMediumEmphasized)
                    Spacer(Modifier.height(4.dp))
                    Text(error ?: "", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        onClick = { searchNonce++ },
                        shape = RoundedCornerShape(24.dp),
                        color = scheme.primaryContainer,
                        contentColor = scheme.onPrimaryContainer,
                    ) {
                        Text("Повторить", style = MaterialTheme.typography.labelLargeEmphasized, modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp))
                    }
                }
                results.isEmpty() -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("Ничего не найдено", style = MaterialTheme.typography.titleMediumEmphasized)
                    Spacer(Modifier.height(4.dp))
                    Text("Уточните запрос или выберите город выше.", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
                else -> {
                    if (degradation != null) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = scheme.tertiaryContainer,
                            contentColor = scheme.onTertiaryContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                "Показан кэш или резервный источник: $degradation",
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    Text(
                        "Найдено: ${results.size} ${pluralRu(results.size, "место", "места", "мест")}",
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
                    )
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(results, key = { it.id }) { place ->
                            Surface(
                                onClick = { onSelect(place) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(24.dp),
                                color = scheme.surfaceContainerLowest,
                                contentColor = scheme.onSurface,
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(
                                        modifier = Modifier.size(46.dp),
                                        shape = RoundedCornerShape(16.dp),
                                        color = scheme.primaryContainer,
                                        contentColor = scheme.onPrimaryContainer,
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Rounded.Place, contentDescription = null, modifier = Modifier.size(24.dp))
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(place.name, style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        if (place.address.isNotBlank()) {
                                            Text(place.address, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
                                        if (place.category.isNotBlank()) {
                                            Text(place.category, style = MaterialTheme.typography.labelSmall, color = scheme.primary, maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
