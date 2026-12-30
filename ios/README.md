# Спутник для iOS — заготовка SwiftUI-приложения

Основа будущей iOS-версии «Спутника»: карты Москвы, навигатор, расписания наземного транспорта, схема метро и темы Material 3 Expressive. Данные и логика реального времени взяты из Android-версии без изменений:

- `ios/Resources/DesignTokens.json` — 6 тем × 3 уровня контраста × light/dark, 48 цветовых ролей M3;
- `ios/Resources/metro.json` — 14 линий, 156 станций (122 уникальных названия), 14 пересадочных узлов;
- `ios/Resources/transit.json` — 28 остановок, 10 маршрутов;
- `ios/Resources/map-data.json` — схема 1000×760: 25 дорог, 5 водоёмов, 8 парков, 97 кварталов, 38 мест.

> **Статус.** Код написан без Xcode (работа велась на Windows) и **не компилировался и не запускался**.
> Проверено скриптом `node ios/scripts/check-ios.mjs`: схемы JSON, идентичность копий ресурсов, соответствие
> Swift-моделей и enum'ов данным, баланс скобок и импорты. Первый запуск в Xcode может потребовать
> мелких правок (см. раздел «Что проверить при первом открытии в Xcode»).

---

## 1. Быстрый старт в Xcode

Нужен Xcode 15 или новее (iOS 17+, Swift 5.9, SwiftUI). Внешних зависимостей нет.

### Вариант A — открыть пакет целиком (быстрее всего)

1. `File → Open…` → выбрать `ios/SputnikMaps/Package.swift`.
2. Выбрать схему **SputnikMapsApp** и любой симулятор iPhone (iOS 17+).
3. `Run (⌘R)` — запустится `RootView()` с четырьмя вкладками и настройками.

Пакет объявляет `platforms: [.iOS(.v17)]`, поэтому macOS-назначения Xcode не предложит.
Если ваша версия Xcode откажется запускать executable-таргет как iOS-приложение, используйте вариант B.

### Вариант B — полноценный iOS App проект (рекомендуется для развития)

1. В Xcode: `File → New → Project… → iOS → App`, интерфейс **SwiftUI**, язык **Swift**, минимум **iOS 17**.
2. `File → Add Package Dependencies… → Add Local…` → указать папку `ios/SputnikMaps` (или перетащить её в проект).
3. В настройках таргета приложения: `Frameworks, Libraries, and Embedded Content → +` → продукт **SputnikKit**.
4. Заменить содержимое файла `…App.swift` на:

```swift
import SputnikKit
import SwiftUI

@main
struct SputnikMapsApp: App {
    var body: some Scene {
        WindowGroup {
            RootView()
        }
    }
}
```

5. `Run (⌘R)`.

> **Важно:** подключайте именно локальный пакет, а не копируйте `.swift`-файлы в таргет приложения.
> `SputnikKit` загружает JSON через `Bundle.module`; SwiftPM сам кладёт `Resources` в бандл пакета.
> Если файлы добавить вручную, `Bundle.module` не сгенерируется и проект не соберётся.

Для реального устройства / App Store позже понадобятся: `Info.plist` с `NSLocationWhenInUseUsageDescription`
(для геолокации), иконка приложения (Asset Catalog), портретно-ландшафтные ориентации, `LaunchScreen`.

---

## 2. Структура

```
ios/
├── README.md                          этот файл
├── Resources/                         КАНОНИЧЕСКИЕ данные (сюда пишет Android-экспортёр)
│   ├── DesignTokens.json
│   ├── metro.json
│   ├── transit.json
│   └── map-data.json
├── scripts/
│   ├── sync-resources.mjs             копирует ios/Resources → ресурсы таргета SputnikKit
│   └── check-ios.mjs                  проверка JSON, копий, моделей, enum'ов и баланса скобок
└── SputnikMaps/                       Swift Package (iOS 17+)
    ├── Package.swift                  продукты: SputnikKit (library), SputnikMapsApp (executable)
    ├── Sources/
    │   ├── SputnikKit/
    │   │   ├── Models.swift           Codable-модели: MetroData, TransitData, MapData, LiveVehicle,
    │   │   │                          StopArrival, ThemeTokens, ThemePreset, ThemeScheme, …
    │   │   ├── LiveFeed.swift         порт LiveTransit.kt: машины на маршрутах и табло остановок
    │   │   ├── Theme.swift            ThemeId/ContrastLevel/ThemeMode, ThemeRole, RGB, Color(hex:),
    │   │   │                          SputnikColors, ResolvedTheme, ThemeCatalog, SputnikShape, SputnikTypography
    │   │   ├── BundledData.swift      загрузка metro.json / transit.json / map-data.json (AppData)
    │   │   ├── AppState.swift         @MainActor ObservableObject: вкладки, тема, тикер фида, избранное
    │   │   ├── RootView.swift         TabView + SettingsSheet + ThemeHeroCard + ThemePresetCard
    │   │   ├── PlaceholderScreens.swift  MapTabView, RouteTabView, TransitTabView, MetroTabView и компоненты
    │   │   ├── CityMapCanvas.swift    Canvas-карта города + MapPalette (палитра из ролей M3)
    │   │   └── Resources/             КОПИИ четырёх JSON (нужны SwiftPM; синхронизируются скриптом)
    │   └── SputnikMapsApp/
    │       └── SputnikMapsApp.swift   @main-приложение для запуска из Package.swift
    └── Tests/
        └── SputnikKitTests/
            ├── LiveFeedTests.swift        константы, формат HH:mm, детерминизм, инварианты табло
            ├── ThemeTests.swift           полнота схем, HEX, шкалы, UserDefaults, тикер
            └── ModelsDecodingTests.swift  декодирование, количество сущностей, ссылочная целостность
```

### Про ресурсы

SwiftPM разрешает ресурсы только внутри каталога таргета, поэтому в `Sources/SputnikKit/Resources/`
лежат копии. Канонические файлы — в `ios/Resources/` (туда пишет `./gradlew :core:exportIosData`).

После обновления данных из Android:

```bash
./gradlew :core:exportIosData          # обновит ios/Resources/*.json
node ios/scripts/sync-resources.mjs    # скопирует их в таргет SputnikKit
node ios/scripts/check-ios.mjs         # проверит схемы, копии, модели и enum'ы
```

---

## 3. Что уже готово

| Блок | Файлы | Состояние |
|---|---|---|
| Модели данных | `Models.swift` | Все сущности из четырёх JSON: `MetroData` (`MetroLine`, `MetroStation`, `MetroLineSummary`), `TransitData` (`TransitStop`, `TransitRoute`, `TransitMode`), `MapData` (`Place`, `Road`, `WaterBody`, `ParkArea`, `BuildingBlock`, `MapPoint`, `RoadKind`, `BlockKind`, `PlaceCategory`), `LiveVehicle`, `StopArrival`, `ThemeTokens`, `ThemePreset`, `ThemeContrastSchemes`, `ThemeModeSchemes`, `ThemeScheme` (плоский словарь 48 ролей). Плюс удобные расширения: `MetroData.line(id:)`, `summary(forLine:)`, `totalStationCount`, `TransitData.routes(forStop:)`, `availableModes`, `MapData.place(id:)`, `MapData.metersPerUnit = 14.0`. |
| Живой фид | `LiveFeed.swift` | Порт `LiveTransit.kt`: `halfCycleSeconds = 120.0`, `worldUnitsPerMinute = 15.0`, `maxStopETAMinutes = 30`, две машины на маршрут в противоположных направлениях, позиция на полилинии, следующая остановка/назначение/ETA, скорость с «дрожанием» и заполненность салона; `stopArrivals` (ETA, `clockTime`, две `followingTimes`, сортировка по ETA и номеру маршрута, лимит, fallback при прошедших машинах), `formatClock`, `routePoints`, `vehicle(id:)`, `vehicles(forRoute:)`. Функции чистые: время передаётся через `epochSeconds: TimeInterval` и `minuteOfDay: Int`. |
| Темы | `Theme.swift` | `ThemeId` (6 тем), `ContrastLevel` (standard/medium/high), `ThemeMode` (system/light/dark), `ThemeRole` (48 ролей), `RGB` (парсинг HEX, смешивание, WCAG-яркость, выбор читаемого текста), `Color(hex:)`, `SputnikColors` (типизированный доступ к ролям), `ResolvedTheme`, `ThemeCatalog` (+ `EnvironmentValues.sputnikTheme`), `SputnikShape` (8/12/20/28/36 pt), `SputnikTypography` (15 стилей Display/Headline/Title/Body/Label + `font` / `emphasizedFont`). |
| Состояние | `AppState.swift` | `@MainActor ObservableObject`: `selectedTab`, `themeId`, `themeMode`, `contrast`, `dynamicColor`, `isSettingsPresented`, избранное (`favoritePlaces/Stops/Routes`), `now` и `vehicles` с секундным `Timer`-тикером (`startLiveFeed` / `stopLiveFeed` / `tick`), `arrivals(forStop:at:limit:)`, `resolvedTheme(systemIsDark:)`, `resetAppearance()`. Настройки сохраняются в `UserDefaults` под теми же ключами, что в Android (`theme_id`, `theme_mode`, `contrast`, `dynamic_color`, `favorite_places`, `favorite_stops`, `favorite_routes`). |
| Каркас UI | `RootView.swift` | `TabView` (Карта, Маршрут, Транспорт, Метро) с tint из темы (или системного акцента при `dynamicColor`), `.preferredColorScheme`, проброс темы через environment, лист настроек: 6 тем с превью из реальных ролей, режим, контраст, системный акцент, сброс. |
| Экраны-заглушки | `PlaceholderScreens.swift`, `CityMapCanvas.swift` | **Карта:** Canvas-схема города (кварталы, парки, реки, дороги с подложкой, пунктир маршрута, машины и маркеры мест; палитра из ролей темы — порт `buildMapStyle`), лента «Сейчас в пути», карточки 38 мест с избранным. **Маршрут:** выбор точки назначения и демо-оценка по прямой (Авто / Транспорт / Пешком). **Транспорт:** фильтр по видам, выбор остановки, онлайн-табло из `LiveFeed` (ETA, время, следующие рейсы), 10 маршрутов с числом машин на линии и расписанием Будни/Сб/Вс. **Метро:** раскрывающиеся карточки 14 линий со станциями, пересадочные узлы, поиск по 156 станциям (название, район, линия). |
| Демо-приложение | `Sources/SputnikMapsApp/SputnikMapsApp.swift` | `@main` с `RootView()` для запуска из `Package.swift`. |
| Тесты | `Tests/SputnikKitTests/*` | XCTest-наборы для фида, тем/состояния и декодирования. Не запускались (нужен macOS/Xcode). |
| Скрипты | `scripts/sync-resources.mjs`, `scripts/check-ios.mjs` | Синхронизация ресурсов и статическая проверка без Xcode. |

### Проверки, выполненные на Windows

```bash
node ios/scripts/check-ios.mjs
```

Скрипт проверяет:

1. **JSON-схемы:** типы и наличие всех полей, количества (14 линий / 156 станций / 28 остановок / 10 маршрутов /
   25 дорог / 5 водоёмов / 8 парков / 97 кварталов / 38 мест / 6 тем × 3 × 2 × 48 ролей), HEX-формат,
   ссылочную целостность (остановки маршрутов, линии станций, совпадение summaries с линиями), диапазоны координат.
2. **Копии ресурсов** в `Sources/SputnikKit/Resources` байт-в-байт равны `ios/Resources`.
3. **Соответствие Swift ↔ JSON:** имена сохранённых свойств всех `Codable`-структур равны ключам JSON;
   `ThemeRole` (case'ы и порядок) = `tokens.roles`; `ThemeId`, `TransitMode`, `PlaceCategory`, `RoadKind`,
   `BlockKind` — raw values из данных; ключи `ContrastLevel`.
4. **Swift-файлы:** баланс `()[]{}` (с пропуском комментариев и строк), наличие `import`, отсутствие табов,
   перевод строки в конце файла.

Логика `LiveFeed` дополнительно сверялась зеркальным JS-портом: 20 машин (по 2 на маршрут), все точки в схеме,
табло всех 28 остановок (60 строк, 14 сценариев fallback) отсортированы и совпадают по количеству с маршрутами;
позиции повторяются через 240 с (скорость и заполненность салона, как и в Android, зависят от абсолютного времени).

**Чего проверка не заменяет:** компиляцию Swift, типографику и визуальный вид. Это нужно сделать в Xcode.

---

## 4. Что осталось перенести

### Экраны и UI

- **Карта (`MapScreen.kt`, `CityMap.kt`, `MapStyle.kt`):** жесты pan/zoom, hit-testing и выбор мест/остановок,
  карточки-превью, поиск и категории, «Рядом со мной», пробки, подписи районов/улиц/парков/рек, плавные кривые,
  режимы `MapStyleMode` (Авто / Город / Ночь / Схема), переключатели слоёв.
- **Транспорт (`TransportScreen.kt`):** полноценные шиты табло и маршрута, live-режим по машине и по маршруту,
  избранные остановки/маршруты в списке, плавные обновления табло (`TimelineView` / content transition).
- **Метро (`MetroScreen.kt`, `MetroMap.kt`):** Canvas-схема метро с кольцами, пересадками и масштабированием,
  карточки станций и линий, поиск-шит, подсветка линии.
- **Навигатор (`NavigatorScreen.kt`, `MapData.kt` — маршруты):** построение вариантов маршрута (авто, альтернатива,
  транспорт, пешком), шаги, профиль высоты/время, активное сопровождение, камера за пользователем, геолокация.
- **Поиск мест (`PlaceSearchSheet.kt`)** и галерея компонентов (`PreviewGallery.kt`).
- **Настройки (`SettingsSheet.kt`):** стиль карты, пробки, остановки на карте, брендинг-карточка, выбор
  избранного, «О приложении».

### Данные и сервисы

- **Реальный API вместо офлайн-фида:** заменить `LiveFeed.vehicles` / `stopArrivals` репозиторием с теми же
  моделями (`LiveVehicle`, `StopArrival`), добавить кэш, `isLive = false` для расписания и обработку ошибок сети.
- **Фоновые обновления:** `BGTaskScheduler` / `BGAppRefreshTask`, push (APNs) для уведомлений о транспорте,
  виджеты (WidgetKit) с ближайшими рейсами.
- **Геолокация:** `CoreLocation`, `NSLocationWhenInUseUsageDescription`, follow-user на карте.
- **Маршруты по дорогам:** порт генерации `NavRoute` из `MapData.kt` (`METERS_PER_UNIT = 14.0`,
  `MAX_ROUTE_METERS = 14900.0`, построение кривых, шаги, оценка времени).
- **Dynamic Type и доступность:** типографика сейчас на фиксированных размерах (`Font.system(size:)`);
  для поддержки масштаба шрифта стоит перейти на `@ScaledMetric` или относительные стили.
- **Локализация:** строки пока захардкожены по-русски; при необходимости — String Catalog (`Localizable.xcstrings`).
- **Материалы и брендинг:** иконка приложения, launch screen, ассеты, звуки/хаптика.

### Инженерия

- CI на macOS: `xcodebuild test -scheme SputnikKit -destination 'platform=iOS Simulator,name=iPhone 15'`
  (имя схемы и доступный симулятор зависят от версии Xcode; у пакета может называться `SputnikKit-Package`).
- Переход на Observation (`@Observable`) и Swift 6 language mode.
- Snapshot-тесты карты и экранов, UI-тесты переключения тем.
- Синхронизация версий данных: сейчас копии JSON в таргете нужно обновлять вручную скриптом
  (или добавить шаг в Gradle/CI).

---

## 5. Соответствие Android-экранов и SwiftUI-файлов

| Android | Swift / iOS | Статус |
|---|---|---|
| `MainActivity.kt`, `ui/SputnikApp.kt` (`ShortNavigationBar` / `NavigationRail`, `Crossfade`) | `RootView.swift` (`TabView`) | Каркас готов; кастомный M3-бар и rail для iPad — нет |
| `AppViewModel.kt`, `PreferencesStore` | `AppState.swift` (`ObservableObject`, `UserDefaults`) | Готово (те же ключи настроек) |
| `ui/theme/Theme.kt`, `ThemePresets.kt`, `ThemePalettes.kt` | `Theme.swift` + `DesignTokens.json` | Готово |
| `data/LiveTransit.kt` | `LiveFeed.swift` | Порт готов (не компилировался) |
| `data/MetroData.kt`, `TransitData.kt`, `MapData.kt` | `Models.swift`, `BundledData.swift`, `Resources/*.json` | Данные и справочные функции готовы; генерация маршрутов `NavRoute` — нет |
| `ui/map/CityMap.kt`, `ui/map/MapStyle.kt` | `CityMapCanvas.swift` (`CityMapRenderer`, `MapPalette`) | Базовый Canvas готов: слои, палитра из темы, маркеры, машины; без жестов, подписей, пробок и режимов стиля |
| `ui/map/MetroMap.kt` | — | Не перенесено (Canvas-схема метро) |
| `ui/screens/MapScreen.kt` | `MapTabView`, `PlaceCard`, `VehicleChip` (`PlaceholderScreens.swift`) | Заглушка: карта, машины в пути, места, избранное |
| `ui/screens/TransportScreen.kt` | `TransitTabView`, `ArrivalRow`, `RouteCard` | Заглушка: фильтр видов, остановки, табло из `LiveFeed`, маршруты с расписанием |
| `ui/screens/MetroScreen.kt` | `MetroTabView`, `MetroLineCard`, `MetroStationRow` | Заглушка: линии со станциями, пересадочные узлы, поиск станций |
| `ui/screens/NavigatorScreen.kt` | `RouteTabView` | Заглушка: выбор назначения, оценка по прямой, пунктир на карте |
| `ui/screens/SettingsSheet.kt` | `SettingsSheet` в `RootView.swift` | Темы, режим, контраст, системный акцент, сброс; стили карты и слои — нет |
| `ui/screens/PlaceSearchSheet.kt` | — | Не перенесено |
| `ui/components/SputnikComponents.kt`, `UiHelpers.kt` | `ScreenHeader`, `SputnikCard`, `SectionTitle`, `FilterChip`, `FavoriteButton`, `LineBadge`, `InfoPill` | Частично |
| `ui/preview/PreviewGallery.kt` | — | Не перенесено |

---

## 6. Рекомендации по развитию

- **SwiftUI + Observation.** Каркас намеренно использует `ObservableObject`/`@Published` (как просили в задаче и как
  проще для понимания после Compose/ViewModel). Для новых экранов на iOS 17+ берите `@Observable` + `@State`/`@Environment`:
  меньше перерисовок, нет `@ObservedObject`-обвязки. Логику `LiveFeed` при этом можно оставить чистой.
- **Карта: Canvas сейчас, MapKit — когда появится реальная картография.** `Canvas` хорош для стилизованной офлайн-схемы
  (и быстр на 100+ примитивах), но для жестов, аннотаций и подложек стоит смотреть на `MapKit` (`Map` + `Annotation` в iOS 17)
  или на `UIViewRepresentable` с `MKMapView`. Схему метро удобно оставить на `Canvas` с собственными жестами
  (`MagnifyGesture`, `DragGesture`) и `ScrollView`-зумом.
- **M3-токены из JSON.** Не хардкодьте цвета в экранах: `@Environment(\.sputnikTheme) private var theme` →
  `theme.colors.primary`, `theme.colors.surfaceContainerHighest` и т. д. Типизированный `ThemeRole` не даст опечататься,
  а `CityMapCanvas` уже показывает, как выводить целую палитру карты из ролей темы (`RGB.mixed`).
- **M3 Expressive motion.** В Android подключён `MotionScheme.expressive()`. В SwiftUI его аналоги:
  пружины с малым затуханием для «выразительных» переходов и `response` 0.3–0.6 с:
  `withAnimation(.spring(response: 0.45, dampingFraction: 0.82)) { … }` (раскрытие линий метро уже так сделано),
  `.snappy(duration: 0.35, extraBounce: 0.1)` для нажатий, `.smooth(duration: 0.3)` для смены состояния;
  для смены вкладок — `.transition(.opacity.combined(with: .scale(scale: 0.98)))` + `.animation(.spring(response: 0.4, dampingFraction: 0.85), value: state.selectedTab)`.
- **Формы.** Держитесь шкалы `SputnikShape` (8 / 12 / 20 / 28 / 36, `.continuous`): карточки — `large` (28),
  поля и чипы-контейнеры — `medium` (20), мелкие плашки — `small` (12), bottom sheet — `extraLarge` (36) сверху.
- **Типографика.** `SputnikTypography.titleLarge.emphasizedFont` и т. п. — прямое соответствие `titleLargeEmphasized`
  из Android. Для доступности добавьте `@ScaledMetric` или свои `Font`-стили с `relativeTo:`.
- **Живой фид.** `AppState` тикает раз в секунду через `Timer` и обновляет `vehicles`/`now`. Если экран нужен без
  участия `AppState`, используйте `TimelineView(.periodic(from: .now, by: 1))` и вызывайте `LiveFeed` с `context.date`.
  Не завязывайте `LiveFeed` на системные часы — детерминизм ценен для тестов и отладки.
- **Изоляция.** `AppState`, экраны и вспомогательные View помечены `@MainActor`; `LiveFeed`, `RGB`, модели и
  `ThemeCatalog` — `Sendable`/чистые. При переходе на Swift 6 это упростит миграцию.
- **Тесты.** Добавьте в CI `xcodebuild test`; сетевые тесты не нужны, пока фид детерминированный. Для проверки
  соответствия данным при изменении JSON запускайте `node ios/scripts/check-ios.mjs`.

---

## 7. Что проверить при первом открытии в Xcode

1. **Сборка `SputnikKit` и `SputnikMapsApp`.** Если Xcode 15 ругается на `@MainActor` у View или на захват
   `renderer` в `Canvas` — замените `@MainActor` у конкретной View на `@MainActor @preconcurrency` либо уберите
   аннотацию (в Xcode 16+ `View.body` уже main-actor). Логика от этого не меняется.
2. **Загрузка ресурсов (`BundledData.swift`, `Theme.swift`).** Проверьте, что `ThemeCatalog.bundled` и
   `AppData.bundled` находят файлы: в таргете должно быть правило `resources: [.copy("Resources")]`, а в
   `Sources/SputnikKit/Resources/` — четыре JSON (запустите `sync-resources.mjs`).
3. **Тесты.** `⌘U` для схемы `SputnikKit` / `SputnikKit-Package` (или `xcodebuild test`). Ожидаемые числа: 20 машин, 14 линий,
   156 станций, 28 остановок, 10 маршрутов, 38 мест, 6×3×2 полных схем по 48 ролей.
4. **Визуальный проход.** Светлая/тёмная тема, все 6 тем на вкладке «Карта» (палитра карты должна меняться),
   лист настроек, переключение вкладок, табло на вкладке «Транспорт» (время должно идти раз в секунду).
5. **Системный акцент (`dynamicColor`).** На iOS нет аналога обоев Material You; флаг меняет только `.tint`
   элементов управления на `Color.accentColor`. Если нужен строгий M3-вид — уберите переключатель или
   замените его выбором источника акцента.

---

## 8. Лицензия и источники данных

Данные и палитры — из этого же репозитория (`ios/Resources`, экспорт `:core:exportIosData`,
`docs/design-tokens.json` / `tools/generate-themes.mjs`). Исходный Android-код не изменялся.
