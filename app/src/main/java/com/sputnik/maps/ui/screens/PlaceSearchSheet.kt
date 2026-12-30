package com.sputnik.maps.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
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
import com.sputnik.maps.data.MapData
import com.sputnik.maps.ui.components.icon
import com.sputnik.maps.ui.components.shortLabel
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaceSearchSheet(
    favorites: Set<String>,
    onToggleFavorite: (String) -> Unit,
    onSelect: (MapData.MapPlace) -> Unit,
    onDismiss: () -> Unit,
) {
    PlacePickerSheet(
        title = "Куда отправимся?",
        subtitle = "Места, музеи, парки и кафе Москвы",
        favorites = favorites,
        onToggleFavorite = onToggleFavorite,
        onSelect = onSelect,
        onDismiss = onDismiss,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlacePickerSheet(
    title: String,
    subtitle: String,
    favorites: Set<String>,
    onSelect: (MapData.MapPlace) -> Unit,
    onDismiss: () -> Unit,
    onToggleFavorite: ((String) -> Unit)? = null,
    excludePlaceId: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by rememberSaveable { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    val allPlaces = remember(excludePlaceId) {
        MapData.places.filter { it.id != excludePlaceId }
    }
    val results = remember(query, allPlaces) {
        if (query.isBlank()) allPlaces else {
            val q = query.trim().lowercase().replace('ё', 'е')
            allPlaces.filter { place ->
                listOf(place.name, place.address, place.category.label, place.description)
                    .any { it.lowercase().replace('ё', 'е').contains(q) }
            }
        }
    }
    val favoritePlaces = remember(results, favorites) { results.filter { it.id in favorites } }
    val regularPlaces = remember(results, favorites, query) {
        if (query.isBlank()) results.filter { it.id !in favorites } else results
    }

    LaunchedEffect(Unit) {
        delay(320)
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
                .fillMaxHeight(0.9f)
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
                onValueChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
                placeholder = { Text("Название, адрес или категория") },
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
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                    onSearch = { keyboard?.hide() },
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = scheme.primary,
                    unfocusedBorderColor = scheme.outlineVariant,
                    focusedContainerColor = scheme.surfaceContainerLowest,
                    unfocusedContainerColor = scheme.surfaceContainerLowest,
                ),
            )
            Spacer(Modifier.height(12.dp))

            if (results.isEmpty()) {
                EmptySearch(query = query, modifier = Modifier.weight(1f))
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (query.isBlank() && favoritePlaces.isNotEmpty()) {
                        item(key = "fav-header") {
                            Text(
                                text = "Избранное",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = scheme.primary,
                                modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 2.dp),
                            )
                        }
                        items(favoritePlaces, key = { "fav-${it.id}" }) { place ->
                            PlaceRow(
                                place = place,
                                isFavorite = true,
                                onClick = { onSelect(place) },
                                onToggleFavorite = onToggleFavorite?.let { toggle -> { toggle(place.id) } },
                            )
                        }
                        if (regularPlaces.isNotEmpty()) {
                            item(key = "all-header") {
                                Text(
                                    text = "Все места",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = scheme.primary,
                                    modifier = Modifier.padding(start = 4.dp, top = 10.dp, bottom = 2.dp),
                                )
                            }
                        }
                    }
                    if (query.isNotBlank()) {
                        item(key = "result-count") {
                            Text(
                                text = "Найдено: ${results.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 4.dp, top = 2.dp, bottom = 2.dp),
                            )
                        }
                    }
                    items(regularPlaces, key = { it.id }) { place ->
                        PlaceRow(
                            place = place,
                            isFavorite = place.id in favorites,
                            onClick = { onSelect(place) },
                            onToggleFavorite = onToggleFavorite?.let { toggle -> { toggle(place.id) } },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaceRow(
    place: MapData.MapPlace,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: (() -> Unit)?,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = scheme.surfaceContainerLowest,
        contentColor = scheme.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = RoundedCornerShape(16.dp),
                color = if (place.id in setOf("red-square", "zaryadye-park")) scheme.primaryContainer else scheme.secondaryContainer,
                contentColor = if (place.id in setOf("red-square", "zaryadye-park")) scheme.onPrimaryContainer else scheme.onSecondaryContainer,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(place.category.icon(), contentDescription = null, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = place.name,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${place.category.shortLabel()} · ${place.address}",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (onToggleFavorite != null) {
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = if (isFavorite) "Убрать из избранного" else "В избранное",
                        tint = if (isFavorite) scheme.primary else scheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptySearch(query: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier.fillMaxWidth().padding(top = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            modifier = Modifier.size(84.dp),
            shape = CircleShape,
            color = scheme.surfaceContainerHigh,
            contentColor = scheme.onSurfaceVariant,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.SearchOff, contentDescription = null, modifier = Modifier.size(38.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("Ничего не нашлось", style = MaterialTheme.typography.titleLargeEmphasized)
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (query.isBlank()) "Попробуйте другой запрос" else "По запросу «$query» ничего нет.\nПопробуйте «парк», «музей» или «Арбат».",
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
        )
    }
}
