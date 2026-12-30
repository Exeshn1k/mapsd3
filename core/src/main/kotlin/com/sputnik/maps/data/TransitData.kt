package com.sputnik.maps.data

/**
 * Вид городского транспорта.
 */
enum class TransitMode {
    BUS,
    TRAM,
    TROLLEYBUS,
    METRO,
    MCC,
    ELECTRIC_BUS
}

/**
 * Остановка на условной схеме города.
 * Координаты: X в диапазоне 0..1000, Y в диапазоне 0..760.
 */
data class TransitStop(
    val id: String,
    val name: String,
    val x: Float,
    val y: Float,
    val modes: List<TransitMode>,
    val district: String
)

/**
 * Маршрут наземного транспорта. [stops] содержит id остановок в порядке следования.
 */
data class TransitRoute(
    val id: String,
    val number: String,
    val mode: TransitMode,
    val name: String,
    val color: Long,
    val stops: List<String>,
    val intervalMinutes: Int,
    val firstDeparture: String,
    val lastDeparture: String,
    val fare: Int = 65,
    val isNight: Boolean = false
)

/**
 * Ближайший рейс на остановке.
 */
data class Departure(
    val routeId: String,
    val routeNumber: String,
    val mode: TransitMode,
    val destination: String,
    val minutes: Int,
    val timeLabel: String,
    val color: Long,
    val isLive: Boolean = true
)

/**
 * Строка расписания для одного типа дня.
 */
data class ScheduleDay(
    val dayType: String,
    val start: String,
    val end: String,
    val intervalMinutes: Int
)

/**
 * Справочник остановок и маршрутов стилизованной схемы Москвы.
 *
 * Схема радиально-кольцевая: центр находится около точки (500, 380),
 * Тверская улица идёт на север, Арбат — на запад, Ленинский проспект —
 * на юго-запад, Садовое кольцо образует дугу вокруг центра.
 */
object TransitData {

    private const val MAX_DEPARTURE_MINUTES = 25
    private const val MAX_CANDIDATES_PER_ROUTE = 6

    /**
     * 28 остановок: центр, Тверская, Арбат, Садовое кольцо, Ленинский проспект,
     * набережные, вокзалы и парки.
     */
    val stops: List<TransitStop> = listOf(
        TransitStop(
            id = "belorussky",
            name = "Белорусский вокзал",
            x = 442f,
            y = 205f,
            modes = listOf(TransitMode.BUS, TransitMode.METRO),
            district = "Тверской"
        ),
        TransitStop(
            id = "tverskaya_zastava",
            name = "Площадь Тверская Застава",
            x = 470f,
            y = 235f,
            modes = listOf(TransitMode.BUS, TransitMode.METRO),
            district = "Тверской"
        ),
        TransitStop(
            id = "mayakovskaya",
            name = "Маяковская",
            x = 497f,
            y = 278f,
            modes = listOf(TransitMode.BUS, TransitMode.METRO),
            district = "Тверской"
        ),
        TransitStop(
            id = "pushkinskaya",
            name = "Пушкинская площадь",
            x = 500f,
            y = 323f,
            modes = listOf(TransitMode.BUS, TransitMode.METRO),
            district = "Тверской"
        ),
        TransitStop(
            id = "okhotny_ryad",
            name = "Охотный Ряд",
            x = 515f,
            y = 378f,
            modes = listOf(TransitMode.BUS, TransitMode.ELECTRIC_BUS, TransitMode.METRO),
            district = "Тверской"
        ),
        TransitStop(
            id = "lubyanka",
            name = "Лубянка",
            x = 575f,
            y = 360f,
            modes = listOf(TransitMode.BUS, TransitMode.ELECTRIC_BUS, TransitMode.METRO),
            district = "Мещанский"
        ),
        TransitStop(
            id = "kitay_gorod",
            name = "Китай-город",
            x = 625f,
            y = 388f,
            modes = listOf(TransitMode.BUS, TransitMode.ELECTRIC_BUS, TransitMode.METRO),
            district = "Тверской"
        ),
        TransitStop(
            id = "chistye_prudy",
            name = "Чистые пруды",
            x = 610f,
            y = 312f,
            modes = listOf(TransitMode.TRAM, TransitMode.METRO),
            district = "Басманный"
        ),
        TransitStop(
            id = "arbatskaya",
            name = "Арбатская",
            x = 410f,
            y = 388f,
            modes = listOf(TransitMode.BUS, TransitMode.ELECTRIC_BUS, TransitMode.METRO),
            district = "Арбат"
        ),
        TransitStop(
            id = "smolenskaya",
            name = "Смоленская",
            x = 350f,
            y = 392f,
            modes = listOf(TransitMode.BUS, TransitMode.ELECTRIC_BUS, TransitMode.METRO),
            district = "Арбат"
        ),
        TransitStop(
            id = "kievsky",
            name = "Киевский вокзал",
            x = 292f,
            y = 432f,
            modes = listOf(TransitMode.BUS, TransitMode.ELECTRIC_BUS, TransitMode.METRO),
            district = "Дорогомилово"
        ),
        TransitStop(
            id = "barrikadnaya",
            name = "Баррикадная",
            x = 385f,
            y = 270f,
            modes = listOf(TransitMode.BUS, TransitMode.TROLLEYBUS, TransitMode.METRO),
            district = "Пресненский"
        ),
        TransitStop(
            id = "park_kultury",
            name = "Парк Культуры",
            x = 375f,
            y = 455f,
            modes = listOf(TransitMode.BUS, TransitMode.TRAM, TransitMode.TROLLEYBUS),
            district = "Хамовники"
        ),
        TransitStop(
            id = "gorky_park",
            name = "Парк Горького",
            x = 405f,
            y = 498f,
            modes = listOf(TransitMode.BUS, TransitMode.TRAM, TransitMode.TROLLEYBUS),
            district = "Якиманка"
        ),
        TransitStop(
            id = "krymskaya",
            name = "Крымская набережная",
            x = 432f,
            y = 514f,
            modes = listOf(TransitMode.BUS, TransitMode.TRAM),
            district = "Якиманка"
        ),
        TransitStop(
            id = "luzhniki",
            name = "Лужники",
            x = 322f,
            y = 532f,
            modes = listOf(TransitMode.BUS, TransitMode.TRAM, TransitMode.MCC),
            district = "Хамовники"
        ),
        TransitStop(
            id = "oktyabrskaya",
            name = "Октябрьская",
            x = 452f,
            y = 482f,
            modes = listOf(TransitMode.BUS, TransitMode.TROLLEYBUS, TransitMode.METRO),
            district = "Якиманка"
        ),
        TransitStop(
            id = "leninsky",
            name = "Ленинский проспект",
            x = 418f,
            y = 550f,
            modes = listOf(TransitMode.BUS, TransitMode.TROLLEYBUS, TransitMode.METRO),
            district = "Гагаринский"
        ),
        TransitStop(
            id = "gagarina",
            name = "Площадь Гагарина",
            x = 365f,
            y = 608f,
            modes = listOf(TransitMode.BUS, TransitMode.TROLLEYBUS, TransitMode.MCC),
            district = "Гагаринский"
        ),
        TransitStop(
            id = "universitet",
            name = "Университет",
            x = 312f,
            y = 668f,
            modes = listOf(TransitMode.BUS, TransitMode.TROLLEYBUS, TransitMode.METRO),
            district = "Раменки"
        ),
        TransitStop(
            id = "zaryadye",
            name = "Зарядье",
            x = 632f,
            y = 438f,
            modes = listOf(TransitMode.BUS, TransitMode.ELECTRIC_BUS),
            district = "Тверской"
        ),
        TransitStop(
            id = "dobryninskaya",
            name = "Добрынинская",
            x = 512f,
            y = 548f,
            modes = listOf(TransitMode.BUS, TransitMode.TRAM, TransitMode.METRO),
            district = "Замоскворечье"
        ),
        TransitStop(
            id = "paveletsky",
            name = "Павелецкий вокзал",
            x = 592f,
            y = 548f,
            modes = listOf(TransitMode.BUS, TransitMode.TRAM, TransitMode.METRO),
            district = "Замоскворечье"
        ),
        TransitStop(
            id = "taganskaya",
            name = "Таганская",
            x = 642f,
            y = 492f,
            modes = listOf(TransitMode.BUS, TransitMode.TRAM, TransitMode.METRO),
            district = "Таганский"
        ),
        TransitStop(
            id = "kursky",
            name = "Курский вокзал",
            x = 700f,
            y = 360f,
            modes = listOf(TransitMode.BUS, TransitMode.TRAM, TransitMode.METRO),
            district = "Басманный"
        ),
        TransitStop(
            id = "sukharevskaya",
            name = "Сухаревская",
            x = 675f,
            y = 262f,
            modes = listOf(TransitMode.BUS, TransitMode.METRO),
            district = "Мещанский"
        ),
        TransitStop(
            id = "sokolniki",
            name = "Сокольники",
            x = 730f,
            y = 195f,
            modes = listOf(TransitMode.BUS, TransitMode.METRO),
            district = "Сокольники"
        ),
        TransitStop(
            id = "vdnh",
            name = "ВДНХ",
            x = 610f,
            y = 92f,
            modes = listOf(TransitMode.BUS, TransitMode.METRO),
            district = "Останкинский"
        )
    )

    /**
     * 10 маршрутов: 6 автобусных (включая ночной н1), 2 трамвайных,
     * троллейбусный и электробусный.
     */
    val routes: List<TransitRoute> = listOf(
        TransitRoute(
            id = "bus_m1",
            number = "м1",
            mode = TransitMode.BUS,
            name = "Лужники — Университет",
            color = 0xFF14B8A6L,
            stops = listOf(
                "luzhniki",
                "gorky_park",
                "oktyabrskaya",
                "leninsky",
                "gagarina",
                "universitet"
            ),
            intervalMinutes = 6,
            firstDeparture = "05:30",
            lastDeparture = "00:30"
        ),
        TransitRoute(
            id = "bus_144",
            number = "144",
            mode = TransitMode.BUS,
            name = "Белорусский вокзал — ВДНХ",
            color = 0xFFFF8A3DL,
            stops = listOf(
                "belorussky",
                "tverskaya_zastava",
                "mayakovskaya",
                "pushkinskaya",
                "sukharevskaya",
                "sokolniki",
                "vdnh"
            ),
            intervalMinutes = 10,
            firstDeparture = "05:45",
            lastDeparture = "23:30"
        ),
        TransitRoute(
            id = "bus_904",
            number = "904",
            mode = TransitMode.BUS,
            name = "Киевский вокзал — Белорусский вокзал",
            color = 0xFF7C5CFCL,
            stops = listOf(
                "kievsky",
                "smolenskaya",
                "arbatskaya",
                "barrikadnaya",
                "belorussky"
            ),
            intervalMinutes = 12,
            firstDeparture = "05:50",
            lastDeparture = "00:10"
        ),
        TransitRoute(
            id = "tram_3",
            number = "3",
            mode = TransitMode.TRAM,
            name = "Чистые пруды — Павелецкий вокзал",
            color = 0xFFE5484DL,
            stops = listOf(
                "chistye_prudy",
                "kursky",
                "taganskaya",
                "dobryninskaya",
                "paveletsky"
            ),
            intervalMinutes = 8,
            firstDeparture = "05:40",
            lastDeparture = "00:20"
        ),
        TransitRoute(
            id = "tram_39",
            number = "39",
            mode = TransitMode.TRAM,
            name = "Лужники — Парк Культуры",
            color = 0xFF2FA85AL,
            stops = listOf(
                "luzhniki",
                "krymskaya",
                "gorky_park",
                "park_kultury"
            ),
            intervalMinutes = 10,
            firstDeparture = "06:00",
            lastDeparture = "23:45"
        ),
        TransitRoute(
            id = "trolleybus_bch",
            number = "Бч",
            mode = TransitMode.TROLLEYBUS,
            name = "Баррикадная — Университет",
            color = 0xFFF4B400L,
            stops = listOf(
                "barrikadnaya",
                "park_kultury",
                "gorky_park",
                "oktyabrskaya",
                "leninsky",
                "gagarina",
                "universitet"
            ),
            intervalMinutes = 7,
            firstDeparture = "05:35",
            lastDeparture = "00:05"
        ),
        TransitRoute(
            id = "ebus_t34",
            number = "т34",
            mode = TransitMode.ELECTRIC_BUS,
            name = "Киевский вокзал — Зарядье",
            color = 0xFFE94E9CL,
            stops = listOf(
                "kievsky",
                "smolenskaya",
                "arbatskaya",
                "okhotny_ryad",
                "lubyanka",
                "kitay_gorod",
                "zaryadye"
            ),
            intervalMinutes = 5,
            firstDeparture = "05:20",
            lastDeparture = "01:00"
        ),
        TransitRoute(
            id = "night_n1",
            number = "н1",
            mode = TransitMode.BUS,
            name = "Белорусский вокзал — Китай-город",
            color = 0xFF4F6BEDL,
            stops = listOf(
                "belorussky",
                "tverskaya_zastava",
                "mayakovskaya",
                "pushkinskaya",
                "okhotny_ryad",
                "lubyanka",
                "kitay_gorod"
            ),
            intervalMinutes = 15,
            firstDeparture = "23:30",
            lastDeparture = "05:45",
            fare = 65,
            isNight = true
        ),
        TransitRoute(
            id = "bus_a",
            number = "А",
            mode = TransitMode.BUS,
            name = "Китай-город — Лужники",
            color = 0xFF38BDF8L,
            stops = listOf(
                "kitay_gorod",
                "zaryadye",
                "krymskaya",
                "gorky_park",
                "luzhniki"
            ),
            intervalMinutes = 12,
            firstDeparture = "06:10",
            lastDeparture = "23:50"
        ),
        TransitRoute(
            id = "bus_b",
            number = "Б",
            mode = TransitMode.BUS,
            name = "Парк Культуры — Сухаревская",
            color = 0xFF84CC16L,
            stops = listOf(
                "park_kultury",
                "oktyabrskaya",
                "dobryninskaya",
                "paveletsky",
                "taganskaya",
                "kursky",
                "sukharevskaya"
            ),
            intervalMinutes = 8,
            firstDeparture = "05:30",
            lastDeparture = "00:30"
        )
    )

    private val stopsById: Map<String, TransitStop> = stops.associateBy { it.id }
    private val routesById: Map<String, TransitRoute> = routes.associateBy { it.id }

    private data class PlannedDeparture(
        val minute: Int,
        val route: TransitRoute,
        val ordinal: Int,
        val stopIndex: Int
    )

    /** Возвращает остановку по её id или null, если такой остановки нет. */
    fun stopById(id: String): TransitStop? = stopsById[id]

    /** Возвращает маршрут по его id или null, если такого маршрута нет. */
    fun routeById(id: String): TransitRoute? = routesById[id]

    /**
     * Ближайшие рейсы для остановки [stopId], не более [limit] штук.
     *
     * Результат детерминирован: минуты ожидания лежат в диапазоне 1..25
     * и не повторяются, а пункт назначения всегда является одной из двух
     * конечных остановок маршрута (кроме самой конечной — тогда противоположной).
     */
    fun departuresForStop(stopId: String, limit: Int = 6): List<Departure> {
        if (limit <= 0) return emptyList()
        val stop = stopById(stopId) ?: return emptyList()
        val servingRoutes = routesForStop(stop.id)
        if (servingRoutes.isEmpty()) return emptyList()

        val candidates = mutableListOf<PlannedDeparture>()
        for (route in servingRoutes) {
            val stopIndex = route.stops.indexOf(stop.id)
            if (stopIndex < 0) continue

            val headway = route.intervalMinutes.coerceAtLeast(4)
            val firstRange = headway.coerceIn(4, 9)
            val firstMinute = 1 + positiveMod("$stopId|${route.id}".hashCode(), firstRange)

            for (ordinal in 0 until MAX_CANDIDATES_PER_ROUTE) {
                val minute = firstMinute + ordinal * headway
                if (minute > MAX_DEPARTURE_MINUTES) break
                candidates.add(PlannedDeparture(minute, route, ordinal, stopIndex))
            }
        }

        if (candidates.isEmpty()) return emptyList()

        val ordered = candidates.sortedWith(
            compareBy<PlannedDeparture> { it.minute }
                .thenBy { it.route.id }
                .thenBy { it.ordinal }
        )

        val target = limit.coerceAtMost(MAX_DEPARTURE_MINUTES)
        val usedMinutes = mutableSetOf<Int>()
        val result = mutableListOf<Departure>()

        for (planned in ordered) {
            if (result.size >= target) break

            var minute = planned.minute
            while (minute <= MAX_DEPARTURE_MINUTES && minute in usedMinutes) {
                minute++
            }
            if (minute > MAX_DEPARTURE_MINUTES) {
                minute = planned.minute - 1
                while (minute >= 1 && minute in usedMinutes) {
                    minute--
                }
            }
            if (minute !in 1..MAX_DEPARTURE_MINUTES) continue

            usedMinutes.add(minute)
            val route = planned.route
            val destinationId = destinationStopId(route, planned.stopIndex, planned.ordinal)
            val destinationName = stopById(destinationId)?.name ?: destinationId

            result.add(
                Departure(
                    routeId = route.id,
                    routeNumber = route.number,
                    mode = route.mode,
                    destination = destinationName,
                    minutes = minute,
                    timeLabel = "через $minute мин",
                    color = route.color
                )
            )
        }

        return result.sortedBy { it.minutes }
    }

    /**
     * Поиск остановок по названию, району или id без учёта регистра.
     * Пустой запрос возвращает все остановки.
     */
    fun searchStops(query: String): List<TransitStop> {
        val needle = normalize(query)
        if (needle.isEmpty()) return stops
        return stops.filter { stop ->
            normalize(stop.name).contains(needle) ||
                normalize(stop.district).contains(needle) ||
                stop.id.contains(needle)
        }
    }

    /** Все маршруты, проходящие через остановку [stopId], в порядке справочника. */
    fun routesForStop(stopId: String): List<TransitRoute> =
        routes.filter { route -> route.stops.contains(stopId) }

    /**
     * Расписание маршрута на три типа дня: «Будни», «Суббота», «Воскресенье».
     * В выходные интервалы увеличиваются на 2 и 4 минуты соответственно.
     * Для неизвестного маршрута возвращается пустой список.
     */
    fun scheduleForRoute(routeId: String): List<ScheduleDay> {
        val route = routeById(routeId) ?: return emptyList()
        val base = route.intervalMinutes
        return listOf(
            ScheduleDay(
                dayType = "Будни",
                start = route.firstDeparture,
                end = route.lastDeparture,
                intervalMinutes = base
            ),
            ScheduleDay(
                dayType = "Суббота",
                start = route.firstDeparture,
                end = route.lastDeparture,
                intervalMinutes = base + 2
            ),
            ScheduleDay(
                dayType = "Воскресенье",
                start = route.firstDeparture,
                end = route.lastDeparture,
                intervalMinutes = base + 4
            )
        )
    }

    /** Все маршруты справочника. */
    fun allRoutes(): List<TransitRoute> = routes

    /** Все остановки справочника. */
    fun allStops(): List<TransitStop> = stops

    /** Русская подпись для вида транспорта. */
    fun modeLabel(mode: TransitMode): String = when (mode) {
        TransitMode.BUS -> "Автобус"
        TransitMode.TRAM -> "Трамвай"
        TransitMode.TROLLEYBUS -> "Троллейбус"
        TransitMode.METRO -> "Метро"
        TransitMode.MCC -> "МЦК"
        TransitMode.ELECTRIC_BUS -> "Электробус"
    }

    private fun destinationStopId(route: TransitRoute, stopIndex: Int, ordinal: Int): String {
        val firstStopId = route.stops.first()
        val lastStopId = route.stops.last()
        if (route.stops.size == 1) return lastStopId
        return when {
            stopIndex <= 0 -> lastStopId
            stopIndex >= route.stops.lastIndex -> firstStopId
            (stopIndex + ordinal) % 2 == 0 -> lastStopId
            else -> firstStopId
        }
    }

    private fun positiveMod(value: Int, mod: Int): Int = ((value % mod) + mod) % mod

    private fun normalize(text: String): String =
        text.trim().lowercase().replace('ё', 'е')
}

/** Удобное расширение: `TransitMode.BUS.label` == «Автобус». */
val TransitMode.label: String
    get() = TransitData.modeLabel(this)
