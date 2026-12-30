<p align="center">
  <img src="store/mapsd3-icon-512.png" width="112" alt="mapsd3 icon" />
</p>

<h1 align="center">mapsd3</h1>

<p align="center">
  <b>Карты, маршруты, метро и транспорт в реальном времени — Россия</b><br/>
  <sub>Kotlin · Jetpack Compose · Material 3 Expressive · MapLibre / OpenStreetMap · OTP / GTFS · открытые данные</sub>
</p>

<p align="center">
  <a href="https://github.com/Exeshn1k/mapsd3/actions/workflows/android.yml"><img src="https://github.com/Exeshn1k/mapsd3/actions/workflows/android.yml/badge.svg" alt="Android CI" /></a>
  <a href="https://github.com/Exeshn1k/mapsd3/releases/latest"><img src="https://img.shields.io/github/v/release/Exeshn1k/mapsd3?color=006B5E&label=release" alt="Latest release" /></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?logo=android&logoColor=white" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/Kotlin-2.4-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Material%203-Expressive-006B5E" alt="Material 3 Expressive" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-blue.svg" alt="MIT License" /></a>
</p>

<p align="center">
  <img src="store/mapsd3-cover-1920x1080.png" alt="mapsd3 — карты и маршруты по всей России" width="100%" />
</p>

## О приложении

**mapsd3** — Android-приложение для карт, маршрутов и общественного транспорта России. Картографический слой переведён на **OSS-стек**: рендерер **MapLibre Native**, тайлы и стиль **OpenStreetMap** (MapTiler при наличии ключа), геокодер **Photon** с fallback на **Nominatim**, маршруты **Valhalla** с fallback на **OSRM**, общественный транспорт **OTP2** с деградацией до **GTFS-расписания**. Yandex MapKit остаётся опциональным legacy-fallback (`GEO_PROVIDER=yandex`). Транспорт и метро используют реальные открытые API, а не локальные симуляции. Оформление — **Material 3 Expressive**: динамические темы, контраст, формы, motion и выразительная типографика.

> **Текущая тестовая сборка — [`v1.3.0`](https://github.com/Exeshn1k/mapsd3/releases/tag/v1.3.0)** (`versionCode 4`): миграция карт на OSS (MapLibre + OSM + Photon/Nominatim + Valhalla/OSRM + OTP/GTFS), схема метро по городу и читаемость, BFF `geo-bff/`. APK и AAB приложены к релизу. Ключи в репозиторий не входят: для OSS-режима достаточно работать без ключей на публичных demo-сервисах; для продакшена рекомендуется `MAPTILER_API_KEY` (единственный выбранный ключ) и/или собственный `GEO_BFF_URL`.

## Возможности

### Карты и маршруты — OSS-стек (MapLibre)
- **MapLibre Native Android 13.9.0** — интерактивная карта на тайлах OpenStreetMap: перетаскивание, pinch-zoom, поворот, наклон, двойной тап; маркеры, полилинии, камера, lifecycle, заглушка в `@Preview`. Стиль: локальный OSM raster (с атрибуцией `© OpenStreetMap contributors`) или MapTiler при `MAPTILER_API_KEY`.
- **Поиск и геокодер** — `Photon` (primary) с автоматическим fallback на `Nominatim` при сетевой ошибке/недоступности; поиск по России, карточка места с координатами, ссылка на OpenStreetMap, переход к маршруту. Результаты кэшируются (память + диск, TTL 24 ч).
- **Маршруты** — `Valhalla` (primary) с fallback на `OSRM` (авто — `router.project-osrm.org`, пешком/велосипед — `routing.openstreetmap.de`), полилинии и шаги; кэш 60 мин; активная навигация по геометрии маршрута на MapLibre. Общественный транспорт — `OTP2` (если задан `GEO_OTP_URL`), иначе честная деградация до GTFS/расписания.
- **BFF** — `geo-bff/server.mjs` (Node без зависимостей): `/healthz`, `/api/geo/search`, `/api/geo/reverse`, `/api/geo/route`, `/api/geo/transit`, `/api/geo/style`.
- **Пробки в OSS-режиме отключены:** бесплатного открытого потока нет, ключ под трафик не выбран — приложение не показывает выдуманные баллы.
- **Yandex MapKit** остаётся опциональным fallback при `GEO_PROVIDER=yandex` и наличии ключа; по умолчанию не используется. Чистый экран карты: убрана всплывающая карточка-подсказка над нижним меню.
- Подробности, контракты и матрица деградации — [`docs/GEO_OSS_MIGRATION.md`](docs/GEO_OSS_MIGRATION.md).

### Транспорт и метро — реальные данные
- **Санкт-Петербург, LIVE-карта** — координаты автобусов, трамваев и троллейбусов с официального портала [transport.orgp.spb.ru](https://transport.orgp.spb.ru/) каждые 15 секунд: маркеры на интерактивной карте, список машин, фильтры по виду транспорта, бортовые номера и направления. Справочник маршрутов, остановки, геометрия и ближайшие рейсы по расписанию — оттуда же.
- **Москва, наземный транспорт** — поиск маршрутов, остановки, полилинии и **онлайн-прогноз прибытия** с публичного API «Московского транспорта» (`api.moscowapp.mos.ru/v8.2`). Прогноз на остановке обновляется каждые 20 секунд.
- **Метро Москвы** — официальная схема MosMetro: **22 линии** (включая МЦК и МЦД-1…4), **448 записей станций**, реальные координаты, цвета и пересадки. В карточке станции — **ближайшие поезда в реальном времени** (`prodapp.mosmetro.ru`): направление, время до прибытия, число вагонов и загрузка, обновление каждые 20 секунд.
- **Метро по городу и читаемость** — город в шапке, ручной выбор и автоопределение по координатам (bbox Москвы; вне bbox — честное «схема для города не подключена», без выдуманных схем). Зум-слои подписей (обзор/средний/детальный), halo вокруг подписей, collision avoidance, контрастные линии с подложкой на светлой и тёмной темах, хаб-маркеры и одна подпись на пересадочный узел, читаемые бейджи кодов линий (`8А`, `D1`, `D4А`). Подробности — [`docs/METRO_UX.md`](docs/METRO_UX.md).
- **Без выдуманных данных** — локальная симуляция `LiveTransit` и демо-табло удалены. Без сети показываются ошибка/последние полученные данные, а не сгенерированные координаты. Подробности и endpoints — в [`docs/TRANSPORT_DATA.md`](docs/TRANSPORT_DATA.md).

### Оформление и Material 3 Expressive
- **6 фирменных тем** (Изумруд, Лаванда, Закат, Океан, Мята, Ягода) + **системная тема** на основе акцентного цвета Android / Material You (Android 12+); светлая, тёмная и системная тема; 3 уровня контраста.
- **Новый выбор тем** — ряд крупных трёхцветных круглых образцов в мягком контейнере с двойным кольцом у выбранной темы и кнопкой «•••» для списка всех тем.
- **Навигация и жесты** — нижняя панель / NavigationRail, сохранённые состояния, **системный жест «назад» возвращает на предыдущую вкладку/карточку**, а не закрывает приложение сразу.
- **Иконка в стиле M3 Expressive** — мятный `Cookie9Sided` с навигационной стрелкой, жёлтым sparkle и бирюзовым градиентом; adaptive icon + monochrome-слой для themed icons Android 13+. Исходники для магазина — в [`store/`](store/).

### Офлайн-резерв
- Стилизованная карта Москвы на Canvas (1000 × 760): 38 мест в 8 категориях, 25 дорог, 8 парков, 97 кварталов, 5 водоёмов; интерактивные жесты и 4 стиля карты.
- Офлайн-планировщик и навигатор по демо-местам, избранное, настройки в `SharedPreferences`.

## Скриншоты

Все изображения ниже — рендеры `@Preview` через `android preview render` (PNG 1080 × 2400), **не снимки с устройства**. В превью онлайн-экранов нативный рендерер MapKit заменён заглушкой «Yandex MapKit · онлайн-карта»; на устройстве карта настоящая.

| OSS-карта · MapLibre | OSS-маршрут · MapLibre | Метро MosMetro |
| --- | --- | --- |
| ![OSS-карта](docs/screenshots/oss-map.png) | ![OSS-маршрут](docs/screenshots/oss-route.png) | ![Метро](docs/screenshots/metro-line.png) |

| Транспорт СПб · LIVE | OSS-поиск по России | Выбор темы |
| --- | --- | --- |
| ![Транспорт Санкт-Петербурга](docs/screenshots/transport.png) | ![Поиск по OpenStreetMap](docs/screenshots/oss-search.png) | ![Оформление и выбор темы](docs/screenshots/settings.png) |

| Онлайн-карта Яндекса (legacy) | Онлайн-маршрут Яндекса (legacy) | Офлайн-карта |
| --- | --- | --- |
| ![Онлайн-карта](docs/screenshots/online-map.png) | ![Онлайн-маршрут](docs/screenshots/online-route.png) | ![Карта](docs/screenshots/map.png) |

## Установка

1. Скачайте `mapsd3-1.3.0.apk` со страницы [**Releases → v1.3.0**](https://github.com/Exeshn1k/mapsd3/releases/tag/v1.3.0).
2. Установите на Android 8.0+ (разрешите установку из неизвестных источников). Если ранее была установлена версия со старой иконкой, **удалите её перед установкой** — лаунчер Android кэширует иконки.
3. Или через ADB:

```powershell
adb install -r mapsd3-1.3.0.apk
adb shell am start -n com.mapsd3/.MainActivity
```

APK подписан release-ключом (APK Signature Scheme v2 + v3), `applicationId = com.mapsd3`, `versionCode = 4`, `versionName = 1.3.0`. Universal APK содержит библиотеки MapLibre и Yandex MapKit (legacy fallback) для `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`; для Google Play приложен AAB. SHA-256 и размеры — в [`docs/releases/v1.3.0.md`](docs/releases/v1.3.0.md) и в ассетах релиза.

## Источники данных

| Данные | Источник | Примечание |
| --- | --- | --- |
| Карта, поиск, маршруты (OSS) | **MapLibre** + **OpenStreetMap** (тайлы/стиль; MapTiler при `MAPTILER_API_KEY`) | Без ключа — OSM raster; продакшен — MapTiler/свой сервер |
| Геокодер | **Photon** (`photon.komoot.io` primary) → **Nominatim** (`nominatim.openstreetmap.org` fallback) | Публичные demo/self-hosted; ключ не нужен |
| Автомаршруты | **Valhalla** (`valhalla1.openstreetmap.de` primary) → **OSRM** (router.project-osrm.org / routing.openstreetmap.de) | Fallback помечается `degraded`; продакшен — BFF/self-hosted |
| Общественный транспорт (планирование) | **OTP2** (`GEO_OTP_URL`) → **GTFS**-расписание | Публичного OTP по умолчанию нет; без URL — честная деградация |
| Транспорт Санкт-Петербурга (LIVE) | [`transport.orgp.spb.ru`](https://transport.orgp.spb.ru/) | Официальный портал, без ключа |
| Наземный транспорт Москвы | [`api.moscowapp.mos.ru/v8.2`](https://api.moscowapp.mos.ru/v8.2) | Маршруты, остановки, онлайн-прогноз прибытия |
| Метро Москвы: схема и поезда | [`prodapp.mosmetro.ru`](https://prodapp.mosmetro.ru/) | 22 линии, 448 записей станций, LIVE-поезда у станции |
| Yandex MapKit (legacy fallback) | `com.yandex.android:maps.mobile:4.45.0-full` | Только при `GEO_PROVIDER=yandex` и ключе `MAPKIT_API_KEY` |

Подробное описание endpoints, TLS-исключений и ограничений — [`docs/GEO_OSS_MIGRATION.md`](docs/GEO_OSS_MIGRATION.md), [`docs/TRANSPORT_DATA.md`](docs/TRANSPORT_DATA.md), [`docs/METRO_UX.md`](docs/METRO_UX.md).

## Сборка

Требования: JDK 17, Android SDK Platform 37.2, Build-Tools 37.0.0. Ключ MapKit и путь к SDK — в `local.properties` (файл в `.gitignore`):

```properties
sdk.dir=D\:\\Android\\Sdk
# OSS-режим (по умолчанию) работает без ключей; опционально для продакшена:
# MAPTILER_API_KEY=ваш_ключ_MapTiler
# GEO_BFF_URL=https://ваш-bff.example.org
# GEO_OTP_URL=https://otp.example.org/otp
# GEO_PROVIDER=oss            # или yandex (legacy fallback)
# MAPKIT_API_KEY=ваш_ключ_MapKit  # только для GEO_PROVIDER=yandex
```

```powershell
# unit-тесты (78 тестов: core + app)
.\gradlew.bat :core:test :app:testDebugUnitTest --no-daemon

# debug APK
.\gradlew.bat :app:assembleDebug --no-daemon

# подписанный release APK + AAB (нужен keystore.properties, см. docs/RELEASE.md)
.\gradlew.bat :app:assembleRelease :app:bundleRelease --no-daemon

# reference BFF (Node 18+, без зависимостей)
cd geo-bff; node server.mjs
```

Без ключей приложение запускается в OSS-режиме: MapLibre + OSM raster, Photon/Nominatim и Valhalla/OSRM (с fallback); Yandex MapKit не требуется. В CI ключей нет — сборка и тесты идут в офлайн/keyless-режиме.

## Структура проекта

```text
md3_maps/
├── app/                                # Android (Jetpack Compose, Material 3 Expressive)
│   └── src/main/java/com/mapsd3/
│       ├── geo/                        # OSS-слой: GeoConfig, DirectOssBackend/BffBackend, GeoRepository,
│       │                               #   GeoParsers (Photon/Nominatim/Valhalla/OSRM/OTP), GeoCache, GtfsSchedule
│       ├── metro/                      # MetroCityRegistry/Resolver, политика читаемости, хабы, бейджи
│       ├── transport/                  # Реальные API: SpbOrgpApi, MoscowAppApi, MosMetroApi, HttpJson
│       ├── ui/oss/                     # MapLibre: OssMap/OssMapController, GeoRepositoryProvider
│       ├── ui/screens/                 # Map, Navigator, OssMapScreen, OssNavigatorScreen, Transport, Metro, Settings
│       ├── ui/yandex/                  # Yandex MapKit (legacy fallback, GEO_PROVIDER=yandex)
│       ├── ui/map/                     # CityMap, MetroMap (zoom-слои/halo/пересадки), MapStyle
│       ├── ui/theme/                   # 6 тем × 3 контраста × 2 режима + Material You
│       └── ui/preview/                 # 16 @Preview-экранов
├── core/                               # Kotlin/JVM: MapData, MetroData (генерируется из MosMetro schema), TransitData
├── geo-bff/                            # Reference BFF (Node, без зависимостей): Photon/Nominatim, Valhalla/OSRM, OTP2, style
├── store/                              # Иконка 512×512 и cover 16:9 для магазина приложений
├── tools/                              # generate-themes.mjs, generate-brand-assets.py, generate-metro-data.py
├── docs/                               # Архитектура, дизайн, тесты, OSS-миграция, метро, транспорт, релизы
├── ios/                                # Заготовка SwiftUI (онлайн-слой пока только Android)
└── .github/workflows/android.yml       # CI: iOS-проверка, тесты, debug APK, unsigned release
```

## Тесты и проверки

- **78 JVM-тестов**: `:core` — 5 (`CoreDataTest`), `:app` — 73 (`AppStateTest` 8, `GeoLayerTest` 10, `MetroUxTest` 14, `TransportApiTest` 8, `OnlineHelpersTest` 33).
- `GeoLayerTest` проверяет OSS-конфиг и стиль, парсеры Photon/Nominatim/Valhalla/OSRM/OTP2/BFF, polyline, TTL/disk-кэш, fallback GeoRepository, GTFS-выборку и codec.
- `MetroUxTest` проверяет автоопределение города, зум-политику, бейджи, контраст 22 линий, пересадочные хабы и hit-test.
- `TransportApiTest` проверяет парсеры ORGP, Московского транспорта и MosMetro на реальных форматах ответов.
- `geo-bff/server.mjs` проверен `node --check` и локальным запуском: `/healthz` 200, `/api/geo/search` 200 (Nominatim fallback), `/api/geo/route` 200 (OSRM fallback), `/api/geo/transit` 503 без OTP.
- CI (`.github/workflows/android.yml`) на каждый push запускает iOS-проверку, тесты, `assembleDebug` и `assembleRelease` без ключей.
- В среде разработки не было аппаратной виртуализации, поэтому **OSS-карта/маршруты, онлайн-режим и LIVE-данные не запускались на устройстве/эмуляторе**; проверены сборка, тесты, парсеры, BFF и HTTP-ответы API вне приложения.

## Документация

- [docs/GEO_OSS_MIGRATION.md](docs/GEO_OSS_MIGRATION.md) — план, контракты, OSS-стек, BFF, кэш, fallback, компромиссы
- [docs/METRO_UX.md](docs/METRO_UX.md) — загрузка схемы по городу, читаемость, zoom-слои, пересадки
- [docs/TRANSPORT_DATA.md](docs/TRANSPORT_DATA.md) — источники транспорта и метро, endpoints, TLS, ограничения
- [docs/YANDEX_MAPS.md](docs/YANDEX_MAPS.md) — legacy Yandex MapKit (fallback), ключ, troubleshooting
- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) — архитектура приложения
- [docs/DESIGN_SYSTEM.md](docs/DESIGN_SYSTEM.md) — Material 3 Expressive, темы, компоненты
- [docs/TESTING.md](docs/TESTING.md) — тесты, превью, ручной чек-лист
- [docs/RELEASE.md](docs/RELEASE.md) — подпись, сборка и публикация релизов
- [docs/releases/v1.3.0.md](docs/releases/v1.3.0.md) — release notes тестовой сборки 1.3.0
- [docs/releases/v1.2.0.md](docs/releases/v1.2.0.md) — тестовая сборка 1.2.0 (транспорт, метро, темы)
- [store/README.md](store/README.md) — иконка и обложка для магазина

## Ограничения

- **Пробки:** в OSS-режиме слой пробок отключён — бесплатного открытого потока нет, ключ под трафик не выбран.
- **Публичные demo-сервисы:** Photon, Valhalla, Nominatim и OSRM не дают SLA и ограничены по нагрузке; для продакшена используйте `GEO_BFF_URL`/собственные инстансы. `MAPTILER_API_KEY` — единственный выбранный ключ (векторные тайлы/стиль MapLibre); без него OSM raster только для тестовой сборки.
- **OTP2:** публичного demo по умолчанию нет; без `GEO_OTP_URL` онлайн-планирование общественного транспорта деградирует до GTFS-расписания или честного сообщения.
- **Yandex MapKit** не удалён полностью: доступен как legacy-fallback при `GEO_PROVIDER=yandex` и наличии ключа; по умолчанию не используется.
- **Метро:** подключена только Москва (официальная схема MosMetro); для других городов показывается честное состояние «схема не подключена».
- LIVE-поезда метро и транспортные API зависят от публичных API операторов; при ошибке показываются ошибка/последние данные/«Повторить».
- Интерфейс и документация — на русском языке.

## Лицензия

[MIT](LICENSE) © mapsd3 contributors
