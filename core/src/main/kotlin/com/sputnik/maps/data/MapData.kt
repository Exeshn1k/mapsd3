package com.sputnik.maps.data

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Офлайн-данные условной карты Москвы и детерминированный генератор маршрутов.
 *
 * Система координат: X — запад → восток (0..1000), Y — север → юг (0..760).
 * Один условный юнит карты соответствует примерно 14 метрам.
 */
object MapData {

    const val MAP_WIDTH = 1000f
    const val MAP_HEIGHT = 760f

    private const val METERS_PER_UNIT = 14.0
    private const val WATER_BUFFER = 5.0
    private const val PARK_BUFFER = 5.0
    private const val ROAD_BUFFER = 1.0
    private const val CENTER_BUFFER = 8.0
    private const val MAX_ROUTE_METERS = 14900.0

    // ---------------------------------------------------------------------
    // Модель данных
    // ---------------------------------------------------------------------

    enum class PlaceCategory(val label: String) {
        ATTRACTION("Достопримечательности"),
        METRO("Метро"),
        CAFE("Кафе и рестораны"),
        PARK("Парки"),
        SHOP("Торговые центры"),
        MUSEUM("Музеи"),
        STATION("Вокзалы"),
        PHARMACY("Аптеки")
    }

    data class MapPlace(
        val id: String,
        val name: String,
        val category: PlaceCategory,
        val x: Float,
        val y: Float,
        val address: String,
        val rating: Float,
        val description: String = "",
        val openUntil: String = "22:00"
    )

    enum class RoadKind { HIGHWAY, ARTERIAL, STREET, EMBANKMENT }

    data class Road(
        val name: String,
        val kind: RoadKind,
        val points: List<Pair<Float, Float>>
    )

    data class WaterBody(
        val name: String,
        val points: List<Pair<Float, Float>>,
        val width: Float
    )

    data class ParkArea(
        val name: String,
        val points: List<Pair<Float, Float>>
    )

    enum class BuildingKind { RESIDENTIAL, COMMERCIAL, INDUSTRIAL, CULTURAL }

    data class BuildingBlock(
        val x: Float,
        val y: Float,
        val w: Float,
        val h: Float,
        val kind: BuildingKind = BuildingKind.RESIDENTIAL
    )

    enum class StepIcon { START, STRAIGHT, LEFT, RIGHT, SLIGHT_LEFT, SLIGHT_RIGHT, METRO, BUS, TRANSFER, ARRIVE, U_TURN }

    data class RouteStep(
        val instruction: String,
        val distanceMeters: Int,
        val durationMinutes: Int,
        val icon: StepIcon,
        val detail: String = ""
    )

    enum class NavTransport(val label: String) {
        CAR("Автомобиль"),
        WALK("Пешком"),
        BIKE("Велосипед"),
        TRANSIT("Общественный транспорт")
    }

    data class NavRoute(
        val id: String,
        val title: String,
        val transport: NavTransport,
        val points: List<Pair<Float, Float>>,
        val distanceKm: Double,
        val durationMinutes: Int,
        val steps: List<RouteStep>,
        val traffic: String = "Свободно",
        val isRecommended: Boolean = false
    )

    // ---------------------------------------------------------------------
    // Вода
    // ---------------------------------------------------------------------

    private val river = listOf(
        0f to 430f, 60f to 416f, 120f to 396f, 175f to 394f, 214f to 418f,
        246f to 458f, 290f to 482f, 338f to 478f, 378f to 490f, 400f to 518f,
        385f to 548f, 404f to 570f, 450f to 578f, 500f to 580f, 550f to 585f,
        600f to 582f, 650f to 560f, 700f to 555f, 745f to 573f, 790f to 605f,
        840f to 630f, 900f to 638f, 955f to 657f, 1000f to 670f
    )

    private val canal = listOf(
        425f to 578f, 432f to 605f, 475f to 618f, 530f to 622f,
        585f to 616f, 630f to 600f, 660f to 575f, 675f to 561f
    )

    private val yauza = listOf(
        1000f to 185f, 965f to 200f, 930f to 225f, 900f to 255f, 865f to 285f,
        825f to 320f, 785f to 345f, 750f to 362f, 720f to 382f, 695f to 425f,
        682f to 465f, 668f to 508f, 650f to 556f
    )

    private val patriarchPonds = listOf(
        412f to 300f, 421f to 300f, 430f to 307f, 425f to 312f, 413f to 309f
    )

    private val cleanPonds = listOf(
        594f to 315f, 606f to 313f, 620f to 316f,
        622f to 322f, 608f to 322f, 594f to 320f
    )

    val waterBodies: List<WaterBody> = listOf(
        WaterBody("Москва-река", river, 16f),
        WaterBody("Водоотводный канал", canal, 7f),
        WaterBody("Яуза", yauza, 8f),
        WaterBody("Патриаршие пруды", patriarchPonds, 6f),
        WaterBody("Чистые пруды", cleanPonds, 7f)
    )

    // ---------------------------------------------------------------------
    // Парки
    // ---------------------------------------------------------------------

    val parks: List<ParkArea> = listOf(
        ParkArea(
            "Парк Горького",
            listOf(
                435f to 648f, 550f to 644f, 565f to 672f,
                540f to 706f, 480f to 716f, 428f to 688f
            )
        ),
        ParkArea(
            "Парк Зарядье",
            listOf(
                585f to 522f, 635f to 518f, 643f to 536f, 626f to 551f,
                606f to 561f, 584f to 556f, 571f to 540f
            )
        ),
        ParkArea(
            "Парк Сокольники",
            listOf(
                750f to 165f, 845f to 155f, 885f to 185f, 878f to 235f,
                840f to 265f, 770f to 265f, 735f to 215f
            )
        ),
        ParkArea(
            "ВДНХ",
            listOf(
                610f to 45f, 740f to 32f, 770f to 65f,
                752f to 100f, 665f to 108f, 612f to 85f
            )
        ),
        ParkArea(
            "Парк Победы на Поклонной горе",
            listOf(
                40f to 250f, 115f to 240f, 140f to 280f,
                120f to 320f, 50f to 318f
            )
        ),
        ParkArea(
            "Музей-заповедник «Коломенское»",
            listOf(
                770f to 690f, 840f to 668f, 910f to 670f, 940f to 700f,
                900f to 735f, 810f to 742f, 760f to 720f
            )
        ),
        ParkArea(
            "Нескучный сад",
            listOf(
                350f to 622f, 425f to 618f, 440f to 680f,
                425f to 708f, 372f to 702f, 338f to 662f
            )
        ),
        ParkArea(
            "Екатерининский парк",
            listOf(
                588f to 165f, 650f to 160f, 665f to 190f,
                650f to 220f, 600f to 225f, 575f to 195f
            )
        )
    )

    // ---------------------------------------------------------------------
    // Дороги
    // ---------------------------------------------------------------------

    val roads: List<Road> = listOf(
        // Три кольца
        Road(
            "Бульварное кольцо",
            RoadKind.STREET,
            closedOval(510f, 385f, 80f, 66f)
        ),
        Road(
            "Садовое кольцо",
            RoadKind.ARTERIAL,
            closedOval(500f, 390f, 175f, 150f)
        ),
        Road(
            "Третье транспортное кольцо (ТТК)",
            RoadKind.HIGHWAY,
            closedOval(500f, 395f, 350f, 290f)
        ),

        // Радиальные магистрали
        Road(
            "Тверская улица",
            RoadKind.ARTERIAL,
            listOf(
                525f to 382f, 482f to 346f, 445f to 306f, 410f to 265f,
                376f to 220f, 344f to 170f, 314f to 115f, 288f to 60f, 268f to 10f
            )
        ),
        Road(
            "Ленинградский проспект",
            RoadKind.ARTERIAL,
            listOf(
                518f to 378f, 488f to 334f, 462f to 292f, 436f to 248f,
                412f to 200f, 392f to 150f, 370f to 102f, 345f to 55f, 318f to 10f
            )
        ),
        Road(
            "Дмитровское шоссе",
            RoadKind.ARTERIAL,
            listOf(
                530f to 378f, 538f to 340f, 545f to 295f, 552f to 250f,
                558f to 205f, 566f to 160f, 578f to 112f, 594f to 65f, 610f to 15f
            )
        ),
        Road(
            "Новослободская улица",
            RoadKind.ARTERIAL,
            listOf(
                520f to 382f, 500f to 342f, 488f to 300f, 474f to 255f,
                465f to 210f, 462f to 165f, 468f to 120f, 480f to 75f, 495f to 25f
            )
        ),
        Road(
            "Проспект Мира",
            RoadKind.ARTERIAL,
            listOf(
                525f to 380f, 560f to 350f, 590f to 315f, 630f to 280f, 672f to 238f,
                712f to 192f, 750f to 145f, 790f to 108f, 825f to 65f, 845f to 15f
            )
        ),
        Road(
            "Щёлковское шоссе",
            RoadKind.ARTERIAL,
            listOf(
                540f to 372f, 588f to 350f, 634f to 325f, 682f to 304f, 735f to 294f,
                790f to 290f, 845f to 284f, 898f to 268f, 950f to 244f, 995f to 215f
            )
        ),
        Road(
            "Волгоградский проспект",
            RoadKind.ARTERIAL,
            listOf(
                535f to 392f, 582f to 406f, 628f to 422f, 675f to 433f, 725f to 437f,
                780f to 430f, 835f to 416f, 890f to 403f, 945f to 395f, 1000f to 390f
            )
        ),
        Road(
            "Варшавское шоссе",
            RoadKind.ARTERIAL,
            listOf(
                518f to 392f, 532f to 430f, 545f to 475f, 556f to 520f, 566f to 570f,
                574f to 608f, 584f to 655f, 596f to 700f, 606f to 740f, 612f to 760f
            )
        ),
        Road(
            "Профсоюзная улица",
            RoadKind.ARTERIAL,
            listOf(
                505f to 392f, 478f to 428f, 450f to 466f, 422f to 501f, 394f to 532f,
                366f to 562f, 342f to 594f, 316f to 632f, 294f to 674f, 272f to 720f
            )
        ),
        Road(
            "Ленинский проспект",
            RoadKind.ARTERIAL,
            listOf(
                515f to 394f, 488f to 420f, 456f to 446f, 420f to 474f, 382f to 500f,
                338f to 538f, 290f to 578f, 235f to 618f, 170f to 652f, 80f to 690f
            )
        ),
        Road(
            "Улица Арбат",
            RoadKind.ARTERIAL,
            listOf(
                525f to 388f, 480f to 390f, 440f to 398f, 395f to 406f, 350f to 402f,
                305f to 386f, 255f to 360f, 205f to 338f, 155f to 324f
            )
        ),
        Road(
            "Кутузовский проспект",
            RoadKind.ARTERIAL,
            listOf(
                525f to 395f, 470f to 405f, 415f to 412f, 360f to 416f, 305f to 405f,
                250f to 386f, 195f to 370f, 135f to 360f, 75f to 352f, 15f to 345f
            )
        ),

        // Набережные
        Road(
            "Кремлёвская набережная",
            RoadKind.EMBANKMENT,
            listOf(430f to 566f, 465f to 567f, 500f to 568f, 535f to 573f, 560f to 574f)
        ),
        Road(
            "Софийская набережная",
            RoadKind.EMBANKMENT,
            listOf(438f to 592f, 475f to 593f, 510f to 596f, 550f to 601f, 585f to 598f)
        ),
        Road(
            "Пречистенская набережная",
            RoadKind.EMBANKMENT,
            listOf(
                345f to 468f, 385f to 477f, 412f to 498f, 416f to 520f,
                402f to 542f, 420f to 560f, 452f to 565f
            )
        ),
        Road(
            "Фрунзенская набережная",
            RoadKind.EMBANKMENT,
            listOf(
                226f to 468f, 285f to 495f, 335f to 491f, 382f to 503f,
                412f to 522f, 393f to 550f, 390f to 570f
            )
        ),
        Road(
            "Пушкинская набережная",
            RoadKind.EMBANKMENT,
            listOf(695f to 570f, 738f to 586f, 782f to 617f, 830f to 642f, 878f to 650f)
        ),
        Road(
            "Андреевская набережная",
            RoadKind.EMBANKMENT,
            listOf(225f to 408f, 256f to 443f, 300f to 465f, 345f to 462f, 388f to 472f)
        ),
        Road(
            "Бережковская набережная",
            RoadKind.EMBANKMENT,
            listOf(10f to 416f, 55f to 402f, 112f to 381f, 170f to 378f, 200f to 395f)
        ),
        Road(
            "Дербеневская набережная",
            RoadKind.EMBANKMENT,
            listOf(432f to 613f, 472f to 627f, 528f to 631f, 586f to 625f, 634f to 608f)
        ),

        // Центральные улицы
        Road(
            "Никольская улица",
            RoadKind.STREET,
            listOf(530f to 386f, 558f to 377f, 590f to 363f, 620f to 347f, 648f to 328f, 672f to 305f)
        ),
        Road(
            "Пятницкая улица",
            RoadKind.STREET,
            listOf(526f to 395f, 508f to 435f, 500f to 475f, 498f to 512f, 502f to 538f)
        )
    )

    // ---------------------------------------------------------------------
    // Кварталы (детерминированная генерация по сетке 20×15)
    // ---------------------------------------------------------------------

    private val kremlinExclusion = listOf(
        505f to 365f, 555f to 360f, 590f to 380f,
        585f to 420f, 545f to 430f, 505f to 415f
    )

    val blocks: List<BuildingBlock> = buildBlocks()

    private fun buildBlocks(): List<BuildingBlock> {
        val result = mutableListOf<BuildingBlock>()
        val cols = 20
        val rows = 15
        val cell = 49f
        val origin = 10f
        for (row in 0 until rows) {
            for (col in 0 until cols) {
                val seed = cellSeed(col, row)
                val left = 5f + ((seed ushr 3) % 4).toFloat()
                val top = 5f + ((seed ushr 7) % 4).toFloat()
                val right = 5f + ((seed ushr 11) % 4).toFloat()
                val bottom = 5f + ((seed ushr 15) % 4).toFloat()
                val jitterX = (((seed ushr 19) % 5) - 2).toFloat() * 0.6f
                val jitterY = (((seed ushr 22) % 5) - 2).toFloat() * 0.6f
                val x = origin + col * cell + left + jitterX
                val y = origin + row * cell + top + jitterY
                val w = cell - left - right
                val h = cell - top - bottom
                if (!isBlockAllowed(x, y, w, h)) continue
                val cx = x + w / 2f
                val cy = y + h / 2f
                result.add(
                    BuildingBlock(
                        x = roundToTenth(x.toDouble()).toFloat(),
                        y = roundToTenth(y.toDouble()).toFloat(),
                        w = roundToTenth(w.toDouble()).toFloat(),
                        h = roundToTenth(h.toDouble()).toFloat(),
                        kind = buildingKindFor(cx, cy, seed)
                    )
                )
            }
        }
        return result
    }

    private fun cellSeed(col: Int, row: Int): Int {
        var n = (col * 73856093) xor (row * 19349663) xor 0x5bd1e995
        n = (n xor (n ushr 13)) * 1274126177
        n = n xor (n ushr 16)
        return n and 0x7fffffff
    }

    private fun buildingKindFor(cx: Float, cy: Float, seed: Int): BuildingKind {
        val gardenDistance = hypot((cx.toDouble() - 500.0) / 175.0, (cy.toDouble() - 390.0) / 150.0)
        val ttkDistance = hypot((cx.toDouble() - 500.0) / 350.0, (cy.toDouble() - 395.0) / 290.0)
        return when {
            gardenDistance < 1.0 -> when (seed % 10) {
                in 0..4 -> BuildingKind.COMMERCIAL
                in 5..7 -> BuildingKind.CULTURAL
                else -> BuildingKind.RESIDENTIAL
            }
            cx > 620f && cy > 560f -> when {
                seed % 3 == 0 -> BuildingKind.INDUSTRIAL
                seed % 4 == 0 -> BuildingKind.COMMERCIAL
                else -> BuildingKind.RESIDENTIAL
            }
            cx < 260f && cy > 560f -> {
                if (seed % 4 == 0) BuildingKind.INDUSTRIAL else BuildingKind.RESIDENTIAL
            }
            ttkDistance < 1.0 -> when (seed % 12) {
                in 0..1 -> BuildingKind.INDUSTRIAL
                in 2..4 -> BuildingKind.COMMERCIAL
                5 -> BuildingKind.CULTURAL
                else -> BuildingKind.RESIDENTIAL
            }
            else -> when (seed % 14) {
                0 -> BuildingKind.INDUSTRIAL
                in 1..2 -> BuildingKind.COMMERCIAL
                3 -> BuildingKind.CULTURAL
                else -> BuildingKind.RESIDENTIAL
            }
        }
    }

    private fun isBlockAllowed(x: Float, y: Float, w: Float, h: Float): Boolean {
        val xd = x.toDouble()
        val yd = y.toDouble()
        val wd = w.toDouble()
        val hd = h.toDouble()
        if (xd < 6.0 || yd < 6.0 || xd + wd > MAP_WIDTH.toDouble() - 6.0 || yd + hd > MAP_HEIGHT.toDouble() - 6.0) {
            return false
        }
        for (water in waterBodies) {
            val extra = if (water.name == "Патриаршие пруды" || water.name == "Чистые пруды") 1.0 else 0.0
            val limit = water.width.toDouble() / 2.0 + WATER_BUFFER + extra
            if (rectToPolylineDistance(xd, yd, wd, hd, water.points) < limit) return false
        }
        for (park in parks) {
            if (rectIntersectsPolygon(xd, yd, wd, hd, park.points, PARK_BUFFER)) return false
        }
        if (rectIntersectsPolygon(xd, yd, wd, hd, kremlinExclusion, CENTER_BUFFER)) return false
        for (road in roads) {
            val halfWidth = when (road.kind) {
                RoadKind.HIGHWAY -> 4.0
                RoadKind.ARTERIAL -> 3.0
                RoadKind.STREET -> 2.0
                RoadKind.EMBANKMENT -> 2.0
            }
            if (rectToPolylineDistance(xd, yd, wd, hd, road.points) < halfWidth + ROAD_BUFFER) return false
        }
        return true
    }

    // ---------------------------------------------------------------------
    // Места
    // ---------------------------------------------------------------------

    val places: List<MapPlace> = listOf(
        // Достопримечательности
        MapPlace(
            "red-square", "Красная площадь", PlaceCategory.ATTRACTION, 572f, 379f,
            "Красная площадь, 1", 4.9f,
            "Главная площадь Москвы и России, объект Всемирного наследия ЮНЕСКО.", "23:00"
        ),
        MapPlace(
            "bolshoi-theatre", "Большой театр", PlaceCategory.ATTRACTION, 536f, 350f,
            "Театральная площадь, 1", 4.8f,
            "Один из старейших и крупнейших театров оперы и балета в мире.", "21:00"
        ),
        MapPlace(
            "cathedral-christ-saviour", "Храм Христа Спасителя", PlaceCategory.ATTRACTION, 444f, 522f,
            "ул. Волхонка, 15", 4.8f,
            "Кафедральный собор, воссозданный в 1990-е годы, со смотровыми площадками с видом на Кремль.", "22:00"
        ),
        MapPlace(
            "ostankino-tower", "Останкинская башня", PlaceCategory.ATTRACTION, 786f, 42f,
            "ул. Академика Королёва, 15, корп. 1", 4.7f,
            "Телебашня высотой 540 метров со смотровой площадкой и рестораном.", "22:00"
        ),
        MapPlace(
            "msu", "МГУ имени М. В. Ломоносова", PlaceCategory.ATTRACTION, 232f, 668f,
            "Ленинские горы, 1", 4.8f,
            "Главное здание Московского университета — одна из семи сталинских высоток.", "20:00"
        ),
        MapPlace(
            "old-arbat", "Старый Арбат", PlaceCategory.ATTRACTION, 362f, 409f,
            "ул. Арбат", 4.7f,
            "Пешеходная улица с исторической застройкой, уличными музыкантами и кафе.", "23:00"
        ),
        MapPlace(
            "kotelnicheskaya-tower", "Котельническая высотка", PlaceCategory.ATTRACTION, 686f, 514f,
            "Котельническая набережная, 1/15", 4.6f,
            "Жилой небоскрёб в стиле сталинского ампира у стрелки Москвы-реки и Яузы.", "22:00"
        ),

        // Метро
        MapPlace(
            "metro-okhotny-ryad", "Метро «Охотный Ряд»", PlaceCategory.METRO, 540f, 390f,
            "Манежная площадь, 1", 4.4f,
            "Станция Сокольнической линии в двух шагах от Красной площади.", "01:00"
        ),
        MapPlace(
            "metro-biblioteka-lenina", "Метро «Библиотека имени Ленина»", PlaceCategory.METRO, 480f, 404f,
            "Моховая улица, 4", 4.3f,
            "Одна из старейших станций московского метро, открыта в 1935 году.", "01:00"
        ),
        MapPlace(
            "metro-arbatskaya", "Метро «Арбатская»", PlaceCategory.METRO, 432f, 388f,
            "Площадь Арбатские Ворота", 4.4f,
            "Станция Арбатско-Покровской линии, открыта в 1953 году.", "01:00"
        ),
        MapPlace(
            "metro-park-kultury", "Метро «Парк культуры»", PlaceCategory.METRO, 342f, 456f,
            "Зубовский бульвар, 1", 4.4f,
            "Станция на Садовом кольце у Крымского моста и Парка Горького.", "01:00"
        ),
        MapPlace(
            "metro-komsomolskaya", "Метро «Комсомольская»", PlaceCategory.METRO, 642f, 306f,
            "Комсомольская площадь, 2", 4.5f,
            "Узел у трёх вокзалов на Садовом кольце.", "01:00"
        ),
        MapPlace(
            "metro-vdnh", "Метро «ВДНХ»", PlaceCategory.METRO, 626f, 116f,
            "проспект Мира, 120", 4.5f,
            "Станция Калужско-Рижской линии у главного входа на ВДНХ.", "01:00"
        ),

        // Музеи
        MapPlace(
            "state-history-museum", "Государственный исторический музей", PlaceCategory.MUSEUM, 553f, 369f,
            "Красная площадь, 1", 4.8f,
            "Крупнейший национальный исторический музей России в здании в стиле неорусского стиля.", "21:00"
        ),
        MapPlace(
            "tretyakov-gallery", "Третьяковская галерея", PlaceCategory.MUSEUM, 492f, 553f,
            "Лаврушинский переулок, 10", 4.9f,
            "Собрание русского изобразительного искусства XI — начала XX века.", "21:00"
        ),
        MapPlace(
            "pushkin-museum", "ГМИИ имени А. С. Пушкина", PlaceCategory.MUSEUM, 462f, 462f,
            "ул. Волхонка, 12", 4.8f,
            "Музей изобразительных искусств с коллекцией европейского искусства и слепков античности.", "21:00"
        ),
        MapPlace(
            "space-museum", "Музей космонавтики", PlaceCategory.MUSEUM, 678f, 123f,
            "проспект Мира, 111", 4.8f,
            "Экспозиция об истории космонавтики и ракетной техники у монумента «Покорителям космоса».", "21:00"
        ),

        // Кафе и рестораны
        MapPlace(
            "cafe-pushkin", "Кафе «Пушкинъ»", PlaceCategory.CAFE, 472f, 344f,
            "Тверской бульвар, 26А", 4.7f,
            "Легендарное кафе-кондитерская в стиле русской усадьбы.", "24:00"
        ),
        MapPlace(
            "restaurant-turandot", "Ресторан «Турандот»", PlaceCategory.CAFE, 448f, 337f,
            "Тверской бульвар, 26А, стр. 2", 4.6f,
            "Ресторан авторской кухни с интерьерами в духе XVIII века.", "24:00"
        ),
        MapPlace(
            "coffee-patriarch", "Кофейня «Кофемания» на Патриарших", PlaceCategory.CAFE, 438f, 286f,
            "ул. Малая Бронная, 4", 4.6f,
            "Городское кафе с завтраками и собственной обжаркой кофе.", "23:00"
        ),
        MapPlace(
            "cafe-varenichnaya-arbat", "Кафе «Вареничная №1» на Арбате", PlaceCategory.CAFE, 378f, 417f,
            "ул. Арбат, 29", 4.5f,
            "Домашняя русская кухня: вареники, пельмени и сырники.", "22:00"
        ),
        MapPlace(
            "foodmall-depo-lesnaya", "Фудмолл «Депо Лесная»", PlaceCategory.CAFE, 420f, 248f,
            "ул. Лесная, 20, стр. 3", 4.6f,
            "Гастрономический квартал в здании бывшего трамвайного депо.", "23:00"
        ),
        MapPlace(
            "restaurant-sky-lounge", "Ресторан «Sky Lounge»", PlaceCategory.CAFE, 270f, 648f,
            "Ленинские горы, 1, стр. 12", 4.5f,
            "Панорамный ресторан на 22-м этаже с видом на Москву.", "23:00"
        ),

        // Парки
        MapPlace(
            "gorky-park", "Парк Горького", PlaceCategory.PARK, 500f, 682f,
            "Крымский Вал, 9", 4.8f,
            "Центральный парк культуры и отдыха с набережной, спортивными площадками и прокатом.", "23:00"
        ),
        MapPlace(
            "zaryadye-park", "Парк «Зарядье»", PlaceCategory.PARK, 604f, 541f,
            "ул. Варварка, 6, стр. 1", 4.8f,
            "Современный ландшафтный парк у Кремля со смотровой площадкой «Парящий мост».", "22:00"
        ),
        MapPlace(
            "sokolniki-park", "Парк «Сокольники»", PlaceCategory.PARK, 800f, 212f,
            "Сокольнический Вал, 1, стр. 1", 4.7f,
            "Большой лесопарк с аллеями, прудами и фестивальной площадкой.", "22:00"
        ),
        MapPlace(
            "vdnh-park", "ВДНХ", PlaceCategory.PARK, 690f, 70f,
            "проспект Мира, 119", 4.8f,
            "Выставка достижений народного хозяйства: павильоны, фонтаны и прогулочные аллеи.", "23:00"
        ),
        MapPlace(
            "victory-park", "Парк Победы на Поклонной горе", PlaceCategory.PARK, 88f, 286f,
            "Площадь Победы, 3", 4.8f,
            "Мемориальный комплекс с музеем, монументами и фонтанами.", "22:00"
        ),
        MapPlace(
            "kolomenskoye-park", "Музей-заповедник «Коломенское»", PlaceCategory.PARK, 860f, 704f,
            "проспект Андропова, 39, стр. 69", 4.8f,
            "Историческая усадьба с церковью Вознесения и видом на Москву-реку.", "20:00"
        ),

        // Торговые центры
        MapPlace(
            "gum", "ГУМ", PlaceCategory.SHOP, 584f, 391f,
            "Красная площадь, 3", 4.7f,
            "Легендарный торговый дом с галереями, бутиками и историческим оформлением.", "22:00"
        ),
        MapPlace(
            "tsum", "ЦУМ", PlaceCategory.SHOP, 556f, 338f,
            "ул. Петровка, 2", 4.6f,
            "Универмаг в центре Москвы, известный с 1908 года.", "22:00"
        ),
        MapPlace(
            "aviapark", "ТЦ «Авиапарк»", PlaceCategory.SHOP, 540f, 145f,
            "Ходынский бульвар, 4", 4.6f,
            "Один из крупнейших торгово-развлекательных центров Москвы с аквариумом.", "22:00"
        ),
        MapPlace(
            "metropolis-mall", "ТРЦ «Метрополис»", PlaceCategory.SHOP, 432f, 188f,
            "Ленинградское шоссе, 16А, стр. 4", 4.5f,
            "Крупный торгово-развлекательный центр на севере Москвы.", "23:00"
        ),

        // Вокзалы
        MapPlace(
            "leningradsky-station", "Ленинградский вокзал", PlaceCategory.STATION, 624f, 286f,
            "Комсомольская площадь, 3", 4.5f,
            "Один из трёх вокзалов Комсомольской площади, поезда северо-западного направления.", "23:59"
        ),
        MapPlace(
            "kazansky-station", "Казанский вокзал", PlaceCategory.STATION, 657f, 293f,
            "Комсомольская площадь, 2", 4.6f,
            "Вокзал в стиле неорусского модерна, поезда восточного и юго-восточного направлений.", "23:59"
        ),
        MapPlace(
            "kievsky-station", "Киевский вокзал", PlaceCategory.STATION, 165f, 366f,
            "Киевская площадь, 1", 4.4f,
            "Вокзал на берегу Москвы-реки, поезда юго-западного направления.", "23:59"
        ),

        // Аптеки
        MapPlace(
            "pharmacy-366-tverskaya", "Аптека «36,6» на Тверской", PlaceCategory.PHARMACY, 492f, 350f,
            "ул. Тверская, 18, стр. 1", 4.3f,
            "Круглосуточная аптека в центре Москвы.", "24:00"
        ),
        MapPlace(
            "pharmacy-rigla-varshavskoe", "Аптека «Ригла» на Варшавском", PlaceCategory.PHARMACY, 606f, 668f,
            "Варшавское шоссе, 34", 4.2f,
            "Аптека с товарами для здоровья, косметикой и витаминами.", "22:00"
        )
    )

    // ---------------------------------------------------------------------
    // Поиск и справочники
    // ---------------------------------------------------------------------

    private val placesById: Map<String, MapPlace> = places.associateBy { it.id }

    private val routeCache: MutableMap<String, NavRoute> = mutableMapOf()
    private val routeIdsByPair: MutableMap<String, List<String>> = mutableMapOf()

    fun placeById(id: String): MapPlace? = placesById[id]

    fun placesByCategory(cat: PlaceCategory?): List<MapPlace> =
        if (cat == null) places else places.filter { it.category == cat }

    fun searchPlaces(query: String): List<MapPlace> {
        val terms = normalize(query).split(' ').filter { it.isNotEmpty() }
        if (terms.isEmpty()) return emptyList()
        return places.filter { place ->
            val haystack = normalize(
                "${place.name} ${place.category.label} ${place.address} ${place.description}"
            )
            terms.all { haystack.contains(it) }
        }
    }

    private fun normalize(text: String): String =
        text.trim().lowercase().replace('ё', 'е')

    // ---------------------------------------------------------------------
    // Маршруты
    // ---------------------------------------------------------------------

    /**
     * Строит 2–3 варианта маршрута: быстрый автомобильный, альтернативный
     * автомобильный и общественный транспорт. Для коротких поездок
     * (2.0–3.2 км по прямой) вместо альтернативного авто предлагается пеший маршрут.
     */
    fun routes(fromPlaceId: String, toPlaceId: String): List<NavRoute> {
        val from = placeById(fromPlaceId) ?: return emptyList()
        val to = placeById(toPlaceId) ?: return emptyList()
        if (from.id == to.id) return emptyList()

        val pairKey = "${from.id}->${to.id}"
        val cachedIds = routeIdsByPair[pairKey]
        if (cachedIds != null) {
            val cached = cachedIds.mapNotNull { routeCache[it] }
            if (cached.size == cachedIds.size) return cached
        }

        val directMeters = pointDistance(from.x, from.y, to.x, to.y) * METERS_PER_UNIT
        val directKm = directMeters / 1000.0
        val built = mutableListOf<NavRoute>()
        built.add(buildCarRoute(from, to, directMeters, alternative = false))
        if (directKm in 2.0..3.2) {
            built.add(buildTransitRoute(from, to, directMeters))
            built.add(buildWalkRoute(from, to, directMeters))
        } else {
            built.add(buildCarRoute(from, to, directMeters, alternative = true))
            built.add(buildTransitRoute(from, to, directMeters))
        }
        val ids = built.map { route ->
            routeCache[route.id] = route
            route.id
        }
        routeIdsByPair[pairKey] = ids
        return built
    }

    /**
     * Возвращает маршрут из кэша. Если маршрут ещё не строился в этой сессии,
     * но его id корректен, маршруты для пары восстанавливаются и кэшируются.
     */
    fun navRouteById(id: String): NavRoute? {
        routeCache[id]?.let { return it }
        for (place in places) {
            for (prefix in routeIdPrefixes) {
                val expectedPrefix = "$prefix-${place.id}-to-"
                if (id.startsWith(expectedPrefix)) {
                    val toId = id.removePrefix(expectedPrefix)
                    if (placeById(toId) != null) {
                        routes(place.id, toId)
                        return routeCache[id]
                    }
                }
            }
        }
        return null
    }

    private val routeIdPrefixes = listOf("car-fast", "car-alt", "transit", "walk")

    private fun buildCarRoute(from: MapPlace, to: MapPlace, directMeters: Double, alternative: Boolean): NavRoute {
        val variant = if (alternative) 1 else 0
        val seed = routeSeed(from.id, to.id, variant)
        val targetMeters = if (alternative) {
            max(2400.0, directMeters * 1.28 + 300.0)
        } else {
            max(2050.0, directMeters * 1.16 + 150.0)
        }.coerceAtMost(MAX_ROUTE_METERS)

        val pattern = if (alternative) {
            doubleArrayOf(1.0, -0.74, 0.62)
        } else {
            doubleArrayOf(1.0, -0.32, 0.52)
        }
        val fit = fitRouteCurve(from, to, seed, pattern, if (alternative) 13 else 12, targetMeters)
        val km = roundKm(fit.actualMeters)
        val totalMeters = (km * 1000.0).roundToInt()
        val legCount = when {
            km < 3.0 -> 4
            km < 7.0 -> if (alternative) 6 else 5
            else -> if (alternative) 7 else 6
        }
        val targetSpeed = if (alternative) 31.0 - (seed % 4) else 39.0 - (seed % 5)
        val minutes = carDurationMinutes(km, targetSpeed, legCount)
        val averageSpeed = km / (minutes.toDouble() / 60.0)
        val traffic = when {
            averageSpeed >= 34.0 -> "Свободно"
            averageSpeed >= 28.0 -> "Небольшая загрузка"
            else -> "Плотное движение"
        }
        val steps = buildCarSteps(from, to, fit.points, totalMeters, minutes, legCount, alternative)
        val idPrefix = if (alternative) "car-alt" else "car-fast"
        return NavRoute(
            id = "$idPrefix-${from.id}-to-${to.id}",
            title = if (alternative) "Альтернативный маршрут" else "Быстрый маршрут",
            transport = NavTransport.CAR,
            points = fit.points,
            distanceKm = km,
            durationMinutes = minutes,
            steps = steps,
            traffic = traffic,
            isRecommended = !alternative
        )
    }

    private fun buildWalkRoute(from: MapPlace, to: MapPlace, directMeters: Double): NavRoute {
        val seed = routeSeed(from.id, to.id, 3)
        val targetMeters = max(2000.0, directMeters * 1.10).coerceAtMost(3600.0)
        val fit = fitRouteCurve(
            from, to, seed,
            doubleArrayOf(0.6, -0.68, 0.5),
            11,
            targetMeters
        )
        val km = roundKm(fit.actualMeters)
        val totalMeters = (km * 1000.0).roundToInt()
        val speedKmh = 4.4 + (seed % 5) * 0.1
        val minutes = max(1, (km / speedKmh * 60.0).roundToInt())
        val legCount = 5
        val steps = buildWalkSteps(from, to, fit.points, totalMeters, minutes, legCount)
        return NavRoute(
            id = "walk-${from.id}-to-${to.id}",
            title = "Пешком",
            transport = NavTransport.WALK,
            points = fit.points,
            distanceKm = km,
            durationMinutes = minutes,
            steps = steps,
            traffic = "Свободно",
            isRecommended = false
        )
    }

    private fun buildTransitRoute(from: MapPlace, to: MapPlace, directMeters: Double): NavRoute {
        val seed = routeSeed(from.id, to.id, 2)
        val targetMeters = max(2200.0, directMeters * 1.22 + 350.0).coerceAtMost(MAX_ROUTE_METERS)
        val fit = fitRouteCurve(
            from, to, seed,
            doubleArrayOf(0.72, 0.38, -0.5),
            12,
            targetMeters
        )
        val km = roundKm(fit.actualMeters)
        val totalMeters = (km * 1000.0).roundToInt()
        val totalMinutes = transitDurationMinutes(km, 26.0 - (seed % 4))
        val plan = selectTransitPlan(from, to, seed)

        val walkToMetro = (pointDistance(from.x, from.y, plan.entry.x, plan.entry.y) * METERS_PER_UNIT * 1.25)
            .roundToInt().coerceIn(180, 520)
        val walkFromMetro = (pointDistance(to.x, to.y, plan.exit.x, plan.exit.y) * METERS_PER_UNIT * 1.25)
            .roundToInt().coerceIn(180, 520)
        val fixedMeters = 100 + 250 + 100
        val rideTotal = (totalMeters - walkToMetro - walkFromMetro - fixedMeters).coerceAtLeast(300)
        val firstRideShare = 0.42 + ((seed ushr 5) and 7) * 0.01
        val firstRide = (rideTotal * firstRideShare).roundToInt().coerceIn(150, rideTotal - 150)
        val secondRide = rideTotal - firstRide

        val ride1Meters = 100 + firstRide
        val ride2Meters = secondRide
        val weights = listOf(
            walkToMetro.toDouble(),
            ride1Meters.toDouble(),
            400.0,
            ride2Meters.toDouble(),
            100.0,
            walkFromMetro.toDouble()
        )
        val extraMinutes = allocateCounts(totalMinutes - 6, weights, minEach = 0)
        val stepMinutes = extraMinutes.map { it + 1 }

        val sameStation = plan.hubEntry == plan.hubExit
        val transferInstruction = if (sameStation) {
            "Пересадка на станции «${plan.hubEntry}» на ${lineTo(plan.exitLine.name)}"
        } else {
            "Пересадка на ${lineTo(plan.exitLine.name)}: со станции «${plan.hubEntry}» на станцию «${plan.hubExit}»"
        }
        val transferDetail = if (sameStation) {
            "Переход между линиями по указателям"
        } else {
            "Переход между станциями по указателям"
        }

        val steps = listOf(
            RouteStep(
                instruction = "Пешком до станции метро «${plan.entry.name}»",
                distanceMeters = walkToMetro,
                durationMinutes = stepMinutes[0],
                icon = StepIcon.START,
                detail = "Пешая часть · ${formatKm(walkToMetro / 1000.0)}"
            ),
            RouteStep(
                instruction = "Войдите в метро «${plan.entry.name}» и поезжайте по ${lineBy(plan.entryLine.name)} до станции «${plan.hubEntry}»",
                distanceMeters = ride1Meters,
                durationMinutes = stepMinutes[1],
                icon = StepIcon.METRO,
                detail = "Вход в метро и посадка на ${lineTo(plan.entryLine.name)}"
            ),
            RouteStep(
                instruction = transferInstruction,
                distanceMeters = 250,
                durationMinutes = stepMinutes[2],
                icon = StepIcon.TRANSFER,
                detail = transferDetail
            ),
            RouteStep(
                instruction = "Поездка по ${lineBy(plan.exitLine.name)} до станции «${plan.exit.name}»",
                distanceMeters = ride2Meters,
                durationMinutes = stepMinutes[3],
                icon = StepIcon.METRO,
                detail = "Линия: ${plan.exitLine.name}"
            ),
            RouteStep(
                instruction = "Выход из метро «${plan.exit.name}»",
                distanceMeters = 100,
                durationMinutes = stepMinutes[4],
                icon = StepIcon.METRO,
                detail = "Выход в город"
            ),
            RouteStep(
                instruction = "Пешком до пункта назначения",
                distanceMeters = walkFromMetro,
                durationMinutes = stepMinutes[5],
                icon = StepIcon.STRAIGHT,
                detail = "${to.name} · ${formatKm(walkFromMetro / 1000.0)}"
            ),
            RouteStep(
                instruction = "Прибытие: ${to.name}",
                distanceMeters = 0,
                durationMinutes = 0,
                icon = StepIcon.ARRIVE,
                detail = to.address
            )
        )

        return NavRoute(
            id = "transit-${from.id}-to-${to.id}",
            title = "На общественном транспорте",
            transport = NavTransport.TRANSIT,
            points = fit.points,
            distanceKm = km,
            durationMinutes = totalMinutes,
            steps = steps,
            traffic = "По расписанию",
            isRecommended = false
        )
    }

    private fun buildCarSteps(
        from: MapPlace,
        to: MapPlace,
        points: List<Pair<Float, Float>>,
        totalMeters: Int,
        totalMinutes: Int,
        legCount: Int,
        alternative: Boolean
    ): List<RouteStep> {
        val legRanges = splitLegs(points.size, legCount)
        val legLengths = legRanges.map { range ->
            var length = 0.0
            for (segment in range.first until range.last) {
                val a = points[segment]
                val b = points[segment + 1]
                length += pointDistance(a.first, a.second, b.first, b.second)
            }
            length
        }
        val weights = legLengths.map { if (it > 0.0) it else 1.0 }
        val legMeters = allocateCounts(totalMeters, weights, minEach = 0)
        val legMinutes = allocateCounts(totalMinutes, weights, minEach = 1)

        val roadByLeg = ArrayList<String>(legCount)
        for (leg in 0 until legCount) {
            val range = legRanges[leg]
            val middle = points[(range.first + range.last) / 2]
            val previous = if (leg == 0) null else roadByLeg[leg - 1]
            roadByLeg.add(nearestRoadName(middle.first, middle.second, previous))
        }

        val steps = ArrayList<RouteStep>(legCount + 1)
        steps.add(
            RouteStep(
                instruction = "Начните движение: ${from.name}",
                distanceMeters = legMeters[0],
                durationMinutes = legMinutes[0],
                icon = StepIcon.START,
                detail = if (alternative) "Альтернативный маршрут · выезд на ${roadByLeg[0]}" else "Выезд на ${roadByLeg[0]}"
            )
        )
        for (leg in 1 until legCount) {
            val icon = turnIcon(chordTurnDegrees(points, legRanges[leg - 1], legRanges[leg]))
            steps.add(
                RouteStep(
                    instruction = "${maneuverText(icon)} · ${roadByLeg[leg]}",
                    distanceMeters = legMeters[leg],
                    durationMinutes = legMinutes[leg],
                    icon = icon
                )
            )
        }
        steps.add(
            RouteStep(
                instruction = "Прибытие: ${to.name}",
                distanceMeters = 0,
                durationMinutes = 0,
                icon = StepIcon.ARRIVE,
                detail = to.address
            )
        )
        return steps
    }

    private fun buildWalkSteps(
        from: MapPlace,
        to: MapPlace,
        points: List<Pair<Float, Float>>,
        totalMeters: Int,
        totalMinutes: Int,
        legCount: Int
    ): List<RouteStep> {
        val legRanges = splitLegs(points.size, legCount)
        val legLengths = legRanges.map { range ->
            var length = 0.0
            for (segment in range.first until range.last) {
                val a = points[segment]
                val b = points[segment + 1]
                length += pointDistance(a.first, a.second, b.first, b.second)
            }
            length
        }
        val weights = legLengths.map { if (it > 0.0) it else 1.0 }
        val legMeters = allocateCounts(totalMeters, weights, minEach = 0)
        val legMinutes = allocateCounts(totalMinutes, weights, minEach = 1)

        val roadByLeg = ArrayList<String>(legCount)
        for (leg in 0 until legCount) {
            val range = legRanges[leg]
            val middle = points[(range.first + range.last) / 2]
            val previous = if (leg == 0) null else roadByLeg[leg - 1]
            roadByLeg.add(nearestRoadName(middle.first, middle.second, previous))
        }

        val steps = ArrayList<RouteStep>(legCount + 1)
        steps.add(
            RouteStep(
                instruction = "Начните прогулку: ${from.name}",
                distanceMeters = legMeters[0],
                durationMinutes = legMinutes[0],
                icon = StepIcon.START,
                detail = "Пеший маршрут · ${roadByLeg[0]}"
            )
        )
        for (leg in 1 until legCount) {
            val icon = turnIcon(chordTurnDegrees(points, legRanges[leg - 1], legRanges[leg]))
            steps.add(
                RouteStep(
                    instruction = "${maneuverText(icon, straightText = "Идите прямо")} · ${roadByLeg[leg]}",
                    distanceMeters = legMeters[leg],
                    durationMinutes = legMinutes[leg],
                    icon = icon
                )
            )
        }
        steps.add(
            RouteStep(
                instruction = "Прибытие: ${to.name}",
                distanceMeters = 0,
                durationMinutes = 0,
                icon = StepIcon.ARRIVE,
                detail = to.address
            )
        )
        return steps
    }

    private fun splitLegs(pointCount: Int, legCount: Int): List<IntRange> {
        val segmentCount = pointCount - 1
        val base = segmentCount / legCount
        val extra = segmentCount % legCount
        val ranges = ArrayList<IntRange>(legCount)
        var index = 0
        for (leg in 0 until legCount) {
            val size = base + if (leg < extra) 1 else 0
            ranges.add(index..(index + size))
            index += size
        }
        return ranges
    }

    private fun chordTurnDegrees(
        points: List<Pair<Float, Float>>,
        previous: IntRange,
        current: IntRange
    ): Double {
        val a = points[previous.first]
        val b = points[previous.last]
        val c = points[current.first]
        val d = points[current.last]
        val v1x = (b.first - a.first).toDouble()
        val v1y = (b.second - a.second).toDouble()
        val v2x = (d.first - c.first).toDouble()
        val v2y = (d.second - c.second).toDouble()
        val cross = v1x * v2y - v1y * v2x
        val dot = v1x * v2x + v1y * v2y
        return atan2(cross, dot) * 180.0 / PI
    }

    private fun turnIcon(angleDegrees: Double): StepIcon {
        val magnitude = abs(angleDegrees)
        return when {
            magnitude < 16.0 -> StepIcon.STRAIGHT
            magnitude < 40.0 -> if (angleDegrees > 0.0) StepIcon.SLIGHT_RIGHT else StepIcon.SLIGHT_LEFT
            magnitude < 155.0 -> if (angleDegrees > 0.0) StepIcon.RIGHT else StepIcon.LEFT
            else -> StepIcon.U_TURN
        }
    }

    private fun maneuverText(icon: StepIcon, straightText: String = "Двигайтесь прямо"): String = when (icon) {
        StepIcon.LEFT -> "Поверните налево"
        StepIcon.RIGHT -> "Поверните направо"
        StepIcon.SLIGHT_LEFT -> "Плавный поворот налево"
        StepIcon.SLIGHT_RIGHT -> "Плавный поворот направо"
        StepIcon.U_TURN -> "Развернитесь"
        else -> straightText
    }

    private fun carDurationMinutes(km: Double, targetSpeedKmh: Double, minimumMinutes: Int): Int {
        val raw = (km / targetSpeedKmh * 60.0).roundToInt()
        val fastest = ceil(km / 45.0 * 60.0).toInt()
        val slowest = floor(km / 25.0 * 60.0).toInt()
        val lower = maxOf(minimumMinutes, fastest, 1)
        val upper = maxOf(lower, slowest)
        return raw.coerceIn(lower, upper)
    }

    private fun transitDurationMinutes(km: Double, targetSpeedKmh: Double): Int {
        val raw = (km / targetSpeedKmh * 60.0).roundToInt()
        val fastestAllowed = maxOf(6, ceil(km / 30.0 * 60.0).toInt())
        val slowestAllowed = maxOf(fastestAllowed, floor(km / 18.0 * 60.0).toInt())
        return raw.coerceIn(fastestAllowed, slowestAllowed)
    }

    private fun roundKm(meters: Double): Double {
        val tenths = (meters / 100.0).roundToInt()
        return (tenths / 10.0).coerceIn(2.0, 15.0)
    }

    private fun allocateCounts(total: Int, weights: List<Double>, minEach: Int): List<Int> {
        val count = weights.size
        if (count == 0) return emptyList()
        val safeTotal = total.coerceAtLeast(0)
        if (safeTotal < count * minEach) return allocateCounts(safeTotal, weights, 0)
        val extra = safeTotal - count * minEach
        val weightSum = weights.sum().let { if (it > 0.0) it else 1.0 }
        val raw = DoubleArray(count) { index ->
            extra * (if (weights[index] > 0.0) weights[index] else 0.0) / weightSum
        }
        val values = IntArray(count) { minEach }
        var used = 0
        for (index in 0 until count) {
            val whole = raw[index].toInt()
            values[index] += whole
            used += whole
        }
        var remaining = extra - used
        val order = (0 until count).sortedWith(
            compareByDescending<Int> { raw[it] - raw[it].toInt() }.thenBy { it }
        )
        var orderIndex = 0
        while (remaining > 0) {
            values[order[orderIndex % count]] += 1
            orderIndex += 1
            remaining -= 1
        }
        return values.toList()
    }

    // ---------------------------------------------------------------------
    // Кривая маршрута и метро
    // ---------------------------------------------------------------------

    private data class CurveFit(val points: List<Pair<Float, Float>>, val actualMeters: Double)

    private data class MetroStop(val name: String, val x: Float, val y: Float)

    private data class MetroLine(val id: String, val name: String, val stops: List<MetroStop>)

    private data class TransitPlan(
        val entryLine: MetroLine,
        val exitLine: MetroLine,
        val entry: MetroStop,
        val exit: MetroStop,
        val hubEntry: String,
        val hubExit: String
    )

    private data class TransferLink(
        val stationOnLowerId: String,
        val stationOnHigherId: String
    )

    private val metroLines: List<MetroLine> = listOf(
        MetroLine(
            "L1", "Сокольническая линия",
            listOf(
                MetroStop("Библиотека имени Ленина", 480f, 404f),
                MetroStop("Охотный Ряд", 540f, 390f),
                MetroStop("Лубянка", 575f, 365f),
                MetroStop("Чистые пруды", 610f, 330f),
                MetroStop("Комсомольская", 642f, 305f),
                MetroStop("Парк культуры", 342f, 456f),
                MetroStop("Университет", 250f, 624f),
                MetroStop("Сокольники", 735f, 235f)
            )
        ),
        MetroLine(
            "L2", "Замоскворецкая линия",
            listOf(
                MetroStop("Тверская", 505f, 338f),
                MetroStop("Театральная", 548f, 362f),
                MetroStop("Новокузнецкая", 522f, 510f),
                MetroStop("Павелецкая", 508f, 560f),
                MetroStop("Автозаводская", 622f, 650f),
                MetroStop("Коломенская", 810f, 662f)
            )
        ),
        MetroLine(
            "L3", "Арбатско-Покровская линия",
            listOf(
                MetroStop("Парк Победы", 112f, 302f),
                MetroStop("Киевская", 170f, 360f),
                MetroStop("Арбатская", 432f, 388f),
                MetroStop("Площадь Революции", 552f, 378f),
                MetroStop("Курская", 660f, 370f)
            )
        ),
        MetroLine(
            "L5", "Кольцевая линия",
            listOf(
                MetroStop("Киевская", 170f, 360f),
                MetroStop("Парк культуры", 342f, 456f),
                MetroStop("Павелецкая", 508f, 560f),
                MetroStop("Таганская", 650f, 464f),
                MetroStop("Курская", 660f, 370f),
                MetroStop("Комсомольская", 642f, 305f)
            )
        ),
        MetroLine(
            "L6", "Калужско-Рижская линия",
            listOf(
                MetroStop("ВДНХ", 626f, 116f),
                MetroStop("Проспект Мира", 612f, 290f),
                MetroStop("Сухаревская", 562f, 306f),
                MetroStop("Тургеневская", 610f, 332f),
                MetroStop("Китай-город", 588f, 428f),
                MetroStop("Третьяковская", 498f, 552f),
                MetroStop("Октябрьская", 416f, 532f)
            )
        ),
        MetroLine(
            "L7", "Таганско-Краснопресненская линия",
            listOf(
                MetroStop("Октябрьское Поле", 300f, 230f),
                MetroStop("Баррикадная", 438f, 302f),
                MetroStop("Пушкинская", 498f, 342f),
                MetroStop("Кузнецкий Мост", 575f, 365f),
                MetroStop("Китай-город", 588f, 428f),
                MetroStop("Таганская", 650f, 464f),
                MetroStop("Выхино", 930f, 400f)
            )
        )
    )

    /**
     * Пересадки между линиями. Ключ — два id линий в алфавитном порядке;
     * stationOnLowerId относится к линии с меньшим id, stationOnHigherId — с большим.
     * Для пар без прямой пересадки в реальном метро указан условный переход
     * между существующими станциями этих линий.
     */
    private val transferLinks: Map<String, TransferLink> = mapOf(
        "L1-L2" to TransferLink("Охотный Ряд", "Театральная"),
        "L1-L3" to TransferLink("Библиотека имени Ленина", "Арбатская"),
        "L1-L5" to TransferLink("Комсомольская", "Комсомольская"),
        "L1-L6" to TransferLink("Чистые пруды", "Тургеневская"),
        "L1-L7" to TransferLink("Лубянка", "Кузнецкий Мост"),
        "L2-L3" to TransferLink("Театральная", "Площадь Революции"),
        "L2-L5" to TransferLink("Павелецкая", "Павелецкая"),
        "L2-L6" to TransferLink("Новокузнецкая", "Третьяковская"),
        "L2-L7" to TransferLink("Тверская", "Пушкинская"),
        "L3-L5" to TransferLink("Курская", "Курская"),
        "L3-L6" to TransferLink("Курская", "Китай-город"),
        "L3-L7" to TransferLink("Курская", "Таганская"),
        "L5-L6" to TransferLink("Проспект Мира", "Проспект Мира"),
        "L5-L7" to TransferLink("Таганская", "Таганская"),
        "L6-L7" to TransferLink("Китай-город", "Китай-город")
    )

    private fun selectTransitPlan(from: MapPlace, to: MapPlace, seed: Int): TransitPlan {
        var best: TransitPlan? = null
        var bestCost = Double.MAX_VALUE
        for (i in metroLines.indices) {
            for (j in metroLines.indices) {
                if (i == j) continue
                val entryLine = metroLines[i]
                val exitLine = metroLines[j]
                val key = hubKey(entryLine.id, exitLine.id)
                val link = transferLinks[key] ?: continue
                val entry = nearestStop(entryLine, from.x, from.y)
                val exit = nearestStop(exitLine, to.x, to.y)
                val approach = pointDistance(from.x, from.y, entry.x, entry.y)
                val leave = pointDistance(to.x, to.y, exit.x, exit.y)
                val tieBreak = ((seed + i * 13 + j * 7) % 5) * 0.4
                val entryIsLower = entryLine.id <= exitLine.id
                val hubEntry = if (entryIsLower) link.stationOnLowerId else link.stationOnHigherId
                val hubExit = if (entryIsLower) link.stationOnHigherId else link.stationOnLowerId
                // Избегаем «нулевых» перегонов, когда посадка или выход совпадают со станцией пересадки.
                var zeroHopPenalty = 0.0
                if (entry.name == hubEntry) zeroHopPenalty += 60.0
                if (exit.name == hubExit) zeroHopPenalty += 60.0
                val cost = approach + leave + 18.0 + tieBreak + zeroHopPenalty
                if (cost < bestCost) {
                    bestCost = cost
                    best = TransitPlan(entryLine, exitLine, entry, exit, hubEntry, hubExit)
                }
            }
        }
        return best ?: error("Metro network is not configured")
    }

    /** Название линии в дательном падеже: «по Сокольнической линии». */
    private fun lineBy(line: String): String {
        val stem = line.removeSuffix("ая линия")
        return if (stem != line) stem + "ой линии" else line
    }

    /** Название линии в винительном падеже: «на Сокольническую линию». */
    private fun lineTo(line: String): String {
        val stem = line.removeSuffix("ая линия")
        return if (stem != line) stem + "ую линию" else line
    }

    private fun nearestStop(line: MetroLine, x: Float, y: Float): MetroStop {
        var best = line.stops.first()
        var bestDistance = Double.MAX_VALUE
        for (stop in line.stops) {
            val distance = pointDistance(x, y, stop.x, stop.y)
            if (distance < bestDistance) {
                bestDistance = distance
                best = stop
            }
        }
        return best
    }

    private fun hubKey(first: String, second: String): String =
        if (first <= second) "$first-$second" else "$second-$first"

    private fun routeSeed(fromId: String, toId: String, variant: Int): Int =
        fnv1a("$fromId->$toId:$variant")

    private fun fnv1a(text: String): Int {
        var hash = -2128831035 // 0x811c9dc5
        for (character in text) {
            hash = hash xor character.code
            hash *= 16777619
        }
        return hash and 0x7fffffff
    }

    private fun fitRouteCurve(
        from: MapPlace,
        to: MapPlace,
        seed: Int,
        pattern: DoubleArray,
        pointCount: Int,
        targetMeters: Double
    ): CurveFit {
        val ax = from.x.toDouble()
        val ay = from.y.toDouble()
        val bx = to.x.toDouble()
        val by = to.y.toDouble()
        val dx = bx - ax
        val dy = by - ay
        val straight = hypot(dx, dy).coerceAtLeast(1e-6)
        val ux = dx / straight
        val uy = dy / straight
        val nx = -uy
        val ny = ux
        val sign = if ((seed and 1) == 0) 1.0 else -1.0
        val jitter = (seed ushr 3) and 15
        val fractions = doubleArrayOf(
            0.22 + ((jitter % 5) - 2) * 0.012,
            0.48 + (((jitter shr 2) % 5) - 2) * 0.012,
            0.74 + (((jitter shr 4) % 3) - 1) * 0.012
        )
        val anchorX = DoubleArray(5)
        val anchorY = DoubleArray(5)

        fun build(amplitude: Double): List<Pair<Float, Float>> {
            anchorX[0] = ax
            anchorY[0] = ay
            for (i in 0 until 3) {
                val offset = amplitude * pattern[i] * sign
                anchorX[i + 1] = ax + dx * fractions[i] + nx * offset
                anchorY[i + 1] = ay + dy * fractions[i] + ny * offset
            }
            anchorX[4] = bx
            anchorY[4] = by
            val points = ArrayList<Pair<Float, Float>>(pointCount)
            for (k in 0 until pointCount) {
                val t = k.toDouble() / (pointCount - 1).toDouble() * 3.0
                val segment = min(t.toInt(), 2)
                val u = t - segment
                val p0 = max(segment - 1, 0)
                val p1 = segment
                val p2 = segment + 1
                val p3 = min(segment + 2, 4)
                val u2 = u * u
                val u3 = u2 * u
                val x = 0.5 * (
                    2.0 * anchorX[p1] +
                        (-anchorX[p0] + anchorX[p2]) * u +
                        (2.0 * anchorX[p0] - 5.0 * anchorX[p1] + 4.0 * anchorX[p2] - anchorX[p3]) * u2 +
                        (-anchorX[p0] + 3.0 * anchorX[p1] - 3.0 * anchorX[p2] + anchorX[p3]) * u3
                    )
                val y = 0.5 * (
                    2.0 * anchorY[p1] +
                        (-anchorY[p0] + anchorY[p2]) * u +
                        (2.0 * anchorY[p0] - 5.0 * anchorY[p1] + 4.0 * anchorY[p2] - anchorY[p3]) * u2 +
                        (-anchorY[p0] + 3.0 * anchorY[p1] - 3.0 * anchorY[p2] + anchorY[p3]) * u3
                    )
                points.add(roundToTenth(x).toFloat() to roundToTenth(y).toFloat())
            }
            points[0] = from.x to from.y
            points[pointCount - 1] = to.x to to.y
            return points
        }

        val targetUnits = targetMeters / METERS_PER_UNIT
        var low = 0.0
        var high = 4000.0
        while (polylineLengthUnits(build(high)) < targetUnits && high < 1_000_000.0) {
            high *= 2.0
        }
        repeat(48) {
            val mid = (low + high) / 2.0
            if (polylineLengthUnits(build(mid)) < targetUnits) low = mid else high = mid
        }
        val points = build((low + high) / 2.0)
        return CurveFit(points, polylineLengthUnits(points) * METERS_PER_UNIT)
    }

    private fun polylineLengthUnits(points: List<Pair<Float, Float>>): Double {
        var total = 0.0
        for (i in 0 until points.size - 1) {
            total += pointDistance(points[i].first, points[i].second, points[i + 1].first, points[i + 1].second)
        }
        return total
    }

    private fun pointDistance(ax: Float, ay: Float, bx: Float, by: Float): Double =
        hypot((bx - ax).toDouble(), (by - ay).toDouble())

    private fun nearestRoadName(x: Float, y: Float, exclude: String? = null): String {
        val candidates = if (exclude == null) roads else roads.filter { it.name != exclude }.ifEmpty { roads }
        var bestName = candidates.first().name
        var bestDistance = Double.MAX_VALUE
        for (road in candidates) {
            val distance = pointToPolylineDistance(x.toDouble(), y.toDouble(), road.points)
            if (distance < bestDistance) {
                bestDistance = distance
                bestName = road.name
            }
        }
        return bestName
    }

    private fun formatKm(km: Double): String {
        val tenths = (km * 10.0).roundToInt()
        val whole = tenths / 10
        val fraction = abs(tenths % 10)
        return if (fraction == 0) "$whole км" else "$whole,$fraction км"
    }

    private fun oval(cx: Float, cy: Float, rx: Float, ry: Float, count: Int): List<Pair<Float, Float>> {
        val points = ArrayList<Pair<Float, Float>>(count)
        for (i in 0 until count) {
            val angle = -PI / 2.0 + 2.0 * PI * i / count
            val x = roundToTenth(cx.toDouble() + rx.toDouble() * cos(angle))
            val y = roundToTenth(cy.toDouble() + ry.toDouble() * sin(angle))
            points.add(x.toFloat() to y.toFloat())
        }
        return points
    }

    /**
     * Замкнутое кольцо: 9 вершин + повтор первой точки в конце (итого 10 точек).
     * Повтор делает замыкание явным для любого потребителя данных.
     */
    private fun closedOval(cx: Float, cy: Float, rx: Float, ry: Float): List<Pair<Float, Float>> {
        val points = oval(cx, cy, rx, ry, 9)
        return points + points.first()
    }

    // ---------------------------------------------------------------------
    // Геометрические помощники
    // ---------------------------------------------------------------------

    private fun roundToTenth(value: Double): Double = (value * 10.0).roundToInt() / 10.0

    private fun cross(
        ax: Double, ay: Double,
        bx: Double, by: Double,
        cx: Double, cy: Double
    ): Double = (bx - ax) * (cy - ay) - (by - ay) * (cx - ax)

    private fun onSegment(
        ax: Double, ay: Double,
        bx: Double, by: Double,
        px: Double, py: Double
    ): Boolean {
        val eps = 1e-9
        return px >= min(ax, bx) - eps && px <= max(ax, bx) + eps &&
            py >= min(ay, by) - eps && py <= max(ay, by) + eps
    }

    private fun segmentsIntersect(
        ax: Double, ay: Double,
        bx: Double, by: Double,
        cx: Double, cy: Double,
        dx: Double, dy: Double
    ): Boolean {
        val d1 = cross(ax, ay, bx, by, cx, cy)
        val d2 = cross(ax, ay, bx, by, dx, dy)
        val d3 = cross(cx, cy, dx, dy, ax, ay)
        val d4 = cross(cx, cy, dx, dy, bx, by)
        if (((d1 > 0.0 && d2 < 0.0) || (d1 < 0.0 && d2 > 0.0)) &&
            ((d3 > 0.0 && d4 < 0.0) || (d3 < 0.0 && d4 > 0.0))
        ) {
            return true
        }
        val eps = 1e-9
        if (abs(d1) < eps && onSegment(ax, ay, bx, by, cx, cy)) return true
        if (abs(d2) < eps && onSegment(ax, ay, bx, by, dx, dy)) return true
        if (abs(d3) < eps && onSegment(cx, cy, dx, dy, ax, ay)) return true
        if (abs(d4) < eps && onSegment(cx, cy, dx, dy, bx, by)) return true
        return false
    }

    private fun pointToSegmentDistance(
        px: Double, py: Double,
        ax: Double, ay: Double,
        bx: Double, by: Double
    ): Double {
        val dx = bx - ax
        val dy = by - ay
        val lengthSquared = dx * dx + dy * dy
        if (lengthSquared < 1e-12) return hypot(px - ax, py - ay)
        var t = ((px - ax) * dx + (py - ay) * dy) / lengthSquared
        if (t < 0.0) t = 0.0
        if (t > 1.0) t = 1.0
        return hypot(px - (ax + t * dx), py - (ay + t * dy))
    }

    private fun segmentToSegmentDistance(
        ax: Double, ay: Double,
        bx: Double, by: Double,
        cx: Double, cy: Double,
        dx: Double, dy: Double
    ): Double {
        if (segmentsIntersect(ax, ay, bx, by, cx, cy, dx, dy)) return 0.0
        return minOf(
            pointToSegmentDistance(ax, ay, cx, cy, dx, dy),
            pointToSegmentDistance(bx, by, cx, cy, dx, dy),
            pointToSegmentDistance(cx, cy, ax, ay, bx, by),
            pointToSegmentDistance(dx, dy, ax, ay, bx, by)
        )
    }

    private fun pointToPolylineDistance(
        px: Double, py: Double,
        points: List<Pair<Float, Float>>
    ): Double {
        if (points.isEmpty()) return Double.MAX_VALUE
        if (points.size == 1) {
            return hypot(px - points[0].first.toDouble(), py - points[0].second.toDouble())
        }
        var best = Double.MAX_VALUE
        for (i in 0 until points.size - 1) {
            val a = points[i]
            val b = points[i + 1]
            val distance = pointToSegmentDistance(
                px, py,
                a.first.toDouble(), a.second.toDouble(),
                b.first.toDouble(), b.second.toDouble()
            )
            if (distance < best) best = distance
        }
        return best
    }

    private fun rectToPolylineDistance(
        x: Double, y: Double, w: Double, h: Double,
        points: List<Pair<Float, Float>>
    ): Double {
        if (points.isEmpty()) return Double.MAX_VALUE
        val corners = arrayOf(
            doubleArrayOf(x, y),
            doubleArrayOf(x + w, y),
            doubleArrayOf(x + w, y + h),
            doubleArrayOf(x, y + h)
        )
        if (points.size == 1) {
            val px = points[0].first.toDouble()
            val py = points[0].second.toDouble()
            if (px >= x && px <= x + w && py >= y && py <= y + h) return 0.0
            var best = Double.MAX_VALUE
            for (corner in corners) {
                val distance = hypot(corner[0] - px, corner[1] - py)
                if (distance < best) best = distance
            }
            return best
        }
        var best = Double.MAX_VALUE
        for (i in 0 until points.size - 1) {
            val a = points[i]
            val b = points[i + 1]
            for (edge in 0 until 4) {
                val c = corners[edge]
                val d = corners[(edge + 1) % 4]
                val distance = segmentToSegmentDistance(
                    c[0], c[1], d[0], d[1],
                    a.first.toDouble(), a.second.toDouble(),
                    b.first.toDouble(), b.second.toDouble()
                )
                if (distance < best) best = distance
                if (best == 0.0) return 0.0
            }
        }
        return best
    }

    private fun pointInPolygon(px: Double, py: Double, polygon: List<Pair<Float, Float>>): Boolean {
        var inside = false
        var j = polygon.size - 1
        for (i in polygon.indices) {
            val xi = polygon[i].first.toDouble()
            val yi = polygon[i].second.toDouble()
            val xj = polygon[j].first.toDouble()
            val yj = polygon[j].second.toDouble()
            if ((yi > py) != (yj > py) && px < (xj - xi) * (py - yi) / (yj - yi) + xi) {
                inside = !inside
            }
            j = i
        }
        return inside
    }

    private fun rectIntersectsPolygon(
        rx: Double, ry: Double, rw: Double, rh: Double,
        polygon: List<Pair<Float, Float>>,
        margin: Double
    ): Boolean {
        if (polygon.size < 3) return false
        val x0 = rx - margin
        val y0 = ry - margin
        val x1 = rx + rw + margin
        val y1 = ry + rh + margin

        var minX = Double.MAX_VALUE
        var maxX = -Double.MAX_VALUE
        var minY = Double.MAX_VALUE
        var maxY = -Double.MAX_VALUE
        for (vertex in polygon) {
            val vx = vertex.first.toDouble()
            val vy = vertex.second.toDouble()
            if (vx < minX) minX = vx
            if (vx > maxX) maxX = vx
            if (vy < minY) minY = vy
            if (vy > maxY) maxY = vy
        }
        if (maxX < x0 || minX > x1 || maxY < y0 || minY > y1) return false

        val originalCorners = arrayOf(
            doubleArrayOf(rx, ry),
            doubleArrayOf(rx + rw, ry),
            doubleArrayOf(rx + rw, ry + rh),
            doubleArrayOf(rx, ry + rh)
        )
        for (corner in originalCorners) {
            if (pointInPolygon(corner[0], corner[1], polygon)) return true
        }
        for (vertex in polygon) {
            val vx = vertex.first.toDouble()
            val vy = vertex.second.toDouble()
            if (vx >= x0 && vx <= x1 && vy >= y0 && vy <= y1) return true
        }

        val expandedCorners = arrayOf(
            doubleArrayOf(x0, y0),
            doubleArrayOf(x1, y0),
            doubleArrayOf(x1, y1),
            doubleArrayOf(x0, y1)
        )
        for (edge in 0 until 4) {
            val a = expandedCorners[edge]
            val b = expandedCorners[(edge + 1) % 4]
            for (i in polygon.indices) {
                val c = polygon[i]
                val d = polygon[(i + 1) % polygon.size]
                if (segmentsIntersect(
                        a[0], a[1], b[0], b[1],
                        c.first.toDouble(), c.second.toDouble(),
                        d.first.toDouble(), d.second.toDouble()
                    )
                ) {
                    return true
                }
            }
        }
        return false
    }
}
