package com.mapsd3.ui.yandex

import com.mapsd3.ui.components.pluralRu
import com.yandex.mapkit.LocalizedValue
import com.yandex.mapkit.RequestPoint
import com.yandex.mapkit.RequestPointType
import com.yandex.mapkit.directions.DirectionsFactory
import com.yandex.mapkit.directions.driving.DrivingOptions
import com.yandex.mapkit.directions.driving.DrivingRoute
import com.yandex.mapkit.directions.driving.DrivingRouter
import com.yandex.mapkit.directions.driving.DrivingRouterType
import com.yandex.mapkit.directions.driving.DrivingSession
import com.yandex.mapkit.directions.driving.VehicleOptions
import com.yandex.mapkit.geometry.Point
import com.yandex.mapkit.transport.TransportFactory
import com.yandex.mapkit.transport.masstransit.MasstransitRouter
import com.yandex.mapkit.transport.masstransit.PedestrianRouter
import com.yandex.mapkit.transport.masstransit.RouteOptions
import com.yandex.mapkit.transport.masstransit.Session
import com.yandex.mapkit.transport.masstransit.TimeOptions
import com.yandex.mapkit.transport.masstransit.TransitOptions
import com.yandex.runtime.Error
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

enum class OnlineTravelMode(val label: String) {
    DRIVING("Авто"),
    TRANSIT("Транспорт"),
    WALKING("Пешком"),
}

enum class OnlineStepKind { START, STRAIGHT, LEFT, RIGHT, SLIGHT_LEFT, SLIGHT_RIGHT, TRANSIT, WALK, TRANSFER, ARRIVE }

data class OnlineEndpoint(
    val id: String,
    val name: String,
    val address: String,
    val point: GeoPoint,
    val isUserLocation: Boolean = false,
)

data class OnlineRouteStep(
    val instruction: String,
    val detail: String,
    val icon: OnlineStepKind,
)

data class OnlineRoute(
    val id: String,
    val mode: OnlineTravelMode,
    val title: String,
    val subtitle: String,
    val durationMinutes: Int,
    val durationText: String,
    val distanceKm: Double,
    val distanceText: String,
    val points: List<GeoPoint>,
    val steps: List<OnlineRouteStep>,
    val transfers: Int = 0,
    val isRecommended: Boolean = false,
)

/**
 * Online routing over Yandex MapKit: DrivingRouter, MasstransitRouter and PedestrianRouter.
 * Only one mode is active at a time; old sessions are cancelled and late callbacks ignored.
 */
class YandexRouteController {
    private var drivingRouter: DrivingRouter? = null
    private var masstransitRouter: MasstransitRouter? = null
    private var pedestrianRouter: PedestrianRouter? = null

    private var drivingSession: DrivingSession? = null
    private var transitSession: Session? = null
    private var walkingSession: Session? = null
    private var activeListener: Any? = null
    private var requestToken = 0

    fun buildRoutes(
        from: OnlineEndpoint,
        to: OnlineEndpoint,
        mode: OnlineTravelMode,
        onLoading: () -> Unit,
        onRoutes: (List<OnlineRoute>) -> Unit,
        onError: (String) -> Unit,
    ) {
        cancel()
        val token = ++requestToken
        onLoading()

        val requestPoints = listOf(
            RequestPoint(Point(from.point.lat, from.point.lon), RequestPointType.WAYPOINT, null, null, null),
            RequestPoint(Point(to.point.lat, to.point.lon), RequestPointType.WAYPOINT, null, null, null),
        )
        when (mode) {
            OnlineTravelMode.DRIVING -> requestDriving(token, requestPoints, onRoutes, onError)
            OnlineTravelMode.TRANSIT -> requestTransit(token, requestPoints, onRoutes, onError)
            OnlineTravelMode.WALKING -> requestWalking(token, requestPoints, onRoutes, onError)
        }
    }

    private fun requestDriving(
        token: Int,
        points: List<RequestPoint>,
        onRoutes: (List<OnlineRoute>) -> Unit,
        onError: (String) -> Unit,
    ) {
        val router = try {
            drivingRouter ?: DirectionsFactory.getInstance()
                .createDrivingRouter(DrivingRouterType.ONLINE)
                .also { drivingRouter = it }
        } catch (t: Throwable) {
            onError("Яндекс Маршруты недоступны. Проверьте API-ключ MapKit в local.properties.")
            return
        }
        val listener = object : DrivingSession.DrivingRouteListener {
            override fun onDrivingRoutes(drivingRoutes: MutableList<DrivingRoute>) {
                if (token != requestToken) return
                val routes = drivingRoutes.mapIndexed { index, route -> route.toOnlineRoute(index) }
                if (routes.isEmpty()) onError("Яндекс не нашёл автомобильных маршрутов между этими точками.") else onRoutes(routes)
            }

            override fun onDrivingRoutesError(error: Error) {
                if (token == requestToken) onError("Не удалось построить автомобильный маршрут. Проверьте интернет и API-ключ.")
            }
        }
        activeListener = listener
        drivingSession = runCatching {
            router.requestRoutes(
                points,
                DrivingOptions().apply { routesCount = 3 },
                VehicleOptions(),
                listener,
            )
        }.getOrElse {
            onError("Не удалось отправить запрос в Яндекс Маршруты.")
            null
        }
    }

    private fun requestTransit(
        token: Int,
        points: List<RequestPoint>,
        onRoutes: (List<OnlineRoute>) -> Unit,
        onError: (String) -> Unit,
    ) {
        val router = try {
            masstransitRouter ?: TransportFactory.getInstance()
                .createMasstransitRouter()
                .also { masstransitRouter = it }
        } catch (t: Throwable) {
            onError("Яндекс.Транспорт недоступен. Проверьте API-ключ MapKit в local.properties.")
            return
        }
        val listener = object : Session.RouteListener {
            override fun onMasstransitRoutes(routes: MutableList<com.yandex.mapkit.transport.masstransit.Route>) {
                if (token != requestToken) return
                val parsed = routes.mapIndexed { index, route -> route.toOnlineRoute(index) }
                if (parsed.isEmpty()) onError("Яндекс не нашёл маршрутов общественного транспорта.") else onRoutes(parsed)
            }

            override fun onMasstransitRoutesError(error: Error) {
                if (token == requestToken) onError("Не удалось построить маршрут на транспорте. Проверьте интернет и API-ключ.")
            }
        }
        activeListener = listener
        transitSession = runCatching {
            router.requestRoutes(
                points,
                TransitOptions(),
                RouteOptions(),
                listener,
            )
        }.getOrElse {
            onError("Не удалось отправить запрос в Яндекс.Транспорт.")
            null
        }
    }

    private fun requestWalking(
        token: Int,
        points: List<RequestPoint>,
        onRoutes: (List<OnlineRoute>) -> Unit,
        onError: (String) -> Unit,
    ) {
        val router = try {
            pedestrianRouter ?: TransportFactory.getInstance()
                .createPedestrianRouter()
                .also { pedestrianRouter = it }
        } catch (t: Throwable) {
            onError("Пешеходная маршрутизация недоступна. Проверьте API-ключ MapKit в local.properties.")
            return
        }
        val listener = object : Session.RouteListener {
            override fun onMasstransitRoutes(routes: MutableList<com.yandex.mapkit.transport.masstransit.Route>) {
                if (token != requestToken) return
                val parsed = routes.mapIndexed { index, route -> route.toOnlineRoute(index, walking = true) }
                if (parsed.isEmpty()) onError("Яндекс не нашёл пешеходных маршрутов.") else onRoutes(parsed)
            }

            override fun onMasstransitRoutesError(error: Error) {
                if (token == requestToken) onError("Не удалось построить пешеходный маршрут. Проверьте интернет и API-ключ.")
            }
        }
        activeListener = listener
        walkingSession = runCatching {
            router.requestRoutes(
                points,
                TimeOptions(),
                RouteOptions(),
                listener,
            )
        }.getOrElse {
            onError("Не удалось отправить запрос пешеходного маршрута.")
            null
        }
    }

    fun cancel() {
        runCatching { drivingSession?.cancel() }
        runCatching { transitSession?.cancel() }
        runCatching { walkingSession?.cancel() }
        drivingSession = null
        transitSession = null
        walkingSession = null
        activeListener = null
    }
}

// ---------------------------------------------------------------------------
// MapKit -> app model
// ---------------------------------------------------------------------------

private fun DrivingRoute.toOnlineRoute(index: Int): OnlineRoute {
    val weight = metadata.weight
    val timeText = weight.timeWithTraffic?.text.orEmpty()
    val distanceText = weight.distance?.text.orEmpty()
    val points = geometry?.points.orEmpty().map { GeoPoint(it.latitude, it.longitude) }
    val rawSteps = sections.orEmpty().mapNotNull { section ->
        val annotation = section.metadata?.annotation ?: return@mapNotNull null
        val text = annotation.descriptionText?.takeIf { it.isNotBlank() }
            ?: annotation.toponym?.takeIf { it.isNotBlank() }
            ?: return@mapNotNull null
        val action = annotation.action?.name.orEmpty()
        val icon = when {
            action.contains("UTURN") || action.contains("U_TURN") -> OnlineStepKind.SLIGHT_LEFT
            action.contains("LEFT") && action.contains("RIGHT") -> OnlineStepKind.SLIGHT_LEFT
            action.contains("LEFT") -> OnlineStepKind.LEFT
            action.contains("RIGHT") -> OnlineStepKind.RIGHT
            action.contains("EXIT") || action.contains("BOARD") -> OnlineStepKind.SLIGHT_RIGHT
            else -> OnlineStepKind.STRAIGHT
        }
        val detail = listOfNotNull(
            weight.timeWithTraffic?.text?.takeIf { it.isNotBlank() },
            weight.distance?.text?.takeIf { it.isNotBlank() },
        ).joinToString(" · ")
        OnlineRouteStep(instruction = text, detail = detail, icon = icon)
    }
    val steps = rawSteps.ensureEndpoints("Начните движение", points.isNotEmpty())
    val minutes = parseDurationMinutes(timeText, weight.timeWithTraffic?.value ?: 0.0)
    val trafficNote = if ((weight.timeWithTraffic?.value ?: 0.0) > (weight.time?.value ?: 0.0) * 1.08) {
        "С учётом пробок"
    } else {
        "Свободно"
    }
    return OnlineRoute(
        id = "driving:${routeId.orEmpty().ifBlank { "$index:${points.firstOrNull()?.lat}:${points.firstOrNull()?.lon}" }}",
        mode = OnlineTravelMode.DRIVING,
        title = if (index == 0) "Быстрый маршрут" else "Вариант ${index + 1}",
        subtitle = trafficNote,
        durationMinutes = minutes,
        durationText = timeText.ifBlank { "$minutes мин" },
        distanceKm = parseDistanceKm(weight.distance, points),
        distanceText = distanceText.ifBlank { formatKm(parseDistanceKm(weight.distance, points)) },
        points = points,
        steps = steps,
        isRecommended = index == 0,
    )
}

private fun com.yandex.mapkit.transport.masstransit.Route.toOnlineRoute(index: Int, walking: Boolean = false): OnlineRoute {
    val weight = metadata?.weight
    val timeText = weight?.time?.text.orEmpty()
    val points = geometry?.points.orEmpty().map { GeoPoint(it.latitude, it.longitude) }
    val km = polylineLengthKm(points)
    val transfers = weight?.transfersCount ?: 0
    val rawSteps = sections.orEmpty().mapNotNull { section ->
        val time = section.metadata?.weight?.time?.text.orEmpty()
        val data = section.metadata?.data
        val transports = data?.transports.orEmpty()
        when {
            transports.isNotEmpty() -> {
                val line = transports.first().line
                val vehicle = vehicleLabel(line?.vehicleTypes.orEmpty())
                val name = line?.name?.takeIf { it.isNotBlank() } ?: line?.shortName?.takeIf { it.isNotBlank() } ?: ""
                OnlineRouteStep(
                    instruction = if (name.isNotBlank()) "$vehicle $name" else vehicle,
                    detail = if (time.isNotBlank()) "В пути $time" else "Следуйте по маршруту",
                    icon = OnlineStepKind.TRANSIT,
                )
            }
            data?.wait != null -> if (walking) null else OnlineRouteStep("Ожидание транспорта", if (time.isNotBlank()) "Примерно $time" else "", OnlineStepKind.TRANSFER)
            data?.transfer != null -> OnlineRouteStep("Переход", if (time.isNotBlank()) time else "Пересадка", OnlineStepKind.TRANSFER)
            else -> OnlineRouteStep("Пешком", if (time.isNotBlank()) time else "", OnlineStepKind.WALK)
        }
    }
    val steps = rawSteps.ensureEndpoints("Начните движение", points.isNotEmpty())
    val minutes = parseDurationMinutes(timeText, weight?.time?.value ?: 0.0)
    val walkText = weight?.walkingDistance?.text.orEmpty()
    val title = when {
        walking -> if (index == 0) "Пеший маршрут" else "Пеший вариант ${index + 1}"
        transfers > 0 -> "${pluralRu(transfers, "Пересадка", "Пересадки", "Пересадок")}: $transfers"
        else -> "Общественный транспорт"
    }
    val subtitle = when {
        walking -> "По тротуарам и переходам"
        walkText.isNotBlank() -> "Пешком $walkText"
        else -> "По данным Яндекс.Транспорта"
    }
    return OnlineRoute(
        id = "${if (walking) "walk" else "transit"}:${metadata?.routeId.orEmpty().ifBlank { "$index:${points.firstOrNull()?.lat}:${points.firstOrNull()?.lon}" }}",
        mode = if (walking) OnlineTravelMode.WALKING else OnlineTravelMode.TRANSIT,
        title = title,
        subtitle = subtitle,
        durationMinutes = minutes,
        durationText = timeText.ifBlank { "$minutes мин" },
        distanceKm = km,
        distanceText = formatKm(km),
        points = points,
        steps = steps,
        transfers = transfers,
        isRecommended = index == 0,
    )
}

private fun List<OnlineRouteStep>.ensureEndpoints(startTitle: String, hasGeometry: Boolean): List<OnlineRouteStep> {
    if (!hasGeometry) return this
    val result = toMutableList()
    if (result.none { it.icon == OnlineStepKind.START }) {
        result.add(0, OnlineRouteStep(startTitle, "Маршрут построен Яндекс Картами", OnlineStepKind.START))
    }
    if (result.none { it.icon == OnlineStepKind.ARRIVE }) {
        result.add(OnlineRouteStep("Вы прибыли в пункт назначения", "Конец маршрута", OnlineStepKind.ARRIVE))
    }
    if (result.size == 2) {
        result.add(1, OnlineRouteStep("Следуйте по маршруту", "", OnlineStepKind.STRAIGHT))
    }
    return result
}

private fun vehicleLabel(types: List<String>): String {
    val lower = types.map { it.lowercase() }
    return when {
        lower.any { it.contains("metro") || it.contains("underground") } -> "Метро"
        lower.any { it.contains("tram") } -> "Трамвай"
        lower.any { it.contains("trolley") } -> "Троллейбус"
        lower.any { it.contains("minibus") } -> "Маршрутка"
        lower.any { it.contains("bus") } -> "Автобус"
        lower.any { it.contains("suburban") || it.contains("railway") || it.contains("train") } -> "Электричка"
        lower.any { it.contains("ferry") } -> "Паром"
        else -> "Транспорт"
    }
}

fun parseDurationMinutes(text: String, fallbackValue: Double): Int {
    val hours = Regex("(\\d+)\\s*ч").find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()
    val minutes = Regex("(\\d+)\\s*мин").find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()
    if (hours != null || minutes != null) {
        return ((hours ?: 0) * 60 + (minutes ?: 0)).coerceAtLeast(1)
    }
    val number = Regex("(\\d+([.,]\\d+)?)").find(text)?.groupValues?.getOrNull(1)?.replace(',', '.')?.toDoubleOrNull()
    if (number != null) return number.roundToInt().coerceAtLeast(1)
    if (fallbackValue > 0.0) return fallbackValue.roundToInt().coerceAtLeast(1)
    return 1
}

fun parseDistanceKm(distance: LocalizedValue?, points: List<GeoPoint>): Double {
    val text = distance?.text.orEmpty().lowercase()
    val number = Regex("(\\d+([.,]\\d+)?)").find(text)?.groupValues?.getOrNull(1)?.replace(',', '.')?.toDoubleOrNull()
    if (number != null) {
        return when {
            text.contains("км") -> number
            text.contains("м") -> number / 1000.0
            else -> if (number > 100.0) number / 1000.0 else number
        }
    }
    val raw = distance?.value ?: 0.0
    if (raw > 0.0) return if (raw > 100.0) raw / 1000.0 else raw
    return polylineLengthKm(points)
}

fun formatKm(km: Double): String =
    if (km < 1.0) "${(km * 1000).roundToInt()} м" else "${"%.1f".format(java.util.Locale.US, km).replace('.', ',')} км"

fun polylineLengthKm(points: List<GeoPoint>): Double {
    if (points.size < 2) return 0.0
    var total = 0.0
    for (i in 0 until points.size - 1) {
        total += haversineKm(points[i], points[i + 1])
    }
    return total
}

private fun haversineKm(a: GeoPoint, b: GeoPoint): Double {
    val lat1 = Math.toRadians(a.lat)
    val lat2 = Math.toRadians(b.lat)
    val dLat = lat2 - lat1
    val dLon = Math.toRadians(b.lon - a.lon)
    val h = sin(dLat / 2).pow(2) + cos(lat1) * cos(lat2) * sin(dLon / 2).pow(2)
    return 2 * 6371.0 * asin(min(1.0, sqrt(h)))
}
