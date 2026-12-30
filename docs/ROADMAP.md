# Дорожная карта «mapsd3»

Текущая версия — **1.1.0 (онлайн-карты Яндекса + офлайн-режим)**: Android-UI на Material 3 Expressive, онлайн-слой Yandex MapKit (карта России, поиск, маршруты, пробки, геолокация), офлайн-ядро `:core` с детерминированным live-фидом, 50 JVM-тестов, экспорт данных и заготовка iOS-приложения.

## 1. Что сделано

**Данные и ядро (`:core`, чистый Kotlin/JVM)**

- `MapData`: карта 1000 × 760 (1 единица ≈ 14 м), 38 мест в 8 категориях, 25 дорог, 8 парков, 97 кварталов, 5 водоёмов; поиск и фильтр мест; детерминированный генератор маршрутов `routes(from, to)` (FNV-1a-сид, кривая Catmull-Rom, подбор амплитуды двоичным поиском) для авто, общественного транспорта и пеших прогулок; кэш маршрутов и `navRouteById`.
- `MetroData`: 14 линий (1–8, 8А, 9, 10, 11, 14, 15), 156 записей станций (122 уникальных названия, 93 записи с `isInterchange`), 14 сводок, 14 ключевых пересадочных узлов, поиск станций с нормализацией `ё → е`.
- `TransitData`: 28 остановок, 10 маршрутов (автобус, трамвай, троллейбус, электробус, ночной), поиск, расписания на 3 типа дня, старый детерминированный генератор `departuresForStop`.
- `LiveTransit`: 2 машины на маршрут (20 всего), движение по полилинии от `epochSeconds`, `HALF_CYCLE_SECONDS = 120`, ETA от 15 ед./мин, `stopArrivals` с `clockTime` и `followingTimes`, `formatClock`.
- `IosDataExporter` + задача `:core:exportIosData`: `metro.json`, `transit.json`, `map-data.json` в `ios/Resources`.

**Онлайн-слой Yandex MapKit (`ui/yandex`, 1.1.0)**

- Зависимость `com.yandex.android:maps.mobile:4.45.0-full` (Maven Central, `yandexMaps = "4.45.0-full"`), ключ `MAPKIT_API_KEY` из `local.properties` / env → `BuildConfig.MAPKIT_API_KEY` (в репозиторий не коммитится).
- `MapsD3Application` (`setApiKey`) и `MainActivity` (`initialize`), разрешения `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_COARSE_LOCATION`, `ACCESS_FINE_LOCATION`; без ключа нативный SDK не инициализируется — офлайн-режим.
- `YandexMap` + `YandexMapController`: Compose-обёртка над `MapView`, камера (`moveTo`, `zoomBy`, `fitBounds` с расчётом зума и сдвигом центра под оверлеи), маркеры 7 стилей (Canvas-битмапы + кэш `ImageProvider`), полилинии, ночной режим, пробки, `UserLocationLayer`, lifecycle (`MapKitFactory.onStart/onStop`, `mapView.onStart/stop/destroy`), сильные ссылки на listener'ы, позиционирование нативного логотипа (`MapLogoPosition`).
- `YandexSearchController` (`SearchManager` ONLINE, `GEO | BIZ`, bbox России 41…82 с.ш. / 19…180 в.д., 20 результатов, разбор организаций и топонимов) и `OnlineSearchSheet` (debounce 600 мс, IME-поиск, загрузка/ошибка/пусто, быстрые города, «Моё местоположение»).
- `YandexRouteController`: `DrivingRouter` (до 3 вариантов), `MasstransitRouter`, `PedestrianRouter`; модели `OnlineTravelMode`, `OnlineEndpoint`, `OnlineRouteStep`, `OnlineRoute`; отмена сессий и токен запроса; чистые функции `parseDurationMinutes`, `parseDistanceKm`, `formatKm`, `polylineLengthKm`.
- `OnlineMapScreen`: карта России, 14 городов (на карте — чипсы первых 8), карточки места («Открыть в Яндекс Картах», «Маршрут») и города («Маршрут сюда», «Искать»), «Где я», «Показать Россию», пробки, кнопка настроек.
- `OnlineNavigatorScreen`: «Откуда/Куда», режимы Авто/Транспорт/Пешком, автопостроение, карточки вариантов, карта маршрута, шаги, полноэкранная симуляция `OnlineNavigationActiveView` по реальной геометрии (`geoPointAlong` с весом cos широты).
- `YandexLocation.kt`: runtime-разрешение, `YandexLocationHolder.lastPoint`, одиночное обновление через `MapKitFactory.createLocationManager()`, `currentLocationEndpoint()`.
- `AppViewModel`: `onlineMapsEnabled` (`online_maps_enabled`, по умолчанию `true`), `updateOnlineMaps`, `pendingOnlineDestination`, `openOnlineRoute`, `consumeOnlineDestination`; `SettingsSheet` — раздел «Онлайн-карты», ссылка на условия использования; обёртки `MapScreen`/`NavigatorScreen` переключают онлайн/офлайн, `LocalInspectionMode` форсит офлайн.
- 33 теста `OnlineHelpersTest` + 2 теста в `AppStateTest`; 3 новых `@Preview` (`PreviewOnlineMap`, `PreviewOnlineNavigator`, `PreviewOnlineSearch`) с заглушкой карты в layoutlib.

**Android-приложение (`:app`)**

- Каркас: `MainActivity` (edge-to-edge, фабрика ViewModel), `AppViewModel` + `PreferencesStore` (`SharedPreferencesStore`, `InMemoryPreferencesStore`), `ShortNavigationBar` / `NavigationRail` (≥ 720 dp), `Crossfade` вкладок, полноэкранный режим навигации.
- Офлайн-экраны (сохранены как резерв и демо): `MapScreen` (Canvas-карта, поиск, категории, карточки, 5 live-машин, `NearbyCard`), `NavigatorScreen` (планировщик + `NavigationActiveView`), `TransportScreen` (3 вкладки, `StopBoardSheet`, `RouteDetailSheet`), `LiveTransitTab` (20 машин, слежение, LIVE-часы), `MetroScreen` + `MetroMap`, `SettingsSheet`, `PlaceSearchSheet`.
- Карта: `CityMap` с камерой `MapCameraState` (pan/zoom/spring `focusOn`/`focusBounds`), маркерами в отдельном `Layout`, 4 стиля в `MapStyle.kt`, пробками, подписями с избеганием пересечений.
- Темы: 6 пресетов × 3 контраста × 2 режима = 36 `ColorScheme` (`ThemePalettes.kt` генерируется), `MaterialExpressiveTheme` + `MotionScheme.expressive()`, шкала форм 8/12/20/28/36 dp, dynamic color на Android 12+.
- 15 `@Preview` в `PreviewGallery.kt`; 50 JVM-тестов (`CoreDataTest` 5, `LiveTransitTest` 6, `AppStateTest` 6, `OnlineHelpersTest` 33); CI `.github/workflows/android.yml` (тесты, debug APK, проверка unsigned release-сборки; без ключа — офлайн-вариант).
- **Релиз 1.0.0:** переименование в `mapsd3` (`applicationId com.mapsd3`), подпись ключом `mapsd3` (v2 + v3), R8 + shrinkResources (APK 1,66 МБ), подписанные APK и AAB, mapping, `SHA256SUMS.txt`, GitHub Release `v1.0.0`.
- **Релиз 1.1.0:** онлайн-карты Яндекса; `versionCode 2`, подписанные с ключом MapKit APK (143 399 314 Б, 4 ABI) и AAB (65 807 742 Б), `mapping-1.1.0.zip`, `SHA256SUMS.txt`, GitHub Release `v1.1.0`; 50 тестов. Онлайн-режим на устройстве/эмуляторе ещё не запускался. Процесс — в [`RELEASE.md`](RELEASE.md), детали — в [`YANDEX_MAPS.md`](YANDEX_MAPS.md).

**Инструменты и iOS-заготовка**

- `tools/generate-themes.mjs`: `ThemePalettes.kt`, `docs/design-tokens.json`, `ios/Resources/DesignTokens.json`.
- `ios/`: Swift Package (iOS 17+), `LiveFeed.swift` — порт live-фида, `Theme.swift` на `DesignTokens.json`, `AppState.swift`, `RootView.swift` с 4 вкладками, Canvas-карта города, табло остановок, список линий; часть экранов — заглушки. Проверка без Xcode: `node ios/scripts/check-ios.mjs`. Онлайн-слой Яндекса в iOS пока не переносился.

## 2. Приоритеты развития

### Этап 1. Проверка и стабилизация онлайн-режима

- **Проверить онлайн-режим на реальных устройствах и эмуляторе** по чек-листу [`TESTING.md`](TESTING.md#8-проверка-онлайн-режима-yandex-mapkit): карта, поиск, маршруты, геолокация, пробки, логотип, ссылки, поведение без сети.
- Добавить smoke-тест в CI с ключом MapKit (GitHub Secrets, только защищённые ветки/теги) и/или ночной прогон на эмуляторе; сейчас CI проверяет только офлайн-вариант.
- Вынести `YandexSearchController`/`YandexRouteController` за интерфейс и добавить Compose-тесты с фейками (загрузка/ошибка/результаты), не требующие сети и ключа.
- Обработать краевые случаи: перезапрос при смене ориентации, восстановление после process death, повтор запроса при возврате в сеть, понятные сообщения при исчерпании лимитов/квот.

### Этап 2. Реальные расписания, транспорт и метро

- Подключить реальные данные общественного транспорта (Яндекс.Расписания / API перевозчика / GTFS-RT) вместо демо-28 остановок и 10 маршрутов; сейчас даже в онлайн-режиме вкладка «Транспорт», табло, live-фид и метро — демо.
- Мультимаршруты общественного транспорта с несколькими видами транспорта, ожиданием на пересадках и пешими плечами; сейчас встроенный `MasstransitRouter` уже даёт такую выдачу для междугородних/городских маршрутов, но без привязки к табло и расписаниям.
- Реальная схема метро (или переход к карте Яндекса со слоем метро) вместо Canvas-схемы; данные о линиях и станциях — из проверенного источника.
- Привязка live-машин к рейсам расписания, прогноз прибытия по нескольким машинам, уведомления о прибытии и виджет ближайшей остановки.
- Ввести репозитории в `:core` (или общем KMP-модуле): `LiveTransitRepository`, `RoutesRepository`, `TransitRepository`; REST + WebSocket/SSE, кэш (Room/SQLite), состояния загрузки/ошибки/офлайна в `AppViewModel`; `LiveTransit` оставить офлайн-фолбэком и эталоном для тестов.

### Этап 3. Навигация в реальном времени

- Перевести `OnlineNavigationActiveView` с симуляции по геометрии на реальный GPS-трекинг: прогресс по пройденному расстоянию, азимут/наклон камеры, пересчёт маршрута при отклонении, голосовые/фоновые подсказки (Foreground Service), экран блокировки.
- Офлайн-навигатор: заменить константы `USER_X = 548f`, `USER_Y = 402f` и таймер `progress += 0.005` реальной позицией и расстоянием (или оставить офлайн-режим явно демонстрационным).
- Маршруты с промежуточными точками, выбор времени выезда, учёт платных дорог/ограничений, сохранение истории и избранных маршрутов.

### Этап 4. Карта, офлайн-тайлы и размер APK

- **Уменьшить APK:** включить ABI splits (`arm64-v8a` + при необходимости `armeabi-v7a`) или распространять только AAB; рассмотреть `maps.mobile` без лишних ABI, App Bundle с Play Feature Delivery; сейчас universal-APK ≈ 143 МБ из-за `libmaps-mobile.so` для 4 ABI.
- Реальный офлайн-режим карты: кэш тайлов/офлайн-регионы Яндекса (если доступно по тарифу) или собственный тайловый движок; сейчас офлайн-карта — стилизованная схема Москвы.
- Текущие 4 стиля (`AUTO`, `CITY`, `NIGHT`, `SCHEMA`) согласовать со стилями MapKit; «Схему» оставить как офлайн-режим.
- Кластеризация маркеров и оптимизация отрисовки при большом числе результатов поиска/маршрутов.

### Этап 5. iOS-порт и KMP

- **iOS-интеграция Yandex MapKit:** подключить Yandex MapKit для iOS (отдельный SDK и ключ), реализовать карту, поиск и маршруты в `MapsD3Kit`/SwiftUI; сейчас онлайн-слой есть только в Android (`ui/yandex`).
- Скомпилировать `ios/MapsD3/Package.swift` в Xcode на macOS, устранить замечания первого запуска (см. `ios/README.md`), добавить `Info.plist` с описанием геолокации, иконку и launch screen.
- Довести iOS-UI: жесты и поиск на Canvas-карте, стили карты, Canvas-схема метро, планировщик и активная навигация; заменить заглушки из `PlaceholderScreens.swift`.
- Вынести `data` из `:core` в KMP-модуль `shared` (`commonMain`), подключить к Android и iOS; Swift-порт `LiveFeed.swift` заменить общим кодом после сверки тестов. Модели онлайн-слоя (`GeoPoint`, `OnlineEndpoint`, `OnlineRoute`) при необходимости вынести в `shared`, оставив контроллеры MapKit платформенными.
- CI для iOS: сборка и Swift-тесты (`LiveFeedTests`, `ModelsDecodingTests`, `ThemeTests`) на macOS-раннере.

### Этап 6. Платформенные возможности

- Виджеты (Glance): ближайшая остановка, время до метро, пробки.
- Wear OS: табло остановки и ближайшие рейсы на часах.
- Плитка быстрых настроек и уведомления о приближении транспорта.
- Android Auto / CarPlay — исследование сценария навигации.
- Экспорт/импорт избранного и настроек (сейчас всё в `SharedPreferences`).

### Этап 7. Дизайн, доступность, качество

- **Цели касания:** увеличить кастомные `MapRoundButton` / `HeaderRoundButton` (44 dp) и кнопки закрытия (38–42 dp) до 48 dp или явно применять `minimumInteractiveComponentSize()`; проверить `ShortNavigationBar`, карточки и онлайн-оверлеи при крупном системном шрифте.
- **Доступность:** добавить семантические узлы для станций метро и подписей Canvas-карты (или альтернативный список), озвучку выбранной машины и станции в TalkBack; проверить `contentDescription` онлайн-кнопок и маркеров (маркеры MapKit — не Compose-узлы, нужен альтернативный доступ к результатам поиска/маршрута).
- **Локализация:** вынести строки из Composable-функций в `strings.xml`, добавить английскую локаль; сейчас в ресурсах только `app_name`.
- **Контраст:** расширить автотест на цвета карты, метро, `LiveDot`, тёмные контейнеры и заглушку карты в превью; проверить тему «Схема».
- **Тесты:** Compose UI-тесты, instrumented smoke-тест, скриншотные тесты 15 `@Preview`, тест генератора тем и экспорта JSON, точные assert'ы на количество данных, тесты онлайн-контроллеров с фейками.
- **Инженерия:** ktlint/detekt, автоматизация changelog и версионирования, подписанные релизные сборки в CI через GitHub Secrets (сейчас подпись и ключ MapKit — локально: `docs/RELEASE.md`), baseline-профили и macrobenchmark.

## 3. Принципы, которые не стоит ломать

1. `:core` остаётся чистым Kotlin без Android-зависимостей — это залог тестируемости и переносимости на iOS/KMP.
2. Онлайн-слой изолирован: MapKit используется только в `ui/yandex` (и инициализации в `MapsD3Application`/`MainActivity`), а модели `YandexConfig` (`GeoPoint`, `YandexPlace`, `OnlineEndpoint`, `OnlineRoute`) не зависят от классов MapKit и тестируются на JVM.
3. Офлайн-режим — обязательный резерв: без ключа, без сети и при выключенном переключателе приложение полностью работоспособно; `LocalInspectionMode` всегда показывает офлайн (или заглушку карты в онлайн-превью).
4. Модели `LiveVehicle`, `StopArrival`, `NavRoute`, `TransitRoute`, `MetroLine` — стабильный контракт между UI, тестами, экспортом и iOS; менять их лучше аддитивно.
5. Детерминированный `LiveTransit` сохраняется как офлайн-режим и эталон: тот же `epochSeconds` на Android, в тестах и в `LiveFeed.swift` даёт одинаковый результат.
6. Тема и палитры генерируются, а не правятся руками: изменения — через `tools/generate-themes.mjs` и `node ios/scripts/sync-resources.mjs`.
7. Данные для iOS экспортируются из `:core` (`:core:exportIosData`), а не дублируются вручную.
8. Секреты (ключ MapKit, keystore, пароли) не попадают в репозиторий, документацию и CI-логи; ключ передаётся только через `local.properties`/переменную окружения.
9. Требования Яндекса соблюдаются: нативный логотип и копирайт MapKit не скрываются и не перекрываются, ссылка на условия использования доступна в настройках.

## 4. Риски и открытые вопросы

- **Непроверенный онлайн-рантайм.** Код компилируется и собирается, но карта/поиск/маршруты/геолокация не запускались на устройстве; первый запуск может выявить проблемы с ключом (активация, Play Integrity, ограничения), ABI или поведением MapKit в конкретной прошивке.
- **Лимиты и тарификация MapKit.** Бесплатные объёмы и квоты зависят от тарифа Яндекса и могут измениться; при росте аудитории нужен контроль расходов и, возможно, платный тариф (см. `docs/YANDEX_MAPS.md`).
- **Зависимость от Яндекса.** Карта, поиск и маршруты недоступны без сети и без серверов Яндекса; офлайн-режим остаётся демо и не заменяет полноценные офлайн-карты.
- **Размер APK.** Нативные библиотеки MapKit для 4 ABI дают ≈ 143 МБ; без ABI splits/App Bundle распространение затруднено.
- **Демо-транспорт и метро.** Расписания, табло, live-фид и метро не связаны с онлайном; для реальных данных нужны источники и договорённости об использовании API.
- **Точность ETA в демо.** В офлайн-режиме ETA считается от фиксированной скорости 15 ед./мин, а `speedKmh` — отдельный декоративный атрибут.
- **iOS без Xcode и без онлайн-слоя.** Пакет в `ios/` ни разу не компилировался; интеграция Yandex MapKit для iOS ещё не начиналась.
- **Единый источник строк.** Часть текста зашита в Composable и в `:core` — локализация потребует рефакторинга.
