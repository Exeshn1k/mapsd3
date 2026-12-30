package com.mapsd3.ui.yandex

import com.yandex.mapkit.GeoObject
import com.yandex.mapkit.geometry.BoundingBox
import com.yandex.mapkit.geometry.Geometry
import com.yandex.mapkit.geometry.Point
import com.yandex.mapkit.search.BusinessObjectMetadata
import com.yandex.mapkit.search.Response
import com.yandex.mapkit.search.SearchFactory
import com.yandex.mapkit.search.SearchManager
import com.yandex.mapkit.search.SearchManagerType
import com.yandex.mapkit.search.SearchOptions
import com.yandex.mapkit.search.SearchType
import com.yandex.mapkit.search.Session
import com.yandex.mapkit.search.ToponymObjectMetadata
import com.yandex.mapkit.uri.UriObjectMetadata
import com.yandex.runtime.Error

/**
 * Thin coroutine-free wrapper around Yandex MapKit Search (full SDK).
 * Retains the active Session and listener for as long as the request is running.
 */
class YandexSearchController {
    private var searchManager: SearchManager? = null
    private var session: Session? = null
    private var listener: Session.SearchListener? = null

    fun search(
        query: String,
        onResult: (List<YandexPlace>) -> Unit,
        onError: (String) -> Unit,
    ) {
        val text = query.trim()
        if (text.length < 2) {
            onResult(emptyList())
            return
        }
        cancel()
        val manager = try {
            searchManager ?: SearchFactory.getInstance()
                .createSearchManager(SearchManagerType.ONLINE)
                .also { searchManager = it }
        } catch (t: Throwable) {
            onError("Поиск Яндекс недоступен. Проверьте API-ключ MapKit в local.properties.")
            return
        }
        val options = SearchOptions().apply {
            searchTypes = SearchType.GEO.value or SearchType.BIZ.value
            resultPageSize = 20
            geometry = true
        }
        val area = Geometry.fromBoundingBox(
            BoundingBox(
                Point(russiaSearchBounds.southWest.lat, russiaSearchBounds.southWest.lon),
                Point(russiaSearchBounds.northEast.lat, russiaSearchBounds.northEast.lon),
            ),
        )
        val searchListener = object : Session.SearchListener {
            override fun onSearchResponse(response: Response) {
                val places = response.collection.children.mapNotNull { it.obj }.mapNotNull { it.toYandexPlace() }
                onResult(places)
            }

            override fun onSearchError(error: Error) {
                onError("Поиск Яндекс не ответил. Проверьте интернет и API-ключ MapKit.")
            }
        }
        listener = searchListener
        session = try {
            manager.submit(text, area, options, searchListener)
        } catch (t: Throwable) {
            onError("Не удалось выполнить поиск. Проверьте интернет и API-ключ MapKit.")
            null
        }
    }

    fun cancel() {
        runCatching { session?.cancel() }
        session = null
        listener = null
    }
}

private fun GeoObject.toYandexPlace(): YandexPlace? {
    val title = name?.takeIf { it.isNotBlank() } ?: return null
    val point = geometry.firstNotNullOfOrNull { geom ->
        geom.point?.let { GeoPoint(it.latitude, it.longitude) }
            ?: geom.polyline?.points?.firstOrNull()?.let { GeoPoint(it.latitude, it.longitude) }
            ?: geom.boundingBox?.let {
                GeoPoint(
                    (it.southWest.latitude + it.northEast.latitude) / 2.0,
                    (it.southWest.longitude + it.northEast.longitude) / 2.0,
                )
            }
    } ?: return null

    val business = runCatching { metadataContainer.getItem(BusinessObjectMetadata::class.java) }.getOrNull()
    val toponym = runCatching { metadataContainer.getItem(ToponymObjectMetadata::class.java) }.getOrNull()
    val uri = runCatching {
        metadataContainer.getItem(UriObjectMetadata::class.java)?.uris?.firstOrNull()?.value.orEmpty()
    }.getOrDefault("")

    val address = business?.address?.formattedAddress
        ?: toponym?.address?.formattedAddress
        ?: descriptionText.orEmpty()
    val category = business?.categories?.mapNotNull { it.name }?.take(2)?.joinToString(" · ").orEmpty()
    val hours = business?.workingHours?.text.orEmpty()
    val distance = business?.distance?.text.orEmpty()
    val id = uri.ifBlank { "$title|${"%.5f".format(point.lat)}|${"%.5f".format(point.lon)}" }

    return YandexPlace(
        id = id,
        name = title,
        address = address,
        point = point,
        category = category,
        workingHours = hours,
        uri = uri,
        distanceText = distance,
        isOrganization = business != null,
    )
}

/** Turns a quick city chip into a searchable endpoint. */
fun RussiaCity.toOnlineEndpoint(): OnlineEndpoint = OnlineEndpoint(
    id = "city:$name",
    name = name,
    address = region,
    point = point,
)
