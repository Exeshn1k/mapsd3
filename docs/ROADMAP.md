# Дорожная карта «mapsd3»

Текущая версия — **1.0.0 (демо, offline-first)**: полноценный Android-UI на Material 3 Expressive, чистый Kotlin-модуль данных, детерминированный live-фид, 15 JVM-тестов, экспорт данных и заготовка iOS-приложения.

## 1. Что сделано

**Данные и ядро (`:core`, чистый Kotlin/JVM)**

- `MapData`: карта 1000 × 760 (1 единица ≈ 14 м), 38 мест в 8 категориях, 25 дорог, 8 парков, 97 кварталов, 5 водоёмов; поиск и фильтр мест; детерминированный генератор маршрутов `routes(from, to)` (FNV-1a-сид, кривая Catmull-Rom, подбор амплитуды двоичным поиском) для авто, общественного транспорта и пеших прогулок; кэш маршрутов и `navRouteById`.
- `MetroData`: 14 линий (1–8, 8А, 9, 10, 11, 14, 15), 156 записей станций (122 уникальных названия, 93 записи с `isInterchange`), 14 сводок, 14 ключевых пересадочных узлов, поиск станций с нормализацией `ё → е`.
- `TransitData`: 28 остановок, 10 маршрутов (автобус, трамвай, троллейбус, электробус, ночной), поиск, расписания на 3 типа дня, старый детерминированный генератор `departuresForStop`.
- `LiveTransit`: 2 машины на маршрут (20 всего), движение по полилинии от `epochSeconds`, `HALF_CYCLE_SECONDS = 120`, ETA от 15 ед./мин, `stopArrivals` с `clockTime` и `followingTimes`, `formatClock`.
- `IosDataExporter` + задача `:core:exportIosData`: `metro.json`, `transit.json`, `map-data.json` в `ios/Resources`.

**Android-приложение (`:app`)**

- Каркас: `MainActivity` (edge-to-edge, фабрика ViewModel), `AppViewModel` + `PreferencesStore` (`SharedPreferencesStore`, `InMemoryPreferencesStore`), `ShortNavigationBar` / `NavigationRail` (≥ 720 dp), `Crossfade` вкладок, полноэкранный режим навигации.
- Экраны: `MapScreen` (Canvas-карта, поиск, категории, карточки, 5 live-машин, `NearbyCard`), `NavigatorScreen` (планировщик + `NavigationActiveView`), `TransportScreen` (3 вкладки, `StopBoardSheet`, `RouteDetailSheet`), `LiveTransitTab` (20 машин, слежение, LIVE-часы), `MetroScreen` + `MetroMap` (фильтр линий, подписи с collision avoidance, hit-testing, поиск, листы), `SettingsSheet`, `PlaceSearchSheet`.
- Карта: `CityMap` с камерой `MapCameraState` (pan/zoom/spring `focusOn`/`focusBounds`), маркерами в отдельном `Layout`, 4 стиля в `MapStyle.kt`, пробками, подписями с избеганием пересечений.
- Темы: 6 пресетов × 3 контраста × 2 режима = 36 `ColorScheme` (`ThemePalettes.kt` генерируется), `MaterialExpressiveTheme` + `MotionScheme.expressive()`, шкала форм 8/12/20/28/36 dp, dynamic color на Android 12+.
- 12 `@Preview` в `PreviewGallery.kt`; 15 JVM-тестов (`CoreDataTest` 5, `LiveTransitTest` 6, `AppStateTest` 4); CI `.github/workflows/android.yml` (тесты, debug APK, проверка unsigned release-сборки).
- **Релиз 1.0.0:** переименование в `mapsd3` (`applicationId com.mapsd3`), подпись ключом `mapsd3` (APK Signature Scheme v2 + v3), `isMinifyEnabled = true` + `isShrinkResources = true` (APK 1,66 МБ), подписанные APK и AAB, R8 mapping, `SHA256SUMS.txt`, GitHub Release `v1.0.0`; процесс — в [`RELEASE.md`](RELEASE.md).

**Инструменты и iOS-заготовка**

- `tools/generate-themes.mjs`: `ThemePalettes.kt`, `docs/design-tokens.json`, `ios/Resources/DesignTokens.json`.
- `ios/`: Swift Package (iOS 17+), `LiveFeed.swift` — порт live-фида, `Theme.swift` на `DesignTokens.json`, `AppState.swift`, `RootView.swift` с 4 вкладками, Canvas-карта города, табло остановок, список линий; часть экранов — заглушки. Проверка без Xcode: `node ios/scripts/check-ios.mjs`.

## 2. Приоритеты развития

### Этап 1. Реальный backend и live-данные

- Ввести репозитории в `:core` (или общем KMP-модуле): `LiveTransitRepository`, `RoutesRepository`, `TransitRepository` с моделями `LiveVehicle`, `StopArrival`, `NavRoute`, `TransitRoute` без изменений.
- Подключить REST (снимок табло, расписания, маршруты) и WebSocket/SSE (позиции машин, задержки); ETA считать на сервере или по тем же правилам, что в `LiveTransit`.
- Хранить поток в `AppViewModel` (`StateFlow`), добавить состояния загрузки/ошибки/офлайна; `LiveTransit` оставить офлайн-фолбэком и эталоном для тестов.
- Добавить кэш: Room или SQLite (сейчас в проекте нет ни того, ни другого) для остановок, маршрутов, расписаний и последних позиций; DataStore — для настроек при желании.
- Точки изменения: `MapScreen.kt`, `LiveTransitTab.kt`, `TransportScreen.kt` (вызовы `LiveTransit.*` и `TransitData.departuresForStop`), `NavigatorScreen.kt` (`MapData.routes`).

### Этап 2. GPS, геолокация и честная навигация

- Запросить `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION`, подключить FusedLocationProvider; заменить константы `USER_X = 548f`, `USER_Y = 402f` в `MapScreen.kt` реальной позицией.
- Перевести `NavigationActiveView` с таймера (`progress += 0.005` каждые 140 мс) на прогресс по пройденному расстоянию/геометрии, добавить азимут, пересчёт маршрута при отклонении, голосовые/фоновые подсказки (Foreground Service), экран блокировки.
- Кнопка «Где я» должна центрировать реальную позицию; добавить режим «следить за мной» на карте и live-карте.
- Пересчитать масштаб мира: сейчас 1 единица ≈ 14 м условно, реальные координаты потребуют проекции (например, Web Mercator).

### Этап 3. Общественный транспорт по расписанию

- Реальные данные о маршрутах, остановках и расписаниях (GTFS/GTFS-RT или API перевозчика) вместо 28 остановок и 10 маршрутов.
- Мультимаршруты общественного транспорта: несколько видов транспорта, время ожидания на пересадках, пешие плечи, сравнение вариантов по времени и числу пересадок; сейчас `buildTransitRoute` использует упрощённую схему из 7 линий метро.
- Привязка live-машин к рейсам расписания, прогноз прибытия по нескольким машинам (сейчас в `stopArrivals` показывается только ближайшая, а два следующих времени считаются по интервалу).
- Уведомления о прибытии и виджет ближайшей остановки.

### Этап 4. Карта и офлайн-тайлы

- Заменить условную Canvas-карту на реальные векторные/растровые тайлы Москвы (MapLibre/Mapbox/собственный рендерер) с офлайн-кэшем регионов; сохранить кастомные маркеры, стили и карточки «mapsd3».
- Текущие 4 стиля (`AUTO`, `CITY`, `NIGHT`, `SCHEMA`) и `MapRenderStyle` перенести на стили тайлового движка или оставить Canvas-режим как «Схему».
- Дорожная графовая маршрутизация (сейчас маршруты — синтетические кривые) с учётом пробок, односторонних улиц и ограничений.
- 3D-здания, парковки, камеры, слои велопарковок — по мере появления источников данных.

### Этап 5. iOS-порт и KMP

- Скомпилировать `ios/MapsD3/Package.swift` в Xcode на macOS, устранить замечания первого запуска (см. `ios/README.md`), добавить `Info.plist` с описанием геолокации, иконку и launch screen.
- Довести iOS-UI: жесты и поиск на Canvas-карте, стили карты, Canvas-схема метро, планировщик и активная навигация; заменить заглушки из `PlaceholderScreens.swift`.
- Вынести `data` из `:core` в KMP-модуль `shared` (`commonMain`), подключить к Android и iOS; Swift-порт `LiveFeed.swift` заменить общим кодом после сверки тестов.
- CI для iOS: сборка и Swift-тесты (`LiveFeedTests`, `ModelsDecodingTests`, `ThemeTests`) на macOS-раннере.

### Этап 6. Платформенные возможности

- Виджеты (Glance): ближайшая остановка, время до метро, пробки.
- Wear OS: табло остановки и ближайшие рейсы на часах.
- Плитка быстрых настроек и уведомления о приближении транспорта.
- Android Auto / CarPlay — исследование сценария навигации.
- Экспорт/импорт избранного и настроек (сейчас всё в `SharedPreferences`).

### Этап 7. Дизайн, доступность, качество

- **Цели касания:** увеличить кастомные `MapRoundButton` / `HeaderRoundButton` (44 dp) и кнопки закрытия (38–42 dp) до 48 dp или явно применять `minimumInteractiveComponentSize()`; проверить `ShortNavigationBar` и карточки при крупном системном шрифте.
- **Доступность Canvas:** добавить семантические узлы для станций метро и подписей карты (или альтернативный список), озвучку выбранной машины и станции в TalkBack.
- **Локализация:** вынести строки из Composable-функций в `strings.xml`, добавить английскую локаль; сейчас в ресурсах только `app_name`.
- **Контраст:** расширить автотест на цвета карты, метро, `LiveDot` и тёмные контейнеры; проверить тему «Схема».
- **Тесты:** Compose UI-тесты, instrumented smoke-тест, скриншотные тесты 12 `@Preview`, тест генератора тем и экспорта JSON, точные assert'ы на количество данных.
- **Инженерия:** ktlint/detekt, автоматизация changelog и версионирования, подписанные релизные сборки в CI через GitHub Secrets (сейчас подпись выполняется локально: `docs/RELEASE.md`), baseline-профили и macrobenchmark.

## 3. Принципы, которые не стоит ломать

1. `:core` остаётся чистым Kotlin без Android-зависимостей — это залог тестируемости и переносимости на iOS/KMP.
2. Модели `LiveVehicle`, `StopArrival`, `NavRoute`, `TransitRoute`, `MetroLine` — стабильный контракт между UI, тестами, экспортом и iOS; менять их лучше аддитивно.
3. Детерминированный `LiveTransit` сохраняется как офлайн-режим и эталон: тот же `epochSeconds` на Android, в тестах и в `LiveFeed.swift` даёт одинаковый результат.
4. Тема и палитры генерируются, а не правятся руками: изменения — через `tools/generate-themes.mjs` и `node ios/scripts/sync-resources.mjs`.
5. Данные для iOS экспортируются из `:core` (`:core:exportIosData`), а не дублируются вручную.

## 4. Риски и открытые вопросы

- **Источники данных.** Для реального транспорта и карт нужны условия использования API/тайлов; до их появления демо-данные остаются условными.
- **Точность ETA.** В демо ETA считается от фиксированной скорости 15 ед./мин, а `speedKmh` — отдельный декоративный атрибут; при переходе на backend нужно единое определение ETA.
- **Производительность.** `LiveTransit.vehiclesAt` каждый вызов пересобирает полилинии 10 маршрутов; при росте числа маршрутов потребуется кэш геометрии. Карта на Canvas при большом числе маркеров может потребовать кластеризации.
- **iOS без Xcode.** Пакет в `ios/` ни разу не компилировался; первый запуск в Xcode может выявить мелкие несоответствия, несмотря на `check-ios.mjs`.
- **Единый источник строк.** Часть текста зашита в Composable и в `:core` (названия, инструкции маршрутов) — локализация потребует рефакторинга.
