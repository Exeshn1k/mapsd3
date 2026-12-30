<p align="center">
  <img src="store/mapsd3-icon-512.png" width="112" alt="mapsd3 icon" />
</p>

<h1 align="center">mapsd3</h1>

<p align="center">
  <b>Карты, маршруты, метро и транспорт в реальном времени — Россия</b><br/>
  <sub>Kotlin · Jetpack Compose · Material 3 Expressive · Yandex MapKit · открытые данные транспорта</sub>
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

**mapsd3** — Android-приложение для карт, маршрутов и общественного транспорта России. Онлайн-слой работает на **Yandex MapKit** (вся Россия, поиск мест и организаций, пробки, геолокация, маршруты Авто / Транспорт / Пешком), а транспорт и метро используют **реальные открытые API**, а не локальные симуляции. Оформление — **Material 3 Expressive**: динамические темы, контраст, формы, motion и выразительная типографика.

> **Текущая тестовая сборка — [`v1.2.0`](https://github.com/Exeshn1k/mapsd3/releases/tag/v1.2.0)** (`versionCode 3`). APK для установки и AAB приложены к релизу. Ключ MapKit в репозиторий не входит: без него приложение собирается и работает в офлайн-режиме, а LIVE-список транспорта Санкт-Петербурга и онлайн-прогнозы Москвы доступны без карты.

## Возможности

### Карты и маршруты
- **Yandex MapKit 4.45.0-full** — интерактивная карта России: перетаскивание, pinch-zoom, поворот, наклон, двойной тап; кнопки «+ / −», «Где я», «Показать Россию», слой пробок, ночной режим.
- **Поиск по России** — города, адреса, организации; 14 городов в быстром доступе; карточка места с координатами, ссылкой «Открыть в Яндекс Картах» и переходом к маршруту.
- **Планировщик и навигация** — автомобильные, общественные и пешеходные маршруты; варианты, шаги и полноэкранная симуляция движения по реальной геометрии маршрута.
- Чистый экран карты: убрана всплывающая карточка-подсказка над нижним меню; встроенный логотип/копирайт MapKit остаётся видимым в свободном углу.

### Транспорт и метро — реальные данные
- **Санкт-Петербург, LIVE-карта** — координаты автобусов, трамваев и троллейбусов с официального портала [transport.orgp.spb.ru](https://transport.orgp.spb.ru/) каждые 15 секунд: маркеры на интерактивной карте, список машин, фильтры по виду транспорта, бортовые номера и направления. Справочник маршрутов, остановки, геометрия и ближайшие рейсы по расписанию — оттуда же.
- **Москва, наземный транспорт** — поиск маршрутов, остановки, полилинии и **онлайн-прогноз прибытия** с публичного API «Московского транспорта» (`api.moscowapp.mos.ru/v8.2`). Прогноз на остановке обновляется каждые 20 секунд.
- **Метро Москвы** — официальная схема MosMetro: **22 линии** (включая МЦК и МЦД-1…4), **448 записей станций**, реальные координаты, цвета и пересадки. В карточке станции — **ближайшие поезда в реальном времени** (`prodapp.mosmetro.ru`): направление, время до прибытия, число вагонов и загрузка, обновление каждые 20 секунд.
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

| Онлайн-карта России | Транспорт СПб · LIVE | Метро MosMetro |
| --- | --- | --- |
| ![Онлайн-карта](docs/screenshots/online-map.png) | ![Транспорт Санкт-Петербурга](docs/screenshots/transport.png) | ![Метро](docs/screenshots/metro-line.png) |

| Онлайн-маршрут | Поиск по России | Выбор темы |
| --- | --- | --- |
| ![Онлайн-маршрут](docs/screenshots/online-route.png) | ![Поиск по России](docs/screenshots/online-search.png) | ![Оформление и выбор темы](docs/screenshots/settings.png) |

| Офлайн-карта | Офлайн-маршрут | Тёмная тема |
| --- | --- | --- |
| ![Карта](docs/screenshots/map.png) | ![Маршрут](docs/screenshots/route.png) | ![Тёмная карта](docs/screenshots/map-dark.png) |

## Установка

1. Скачайте `mapsd3-1.2.0.apk` со страницы [**Releases → v1.2.0**](https://github.com/Exeshn1k/mapsd3/releases/tag/v1.2.0).
2. Установите на Android 8.0+ (разрешите установку из неизвестных источников). Если ранее была установлена версия 1.1.0 со старой иконкой, **удалите её перед установкой** — лаунчер Android кэширует иконки, и после обновления поверх может остаться старая.
3. Или через ADB:

```powershell
adb install -r mapsd3-1.2.0.apk
adb shell am start -n com.mapsd3/.MainActivity
```

APK подписан release-ключом (APK Signature Scheme v2 + v3), `applicationId = com.mapsd3`, `versionCode = 3`, `versionName = 1.2.0`. Universal APK содержит библиотеки MapKit для `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64` и поэтому весит около 145 МБ; для Google Play приложен AAB. SHA-256 и размеры — в [`docs/releases/v1.2.0.md`](docs/releases/v1.2.0.md) и в ассетах релиза.

## Источники данных

| Данные | Источник | Примечание |
| --- | --- | --- |
| Карта России, поиск, маршруты, пробки | **Yandex MapKit SDK 4.45.0-full** | Нужен `MAPKIT_API_KEY`; ключ не коммитится |
| Транспорт Санкт-Петербурга (LIVE) | [`transport.orgp.spb.ru`](https://transport.orgp.spb.ru/) | Официальный портал, без ключа |
| Наземный транспорт Москвы | [`api.moscowapp.mos.ru/v8.2`](https://api.moscowapp.mos.ru/v8.2) | Маршруты, остановки, онлайн-прогноз прибытия |
| Метро Москвы: схема и поезда | [`prodapp.mosmetro.ru`](https://prodapp.mosmetro.ru/) | 22 линии, 448 записей станций, LIVE-поезда у станции |

Подробное описание endpoints, TLS-исключений и ограничений — [`docs/TRANSPORT_DATA.md`](docs/TRANSPORT_DATA.md).

## Сборка

Требования: JDK 17, Android SDK Platform 37.2, Build-Tools 37.0.0. Ключ MapKit и путь к SDK — в `local.properties` (файл в `.gitignore`):

```properties
sdk.dir=D\:\\Android\\Sdk
MAPKIT_API_KEY=ваш_ключ_MapKit
```

```powershell
# unit-тесты (54 теста: core + app)
.\gradlew.bat :core:test :app:testDebugUnitTest --no-daemon

# debug APK
.\gradlew.bat :app:assembleDebug --no-daemon

# подписанный release APK + AAB (нужен keystore.properties, см. docs/RELEASE.md)
.\gradlew.bat :app:assembleRelease :app:bundleRelease --no-daemon
```

Без `MAPKIT_API_KEY` сборка проходит, приложение запускается в офлайн-режиме; транспортные API (СПб и Москва) работают независимо от ключа MapKit, а LIVE-карта СПб показывает список машин вместо карты.

## Структура проекта

```text
md3_maps/
├── app/                                # Android (Jetpack Compose, Material 3 Expressive)
│   └── src/main/java/com/mapsd3/
│       ├── transport/                  # Реальные API: SpbOrgpApi, MoscowAppApi, MosMetroApi, HttpJson
│       ├── ui/screens/                 # MapScreen, NavigatorScreen, TransportScreen, MetroScreen, SettingsSheet
│       ├── ui/yandex/                  # Yandex MapKit: карта, поиск, маршруты, геолокация, онлайн-экраны
│       ├── ui/map/                     # CityMap, MetroMap, MapStyle (интерактивные Canvas-карты)
│       ├── ui/theme/                   # 6 тем × 3 контраста × 2 режима + Material You
│       └── ui/preview/                 # 13 @Preview-экранов
├── core/                               # Kotlin/JVM: MapData, MetroData (генерируется из MosMetro schema), TransitData
├── store/                              # Иконка 512×512 и cover 16:9 для магазина приложений
├── tools/                              # generate-themes.mjs, generate-brand-assets.py, generate-metro-data.py
├── docs/                               # Архитектура, дизайн, тесты, транспорт, релизы, скриншоты
├── ios/                                # Заготовка SwiftUI (онлайн-слой пока только Android)
└── .github/workflows/android.yml       # CI: iOS-проверка, тесты, debug APK, unsigned release
```

## Тесты и проверки

- **54 JVM-теста**: `:core` — 5 (`CoreDataTest`), `:app` — 49 (`AppStateTest` 8, `TransportApiTest` 8, `OnlineHelpersTest` 33).
- `TransportApiTest` проверяет парсеры на реальных форматах ответов ORGP, Московского транспорта и MosMetro, включая декодер Google Polyline.
- CI (`.github/workflows/android.yml`) на каждый push запускает iOS-проверку, тесты, `assembleDebug` и `assembleRelease` без ключа MapKit.
- В среде разработки не было аппаратной виртуализации, поэтому **онлайн-режим и LIVE-данные не запускались на устройстве/эмуляторе**; проверены сборка, тесты, парсеры и HTTP-ответы API вне приложения.

## Документация

- [docs/TRANSPORT_DATA.md](docs/TRANSPORT_DATA.md) — источники транспорта и метро, endpoints, TLS, ограничения
- [docs/YANDEX_MAPS.md](docs/YANDEX_MAPS.md) — ключ MapKit, онлайн-слой, troubleshooting
- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) — архитектура приложения
- [docs/DESIGN_SYSTEM.md](docs/DESIGN_SYSTEM.md) — Material 3 Expressive, темы, компоненты
- [docs/TESTING.md](docs/TESTING.md) — тесты, превью, ручной чек-лист
- [docs/RELEASE.md](docs/RELEASE.md) — подпись, сборка и публикация релизов
- [docs/releases/v1.2.0.md](docs/releases/v1.2.0.md) — release notes тестовой сборки 1.2.0
- [docs/releases/v1.1.0.md](docs/releases/v1.1.0.md) — релиз 1.1.0 (онлайн-карты Яндекса)
- [store/README.md](store/README.md) — иконка и обложка для магазина

## Ограничения

- Ключ MapKit в репозиторий не входит; без него нет карты Яндекса, поиска и маршрутов, но офлайн-карта и транспортные API работают.
- Московский наземный транспорт: публичные endpoints дают онлайн-прогноз прибытия и маршруты, но не координаты машин; LIVE-карта с координатами реализована для Санкт-Петербурга.
- LIVE-поезда метро зависят от публичного API `prodapp.mosmetro.ru`; если для станции прогноз пуст, приложение честно сообщает об этом.
- Сторонние API могут измениться; при ошибке показываются состояние ошибки и кнопка «Повторить».
- Интерфейс и документация — на русском языке.

## Лицензия

[MIT](LICENSE) © mapsd3 contributors
