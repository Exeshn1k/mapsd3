# Архитектура «mapsd3»

> **Обновление 1.4.0:** картографический слой по умолчанию — OSS (MapLibre + OSM, см. `docs/GEO_OSS_MIGRATION.md`); активная навигация идёт по реальной геолокации (`navigation/RouteTracker.kt`); вкладка `TRANSIT` удалена (`AppTab`: `MAP`, `ROUTE`, `METRO`), остановки/маршруты/метро интерактивны на карте (`ui/screens/TransitMapUi.kt`, `OssMapScreen.kt`); в `MetroScreen`/`MetroMap` — классическая светлая схема. Часть разделов ниже описывает исторические версии 1.1–1.2 (офлайн-демо, `LiveTransit`, Yandex MapKit) и оставлена для контекста.

Документ описывает фактическое устройство проекта: модули, слои, состояние, алгоритмы live-фида, отрисовку карты и метро, темы и путь переноса на iOS/KMP. Все имена файлов и функций соответствуют коду в репозитории.

---

## 1. Принципы

- **Гибрид: онлайн-слой Яндекса + офлайн-ядро + реальные API транспорта.** С версии 1.1.0 приложение умеет работать с Yandex MapKit (карта России, поиск, маршруты, пробки, геолокация), если в сборке есть ключ MapKit и включён переключатель «Яндекс Карты (онлайн)». С версии 1.2.0 транспорт и метро используют реальные публичные API (`app/src/main/java/com/mapsd3/transport`: ORGP Санкт-Петербурга, Московский транспорт, MosMetro), а схема метро генерируется из официальной схемы MosMetro; см. [`TRANSPORT_DATA.md`](TRANSPORT_DATA.md). Прежняя локальная симуляция `LiveTransit` удалена. Без ключа MapKit работает офлайн-режим: статичные данные лежат в `:core` как неизменяемые списки. Онлайн-слой карт изолирован в `ui/yandex` и не проникает в `:core`.
- **Чистое ядро.** Модуль `:core` — обычный Kotlin/JVM без Android-зависимостей. Его можно запускать в JVM-тестах, экспортировать в JSON и повторить на Swift.
- **Один источник истины для состояния.** Настройки, избранное и кросс-экранные переходы живут в `AppViewModel`; экраны хранят только локальное UI-состояние (`rememberSaveable`).
- **Один Activity, навигация состоянием.** `MainActivity` выставляет `MapsD3App`, а переключение вкладок — это `Crossfade` по `vm.selectedTab`. Navigation Compose, фрагментов и DI-фреймворков нет.
- **Кастомизированный Material 3 Expressive.** Тема, движение, формы и типографика задаются в `ui/theme/Theme.kt`; карта и метро рисуются на `Canvas` и используют цвета, производные от `ColorScheme`.

---

## 2. Модули и слои

```text
:app (Android, Compose)
 ├─ MapsD3Application, MainActivity, MapsD3App — ключ/инициализация MapKit, точка входа и каркас
 ├─ AppViewModel, PreferencesStore    — состояние и персистентность
 ├─ ui/theme                           — темы, палитры, формы, motion
 ├─ ui/screens + ui/components        — офлайн-экраны (и обёртки онлайн/офлайн) и элементы
 ├─ ui/yandex                          — онлайн-слой Yandex MapKit (карта, поиск, маршруты, геолокация)
 ├─ ui/map                             — CityMap, MetroMap, MapStyle (офлайн)
 └─ ui/preview                         — 15 @Preview (12 офлайн + 3 онлайн)
        │  зависит от
        ▼
Yandex MapKit 4.45.0-full (com.yandex.android:maps.mobile) — только из ui/yandex, MapsD3Application, MainActivity
:core (чистый Kotlin/JVM)
 ├─ data/MapData                       — карта, места, генератор маршрутов
 ├─ data/MetroData                     — линии, станции, сводки, поиск
 ├─ data/TransitData                   — остановки, маршруты, расписания, старые departures
 ├─ data/LiveTransit                   — детерминированный live-фид
 └─ export/IosDataExporter             — JSON для iOS

tools/generate-themes.mjs (Node)  →  ThemePalettes.kt, docs/design-tokens.json, ios/Resources/DesignTokens.json
ios/MapsD3 (Swift Package)   ←  ios/Resources/*.json (экспорт из :core) + DesignTokens.json
```

| Модуль / каталог | Тип | Зависимости | Назначение |
| --- | --- | --- | --- |
| `:core` | Kotlin/JVM, плагин `kotlin.jvm` 2.4.21 | только JUnit для тестов | Данные, поиск, генерация маршрутов, live-фид, экспорт JSON |
| `:app` | Android application, AGP 9.5.3 | `:core`, AndroidX, Compose BOM 2026.12.00, Material 3 1.5.0, icons-extended, Yandex MapKit `4.45.0-full` | UI, состояние, темы, Canvas-карты, онлайн-слой Яндекса, превью |
| `tools/` | Node.js (ESM) | `@material/material-color-utilities` 0.2.7 | Генерация 36 цветовых схем и токенов |
| `ios/` | Swift Package (iOS 17+) | Foundation, SwiftUI | Заготовка iOS-приложения, потребляет JSON из `ios/Resources` |

### Слои внутри `:core`

1. **Статические данные** — `MapData` (38 мест, 25 дорог, 8 парков, 97 кварталов, 5 водоёмов), `MetroData` (14 линий, 156 записей станций), `TransitData` (28 остановок, 10 маршрутов). Инициализируются один раз при первом обращении к `object`.
2. **Производные вычисления** — поиск (`searchPlaces`, `searchStops`, `searchStations`), фильтрация (`placesByCategory`, `routesForStop`), расписания (`scheduleForRoute`), генерация маршрутов (`routes`, `navRouteById`), live-фид (`LiveTransit`).
3. **Экспорт** — `IosDataExporter.kt` (точка входа `main`) пишет `metro.json`, `transit.json`, `map-data.json` в каталог из аргумента (по умолчанию `../ios/Resources`); Gradle-задача `:core:exportIosData` передаёт `ios/Resources`.

### Слои внутри `:app`

| Пакет | Файлы | Ответственность |
| --- | --- | --- |
| корень | `MapsD3Application.kt`, `MainActivity.kt`, `MapsD3App.kt`, `AppViewModel.kt`, `PreferencesStore.kt` | Регистрация ключа и инициализация MapKit, вход, каркас, состояние, персистентность |
| `ui/theme` | `Theme.kt`, `ThemePresets.kt`, `ThemePalettes.kt` | `MapsD3Theme`, 6 пресетов, 36 сгенерированных схем |
| `ui/map` | `CityMap.kt`, `MapStyle.kt`, `MetroMap.kt` | Камера, Canvas-карта города, 4 стиля, Canvas-схема метро |
| `ui/screens` | `MapScreen.kt`, `NavigatorScreen.kt`, `TransportScreen.kt`, `LiveTransitTab.kt`, `MetroScreen.kt`, `SettingsSheet.kt`, `PlaceSearchSheet.kt` | Четыре вкладки и листы; `MapScreen`/`NavigatorScreen` — обёртки, выбирающие онлайн- или офлайн-экран |
| `ui/yandex` | `YandexConfig.kt`, `YandexMap.kt`, `YandexSearch.kt`, `YandexRouting.kt`, `YandexLocation.kt`, `OnlineMapScreen.kt`, `OnlineNavigatorScreen.kt`, `OnlineSearchSheet.kt` | Онлайн-слой Yandex MapKit: конфиг и модели, Compose-обёртка карты и контроллер, поиск, маршрутизация, геолокация, экраны (см. раздел 12) |
| `ui/components` | `MapsD3Components.kt`, `UiHelpers.kt` | `BrandMark`, `ScreenHeader`, `RouteBadge`, `ModeChip`, `LiveDot`, `InfoPill`, `RatingPill`, `ExpressiveCard`, `LabelValue`, `SectionHeader`; иконки, `pluralRu`, `onColor()` |
| `ui/preview` | `PreviewGallery.kt` | 15 `@Preview` для Android Studio / CLI (12 офлайн + 3 онлайн с заглушкой карты) |

---

## 3. Поток данных

```mermaid
flowchart LR
    subgraph CORE[":core — чистый Kotlin/JVM"]
        MD["MapData<br/>места, дороги, routes()"]
        MET["MetroData<br/>линии, станции, поиск"]
        TR["TransitData<br/>остановки, маршруты, расписания"]
        LT["LiveTransit<br/>vehiclesAt / stopArrivals"]
        EXP["IosDataExporter"]
        MD --> EXP
        MET --> EXP
        TR --> EXP
    end

    subgraph APP[":app — Android UI"]
        VM["AppViewModel<br/>настройки, избранное, pending*"]
        PS["PreferencesStore<br/>SharedPreferences / InMemory"]
        APPUI["MapsD3App<br/>ShortNavigationBar / NavigationRail"]
        MAP["MapScreen"]
        NAV["NavigatorScreen<br/>NavigationActiveView"]
        TRS["TransportScreen<br/>StopBoardSheet, RouteDetailSheet"]
        LIVE["LiveTransitTab"]
        MTR["MetroScreen + MetroMap"]
        SET["SettingsSheet<br/>PlaceSearchSheet"]
        TH["MapsD3Theme<br/>ThemePalettes"]
    end

    SP["System clock<br/>epochSeconds / minuteOfDay"]
    RES["SharedPreferences<br/>mapsd3_prefs"]
    JSON["ios/Resources/*.json"]
    GEN["tools/generate-themes.mjs"]

    VM <--> PS
    PS --> RES
    APPUI --> VM
    APPUI --> MAP & NAV & TRS & MTR
    TRS --> LIVE
    NAV --> MAP
    SET --> VM
    MAP --> MD & TR & LT
    MAP --> VM
    MTR --> MET & VM
    NAV --> MD
    TRS --> TR & LT
    LIVE --> LT & TR
    SP --> MAP & NAV & TRS & LIVE
    VM --> TH
    GEN --> TH
    GEN --> JSON
    MET --> EXP
    MD --> EXP
    TR --> EXP
    EXP --> JSON
```

Схема выше показывает офлайн-ядро и общие экраны; онлайн-слой (`ui/yandex` → Yandex MapKit) подключается к вкладкам «Карта» и «Маршрут» через обёртки `MapScreen`/`NavigatorScreen` и подробно разобран в разделе 12.

Ключевые потоки:

- **Онлайн-режим.** `MapScreen`/`NavigatorScreen` при `!LocalInspectionMode && YandexConfig.hasApiKey && vm.onlineMapsEnabled` рисуют `OnlineMapScreen`/`OnlineNavigatorScreen`. Карта и маршруты идут через `YandexMapController` и `YandexRouteController` (MapKit), поиск — через `YandexSearchController`; выбранный на карте пункт передаётся в планировщик через `vm.openOnlineRoute(...)` → `pendingOnlineDestination` → `consumeOnlineDestination()`. При выключенном переключателе или отсутствии ключа — прежние офлайн-экраны.
- **Настройки.** `SettingsSheet` вызывает методы `AppViewModel` (`updateTheme`, `updateThemeMode`, `updateContrast`, `updateDynamicColor`, `updateMapStyle`, `updateTraffic`, `updateStops`, `updateOnlineMaps`, `resetAppearance`). ViewModel обновляет `mutableStateOf`-поле и сразу пишет в `PreferencesStore`. `MapsD3Theme` читает `themeId`, `darkTheme`, `contrast`, `dynamicColor`.
- **Избранное.** `toggleFavoritePlace / Stop / Route` обновляют `Set<String>` в ViewModel и `SharedPreferences`; списки и карточки перечитывают набор при перерисовке.
- **Живое время.** Экраны (`MapScreen`, `LiveTransitTab`, `StopBoardSheet`, `RouteDetailSheet`, `TransportScreen` в списках) запускают цикл `delay(1000)` и обновляют `nowSeconds`; из него заново вычисляются `LiveTransit.vehiclesAt(...)`, `stopArrivals(...)` или `vehiclesForRoute(...)`. В `TransportScreen` списки обновляются раз в 5 секунд, пока открыта не вкладка «Онлайн».
- **Кросс-экранные переходы.** Экран-источник вызывает метод `vm.openRouteTo / requestMapFocus / openTransitStop / openLiveVehicle / openLiveRoute`, который выставляет `pending*` и переключает `selectedTab`. Экран-приёмник в `LaunchedEffect(pending...)` забирает запрос и вызывает `consume*`.
- **Темы и данные для iOS.** `tools/generate-themes.mjs` пишет `ThemePalettes.kt`, `docs/design-tokens.json`, `ios/Resources/DesignTokens.json`; `:core:exportIosData` пишет остальные JSON в `ios/Resources`; `ios/scripts/sync-resources.mjs` копирует их в таргет `MapsD3Kit`.

---

## 4. Состояние и навигация

### 4.1. Точка входа

`MapsD3Application` (`app/src/main/java/com/mapsd3/MapsD3Application.kt`, указан в манифесте как `android:name=".MapsD3Application"`):

- в `onCreate()` при `YandexConfig.hasApiKey` вызывает `MapKitFactory.setApiKey(YandexConfig.apiKey)`; без ключа нативный SDK не трогается.

`MainActivity` (`app/src/main/java/com/mapsd3/MainActivity.kt`):

1. `enableEdgeToEdge()` — контент рисуется под системными панелями;
2. при `YandexConfig.hasApiKey` — `MapKitFactory.initialize(this)` до Compose (загружает нативные библиотеки MapKit до первого `MapView`);
3. `viewModelFactory { initializer { AppViewModel(SharedPreferencesStore(applicationContext)) } }`;
4. `setContent { MapsD3App(vm = vm) }`.

В манифесте `configChanges` включает `orientation|screenSize|screenLayout|keyboardHidden|uiMode|density|fontScale|smallestScreenSize`, `windowSoftInputMode="adjustResize"`. Объявлены разрешения `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_COARSE_LOCATION`, `ACCESS_FINE_LOCATION` (нужны онлайн-слою; геолокация запрашивается в рантайме только по действию пользователя). Транзитивные зависимости MapKit добавляют в объединённый манифест `ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE`, `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`.

### 4.2. AppViewModel

`AppViewModel(private val store: PreferencesStore) : ViewModel()` — единственный источник истины для пользовательских настроек и переходов.

| Поле | Тип | По умолчанию | Ключ в `mapsd3_prefs` |
| --- | --- | --- | --- |
| `themeId` | `String` | `"emerald"` | `theme_id` |
| `themeMode` | `ThemeMode` (`SYSTEM`, `LIGHT`, `DARK`) | `SYSTEM` | `theme_mode` (имя enum) |
| `contrast` | `ContrastLevel` (`STANDARD`, `MEDIUM`, `HIGH`) | `STANDARD` | `contrast` (0/1/2 = `value`) |
| `dynamicColor` | `Boolean` | `false` | `dynamic_color` |
| `mapStyle` | `MapStyleMode` (`AUTO`, `CITY`, `NIGHT`, `SCHEMA`) | `AUTO` | `map_style` (ordinal) |
| `trafficOnMap` | `Boolean` | `true` | `traffic_on_map` |
| `stopsOnMap` | `Boolean` | `true` | `stops_on_map` |
| `onlineMapsEnabled` | `Boolean` | `true` | `online_maps_enabled` |
| `favoritePlaces` | `Set<String>` | пусто | `favorite_places` |
| `favoriteStops` | `Set<String>` | пусто | `favorite_stops` |
| `favoriteRoutes` | `Set<String>` | пусто | `favorite_routes` |

UI-состояние без персистентности: `selectedTab: AppTab` (по умолчанию `MAP`), `settingsOpen: Boolean`, `navigationActive: Boolean`, `pendingOnlineDestination: OnlineEndpoint?` (пункт назначения с онлайн-карты для онлайн-планировщика; ставится `openOnlineRoute(destination)`, сбрасывается `consumeOnlineDestination()`).

`onlineMapsEnabled` включается/выключается через `updateOnlineMaps(enabled)`; итоговое решение «онлайн или офлайн» принимают обёртки экранов с учётом `YandexConfig.hasApiKey` (см. раздел 12.2).

`resetAppearance()` сбрасывает только оформление (тему на `emerald`, режим `SYSTEM`, контраст `STANDARD`, `dynamicColor = false`, стиль карты `AUTO`) и не трогает избранное, пробки, транспорт на карте и `onlineMapsEnabled`.

`PreferencesStore` (`PreferencesStore.kt`) — маленький интерфейс из 8 методов (`getString/putString`, `getBoolean/putBoolean`, `getInt/putInt`, `getStringSet/putStringSet`). Реализации:

- `SharedPreferencesStore(context)` — файл `mapsd3_prefs`, запись через `apply()`;
- `InMemoryPreferencesStore()` — для `@Preview` и JVM-тестов.

### 4.3. Вкладки и каркас

`AppTab` (`AppViewModel.kt`): `MAP` («Карта»), `ROUTE` («Маршрут»), `TRANSIT` («Транспорт»), `METRO` («Метро»). У каждой вкладки есть пара иконок: `Icons.Rounded.*` для выбранной и `Icons.Outlined.*` для невыбранной.

`MapsD3App` (`ui/MapsD3App.kt`):

- вычисляет `darkTheme` из `themeMode` и `isSystemInDarkTheme()`;
- оборачивает всё в `MapsD3Theme(...)`;
- в `BoxWithConstraints` проверяет `maxWidth >= 720.dp`:
  - **широкий экран** — `Row` с `NavigationRail` (шапка — `BrandMark(44.dp, onClick = { vm.settingsOpen = true })`) и контентом справа;
  - **телефон** — `Column` с контентом и `ShortNavigationBar` снизу;
- если `vm.navigationActive == true`, рисуется только полноэкранный `CurrentScreen` без навигационных панелей;
- `CurrentScreen` переключает вкладки через `Crossfade(animationSpec = spring(dampingRatio = 1f, stiffness = 380f))`;
- `SettingsSheet` показывается поверх по `vm.settingsOpen`.

`NavigatorScreen` сбрасывает `vm.navigationActive = false` в `DisposableEffect(Unit) { onDispose { ... } }`, а `NavigationActiveView` перехватывает системную кнопку «Назад» через `BackHandler(onBack = onFinish)`.

### 4.4. Кросс-экранные запросы (`pending*`)

Все переходы одноразовые: приёмник обязан вызвать `consume*`, иначе запрос сработает повторно при возврате на вкладку.

| Поле | Метод-источник | Кто и зачем выставляет | Кто потребляет и что делает |
| --- | --- | --- | --- |
| `pendingDestinationId: String?` | `openRouteTo(placeId)` → `selectedTab = ROUTE` | Карточка места на карте (`PlacePreviewCard`, кнопка «Маршрут») | `NavigatorScreen`: ставит `toId = placeId` (если совпадает с `fromId`, меняет пункты местами), закрывает пикер, вызывает `consumeDestination()` |
| `pendingMapFocus: MapFocusRequest?` | `requestMapFocus(x, y, title, subtitle)` → `selectedTab = MAP` | Карточка станции метро (`MetroStationCard`, кнопка «На карте»); содержит `token = System.currentTimeMillis()` | `MapScreen`: сбрасывает выбранные карточки, ставит `focusedStation`, летит камерой `focusOn(x, y, 2.1f, -0.08f)`, вызывает `consumeMapFocus(token)`; станция рисуется маркером `START` с подписью |
| `pendingStopId: String?` | `openTransitStop(stopId)` → `selectedTab = TRANSIT` | Кнопка «Расписание» в `StopPreviewCard` на карте | `TransportScreen`: сбрасывает поиск/фильтр, открывает вкладку «Остановки» и `StopBoardSheet(stopId)`, вызывает `consumeStop()` |
| `pendingLiveVehicleId: String?` | `openLiveVehicle(vehicleId)` → `selectedTab = TRANSIT` | `VehiclePreviewCard` на карте (кнопка «Отслеживать») | `TransportScreen`: переключает на вкладку «Онлайн», передаёт `targetVehicleId` в `LiveTransitTab`; тот выбирает машину, включает слежение и наводит камеру, вызывает `onTargetConsumed()` → `consumeLiveVehicle()` |
| `pendingLiveRouteId: String?` | `openLiveRoute(routeId)` → `selectedTab = TRANSIT` | `RouteDetailSheet` (кнопка слежения за маршрутом) | `TransportScreen` → `LiveTransitTab`: выбирает первую машину маршрута, включает слежение, вызывает `consumeLiveRoute()` |
| `pendingOnlineDestination: OnlineEndpoint?` | `openOnlineRoute(destination)` → `selectedTab = ROUTE` | Карточка места («Маршрут») и карточка города («Маршрут сюда») на `OnlineMapScreen` | `OnlineNavigatorScreen`: в `LaunchedEffect(vm.pendingOnlineDestination)` ставит пункт в «Куда», вызывает `consumeOnlineDestination()` |

В `MapScreen` запрос `pendingMapFocus` обрабатывается по `focus?.token`: новый запрос с тем же токеном не перезапустит эффект, а новый `token` (миллисекунды) — перезапустит.

### 4.5. Локальное состояние экранов

| Экран | Состояние (`rememberSaveable`, если не указано иное) |
| --- | --- |
| `MapScreen` | `selectedPlaceId`, `selectedStopId`, `selectedVehicleId`, `selectedCategory`, `searchOpen`; камера `MapCameraState(initialZoom = 1.62f)`, `focusedStation`, `nowSeconds` |
| `NavigatorScreen` | `fromId` (`red-square`), `toId` (`zaryadye-park`), `modeName` (`CAR`), `selectedRouteId`; `allRoutes`, `isSearching`, `pickerTarget`, `activeRoute`; камера `MapCameraState(1.6f)` |
| `NavigationActiveView` | `progress`, `stepIndex`; камера `MapCameraState(2.2f)` |
| `TransportScreen` | `tab` (0 — Остановки, 1 — Маршруты, 2 — Онлайн), `query`, `modeName`; `selectedStopId`, `selectedRouteId`, `liveTargetVehicleId`, `liveFollowRouteId`; `listTick` (обновление списков раз в 5 с) |
| `LiveTransitTab` | `selectedVehicleId`, `followVehicle`; камера `MapCameraState(1.72f)`, `nowSeconds` |
| `MetroScreen` | `activeLineId`, `selectedStationId` (могут прийти из превью), `searchOpen`, `lineSheetId`; камера `MapCameraState(1.28f)` |
| `SettingsSheet` | состояние берёт из `vm`; лист `ModalBottomSheet` |
| `OnlineMapScreen` | `searchOpen`, `selectedPlace`, `selectedCity`, `showTraffic` (стартует из `vm.trafficOnMap`), `pendingLocationFocus`; камера — `YandexMapController` |
| `OnlineNavigatorScreen` | `from`, `to` (по умолчанию «Моё местоположение» → Санкт-Петербург, Дворцовая площадь), `modeName` (`DRIVING`), `pickerTarget`, `routes`, `selectedRouteId`, `loading`, `error`, `retryNonce`, `activeRoute`; `YandexRouteController`, `YandexMapController` |
| `OnlineNavigationActiveView` | `progress` (+0,0036 каждые 130 мс), `stepIndex`; `YandexMapController` следует за маркером «Я» |
| `OnlineSearchSheet` | `query`, `results`, `loading`, `error`, `searched`, `searchNonce`; `YandexSearchController` |

В `NavigatorScreen` при `LocalInspectionMode` (режим превью) маршруты считаются синхронно и без задержки; в обычном режиме между сменой точек/режима и результатом показывается `LoadingRoutesCard` с `ContainedLoadingIndicator` и `delay(360)`.

---

## 5. Live-фид

Файл: `core/src/main/kotlin/com/mapsd3/data/LiveTransit.kt`.

### 5.1. Модели

```kotlin
data class LiveVehicle(
    val id: String,                 // "<routeId>#0" или "<routeId>#1"
    val routeId: String, val routeNumber: String, val routeName: String,
    val mode: TransitMode, val color: Long,
    val x: Float, val y: Float,     // мировые координаты 0..1000 × 0..760
    val destination: String, val destinationStopId: String,
    val nextStopId: String, val nextStopName: String,
    val etaNextStopMinutes: Int, val etaDestinationMinutes: Int,
    val progress: Float,            // 0..1 вдоль полилинии в текущем направлении
    val directionForward: Boolean,
    val speedKmh: Int, val occupancyPercent: Int,
)

data class StopArrival(
    val stopId: String, val routeId: String, val routeNumber: String, val routeName: String,
    val mode: TransitMode, val color: Long, val destination: String,
    val vehicleId: String, val etaMinutes: Int, val clockTime: String,
    val followingTimes: List<String>, // два следующих рейса
    val isLive: Boolean = true,
)
```

### 5.2. Константы и геометрия

| Константа | Значение | Смысл |
| --- | --- | --- |
| `HALF_CYCLE_SECONDS` | `120.0` (public) | Время прохождения маршрута в одну сторону; полный цикл туда-обратно — 240 с |
| `WORLD_UNITS_PER_MINUTE` | `15.0` (private) | Скорость для расчёта ETA в условных единицах карты за минуту (≈ 210 м/мин ≈ 12,6 км/ч, если 1 единица ≈ 14 м) |
| `MAX_STOP_ETA_MINUTES` | `30` (private) | Верхняя граница ETA на табло |

Маршрут задан списком id остановок `TransitRoute.stops`; полилиния — координаты этих остановок. Для каждой полилинии один раз на вызов считается массив накопленных длин `cumulative` (евклидово расстояние между соседними точками) и полная длина `total`.

### 5.3. Движение машин: `vehiclesAt(epochSeconds)`

Для каждого маршрута (индекс `routeIndex` в `TransitData.allRoutes()`, всего 10) создаются две машины (`vehicleIndex = 0` и `1`). Для каждой:

```text
period = 2 * HALF_CYCLE_SECONDS                       = 240 с
phase  = (routeIndex * 47 + vehicleIndex * 120) mod 240
t      = (((epochSeconds + phase) mod 240) + 240) mod 240 / 120   ∈ [0, 2)
forward = t <= 1.0
progress = (forward ? t : 2.0 - t).coerceIn(0.0, 1.0)
```

- При `t = 0` машина в начале полилинии, при `t = 1` — в конце (конечная остановка), затем `forward` меняется на `false`, и `progress` идёт обратно к 0. Машины `#0` и `#1` сдвинуты по фазе на 120 с, поэтому всегда движутся навстречу друг другу.
- Сдвиг `routeIndex * 47` разводит маршруты по фазе, чтобы машины не стартовали синхронно.
- Позиция: `travelled = progress * total`; находится сегмент `i`, где `cumulative[i+1] - cumulative[i]` покрывает остаток пути, и выполняется линейная интерполяция между точками `path[i]` и `path[i+1]`.

**Следующая остановка и конечная.** Допуск `tol = 0.75` единицы:

- в прямом направлении `nextIdx` — первая остановка с `cumulative[k] > travelled + tol`, иначе последняя; конечная — последняя остановка маршрута;
- в обратном — последняя остановка с `cumulative[k] < travelled - tol`, иначе первая; конечная — первая остановка маршрута.

**ETA.** `etaNext = |cumulative[nextIdx] - travelled|`, `etaDest = forward ? total - travelled : travelled`; минуты — `ceil(max(0, расстояние) / 15.0)`, для следующей остановки минимум 0, для конечной — минимум 1.

**Скорость (отображаемая).** База по виду транспорта: `BUS 27`, `TRAM 22`, `TROLLEYBUS 24`, `ELECTRIC_BUS 26`, `METRO 42`, `MCC 38`; плюс `4 * sin(epochSeconds / 7.0 + routeIndex * 1.3 + vehicleIndex * 2.1)`, округление и ограничение `16..38` км/ч. Это атрибут для карточки, на движение и ETA он не влияет (ETA считается от константной скорости 15 ед./мин).

**Загрузка.** `occupancy = (28 + ((routeIndex * 17 + vehicleIndex * 31) mod 35) + slot * 2)`, где `slot = ((epochSeconds / 25) + routeIndex * 3 + vehicleIndex * 5) mod 11`; результат ограничен `15..96` %. Загрузка меняется ступенчато каждые 25 с.

### 5.4. Табло остановки: `stopArrivals(stopId, epochSeconds, minuteOfDay, limit = 12)`

Для каждой линии, проходящей через остановку (`TransitData.routesForStop(stopId)`):

1. Проверяются обе машины маршрута. Целевая точка — индекс остановки в `route.stops`, её расстояние от начала `targetDistance = cumulative[targetIndex]`.
2. Остаток пути до остановки: вперёд `targetDistance - progress * total`, назад `progress * total - targetDistance`.
3. Машина считается приближающейся, если `remaining >= -0.75` (уже прошедшие остановку не учитываются). ETA: `ceil(max(remaining, 0) / 15.0)`, ограничение `0..30`.
4. Выбирается кандидат с минимальным ETA (его `vehicleId`, пункт назначения и id конечной остановки).
5. Если обе машины только что прошли остановку, применяется детерминированная заглушка «следующая машина уже в пути»:
   ```text
   seed = (route.id.hashCode() * 31 + stopId.hashCode()) and 0x7fffffff
   eta  = 2 + seed mod max(1, route.intervalMinutes)
   vehicleId = "<routeId>#<seed mod 2>"
   destination = первая остановка маршрута
   ```
6. `clockTime = formatClock(minuteOfDay + eta)`; `followingTimes = [formatClock(minuteOfDay + eta + interval), formatClock(minuteOfDay + eta + 2 * interval)]`, где `interval = max(1, route.intervalMinutes)`.
7. Список сортируется по `(etaMinutes, routeNumber)` и обрезается до `limit` (по умолчанию 12).

`formatClock(minuteOfDay)` нормализует минуты по модулю 1440 (корректно обрабатывает отрицательные значения) и возвращает `ЧЧ:ММ`.

### 5.5. Дополнительные функции

- `vehicleById(id, epochSeconds)` — линейный поиск по результату `vehiclesAt`;
- `vehiclesForRoute(routeId, epochSeconds)` — фильтр `vehiclesAt` по маршруту (всегда 2 машины);
- `routePoints(route)` — полилиния маршрута по координатам остановок (используется для отрисовки в `LiveTransitTab`);
- `formatClock(minuteOfDay)` — публичное форматирование времени.

### 5.6. Почему фид детерминирован

- В `LiveTransit` нет `Random`, `System.currentTimeMillis()` или изменяемого состояния: результат — чистая функция от `epochSeconds`, `minuteOfDay` и неизменяемых данных `TransitData`.
- Хеши считаются детерминированно (`String.hashCode()` и фиксированные множители), без зависимости от локали и порядка обхода.
- Один и тот же момент времени даёт одинаковые координаты, ETA и порядок строк на Android, в JVM-тестах и в iOS-порте `LiveFeed.swift`.
- Часы передаёт вызывающий код: экраны используют `System.currentTimeMillis() / 1000L`, а `minuteOfDay` — из `Calendar.getInstance()`. Поэтому после возврата из фона или смены часового пояса картина сразу согласуется с новым временем.

### 5.7. Где сейчас вызывается фид

| Файл | Вызов | Зачем |
| --- | --- | --- |
| `MapScreen.kt` | `LiveTransit.vehiclesAt(nowSeconds)` | 5 машин на обзорной карте, выбранная машина |
| `MapScreen.kt` | `LiveTransit.vehicleById(vehicleId, nowSeconds)` | `VehiclePreviewCard` |
| `LiveTransitTab.kt` | `vehiclesAt`, `vehicleById`, `vehiclesForRoute`, `routePoints`, `formatClock` | Карта 20 машин, переходы по `targetVehicleId` / `targetRouteId`, часы |
| `TransportScreen.kt` | `LiveTransit.stopArrivals(stop.id, now, minute, 1)` | Ближайший рейс в строке остановки |
| `TransportScreen.kt` (`StopBoardSheet`) | `stopArrivals(stopId, nowSeconds, minuteOfDay, 12)` | Полное табло остановки |
| `TransportScreen.kt` (`RouteDetailSheet`) | `vehiclesForRoute(routeId, nowSeconds)` | Блок «На линии прямо сейчас» |
| `TransportScreen.kt` (`StopCard`) и `MapScreen.kt` (`StopPreviewCard`) | `TransitData.departuresForStop(stopId, 2)` | Короткий список ближайших рейсов (старый детерминированный генератор `TransitData`, не `LiveTransit`) |

### 5.8. Замена live-фида на backend

Модели `LiveVehicle` и `StopArrival` уже разделяют UI и источник данных. Минимальный путь миграции:

1. Ввести в `:core` (или в общем KMP-модуле) интерфейс репозитория с теми же сигнатурами, что у `LiveTransit`:
   ```kotlin
   interface LiveTransitRepository {
       fun vehicles(): List<LiveVehicle>                 // или Flow<List<LiveVehicle>>
       fun vehicle(id: String): LiveVehicle?
       fun vehiclesForRoute(routeId: String): List<LiveVehicle>
       fun stopArrivals(stopId: String, minuteOfDay: Int, limit: Int = 12): List<StopArrival>
   }
   ```
2. Реализовать `RemoteLiveTransitRepository`: REST для снимка состояния и табло, WebSocket/SSE для потока позиций; ETA и `clockTime` либо приходят с сервера, либо считаются на клиенте по тем же правилам.
3. Хранить поток в `AppViewModel` (например, `StateFlow<LiveFeedState>`) и передавать в экраны вместо прямых вызовов `LiveTransit.*`; секундный тикер оставить только для часов и плавной интерполяции между сообщениями сервера.
4. Оставить `LiveTransit` как офлайн-фолбэк и эталон для тестов: при отсутствии сети репозиторий возвращает `LiveTransit.vehiclesAt(now)`.

Точки замены по экранам: `MapScreen.kt` (строки с `vehiclesAt` / `vehicleById`), `LiveTransitTab.kt`, `TransportScreen.kt` (`stopArrivals`, `vehiclesForRoute`). Для маршрутов аналогично заменяется `MapData.routes(fromPlaceId, toPlaceId)` на репозиторий маршрутизации, возвращающий те же `NavRoute` / `RouteStep`.

---

## 6. Карта и камера

Файлы: `ui/map/CityMap.kt`, `ui/map/MapStyle.kt`, `ui/map/MetroMap.kt`, `ui/screens/LiveTransitTab.kt`.

### 6.1. Мировые координаты

- Мир — прямоугольник **1000 × 760** (`MapCameraState.WORLD_WIDTH = 1000f`, `WORLD_HEIGHT = 760f`, `MapData.MAP_WIDTH/HEIGHT`), центр `(500, 380)`, начало координат — левый верхний угол: X растёт с запада на восток, Y — с севера на юг.
- Одна условная единица ≈ **14 м** (`MapData.METERS_PER_UNIT = 14.0`); в `NearbyCard` расстояния считаются как `hypot(...) * 14.0`.
- Городская карта, метро и live-карта используют одну и ту же камеру `MapCameraState` и одну систему координат, поэтому станция метро с координатами из `MetroData` может быть показана на городской карте.

### 6.2. Преобразования камеры

`MapCameraState` (`@Stable class`, `CityMap.kt`):

| Параметр | Значение |
| --- | --- |
| `zoom` | текущий масштаб; `MIN_ZOOM = 0.9f`, `MAX_ZOOM = 6f` |
| `offset` | сдвиг центра мира в пикселях экрана |
| `viewport` | `IntSize` — размер области карты, обновляется в `onSizeChanged` |

```text
baseScale(vp) = min(vp.width / 1000, vp.height / 760)          // «вписать весь мир»
s = baseScale(vp) * zoom

worldToScreen(x, y) = (vp.width/2 + offset.x + (x - 500) * s,
                       vp.height/2 + offset.y + (y - 380) * s)

screenToWorld(px, py) = ((px - vp.width/2 - offset.x) / s + 500,
                         (py - vp.height/2 - offset.y) / s + 380)
```

На `Canvas` это преобразование выполняется как `translate(tx, ty)` и `scale(s, s, pivot = Offset.Zero)`, где `tx = vp.width/2 + offset.x - 500 * s`, `ty = vp.height/2 + offset.y - 380 * s`.

**Жесты и ограничения (`onGesture(centroid, pan, zoomChange)`):**

- масштаб меняется вокруг точки жеста: сначала вычисляется мировая точка под `centroid` при старом масштабе, затем `offset` подбирается так, чтобы после изменения масштаба и панорамирования `pan` эта точка осталась под пальцем;
- `zoom` ограничивается `0.9..6`;
- `offset` ограничивается `clampOffset`: по каждой оси не дальше `max(0, (worldSize * s - vp) / 2) + 0.32 * vp`, то есть мир можно «перетащить» за край не более чем на 32 % экрана;
- `zoomBy(factor)` — тот же `onGesture` вокруг центра экрана (кнопки «+»/«−»: `1.32/0.76` в `MapScreen`, `1.3/0.77` в `MetroScreen` и `LiveTransitTab`);
- `reset()` выставляет `zoom = 1.45f`, `offset = Offset.Zero` (в текущих экранах не вызывается).

**Программные перелёты (spring):**

- `suspend fun focusOn(x, y, targetZoom = 2.15f, verticalBias = -0.06f)` — конечный `offset = (-(x - 500) * s, -(y - 380) * s + verticalBias * vp.height)`, ограничивается `clampOffset`, затем `animate(...)` с `spring(dampingRatio = 0.8f, stiffness = 380f)` линейно интерполирует `zoom` и `offset` (`lerp`). Отрицательный `verticalBias` поднимает точку выше центра (чтобы её не закрывала нижняя карточка).
- `suspend fun focusBounds(minX, minY, maxX, maxY, fillX = 0.74f, fillY = 0.68f, verticalBias = -0.03f)` — минимальный размер рамки 70 × 70, целевой масштаб `min(vp.width * fillX / (bw * base), vp.height * fillY / (bh * base))`, ограничение `0.9..3.6`, затем `focusOn` по центру рамки.

Начальные масштабы экранов: `MapScreen` — `1.62f`, `NavigatorScreen` — `1.6f`, `NavigationActiveView` — `2.2f`, `LiveTransitTab` — `1.72f`, `MetroScreen` — `1.28f`, значение по умолчанию `MapCameraState` — `1.55f`.

### 6.3. Отрисовка города (`CityMap`)

`CityMap(camera, style, markers, routes, showTraffic, showLabels, onMarkerClick, onMapTap)`:

1. `Box` с `background(style.land)` и `onSizeChanged { camera.viewport = it }`.
2. `Canvas` с двумя `pointerInput`:
   - `detectTapGestures`: `onTap` вызывает `onMapTap(screenToWorld(...).x, ...)`; `onDoubleTap` — `camera.onGesture(it, Offset.Zero, 1.55f)`;
   - `detectTransformGestures { centroid, pan, zoom, _ -> camera.onGesture(centroid, pan, zoom) }`.
3. Порядок отрисовки в мировых координатах: `land` → `drawParks` (сглаженные замкнутые полигоны + «кроны» деревьев, кроме схематичного стиля) → `drawWater` (обводка `width + 1.4`, заливка `width`, блик `0.32 * width`) → `drawBlocks` (скруглённые прямоугольники `2.6`, кроме `style.schematic`) → `drawRoads` (проход обводки `width + 2.2`, проход ядра, слой пробок) → `drawRouteOverlay` (обводка + ядро, `primary` 8.5 dp / 5.5 dp в экранных пикселях, для пеших маршрутов — пунктир `18/12`).
4. Ширины дорог в мировых единицах: шоссе 11 (в схеме 6.5), магистраль 8 (в схеме 4.8), улица 4.6, набережная 5.4. В режиме `SCHEMA` рисуются только шоссе, магистрали и набережные.
5. **Пробки** (`showTraffic`): только для `HIGHWAY` и `ARTERIAL`; цвет выбирается детерминированно по `road.name.hashCode() and 0x7fffffff % 5`: `0` — плотно, `1–2` — средне, `3–4` — свободно; поверх ядра рисуется пунктир толщиной `max(0.9, width * 0.24)` с прозрачностью 0.62.
6. **Подписи** (`drawMapLabels`) — в экранных пикселях через `TextMeasurer`: «Москва-река» при `zoom >= 1.1`; до 12 названий шоссе и магистралей при `zoom >= 1.28`; парки при `zoom >= 0.98`. Каждая подпись проверяется на выход за поле (отступ 6 px) и пересечение с уже размещёнными прямоугольниками, раздутыми на 9 px; при конфликте подпись пропускается.
7. **Маршрутные оверлеи** (`MapRouteOverlay(points, color, primary, dashed)`) сглаживаются квадратичными кривыми (`smoothPath`: средние точки как концы сегментов, исходные — как контрольные).

### 6.4. Маркеры как отдельный `Layout`

Маркеры — не часть `Canvas`, а обычные Composable-элементы в `Layout` поверх карты:

- `markers` сортируются так, чтобы выбранный маркер был последним (рисовался выше); `remember(markers)`.
- `Layout` измеряет каждого ребёнка с `Constraints()` (свободные размеры) и размещает по `camera.worldToScreen(marker.x, marker.y, vp)`: `x = pos.x - width/2`, `y = pos.y - 22.dp` (якорь — нижняя часть пина на 22 dp выше точки). При пан/зуме пересчитывается только размещение, без рекомпозиции.
- `MapMarker(id, x, y, kind, title, icon, letter, showLabel, selected, tint)`.
- `MapMarkerKind`:
  - `PLACE` — круглый пин с иконкой категории, выбранный — `primary` с белой иконкой;
  - `STOP` — скруглённый квадрат 12 dp, выбранный — `primary`;
  - `STOP_DOT` — маленькая точка 14 dp (выбранная 24 dp) с кольцом `primary` 2.5 dp, без подписи;
  - `START` / `END` — 38 dp, `primary` / `tertiary`, могут нести букву («А»/«Б») или иконку;
  - `USER` — статичная метка «Вы здесь»: внешний круг 38 dp `primary` с прозрачностью 0.18 и внутренний круг 18 dp с обводкой цветом `onPrimary`;
  - `VEHICLE` — скруглённый квадрат 14 dp, 32 dp (выбранный 46 dp), цвет маршрута, иконка вида транспорта, рамка цвета подложки.
- Размеры пинов анимируются `animateDpAsState(spring(dampingRatio = 0.8f, stiffness = 380f))`, цвета контейнера и контента — `animateColorAsState(spring(dampingRatio = 1f, stiffness = 1600f))`. Подпись показывается у выбранного маркера или при `showLabel` (кроме `USER` и `STOP_DOT`), максимум 148 dp.
- Контраст текста на цветных бейджах/пинах — `Color.onColor()`: `luminance() > 0.48` → `#141414`, иначе белый.

Кто какие маркеры использует:

| Экран | Маркеры |
| --- | --- |
| `MapScreen` | `PLACE` (избранные + 8 «избранных» мест в режиме «Все»: `featuredPlaceIds`), `USER` (548, 402), `VEHICLE` (5 машин), `START` (станция из `pendingMapFocus`) |
| `NavigatorScreen` → `RouteMapCard` | `START` (А) и `END` (Б) |
| `NavigationActiveView` | `END` (Б, «Финиш») и `USER` (движущаяся точка «Вы») |
| `LiveTransitTab` | `STOP_DOT` (все 28 остановок или только остановки выбранного маршрута; следующая остановка — `selected`), `VEHICLE` (20 машин или отфильтрованные) |
| `MetroMap` | маркеры не использует — станции и подписи рисуются на `Canvas` |

> Примечание: `MapScreen` содержит обработчики маркеров `stop:*` и карточку `StopPreviewCard`, но сами маркеры остановок на обзорную карту сейчас не добавляются — остановки открываются из вкладки «Транспорт» и с live-карты.

### 6.5. Стили карты (`MapStyle.kt`)

`MapStyleMode`: `AUTO` («Авто», подстраивается под тему), `CITY` («Город», всегда светлая и тёплая, даже при тёмной теме), `NIGHT` («Ночь»), `SCHEMA` («Схема», без кварталов, только основные дороги, контрастные линии).

`rememberMapRenderStyle(scheme, darkTheme, mode)` возвращает `MapRenderStyle` из 30 цветов. Логика:

- `AUTO`: ночная, если `darkTheme`;
- `NIGHT`: всегда ночная; `CITY`: всегда светлая; `SCHEMA`: светлая при светлой теме и ночная при тёмной;
- светлая палитра строится из ролей `ColorScheme` через `lerp` (например, суша = `surfaceContainerLow` → `surfaceContainer` 0.35, вода = `surface` → `primaryContainer` 0.86, парки = `surface` → `secondaryContainer` 0.72, `routeMain = primary`, `routeTransit = tertiary`);
- ночная палитра использует фиксированные тёмные цвета (`#121A1D` и т. п.) с подмешиванием `primaryContainer`/`tertiaryContainer`; цвета пробок: светло — `#2E9B62 / #F2A93B / #D9433F`, темно — `#4FC58A / #FFC15C / #FF6B65`.

---

## 7. Метро

Файлы: `core/.../MetroData.kt`, `ui/map/MetroMap.kt`, `ui/screens/MetroScreen.kt`.

### 7.1. Данные

- 14 линий: id `1`–`8`, `8A` (номер «8А»), `9`, `10`, `11`, `14`, `15`; по 12 станций у большинства линий и по 8 у линий 4, 8, 15.
- Всего **156 записей `MetroStation`**, 122 уникальных названия. Пересадочный узел представлен несколькими записями разных линий (по одной на линию) с близкими координатами и одинаковым набором `lines`; `isInterchange = true` стоит у 93 записей (59 уникальных названий).
- `MetroLine(id, number, name, color, textColor, stations, isCircle, description)`; кольцевые линии (`isCircle = true`) замыкаются при отрисовке.
- `MetroLineSummary`: id, номер, название, цвет, `stationCount`, `firstTrain`, `lastTrain`, `intervalSeconds`, описание. 14 сводок соответствуют 14 линиям (проверяется тестом).
- `interchangeNames` — 14 названий ключевых пересадочных узлов (используются для приоритета подписей на общей схеме).
- `lineById(id)` принимает и `8A`, и `8А`.
- `searchStations(query)`: нормализация (trim, lower case, `ё → е`), пустой запрос → пустой список, совпадения с начала названия идут первыми, одноимённые станции узла возвращаются один раз.

### 7.2. Отрисовка (`MetroMap`)

`MetroMap(camera, activeLineId, selectedStationId, onStationClick, onMapTap)` использует ту же `MapCameraState` и мировые координаты 1000 × 760.

1. **Фон:** «бумага» `paper` — `#0E1518` в тёмной теме или `surfaceContainerLowest` в светлой; радиальный градиент `primaryContainer` (alpha 0.10 тёмная / 0.22 светлая); точечная сетка с шагом 26 dp и радиусом точек 1.05 dp, сдвигающаяся вместе с камерой (`tx % dotSpacing`, `ty % dotSpacing`).
2. **Линии:** сначала все неактивные (при выбранной линии — приглушённые), затем активная линия поверх с подложкой-обводкой `paper` и толщиной 10.5 dp. Кольцевые линии замыкаются (`path.close()`).
3. **Станции:** для каждой записи (линия, станция) рисуется круг: тень `paper` со смещением 0.7 dp, заливка `paper`, кольцо цвета линии толщиной 2.6 dp; радиус 5 dp, у пересадочных 6.4 dp. Прозрачность: 0.22 для станций неактивных линий (кроме пересадочных), 0.45 для пересадочных вне активной линии, 1 для активной линии.
4. **Выбранная станция:** пульсирующее кольцо (`rememberInfiniteTransition`, `animateFloat(0.8f → 1.35f, infiniteRepeatable(tween(1300), RepeatMode.Reverse))`) и маркер в экранных пикселях: полупрозрачный круг 21 dp × pulse, цветной круг 9 dp, внутренний `paper` 3.2 dp.
5. **Подписи** (`drawMetroLabels`, экранные пиксели, `TextMeasurer`, 10.5 sp, жирный шрифт у выбранной):
   - кандидаты: выбранная станция всегда; при активной линии — станции этой линии (при `zoom >= 1.05`, либо пересадочные, либо если ничего не выбрано); без активной линии — только пересадочные станции из `interchangeNames` при `zoom >= 1.38`;
   - сортировка: сначала станции активной линии, затем по id;
   - для каждой подписи перебираются 4 позиции: справа, слева, сверху, снизу (зазор 9 dp); подпись должна целиком помещаться в поле с отступом 5 dp и не пересекаться с уже размещёнными прямоугольниками (раздутыми на 2.5 dp); иначе она пропускается;
   - выбранная станция размещается последней и принудительно (`force = true`): при конфликте сдвигается к краям поля; её плашка заливается цветом линии, у остальных — `paper`/`surfaceContainerHigh` с тонкой рамкой цвета линии (0.28 alpha); скругление 6 dp.

### 7.3. Hit-testing

Тап по `Canvas` (`detectTapGestures`):

1. `world = camera.screenToWorld(tap)`;
2. порог в мировых единицах: `26.dp.toPx() / s`, где `s = baseScale * zoom` (то есть на экране допуск всегда 26 dp);
3. кандидаты — все записи 156 станций, отфильтрованные: активная линия или `isInterchange`;
4. выбирается ближайшая по евклидову расстоянию с бонусом `−1.0` для станций активной линии;
5. если расстояние ≤ порога — `onStationClick(station)`, иначе `onMapTap()`.

### 7.4. Логика экрана (`MetroScreen`)

- Горизонтальный список чипов: «Все линии» + 14 линий; выбор линии приближает камеру к её границам с отступами 55/50 единиц (`focusBounds(..., fillX = 0.62f, fillY = 0.52f)`), повторное нажатие сбрасывает фильтр и показывает всю схему (`focusBounds(70, 35, 930, 730, fillX = 0.92f, fillY = 0.8f)`).
- Клик по станции: если она уже выбрана — снять выбор; иначе выбрать, при необходимости переключить активную линию и навести камеру `focusOn(x, y, targetZoom = max(zoom, 1.9f), verticalBias = -0.12f)`.
- Нижняя карточка (`AnimatedContent`): `MetroStationCard` (цветные кружки линий, округ, «На карте» → `vm.requestMapFocus`, «О линии» → лист линии), `MetroLineCard` (бейдж, описание, первый/последний поезд, «Станции» → лист линии), `MetroHintCard`.
- `MetroStationSearchSheet`: поиск по названию, округу или линии; уникальные станции (сортировка по числу линий, `distinctBy { name }`); выбор открывает станцию и наводит камеру с `targetZoom = 2.05f`.
- `MetroLineSheet`: описание линии, сводка (первый/последний поезд, интервал), список станций линии; выбор станции открывает её на схеме.

---

## 8. Темы и палитры

Подробно о дизайне — в [`DESIGN_SYSTEM.md`](DESIGN_SYSTEM.md); здесь техническая часть.

- **Пресеты** (`ThemePresets.kt`): 6 тем — `emerald` (`#00796B`), `lavender` (`#6750A4`), `sunset` (`#C4472D`), `ocean` (`#0B5CAD`), `mint` (`#2E8B57`), `berry` (`#A6265E`); у каждой имя, слоган, seed и 4 цвета для превью-кружков.
- **Контраст**: `ContrastLevel.STANDARD(0)`, `MEDIUM(1)`, `HIGH(2)`; в генераторе им соответствуют уровни API `0.0`, `0.5`, `1.0`.
- **Генератор** (`tools/generate-themes.mjs`): для каждой темы, уровня контраста и режима (`isDark`) создаёт `SchemeTonalSpot(Hct.fromInt(seed), isDark, level)` и достаёт через `MaterialDynamicColors` 48 ролей: `primary`, `onPrimary`, `primaryContainer`, `onPrimaryContainer`, `inversePrimary`, `secondary*`, `tertiary*`, `background`, `onBackground`, `surface`, `onSurface`, `surfaceVariant`, `onSurfaceVariant`, `surfaceTint`, `inverseSurface`, `inverseOnSurface`, `error*`, `outline`, `outlineVariant`, `scrim`, `surfaceBright`, `surfaceContainer*`, `surfaceDim`, `*Fixed*`. Итого 6 × 3 × 2 = **36** схем, 36 функций `xxxLightN()` / `xxxDarkN()` в `ThemePalettes.kt`.
- **Выбор схемы** (`Theme.kt`): если `dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S` (Android 12+), берутся `dynamicLightColorScheme(context)` / `dynamicDarkColorScheme(context)`; иначе `ThemePalettes.scheme(themeId, darkTheme, contrast.value)` (неизвестный id → `emerald`). Результат кэшируется через `remember(themeId, darkTheme, contrast, dynamicColor)`.
- **MaterialExpressiveTheme**: `colorScheme`, `motionScheme = MotionScheme.expressive()`, `shapes = MapsD3Shapes`, `typography = MapsD3Typography` (`Typography()` по умолчанию).
- **Системные панели**: `SideEffect` выставляет `isAppearanceLightStatusBars` и `isAppearanceLightNavigationBars = !darkTheme` (кроме режима редактирования превью).
- **Иконки статус-бара/навигации** и edge-to-edge: `enableEdgeToEdge()` в `MainActivity`; экраны добавляют `statusBarsPadding()`, `navigationBarsPadding()`, листы — `imePadding()`/`navigationBarsPadding()`.

---

## 9. Переносимость на iOS и KMP

### Что уже сделано для iOS

- **Данные.** `:core:exportIosData` → `ios/Resources/metro.json`, `transit.json`, `map-data.json`; `tools/generate-themes.mjs` → `ios/Resources/DesignTokens.json`. Копии внутри `ios/MapsD3/Sources/MapsD3Kit/Resources` синхронизируются `node ios/scripts/sync-resources.mjs`.
- **Логика live-фида.** `ios/MapsD3/Sources/MapsD3Kit/LiveFeed.swift` — порт `LiveTransit.kt` с теми же константами и формулами; `LiveFeedTests.swift` проверяет его на тех же сценариях.
- **Состояние и темы.** `AppState.swift` (аналог `AppViewModel` на `UserDefaults`), `Theme.swift` (чтение `DesignTokens.json`).
- **UI-каркас.** `RootView.swift` с `TabView` на 4 вкладки, `CityMapCanvas.swift`, лист настроек, табло остановок, список линий; часть экранов — заглушки (`PlaceholderScreens.swift`).
- **Проверка без Xcode.** `node ios/scripts/check-ios.mjs` проверяет схемы JSON, идентичность копий ресурсов, соответствие `Codable`-моделей и enum'ов, баланс скобок. Пакет **не компилировался в Xcode** (работа велась на Windows).

### Что переносится естественно

| Компонент Android | Аналог / стратегия |
| --- | --- |
| `:core` (`MapData`, `MetroData`, `TransitData`, `LiveTransit`) | Чистый Kotlin без Android API → `commonMain` в KMP-модуле; либо порт на Swift по мере необходимости |
| `PreferencesStore` | Интерфейс уже абстрагирован: Android — `SharedPreferences`, iOS — `UserDefaults`, тесты/превью — in-memory |
| `AppViewModel` | `AppState` / `ObservableObject`; `pending*`-переходы один-в-один переносятся как опубликованные поля |
| `ThemePalettes.kt` | `DesignTokens.json` (те же 36 схем, 48 ролей) → динамические цвета в SwiftUI |
| `LiveTransit` | `LiveFeed.swift`; контракт `LiveVehicle` / `StopArrival` фиксирован в `Models.swift` |
| `MapCameraState` | Формулы `worldToScreen` / `screenToWorld` / `focusOn` / `focusBounds` переносимы в `CGPoint`/`CGFloat` без изменений |
| Canvas-карта и метро | В SwiftUI — `Canvas`; логика отрисовки и hit-testing может быть общей, если вынести геометрию в KMP |

### Что остаётся платформенным

- Jetpack Compose, Material 3 Expressive (`MaterialExpressiveTheme`, `ShortNavigationBar`, `SegmentedButton`, `ModalBottomSheet`, `MaterialShapes`), `SharedPreferences`, `Calendar`, `BackHandler`, `LocalInspectionMode`, `@Preview` — аналогов в SwiftUI либо нет, либо они называются иначе (нужен отдельный SwiftUI-слой).
- Превью и Android-тесты остаются в `:app`; общими для платформ могут быть только `:core` и JSON-ресурсы.
- Онлайн-слой (`ui/yandex`, `MapsD3Application`, `MapKitFactory`) пока только Android: Yandex MapKit для iOS — отдельный SDK и отдельная интеграция (см. раздел 12.5 и [`ios-port.md`](ios-port.md)).

### Рекомендуемое развитие KMP

1. Вынести `core/src/main/kotlin/com/mapsd3/data` в KMP-модуль `shared` (`commonMain`), оставив `IosDataExporter` в `jvmMain`.
2. Добавить в `commonMain` интерфейсы `LiveTransitRepository`, `RoutesRepository`, `TransitRepository` и оставить текущие `object`'ы как офлайн-реализации.
3. На Android подключить `shared` из `:app`, на iOS — из `MapsD3Kit` (KMP-фреймворк), постепенно заменяя Swift-порт `LiveFeed.swift` общим кодом.
4. Синхронизацию ресурсов (`sync-resources.mjs`) заменить на генерацию из общего модуля или оставить как есть до перехода на KMP.

---

## 10. Ключевые ограничения архитектуры

- Нет слоя репозиториев: экраны вызывают `object`'ы `:core` напрямую. Это упрощает демо, но означает, что для реального API потребуется обёртка и хранение состояния в `AppViewModel` (см. раздел 5.8).
- Нет кэширования вычислений в `LiveTransit`: `vehiclesAt` каждый вызов заново строит полилинии и префиксные суммы для 10 маршрутов; при 1 Гц и 20 машинах это дёшево, но при росте числа маршрутов стоит кэшировать геометрию.
- `MapData.routes` кэширует результаты в `routeCache` / `routeIdsByPair` (обычные `MutableMap` без синхронизации) — расчёт идёт с главного потока после `delay(360)`.
- Метро и карта рисуются на `Canvas` вручную: подписи и hit-testing не используют семантику Compose, поэтому TalkBack «видит» только маркеры-`Layout` и карточки, но не станции метро на схеме.
- Тёмная палитра карты и цвета пробок частично фиксированы и не пересчитываются под контраст темы; тесты контраста покрывают только роли `ColorScheme`.
- **Онлайн-слой MapKit не покрыт автотестами и не проверялся на устройстве.** Тесты покрывают только чистые функции и модели (`OnlineHelpersTest`) и состояние (`AppStateTest`); нативный рендерер, поиск, маршрутизация и геолокация требуют ручной проверки. Сетевые вызовы MapKit асинхронны и колбэковые (без корутин), а UI-состояние онлайн-экранов живёт в `remember`, а не в `AppViewModel`.
- **Демо-транспорт и метро не связаны с онлайном.** Даже с ключом MapKit вкладки «Транспорт» и «Метро» используют локальные `LiveTransit`/`TransitData`/`MetroData`, а не Яндекс.Расписания.
- **APK с MapKit тяжёлый** (≈ 143 МБ) из-за нативных библиотек `libmaps-mobile.so` для четырёх ABI в universal-APK.

---

## 11. Связанные документы

- [`../README.md`](../README.md) — обзор, быстрый старт, команды.
- [`YANDEX_MAPS.md`](YANDEX_MAPS.md) — ключ MapKit, онлайн-слой, лимиты, troubleshooting, приватность.
- [`DESIGN_SYSTEM.md`](DESIGN_SYSTEM.md) — цвет, типографика, формы, motion, компоненты, доступность.
- [`TESTING.md`](TESTING.md) — тесты и ручная проверка.
- [`ROADMAP.md`](ROADMAP.md) — планы.
- [`RELEASE.md`](RELEASE.md), [`releases/v1.1.0.md`](releases/v1.1.0.md) — выпуск и release notes.
- [`ios-port.md`](ios-port.md), [`../ios/README.md`](../ios/README.md) — iOS-заготовка.

---

## 12. Онлайн-слой Yandex MapKit

Появился в 1.1.0. Полное руководство по ключу, лимитам и приватности — в [`YANDEX_MAPS.md`](YANDEX_MAPS.md); здесь — место слоя в архитектуре.

### 12.1. Состав (`ui/yandex`)

| Компонент | Роль |
| --- | --- |
| `YandexConfig` | `hasApiKey` / `apiKey` из `BuildConfig.MAPKIT_API_KEY`; модели `GeoPoint`, `YandexPlace`, `GeoBounds`, `RussiaCity`; `russiaCities` (14 городов), `russiaSearchBounds` (41…82 с.ш., 19…180 в.д.), `moscowCenter`. Не зависит от классов MapKit, поэтому пригоден для JVM-тестов. |
| `YandexMap` + `YandexMapController` | Единственное место, где Compose общается с `MapView`. Владеет камерой (`moveTo`, `zoomBy`, `fitBounds`), слоями (`TrafficLayer`, `UserLocationLayer`, ночной режим), маркерами и полилиниями. |
| `YandexSearchController` | Обёртка над `SearchManager` (ONLINE): один активный `Session`, отмена предыдущего запроса, парсинг `GeoObject` → `YandexPlace`. |
| `YandexRouteController` | Обёртка над `DrivingRouter` (ONLINE, до 3 вариантов), `MasstransitRouter`, `PedestrianRouter`: один активный режим, отмена старых сессий, токен запроса, парсинг в `OnlineRoute` / `OnlineRouteStep`. |
| `YandexLocation.kt` | `rememberLocationAccess()` (runtime-разрешение), `YandexLocationHolder.lastPoint`, одиночное обновление через `MapKitFactory.getInstance().createLocationManager()`, `currentLocationEndpoint()`. |
| `OnlineSearchSheet` | `ModalBottomSheet` поиска по России; переиспользуется картой и планировщиком. |
| `OnlineMapScreen` | Онлайн-карта: `YandexMap` (с нативным логотипом/копирайтом Яндекса, сдвинутым через `MapLogoPosition`) + верхний оверлей (бренд, пробки, настройки, поиск, города) + правые кнопки + нижние карточки (место с «Открыть в Яндекс Картах», город, подсказка). |
| `OnlineNavigatorScreen` | Онлайн-планировщик: точки, режимы, автопостроение, карточки вариантов, `YandexMap` с маршрутом, шаги, `OnlineNavigationActiveView`. |

### 12.2. Переключение online / offline и fallback

```kotlin
// MapScreen.kt и NavigatorScreen.kt
val useOnline = !LocalInspectionMode.current && YandexConfig.hasApiKey && vm.onlineMapsEnabled
if (useOnline) OnlineMapScreen(...) else OfflineMapScreen(...)       // или OnlineNavigatorScreen / OfflineNavigatorScreen
```

- **Ключ.** `MAPKIT_API_KEY` из `local.properties` или окружения → `BuildConfig.MAPKIT_API_KEY` (на этапе компиляции). Нет ключа — `hasApiKey == false`, нативный SDK не инициализируется, всегда офлайн.
- **Пользовательский переключатель.** `vm.onlineMapsEnabled` (`online_maps_enabled`, по умолчанию `true`) из раздела «Онлайн-карты» в `SettingsSheet`; при отсутствии ключа переключатель неактивен. Выключение мгновенно возвращает офлайн-экраны без перезапуска.
- **`LocalInspectionMode`.** В `@Preview` (layoutlib) обёртки принудительно выбирают офлайн-экраны: нативный рендерер MapKit в layoutlib не работает. Три отдельных превью (`PreviewOnlineMap`, `PreviewOnlineNavigator`, `PreviewOnlineSearch`) вызывают онлайн-экраны напрямую; `YandexMap` при `LocalInspectionMode` подменяет `MapView` заглушкой «Yandex MapKit · онлайн-карта», а Compose-оверлеи остаются настоящими. Скриншоты `online-*.png` — именно такие превью.
- **Ошибки сети и сервиса.** Онлайн-экраны не откатываются на офлайн автоматически: ошибки поиска/маршрутизации показываются в UI сообщениями с кнопкой «Повторить» (маршруты) или состоянием ошибки (поиск). Офлайн-режим остаётся доступен через переключатель в настройках.

### 12.3. Потоки данных

1. **Карта.** `OnlineMapScreen` → `YandexMap` → `YandexMapController.submitObjects(markers, polylines)`. `YandexMap` следит за `controller.isReady`, `markers`, `polylines`, `nightMode` через `LaunchedEffect`; вызовы камеры до готовности `MapView` буферизуются (`pendingCamera`, `pendingBounds`, `pendingObjects`).
2. **Поиск.** `OnlineSearchSheet` (debounce 600 мс при длине ≥ 3, ручной запуск с 2 символов) → `YandexSearchController.search` → `SearchManager.submit` с bbox России, `GEO | BIZ`, 20 результатов → `List<YandexPlace>` → карточка/маркер или `OnlineEndpoint` для планировщика.
3. **Маршрут.** `OnlineNavigatorScreen` → `LaunchedEffect(from.point, to?.point, modeName, retryNonce)` → `YandexRouteController.buildRoutes` → `OnlineRoute` → `selectedRoute` → `YandexMap` (полилинии, маркеры А/Б, `fitBounds(boundsOf(route.points))`).
4. **Маршрут из карты.** `OnlinePlaceCard`/`OnlineCityCard` → `vm.openOnlineRoute(OnlineEndpoint)` → `pendingOnlineDestination` + `selectedTab = ROUTE` → `OnlineNavigatorScreen` забирает пункт в «Куда» и вызывает `consumeOnlineDestination()`.
5. **Активная навигация.** `OnlineNavigationActiveView` получает выбранный `OnlineRoute`, двигает маркер «Я» через `geoPointAlong(route.points, progress)` (интерполяция по накопленной длине сегментов с весом `cos(средней широты)`), камеру двигает по «сглаженной» точке `bucket/24 + 0.02`, шаги выбирает как `(progress * steps.size)`.

### 12.4. Жизненный цикл, слушатели и кэш

- **Lifecycle.** `YandexMap` в `DisposableEffect` слушает `LifecycleOwner`: `ON_START` → `MapKitFactory.getInstance().onStart()` + `mapView.onStart()` (однократно на цикл), `ON_STOP` → `mapView.onStop()` + `MapKitFactory.getInstance().onStop()`; `onDispose` → снятие наблюдателя, остановка при необходимости, `controller.detach()`, `mapView.destroy()`.
- **Слушатели.** MapKit требует `WeakReference` для `InputListener`, `CameraListener`, `MapObjectTapListener`, поэтому `YandexMapController` хранит сильные ссылки (`inputListener`, `cameraListener`, `objectTapListeners`), а `YandexSearchController`/`YandexRouteController` держат `Session`, listener'ы и токен запроса, чтобы колбэки не были собраны GC и устаревшие ответы игнорировались.
- **Иконки маркеров.** `YandexIconFactory` рисует битмапы на `Canvas` (стили `PLACE`, `SELECTED_PLACE`, `START`, `END`, `VEHICLE`, `STOP`, `CITY`) и кэширует `ImageProvider` по ключу `(стиль, подпись, tint)`.
- **`fitBounds`.** Зум считается по широте (Меркатор) и долготе для области за вычетом отступов под оверлеи, центр сдвигается к видимой части; ограничение зума 2…17.
- **R8.** Consumer-правила MapKit (`-keep class com.yandex.mapkit.**`, `com.yandex.runtime.**`, `DetectedActivity`) подмешиваются из AAR; собственных keep-правил в `app/proguard-rules.pro` нет.

### 12.5. Чего в онлайн-слое нет

- Нет собственного backend, кэша ответов, офлайн-тайлов и сохранения маршрутов.
- Нет GPS-навигации в реальном времени: `OnlineNavigationActiveView` — симуляция по геометрии маршрута; `YandexLocationHolder` даёт только последнюю одиночную точку для «Где я» и «Моё местоположение».
- Нет Яндекс.Расписаний: табло, live-транспорт и метро остаются демо.
- Нет переноса на iOS: `ui/yandex` использует Android-обёртки MapKit и в `ios/` не портирован.
