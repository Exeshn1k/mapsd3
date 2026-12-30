# mapsd3 — карты, навигатор и транспорт Москвы

**«mapsd3»** — офлайн-приложение для Android о Москве: стилизованная карта города, планировщик маршрутов, расписания и «живое» табло наземного транспорта, интерактивная схема метро и оформление на **Material 3 Expressive**. Всё написано на Kotlin и Jetpack Compose; данные и доменная логика вынесены в чистый Kotlin-модуль `:core`, поэтому тот же набор данных и алгоритмов используется в тестах, генераторе тем и iOS-заготовке.

> **Статус:** первый публичный релиз **`1.0.0`**. Данные (места, дороги, маршруты, метро, транспорт) — условные и хранятся в коде; live-фид рассчитывается локально по часам, без сети и GPS. Подробности — в разделах [«Как это работает»](#как-это-работает) и [«Ограничения»](#ограничения).

## Релиз 1.0.0

- **GitHub Releases:** [mapsd3 v1.0.0](https://github.com/Exeshn1k/mapsd3/releases/tag/v1.0.0)
- **CI:** [![Android CI](https://github.com/Exeshn1k/mapsd3/actions/workflows/android.yml/badge.svg)](https://github.com/Exeshn1k/mapsd3/actions/workflows/android.yml)
- **`mapsd3-1.0.0.apk`** — подписанный release-APK для Android 8.0+ (R8/Resource Shrinker, подпись APK Signature Scheme v2 + v3, `applicationId com.mapsd3`, `versionCode 1`).
- **`mapsd3-1.0.0.aab`** — подписанный Android App Bundle для публикации в Google Play.
- **`SHA256SUMS.txt`** — контрольные суммы ассетов.
- Инструкция по воспроизведению релиза и настройке подписи — [`docs/RELEASE.md`](docs/RELEASE.md).

```powershell
# установить подписанный релиз на подключённое устройство
adb install -r mapsd3-1.0.0.apk
adb shell am start -n com.mapsd3/.MainActivity
```

---

## Возможности

### Карта города
- Отрисованная на `Canvas` стилизованная карта Москвы в мировых координатах **1000 × 760** (1 условная единица ≈ 14 м): парки, водоёмы, кварталы, дороги с пробками, подписи с избеганием пересечений.
- **38 мест** в 8 категориях (достопримечательности, метро, кафе, парки, ТЦ, музеи, вокзалы, аптеки), **25 дорог**, **8 парков**, **97 кварталов**, **5 водоёмов**.
- Поиск по местам (`PlaceSearchSheet`), фильтр по категориям, избранное, карточка места с рейтингом и кнопкой «Маршрут», подборка «Рядом с вами».
- На обзорной карте — **5 живых машин** (каждая вторая из десяти машин `#0`), метка «Вы здесь» и метка станции метро, выбранной на схеме.
- Жесты: перетаскивание, pinch-zoom (0.9×–6×), двойное нажатие, плавный spring-полёт камеры к точке или по границам маршрута.
- **4 стиля карты**: «Авто» (подстраивается под тему), «Город», «Ночь», «Схема»; пробки и транспорт на карте включаются в настройках.

### Навигатор
- Планировщик: точки А и Б (выбор из списка мест или свайп-обмен), режимы **Авто / Транспорт / Пешком**, 2–3 варианта маршрута с временем, расстоянием, загрузкой и числом шагов.
- Детерминированный генератор маршрутов: быстрый автомобильный, альтернативный автомобильный (или пеший для коротких поездок 2,0–3,2 км по прямой) и маршрут на общественном транспорте с пересадкой между линиями метро.
- Карта маршрута с камерой по границам, пошаговая инструкция с иконками манёвров (повороты, разворот, метро, пересадка, прибытие).
- Полноэкранный режим **«Начать маршрут»** (`NavigationActiveView`): симуляция движения по полилинии, верхняя карточка текущего шага, прогресс-бар, оставшееся время и расстояние, следующая подсказка, затемнение пройденной части маршрута.

### Транспорт и live-трекинг
- **28 остановок** и **10 маршрутов** (автобус, трамвай, троллейбус, электробус, включая ночной `н1`), поиск, фильтр по виду транспорта, избранные остановки и маршруты.
- Вкладки **«Остановки» / «Маршруты» / «Онлайн»**.
- **Табло остановки** (`StopBoardSheet`): прибытия в реальном времени по каждому маршруту (ближайшая машина, ETA, время прибытия `ЧЧ:ММ`, два следующих рейса по интервалу), часы с секундами, обновление раз в секунду.
- **Карточка маршрута** (`RouteDetailSheet`): схема остановок, статистика, расписание на будни/субботу/воскресенье, машины на линии прямо сейчас с кнопками слежения.
- **Онлайн-карта** (`LiveTransitTab`): **20 машин** (по 2 на каждый из 10 маршрутов), точки остановок, полилиния выбранного маршрута, LIVE-часы, фильтр по виду транспорта, авто-следование камеры за выбранной машиной, карточка слежения с ETA до следующей остановки и конечной, скоростью, загрузкой, кнопками «Маршрут», «Расписание», «В избранное» и «Следить».

### Метро
- Интерактивная офлайн-схема: **14 линий**, **156 записей станций** (122 уникальных названия; 93 записи с `isInterchange = true`), 14 сводок по линиям и 14 ключевых пересадочных узлов.
- Фильтр по линии с плавным приближением камеры, масштаб и панорамирование, пульсация выбранной станции.
- Подписи станций с приоритетом активной линии и выбранной станции, 4 позиции подписи и проверка пересечений в экранных пикселях; точечный hit-testing с допуском 26 dp.
- Карточка станции (линии, округ, «На карте» — переход к точке на городской карте, «О линии»), карточка линии, лист станций линии, поиск по названию, округу или линии.

### Оформление и Material 3 Expressive
- **6 тем** — Изумруд, Лаванда, Закат, Океан, Мята, Ягода; **3 уровня контраста** (стандартный, средний, высокий) × светлая/тёмная тема = **36 готовых `ColorScheme`** по 48 ролям Material 3.
- Режим: светлая / тёмная / системная; **Material You** («Цвета обоев») на Android 12+.
- `MaterialExpressiveTheme` с `MotionScheme.expressive()`, кастомная шкала форм **8 / 12 / 20 / 28 / 36 dp**, emphasized-стили типографики, `ShortNavigationBar` на телефонах и `NavigationRail` при ширине **≥ 720 dp**.
- Настройки оформления хранятся в `SharedPreferences` (тема, режим, контраст, Material You, стиль карты, пробки, транспорт, избранное).

---

## Скриншоты

Файлы скриншотов лежат в `docs/screenshots/` (сгенерированы через `android preview render`).

| Карта | Маршрут | Транспорт |
| --- | --- | --- |
| ![Карта города](docs/screenshots/map.png) | ![Планировщик маршрута](docs/screenshots/route.png) | ![Транспорт: остановки и маршруты](docs/screenshots/transport.png) |

| Онлайн-карта | Табло остановки | Метро |
| --- | --- | --- |
| ![Live-трекинг транспорта](docs/screenshots/live.png) | ![Табло остановки](docs/screenshots/stop-board.png) | ![Схема метро](docs/screenshots/metro.png) |

| Оформление |
| --- |
| ![Настройки оформления](docs/screenshots/settings.png) |

---

## Стек и версии

| Компонент | Версия / значение | Где задано |
| --- | --- | --- |
| Язык | Kotlin (JVM target 17) | `app/build.gradle.kts`, `core/build.gradle.kts` |
| Android Gradle Plugin | 9.5.3 (встроенная поддержка Kotlin в `:app`) | `gradle/libs.versions.toml` |
| Плагин Kotlin (Compose compiler, `:core`) | 2.4.21 | `gradle/libs.versions.toml` |
| Gradle | 9.9.4 | `gradle/wrapper/gradle-wrapper.properties` |
| Compose BOM | 2026.12.00 (Compose UI 1.13.1) | `gradle/libs.versions.toml` |
| Material 3 | 1.5.0 (BOM), включая Expressive API | `gradle/libs.versions.toml` |
| Activity Compose / Lifecycle / Core KTX | 1.12.4 / 2.10.0 / 1.19.1 | `gradle/libs.versions.toml` |
| Иконки | `material-icons-extended` (из BOM) | `gradle/libs.versions.toml` |
| Тесты | JUnit 4.13.2 | `gradle/libs.versions.toml` |
| `compileSdk` | 37.2 (`release(37)` + `minorApiLevel = 2`) | `app/build.gradle.kts` |
| `minSdk` / `targetSdk` | 26 (Android 8.0) / 37 | `app/build.gradle.kts` |
| Java (source/target) | 17 | `app/build.gradle.kts`, `core/build.gradle.kts` |
| Генератор тем | Node.js + `@material/material-color-utilities` 0.2.7 | `tools/package.json` |
| iOS-заготовка | Swift Package, iOS 17+, Swift 5.9 | `ios/MapsD3/Package.swift` |

Внешних сетевых библиотек, ORM и DI-фреймворков нет: только AndroidX, Compose, Material 3 и JUnit.

---

## Структура проекта

```text
md3_maps/
├── app/                                # Android-приложение (Compose UI)
│   └── src/
│       ├── main/java/com/mapsd3/
│       │   ├── MainActivity.kt         # enableEdgeToEdge, ViewModel через фабрику
│       │   ├── AppViewModel.kt         # настройки, избранное, pending*-переходы, AppTab
│       │   ├── PreferencesStore.kt     # SharedPreferencesStore, InMemoryPreferencesStore
│       │   └── ui/
│       │       ├── MapsD3App.kt         # каркас: ShortNavigationBar / NavigationRail, Crossfade
│       │       ├── components/         # MapsD3Components.kt, UiHelpers.kt
│       │       ├── map/                # CityMap.kt, MetroMap.kt, MapStyle.kt
│       │       ├── preview/            # PreviewGallery.kt (12 @Preview)
│       │       ├── screens/            # Map, Navigator, Transport, LiveTransitTab,
│       │       │                       # Metro, Settings, PlaceSearchSheet
│       │       └── theme/              # Theme.kt, ThemePresets.kt, ThemePalettes.kt (генерируется)
│       ├── test/java/com/mapsd3/        # AppStateTest.kt (4 теста)
│       └── main/res/                   # иконка, строки, темы, backup-правила
├── core/                               # чистый Kotlin/JVM: данные и доменная логика
│   └── src/
│       ├── main/kotlin/com/mapsd3/
│       │   ├── data/                   # MapData.kt, MetroData.kt, TransitData.kt, LiveTransit.kt
│       │   └── export/IosDataExporter.kt
│       └── test/kotlin/com/mapsd3/data/  # CoreDataTest.kt (5), LiveTransitTest.kt (6)
├── tools/
│   ├── generate-themes.mjs             # генератор ThemePalettes.kt и DesignTokens.json
│   └── package.json                    # @material/material-color-utilities
├── ios/                                # iOS-заготовка (SwiftUI, см. ios/README.md)
│   ├── Resources/                      # DesignTokens.json, metro.json, transit.json, map-data.json
│   ├── MapsD3/                          # Swift Package: MapsD3Kit, MapsD3App, тесты
│   └── scripts/                        # sync-resources.mjs, check-ios.mjs
├── docs/
│   ├── ARCHITECTURE.md                 # архитектура, live-фид, карта, метро, iOS/KMP
│   ├── DESIGN_SYSTEM.md                # как применён Material 3 Expressive
│   ├── TESTING.md                      # тесты, превью, ручной чек-лист
│   ├── ROADMAP.md                      # сделано и планы
│   ├── RELEASE.md                      # подпись, сборка и публикация релиза
│   ├── releases/v1.0.0.md              # release notes первого релиза
│   ├── ios-port.md                     # заметки о переносе на iOS
│   ├── design-tokens.json              # генерируется tools/generate-themes.mjs
│   └── screenshots/                    # 12 скриншотов для README
├── .github/workflows/android.yml       # CI: тесты, debug APK, проверка release-сборки
├── keystore.properties                 # локальная подпись (в .gitignore, в репозиторий не входит)
├── build.gradle.kts, settings.gradle.kts, gradle.properties
└── gradle/libs.versions.toml, gradle/wrapper/
```

---

## Быстрый старт (Windows PowerShell)

### Требования

- **JDK 17 или новее** (проект компилируется под Java 17; сборка и тесты проверены на JDK 17.0.1). Удобно взять JBR из Android Studio: `C:\Program Files\Android\Android Studio\jbr`.
- **Android SDK**:
  - Platform **Android 37.2** (`platforms;android-37.2`) — именно она указана в `compileSdk { version = release(37) { minorApiLevel = 2 } }`;
  - Build-Tools **37.0.0** (подойдёт и более новая версия);
  - Platform-Tools (`adb`).
- Android Studio с поддержкой AGP 9.5.3 и Compose BOM 2026.12.00 — для запуска и просмотра `@Preview` (сборка из командной строки работает и без неё).

Установить компоненты SDK через `sdkmanager`:

```powershell
$env:ANDROID_HOME = "D:\Android\Sdk"
& "$env:ANDROID_HOME\cmdline-tools\latest\bin\sdkmanager.bat" "platforms;android-37.2" "build-tools;37.0.0" "platform-tools"
```

### Переменные окружения и сборка

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "D:\Android\Sdk"
$env:Path = "$env:JAVA_HOME\bin;$env:ANDROID_HOME\platform-tools;$env:Path"

# Путь к SDK можно не задавать в ANDROID_HOME, а прописать в local.properties:
# sdk.dir=D\:\\Android\\Sdk

.\gradlew.bat :app:assembleDebug
```

Готовый debug-APK: **`app\build\outputs\apk\debug\app-debug.apk`** (applicationId `com.mapsd3`).

### Release-сборка

Для подписи выпуска нужен локальный `keystore.properties` в корне репозитория (он в `.gitignore`; формат и выпуск описаны в [`docs/RELEASE.md`](docs/RELEASE.md)).

```powershell
.\gradlew.bat :app:assembleRelease :app:bundleRelease
# app\build\outputs\apk\release\app-release.apk
# app\build\outputs\bundle\release\app-release.aab
```

Без `keystore.properties` (например, в CI) release-сборка всё равно проверяется R8, но остаётся неподписанной.

### Установка на устройство или эмулятор

```powershell
# Убедитесь, что устройство видно
adb devices

adb install -r app\build\outputs\apk\debug\app-debug.apk
adb shell am start -n com.mapsd3/.MainActivity
```

Если `local.properties` уже содержит `sdk.dir`, переменную `ANDROID_HOME` можно не задавать. Файл `local.properties` машинно-зависимый — не переносите его на другую машину.

---

## Тесты

```powershell
.\gradlew.bat :core:test :app:testDebugUnitTest :app:assembleDebug
```

- `:core:test` — `CoreDataTest` (5 тестов) и `LiveTransitTest` (6 тестов);
- `:app:testDebugUnitTest` — `AppStateTest` (4 теста);
- всего **15 JVM-тестов**, все проходят (проверено 30.12.2026; 0 падений, 0 пропусков).

Отчёты: `core\build\reports\tests\test\index.html` и `app\build\reports\tests\testDebugUnitTest\index.html`. Подробная таблица покрытия, ограничения и чек-лист ручной проверки — в [`docs/TESTING.md`](docs/TESTING.md).

**CI:** workflow [`.github/workflows/android.yml`](.github/workflows/android.yml) (GitHub Actions, `ubuntu-latest`, JDK 17) устанавливает Android SDK 37.2 и build-tools 37.0.0, проверяет iOS-ресурсы (`node ios/scripts/check-ios.mjs`), запускает `:core:test :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease` (R8-сборка без подписи в CI) и загружает `app-debug.apk` артефактом `mapsd3-debug`. Подписанные release-ассеты собираются локально и прикрепляются к GitHub Release.

---

## Генерация тем

Палитры не пишутся руками: `ThemePalettes.kt` и JSON-токены генерируются из seed-цветов через Material Color Utilities (`SchemeTonalSpot`).

```powershell
# из корня репозитория (зависимость уже установлена в tools\node_modules)
node tools\generate-themes.mjs

# если node_modules отсутствует
cd tools; npm ci; cd ..
node tools\generate-themes.mjs
```

Скрипт перезаписывает три файла:

- `app\src\main\java\com\mapsd3\ui\theme\ThemePalettes.kt` — 36 схем `ColorScheme`;
- `docs\design-tokens.json` — справочник токенов (не редактируйте вручную);
- `ios\Resources\DesignTokens.json` — те же токены для iOS.

После генерации для iOS-пакета скопируйте ресурсы: `node ios\scripts\sync-resources.mjs`.

---

## Экспорт данных для iOS

```powershell
.\gradlew.bat :core:exportIosData
node ios\scripts\sync-resources.mjs
node ios\scripts\check-ios.mjs
```

Задача `:core:exportIosData` (модуль `:core`, класс `com.mapsd3.export.IosDataExporterKt`) выгружает в `ios\Resources`:

- `metro.json` — 14 линий со станциями, 14 сводок, 14 названий пересадочных узлов;
- `transit.json` — 28 остановок и 10 маршрутов;
- `map-data.json` — размеры схемы, 25 дорог, 5 водоёмов, 8 парков, 97 кварталов, 38 мест.

`sync-resources.mjs` копирует `ios\Resources\*.json` внутрь таргета `MapsD3Kit` (SwiftPM требует ресурсы внутри каталога таргета), `check-ios.mjs` проверяет JSON, копии и соответствие Swift-моделей без Xcode.

---

## Превью в Android Studio

В `app\src\main\java\com\mapsd3\ui\preview\PreviewGallery.kt` — **12 `@Preview`** (412 × 915 dp): карта в светлой и ночной теме, маршрут, транспорт, онлайн-карта в двух темах, метро и выбранная линия, настройки, табло остановки, карточка маршрута, активная навигация. Превью используют `InMemoryPreferencesStore`, а `LocalInspectionMode` отключает искусственную задержку поиска маршрутов и рассчитывает маршрут сразу.

- В Android Studio: откройте `PreviewGallery.kt` и нажмите **Split / Design** у gutter-иконок `@Preview`.
- Через CLI `android` из Android SDK Command-line Tools 24.0 (проверено; рендер не требует эмулятора или устройства). Ссылка на модуль `:app` обязательна:

```powershell
# список всех @Preview в модуле
android preview list --build-working-dir . :app

# рендер одного или нескольких превью в PNG (+ JSON-дерево компонентов)
android preview render --build-working-dir . -o out\previews :app `
  --fqn com.mapsd3.ui.preview.PreviewGalleryKt.PreviewMapEmerald
```

Именно так сгенерированы все 12 изображений в `docs/screenshots/` (PNG 1080 × 2400). Подробнее — в [`docs/TESTING.md`](docs/TESTING.md).

---

## Как это работает

1. **Офлайн-данные.** `:core` не зависит от Android: `MapData`, `MetroData`, `TransitData` — это `object`'ы с неизменяемыми списками и чистыми функциями поиска и расчётов. Никаких сетевых запросов и базы данных нет.
2. **Детерминированные маршруты.** `MapData.routes(from, to)` строит кривые Catmull-Rom по 5 опорным точкам, сид берётся из FNV-1a-хеша пары мест, а амплитуда изгиба подбирается двоичным поиском (48 итераций) под целевую длину. Один и тот же запрос всегда даёт один и тот же маршрут.
3. **Детерминированный live-фид.** `LiveTransit.vehiclesAt(epochSeconds)` не хранит состояние: положение каждой из 20 машин вычисляется из секунды эпохи по формуле фазы (полный оборот — 240 с, половина — 120 с) и интерполяции вдоль полилинии остановок. `stopArrivals(...)` так же вычисляет ETA, время прибытия и два следующих рейса. Экраны раз в секунду передают `System.currentTimeMillis() / 1000L`, поэтому любой тик, возврат из фона или другое устройство дают одинаковую картину для одной и той же секунды.
4. **Состояние.** `AppViewModel` хранит настройки, избранное и запросы кросс-экранных переходов (`pendingDestinationId`, `pendingMapFocus`, `pendingStopId`, `pendingLiveVehicleId`, `pendingLiveRouteId`), сохраняя их через `PreferencesStore`. Экраны читают `pending*` в `LaunchedEffect` и сразу сбрасывают после обработки.
5. **Замена на реальный API.** Модели `LiveVehicle`, `StopArrival`, `NavRoute`, `TransitRoute` уже отделяют UI от источника данных. Достаточно заменить вызовы `LiveTransit.vehiclesAt` / `vehicleById` / `vehiclesForRoute` / `stopArrivals` и `MapData.routes` на репозиторий с тем же контрактом (REST + WebSocket/SSE, кэш) и собирать результат в `StateFlow` во `AppViewModel`. Точки замены перечислены в [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md#замена-live-фида-на-backend).

Архитектура, формулы, преобразования камеры, метро и переносимость на iOS подробно описаны в [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md); дизайн-решения — в [`docs/DESIGN_SYSTEM.md`](docs/DESIGN_SYSTEM.md).

---

## Ограничения

- **Демонстрационные данные.** Карта, места, остановки, маршруты, линии и станции — условная стилизованная схема Москвы, а не реальная геометрия и не официальные расписания. Координаты — в условной сетке 1000 × 760.
- **Офлайн-симуляция вместо сети.** Живой транспорт, ETA, пробки, загрузка и скорость рассчитываются формулами. Пробки на карте — детерминированный цвет от хеша названия дороги (только магистрали и шоссе); оценка «Пробки N балла» в `NearbyCard` — константа `4`.
- **Нет реального GPS и геолокации.** Позиция пользователя зашита константами `USER_X = 548f`, `USER_Y = 402f` в `MapScreen.kt`; кнопка «Где я» лишь наводит камеру на эту точку. Разрешения на геолокацию в манифесте не запрашиваются.
- **Навигация — симуляция.** В `NavigationActiveView` прогресс растёт на `0.005` каждые 140 мс (около 28 с на весь маршрут) и не зависит от скорости, расстояния или GPS; шаги переключаются равномерно по прогрессу.
- **Нет сетевого API, WebSocket/SSE, push-уведомлений, картографических тайлов и загрузки изображений.** В проекте нет Retrofit/Ktor/OkHttp, Room, DataStore, Hilt/Koin и Navigation Compose; навигация — это состояние `AppViewModel` и `Crossfade` между четырьмя вкладками.
- **Настройки — в `SharedPreferences`.** Избранное и оформление хранятся в `mapsd3_prefs`; экспорта/импорта настроек нет.
- **iOS — заготовка.** Код в `ios/` (Swift Package, iOS 17+) написан без Xcode и не компилировался; проверен только скриптом `ios/scripts/check-ios.mjs`. Часть экранов там — заглушки.
- **Тесты только JVM.** Instrumented- и Compose UI-тестов нет; жесты, Canvas-отрисовка и пиксельные размеры проверяются вручную и через `@Preview`.
- **Релизная подпись.** Release собирается с `isMinifyEnabled = true`, `isShrinkResources = true` и подписывается ключом `mapsd3` (APK Signature Scheme v2 + v3). Keystore и `keystore.properties` намеренно не коммитятся; без них release-сборка неподписана. Резервная копия ключа — обязательное условие для будущих обновлений приложения в Google Play.
- **Локализация.** Интерфейс русскоязычный; строки в основном заданы прямо в Composable-функциях, а не в `strings.xml`.

---

## Планы

Краткосрочно: реальный backend (REST + WebSocket/SSE) за интерфейсом репозитория, GPS и геолокация, маршруты общественного транспорта по расписанию, доведение размеров кастомных кнопок до 48 dp, Compose UI- и screenshot-тесты. Среднесрочно: офлайн-тайлы и реальная геометрия карты, сборка и развитие iOS-версии в Xcode, общий KMP-модуль, виджеты и Wear OS. Подробная дорожная карта с точками изменения кода — в [`docs/ROADMAP.md`](docs/ROADMAP.md).

---

## Документация

- [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) — модули, слои, поток данных, состояние, live-фид, карта и камера, метро, темы, iOS/KMP.
- [`docs/DESIGN_SYSTEM.md`](docs/DESIGN_SYSTEM.md) — цвет, типографика, формы, motion, компоненты, доступность.
- [`docs/TESTING.md`](docs/TESTING.md) — что и как проверяется, превью, ручной чек-лист.
- [`docs/ROADMAP.md`](docs/ROADMAP.md) — что сделано и что дальше.
- [`docs/RELEASE.md`](docs/RELEASE.md) — подпись, сборка APK/AAB, проверка и публикация GitHub Release.
- [`docs/ios-port.md`](docs/ios-port.md) и [`ios/README.md`](ios/README.md) — iOS-заготовка.
