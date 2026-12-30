# mapsd3 — карты и навигатор России: онлайн на Yandex MapKit + офлайн-режим

**«mapsd3»** — Android-приложение с картами и навигатором: **онлайн-карты всей России на Yandex MapKit** (поиск по городам, адресам и организациям, автомобильные, общественные и пешеходные маршруты, пробки, геолокация) и **офлайн-режим** со стилизованной картой Москвы, демо-навигатором, демо-транспортом и схемой метро. Интерфейс — на **Material 3 Expressive**, всё написано на Kotlin и Jetpack Compose; офлайн-данные и доменная логика вынесены в чистый Kotlin-модуль `:core`.

> **Статус:** релиз **`1.1.0`** (`versionCode 2`) — добавлены онлайн-карты Яндекса. Ключ MapKit в репозиторий не входит: без него (и в CI) приложение собирается и работает как офлайн-карта. Онлайн-режим проверен сборкой, тестами и артефактами, но **не запускался на устройстве/эмуляторе** — см. [«Ограничения»](#ограничения).

## Релиз 1.1.0

- **GitHub Releases:** [mapsd3 v1.1.0](https://github.com/Exeshn1k/mapsd3/releases/tag/v1.1.0) · release notes: [`docs/releases/v1.1.0.md`](docs/releases/v1.1.0.md)
- **CI:** [![Android CI](https://github.com/Exeshn1k/mapsd3/actions/workflows/android.yml/badge.svg)](https://github.com/Exeshn1k/mapsd3/actions/workflows/android.yml)
- **Подпись:** APK Signature Scheme v2 + v3, `applicationId com.mapsd3`, `versionCode 2`, `versionName 1.1.0`, R8 + Resource Shrinker; release собран с ключом MapKit.

| Ассет | Размер | SHA-256 |
| --- | --- | --- |
| `mapsd3-1.1.0.apk` (universal, 4 ABI) | 143 399 314 Б | `1d3e44af1355449f0d13b11cb424d06a2fddc21c1bc898120024e8ecc4075cf8` |
| `mapsd3-1.1.0.aab` | 65 807 742 Б | `87b32fee4c1fb4c341b1acd7f758d2680b17096f38476aa3de0895484899c2b4` |
| `mapping-1.1.0.zip` (R8 mapping) | 3 348 638 Б | `d118314f23e449a55846fae20c45c1d7e70ba1cf687d5a7c175957d0f5d47ef9` |
| `SHA256SUMS.txt` | — | суммы трёх файлов выше |

APK большой (≈ 143 МБ, 136,8 МиБ), потому что universal-сборка содержит нативные библиотеки MapKit для `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`; AAB меньше за счёт split по ABI.

```powershell
adb install -r mapsd3-1.1.0.apk
adb shell am start -n com.mapsd3/.MainActivity
```

История релизов: [`v1.0.0`](https://github.com/Exeshn1k/mapsd3/releases/tag/v1.0.0) ([release notes](docs/releases/v1.0.0.md)) — офлайн-карта Москвы, 15 тестов, APK 1,66 МБ. Инструкция по воспроизведению релиза и настройке подписи — [`docs/RELEASE.md`](docs/RELEASE.md).

---

## Онлайн-карты Яндекс

- **Зависимость:** `com.yandex.android:maps.mobile:4.45.0-full` (Maven Central), версия задана в `gradle/libs.versions.toml` (`yandexMaps`).
- **Ключ:** `MAPKIT_API_KEY` в `local.properties` в корне проекта (или переменная окружения с тем же именем); при сборке он попадает в `BuildConfig.MAPKIT_API_KEY`. `local.properties` в `.gitignore` — ключ не коммитится.
- **Ключ в кабинете Яндекса:** продукт MapKit SDK (Mobile SDK), статус Active; активация занимает ~15 минут (иногда дольше). Обязательной привязки к SHA-1 документация MapKit не требует (в 4.45 целостность проверяется через Google Play Integrity); если включаете опциональное ограничение по приложению — package `com.mapsd3` (один для debug и release, без suffix). Справочно, если форма потребует подпись: SHA-1 debug `89:79:0C:CC:9A:4B:7B:40:88:A0:27:FB:93:41:DB:19:A3:5E:21:5D`, SHA-1 release `2D:49:ED:E2:87:F4:03:E1:B0:E7:20:BF:12:C1:80:60:E4:4B:EA:CF` (SHA-256 сертификата `5597bd7e…bddb39`).
- **Проверка ключа:** публичного HTTP-способа нет (`setApiKey` ключ не валидирует) — только запуск на устройстве/эмуляторе и `adb logcat` (`Forbidden` / `Invalid client information`).
- **Без ключа** приложение работает в офлайн-режиме (Canvas-карта); в настройках есть раздел «Онлайн-карты» с переключателем «Яндекс Карты (онлайн)» — выключение возвращает офлайн-демо.
- **В CI ключа нет**, поэтому CI собирает и проверяет офлайн-вариант.
- **Условия и атрибуция:** в настройках («О программе») при наличии ключа есть ссылка «Условия использования сервиса Яндекс.Карты» (`yandex.ru/legal/maps_termsofuse`); логотип и копирайт на карте — нативные, от MapKit.

```properties
# local.properties
sdk.dir=D\:\\Android\\Sdk
MAPKIT_API_KEY=ваш_ключ_MapKit
```

Подробно — ключ, ограничения, архитектура, лимиты, troubleshooting и приватность: [`docs/YANDEX_MAPS.md`](docs/YANDEX_MAPS.md). Официальные материалы: [getting started](https://yandex.ru/dev/mapkit/doc/ru/android/generated/getting_started), [yandex/mapkit-android-demo](https://github.com/yandex/mapkit-android-demo).

---

## Возможности

### Онлайн-карты и навигатор (Yandex MapKit)
- **Карта России:** реальная карта Яндекса, ночной режим следует теме/стилю, слой пробок, синяя точка пользователя, кнопки «+ / −», «Где я», «Показать Россию». Встроенные логотип и копирайт Яндекса рисует сам MapKit (не скрываются и не перекрываются карточками — экраны сдвигают их в свободную зону через `MapLogoPosition`); своего дубликата «© Яндекс» нет.
- **14 городов** для быстрого перехода (на карте — чипсы первых 8, в поиске — все 14): Москва, Санкт-Петербург, Казань, Екатеринбург, Новосибирск, Нижний Новгород, Сочи, Владивосток, Калининград, Краснодар, Крым/Симферополь, Мурманск, Якутск, Владикавказ.
- **Поиск по России:** лист с полем ввода, debounce 600 мс, поиском по IME, состояниями загрузки/ошибки/пусто, быстрыми городами и «Моё местоположение»; топонимы и организации (адрес, категория, часы работы, расстояние), до 20 результатов в границах 41…82 с.ш., 19…180 в.д.
- **Карточка места:** категория, часы, координаты, «Открыть в Яндекс Картах» (ссылка `yandex.ru/maps` на точку), «Маршрут» → вкладка «Маршрут» с выбранным пунктом назначения; **карточка города:** «Маршрут сюда», «Искать».
- **Планировщик:** «Откуда / Куда» с поиском и обменом точек, режимы **Авто / Транспорт / Пешком**, автопостроение через Яндекс (`DrivingRouter` — до 3 вариантов, `MasstransitRouter`, `PedestrianRouter`), карта маршрута с полилиниями и маркерами А/Б, карточки вариантов, шаги.
- **Активная навигация:** полноэкранная симуляция движения по реальной геометрии маршрута — маркер «Я», прогресс, текущий и следующий шаг, оставшееся время/расстояние, камера следует за маркером, «Завершить». По умолчанию: «Моё местоположение» (или Москва) → Санкт-Петербург, Дворцовая площадь.
- **Геолокация:** runtime-разрешение по действию пользователя, «Где я» на карте, «Моё местоположение» для пункта «Откуда».

### Офлайн-карта Москвы (резерв и демо)
- Стилизованная карта на `Canvas` в мировых координатах **1000 × 760**: **38 мест** в 8 категориях, **25 дорог**, **8 парков**, **97 кварталов**, **5 водоёмов**.
- Поиск по местам, фильтр категорий, избранное, карточка места, подборка «Рядом с вами», **5 живых машин** на обзоре, метка «Вы здесь».
- Жесты: перетаскивание, pinch-zoom (0.9×–6×), двойное нажатие, spring-полёт камеры; **4 стиля карты**: «Авто», «Город», «Ночь», «Схема».

### Навигатор (офлайн-демо)
- Планировщик А/Б по демо-местам, режимы **Авто / Транспорт / Пешком**, 2–3 детерминированных варианта маршрута (быстрый автомобильный, альтернативный автомобильный или пеший для коротких поездок, общественный транспорт с пересадкой), карта маршрута, шаги и полноэкранная симуляция `NavigationActiveView`.

### Транспорт и live-трекинг (демо)
- **28 остановок**, **10 маршрутов** (автобус, трамвай, троллейбус, электробус, ночной `н1`), вкладки «Остановки» / «Маршруты» / «Онлайн», избранное, фильтр по виду транспорта.
- **Табло остановки** (`StopBoardSheet`) и **карточка маршрута** (`RouteDetailSheet`) с расписанием на будни/субботу/воскресенье; **«Онлайн»** (`LiveTransitTab`) — 20 машин, авто-следование камеры, карточка слежения (ETA до следующей остановки и конечной, скорость, загрузка).
- Это **демонстрационные** данные: live-фид и ETA считаются локально по часам, а не по данным Яндекс.Расписаний.

### Метро (демо)
- Интерактивная офлайн-схема: **14 линий**, **156 записей станций** (122 уникальных названия), 14 сводок, 14 пересадочных узлов; фильтр по линии, zoom/pan, подписи без наложений, карточка станции/линии, поиск, переход «На карте».

### Оформление и Material 3 Expressive
- **6 тем** — Изумруд, Лаванда, Закат, Океан, Мята, Ягода; **3 уровня контраста** × светлая/тёмная тема = **36 `ColorScheme`**; режим светлая/тёмная/системная; **Material You** на Android 12+.
- `MaterialExpressiveTheme` + `MotionScheme.expressive()`, шкала форм **8 / 12 / 20 / 28 / 36 dp**, `ShortNavigationBar` на телефонах и `NavigationRail` при ширине **≥ 720 dp**.
- Настройки в `SharedPreferences`: тема, режим, контраст, Material You, стиль карты, пробки, транспорт, онлайн-карты, избранное.

---

## Скриншоты

Файлы лежат в `docs/screenshots/` (PNG 1080 × 2400, сгенерированы через `android preview render`).

**Важно:** все скриншоты — это `@Preview`-рендеры, а не снимки с устройства.

- `map.png`, `map-dark.png`, `route.png`, `transport.png`, `live.png`, `live-dark.png`, `metro.png`, `metro-line.png`, `settings.png`, `stop-board.png`, `route-sheet.png`, `navigation.png` показывают **офлайн-демо-режим**: обёртки `MapScreen`/`NavigatorScreen` в `LocalInspectionMode` принудительно выбирают офлайн-экраны, потому что нативный рендерер MapKit в `@Preview` не работает.
- `online-map.png`, `online-route.png`, `online-search.png` — превью онлайн-экранов (`PreviewOnlineMap`, `PreviewOnlineNavigator`, `PreviewOnlineSearch`): Compose-оверлеи настоящие, а сам `YandexMap` в layoutlib заменён заглушкой «Yandex MapKit · онлайн-карта». **Это не реальные тайлы и не скриншоты работающей карты Яндекса.**

| Карта (офлайн-демо) | Маршрут (офлайн-демо) | Транспорт (демо) |
| --- | --- | --- |
| ![Карта города](docs/screenshots/map.png) | ![Планировщик маршрута](docs/screenshots/route.png) | ![Транспорт: остановки и маршруты](docs/screenshots/transport.png) |

| Онлайн-карта (превью с заглушкой) | Онлайн-маршрут (превью с заглушкой) | Поиск по России (превью) |
| --- | --- | --- |
| ![Онлайн-карта: превью с заглушкой Yandex MapKit](docs/screenshots/online-map.png) | ![Онлайн-маршрут: превью с заглушкой Yandex MapKit](docs/screenshots/online-route.png) | ![Поиск по России: превью листа](docs/screenshots/online-search.png) |

| Live-транспорт (демо) | Табло остановки (демо) | Метро (демо) |
| --- | --- | --- |
| ![Live-трекинг транспорта](docs/screenshots/live.png) | ![Табло остановки](docs/screenshots/stop-board.png) | ![Схема метро](docs/screenshots/metro.png) |

| Оформление |
| --- |
| ![Настройки оформления](docs/screenshots/settings.png) |

---

## Айдентика и материалы для магазина

- **Иконка приложения** переделана в стиле Material 3 Expressive и повторяет `BrandMark`: мятный `Cookie9Sided`-бейдж (`#9FF2E2`) с тёмно-бирюзовой навигационной стрелкой (`#00201B`), жёлтый sparkle (`#FFD45C`) и глубокий бирюзовый градиент (`#008A78 → #006B5E → #003B33`). Adaptive icon состоит из `ic_launcher_background.xml`, `ic_launcher_foreground.xml` и отдельного монохромного слоя `ic_launcher_monochrome.xml` для themed icons Android 13+.
- **Для магазина приложений:** `store/mapsd3-icon-512.png` (512 × 512, 32-бит RGBA) и `store/mapsd3-cover-1920x1080.png` (16:9, 1920 × 1080).
- **Воспроизводимость:** `python tools/generate-brand-assets.py` (Pillow + шрифты Segoe UI) заново генерирует vector-иконки и store-ассеты; описание — [`store/README.md`](store/README.md).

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
| **Yandex MapKit** | `com.yandex.android:maps.mobile:4.45.0-full` (Maven Central) | `gradle/libs.versions.toml` (`yandexMaps`) |
| Тесты | JUnit 4.13.2 | `gradle/libs.versions.toml` |
| `compileSdk` | 37.2 (`release(37)` + `minorApiLevel = 2`) | `app/build.gradle.kts` |
| `minSdk` / `targetSdk` | 26 (Android 8.0) / 37 | `app/build.gradle.kts` |
| Java (source/target) | 17 | `app/build.gradle.kts`, `core/build.gradle.kts` |
| Генератор тем | Node.js + `@material/material-color-utilities` 0.2.7 | `tools/package.json` |
| iOS-заготовка | Swift Package, iOS 17+, Swift 5.9 | `ios/MapsD3/Package.swift` |

Сторонние зависимости: AndroidX, Compose, Material 3, JUnit и **Yandex MapKit**. ORM, DI-фреймворков, Retrofit/Ktor/OkHttp нет: единственный сетевой слой — MapKit.

---

## Структура проекта

```text
md3_maps/
├── app/                                # Android-приложение (Compose UI)
│   └── src/
│       ├── main/java/com/mapsd3/
│       │   ├── MapsD3Application.kt     # setApiKey, если ключ MapKit задан
│       │   ├── MainActivity.kt          # enableEdgeToEdge, MapKitFactory.initialize, ViewModel
│       │   ├── AppViewModel.kt          # настройки, избранное, onlineMapsEnabled, pending*-переходы
│       │   ├── PreferencesStore.kt      # SharedPreferencesStore, InMemoryPreferencesStore
│       │   └── ui/
│       │       ├── MapsD3App.kt         # ShortNavigationBar / NavigationRail, Crossfade
│       │       ├── components/          # MapsD3Components.kt, UiHelpers.kt
│       │       ├── map/                 # CityMap.kt, MetroMap.kt, MapStyle.kt (офлайн)
│       │       ├── preview/             # PreviewGallery.kt (15 @Preview)
│       │       ├── screens/             # Map, Navigator, Transport, LiveTransitTab, Metro,
│       │       │                        # Settings, PlaceSearchSheet (+ офлайн-обёртки)
│       │       ├── theme/               # Theme.kt, ThemePresets.kt, ThemePalettes.kt (генерируется)
│       │       └── yandex/              # Онлайн-слой Yandex MapKit:
│       │                                # YandexConfig, YandexMap, YandexSearch, YandexRouting,
│       │                                # YandexLocation, OnlineMapScreen, OnlineNavigatorScreen,
│       │                                # OnlineSearchSheet
│       ├── test/java/com/mapsd3/        # AppStateTest.kt (6), yandex/OnlineHelpersTest.kt (33)
│       └── main/res/                    # иконка, строки, темы, backup-правила
├── core/                               # чистый Kotlin/JVM: данные и доменная логика
│   └── src/
│       ├── main/kotlin/com/mapsd3/
│       │   ├── data/                    # MapData.kt, MetroData.kt, TransitData.kt, LiveTransit.kt
│       │   └── export/IosDataExporter.kt
│       └── test/kotlin/com/mapsd3/data/  # CoreDataTest.kt (5), LiveTransitTest.kt (6)
├── tools/
│   ├── generate-themes.mjs             # генератор ThemePalettes.kt и DesignTokens.json
│   ├── generate-brand-assets.py        # иконка, adaptive icon vectors, store icon и 16:9 cover
│   └── package.json                    # @material/material-color-utilities
├── store/                              # материалы для магазина приложений
│   ├── README.md                       # спецификации и хеши
│   ├── mapsd3-icon-512.png             # иконка 512×512 (32-bit RGBA)
│   └── mapsd3-cover-1920x1080.png      # обложка 16:9
├── ios/                                # iOS-заготовка (SwiftUI, см. ios/README.md); онлайн-слой пока только Android
├── docs/
│   ├── YANDEX_MAPS.md                  # ключ MapKit, онлайн-слой, лимиты, приватность, troubleshooting
│   ├── ARCHITECTURE.md                 # архитектура, онлайн-слой, live-фид, карта, метро, iOS/KMP
│   ├── DESIGN_SYSTEM.md                # как применён Material 3 Expressive
│   ├── TESTING.md                      # тесты, превью, ручной чек-лист (в т.ч. онлайн-режима)
│   ├── ROADMAP.md                      # сделано и планы
│   ├── RELEASE.md                      # подпись, сборка (с ключом и без), публикация релиза
│   ├── releases/v1.1.0.md              # release notes 1.1.0
│   ├── releases/v1.0.0.md              # release notes 1.0.0
│   ├── ios-port.md                     # заметки о переносе на iOS
│   ├── design-tokens.json              # генерируется tools/generate-themes.mjs
│   └── screenshots/                    # скриншоты для README (превью, не с устройства)
├── .github/workflows/android.yml       # CI: тесты, debug APK, проверка release-сборки (без ключа = офлайн)
├── keystore.properties                 # локальная подпись (в .gitignore)
├── local.properties                    # sdk.dir и MAPKIT_API_KEY (в .gitignore)
├── build.gradle.kts, settings.gradle.kts, gradle.properties
└── gradle/libs.versions.toml, gradle/wrapper/
```

---

## Быстрый старт (Windows PowerShell)

### Требования

- **JDK 17 или новее** (проверено на JDK 17.0.1; удобно взять JBR из Android Studio: `C:\Program Files\Android\Android Studio\jbr`).
- **Android SDK**: Platform **Android 37.2** (`platforms;android-37.2`), Build-Tools **37.0.0**, Platform-Tools (`adb`).
- **Ключ Yandex MapKit** — необязателен: без него приложение собирается и работает в офлайн-режиме. Для онлайн-карт нужен ключ продукта MapKit SDK (см. [`docs/YANDEX_MAPS.md`](docs/YANDEX_MAPS.md)).

```powershell
$env:ANDROID_HOME = "D:\Android\Sdk"
& "$env:ANDROID_HOME\cmdline-tools\latest\bin\sdkmanager.bat" "platforms;android-37.2" "build-tools;37.0.0" "platform-tools"
```

### Сборка

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "D:\Android\Sdk"
$env:Path = "$env:JAVA_HOME\bin;$env:ANDROID_HOME\platform-tools;$env:Path"

# local.properties в корне проекта:
# sdk.dir=D\:\\Android\\Sdk
# MAPKIT_API_KEY=ваш_ключ_MapKit        (или $env:MAPKIT_API_KEY = "...")
# Без MAPKIT_API_KEY собирается офлайн-вариант.

.\gradlew.bat :app:assembleDebug
```

Готовый debug-APK: **`app\build\outputs\apk\debug\app-debug.apk`** (`com.mapsd3`). После изменения ключа пересоберите APK — ключ вшивается в `BuildConfig` при компиляции.

### Release-сборка

Нужен локальный `keystore.properties` в корне (в `.gitignore`; формат и выпуск — в [`docs/RELEASE.md`](docs/RELEASE.md)), а для онлайн-карт — `MAPKIT_API_KEY`.

```powershell
.\gradlew.bat :app:assembleRelease :app:bundleRelease
# app\build\outputs\apk\release\app-release.apk
# app\build\outputs\bundle\release\app-release.aab
```

Без `keystore.properties` (например, в CI) release-сборка проверяется R8, но остаётся неподписанной; без `MAPKIT_API_KEY` она собирается в офлайн-вариант.

### Установка на устройство или эмулятор

```powershell
adb devices
adb install -r app\build\outputs\apk\debug\app-debug.apk
adb shell am start -n com.mapsd3/.MainActivity
```

`local.properties` машинно-зависимый и в `.gitignore` — не переносите его на другую машину и не коммитьте.

---

## Тесты

```powershell
.\gradlew.bat :core:test :app:testDebugUnitTest :app:assembleDebug
```

- `:core:test` — `CoreDataTest` (5) и `LiveTransitTest` (6) = **11**;
- `:app:testDebugUnitTest` — `AppStateTest` (6) и `OnlineHelpersTest` (33, чистые функции и модели онлайн-слоя: `parseDurationMinutes`, `parseDistanceKm`/`formatKm`, `polylineLengthKm`, `geoPointAlong`, `boundsOf`, `russiaCities`, `russiaSearchBounds`, модели) = **39**;
- всего **50 JVM-тестов**, все проходят (проверено 30.12.2026; 0 падений, 0 пропусков).

Отчёты: `core\build\reports\tests\test\index.html` и `app\build\reports\tests\testDebugUnitTest\index.html`. Подробная таблица, ограничения и чек-лист ручной проверки (включая онлайн-режим) — в [`docs/TESTING.md`](docs/TESTING.md).

**CI:** [`.github/workflows/android.yml`](.github/workflows/android.yml) (GitHub Actions, `ubuntu-latest`, JDK 17) ставит Android SDK 37.2 и build-tools 37.0.0, проверяет iOS-ресурсы (`node ios/scripts/check-ios.mjs`), запускает `:core:test :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease` и загружает `app-debug.apk` артефактом `mapsd3-debug`. Ключа MapKit в CI нет, поэтому CI собирает офлайн-вариант. Подписанные release-ассеты собираются локально и прикрепляются к GitHub Release.

---

## Превью в Android Studio

В `app\src\main\java\com\mapsd3\ui\preview\PreviewGallery.kt` — **15 `@Preview`** (412 × 915 dp): 12 прежних (карта, маршрут, транспорт, live-транспорт, метро, настройки, табло, карточка маршрута, активная навигация) и 3 новых онлайн-превью — `PreviewOnlineMap`, `PreviewOnlineNavigator`, `PreviewOnlineSearch`.

- В превью обёртки `MapScreen`/`NavigatorScreen` принудительно показывают офлайн-экраны (`LocalInspectionMode`), а в `PreviewOnline*` сам `YandexMap` заменён заглушкой «Yandex MapKit · онлайн-карта»: нативный рендерер MapKit в layoutlib не работает, а Compose-оверлеи онлайн-экранов рендерятся по-настоящему.
- Превью используют `InMemoryPreferencesStore` и не ходят в сеть.
- CLI (эмулятор не нужен): `android preview list --build-working-dir . :app`, затем `android preview render --build-working-dir . -o out\previews :app --fqn com.mapsd3.ui.preview.PreviewGalleryKt.PreviewOnlineMap`. Так сгенерированы PNG в `docs/screenshots/`.

---

## Генерация тем и экспорт для iOS

```powershell
# палитры и токены: ThemePalettes.kt, docs/design-tokens.json, ios/Resources/DesignTokens.json
node tools\generate-themes.mjs

# данные для iOS: metro.json, transit.json, map-data.json
.\gradlew.bat :core:exportIosData
node ios\scripts\sync-resources.mjs
node ios\scripts\check-ios.mjs
```

Палитры не правятся руками: `tools/generate-themes.mjs` строит 36 `ColorScheme` из seed-цветов через Material Color Utilities (`SchemeTonalSpot`). `sync-resources.mjs` копирует JSON в таргет `MapsD3Kit`, `check-ios.mjs` проверяет схемы, копии и соответствие Swift-моделей без Xcode. Онлайн-слой Яндекса в `ios/` пока не переносился.

---

## Как это работает

1. **Онлайн-слой.** `MapsD3Application` регистрирует ключ MapKit, `MainActivity` инициализирует нативный SDK. Обёртки `MapScreen`/`NavigatorScreen` выбирают онлайн-экран, если `!LocalInspectionMode && YandexConfig.hasApiKey && vm.onlineMapsEnabled`. `OnlineMapScreen` использует `YandexMap` (Compose-обёртка над `MapView` с контроллером камеры, маркеров и полилиний) и `OnlineSearchSheet` → `YandexSearchController`; `OnlineNavigatorScreen` — `YandexRouteController` (авто/транспорт/пешком) и полноэкранную симуляцию по геометрии маршрута. Подробно — [`docs/YANDEX_MAPS.md`](docs/YANDEX_MAPS.md) и [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md#12-онлайн-слой-yandex-mapkit).
2. **Офлайн-данные.** `:core` не зависит от Android: `MapData`, `MetroData`, `TransitData` — `object`'ы с неизменяемыми списками и чистыми функциями поиска и расчётов; сетевых запросов и БД нет.
3. **Детерминированные маршруты и live-фид (демо).** `MapData.routes(from, to)` строит кривые Catmull-Rom по 5 опорным точкам с сидом FNV-1a; `LiveTransit.vehiclesAt(epochSeconds)` и `stopArrivals(...)` вычисляют положение 20 машин, ETA и два следующих рейса из секунды эпохи без хранения состояния.
4. **Состояние.** `AppViewModel` хранит настройки, избранное и одноразовые запросы переходов (`pendingDestinationId`, `pendingOnlineDestination`, `pendingMapFocus`, `pendingStopId`, `pendingLiveVehicleId`, `pendingLiveRouteId`), сохраняя настройки и избранное через `PreferencesStore`.

---

## Ограничения

- **Онлайн-режим не проверялся на устройстве или эмуляторе.** В среде разработки нет аппаратной виртуализации: проверены компиляция, 50 тестов, R8-сборка, APK/AAB, подпись и хеши; реальный рендеринг карты, поиск, маршруты и геолокация требуют ручной проверки по чек-листу [`docs/TESTING.md`](docs/TESTING.md#8-проверка-онлайн-режима-yandex-mapkit).
- **Расписания, табло, live-транспорт и метро — демо.** Они не подключены к Яндекс.Расписаниям и считаются локально; офлайн-карта и офлайн-маршруты — стилизованная схема Москвы, а не реальная геометрия.
- **Активная навигация в онлайне — симуляция** по реальной полилинии маршрута с постоянной скоростью (≈ 36 с на маршрут), без GPS-трекинга, пересчёта при отклонении и голосовых подсказок.
- **APK ≈ 143 МБ** из-за нативных библиотек MapKit для 4 ABI; AAB ≈ 66 МБ меньше за счёт split по ABI. В CI ключа нет — CI собирает офлайн-вариант.
- **Ключ MapKit не в репозитории:** `local.properties` в `.gitignore`; release-ключ и `keystore.properties` тоже локальные.
- **Скриншоты — превью, не снимки с устройства:** офлайн-демо и онлайн-экраны с заглушкой карты (реальные тайлы Яндекса в `@Preview` не рендерятся).
- **iOS — заготовка:** `ios/` не компилировался в Xcode, проверен только `ios/scripts/check-ios.mjs`; онлайн-слой пока только в Android.
- **Тесты только JVM:** instrumented- и Compose UI-тестов нет; жесты, Canvas и карта проверяются вручную и через `@Preview`.
- **Локализация:** интерфейс русскоязычный, строки в основном в Composable-функциях, а не в `strings.xml`.

---

## Планы

Реальные расписания и метро (Яндекс.Расписания / GTFS), проверка онлайн-режима на устройствах и в CI с ключом, уменьшение APK через ABI splits/App Bundle, офлайн-кэш карт, интеграция Yandex MapKit в iOS и общий KMP-модуль, Compose UI- и screenshot-тесты. Подробно — [`docs/ROADMAP.md`](docs/ROADMAP.md).

---

## Документация

- [`docs/YANDEX_MAPS.md`](docs/YANDEX_MAPS.md) — ключ MapKit, ограничения ключа, онлайн-слой, архитектура, лимиты, troubleshooting, приватность.
- [`docs/releases/v1.1.0.md`](docs/releases/v1.1.0.md) — release notes 1.1.0.
- [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) — модули, слои, поток данных, онлайн-слой, live-фид, карта и камера, метро, темы, iOS/KMP.
- [`docs/DESIGN_SYSTEM.md`](docs/DESIGN_SYSTEM.md) — цвет, типографика, формы, motion, компоненты, доступность.
- [`docs/TESTING.md`](docs/TESTING.md) — тесты, превью, ручной чек-лист.
- [`docs/ROADMAP.md`](docs/ROADMAP.md) — что сделано и что дальше.
- [`docs/RELEASE.md`](docs/RELEASE.md) — подпись, сборка APK/AAB с ключом и без, проверка и публикация GitHub Release.
- [`docs/ios-port.md`](docs/ios-port.md) и [`ios/README.md`](ios/README.md) — iOS-заготовка.
