# Метро: загрузка схемы по городу и читаемость — план и контракты

> Статус: план и контракты согласованы оркестратором до начала правок. Исполнитель: `metro-ux`.
> Дата: 30.12.2026 · Предыдущий релиз: `v1.2.0`.

## 1. Заполненный контекст

| Поле | Значение |
| --- | --- |
| Клиенты и стек | **Android** (Kotlin, Jetpack Compose, Material 3 Expressive), общий `:core`; iOS — foundation; Web-клиента нет. |
| Города с метро | **Москва — реализовано**: 22 линии (включая МЦК и МЦД-1…4), 448 записей станций из официальной схемы MosMetro (`tools/generate-metro-data.py`). **Автоопределение по координатам:** bbox Москвы и ближайшего Подмосковья (широта 54.95…56.25, долгота 36.50…38.70) → Москва. Вне bbox — `MetroCityResolver.detect() == null`, экран показывает честное состояние «схема метро для этого города не подключена» и кнопку вернуться к Москве/выбрать город. Другие города добавляются только при наличии реального источника через реестр `MetroCityRegistry`; выдуманных схем нет. |
| Проблемы текущей схемы | На обзорном зуме 22 линии сливаются в «кашу»; подписи станций появляются/накладываются в центре; на тёмной теме низкий контраст линий и подписей; пересадки и коды линий (МЦД/МЦК) теряются в тесных узлах; нет выбора/автоопределения города. |
| Провайдер/модель | `opencode-go/deepseek-v4.1-flash` |

## 2. Цели

1. **Загрузка схемы по городу:** реестр `com.mapsd3.metro.MetroCityRegistry` + резолвер по координатам; `MetroScreen` умеет: выбрать Москву вручную, определить город по геолокации (кнопка «Определить город», использует существующий `rememberLocationAccess()`/`YandexLocationHolder.lastPoint`, без изменения `ui/yandex`), показать состояние для неподключённого города.
2. **Читаемость на всех зумах:** зум-зависимые слои подписей, halo вокруг подписей, контрастные линии/подложки на светлой и тёмной темах, разводка пересадок, читаемые коды линий.
3. **Производительность:** 448 записей станций и 22 линии без просадок; измерения текста и расчёты — по возможности `remember`/кешировать, не делать тяжёлую работу в каждом кадре без нужды.
4. **Совместимость:** сохранить публичный API `MetroData` (`lines`, `lineSummaries`, `lineById`, `stationById`, `stationByApiId`, `searchStations`, `interchangeNames`) и существующие тесты; новые тесты — в `app/src/test/java/com/mapsd3/metro/` и/или `CoreDataTest`.

## 3. Контракты

```kotlin
// com.mapsd3.metro
data class MetroCity(
    val id: String,                  // "moscow"
    val name: String,                // "Москва"
    val region: String,              // "Москва и Московская область"
    val bounds: MetroBounds,         // latMin..latMax, lonMin..lonMax
    val sourceId: String,            // "mosmetro-schema-v1"
    val isAvailable: Boolean,        // true только если реальная схема загружена
    val unavailableReason: String? = null,
)

data class MetroBounds(val latMin: Double, val latMax: Double, val lonMin: Double, val lonMax: Double) {
    fun contains(lat: Double, lon: Double): Boolean
}

interface MetroCitySource {
    val city: MetroCity
    fun lines(): List<MetroLine>            // из :core.MetroData / будущих источников
}

object MetroCityRegistry {
    val cities: List<MetroCity>
    fun byId(id: String): MetroCity?
    fun defaultCity(): MetroCity             // Москва
    fun sourceFor(cityId: String): MetroCitySource?
}

object MetroCityResolver {
    fun detect(lat: Double?, lon: Double?): MetroCity? // Москва по bbox; иначе null
}

// Политика читаемости (чистые функции, тестируются на JVM)
enum class MetroZoomTier { OVERVIEW, MID, DETAIL }
object MetroReadabilityPolicy {
    fun tierFor(zoom: Float): MetroZoomTier // <1.45 OVERVIEW; 1.45..2.15 MID; >=2.15 DETAIL
    fun shouldShowLabel(tier: MetroZoomTier, isInterchange: Boolean, isOnActiveLine: Boolean, isSelected: Boolean): Boolean
    fun lineAlpha(tier: MetroZoomTier, isActiveLine: Boolean, hasActiveLine: Boolean): Float
    fun lineWidthMultiplier(tier: MetroZoomTier, isActiveLine: Boolean, hasActiveLine: Boolean): Float
    fun labelPlacementPriority(isSelected: Boolean, isInterchange: Boolean, isOnActiveLine: Boolean): Int
}
```

**Визуальные правила:**
- **OVERVIEW (<1.45):** подписи скрыты (кроме выбранной станции/активной линии — по политике), линии рисуются тоньше; неактивные линии при выбранной активной — приглушены (alpha ≈ 0.25–0.45); пересадочные узлы показываются одним компактным хаб-маркером (белая/контрастная обводка + цвет(а) линий), а не нагромождением кружков. В шапке/подсказке — «Увеличьте схему, чтобы увидеть станции» (или аналог).
- **MID (1.45–2.15):** подписи пересадочных узлов и выбранной/активной линии с halo; остальные — по мере места (collision avoidance).
- **DETAIL (≥2.15):** подписи всех станций активной линии и пересадочных узлов, у остальных — если не пересекаются; halo обязателен.
- **Halo подписей:** рисуется в 2 прохода (stroke/outline цветом фона/контрастным цветом, затем основной текст); на тёмной теме — тёмный halo + светлый текст, на светлой — светлый halo + тёмный текст. Подписи не должны сливаться с линиями.
- **Линии:** на тёмной теме цвета линий осветляются/поднимаются по контрасту или добавляется светлая/тёмная подложка (casing) под линию; на светлой — тёмная/белая подложка. Контраст линии к фону — не ниже 3:1 (проверить для всех 22 цветов на обеих темах; для очень светлых линий — обводка).
- **Пересадки/разводка:** для станций одного пересадочного узла (одинаковое имя / общий `lines`) подписи не дублируются: одна подпись на узел; узел рисуется как хаб (несколько цветных сегментов/колец или белый круг с цветной обводкой); hit-test по узлу выбирает ближайшую станцию с учётом визуального смещения; выбранная станция показывает линию/станцию в карточке.
- **Коды линий:** бейджи `number` (1…12, 8А, 14, 15, 16, 17, D1…D4А) — с контрастным текстом `line.textColor`, читаемые на чипах, в карточке линии/станции; для 3-символьных кодов (D1/D4А/8А) — адаптивный размер шрифта или ширина бейджа, без обрезания.
- **Город:** в шапке `MetroScreen` — выбранный город (например, «Москва · 22 линии…»), кнопка/чип «Определить город» с геолокацией; при городе вне bbox — карточка-состояние «Схема метро для этого города пока не подключена» с действиями «Открыть Москву» / «Повторить определение». Выбор города сохраняется в `rememberSaveable`. `@Preview` без геолокации → Москва.
- **Тёмная/светлая тема:** все цвета берутся из `MaterialTheme.colorScheme` + цветов линий; жёстко зашитых светлых фонов подписей быть не должно (кроме halo, зависящего от темы).

## 4. План работ

1. **P0 (сделано):** план и контракты (этот файл).
2. **P1:** `com.mapsd3.metro`: `MetroCity`, `MetroBounds`, `MetroCityRegistry` (Москва c `MosMetro` источником; заготовка для добавления городов), `MetroCityResolver`, `MetroReadabilityPolicy` + JVM-тесты.
3. **P2:** `MetroMap.kt`: зум-слои, halo подписей, collision avoidance, casing/contrast линий, хаб-маркеры пересадок и дедупликация подписей, hit-test; сохранить жесты и вызовы `onStationClick/onMapTap`.
4. **P3:** `MetroScreen.kt`: город в шапке, ручной выбор/«Определить город» через существующую геолокацию, состояние «город не подключён», карточки с читаемыми кодами линий; не ломать `BackHandler`, поиск, лист линии, live-поезда.
5. **P4:** тесты (`MetroUxTest`/`CoreDataTest`) + `@Preview`-проверка (если возможно, `android preview render` для `PreviewMetro` и `PreviewMetroLine`), обновить `docs/METRO_UX.md`.
6. **P5 (оркестратор):** интеграция с общим `AppViewModel`/навигацией при необходимости, QA, релиз `v1.3.0`.

## 5. Критерии приёмки

- `MetroCityResolver.detect()`: Москва внутри bbox (например, 55.7539, 37.6208), `null` вне (например, 59.9343, 30.3351 — Санкт-Петербург).
- В `OVERVIEW` на схеме нет массовых подписей станций и «каши» из 22 подписей; выбранная станция/линия читается.
- В `DETAIL` подписи станций активной линии читаемы, не пересекаются (collision avoidance), halo виден на светлой и тёмной темах.
- Все 22 линии различимы на фоне (casing/контраст), коды линий не обрезаются.
- Пересадочные узлы: одна подпись на узел, хаб-маркер, hit-test корректен.
- `./gradlew :core:test :app:testDebugUnitTest` проходит; существующие тесты `CoreDataTest`/`AppStateTest` не сломаны.
- В `@Preview` нет сетевых вызовов и падений; `MetroScreen` компилируется.
- Никаких выдуманных городов/линий/станций: кроме Москвы, только честное состояние «не подключено».

## 6. Статус реализации (30.12.2026)

**Реализовано (`metro-ux`):**
- `app/src/main/java/com/mapsd3/metro/`:
  - `MetroCity.kt` — `MetroBounds`, `MetroCity`, `MetroCitySource`, `MetroCityRegistry` (Москва — `mosmetro-schema-v1` → `MetroData.lines`; единственный подключённый город), `MetroCityResolver.detect()` (bbox 54.95…56.25 × 36.50…38.70; вне — `null`).
  - `MetroReadabilityPolicy.kt` — `MetroZoomTier` (OVERVIEW < 1.45, MID < 2.15, DETAIL ≥ 2.15), `shouldShowLabel`, `lineAlpha` (0.30 / 0.36 / 0.42 для неактивных при активной), `lineWidthMultiplier` (0.74 / 0.88 / 1.0, активная ×1.28), `labelPlacementPriority`; `MetroLineBadgePolicy` (fontScale 1.0 / 0.86 / 0.72, minWidth ×1.26 для 3-символьных кодов).
  - `MetroColorContrast.kt` — WCAG-контраст линий ≥ 3:1 на фоне светлой/тёмной темы, текст бейджей ≥ 4.5:1, `ensureContrast`, `textOn`, `mix`.
  - `MetroHubLayout.kt` — группировка станций в пересадочные узлы, одна подпись на узел, кольцевые смещения участников, `MetroHitPolicy.nearest` (hit-test с учётом смещения и приоритета активной линии).
  - `MetroBadges.kt` — composable `MetroLineBadge` с адаптивным размером и контрастным текстом.
- `MetroMap.kt`:
  - zoom-слои: OVERVIEW — подписи только у выбранной станции; MID — пересадки, активная линия, выбранная; DETAIL — все с collision avoidance (4 позиции, приоритеты по политике);
  - halo подписей в 2 прохода (8 смещений + основной текст) + мягкая подложка по теме, кеш `TextLayoutResult`;
  - casing/контраст линий, приглушение неактивных линий, толщина по tier;
  - хаб-маркеры с сегментированным кольцом по цветам линий, member-точки на MID/DETAIL; выбранная станция — пульс в отдельном `Canvas`;
  - параметр `lines: List<MetroLine> = MetroData.lines` (источник города из реестра).
- `MetroScreen.kt`:
  - город в шапке (`Москва · 22 линии · 448 станций · схема MosMetro`), чип выбора города (`DropdownMenu` по `MetroCityRegistry.cities`), кнопка «Определить город» через `rememberLocationAccess()` + `YandexLocationHolder` (таймаут 12 с, фолбэк на последнюю точку, понятные сообщения при отказе/вне bbox);
  - честное состояние «Схема метро для этого города пока не подключена» с действиями «Открыть Москву» / «Повторить определение»;
  - сохранены `BackHandler`, поиск, лист линии, live-поезда MosMetro (для других источников — честная заглушка), «На карте»;
  - все бейджи линий переведены на `MetroLineBadge`; данные — из `MetroCitySource`;
  - подсказка на OVERVIEW: «Увеличьте схему, чтобы увидеть станции и выбрать линию».
- `app/src/test/java/com/mapsd3/metro/MetroUxTest.kt` — 14 тестов: реестр/резолвер (Москва в bbox, СПб/Казань/границы/NaN → null, отсутствие выдуманных источников), политика читаемости, бейджи, контраст всех 22 линий на светлой/тёмной теме, хабы на реальных `MetroData` (448 записей ровно по одной, пересадки, «Охотный Ряд»), hit-test.

**Проверки:** `:app:testDebugUnitTest --tests "*MetroUxTest"` — 14/14; полный прогон `:core:test :app:testDebugUnitTest` — все тесты зелёные (см. отчёт QA). В `LocalInspectionMode` геолокация отключена, город по умолчанию — Москва.

**Не сделано/ограничения:** другие города, кроме Москвы, не подключены (нет проверенного источника в приложении — показывается честное состояние); `@Preview`-рендер после правок выполняется оркестратором; остался мелкий варнинг о локальном расширении `Rect.overlaps`, затеняемом членом класса; `docs/METRO_UX.md` обновлён этим разделом.
