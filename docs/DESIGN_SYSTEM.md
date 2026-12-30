# Дизайн-система «Спутника»: Material 3 Expressive на практике

Документ фиксирует, как именно Material 3 Expressive применён в коде: какие файлы и классы отвечают за цвет, типографику, формы, движение, компоненты и доступность. Все значения взяты из исходников (`app/src/main/java/com/sputnik/maps/ui/...`), а не из общих рекомендаций.

Версии: Compose BOM `2026.12.00` (Compose UI `1.13.1`), Material 3 `1.5.0` (`androidx.compose.material3`), `material-icons-extended`. Точка сборки темы — `SputnikTheme` в `ui/theme/Theme.kt`:

```kotlin
MaterialExpressiveTheme(
    colorScheme = colorScheme,
    motionScheme = MotionScheme.expressive(),
    shapes = SputnikShapes,
    typography = SputnikTypography,
    content = content,
)
```

---

## 1. Цвет

### 1.1. Шесть тем и seed-цвета

`ui/theme/ThemePresets.kt` — `themePresets: List<ThemePreset>`:

| id | Название | Слоган | Seed | Primary (светлая, стандартный контраст) |
| --- | --- | --- | --- | --- |
| `emerald` | Изумруд | Свежий взгляд на город | `#00796B` | `#006B5E` |
| `lavender` | Лаванда | Мягкий вечерний вайб | `#6750A4` | `#65558F` |
| `sunset` | Закат | Тёплые улицы и краски | `#C4472D` | `#9B442E` |
| `ocean` | Океан | Глубина и ясность | `#0B5CAD` | `#2C5F8E` |
| `mint` | Мята | Лёгкость на каждый день | `#2E8B57` | `#2C6A49` |
| `berry` | Ягода | Смелый акцент в толпе | `#A6265E` | `#9B405F` |

У каждого пресета также есть `preview: List<Color>` из 4 цветов для кружков в `ThemeHero` и `ThemePresetCard` (`SettingsSheet.kt`).

### 1.2. Контраст и режим

`ContrastLevel` (`ThemePresets.kt`): `STANDARD(0, «Стандартный», «Выразительный баланс»)`, `MEDIUM(1, «Средний», «Контраст не ниже 3:1»)`, `HIGH(2, «Высокий», «Контраст не ниже 7:1»)`. `ThemeMode`: `SYSTEM`, `LIGHT`, `DARK`. В `SputnikApp` режим превращается в `darkTheme` с учётом `isSystemInDarkTheme()`.

### 1.3. Как получаются 36 схем

Генератор `tools/generate-themes.mjs`:

- для каждой из 6 тем, каждого контраста (`0.0`, `0.5`, `1.0`) и каждого режима (`isDark = false/true`) создаёт `SchemeTonalSpot(Hct.fromInt(seed), isDark, level)`;
- извлекает 48 ролей через `MaterialDynamicColors`: `primary`, `onPrimary`, `primaryContainer`, `onPrimaryContainer`, `inversePrimary`, `secondary*`, `tertiary*`, `background`, `onBackground`, `surface`, `onSurface`, `surfaceVariant`, `onSurfaceVariant`, `surfaceTint`, `inverseSurface`, `inverseOnSurface`, `error*`, `outline`, `outlineVariant`, `scrim`, `surfaceBright`, `surfaceContainer`, `surfaceContainerHigh`, `surfaceContainerHighest`, `surfaceContainerLow`, `surfaceContainerLowest`, `surfaceDim`, `primaryFixed*`, `secondaryFixed*`, `tertiaryFixed*`;
- записывает 36 функций `ThemePalettes.scheme(themeId, dark, contrast)` в `ThemePalettes.kt` (файл с шапкой «GENERATED FILE — do not edit by hand»), а также `docs/design-tokens.json` и `ios/Resources/DesignTokens.json`.

Таким образом, 6 тем × 3 контраста × 2 режима = **36 `ColorScheme`** по 48 ролей. Неизвестный `themeId` даёт `emerald`.

### 1.4. Dynamic color (Material You)

`SputnikTheme`:

```kotlin
if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
    if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
} else {
    ThemePalettes.scheme(themeId, darkTheme, contrast.value)
}
```

- Переключатель «Цвета обоев» (`SettingsSheet.kt`) активен только на Android 12+ (`Build.VERSION_CODES.S`), ниже — `enabled = false` и подпись «Доступно на Android 12 и новее».
- Выбор любой из 6 тем в сетке сначала выключает `dynamicColor` (`vm.updateDynamicColor(false)`), затем меняет тему.
- Контраст и режим при включённом Material You применяются системой; подпись в настройках прямо говорит: «Контраст применяется к темам „Спутника“. Для цветов обоев действуют системные настройки Android».

### 1.5. Использование ролей

| Роль | Где используется |
| --- | --- |
| `primary` | Заполненные кнопки (`Button`), выбранные чипы, активные маркеры, кольца, прогресс, акценты текста |
| `onPrimary` | Текст на `primary`-кнопках и выбранных чипах |
| `primaryContainer` / `onPrimaryContainer` | `BrandMark`, верхняя карточка инструкции в навигации, hero-блоки, активные круглые кнопки, плашка выбранной линии метро |
| `secondaryContainer` / `onSecondaryContainer` | `ModeChip`, невыбранные иконки-плитки, кнопка «Следить» в неактивном состоянии |
| `tertiaryContainer` / `onTertiaryContainer` | `RatingPill`, избранное (закладка), финишный маркер (`END`) |
| `surface` | Фон экранов (`MapScreen`, `NavigatorScreen`, `TransportScreen`, `MetroScreen`), фон листов настроек |
| `surfaceContainerLow` | Карточки поверх карты, контейнер листов (`ModalBottomSheet`), `LiveDot`, `ExpressiveCard` |
| `surfaceContainerLowest` | «Бумага» метро в светлой теме, вложенные карточки, пины на карте |
| `surfaceContainerHigh` / `Highest` | Поля поиска, чипы, вложенные плашки, выбранная карточка темы |
| `outlineVariant` | Границы карточек, разделители, точки сетки метро |
| `inverseSurface` / `inverseOnSurface` | Плашка выбранной подписи маркера на карте |
| `tertiary` | Маршрут общественного транспорта, финиш, прибытие |
| `error*` | Присутствуют в каждой схеме и проверяются тестом контраста, но в экранах почти не используются (ошибок сети/загрузки в офлайн-приложении нет) |

Цвета карты не берутся из ролей напрямую: `MapStyle.kt` строит `MapRenderStyle` (30 цветов) из `ColorScheme` через `lerp` (светлая палитра) или из фиксированной тёмной палитры с подмешиванием `primaryContainer`/`tertiaryContainer` (ночная). Цвета пробок фиксированы: день `#2E9B62 / #F2A93B / #D9433F`, ночь `#4FC58A / #FFC15C / #FF6B65`.

Цвета линий метро и маршрутов транспорта заданы данными (`MetroLine.color/textColor`, `TransitRoute.color`) и не зависят от темы; читаемость текста на них обеспечивает `Color.onColor()`: при `luminance() > 0.48` берётся `#141414`, иначе белый.

### 1.6. Проверка контраста

`AppStateTest.allThemesHaveAccessibleRolePairingsInEveryModeAndContrast` перебирает все 36 схем и требует:

- `onSurface` к `surface` ≥ 4,5:1;
- `onSurfaceVariant` к `surfaceContainerLow` ≥ 4,5:1;
- `onPrimary` к `primary`, `onPrimaryContainer` к `primaryContainer`, `onSecondaryContainer` к `secondaryContainer`, `onTertiaryContainer` к `tertiaryContainer`, `onError` к `error` ≥ 3:1;
- для `HIGH` — `onSurface` к `surface` ≥ 7:1;
- у всех 6 тем разные `primary` в светлом стандартном контрасте.

Не покрыты тестом: подписи на карте, цвета линий метро, зелёная точка `LiveDot` (`#2E9B62`) и контейнеры `LiveDot`/`ModeChip` в тёмной теме.

---

## 2. Типографика

`SputnikTypography: Typography = Typography()` (`Theme.kt`) — стандартная шрифтовая семья Material 3 (системный Roboto), без подключения кастомных шрифтов. Выразительность достигается emphasized-стилями Material 3 Expressive, которые переопределяются в `MaterialExpressiveTheme`.

Фактически используемые стили (по grep по `app/src/main/java`):

| Стиль | Где |
| --- | --- |
| `headlineLargeEmphasized` | Заголовок экрана в `ScreenHeader` («Карта», «Маршрут», «Транспорт», «Метро») |
| `headlineMediumEmphasized` | Заголовок листа «Оформление» |
| `headlineSmallEmphasized` | Заголовок листа настроек/остановки/маршрута/станции, время в карточке варианта маршрута, крупные значения в `LiveVehicleCard` |
| `titleLargeEmphasized` | Заголовки карточек (место, машина, линия, станция), `titleLarge` в `SectionHeader` |
| `titleMediumEmphasized` | Заголовки секций, `LabelValue`, кнопки с иконкой («Начать маршрут», «Отслеживать», «Маршрут»), названия тем |
| `titleSmallEmphasized` | Названия строк, подписи кнопок, инструкции следующего шага |
| `labelLargeEmphasized` | Ссылки-действия (`TextButton` «Сбросить оформление», «Все»), «Завершить» |
| `labelLarge`, `labelMedium`, `labelSmall` | Чипы, подписи полей, бейджи, второстепенный текст, подписи карты в `Canvas` |
| `bodyLarge`, `bodyMedium`, `bodySmall` | Описания, подзаголовки, пояснения, адреса |
| `titleSmall`, `titleSmall` в `Tab` | Подписи вкладок `PrimaryTabRow` |

Размеры в `Canvas` задаются в `sp`: подписи карты 9–10 sp, подписи метро 10,5 sp / lineHeight 13 sp. Кнопки и чипы обычно используют `labelLarge`/`titleSmallEmphasized`, а не `body*`.

---

## 3. Формы

### 3.1. Шкала `Shapes`

`Theme.kt`:

```kotlin
val SputnikShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)
```

Шкала **8 / 12 / 20 / 28 / 36 dp** передана в `MaterialExpressiveTheme(shapes = SputnikShapes)`, поэтому её используют стандартные компоненты M3 (листы, кнопки, поля, диалоги, навигация). Это расширенная expressive-шкала, а не базовые 4/8/12/16/28.

### 3.2. Где применяется `MaterialTheme.shapes`

- `ExpressiveCard` — `MaterialTheme.shapes.large` (28 dp);
- `M3`-компоненты (`ModalBottomSheet`, `SegmentedButton`, `Switch`, `ShortNavigationBar`, `NavigationRail`) берут формы из `SputnikShapes`;
- листы в коде дополнительно переопределяют верхние углы: `RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)` (все шесть `ModalBottomSheet`).

### 3.3. Кастомные радиусы в экранах

| Элемент | Форма |
| --- | --- |
| Поисковая строка на карте | `RoundedCornerShape(28.dp)`, высота 56 dp, `shadowElevation = 5.dp` |
| Поля ввода `OutlinedTextField` | `RoundedCornerShape(28.dp)` |
| Нижние карточки поверх карты (`NearbyCard`, `VehiclePreviewCard`, `LiveVehicleCard`, `MetroStationCard`, `MetroLineCard`, карточки навигации) | 32 dp |
| Карточка варианта маршрута, карточки списков (остановки, маршруты, станции, места) | 24 dp / 22 dp |
| Карточки внутри листов, `StatTile`, вложенные блоки | 20–26 dp |
| Пилюли (`ModeChip`, `InfoPill`, `RatingPill`, `LiveDot`, фильтры, кнопки «Начать маршрут» 58 dp → 29 dp, «Завершить», «На карте» 50 dp → 25 dp) | `RoundedCornerShape(50)` |
| `RouteBadge` | `RoundedCornerShape(size * 0.32f)` (44 dp → 14 dp) или `CircleShape` при `round = true` |
| Круглые кнопки карты (`MapRoundButton`, `HeaderRoundButton`, закрытие) | `CircleShape` |
| Пины на карте | `CircleShape` для `PLACE/START/END/USER`, 12 dp для `STOP`, 14 dp для `VEHICLE` |
| Плашки подписей на карте | 8 dp; подписи метро — 6 dp |

### 3.4. `MaterialShapes` и вложенные радиусы

- `BrandMark` (`SputnikComponents.kt`) — единственное использование `MaterialShapes`: `MaterialShapes.Cookie9Sided.toShape()`, фон `primaryContainer`, иконка `Icons.Rounded.Navigation` размером 52 % от `size`, повёрнутая на `38f` градусов, цвет `onPrimaryContainer`. Размеры: 40 dp (шапка карты), 44 dp (рейл и настройки), 46 dp (блок «О приложении»). При `onClick != null` оборачивается в `Surface(onClick = ...)` с той же формой.
- **Вложенные радиусы** выдерживаются в крупных карточках: внешний контейнер 32 dp → внутренний блок 20–22 dp → иконка-плитка 14–18 dp → пилюли/круглые бейджи. Примеры:
  - `LiveVehicleCard`: внешняя карточка 32 dp → внутренний блок 22 dp → плитка иконки 14 dp (40 dp) → `RouteBadge` 28 dp → кнопки 24 dp, квадратные кнопки-иконки 18 dp (48 dp);
  - `VehiclePreviewCard`: 32 dp → плитка 18 dp (50 dp) → внутренний блок 20 dp → кнопка 26 dp (52 dp) и круглая кнопка закрытия 52 dp;
  - `NavigationActiveView`: верхняя карточка 32 dp → плитка иконки 18 dp (50 dp) → пилюля дистанции 50 %; нижняя карточка 32 dp → блок «Затем» 20 dp;
  - `SettingsSheet`: `ThemeHero` 32 dp, карточки тем 24 dp, строки переключателей 24 dp, плитки иконок 15 dp (42 dp);
  - `ThemePresetCard`: 24 dp, выбранная — обводка 2 dp `primary`, остальные — 1 dp `outlineVariant`.

---

## 4. Motion

### 4.1. Системный уровень

`MotionScheme.expressive()` передан в `MaterialExpressiveTheme`. За счёт этого стандартные компоненты M3 (шторки `ModalBottomSheet`, `ShortNavigationBar`, `SegmentedButton`, `Switch`, `ContainedLoadingIndicator`, `LinearProgressIndicator`, ripple и состояния) используют expressive-пружины Material 3 без ручной настройки.

### 4.2. Явные спецификации в коде

| Где | Что анимируется | Спецификация |
| --- | --- | --- |
| `SputnikApp.kt` → `CurrentScreen` | Переключение вкладок | `Crossfade(animationSpec = spring(dampingRatio = 1f, stiffness = 380f))` |
| `MapScreen.kt`, `MetroScreen.kt`, `LiveTransitTab.kt` | Нижняя карточка (место/остановка/машина/станция/линия/подсказка) | `AnimatedContent`: вход `slideInVertically(spring(0.85f, 380f)) { it / 3 } + fadeIn()`, выход `slideOutVertically(spring(0.85f, 380f)) { it / 4 } + fadeOut()` |
| `CityMap.kt` → `MapCameraState.focusOn` | Перелёт камеры (точка, границы маршрута, линия метро, следование за машиной) | `animate` 0→1 с `spring(dampingRatio = 0.8f, stiffness = 380f)`, `lerp` для `zoom` и `offset` |
| `CityMap.kt` → `MapMarkerView` | Размер пина при выборе | `animateDpAsState(spring(dampingRatio = 0.8f, stiffness = 380f))` |
| `CityMap.kt`, `MapScreen.kt` (`CategoryChip`), `MetroScreen.kt` (`MetroFilterChip`), `TransportScreen.kt` (`TransportFilterChip`) | Цвет контейнера и контента чипов/пинов | `animateColorAsState(spring(dampingRatio = 1f, stiffness = 1600f))` — быстрая, почти без овершута смена цвета |
| `MetroMap.kt` | Пульсация выбранной станции | `rememberInfiniteTransition`: `animateFloat(0.8f → 1.35f)` с `infiniteRepeatable(tween(1300), RepeatMode.Reverse)` |
| `NavigatorScreen.kt` → `NavigationActiveView` | Прогресс симуляции | `delay(140)` → `progress += 0.005f`; `LinearProgressIndicator(progress = { progress })` |
| `MapScreen.kt`, `LiveTransitTab.kt`, `TransportScreen.kt` (листы) | Тик live-данных | `while (true) { delay(1000); nowSeconds = ... }`; в списках `TransportScreen` — `delay(5000)` |

Специально **не используются**: shared element transitions, `AnimatedVisibility` для карточек, `animateContentSize` (импортирован в `CityMap.kt`, но не применяется), Lottie и сторонние анимационные библиотеки.

---

## 5. Компоненты

### 5.1. Навигация и каркас

| Компонент | Где | Особенности |
| --- | --- | --- |
| `ShortNavigationBar` + `ShortNavigationBarItem` | `SputnikApp.kt`, ширина < 720 dp | 4 вкладки: «Карта», «Маршрут», «Транспорт», «Метро»; `containerColor = surfaceContainer`; иконки Rounded/Outlined, подпись `labelMedium`, выбранная — `FontWeight.Bold`, остальные — `Medium` |
| `NavigationRail` + `NavigationRailItem` | `SputnikApp.kt`, `maxWidth >= 720.dp` | `header = { BrandMark(44.dp, onClick = { vm.settingsOpen = true }) }`, `containerColor = surfaceContainer`; контент в `Row` справа |
| Полноэкранный режим | `vm.navigationActive == true` | Навигационные панели скрываются, `CurrentScreen` занимает весь экран; выход — кнопка «Завершить» или системный «Назад» (`BackHandler`) |
| `PrimaryTabRow` + `Tab` | `TransportScreen.kt` | 3 вкладки: «Остановки» (иконка автобуса), «Маршруты» (маршрут), «Онлайн» (MyLocation); `containerColor = Color.Transparent`, `contentColor = primary`; при переключении сбрасывается поиск |
| `SegmentedButton` + `SingleChoiceSegmentedButtonRow` | `NavigatorScreen.kt` (Авто / Транспорт / Пешком), `SettingsSheet.kt` (режим, контраст, стиль карты) | Форма элемента — `SegmentedButtonDefaults.itemShape(index, count)`; подписи `labelLarge` (стиль карты — `labelMedium`) |

### 5.2. Листы (`ModalBottomSheet`)

Все листы используют `rememberModalBottomSheetState(skipPartiallyExpanded = true)`, `containerColor = surfaceContainerLow` и форму `RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)`:

| Лист | Файл | Высота контента | Содержимое |
| --- | --- | --- | --- |
| `SettingsSheet` | `SettingsSheet.kt` | 0.94 экрана | `ThemeHero`, 6 тем, режим, контраст, Material You, стиль карты, пробки/транспорт, «О приложении», сброс |
| `PlacePickerSheet` / `PlaceSearchSheet` | `PlaceSearchSheet.kt` | 0.9 + `imePadding()` | Поиск по 38 местам, избранное отдельной секцией, пустое состояние |
| `StopBoardSheet` | `TransportScreen.kt` | 0.9 | Табло остановки: шапка, LIVE-плашка с часами, строки прибытий |
| `RouteDetailSheet` | `TransportScreen.kt` | 0.92 | Маршрут, «На линии прямо сейчас», статистика, расписание, остановки |
| `MetroStationSearchSheet` | `MetroScreen.kt` | 0.9 + `imePadding()` | Поиск станций, уникальные названия, счётчик результатов |
| `MetroLineSheet` | `MetroScreen.kt` | 0.92 | Описание линии, сводка, список станций |

### 5.3. Кнопки и действия

- **M3-кнопки:** `Button` (заполненная — «Маршрут», «Отслеживать», «Начать маршрут», «На карте», «Станции», «Маршрут» в live-карточке), `FilledTonalButton` («Расписание», «Завершить», «О линии»), `TextButton` («Сбросить оформление», действия в `SectionHeader`), `IconButton` (закрытие листов, поиск, очистка поля, избранное в списках).
- **Кастомные кнопки на `Surface(onClick = ...)`:**
  - `MapRoundButton` (`MapScreen.kt`) — круглая 44 dp, `shadowElevation = 4.dp`, активная — `primaryContainer`; используется для «+», «−», «Где я», слоёв, палитры, «Вся схема», «Показать весь транспорт»;
  - `HeaderRoundButton` (`MetroScreen.kt`) — круглая 44 dp в шапке метро; такие же кнопки-палитры 44 dp в шапках навигатора и транспорта;
  - карточки-пилюли, кнопки-закладки, кнопки закрытия 38–42 dp.
- **FAB нет.** В проекте не используются `FloatingActionButton`, `ExtendedFloatingActionButton`, `MediumFloatingActionButton`, `DockedToolbar`, `ButtonGroup`. Главные действия встроены в карточки и шапки (например, «Начать маршрут» — широкая кнопка 58 dp под картой маршрута; «Отслеживать» — в карточке машины).
- **Поля ввода:** `OutlinedTextField` с формой 28 dp, контейнерами `surfaceContainerLow`/`surfaceContainerLowest`, ведущей иконкой поиска и кнопкой очистки; поиск на карте — `Surface(onClick)` 56 dp с иконкой `Tune` в круглой плашке 40 dp.
- **Переключатели:** `Switch` в `SettingsSwitchRow` (иконка в плитке 42 dp, заголовок `titleSmallEmphasized`, подзаголовок `bodySmall`).

### 5.4. Чипы, пилюли и фирменные элементы (`SputnikComponents.kt`)

Стандартные `FilterChip` / `AssistChip` / `InputChip` не используются — все чипы собраны на `Surface(shape = RoundedCornerShape(50))`:

| Компонент | Назначение | Цвета |
| --- | --- | --- |
| `BrandMark` | Фирменный знак «Спутник» | `MaterialShapes.Cookie9Sided`, `primaryContainer` / `onPrimaryContainer`, иконка `Navigation` под 38° |
| `ScreenHeader` | Шапка каждого экрана: `headlineLargeEmphasized` + `bodyMedium` подзаголовок + слот `trailing` | `onSurface` / `onSurfaceVariant` |
| `CategoryChip` (private, `MapScreen.kt`) | Фильтр категорий мест | Выбран — `primary`/`onPrimary`, иначе `surfaceContainerHigh`/`onSurface`; анимация цвета `spring(1f, 1600f)` |
| `TransportFilterChip` | Фильтр вида транспорта (список и live-карта) | То же; иконка 16 dp + `labelLarge` SemiBold |
| `MetroFilterChip` (private, `MetroScreen.kt`) | Фильтр линий метро | Кружок с номером линии + название; анимация цвета `spring(1f, 1600f)` |
| `ModeChip` | Вид транспорта: `secondaryContainer`/`onSecondaryContainer`, компактный (только иконка) или полный | 50 %-я пилюля |
| `RouteBadge` | Номер маршрута/линии: скруглённый квадрат `size * 0.32f` или круг, цвет маршрута, текст через `onColor()` | 28 / 44 / 46 / 56 / 60 dp |
| `RatingPill` | Рейтинг места: звезда 14 dp + оценка с запятой | `tertiaryContainer` / `onTertiaryContainer` |
| `InfoPill` | Адрес, расстояние, время работы, «M3 Expressive», «Offline-first» | По умолчанию `surfaceContainerHigh` / `onSurface` |
| `LiveDot` | Статус «В эфире» / «LIVE» / «Пробки 4 балла»: точка 7 dp `#2E9B62` + `labelSmall` SemiBold | `surfaceContainerLow` / `onSurface` |
| `LabelValue` | Пара «подпись — значение» (`labelSmall` + `titleMediumEmphasized`) | — |
| `ExpressiveCard`, `SectionHeader` | Вспомогательные компоненты (карточка на `MaterialTheme.shapes.large` и заголовок секции с действием); в текущих экранах используются редко, но доступны для новых | — |

### 5.5. Карточки и списки

M3-компоненты `Card`, `ElevatedCard`, `OutlinedCard` не используются: все карточки — это `Surface` с формой, цветом `surfaceContainer*`, `shadowElevation` (обычно 8–12 dp у плавающих карточек поверх карты) и `tonalElevation = 1.dp`. Это даёт полный контроль над вложенными радиусами и цветами.

- `NearbyCard` — нижняя карточка карты по умолчанию: заголовок «Рядом с вами» / «Ваши места и рядом», `LiveDot("Пробки 4 балла")`, горизонтальный список из 5 мест с расстоянием (округление до 10 м или км с запятой).
- Карточки списков: `StopCard`, `RouteCard`, `StopBoardSheet` → `ArrivalRow`, `RouteDetailSheet` → `StatTile` и `ScheduleRow` (текущий день недели помечается пилюлей «сегодня»).
- `ContainedLoadingIndicator` — в `LoadingRoutesCard` (`NavigatorScreen.kt`) на время `delay(360)` при пересчёте маршрута; `LinearProgressIndicator` (8 dp, `RoundedCornerShape(50)`) — прогресс в `NavigationActiveView`.

---

## 6. Карта как hero-контент

- **Карта занимает весь экран**, а UI плавает поверх неё: верхний блок `Column` с `statusBarsPadding()` (бренд-строка, поиск, чипы категорий), колонка круглых кнопок справа, нижняя карточка в `AnimatedContent`.
- **Live-карта** (`LiveTransitTab`) убирает подписи карты (`showLabels = false`), оставляя только точки остановок, машины и линии маршрутов; сверху — `LiveDot` со счётчиком машин и LIVE-часы `ЧЧ:ММ:СС`, снизу — подсказка «Коснитесь транспорта, чтобы следить за ним», пока ничего не выбрано.
- **Метро** оформлено как «бумажная» схема: светлый лист или тёмный `#0E1518`, радиальный градиент, точечная сетка, цветные линии, подписи-плашки. При выборе линии остальные приглушаются, активная рисуется толще (10.5 dp) и поверх.
- **Активная навигация** — самый выраженный «hero»-момент: навигационные панели скрыты, карта на весь экран, верхняя карточка-инструкция `primaryContainer` с крупной иконкой манёвра, прогресс-баром и счётчиком шагов, нижняя карточка с оставшимся временем, временем прибытия, расстоянием, кнопкой «Завершить» и подсказкой «Затем».
- **Тени и границы:** плавающие карточки — `shadowElevation = 12.dp`, `MapRoundButton` — 4 dp, поиск — 5 dp; `RouteMapCard` в планировщике — `Surface` с формой 32 dp, фоном `style.land` и рамкой `outlineVariant` 0.55, карта обрезана по 32 dp.
- Карта реагирует на тему: `MapStyleMode.AUTO` следует светлой/тёмной теме, `CITY` всегда светлая, `NIGHT` всегда тёмная, `SCHEMA` убирает кварталы и часть улиц.

---

## 7. Доступность

### 7.1. Контраст

- 36 схем проверяются автотестом (см. 1.6): текст ≥ 4,5:1, пары контейнер/контент ≥ 3:1, высокий контраст ≥ 7:1.
- `Color.onColor()` выбирает тёмный (`#141414`) или белый текст для произвольных цветов маршрутов и линий; у линий метро дополнительно есть `textColor` из данных.
- **Ограничение:** цвета карты, метро, пробок, `LiveDot` и подписи на карте не входят в автотест контраста; при смене палитр их нужно проверять визуально.

### 7.2. Размеры целей касания

Фактические размеры в коде:

| Элемент | Видимый размер |
| --- | --- |
| `MapRoundButton`, `HeaderRoundButton`, кнопки-палитры в шапках | 44 dp |
| `BrandMark` как кнопка (рейл, настройки) | 44 dp (40 dp в шапке карты — без `onClick`) |
| Кнопки закрытия карточек | 38–42 dp (52 dp в `VehiclePreviewCard`) |
| Кнопки-закладки в карточках | 42–48 dp |
| `Button` / `FilledTonalButton` в карточках | 48–52 dp; «Начать маршрут» — 58 dp |
| `IconButton` (M3) | стандартная область касания 48 dp |
| `SegmentedButton`, `Switch`, `ShortNavigationBarItem`, `NavigationRailItem` | стандартные области касания M3 |
| Маркеры карты | визуально 14–46 dp; нажатие принимает `Surface(onClick)` внутри `Box` 44 dp |

**Что требует внимания:** визуальные 38–44 dp у кастомных `Surface(onClick)` меньше рекомендуемых 48 dp. Для M3-компонентов (`IconButton`, `Button`, `SegmentedButton`, `Switch`, навигация) минимальная область касания обеспечивается библиотекой; для кастомных круглых кнопок и крестиков стоит либо увеличить размер до 48 dp, либо явно задать `minimumInteractiveComponentSize()`. Это вынесено в [`ROADMAP.md`](ROADMAP.md).

### 7.3. Семантика и контент-описания

- Вкладки навигации: `Icon(contentDescription = tab.label)`.
- `MapRoundButton` и `HeaderRoundButton`: осмысленные описания («Приблизить», «Отдалить», «Где я», «Скрыть пробки»/«Показать пробки», «Оформление и темы», «Вся схема», «Показать весь транспорт», «Поиск станции»).
- Иконки-метки на карте: `contentDescription = marker.title` (название места, «Автобус 144» и т. п.).
- Кнопки-иконки: «Закрыть», «Очистить», «В избранное»/«Убрать из избранного», «Остановить слежение»/«Следить за транспортом», «Выбрано».
- Декоративные иконки (внутри кнопок с текстом, чипов, плиток) — `contentDescription = null`, чтобы TalkBack не дублировал текст.
- `BrandMark` содержит описание «Спутник».
- **Ограничение:** станции метро и подписи на `Canvas` не являются отдельными семантическими узлами; на схеме метро TalkBack не озвучивает станции — доступны только поиск, карточки и листы. Маркеры городской карты и live-карты — Composable-элементы и озвучиваются.

### 7.4. Русская плюрализация и форматирование

`pluralRu(count, one, few, many)` (`UiHelpers.kt`) реализует русские правила:

```kotlin
mod100 in 11..14 -> many
mod10 == 1       -> one
mod10 in 2..4    -> few
else             -> many
```

Примеры использования: «LIVE · N машин(а/ы) в движении», «N станция/станции/станций», «N шаг/шага/шагов», «маршрут/маршрута/маршрутов». Дробные числа выводятся с запятой (`formatKm`: `"%.1f".format(Locale.US, km).replace('.', ',')`, рейтинг: `rating.toString().replace('.', ',')`), время — `ЧЧ:ММ` (`LiveTransit.formatClock`).

### 7.5. Edge-to-edge, системные панели, масштаб шрифта

- `enableEdgeToEdge()` в `MainActivity`; экраны используют `statusBarsPadding()`, листы и нижние карточки — `navigationBarsPadding()`, поля ввода в листах — `imePadding()`.
- `SputnikTheme` в `SideEffect` переключает светлоту иконок статус-бара и навигационной панели в зависимости от `darkTheme`.
- Типографика в `sp` масштабируется системно, но многие элементы имеют фиксированную высоту (поиск 56 dp, кнопки 48–58 dp, `ShortNavigationBar`); при крупном системном шрифте возможны обрезания — это также пункт ручной проверки в [`TESTING.md`](TESTING.md).

### 7.6. Локализация

Интерфейс русскоязычный. В `res/values/strings.xml` лежит только `app_name` («Спутник»); остальные строки заданы литералами в Composable-функциях. Для добавления английской локализации потребуется вынести строки в ресурсы.

---

## 8. Сводка: что подтверждает Expressive-характер

1. `MaterialExpressiveTheme` + `MotionScheme.expressive()` как база.
2. Кастомная expressive-шкала форм 8 / 12 / 20 / 28 / 36 dp и крупные «мягкие» карточки 32 dp с вложенными радиусами.
3. `ShortNavigationBar` на телефоне и `NavigationRail` на широких экранах; полноэкранный режим навигации без хрома.
4. `SegmentedButton` для выбора режимов и стилей, `PrimaryTabRow` для разделов транспорта, `ModalBottomSheet` для всех вторичных сценариев.
5. Emphasized-стили типографики для заголовков, карточек и кнопок.
6. `MaterialShapes.Cookie9Sided` в фирменном знаке.
7. Живые пружины: `spring(0.85f, 380f)` для карточек, `spring(0.8f, 380f)` для камеры и пинов, `spring(1f, 1600f)` для цвета чипов, `spring(1f, 380f)` для вкладок, пульсация станции метро `tween(1300)`.
8. Карта и схема метро как полноэкранный hero-контент с плавающими элементами управления.
9. Автотест контраста всех 36 схем и русская плюрализация как часть дизайн-системы.
