# OSS-миграция карт: план и контракты

> Статус: план и контракты согласованы оркестратором до начала правок. Исполнитель: `geo-architect`.
> Дата: 30.12.2026 · Ветка: `main` · Предыдущий релиз: `v1.2.0`.

## 0. Заполненный контекст

| Поле | Значение |
| --- | --- |
| Клиенты и стек | **Android** (Kotlin, Jetpack Compose, Material 3 Expressive, minSdk 26 / targetSdk 37) + общий Kotlin/JVM-модуль `:core`. **iOS** — только foundation (`ios/`), активного клиента и онлайн-слоя нет. **Web-клиента нет.** |
| Текущий картографический слой | `com.yandex.android:maps.mobile:4.45.0-full` в `ui/yandex` (карта, поиск, маршруты, пробки, online-экраны); офлайн-карты на Canvas (`ui/map`). |
| Транспорт | Уже реальные API: ORGP СПб, Московский транспорт, MosMetro (`com.mapsd3.transport`), см. `docs/TRANSPORT_DATA.md`. |
| Целевой OSS-стек | **MapLibre Native Android** как рендерер карты; **OSM** тайлы/стиль; **Photon** — геокодер; **Valhalla** — маршруты; **OTP** — общественный транспорт; **GTFS** — расписание для деградации. |
| Провайдер/модель оркестратора | `opencode-go/deepseek-v4.1-flash` |

## 1. Цели и границы

**Цель:** заменить Yandex Maps API на открытый стек с адаптером/BFF, кэшем и явной деградацией, не выдумывая ключи, эндпоинты и потоки данных.

**В этой итерации реализует `geo-architect`:**
1. Контракты и модели OSS-слоя в `app/src/main/java/com/mapsd3/geo/`.
2. `DirectOssBackend` (публичные Photon/Valhalla для тестовых сборок) и `BffBackend` (контракт нашего BFF).
3. Локальный TTL-кэш (память + диск) и `GeoRepository` с цепочкой fallback.
4. Парсер/индекс GTFS-расписания для деградации `transit` при отсутствии OTP (без генерации выдуманных рейсов).
5. Compose-обёртку **MapLibre** (`com.mapsd3.ui.oss`) со стилем: MapTiler (если задан `MAPTILER_API_KEY`) или OSM raster fallback для тестов; маркеры, полилинии, камера, жесты.
6. Reference BFF-прокси в `geo-bff/` (Node.js без внешних зависимостей, если возможно) с health и проксированием к Photon/Valhalla/OTP.
7. JVM-тесты парсеров, кэша, fallback, GTFS-индекса и конфигурации.
8. Обновление этого документа по факту реализации.

**Не входит в зону `geo-architect` (делает оркестратор):** интеграция OSS-экранов в `MapScreen`/`NavigatorScreen`, изменение `YandexConfig`/`OnlineMapScreen`/`OnlineNavigatorScreen` как fallback, `SettingsSheet`, `TransportScreen`, релиз.

**Вне рамок этой итерации:** Web-клиент, полноценный self-hosted стек в CI, платные потоки пробок, OTP-инстанс (только контракт и URL-конфиг).

## 2. Архитектура

```text
UI (MapScreen / Navigator / Settings — интеграция оркестратором)
        │
        ▼
GeoRepository  ── memory + disk TTL cache (cacheDir/geo)
        │
        ├─ 1. live OSS: BffBackend (если GEO_BFF_URL) или DirectOssBackend
        │       Photon (search/reverse), Valhalla (route), OTP (transit, если URL)
        ├─ 2. cache (свежий или stale с пометкой degraded)
        ├─ 3. legacy Yandex MapKit (только если ключ есть и включён fallback)
        └─ 4. offline: Canvas-карта; для transit — GTFS-расписание или честное «расписание недоступно»
```

**Поток пробок:** в OSS-режиме слой пробок **отключён** (нет открытого бесплатного потока; ключ под трафик не выбран). В UI показывается явная пометка о деградации, а не выдуманные баллы.

## 3. Конфигурация (BuildConfig / local.properties / env)

| Имя | По умолчанию | Назначение |
| --- | --- | --- |
| `GEO_PROVIDER` | `oss` | `oss` или `yandex` (постепенный переход; fallback на Yandex — только при наличии ключа). |
| `GEO_BFF_URL` | `""` | Базовый URL собственного BFF (`geo-bff`). Если пуст — `DirectOssBackend` использует публичные demo-сервисы. |
| `GEO_PHOTON_URL` | `https://photon.komoot.io` | Photon для `DirectOssBackend` (self-hosted рекомендуется для продакшена). |
| `GEO_VALHALLA_URL` | `https://valhalla1.openstreetmap.de` | Valhalla для `DirectOssBackend` (публичный demo FOSSGIS; не для нагрузки). |
| `GEO_OTP_URL` | `""` | Базовый URL OTP2 (например, `https://otp.example.org/otp`). **Публичного demo по умолчанию нет.** Если пуст — `transit` деградирует до GTFS/расписания. |
| `GTFS_FEED_URL` | `""` | URL GTFS-фида/каталога для деградации; если пуст — `GtfsSchedule.empty()`, UI получает `scheduleUnavailable`. |
| `MAPTILER_API_KEY` | `""` | **Единственный выбранный API-ключ** для продакшен-тайлов/стиля MapLibre. Пуст → OSM raster tiles (только тесты). |
| `GEO_STYLE_URL` | `""` | Явный стиль MapLibre; если пуст: MapTiler style при ключе, иначе встроенный OSM raster style. |
| `OSM_TILE_URL` | `https://tile.openstreetmap.org/{z}/{x}/{y}.png` | Raster fallback; обязательна атрибуция `© OpenStreetMap contributors`; User-Agent приложения; только тестовый/малый трафик. |

Все ключи читаются в `BuildConfig` из `local.properties`/env, в репозиторий не коммитятся. В `local.properties` добавляются только имена-заглушки/комментарии, без значений.

## 4. Контракты данных (Kotlin, `com.mapsd3.geo`)

```kotlin
enum class GeoMode { CAR, BIKE, FOOT, TRANSIT }

data class GeoPlace(
    val id: String, val name: String, val address: String,
    val lat: Double, val lon: Double, val category: String = "",
    val source: String = "photon",
)

data class GeoStep(val instruction: String, val distanceMeters: Double)

data class GeoRoute(
    val id: String, val mode: GeoMode, val distanceKm: Double,
    val durationMinutes: Int, val summary: String = "",
    val geometry: List<GeoLatLon>, val steps: List<GeoStep> = emptyList(),
    val source: String = "valhalla", // valhalla | otp | gtfs | cache
    val degraded: Boolean = false, val degradationReason: String? = null,
)

data class GeoLatLon(val lat: Double, val lon: Double)

sealed interface GeoResult<out T> {
    data class Success<T>(val value: T, val degraded: Boolean = false, val reason: String? = null) : GeoResult<T>
    data class Failure(val code: GeoErrorCode, val message: String) : GeoResult<Nothing>
}

enum class GeoErrorCode { OFFLINE, TIMEOUT, UPSTREAM_ERROR, NOT_CONFIGURED, PARSE_ERROR, EMPTY }
```

Интерфейс бэкенда (вызовы `suspend`, без Android-зависимостей в сигнатурах):

```kotlin
interface GeoBackend {
    suspend fun search(query: String, limit: Int = 10, bias: GeoLatLon? = null): GeoResult<List<GeoPlace>>
    suspend fun reverse(lat: Double, lon: Double): GeoResult<GeoPlace>
    suspend fun route(from: GeoLatLon, to: GeoLatLon, mode: GeoMode): GeoResult<List<GeoRoute>>
    suspend fun transit(from: GeoLatLon, to: GeoLatLon): GeoResult<List<GeoRoute>> // OTP → GTFS fallback
    suspend fun health(): GeoBackendHealth
}
```

`GeoRepository` — единственная точка входа для UI:
- `search`, `reverse`, `route`, `transit` возвращают `GeoResult` с `degraded`/`reason`.
- TTL: search/reverse — 24 ч, route — 60 мин, transit — 15 мин; stale-кэш используется при сетевой ошибке с `degraded = true, reason = "cache_stale"`.
- Кэш: память (LRU, ≤ 64 записей) + диск (JSON-файлы в `context.cacheDir/geo`, ≤ 200 файлов, запись атомарная через temp+rename). Для JVM-тестов — in-memory реализация.
- Fallback `transit`: OTP (если URL задан) → `GtfsSchedule.departures` (если фид загружен) → `Failure(NOT_CONFIGURED, "otp_and_gtfs_unavailable")`; **не** генерировать рейсы.
- `trafficAvailable = false` в OSS-режиме.

## 5. Контракт BFF (`geo-bff/`)

Пути — **наш собственный контракт BFF**, не внешний API. BFF сам ходит в Photon/Valhalla/OTP по URL из env.

| Метод и путь | Запрос | Ответ 200 |
| --- | --- | --- |
| `GET /healthz` | — | `{"status":"ok","providers":{"photon":true,"valhalla":true,"otp":false,"gtfs":false,"maptiler":false}}` |
| `GET /api/geo/search` | `q`, `limit` (1..20), `lat?`, `lon?`, `lang=ru` | `{"places":[GeoPlace...],"source":"photon","degraded":false}` |
| `GET /api/geo/reverse` | `lat`, `lon` | `{"place":GeoPlace,"source":"photon"}` |
| `POST /api/geo/route` | `{"mode":"car\|bike\|foot","from":{"lat","lon"},"to":{"lat","lon"}}` | `{"routes":[GeoRoute...],"source":"valhalla","degraded":false}` |
| `POST /api/geo/transit` | `{"from":{"lat","lon"},"to":{"lat","lon"}}` | `{"routes":[GeoRoute...],"source":"otp"}` или `503 {"error":"otp_unavailable","fallback":"schedule","degraded":true}` |
| `GET /api/geo/style` | — | MapLibre style JSON (OSM raster или MapTiler URL) |

Env BFF: `PORT` (default 8787), `GEO_PHOTON_URL`, `GEO_VALHALLA_URL`, `GEO_OTP_URL`, `MAPTILER_API_KEY`, `OSM_TILE_URL`. Ошибки upstream → `502 {"error":"upstream_error","provider":"photon|valhalla|otp"}`; таймаут 8 с; без логирования ключей. CORS не нужен (Android), но не вредит.

## 6. Прямой keyless-режим (`DirectOssBackend`)

Используется, только если `GEO_BFF_URL` пуст (тестовая сборка):
- Photon: `GET {GEO_PHOTON_URL}/api/?q=...&limit=...&lang=ru` (+ `lat`,`lon` для bias); reverse: `{GEO_PHOTON_URL}/reverse?lat=...&lon=...`.
- Valhalla: `POST {GEO_VALHALLA_URL}/route` с `costing`: `auto` / `bicycle` / `pedestrian`; `directions_options: {units:"kilometers", language:"ru-RU"}`; декодировать `shape` (polyline6) в `GeoLatLon`.
- OTP: только если `GEO_OTP_URL` задан; иначе `Failure(NOT_CONFIGURED, "otp_not_configured")`.
- Ответы Photon (GeoJSON FeatureCollection) и Valhalla (trip.summary/legs/maneuvers) нормализуются в модели §4; некорректный JSON → `PARSE_ERROR`.

## 7. MapLibre-обёртка (`com.mapsd3.ui.oss`)

- Зависимость: `org.maplibre.gl:android-sdk` (версия из `libs.versions.toml`), лицензия BSD; без ключа.
- `OssMapController`: `isReady`, `moveTo(lat,lon,zoom,animate)`, `zoomBy(delta)`, `fitBounds(bounds,padding)`, `setStyle(jsonOrUrl)`, `setMarkers`, `setPolylines`, `executePending`.
- `@Composable OssMap(controller, modifier, markers, polylines, styleUrl/json, nightMode, onMarkerTap, onMapTap, onCameraChanged)`.
- Стиль по умолчанию — JSON с raster source `OSM_TILE_URL`, attribution `© OpenStreetMap contributors`, минимум слоёв; при `MAPTILER_API_KEY` — style URL MapTiler (если `GEO_STYLE_URL` не задан).
- Жесты MapLibre включены (double-tap, pinch, scroll, rotate); lifecycle `onStart/onStop/onDestroy`; в `LocalInspectionMode` — placeholder (как у YandexMap), без нативной инициализации.
- В `attach` не должно быть утечек `MapView`; при смене темы/стиля — аккуратный `setStyle`.

## 8. Матрица деградации

| Ситуация | search | route | transit | Карта | Трафик |
| --- | --- | --- | --- | --- | --- |
| Всё доступно | Photon | Valhalla | OTP | MapLibre+MapTiler/OSM | нет (OSS) |
| Нет `GEO_OTP_URL` | работает | работает | GTFS-расписание или `NOT_CONFIGURED` | работает | нет |
| Нет `MAPTILER_API_KEY` | работает | работает | как выше | OSM raster (тест) | нет |
| Таймаут/5xx OSS | stale-кэш или ошибка | stale-кэш или ошибка | stale-кэш/GTFS/ошибка | Yandex (если ключ) / офлайн Canvas | выкл. |
| Нет сети | кэш/ошибка | кэш/ошибка | кэш/GTFS/ошибка | офлайн Canvas | выкл. |
| Нет `MAPKIT_API_KEY` и OSS недоступен | ошибка | ошибка | ошибка/расписание | офлайн Canvas | выкл. |

## 9. План работ и проверки

1. **P0 (сделано):** контекст, план, контракты (этот файл).
2. **P1:** `GeoConfig`, модели, `HttpJson`/транспорт (повторно использовать подход `com.mapsd3.transport.HttpJson`), `DirectOssBackend` + парсеры Photon/Valhalla/OTP/Polyline6.
3. **P2:** кэш TTL (memory/disk/in-memory), `GeoRepository` с fallback, `GtfsSchedule` (CSV-парсер и выборка ближайших рейсов без генерации).
4. **P3:** `geo-bff/server.mjs` + `geo-bff/README.md`, самопроверка `node --check` / локальные unit-прогоны парсеров BFF при наличии.
5. **P4:** MapLibre-зависимость и `OssMap`/`OssMapController`, style builder; сборка `:app:compileDebugKotlin`.
6. **P5:** тесты `app/src/test/java/com/mapsd3/geo/**`, прогон `:app:testDebugUnitTest`.
7. **P6 (оркестратор):** интеграция в экраны, настройки, fallback на Yandex, `@Preview`-заглушка, QA, релиз `v1.3.0`.

**Критерии приёмки geo-слоя:**
- `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest` проходит (или явно указано, если MapLibre-зависимость несовместима — тогда зафиксирован блокер).
- Ни одного захардкоженного платного ключа/эндпоинта; OTP без URL не вызывает сеть и даёт `NOT_CONFIGURED`/GTFS.
- Тесты покрывают: Photon/Valhalla/OTP парсеры, polyline6, TTL/stale-cache, fallback, GTFS-выборку, `GeoConfig` без ключей.
- `geo-bff` запускается без зависимостей и отвечает на `/healthz` (проверено локально).

## 10. Компромиссы (фиксируются явно)

- **Пробки:** бесплатного открытого потока нет; в OSS-режиме слой пробок отключается. Ключ под трафик не выбран.
- **Тайлы:** OSM raster (`tile.openstreetmap.org`) допустим только для тестовой сборки/малого трафика (политика OSM Tile Usage Policy); продакшен — `MAPTILER_API_KEY` или собственный сервер.
- **Photon/Valhalla:** публичные demo-серверы без SLA и лимитов; продакшен — self-hosted URL через `GEO_PHOTON_URL`/`GEO_VALHALLA_URL` или свой BFF.
- **OTP:** публичного demo по умолчанию нет; без `GEO_OTP_URL` онлайн-планирование общественного транспорта деградирует до GTFS-расписания (или честной ошибки, если фид не загружен).
- **Yandex MapKit** остаётся временным fallback при наличии ключа и не удаляется из проекта в этой итерации.

## 11. Статус реализации (30.12.2026)

**Реализовано в `app/src/main/java/com/mapsd3/geo/`:**
- `GeoModels.kt` — `GeoLatLon`, `GeoMode`, `GeoPlace`, `GeoRoute`, `GeoStep`, `GeoResult`, `GeoErrorCode`, `GeoBackendHealth`.
- `GeoConfig.kt` — чтение `BuildConfig.GEO_*`, `MAPTILER_API_KEY`, `OSM_TILE_URL`; `effectiveStyleUrl()`, `osmRasterStyleJson()`; ключи не захардкожены.
- `GeoHttp.kt` — HTTP JSON-клиент (таймауты 8/15 с, User-Agent mapsd3, классификация ошибок).
- `GeoParsers.kt` — Photon GeoJSON, Nominatim JSON, Valhalla trip + polyline6, OSRM GeoJSON, OTP2 GraphQL, BFF JSON, polyline decoder.
- `GeoBackends.kt` — `GeoBackend`, `DirectOssBackend`, `BffBackend`.
- `GeoCache.kt` — memory LRU (64) + disk `cacheDir/geo` (≤ 200 файлов), TTL, stale-детект, атомарная запись.
- `GeoRepository.kt` + `GeoRepositoryFactory` — live → cache (fresh/stale) → структурированная ошибка; transit → OTP → GTFS/`otp_not_configured`.
- `GtfsSchedule.kt` — парсер CSV `stops/routes/trips/stop_times` и выборка реальных ближайших отправлений (без генерации).
- `ui/oss/OssMap.kt` — MapLibre Native Android 13.9.0: `OssMap`, `OssMapController`, `OssMapMarker`, `OssMapPolyline`, `OssBounds`, androids `IconFactory`-маркеры с подписями, полилинии, камера, жесты, lifecycle, placeholder в `LocalInspectionMode`; `GeoRepositoryProvider.kt`.
- `ui/screens/OssMapScreen.kt`, `OssNavigatorScreen.kt`, `OssPlaceSearchSheet.kt`, `OssLocation.kt`, `OssEndpoint.kt` — OSS-экраны карты и маршрута, поиск, геолокация через `LocationManager` без Yandex, активная навигация по геометрии OSRM/Valhalla на MapLibre. `MapScreen`/`NavigatorScreen` по умолчанию используют OSS при `GeoConfig.useOss`; Yandex-экраны остаются при `GEO_PROVIDER=yandex` и наличии ключа.
- `geo-bff/server.mjs` — zero-dependency Node BFF (healthz, search, reverse, route, transit, style), проверен локально: `/healthz` 200, `/api/geo/search` 200 через Nominatim fallback, `/api/geo/route` 200 через OSRM fallback, `/api/geo/transit` 503 при пустом `GEO_OTP_URL`.

**Проверено 30.12.2026 в этой сети:**
- `tile.openstreetmap.org` — 200 (растровые тайлы для OSM raster style);
- `nominatim.openstreetmap.org` — 200 (поиск/обратный геокодер, включая кириллицу);
- `router.project-osrm.org` — 200 (авто), `routing.openstreetmap.de/routed-foot` и `/routed-bike` — 200;
- `photon.komoot.io` и `valhalla1.openstreetmap.de` из этой сети отдают TLS reset, поэтому в `DirectOssBackend` они primary, но при сетевой ошибке автоматически срабатывают Nominatim/OSRM fallback с `degraded=true`; для продакшена нужен BFF/self-hosted.
- Nominatim/OSM/OSRM/Photon/MapTiler добавлены в `network_security_config.xml` с официальным ISRG Root X1 (для Android 8–11); Yandex MapKit остаётся только при `GEO_PROVIDER=yandex`.

**Тесты:** `app/src/test/java/com/mapsd3/geo/GeoLayerTest.kt` — 10 тестов (конфиг/style, Photon/Nominatim, Valhalla, OSRM, OTP, BFF JSON, TTL/disk cache, repository fallback, GTFS, codec). Все проходят.

**Остаётся / компромиссы:**
- Публичные demo-серверы (Photon, Valhalla, Nominatim, OSRM) не дают SLA; для продакшена нужен `GEO_BFF_URL` и/или собственные инстансы. `MAPTILER_API_KEY` — единственный выбранный ключ (векторные тайлы/стиль); без него OSM raster только для тестовой сборки.
- Живой поток пробок в OSS-режиме отключён (слой трафика Yandex не используется, UI показывает «Пробки отключены»).
- OTP2 не имеет публичного demo по умолчанию: нужен `GEO_OTP_URL`; без него общественный транспорт деградирует до `otp_not_configured` / GTFS-расписания.
- Реальная проверка MapLibre/OSS-экранов на устройстве/эмуляторе в среде разработки недоступна (нет аппаратной виртуализации): проверены сборка, тесты, BFF и HTTP-ответы; `@Preview` показывает заглушку MapLibre.
- `GeoConfig.DEFAULT_MAP_ZOOM = 10.5f`; при смене темы/ночного режима raster-стиль перезагружается (для MapTiler URL стиль не меняется).

## 12. Обновление 1.4.0 (30.12.2026)

- **Компас и атрибуция:** встроенные `CompassView`/logo/attribution MapLibre отключены (`uiSettings.setCompassEnabled(false)`, `setLogoEnabled(false)`, `setAttributionEnabled(false)`), потому что они не учитывают edge-to-edge insets и перекрывали статус-бар/нижнюю панель. В `ui/oss/OssMapUi.kt` добавлены `CompassMapButton` (вращающаяся стрелка, сброс `bearing=0`, `tilt=0` через `OssMapController.resetNorth()`) и `OssAttributionPill` («© OpenStreetMap contributors», ссылка на copyright). Кнопка компаса и плашка встроены в безопасные зоны экранов карты/навигатора.
- **Навигация по реальной геолокации:** удалён таймер `progress += 0.0036` из `OssNavigationActiveView`. `OssLocation.kt` получил `rememberOssLiveLocation(enabled)` (подписка на GPS/network через `LocationManager.requestLocationUpdates(1 c, 2 м)`, seed из last known). `navigation/RouteTracker.kt` (чистый JVM) привязывает реальную точку к геометрии маршрута: прогресс/оставшаяся геометрия/расстояние до линии/вне маршрута/прибытие/шаг по дистанциям. UI показывает «Нужна геолокация» / «Определяем местоположение…» / «Вы вне маршрута» / шаг и оставшееся время; камера следует за реальной точкой (порог 12 м), а не за таймером. Кнопка «Начать маршрут» запрашивает разрешение; без него прогресс не двигается. Тесты: `RouteTrackerTest` (6).
- **Карта и транспорт:** `AppTab.TRANSIT` и экран `TransportScreen` убраны из навигации (3 вкладки: Карта, Маршрут, Метро). На OSS-карте (и в офлайн-режиме для остановок) отображаются остановки и маршруты Москвы из `TransitData` (координаты `TransitMapGeo`: canvas 1000×760, 14 м/ед. → WGS-84) и метро из `MetroData` с новыми `lat/lon`. Уровни: линии метро с zoom ≥ 9.5, пересадочные хабы ≥ 11.0 (все станции ≥ 13.0), остановки ≥ 12.0; `GeoConfig.DEFAULT_MAP_ZOOM = 12.0f`.
  - Нажатие на остановку → `TransitStopRoutesSheet`: список маршрутов, останавливающихся здесь; выбор маршрута → путь со всеми остановками (полилиния, пронумерованные маркеры, список в шторке, `fitBounds`).
  - Нажатие на станцию метро → `MetroLineHighlightCard`: подсветка всей ветки (толстая линия с белой обводкой, остальные приглушены), карта охватывает ветку; для пересадочного узла — переключатель веток.
  - `TransitMapTest` (4) проверяет координаты остановок, полноту маршрутов, подписи видов транспорта и реальные координаты всех 448 станций.
- **Ограничения:** публичные demo-сервисы без SLA; Photon/Valhalla из сети разработки отдают TLS reset (работает fallback Nominatim/OSRM); OTP2 без `GEO_OTP_URL` недоступен; пробки отключены; проверка на устройстве/эмуляторе недоступна (сборка, 83 JVM-теста, BFF, HTTP-пробы, `@Preview`).

## 13. Темы карты (30.12.2026)

`GeoConfig` получил контракт тем для MapLibre; экраны передают `themeId` в `GeoConfig.styleUrlFor(themeId)` и `GeoConfig.osmRasterStyleJsonFor(themeId)`.

| `themeId` | Фон | Фильтры слоя `osm` (raster paint) | Источник стиля |
| --- | --- | --- | --- |
| `city` (и неизвестный) | `#E8ECE9` | без фильтров | MapTiler streets при `MAPTILER_API_KEY`, иначе OSM raster |
| `night` | `#0B1220` | saturation −0.55, contrast 0.15, hue-rotate 0, brightness 0..0.62 | **OpenFreeMap dark** `https://tiles.openfreemap.org/styles/dark` (keyless, проверен HTTP 200 `application/json`), fallback — OSM raster того же стиля |
| `retro` (Game Boy) | `#0F2A1A` | saturation −0.75, hue-rotate 75, contrast 0.18, brightness 0..0.85 | OSM raster |
| `neon` (cyberpunk) | `#090716` | saturation 0.9, hue-rotate 205, contrast 0.35, brightness 0..0.62 | OSM raster |
| `paper` (пергамент) | `#F2E8D5` | saturation −0.65, hue-rotate 15, contrast 0.05, brightness 0..0.98 | OSM raster |
| `schema` (минимал) | `#F7F7F2` | saturation −0.85, hue-rotate 0, contrast −0.08, brightness 0..0.96 | OSM raster |

- **API `GeoConfig`:** `themeIds`, `osmRasterStyleJsonFor(themeId, tileUrl)`, `styleUrlFor(themeId): String?`, `attributionFor(themeId): String`; прежние `osmRasterStyleJson(night, tileUrl)` (фон `#E8ECE9`/`#101820`, без фильтров) и `effectiveStyleUrl()` сохранены без изменения поведения. `GEO_STYLE_URL` (`styleUrlOverride`) имеет приоритет над всеми темами.
- **Атрибуция:** всегда `© OpenStreetMap contributors`; для `night` без override добавляется ` · OpenFreeMap` (`attributionFor("night")` → `"© OpenStreetMap contributors · OpenFreeMap"`). `OssAttributionPill(modifier, text)` отображает переданный текст; экран передаёт `GeoConfig.attributionFor(themeId)`.
- **Fallback URL-стиля в `OssMapController`:** если заданы и `styleUrl`, и `styleJson`, сначала грузится URL. Если стиль не загрузился за 7 с (`STYLE_LOAD_TIMEOUT_MS = 7_000L`, таймер `Handler(Looper.getMainLooper())`), контроллер один раз переключается на `styleJson` (raster). Повторного зацикливания нет; при смене темы/стиля состояние fallback, таймер и generation сбрасываются. Устаревшие колбэки `setStyle` игнорируются по generation. Если `styleUrl == null` — используется `styleJson` (или встроенный `osmRasterStyleJson(nightMode)` при обоих пустых). Ошибка загрузки URL-стиля также покрывается этим таймаутом (отдельный listener не требуется).
- **Placeholder (`LocalInspectionMode`):** при `nightMode = true` рисуется тёмный градиент `#0B1220 → #142031 → #1E2C3F`.
- **Тесты:** `GeoThemeTest` (6) — валидный JSON и version 8 для всех 6 тем, уникальные фоны, диапазоны и значения raster-фильтров, отсутствие фильтров у `city`, нормализация неизвестной темы, `styleUrlFor` (OpenFreeMap для `night`, MapTiler/`null` для `city`, `null` для остальных, приоритет override), `attributionFor`, тёмный фон `osmRasterStyleJson(true)`.
- **Компромисс:** OpenFreeMap — публичный keyless-сервис без SLA (для продакшена URL можно переопределить через `GEO_STYLE_URL` или собственный BFF); при недоступности карта деградирует до OSM raster `night`-темы, а не остаётся пустой.
