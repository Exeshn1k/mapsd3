package com.mapsd3.ui.yandex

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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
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
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Online search across Russia backed by Yandex MapKit Search (geocoder + organizations).
 * Used both on the map and for choosing route endpoints.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OnlineSearchSheet(
    title: String,
    subtitle: String,
    onSelect: (YandexPlace) -> Unit,
    onDismiss: () -> Unit,
    onSelectCity: ((RussiaCity) -> Unit)? = null,
    onUseMyLocation: (() -> Unit)? = null,
    myLocationAvailable: Boolean = false,
    initialQuery: String = "",
) {
    val scheme = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val controller = remember { YandexSearchController() }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    var query by rememberSaveable { mutableStateOf(initialQuery) }
    var results by remember { mutableStateOf<List<YandexPlace>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var searched by remember { mutableStateOf(false) }
    var searchNonce by remember { mutableIntStateOf(0) }
    var lastExecutedQuery by remember { mutableStateOf("") }

    DisposableEffect(Unit) {
        onDispose { controller.cancel() }
    }
    LaunchedEffect(Unit) {
        delay(320)
        runCatching { focusRequester.requestFocus() }
    }
    // Debounced search while typing.
    LaunchedEffect(query) {
        val q = query.trim()
        if (q.length >= 3) {
            delay(600)
            searchNonce++
        } else if (q.isEmpty()) {
            controller.cancel()
            results = emptyList()
            error = null
            loading = false
            searched = false
            lastExecutedQuery = ""
        }
    }
    LaunchedEffect(searchNonce) {
        val q = query.trim()
        if (q.length < 2) return@LaunchedEffect
        loading = true
        error = null
        searched = true
        lastExecutedQuery = q
        controller.search(
            query = q,
            onResult = { places ->
                if (query.trim() == lastExecutedQuery || query.trim().startsWith(lastExecutedQuery.take(3))) {
                    results = places
                    loading = false
                }
            },
            onError = { message ->
                error = message
                results = emptyList()
                loading = false
            },
        )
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.headlineSmallEmphasized, color = scheme.onSurface)
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Закрыть")
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = query,
                onValueChange = {
                    query = it
                    error = null
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
                placeholder = { Text("Город, адрес, метро или место") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = {
                            query = ""
                            results = emptyList()
                            searched = false
                            error = null
                        }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Очистить")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        keyboard?.hide()
                        if (query.trim().length >= 2) searchNonce++
                    },
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = scheme.primary,
                    unfocusedBorderColor = scheme.outlineVariant,
                    focusedContainerColor = scheme.surfaceContainerLowest,
                    unfocusedContainerColor = scheme.surfaceContainerLowest,
                ),
            )
            Spacer(Modifier.height(12.dp))

            if (query.isBlank()) {
                Column(modifier = Modifier.weight(1f)) {
                    if (onUseMyLocation != null) {
                        Surface(
                            onClick = onUseMyLocation,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            color = scheme.primaryContainer,
                            contentColor = scheme.onPrimaryContainer,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Моё местоположение", style = MaterialTheme.typography.titleMediumEmphasized)
                                    Text(
                                        if (myLocationAvailable) "Использовать текущие координаты" else "Разрешите геолокацию — координаты определятся автоматически",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onPrimaryContainer.copy(alpha = 0.8f),
                                    )
                                }
                                Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                    }
                    if (onSelectCity != null) {
                        Text(
                            "Быстрый переход по городам России",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = scheme.primary,
                            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            russiaCities.forEach { city ->
                                Surface(
                                    onClick = { onSelectCity(city) },
                                    shape = RoundedCornerShape(50),
                                    color = scheme.surfaceContainerLowest,
                                    contentColor = scheme.onSurface,
                                ) {
                                    Text(
                                        text = city.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                    }
                    Text(
                        "Например: «Казань, Кремль», «Сочи, Роза Хутор», «Санкт-Петербург, Невский проспект» или «метро Арбатская».",
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            } else if (loading) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(top = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    ContainedLoadingIndicator()
                    Spacer(Modifier.height(14.dp))
                    Text("Ищем по всей России…", style = MaterialTheme.typography.titleMediumEmphasized)
                    Text(
                        "Запрос в Яндекс Поиск по картам",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            } else if (error != null) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(top = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Surface(modifier = Modifier.size(80.dp), shape = CircleShape, color = scheme.errorContainer, contentColor = scheme.onErrorContainer) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.SearchOff, contentDescription = null, modifier = Modifier.size(36.dp))
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("Поиск не сработал", style = MaterialTheme.typography.titleLargeEmphasized)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        error ?: "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            } else if (searched && results.isEmpty()) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(top = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Surface(modifier = Modifier.size(80.dp), shape = CircleShape, color = scheme.surfaceContainerHigh, contentColor = scheme.onSurfaceVariant) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.SearchOff, contentDescription = null, modifier = Modifier.size(36.dp))
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("Ничего не найдено", style = MaterialTheme.typography.titleLargeEmphasized)
                    Text(
                        "Уточните запрос: добавьте город или улицу",
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (results.isNotEmpty()) {
                        item(key = "count") {
                            Text(
                                text = "Найдено: ${results.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 4.dp, bottom = 2.dp),
                            )
                        }
                    }
                    items(results, key = { it.id }) { place ->
                        OnlinePlaceRow(place = place, onClick = { onSelect(place) })
                    }
                }
            }
        }
    }
}

@Composable
private fun OnlinePlaceRow(place: YandexPlace, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = scheme.surfaceContainerLowest,
        contentColor = scheme.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = RoundedCornerShape(16.dp),
                color = if (place.isOrganization) scheme.tertiaryContainer else scheme.primaryContainer,
                contentColor = if (place.isOrganization) scheme.onTertiaryContainer else scheme.onPrimaryContainer,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Place, contentDescription = null, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = place.name,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (place.address.isNotBlank()) {
                    Text(
                        text = place.address,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val extra = listOf(place.category, place.distanceText, place.workingHours).filter { it.isNotBlank() }.joinToString(" · ")
                if (extra.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = extra,
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = scheme.onSurfaceVariant)
        }
    }
}
