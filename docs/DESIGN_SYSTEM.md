# Дизайн-система «mapsd3»: Material 3 Expressive

Документ фиксирует, как Material 3 Expressive применён в коде. Значения взяты из исходников `app/src/main/java/com/mapsd3/ui/...`. Стек: Compose BOM `2026.12.00` (UI `1.13.1`), Material 3 `1.5.0`, `material-icons-extended`.

Точка сборки — `MapsD3Theme` (`ui/theme/Theme.kt`): `MaterialExpressiveTheme(colorScheme, motionScheme = MotionScheme.expressive(), shapes = MapsD3Shapes, typography = MapsD3Typography)`.

---

## 1. Цвет

**6 тем** (`ui/theme/ThemePresets.kt`, `themePresets`): Изумруд (`emerald`, seed `#00796B`), Лаванда (`lavender`, `#6750A4`), Закат (`sunset`, `#C4472D`), Океан (`ocean`, `#0B5CAD`), Мята (`mint`, `#2E8B57`), Ягода (`berry`, `#A6265E`). У каждой темы есть слоган, seed и 4 цвета превью для кружков в `SettingsSheet`.

**Контраст и режим.** `ContrastLevel`: `STANDARD(0)`, `MEDIUM(1)`, `HIGH(2)`; в генераторе им соответствуют уровни API `0.0`, `0.5`, `1.0`. `ThemeMode`: `SYSTEM`, `LIGHT`, `DARK`; в `MapsD3App` режим превращается в `darkTheme` с учётом `isSystemInDarkTheme()`.

**36 схем.** `tools/generate-themes.mjs` для каждой темы × контраста × режима создаёт `SchemeTonalSpot(Hct.fromInt(seed), isDark, level)` и выгружает 48 ролей `MaterialDynamicColors` (все `primary/secondary/tertiary` и их `on*`/`*Container`, `background`, `surface`, `surfaceVariant`, `surfaceTint`, `inverse*`, `outline`, `outlineVariant`, `error*`, `scrim`, `surfaceBright/Dim`, `surfaceContainer*`, `*Fixed*`). Результат: 6 × 3 × 2 = **36 `ColorScheme`** в `ThemePalettes.kt` (генерируемый файл), а также `docs/design-tokens.json` и `ios/Resources/DesignTokens.json`. Неизвестный `themeId` → `emerald`.

**Dynamic color.** При `dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S` берутся `dynamicLightColorScheme` / `dynamicDarkColorScheme`; иначе `ThemePalettes.scheme(themeId, darkTheme, contrast.value)`. Переключатель «Цвета обоев» в `SettingsSheet` активен только на Android 12+; выбор темы из сетки сначала выключает `dynamicColor`. Контраст и режим при Material You задаёт система — это прямо написано в подсказке настроек.

**Роли в UI.** `primary` — заполненные кнопки, выбранные чипы, активные маркеры, прогресс; `primaryContainer` — `BrandMark`, карточка инструкции навигации, hero-блоки; `secondaryContainer` — `ModeChip`, плитки иконок; `tertiaryContainer` — `RatingPill`, избранное; `surfaceContainerLow` — карточки поверх карты и контейнеры листов; `surfaceContainerHigh/Highest` — поля, чипы, вложенные плашки; `outlineVariant` — границы; `inverseSurface` — плашка выбранной подписи маркера; `tertiary` — общественный транспорт и финиш. Роли `error*` есть в схемах и проверяются тестом, но в офлайн-экранах почти не используются.

**Карта и транспорт.** `MapStyle.kt` не берёт цвета напрямую: `MapRenderStyle` (30 цветов) строится из `ColorScheme` через `lerp` (светлая палитра) или из фиксированной тёмной палитры с подмешиванием `primaryContainer`/`tertiaryContainer`. Пробки фиксированы: день `#2E9B62 / #F2A93B / #D9433F`, ночь `#4FC58A / #FFC15C / #FF6B65`. Цвета линий метро и маршрутов заданы данными; текст на них — `Color.onColor()` (`luminance() > 0.48` → `#141414`, иначе белый).

**Контраст проверяется тестом** `AppStateTest.allThemesHaveAccessibleRolePairingsInEveryModeAndContrast` по всем 36 схемам: `onSurface`/`surface` ≥ 4,5:1, `onSurfaceVariant`/`surfaceContainerLow` ≥ 4,5:1, пары `onPrimary`/`primary`, `on*Container`/`*Container`, `onError`/`error` ≥ 3:1, для `HIGH` — `onSurface`/`surface` ≥ 7:1, у 6 тем разные `primary`. Вне теста остаются подписи карты, линии метро, `LiveDot` (`#2E9B62`) и тёмные контейнеры чипов.

---

## 2. Типографика

`MapsD3Typography: Typography = Typography()` — системный шрифт Material 3 (Roboto), кастомных шрифтов нет. Выразительность дают emphasized-стили `MaterialExpressiveTheme`:

- `headlineLargeEmphasized` — заголовки экранов в `ScreenHeader`; `headlineMediumEmphasized` — «Оформление»; `headlineSmallEmphasized` — заголовки листов, время в вариантах маршрута, крупные значения в live-карточке;
- `titleLargeEmphasized` — заголовки карточек (место, машина, линия, станция); `titleMediumEmphasized` — секции, `LabelValue`, кнопки с иконкой; `titleSmallEmphasized` — строки, кнопки, следующий шаг;
- `labelLargeEmphasized` — текстовые действия; `labelLarge/Medium/Small` — чипы, подписи, бейджи; `bodyLarge/Medium/Small` — описания и пояснения.

На `Canvas` размеры заданы в `sp`: подписи карты 9–10 sp, метро — 10,5 sp / lineHeight 13 sp.

---

## 3. Формы

**Шкала** (`Theme.kt`) передана в `MaterialExpressiveTheme(shapes = MapsD3Shapes)`:

```kotlin
extraSmall = 8.dp, small = 12.dp, medium = 20.dp, large = 28.dp, extraLarge = 36.dp
```

Это расширенная expressive-шкала **8 / 12 / 20 / 28 / 36 dp** (не базовые 4/8/12/16/28). `ExpressiveCard` использует `MaterialTheme.shapes.large`; верхние углы всех `ModalBottomSheet` дополнительно заданы как 28 dp.

**Кастомные радиусы.** Поиск на карте и `OutlinedTextField` — 28 dp; нижние карточки поверх карты и карточки навигации — 32 dp; карточки вариантов и списков — 24/22 dp; вложенные блоки — 20–26 dp; пилюли (`ModeChip`, `InfoPill`, `RatingPill`, `LiveDot`, фильтры, кнопки 50–58 dp) — `RoundedCornerShape(50)`; `RouteBadge` — `size * 0.32f` (44 dp → 14 dp) или круг; круглые кнопки и пины `PLACE/START/END/USER` — `CircleShape`; `STOP` — 12 dp, `VEHICLE` — 14 dp; подписи карты — 8 dp, метро — 6 dp.

**`MaterialShapes`.** `BrandMark` (`MapsD3Components.kt`) применяет `MaterialShapes.Cookie9Sided.toShape()`: фон `primaryContainer`, иконка `Icons.Rounded.Navigation` размером 52 % от `size`, поворот `38f`, цвет `onPrimaryContainer`. Размеры 40 dp (шапка карты), 44 dp (рейл, настройки), 46 dp (блок «О приложении»); при `onClick` оборачивается в `Surface(onClick)` с той же формой.

**Иконка приложения.** Adaptive icon (`mipmap-anydpi-v26/ic_launcher*.xml`) повторяет `BrandMark` в стиле M3 Expressive: мятный `Cookie9Sided` с мягкой offset-тенью, тёмная навигационная стрелка Material с скруглёнными углами (поворот 38°), жёлтый четырёхлучевой sparkle и глубокий бирюзовый градиент с тональными кругами и «маршрутной» волной. Слои разделены: `ic_launcher_background.xml`, `ic_launcher_foreground.xml`, `ic_launcher_monochrome.xml` (силуэт cookie с вырезом стрелки через `fillType="evenOdd"` для themed icons Android 13+). Store-версии (512×512 RGBA и 16:9 cover 1920×1080) лежат в `store/` и генерируются `tools/generate-brand-assets.py`.

**Вложенные радиусы.** Крупная карточка 32 dp → внутренний блок 20–22 dp → плитка иконки 14–18 dp → пилюли и круглые бейджи. Примеры: `LiveVehicleCard` (32 → 22 → 14, `RouteBadge` 28, кнопки 24, квадратные иконки 18 при 48 dp), `VehiclePreviewCard` (32 → 18 → 20 → 26), `NavigationActiveView` (верхняя 32 с плиткой 18 и пилюлей 50 %, нижняя 32 с блоком «Затем» 20), `SettingsSheet` (`ThemeHero` 32, карточки тем 24, строки переключателей 24, плитки 15). Онлайн-экраны держат ту же шкалу: карточки места/города/маршрута и подсказки — 28–32 dp, плитки иконок 16–18 dp при 44–50 dp, строки результатов поиска 22 dp, строка поиска и `OutlinedTextField` — 28 dp, кнопки «Маршрут» / «Маршрут сюда» — 26 dp при высоте 52 dp, «Начать маршрут» — 29 dp при высоте 58 dp, карта маршрута — 32 dp.

---

## 4. Motion

`MotionScheme.expressive()` в `MaterialExpressiveTheme` задаёт движение стандартных компонентов M3: `ModalBottomSheet`, `ShortNavigationBar`, `SegmentedButton`, `Switch`, `ContainedLoadingIndicator`, `LinearProgressIndicator`, ripple.

Явные анимации в коде:

- **Вкладки** — `Crossfade(spring(dampingRatio = 1f, stiffness = 380f))` (`MapsD3App.kt`).
- **Нижние карточки** — `AnimatedContent`: вход `slideInVertically(spring(0.85f, 380f)) { it / 3 } + fadeIn()`, выход `slideOutVertically(spring(0.85f, 380f)) { it / 4 } + fadeOut()` (`MapScreen`, `MetroScreen`, `LiveTransitTab`, `OnlineMapScreen` — карточки места, города и подсказка).
- **Камера** — `MapCameraState.focusOn` анимирует `0→1` через `spring(dampingRatio = 0.8f, stiffness = 380f)` и `lerp` для `zoom`/`offset`; `focusBounds` вызывает `focusOn`. В онлайн-режиме камерой управляет MapKit: `YandexMapController.moveTo` использует `Animation.Type.SMOOTH` длительностью 0.45 с, `fitBounds` — тот же плавный переход.
- **Пины** — размер `animateDpAsState(spring(0.8f, 380f))`, цвета `animateColorAsState(spring(1f, 1600f))` (`MapMarkerView`).
- **Чипы** — смена цвета `animateColorAsState(spring(1f, 1600f))` (`CategoryChip`, `MetroFilterChip`, `TransportFilterChip`).
- **Метро** — пульсация выбранной станции: `rememberInfiniteTransition`, `animateFloat(0.8f → 1.35f)`, `infiniteRepeatable(tween(1300), RepeatMode.Reverse)`.
- **Навигация** — офлайн `NavigationActiveView`: `delay(140)`, `progress += 0.005f` (около 28 с на маршрут), `LinearProgressIndicator(progress = { progress })`. Онлайн `OnlineNavigationActiveView`: `delay(130)`, `progress += 0.0036f` (около 36 с на маршрут), маркер «Я» и камера переезжают по реальной геометрии маршрута; `LaunchedEffect` камеры срабатывает на каждом из 24 «шагов» прогресса.
- **Live-данные** — `delay(1000)` в `MapScreen`, `LiveTransitTab` и листах; в списках `TransportScreen` — `delay(5000)`.

Не используются: shared element transitions, `AnimatedVisibility` для карточек, `animateContentSize` (импорт в `CityMap.kt` не задействован), Lottie и сторонние анимационные библиотеки.

---

## 5. Компоненты

**Навигация.** На телефоне (< 720 dp) — `ShortNavigationBar` с 4 пунктами (`ShortNavigationBarItem`: «Карта», «Маршрут», «Транспорт», «Метро»), `containerColor = surfaceContainer`, иконки Rounded для выбранного и Outlined для остальных, подпись `labelMedium` (Bold у выбранного, Medium у остальных). При `maxWidth >= 720.dp` — `NavigationRail` с `header = BrandMark(44.dp, onClick = открыть настройки)` и контентом в `Row` справа. При `vm.navigationActive` обе панели скрываются — полноэкранная навигация.

**Транспорт.** `PrimaryTabRow` с тремя `Tab` («Остановки», «Маршруты», «Онлайн»), прозрачный контейнер, `primary` контент; при переключении сбрасывается поиск.

**Сегментированный выбор.** `SingleChoiceSegmentedButtonRow` + `SegmentedButton` с `SegmentedButtonDefaults.itemShape(index, count)`: режимы «Авто / Транспорт / Пешком» в навигаторе; режим темы, контраст и стиль карты в настройках.

**Листы.** Все семь листов — `ModalBottomSheet` с `rememberModalBottomSheetState(skipPartiallyExpanded = true)`, `containerColor = surfaceContainerLow`, формой `RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)`: `SettingsSheet` (0.94 экрана), `PlacePickerSheet`/`PlaceSearchSheet` (0.9 + `imePadding`), `StopBoardSheet` (0.9), `RouteDetailSheet` (0.92), `MetroStationSearchSheet` (0.9 + `imePadding`), `MetroLineSheet` (0.92), `OnlineSearchSheet` (0.92 + `imePadding`; используется и на онлайн-карте, и для выбора «Откуда/Куда» в онлайн-планировщике).

**Кнопки.** M3: `Button` («Маршрут», «Отслеживать», «Начать маршрут», «На карте», «Станции»), `FilledTonalButton` («Расписание», «Завершить», «О линии»), `TextButton` («Сбросить оформление»), `IconButton` (закрытие, поиск, очистка, избранное). Кастомные на `Surface(onClick)`: `MapRoundButton` и `HeaderRoundButton` — круги 44 dp с тенью 4 dp, активные — `primaryContainer`; кнопки-закладки и крестики 38–48 dp. В онлайн-экранах те же компоненты: `Button` («Маршрут», «Маршрут сюда», «Начать маршрут»), `FilledTonalButton` («Завершить»), `Surface(onClick)` для строк результатов поиска, чипсов городов, кнопок «Искать», закрытия и круглых `MapRoundButton`. **FAB, Extended/Medium FAB, DockedToolbar, ButtonGroup, `Card`/`ElevatedCard`/`OutlinedCard`, `FilterChip`/`AssistChip` не используются** — карточки и чипы собраны на `Surface`.

**Поля и переключатели.** `OutlinedTextField` с формой 28 dp; поиск на карте — `Surface(onClick)` 56 dp с иконкой `Tune` в круге 40 dp; `Switch` в `SettingsSwitchRow` (иконка в плитке 42 dp, `titleSmallEmphasized` + `bodySmall`).

**Чипы и фирменные элементы** (`MapsD3Components.kt`): `BrandMark`; `ScreenHeader` (`headlineLargeEmphasized` + `bodyMedium` + слот `trailing`); `CategoryChip`, `TransportFilterChip`, `MetroFilterChip` (выбран — `primary`/`onPrimary`, иначе `surfaceContainerHigh`/`onSurface`); `ModeChip` (`secondaryContainer`, полный или компактный); `RouteBadge` (цвет маршрута, `onColor()`); `RatingPill` (`tertiaryContainer`, звезда 14 dp); `InfoPill`; `LiveDot` (точка 7 dp `#2E9B62` + `labelSmall`); `LabelValue`. Вспомогательные `ExpressiveCard` и `SectionHeader` доступны, но в текущих экранах почти не используются.

**Карточки и загрузка.** Карточки — `Surface` с формой, цветом `surfaceContainer*`, тенью 8–12 dp у плавающих и `tonalElevation = 1.dp`. `NearbyCard` — нижняя карточка карты по умолчанию (5 мест, расстояние, `LiveDot("Пробки 4 балла")`). `ContainedLoadingIndicator` — в `LoadingRoutesCard` на время `delay(360)`; `LinearProgressIndicator` 8 dp — в активной навигации. `ScheduleRow` помечает текущий день недели пилюлей «сегодня».

---

## 6. Карта как hero-контент

- Карта занимает весь экран, UI плавает поверх: сверху `Column` с `statusBarsPadding()` (бренд, поиск, чипы), справа колонка круглых кнопок, снизу карточка в `AnimatedContent`.
- `LiveTransitTab` отключает подписи карты (`showLabels = false`): остаются точки остановок, машины и линии; сверху `LiveDot` со счётчиком и LIVE-часы `ЧЧ:ММ:СС`, снизу подсказка до первого выбора.
- Метро оформлено как «бумажная» схема: светлый лист или `#0E1518`, радиальный градиент, точечная сетка, цветные линии; активная линия толще (10.5 dp) и поверх приглушённых.
- Активная навигация — главный hero-момент: без панелей, верхняя карточка `primaryContainer` с иконкой манёвра, прогрессом и «Шаг N из M», нижняя карточка с оставшимся временем, прибытием, расстоянием, «Завершить» и блоком «Затем».
- Тени: плавающие карточки 12 dp, поиск 5 dp, `MapRoundButton` 4 dp. `RouteMapCard` в планировщике — `Surface` 32 dp с фоном `style.land` и рамкой `outlineVariant` 0.55. `MapStyleMode` следует теме (`AUTO`), всегда светлый (`CITY`), всегда тёмный (`NIGHT`) или схематичный (`SCHEMA`).
- **Онлайн-экраны** (`OnlineMapScreen`, `OnlineNavigatorScreen`, `OnlineNavigationActiveView`, `OnlineSearchSheet`) продолжают ту же дизайн-систему, только hero-контент — настоящая карта Яндекса в `AndroidView`/`MapView`, а не `Canvas`. Компоненты те же M3: `Surface`-карточки и плашки, `SegmentedButton` для режимов «Авто / Транспорт / Пешком», `ModalBottomSheet` для поиска, `ContainedLoadingIndicator` в загрузке поиска и маршрутов, `LinearProgressIndicator` в активной навигации, `InfoPill`, `BrandMark`, `ScreenHeader`, `MapRoundButton`. Бренд-оверлеи: на карте сверху `BrandMark` + «mapsd3» + подпись «Яндекс Карты · Россия онлайн», кнопки пробок и настроек, строка поиска, чипсы городов; снизу — карточка 32 dp (место, город или подсказка); логотип и копирайт Яндекса рисует сам MapKit, экран лишь сдвигает их в свободную зону карты (`MapLogoPosition`, 16/210 dp на карте и 16/260 dp в активной навигации), чтобы карточки их не перекрывали. На карте маршрута — `InfoPill` с расстоянием/временем и бейдж «Яндекс Маршруты»; в активной навигации — верхняя `primaryContainer`-карточка с манёвром, прогрессом и «Шаг N из M» и нижняя карточка с остатком пути, «Завершить» и блоком «Затем». Маркеры рисуются в фирменных цветах темы (`primary`, `tertiary`, `onColor`) и ночной режим карты следует `MapStyleMode`/теме. В `@Preview` карта заменяется заглушкой «Yandex MapKit · онлайн-карта» (`PreviewOnlineMap`, `PreviewOnlineNavigator`, `PreviewOnlineSearch`, всего 15 `@Preview`); скриншоты `online-*.png` — это превью с заглушкой, а не реальные тайлы.

---

## 7. Доступность

- **Контраст:** 36 схем в автотесте (раздел 1); `onColor()` для цветов маршрутов; `textColor` линий метро из данных. Карта, метро, пробки и `LiveDot` — вне автотеста, проверяются визуально.
- **Цели касания:** `MapRoundButton`/`HeaderRoundButton`/кнопки-палитры — 44 dp, крестики — 38–42 dp (52 dp в `VehiclePreviewCard`), закладки — 42–48 dp, кнопки в карточках — 48–52 dp, «Начать маршрут» — 58 dp. M3-компоненты (`IconButton`, `Button`, `SegmentedButton`, `Switch`, навигация) получают минимальную область касания 48 dp от библиотеки. Кастомные `Surface(onClick)` 38–44 dp меньше 48 dp — это пункт аудита в `ROADMAP.md` (увеличить размер или задать `minimumInteractiveComponentSize()`).
- **Семантика:** вкладки и метки карты имеют `contentDescription` (название места, «Автобус 144»), круглые кнопки — «Приблизить», «Отдалить», «Где я», «Скрыть пробки», «Оформление и темы», «Вся схема» и т. п., иконки-действия — «Закрыть», «Очистить», «В избранное», «Следить за транспортом»; декоративные иконки — `null`; `BrandMark` — «mapsd3». **Ограничение:** станции метро и подписи на `Canvas` не являются семантическими узлами — TalkBack не озвучивает станции на схеме, доступны поиск, карточки и листы; маркеры городской и live-карты — Composable и озвучиваются.
- **Русская плюрализация:** `pluralRu(count, one, few, many)` (`UiHelpers.kt`): `mod100 in 11..14 → many`, `mod10 == 1 → one`, `mod10 in 2..4 → few`, иначе `many`. Используется для «машина/машины/машин», «станция/станции/станций», «шаг/шага/шагов», «маршрут/маршрута/маршрутов». Дроби выводятся с запятой (`formatKm`, рейтинг), время — `ЧЧ:ММ` (`LiveTransit.formatClock`).
- **Edge-to-edge:** `enableEdgeToEdge()` в `MainActivity`; `statusBarsPadding()` на экранах, `navigationBarsPadding()` в листах и нижних карточках, `imePadding()` в листах с поиском. `MapsD3Theme` в `SideEffect` переключает светлоту иконок статус-бара и навигационной панели.
- **Масштаб шрифта:** типографика в `sp`, но у поиска (56 dp), кнопок (48–58 dp) и `ShortNavigationBar` фиксированные высоты — при крупном системном шрифте возможны обрезания (пункт ручной проверки в `TESTING.md`).
- **Локализация:** интерфейс русскоязычный; в `strings.xml` только `app_name`, остальные строки — литералы в Composable-функциях.

---

## 8. Итог

Expressive-характер подтверждают: `MaterialExpressiveTheme` + `MotionScheme.expressive()`; шкала 8/12/20/28/36 dp и карточки 32 dp с вложенными радиусами; `ShortNavigationBar` / `NavigationRail` (≥ 720 dp) и полноэкранная навигация; `SegmentedButton`, `PrimaryTabRow`, `ModalBottomSheet`; emphasized-типографика; `MaterialShapes.Cookie9Sided`; пружины `0.85/380`, `0.8/380`, `1/1600`, `1/380` и пульсация метро `tween(1300)`; карта (Canvas в офлайне, Yandex MapKit в онлайне) и метро как hero-контент; автотест контраста 36 схем и русская плюрализация.
