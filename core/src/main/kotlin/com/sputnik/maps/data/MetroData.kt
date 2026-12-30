package com.sputnik.maps.data

/**
 * Станция метро на условной схеме.
 *
 * Координаты [x] и [y] заданы в условной схеме 0..1000 по X и 0..760 по Y.
 * Пересадочный узел представлен несколькими станциями разных линий (по одной на линию),
 * расположенными на расстоянии 10–20 единиц друг от друга; у них одинаковый набор [lines].
 */
data class MetroStation(
    val id: String,
    val name: String,
    val x: Float,
    val y: Float,
    val lines: List<String>,
    val isInterchange: Boolean = false,
    val district: String = ""
)

/**
 * Линия метро. Для кольцевых линий [isCircle] = true, а [stations] перечислены по замкнутому кругу.
 */
data class MetroLine(
    val id: String,
    val number: String,
    val name: String,
    val color: Long,
    val textColor: Long,
    val stations: List<MetroStation>,
    val isCircle: Boolean = false,
    val description: String
)

/** Краткая сводка по линии для списков и карточек. */
data class MetroLineSummary(
    val id: String,
    val number: String,
    val name: String,
    val color: Long,
    val stationCount: Int,
    val firstTrain: String,
    val lastTrain: String,
    val intervalSeconds: Int,
    val description: String
)

object MetroData {

    /** Все линии в порядке номеров: 1, 2, 3, 4, 5, 6, 7, 8, 8А, 9, 10, 11, 14, 15. */
    val lines: List<MetroLine> = listOf(
        MetroLine(
            id = "1",
            number = "1",
            name = "Сокольническая",
            color = 0xFFE42320L,
            textColor = 0xFFFFFFFFL,
            stations = listOf(
                MetroStation(
                    id = "1_bulvar_rokossovskogo",
                    name = "Бульвар Рокоссовского",
                    x = 778.43f,
                    y = 227.25f,
                    lines = listOf("1", "14"),
                    isInterchange = true,
                    district = "Богородское"
                ),
                MetroStation(
                    id = "1_sokolniki",
                    name = "Сокольники",
                    x = 648.69f,
                    y = 282.42f,
                    lines = listOf("1", "11"),
                    isInterchange = true,
                    district = "Сокольники"
                ),
                MetroStation(
                    id = "1_komsomolskaya",
                    name = "Комсомольская",
                    x = 591.58f,
                    y = 278.42f,
                    lines = listOf("1", "5"),
                    isInterchange = true,
                    district = "Красносельский"
                ),
                MetroStation(
                    id = "1_chistye_prudy",
                    name = "Чистые пруды",
                    x = 533.76f,
                    y = 323.60f,
                    lines = listOf("1", "6", "10"),
                    isInterchange = true,
                    district = "Басманный"
                ),
                MetroStation(
                    id = "1_lubyanka",
                    name = "Лубянка",
                    x = 525.90f,
                    y = 346.10f,
                    lines = listOf("1", "7"),
                    isInterchange = true,
                    district = "Мещанский"
                ),
                MetroStation(
                    id = "1_okhotny_ryad",
                    name = "Охотный Ряд",
                    x = 493.76f,
                    y = 388.60f,
                    lines = listOf("1", "2", "3"),
                    isInterchange = true,
                    district = "Тверской"
                ),
                MetroStation(
                    id = "1_biblioteka_imeni_lenina",
                    name = "Библиотека имени Ленина",
                    x = 466.50f,
                    y = 404.00f,
                    lines = listOf("1", "3", "4", "9"),
                    isInterchange = true,
                    district = "Арбат"
                ),
                MetroStation(
                    id = "1_kropotkinskaya",
                    name = "Кропоткинская",
                    x = 437.00f,
                    y = 436.00f,
                    lines = listOf("1"),
                    district = "Хамовники"
                ),
                MetroStation(
                    id = "1_park_kultury",
                    name = "Парк Культуры",
                    x = 408.42f,
                    y = 461.58f,
                    lines = listOf("1", "5"),
                    isInterchange = true,
                    district = "Хамовники"
                ),
                MetroStation(
                    id = "1_vorobyovy_gory",
                    name = "Воробьёвы горы",
                    x = 397.00f,
                    y = 515.00f,
                    lines = listOf("1"),
                    district = "Гагаринский"
                ),
                MetroStation(
                    id = "1_universitet",
                    name = "Университет",
                    x = 388.00f,
                    y = 556.00f,
                    lines = listOf("1"),
                    district = "Гагаринский"
                ),
                MetroStation(
                    id = "1_yugo_zapadnaya",
                    name = "Юго-Западная",
                    x = 368.00f,
                    y = 692.00f,
                    lines = listOf("1"),
                    district = "Тропарёво-Никулино"
                )
            ),
            isCircle = false,
            description = "Самая старая линия московского метро: соединяет северо-восток города с юго-западом через центр."
        ),
        MetroLine(
            id = "2",
            number = "2",
            name = "Замоскворецкая",
            color = 0xFF2DBE2CL,
            textColor = 0xFF101418L,
            stations = listOf(
                MetroStation(
                    id = "2_khovrino",
                    name = "Ховрино",
                    x = 320.00f,
                    y = 55.00f,
                    lines = listOf("2"),
                    district = "Ховрино"
                ),
                MetroStation(
                    id = "2_dinamo",
                    name = "Динамо",
                    x = 420.00f,
                    y = 150.00f,
                    lines = listOf("2"),
                    district = "Аэропорт"
                ),
                MetroStation(
                    id = "2_belorusskaya",
                    name = "Белорусская",
                    x = 464.00f,
                    y = 246.30f,
                    lines = listOf("2", "5"),
                    isInterchange = true,
                    district = "Тверской"
                ),
                MetroStation(
                    id = "2_mayakovskaya",
                    name = "Маяковская",
                    x = 465.00f,
                    y = 283.00f,
                    lines = listOf("2"),
                    district = "Тверской"
                ),
                MetroStation(
                    id = "2_tverskaya",
                    name = "Тверская",
                    x = 466.00f,
                    y = 312.80f,
                    lines = listOf("2", "7", "9"),
                    isInterchange = true,
                    district = "Тверской"
                ),
                MetroStation(
                    id = "2_teatralnaya",
                    name = "Театральная",
                    x = 500.00f,
                    y = 377.80f,
                    lines = listOf("1", "2", "3"),
                    isInterchange = true,
                    district = "Тверской"
                ),
                MetroStation(
                    id = "2_novokuznetskaya",
                    name = "Новокузнецкая",
                    x = 529.24f,
                    y = 428.60f,
                    lines = listOf("2", "6", "8"),
                    isInterchange = true,
                    district = "Замоскворечье"
                ),
                MetroStation(
                    id = "2_paveletskaya",
                    name = "Павелецкая",
                    x = 583.78f,
                    y = 453.78f,
                    lines = listOf("2", "5"),
                    isInterchange = true,
                    district = "Замоскворечье"
                ),
                MetroStation(
                    id = "2_avtozavodskaya",
                    name = "Автозаводская",
                    x = 544.74f,
                    y = 652.72f,
                    lines = listOf("2", "14"),
                    isInterchange = true,
                    district = "Даниловский"
                ),
                MetroStation(
                    id = "2_kashirskaya",
                    name = "Каширская",
                    x = 554.10f,
                    y = 687.90f,
                    lines = listOf("2", "11"),
                    isInterchange = true,
                    district = "Москворечье-Сабурово"
                ),
                MetroStation(
                    id = "2_tsaritsyno",
                    name = "Царицыно",
                    x = 598.00f,
                    y = 716.00f,
                    lines = listOf("2"),
                    district = "Царицыно"
                ),
                MetroStation(
                    id = "2_alma_atinskaya",
                    name = "Алма-Атинская",
                    x = 636.00f,
                    y = 741.00f,
                    lines = listOf("2"),
                    district = "Братеево"
                )
            ),
            isCircle = false,
            description = "Диагональная линия север — юг: проходит через Тверскую, Театральную и Павелецкую, ведёт в Ховрино и Братеево."
        ),
        MetroLine(
            id = "3",
            number = "3",
            name = "Арбатско-Покровская",
            color = 0xFF0072BAL,
            textColor = 0xFFFFFFFFL,
            stations = listOf(
                MetroStation(
                    id = "3_pyatnitskoye_shosse",
                    name = "Пятницкое шоссе",
                    x = 95.00f,
                    y = 90.00f,
                    lines = listOf("3"),
                    district = "Митино"
                ),
                MetroStation(
                    id = "3_mitino",
                    name = "Митино",
                    x = 108.00f,
                    y = 190.00f,
                    lines = listOf("3"),
                    district = "Митино"
                ),
                MetroStation(
                    id = "3_strogino",
                    name = "Строгино",
                    x = 122.00f,
                    y = 285.00f,
                    lines = listOf("3"),
                    district = "Строгино"
                ),
                MetroStation(
                    id = "3_kuntsevskaya",
                    name = "Кунцевская",
                    x = 135.60f,
                    y = 385.80f,
                    lines = listOf("3", "4", "11"),
                    isInterchange = true,
                    district = "Кунцево"
                ),
                MetroStation(
                    id = "3_park_pobedy",
                    name = "Парк Победы",
                    x = 245.80f,
                    y = 408.80f,
                    lines = listOf("3", "8A"),
                    isInterchange = true,
                    district = "Дорогомилово"
                ),
                MetroStation(
                    id = "3_kievskaya",
                    name = "Киевская",
                    x = 373.99f,
                    y = 405.69f,
                    lines = listOf("3", "4", "5"),
                    isInterchange = true,
                    district = "Дорогомилово"
                ),
                MetroStation(
                    id = "3_arbatskaya",
                    name = "Арбатская",
                    x = 449.50f,
                    y = 404.00f,
                    lines = listOf("1", "3", "4", "9"),
                    isInterchange = true,
                    district = "Арбат"
                ),
                MetroStation(
                    id = "3_ploshchad_revolyutsii",
                    name = "Площадь Революции",
                    x = 506.24f,
                    y = 388.60f,
                    lines = listOf("1", "2", "3"),
                    isInterchange = true,
                    district = "Тверской"
                ),
                MetroStation(
                    id = "3_kurskaya",
                    name = "Курская",
                    x = 613.53f,
                    y = 334.31f,
                    lines = listOf("3", "5", "10"),
                    isInterchange = true,
                    district = "Басманный"
                ),
                MetroStation(
                    id = "3_elektrozavodskaya",
                    name = "Электрозаводская",
                    x = 689.90f,
                    y = 338.90f,
                    lines = listOf("3", "11"),
                    isInterchange = true,
                    district = "Басманный"
                ),
                MetroStation(
                    id = "3_izmaylovskaya",
                    name = "Измайловская",
                    x = 752.00f,
                    y = 342.00f,
                    lines = listOf("3"),
                    district = "Измайлово"
                ),
                MetroStation(
                    id = "3_shchyolkovskaya",
                    name = "Щёлковская",
                    x = 835.00f,
                    y = 350.00f,
                    lines = listOf("3"),
                    district = "Северное Измайлово"
                )
            ),
            isCircle = false,
            description = "Линия от Митино и Кунцева через Арбат и Площадь Революции к Измайлову и Щёлковской."
        ),
        MetroLine(
            id = "4",
            number = "4",
            name = "Филёвская",
            color = 0xFF00A8E0L,
            textColor = 0xFF101418L,
            stations = listOf(
                MetroStation(
                    id = "4_aleksandrovsky_sad",
                    name = "Александровский сад",
                    x = 458.00f,
                    y = 412.50f,
                    lines = listOf("1", "3", "4", "9"),
                    isInterchange = true,
                    district = "Арбат"
                ),
                MetroStation(
                    id = "4_smolenskaya",
                    name = "Смоленская",
                    x = 408.00f,
                    y = 419.00f,
                    lines = listOf("4"),
                    district = "Арбат"
                ),
                MetroStation(
                    id = "4_kievskaya",
                    name = "Киевская",
                    x = 386.47f,
                    y = 405.69f,
                    lines = listOf("3", "4", "5"),
                    isInterchange = true,
                    district = "Дорогомилово"
                ),
                MetroStation(
                    id = "4_studencheskaya",
                    name = "Студенческая",
                    x = 325.00f,
                    y = 448.00f,
                    lines = listOf("4"),
                    district = "Дорогомилово"
                ),
                MetroStation(
                    id = "4_kutuzovskaya",
                    name = "Кутузовская",
                    x = 194.77f,
                    y = 436.47f,
                    lines = listOf("4", "14"),
                    isInterchange = true,
                    district = "Дорогомилово"
                ),
                MetroStation(
                    id = "4_fili",
                    name = "Фили",
                    x = 175.00f,
                    y = 421.00f,
                    lines = listOf("4"),
                    district = "Филёвский Парк"
                ),
                MetroStation(
                    id = "4_pionerskaya",
                    name = "Пионерская",
                    x = 153.00f,
                    y = 414.00f,
                    lines = listOf("4"),
                    district = "Филёвский Парк"
                ),
                MetroStation(
                    id = "4_kuntsevskaya",
                    name = "Кунцевская",
                    x = 135.60f,
                    y = 398.20f,
                    lines = listOf("3", "4", "11"),
                    isInterchange = true,
                    district = "Кунцево"
                )
            ),
            isCircle = false,
            description = "Лёгкая линия на западе города: связывает центр с Дорогомиловом, Филями и Кунцевом."
        ),
        MetroLine(
            id = "5",
            number = "5",
            name = "Кольцевая",
            color = 0xFF8D5B2DL,
            textColor = 0xFFFFFFFFL,
            stations = listOf(
                MetroStation(
                    id = "5_belorusskaya",
                    name = "Белорусская",
                    x = 471.81f,
                    y = 254.13f,
                    lines = listOf("2", "5"),
                    isInterchange = true,
                    district = "Тверской"
                ),
                MetroStation(
                    id = "5_prospekt_mira",
                    name = "Проспект Мира",
                    x = 528.19f,
                    y = 254.13f,
                    lines = listOf("5", "6"),
                    isInterchange = true,
                    district = "Мещанский"
                ),
                MetroStation(
                    id = "5_komsomolskaya",
                    name = "Комсомольская",
                    x = 583.78f,
                    y = 286.22f,
                    lines = listOf("1", "5"),
                    isInterchange = true,
                    district = "Красносельский"
                ),
                MetroStation(
                    id = "5_kurskaya",
                    name = "Курская",
                    x = 619.77f,
                    y = 345.11f,
                    lines = listOf("3", "5", "10"),
                    isInterchange = true,
                    district = "Басманный"
                ),
                MetroStation(
                    id = "5_taganskaya",
                    name = "Таганская",
                    x = 613.53f,
                    y = 405.69f,
                    lines = listOf("5", "7", "8"),
                    isInterchange = true,
                    district = "Таганский"
                ),
                MetroStation(
                    id = "5_paveletskaya",
                    name = "Павелецкая",
                    x = 591.58f,
                    y = 461.58f,
                    lines = listOf("2", "5"),
                    isInterchange = true,
                    district = "Замоскворечье"
                ),
                MetroStation(
                    id = "5_dobryninskaya",
                    name = "Добрынинская",
                    x = 528.19f,
                    y = 485.87f,
                    lines = listOf("5", "9"),
                    isInterchange = true,
                    district = "Замоскворечье"
                ),
                MetroStation(
                    id = "5_oktyabrskaya",
                    name = "Октябрьская",
                    x = 464.01f,
                    y = 485.87f,
                    lines = listOf("5", "6"),
                    isInterchange = true,
                    district = "Якиманка"
                ),
                MetroStation(
                    id = "5_park_kultury",
                    name = "Парк Культуры",
                    x = 416.22f,
                    y = 453.78f,
                    lines = listOf("1", "5"),
                    isInterchange = true,
                    district = "Хамовники"
                ),
                MetroStation(
                    id = "5_kievskaya",
                    name = "Киевская",
                    x = 380.23f,
                    y = 394.89f,
                    lines = listOf("3", "4", "5"),
                    isInterchange = true,
                    district = "Дорогомилово"
                ),
                MetroStation(
                    id = "5_krasnopresnenskaya",
                    name = "Краснопресненская",
                    x = 376.33f,
                    y = 341.81f,
                    lines = listOf("5", "7"),
                    isInterchange = true,
                    district = "Пресненский"
                ),
                MetroStation(
                    id = "5_novoslobodskaya",
                    name = "Новослободская",
                    x = 408.42f,
                    y = 278.42f,
                    lines = listOf("5", "9"),
                    isInterchange = true,
                    district = "Тверской"
                )
            ),
            isCircle = true,
            description = "Кольцевая линия, опоясывающая центр и связывающая все радиальные направления."
        ),
        MetroLine(
            id = "6",
            number = "6",
            name = "Калужско-Рижская",
            color = 0xFFF58220L,
            textColor = 0xFF101418L,
            stations = listOf(
                MetroStation(
                    id = "6_medvedkovo",
                    name = "Медведково",
                    x = 642.00f,
                    y = 40.00f,
                    lines = listOf("6"),
                    district = "Северное Медведково"
                ),
                MetroStation(
                    id = "6_botanichesky_sad",
                    name = "Ботанический сад",
                    x = 620.44f,
                    y = 105.29f,
                    lines = listOf("6", "14"),
                    isInterchange = true,
                    district = "Ростокино"
                ),
                MetroStation(
                    id = "6_vdnh",
                    name = "ВДНХ",
                    x = 611.00f,
                    y = 163.00f,
                    lines = listOf("6"),
                    district = "Останкинский"
                ),
                MetroStation(
                    id = "6_rizhskaya",
                    name = "Рижская",
                    x = 611.80f,
                    y = 226.50f,
                    lines = listOf("6", "11"),
                    isInterchange = true,
                    district = "Алексеевский"
                ),
                MetroStation(
                    id = "6_prospekt_mira",
                    name = "Проспект Мира",
                    x = 535.99f,
                    y = 246.33f,
                    lines = listOf("5", "6"),
                    isInterchange = true,
                    district = "Мещанский"
                ),
                MetroStation(
                    id = "6_turgenevskaya",
                    name = "Тургеневская",
                    x = 540.00f,
                    y = 312.80f,
                    lines = listOf("1", "6", "10"),
                    isInterchange = true,
                    district = "Басманный"
                ),
                MetroStation(
                    id = "6_kitay_gorod",
                    name = "Китай-город",
                    x = 542.00f,
                    y = 377.50f,
                    lines = listOf("6", "7"),
                    isInterchange = true,
                    district = "Тверской"
                ),
                MetroStation(
                    id = "6_tretyakovskaya",
                    name = "Третьяковская",
                    x = 516.76f,
                    y = 428.60f,
                    lines = listOf("2", "6", "8"),
                    isInterchange = true,
                    district = "Замоскворечье"
                ),
                MetroStation(
                    id = "6_oktyabrskaya",
                    name = "Октябрьская",
                    x = 471.81f,
                    y = 493.67f,
                    lines = listOf("5", "6"),
                    isInterchange = true,
                    district = "Якиманка"
                ),
                MetroStation(
                    id = "6_leninsky_prospekt",
                    name = "Ленинский проспект",
                    x = 438.00f,
                    y = 538.00f,
                    lines = listOf("6"),
                    district = "Гагаринский"
                ),
                MetroStation(
                    id = "6_kaluzhskaya",
                    name = "Калужская",
                    x = 418.00f,
                    y = 668.00f,
                    lines = listOf("6"),
                    district = "Обручевский"
                ),
                MetroStation(
                    id = "6_novoyasenevskaya",
                    name = "Новоясеневская",
                    x = 396.00f,
                    y = 734.00f,
                    lines = listOf("6"),
                    district = "Ясенево"
                )
            ),
            isCircle = false,
            description = "Линия от Медведкова через ВДНХ и центр к Ясеневу и Новоясеневской."
        ),
        MetroLine(
            id = "7",
            number = "7",
            name = "Таганско-Краснопресненская",
            color = 0xFFB61D8EL,
            textColor = 0xFFFFFFFFL,
            stations = listOf(
                MetroStation(
                    id = "7_planernaya",
                    name = "Планерная",
                    x = 215.00f,
                    y = 38.00f,
                    lines = listOf("7"),
                    district = "Северное Тушино"
                ),
                MetroStation(
                    id = "7_skhodnenskaya",
                    name = "Сходненская",
                    x = 250.00f,
                    y = 108.00f,
                    lines = listOf("7"),
                    district = "Южное Тушино"
                ),
                MetroStation(
                    id = "7_oktyabrskoe_pole",
                    name = "Октябрьское Поле",
                    x = 322.00f,
                    y = 232.00f,
                    lines = listOf("7"),
                    district = "Щукино"
                ),
                MetroStation(
                    id = "7_barrikadnaya",
                    name = "Баррикадная",
                    x = 384.13f,
                    y = 334.01f,
                    lines = listOf("5", "7"),
                    isInterchange = true,
                    district = "Пресненский"
                ),
                MetroStation(
                    id = "7_pushkinskaya",
                    name = "Пушкинская",
                    x = 472.24f,
                    y = 323.60f,
                    lines = listOf("2", "7", "9"),
                    isInterchange = true,
                    district = "Тверской"
                ),
                MetroStation(
                    id = "7_kuznetsky_most",
                    name = "Кузнецкий Мост",
                    x = 518.10f,
                    y = 353.90f,
                    lines = listOf("1", "7"),
                    isInterchange = true,
                    district = "Мещанский"
                ),
                MetroStation(
                    id = "7_kitay_gorod",
                    name = "Китай-город",
                    x = 542.00f,
                    y = 388.50f,
                    lines = listOf("6", "7"),
                    isInterchange = true,
                    district = "Тверской"
                ),
                MetroStation(
                    id = "7_taganskaya",
                    name = "Таганская",
                    x = 626.01f,
                    y = 405.69f,
                    lines = listOf("5", "7", "8"),
                    isInterchange = true,
                    district = "Таганский"
                ),
                MetroStation(
                    id = "7_tekstilshchiki",
                    name = "Текстильщики",
                    x = 636.10f,
                    y = 620.10f,
                    lines = listOf("7", "11"),
                    isInterchange = true,
                    district = "Текстильщики"
                ),
                MetroStation(
                    id = "7_kuzminki",
                    name = "Кузьминки",
                    x = 720.00f,
                    y = 628.00f,
                    lines = listOf("7"),
                    district = "Кузьминки"
                ),
                MetroStation(
                    id = "7_vykhino",
                    name = "Выхино",
                    x = 785.00f,
                    y = 640.00f,
                    lines = listOf("7"),
                    district = "Выхино-Жулебино"
                ),
                MetroStation(
                    id = "7_kotelniki",
                    name = "Котельники",
                    x = 850.00f,
                    y = 650.00f,
                    lines = listOf("7"),
                    district = "Котельники"
                )
            ),
            isCircle = false,
            description = "Диагональ северо-запад — юго-восток: от Планерной через Таганку к Выхину и Котельникам."
        ),
        MetroLine(
            id = "8",
            number = "8",
            name = "Калининская",
            color = 0xFFFFD600L,
            textColor = 0xFF101418L,
            stations = listOf(
                MetroStation(
                    id = "8_tretyakovskaya",
                    name = "Третьяковская",
                    x = 523.00f,
                    y = 417.80f,
                    lines = listOf("2", "6", "8"),
                    isInterchange = true,
                    district = "Замоскворечье"
                ),
                MetroStation(
                    id = "8_marksistskaya",
                    name = "Марксистская",
                    x = 619.77f,
                    y = 394.89f,
                    lines = listOf("5", "7", "8"),
                    isInterchange = true,
                    district = "Таганский"
                ),
                MetroStation(
                    id = "8_ploshchad_ilyicha",
                    name = "Площадь Ильича",
                    x = 661.90f,
                    y = 416.90f,
                    lines = listOf("8", "10"),
                    isInterchange = true,
                    district = "Таганский"
                ),
                MetroStation(
                    id = "8_aviamotornaya",
                    name = "Авиамоторная",
                    x = 697.00f,
                    y = 431.00f,
                    lines = listOf("8", "11"),
                    isInterchange = true,
                    district = "Нижегородский"
                ),
                MetroStation(
                    id = "8_shosse_entuziastov",
                    name = "Шоссе Энтузиастов",
                    x = 818.37f,
                    y = 409.73f,
                    lines = listOf("8", "14"),
                    isInterchange = true,
                    district = "Соколиная Гора"
                ),
                MetroStation(
                    id = "8_novogireevo",
                    name = "Новогиреево",
                    x = 885.00f,
                    y = 419.00f,
                    lines = listOf("8"),
                    district = "Новогиреево"
                ),
                MetroStation(
                    id = "8_perovo",
                    name = "Перово",
                    x = 925.00f,
                    y = 426.00f,
                    lines = listOf("8"),
                    district = "Перово"
                ),
                MetroStation(
                    id = "8_novokosino",
                    name = "Новокосино",
                    x = 962.00f,
                    y = 434.00f,
                    lines = listOf("8"),
                    district = "Новокосино"
                )
            ),
            isCircle = false,
            description = "Восточная линия от Третьяковской через Авиамоторную к Новогирееву и Новокосину."
        ),
        MetroLine(
            id = "8A",
            number = "8А",
            name = "Солнцевская",
            color = 0xFFF2B705L,
            textColor = 0xFF101418L,
            stations = listOf(
                MetroStation(
                    id = "8A_delovoy_tsentr",
                    name = "Деловой центр",
                    x = 194.22f,
                    y = 322.33f,
                    lines = listOf("8A", "14"),
                    isInterchange = true,
                    district = "Пресненский"
                ),
                MetroStation(
                    id = "8A_park_pobedy",
                    name = "Парк Победы",
                    x = 254.20f,
                    y = 415.20f,
                    lines = listOf("3", "8A"),
                    isInterchange = true,
                    district = "Дорогомилово"
                ),
                MetroStation(
                    id = "8A_minskaya",
                    name = "Минская",
                    x = 272.00f,
                    y = 462.00f,
                    lines = listOf("8A"),
                    district = "Дорогомилово"
                ),
                MetroStation(
                    id = "8A_lomonosovsky_prospekt",
                    name = "Ломоносовский проспект",
                    x = 286.00f,
                    y = 496.00f,
                    lines = listOf("8A"),
                    district = "Раменки"
                ),
                MetroStation(
                    id = "8A_ramenki",
                    name = "Раменки",
                    x = 299.00f,
                    y = 526.00f,
                    lines = listOf("8A"),
                    district = "Раменки"
                ),
                MetroStation(
                    id = "8A_michurinsky_prospekt",
                    name = "Мичуринский проспект",
                    x = 340.00f,
                    y = 617.70f,
                    lines = listOf("8A", "11"),
                    isInterchange = true,
                    district = "Раменки"
                ),
                MetroStation(
                    id = "8A_ozernaya",
                    name = "Озёрная",
                    x = 320.00f,
                    y = 646.00f,
                    lines = listOf("8A"),
                    district = "Очаково-Матвеевское"
                ),
                MetroStation(
                    id = "8A_govorovo",
                    name = "Говорово",
                    x = 305.00f,
                    y = 664.00f,
                    lines = listOf("8A"),
                    district = "Очаково-Матвеевское"
                ),
                MetroStation(
                    id = "8A_solntsevo",
                    name = "Солнцево",
                    x = 289.00f,
                    y = 682.00f,
                    lines = listOf("8A"),
                    district = "Солнцево"
                ),
                MetroStation(
                    id = "8A_borovskoye_shosse",
                    name = "Боровское шоссе",
                    x = 274.00f,
                    y = 699.00f,
                    lines = listOf("8A"),
                    district = "Ново-Переделкино"
                ),
                MetroStation(
                    id = "8A_novoperedelkino",
                    name = "Новопеределкино",
                    x = 259.00f,
                    y = 717.00f,
                    lines = listOf("8A"),
                    district = "Ново-Переделкино"
                ),
                MetroStation(
                    id = "8A_aeroport_vnukovo",
                    name = "Аэропорт Внуково",
                    x = 243.00f,
                    y = 737.00f,
                    lines = listOf("8A"),
                    district = "Внуково"
                )
            ),
            isCircle = false,
            description = "Солнцевская линия: от Делового центра через Парк Победы и Мичуринский проспект к аэропорту Внуково."
        ),
        MetroLine(
            id = "9",
            number = "9",
            name = "Серпуховско-Тимирязевская",
            color = 0xFF8A8F99L,
            textColor = 0xFF101418L,
            stations = listOf(
                MetroStation(
                    id = "9_altufevo",
                    name = "Алтуфьево",
                    x = 385.00f,
                    y = 38.00f,
                    lines = listOf("9"),
                    district = "Алтуфьевский"
                ),
                MetroStation(
                    id = "9_vladykino",
                    name = "Владыкино",
                    x = 433.16f,
                    y = 90.74f,
                    lines = listOf("9", "14"),
                    isInterchange = true,
                    district = "Отрадное"
                ),
                MetroStation(
                    id = "9_petrovsko_razumovskaya",
                    name = "Петровско-Разумовская",
                    x = 464.10f,
                    y = 114.10f,
                    lines = listOf("9", "10"),
                    isInterchange = true,
                    district = "Тимирязевский"
                ),
                MetroStation(
                    id = "9_savyolovskaya",
                    name = "Савёловская",
                    x = 495.00f,
                    y = 153.50f,
                    lines = listOf("9", "11"),
                    isInterchange = true,
                    district = "Бутырский"
                ),
                MetroStation(
                    id = "9_mendeleevskaya",
                    name = "Менделеевская",
                    x = 416.22f,
                    y = 286.22f,
                    lines = listOf("5", "9"),
                    isInterchange = true,
                    district = "Тверской"
                ),
                MetroStation(
                    id = "9_chekhovskaya",
                    name = "Чеховская",
                    x = 459.76f,
                    y = 323.60f,
                    lines = listOf("2", "7", "9"),
                    isInterchange = true,
                    district = "Тверской"
                ),
                MetroStation(
                    id = "9_borovitskaya",
                    name = "Боровицкая",
                    x = 458.00f,
                    y = 395.50f,
                    lines = listOf("1", "3", "4", "9"),
                    isInterchange = true,
                    district = "Арбат"
                ),
                MetroStation(
                    id = "9_serpukhovskaya",
                    name = "Серпуховская",
                    x = 535.99f,
                    y = 493.67f,
                    lines = listOf("5", "9"),
                    isInterchange = true,
                    district = "Замоскворечье"
                ),
                MetroStation(
                    id = "9_sevastopolskaya",
                    name = "Севастопольская",
                    x = 508.10f,
                    y = 664.10f,
                    lines = listOf("9"),
                    district = "Зюзино"
                ),
                MetroStation(
                    id = "9_chertanovskaya",
                    name = "Чертановская",
                    x = 526.00f,
                    y = 706.00f,
                    lines = listOf("9"),
                    district = "Чертаново Северное"
                ),
                MetroStation(
                    id = "9_prazhskaya",
                    name = "Пражская",
                    x = 541.00f,
                    y = 727.00f,
                    lines = listOf("9"),
                    district = "Чертаново Южное"
                ),
                MetroStation(
                    id = "9_bulvar_dmitriya_donskogo",
                    name = "Бульвар Дмитрия Донского",
                    x = 557.00f,
                    y = 745.00f,
                    lines = listOf("9"),
                    district = "Чертаново Южное"
                )
            ),
            isCircle = false,
            description = "Северо-южная линия от Алтуфьева через Савёловскую и Серпуховскую к Бульвару Дмитрия Донского."
        ),
        MetroLine(
            id = "10",
            number = "10",
            name = "Люблинско-Дмитровская",
            color = 0xFFA2D045L,
            textColor = 0xFF101418L,
            stations = listOf(
                MetroStation(
                    id = "10_seligerskaya",
                    name = "Селигерская",
                    x = 448.00f,
                    y = 42.00f,
                    lines = listOf("10"),
                    district = "Дмитровский"
                ),
                MetroStation(
                    id = "10_petrovsko_razumovskaya",
                    name = "Петровско-Разумовская",
                    x = 471.90f,
                    y = 121.90f,
                    lines = listOf("9", "10"),
                    isInterchange = true,
                    district = "Тимирязевский"
                ),
                MetroStation(
                    id = "10_maryina_roshcha",
                    name = "Марьина Роща",
                    x = 575.25f,
                    y = 183.24f,
                    lines = listOf("10", "11"),
                    isInterchange = true,
                    district = "Марьина Роща"
                ),
                MetroStation(
                    id = "10_dostoevskaya",
                    name = "Достоевская",
                    x = 560.00f,
                    y = 246.00f,
                    lines = listOf("10"),
                    district = "Тверской"
                ),
                MetroStation(
                    id = "10_trubnaya",
                    name = "Трубная",
                    x = 553.00f,
                    y = 285.00f,
                    lines = listOf("10"),
                    district = "Мещанский"
                ),
                MetroStation(
                    id = "10_sretensky_bulvar",
                    name = "Сретенский бульвар",
                    x = 546.24f,
                    y = 323.60f,
                    lines = listOf("1", "6", "10"),
                    isInterchange = true,
                    district = "Красносельский"
                ),
                MetroStation(
                    id = "10_chkalovskaya",
                    name = "Чкаловская",
                    x = 626.01f,
                    y = 334.31f,
                    lines = listOf("3", "5", "10"),
                    isInterchange = true,
                    district = "Басманный"
                ),
                MetroStation(
                    id = "10_rimskaya",
                    name = "Римская",
                    x = 654.10f,
                    y = 409.10f,
                    lines = listOf("8", "10"),
                    isInterchange = true,
                    district = "Таганский"
                ),
                MetroStation(
                    id = "10_dubrovka",
                    name = "Дубровка",
                    x = 655.00f,
                    y = 535.00f,
                    lines = listOf("10"),
                    district = "Южнопортовый"
                ),
                MetroStation(
                    id = "10_pechatniki",
                    name = "Печатники",
                    x = 600.00f,
                    y = 654.00f,
                    lines = listOf("10"),
                    district = "Печатники"
                ),
                MetroStation(
                    id = "10_lyublino",
                    name = "Люблино",
                    x = 680.00f,
                    y = 692.00f,
                    lines = listOf("10"),
                    district = "Люблино"
                ),
                MetroStation(
                    id = "10_zyablikovo",
                    name = "Зябликово",
                    x = 770.00f,
                    y = 712.00f,
                    lines = listOf("10"),
                    district = "Зябликово"
                )
            ),
            isCircle = false,
            description = "Линия от Селигерской через Марьину Рощу и Чкаловскую к Люблину и Зябликову."
        ),
        MetroLine(
            id = "11",
            number = "11",
            name = "Большая кольцевая",
            color = 0xFF00A99DL,
            textColor = 0xFF101418L,
            stations = listOf(
                MetroStation(
                    id = "11_kuntsevskaya",
                    name = "Кунцевская",
                    x = 124.80f,
                    y = 392.00f,
                    lines = listOf("3", "4", "11"),
                    isInterchange = true,
                    district = "Кунцево"
                ),
                MetroStation(
                    id = "11_khoroshyovskaya",
                    name = "Хорошёвская",
                    x = 317.49f,
                    y = 147.93f,
                    lines = listOf("11", "14"),
                    isInterchange = true,
                    district = "Хорошёвский"
                ),
                MetroStation(
                    id = "11_savyolovskaya",
                    name = "Савёловская",
                    x = 495.00f,
                    y = 142.50f,
                    lines = listOf("9", "11"),
                    isInterchange = true,
                    district = "Бутырский"
                ),
                MetroStation(
                    id = "11_maryina_roshcha",
                    name = "Марьина Роща",
                    x = 580.75f,
                    y = 192.76f,
                    lines = listOf("10", "11"),
                    isInterchange = true,
                    district = "Марьина Роща"
                ),
                MetroStation(
                    id = "11_rizhskaya",
                    name = "Рижская",
                    x = 620.20f,
                    y = 233.50f,
                    lines = listOf("6", "11"),
                    isInterchange = true,
                    district = "Алексеевский"
                ),
                MetroStation(
                    id = "11_sokolniki",
                    name = "Сокольники",
                    x = 659.31f,
                    y = 279.58f,
                    lines = listOf("1", "11"),
                    isInterchange = true,
                    district = "Сокольники"
                ),
                MetroStation(
                    id = "11_elektrozavodskaya",
                    name = "Электрозаводская",
                    x = 682.10f,
                    y = 331.10f,
                    lines = listOf("3", "11"),
                    isInterchange = true,
                    district = "Басманный"
                ),
                MetroStation(
                    id = "11_aviamotornaya",
                    name = "Авиамоторная",
                    x = 699.50f,
                    y = 419.00f,
                    lines = listOf("8", "11"),
                    isInterchange = true,
                    district = "Нижегородский"
                ),
                MetroStation(
                    id = "11_nizhegorodskaya",
                    name = "Нижегородская",
                    x = 716.49f,
                    y = 569.85f,
                    lines = listOf("11", "14", "15"),
                    isInterchange = true,
                    district = "Нижегородский"
                ),
                MetroStation(
                    id = "11_tekstilshchiki",
                    name = "Текстильщики",
                    x = 643.90f,
                    y = 627.90f,
                    lines = listOf("7", "11"),
                    isInterchange = true,
                    district = "Текстильщики"
                ),
                MetroStation(
                    id = "11_kashirskaya",
                    name = "Каширская",
                    x = 561.90f,
                    y = 680.10f,
                    lines = listOf("2", "11"),
                    isInterchange = true,
                    district = "Москворечье-Сабурово"
                ),
                MetroStation(
                    id = "11_michurinsky_prospekt",
                    name = "Мичуринский проспект",
                    x = 332.00f,
                    y = 610.30f,
                    lines = listOf("8A", "11"),
                    isInterchange = true,
                    district = "Раменки"
                )
            ),
            isCircle = true,
            description = "Большая кольцевая линия — крупнейшая петля метро, связывающая почти все радиальные направления."
        ),
        MetroLine(
            id = "14",
            number = "14",
            name = "Московское центральное кольцо",
            color = 0xFFD6002FL,
            textColor = 0xFFFFFFFFL,
            stations = listOf(
                MetroStation(
                    id = "14_shosse_entuziastov",
                    name = "Шоссе Энтузиастов",
                    x = 807.48f,
                    y = 408.20f,
                    lines = listOf("8", "14"),
                    isInterchange = true,
                    district = "Соколиная Гора"
                ),
                MetroStation(
                    id = "14_nizhegorodskaya",
                    name = "Нижегородская",
                    x = 728.54f,
                    y = 573.08f,
                    lines = listOf("11", "14", "15"),
                    isInterchange = true,
                    district = "Нижегородский"
                ),
                MetroStation(
                    id = "14_avtozavodskaya",
                    name = "Автозаводская",
                    x = 543.21f,
                    y = 641.83f,
                    lines = listOf("2", "14"),
                    isInterchange = true,
                    district = "Даниловский"
                ),
                MetroStation(
                    id = "14_ploshchad_gagarina",
                    name = "Площадь Гагарина",
                    x = 445.13f,
                    y = 645.73f,
                    lines = listOf("14"),
                    district = "Гагаринский"
                ),
                MetroStation(
                    id = "14_luzhniki",
                    name = "Лужники",
                    x = 276.56f,
                    y = 567.99f,
                    lines = listOf("14"),
                    district = "Хамовники"
                ),
                MetroStation(
                    id = "14_kutuzovskaya",
                    name = "Кутузовская",
                    x = 194.77f,
                    y = 448.47f,
                    lines = listOf("4", "14"),
                    isInterchange = true,
                    district = "Дорогомилово"
                ),
                MetroStation(
                    id = "14_delovoy_tsentr",
                    name = "Деловой центр",
                    x = 183.38f,
                    y = 320.42f,
                    lines = listOf("8A", "14"),
                    isInterchange = true,
                    district = "Пресненский"
                ),
                MetroStation(
                    id = "14_shelepikha",
                    name = "Шелепиха",
                    x = 232.02f,
                    y = 221.62f,
                    lines = listOf("14"),
                    district = "Пресненский"
                ),
                MetroStation(
                    id = "14_khoroshyovo",
                    name = "Хорошёво",
                    x = 311.03f,
                    y = 139.03f,
                    lines = listOf("11", "14"),
                    isInterchange = true,
                    district = "Хорошёвский"
                ),
                MetroStation(
                    id = "14_vladykino",
                    name = "Владыкино",
                    x = 435.44f,
                    y = 101.50f,
                    lines = listOf("9", "14"),
                    isInterchange = true,
                    district = "Отрадное"
                ),
                MetroStation(
                    id = "14_botanichesky_sad",
                    name = "Ботанический сад",
                    x = 616.32f,
                    y = 115.49f,
                    lines = listOf("6", "14"),
                    isInterchange = true,
                    district = "Ростокино"
                ),
                MetroStation(
                    id = "14_bulvar_rokossovskogo",
                    name = "Бульвар Рокоссовского",
                    x = 768.90f,
                    y = 232.75f,
                    lines = listOf("1", "14"),
                    isInterchange = true,
                    district = "Богородское"
                )
            ),
            isCircle = true,
            description = "Московское центральное кольцо — наземная окружность вокруг центра с удобными пересадками на метро."
        ),
        MetroLine(
            id = "15",
            number = "15",
            name = "Некрасовская",
            color = 0xFFDE64A1L,
            textColor = 0xFF101418L,
            stations = listOf(
                MetroStation(
                    id = "15_nizhegorodskaya",
                    name = "Нижегородская",
                    x = 725.31f,
                    y = 561.04f,
                    lines = listOf("11", "14", "15"),
                    isInterchange = true,
                    district = "Нижегородский"
                ),
                MetroStation(
                    id = "15_stakhanovskaya",
                    name = "Стахановская",
                    x = 786.00f,
                    y = 566.00f,
                    lines = listOf("15"),
                    district = "Рязанский"
                ),
                MetroStation(
                    id = "15_okskaya",
                    name = "Окская",
                    x = 831.00f,
                    y = 573.00f,
                    lines = listOf("15"),
                    district = "Рязанский"
                ),
                MetroStation(
                    id = "15_yugo_vostochnaya",
                    name = "Юго-Восточная",
                    x = 874.00f,
                    y = 584.00f,
                    lines = listOf("15"),
                    district = "Выхино-Жулебино"
                ),
                MetroStation(
                    id = "15_kosino",
                    name = "Косино",
                    x = 911.00f,
                    y = 602.00f,
                    lines = listOf("15"),
                    district = "Косино-Ухтомский"
                ),
                MetroStation(
                    id = "15_ulitsa_dmitrievskogo",
                    name = "Улица Дмитриевского",
                    x = 940.00f,
                    y = 622.00f,
                    lines = listOf("15"),
                    district = "Косино-Ухтомский"
                ),
                MetroStation(
                    id = "15_lukhmanovskaya",
                    name = "Лухмановская",
                    x = 964.00f,
                    y = 641.00f,
                    lines = listOf("15"),
                    district = "Некрасовка"
                ),
                MetroStation(
                    id = "15_nekrasovka",
                    name = "Некрасовка",
                    x = 982.00f,
                    y = 659.00f,
                    lines = listOf("15"),
                    district = "Некрасовка"
                )
            ),
            isCircle = false,
            description = "Некрасовская линия: от Нижегородской через Косино к Некрасовке на юго-востоке Москвы."
        )
    )

    /** Псевдоним для [lines] — на случай, если в UI удобнее обращаться к metroLines. */
    val metroLines: List<MetroLine> get() = lines

    /** Краткие сводки по всем линиям (по одной на линию, в том же порядке, что и [lines]). */
    val lineSummaries: List<MetroLineSummary> = listOf(
        MetroLineSummary(
            id = "1",
            number = "1",
            name = "Сокольническая",
            color = 0xFFE42320L,
            stationCount = 12,
            firstTrain = "05:30",
            lastTrain = "01:00",
            intervalSeconds = 90,
            description = "Самая старая линия московского метро: соединяет северо-восток города с юго-западом через центр."
        ),
        MetroLineSummary(
            id = "2",
            number = "2",
            name = "Замоскворецкая",
            color = 0xFF2DBE2CL,
            stationCount = 12,
            firstTrain = "05:35",
            lastTrain = "01:00",
            intervalSeconds = 100,
            description = "Диагональная линия север — юг: проходит через Тверскую, Театральную и Павелецкую, ведёт в Ховрино и Братеево."
        ),
        MetroLineSummary(
            id = "3",
            number = "3",
            name = "Арбатско-Покровская",
            color = 0xFF0072BAL,
            stationCount = 12,
            firstTrain = "05:30",
            lastTrain = "01:00",
            intervalSeconds = 105,
            description = "Линия от Митино и Кунцева через Арбат и Площадь Революции к Измайлову и Щёлковской."
        ),
        MetroLineSummary(
            id = "4",
            number = "4",
            name = "Филёвская",
            color = 0xFF00A8E0L,
            stationCount = 8,
            firstTrain = "05:45",
            lastTrain = "01:05",
            intervalSeconds = 150,
            description = "Лёгкая линия на западе города: связывает центр с Дорогомиловом, Филями и Кунцевом."
        ),
        MetroLineSummary(
            id = "5",
            number = "5",
            name = "Кольцевая",
            color = 0xFF8D5B2DL,
            stationCount = 12,
            firstTrain = "05:30",
            lastTrain = "01:05",
            intervalSeconds = 120,
            description = "Кольцевая линия, опоясывающая центр и связывающая все радиальные направления."
        ),
        MetroLineSummary(
            id = "6",
            number = "6",
            name = "Калужско-Рижская",
            color = 0xFFF58220L,
            stationCount = 12,
            firstTrain = "05:35",
            lastTrain = "01:00",
            intervalSeconds = 110,
            description = "Линия от Медведкова через ВДНХ и центр к Ясеневу и Новоясеневской."
        ),
        MetroLineSummary(
            id = "7",
            number = "7",
            name = "Таганско-Краснопресненская",
            color = 0xFFB61D8EL,
            stationCount = 12,
            firstTrain = "05:30",
            lastTrain = "01:00",
            intervalSeconds = 95,
            description = "Диагональ северо-запад — юго-восток: от Планерной через Таганку к Выхину и Котельникам."
        ),
        MetroLineSummary(
            id = "8",
            number = "8",
            name = "Калининская",
            color = 0xFFFFD600L,
            stationCount = 8,
            firstTrain = "05:45",
            lastTrain = "01:00",
            intervalSeconds = 130,
            description = "Восточная линия от Третьяковской через Авиамоторную к Новогирееву и Новокосину."
        ),
        MetroLineSummary(
            id = "8A",
            number = "8А",
            name = "Солнцевская",
            color = 0xFFF2B705L,
            stationCount = 12,
            firstTrain = "05:40",
            lastTrain = "01:00",
            intervalSeconds = 140,
            description = "Солнцевская линия: от Делового центра через Парк Победы и Мичуринский проспект к аэропорту Внуково."
        ),
        MetroLineSummary(
            id = "9",
            number = "9",
            name = "Серпуховско-Тимирязевская",
            color = 0xFF8A8F99L,
            stationCount = 12,
            firstTrain = "05:30",
            lastTrain = "01:00",
            intervalSeconds = 100,
            description = "Северо-южная линия от Алтуфьева через Савёловскую и Серпуховскую к Бульвару Дмитрия Донского."
        ),
        MetroLineSummary(
            id = "10",
            number = "10",
            name = "Люблинско-Дмитровская",
            color = 0xFFA2D045L,
            stationCount = 12,
            firstTrain = "05:35",
            lastTrain = "01:00",
            intervalSeconds = 115,
            description = "Линия от Селигерской через Марьину Рощу и Чкаловскую к Люблину и Зябликову."
        ),
        MetroLineSummary(
            id = "11",
            number = "11",
            name = "Большая кольцевая",
            color = 0xFF00A99DL,
            stationCount = 12,
            firstTrain = "05:30",
            lastTrain = "01:00",
            intervalSeconds = 120,
            description = "Большая кольцевая линия — крупнейшая петля метро, связывающая почти все радиальные направления."
        ),
        MetroLineSummary(
            id = "14",
            number = "14",
            name = "Московское центральное кольцо",
            color = 0xFFD6002FL,
            stationCount = 12,
            firstTrain = "05:30",
            lastTrain = "01:00",
            intervalSeconds = 150,
            description = "Московское центральное кольцо — наземная окружность вокруг центра с удобными пересадками на метро."
        ),
        MetroLineSummary(
            id = "15",
            number = "15",
            name = "Некрасовская",
            color = 0xFFDE64A1L,
            stationCount = 8,
            firstTrain = "05:40",
            lastTrain = "01:00",
            intervalSeconds = 160,
            description = "Некрасовская линия: от Нижегородской через Косино к Некрасовке на юго-востоке Москвы."
        )
    )

    /** Названия ключевых пересадочных узлов для подсказок и быстрых фильтров. */
    val interchangeNames: List<String> = listOf(
        "Охотный Ряд — Театральная — Площадь Революции",
        "Библиотека имени Ленина — Арбатская — Александровский сад — Боровицкая",
        "Тверская — Пушкинская — Чеховская",
        "Чистые пруды — Тургеневская — Сретенский бульвар",
        "Лубянка — Кузнецкий Мост",
        "Китай-город",
        "Курская — Чкаловская",
        "Таганская — Марксистская",
        "Третьяковская — Новокузнецкая",
        "Киевская",
        "Павелецкая",
        "Комсомольская",
        "Кунцевская",
        "Нижегородская"
    )

    private val stationsById: Map<String, MetroStation> by lazy {
        lines.asSequence()
            .flatMap { it.stations.asSequence() }
            .associateBy { it.id }
    }

    /** Находит линию по id. Для Солнцевской линии принимаются и «8A», и «8А». */
    fun lineById(id: String): MetroLine? {
        val key = when (id) {
            "8A", "8А" -> "8A"
            else -> id
        }
        return lines.firstOrNull { it.id == key }
    }

    /** Находит станцию по её уникальному id. */
    fun stationById(id: String): MetroStation? = stationsById[id]

    /**
     * Поиск станций по названию: без учёта регистра, «ё» приравнивается к «е».
     * Одноимённые станции пересадочного узла возвращаются один раз (с полным списком [MetroStation.lines]).
     * Совпадения с начала названия идут первыми; пустой запрос возвращает пустой список.
     */
    fun searchStations(query: String): List<MetroStation> {
        val normalized = normalize(query)
        if (normalized.isEmpty()) return emptyList()
        return stationsById.values
            .filter { normalize(it.name).contains(normalized) }
            .distinctBy { normalize(it.name) }
            .sortedWith(
                compareBy<MetroStation> { !normalize(it.name).startsWith(normalized) }
                    .thenBy { it.name }
            )
    }

    private fun normalize(value: String): String =
        value.trim().lowercase().replace('ё', 'е')
}
