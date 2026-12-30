# Онлайн-карты Яндекса в mapsd3 (Yandex MapKit)

Начиная с версии **1.1.0** приложение умеет работать в двух режимах:

- **Онлайн (Yandex MapKit)** — если в сборку вшит API-ключ MapKit и в настройках включён переключатель «Яндекс Карты (онлайн)»: карта всей России, поиск по городам, адресам и организациям, автомобильные, общественные и пешеходные маршруты, пробки, геолокация.
- **Офлайн (Canvas-карта)** — если ключа нет, сборка сделана без него (например, в CI) или переключатель выключен: прежняя стилизованная карта Москвы, демо-маршруты, демо-транспорт, табло, метро.

Офлайн-часть никуда не исчезла: она остаётся резервом, демо-режимом и основой для `@Preview`. Онлайн-слой живёт в `app/src/main/java/com/mapsd3/ui/yandex/` и не затрагивает чистый Kotlin-модуль `:core`.

> **Статус проверки.** Сборка с ключом, R8, подпись APK/AAB, 54 JVM-теста и артефакты 1.2.0 проверены. **Онлайн-режим на реальном устройстве или эмуляторе не запускался** (в среде разработки нет аппаратной виртуализации) — перед публикацией его нужно проверить вручную по чек-листу из [`TESTING.md`](TESTING.md#8-проверка-онлайн-режима-yandex-mapkit).
>
> **С 1.3.0:** картографический слой по умолчанию переведён на OSS-стек (**MapLibre + OpenStreetMap + Photon/Nominatim + Valhalla/OSRM + OTP/GTFS**, см. [`GEO_OSS_MIGRATION.md`](GEO_OSS_MIGRATION.md)). Yandex MapKit остаётся **legacy-fallback** и включается только при `GEO_PROVIDER=yandex` и наличии `MAPKIT_API_KEY`; документация ниже относится к этому fallback-режиму.
>
> **С 1.2.0:** транспорт и метро больше не демо — Санкт-Петербург (LIVE-карта ORGP), наземный транспорт Москвы (онлайн-прогнозы) и метро MosMetro (схема + ближайшие поезда) работают от реальных публичных API; см. [`TRANSPORT_DATA.md`](TRANSPORT_DATA.md). Карточка-подсказка «Яндекс» над нижним меню на онлайн-карте удалена.

---

## 1. Что работает онлайн, а что остаётся демо

| Возможность | Онлайн (ключ MapKit + переключатель включён) | Офлайн / без ключа |
| --- | --- | --- |
| Карта | Настоящая карта Яндекса по всей России (`MapView`), ночной режим, масштаб 2×–19×, `fitBounds` | Canvas-схема Москвы 1000 × 760 |
| Поиск | `SearchManager` (ONLINE): топонимы, адреса, организации, часы работы, категории, расстояние; до 20 результатов | Поиск по 38 демо-местам (`PlaceSearchSheet`) |
| Маршруты | `DrivingRouter` (до 3 вариантов), `MasstransitRouter`, `PedestrianRouter` — реальные геометрия, время и расстояние | Детерминированные синтетические маршруты `MapData.routes` |
| Пробки | Слой пробок MapKit (`TrafficLayer`), кнопка на карте и переключатель в настройках | Цвет дорог по хешу названия, «Пробки N балла» — константа |
| Геолокация | Runtime-разрешение, синяя точка `UserLocationLayer`, «Где я», «Моё местоположение» для пункта «Откуда» | Точка пользователя зашита константами, разрешения не запрашиваются |
| Активная навигация | Полноэкранная симуляция движения по **реальной геометрии** выбранного маршрута (камера следует за маркером «Я») | Симуляция по синтетической полилинии |
| Расписания, табло остановок, live-транспорт | **Демо** (локальный детерминированный `LiveTransit`) | Демо |
| Схема метро | **Демо** (офлайн-схема 14 линий) | Демо |
| Настройки и избранное | Локально, `SharedPreferences` | Локально |

Важно: **Яндекс.Расписания и live-транспорт не подключены.** Вкладка «Транспорт» (остановки, маршруты, табло, «Онлайн» с 20 машинами) и схема метро — по-прежнему демонстрационные данные из `:core`.

---

## 2. Ключ MapKit: получение и подключение

### 2.1. Получить ключ

1. Откройте кабинет разработчика Яндекса (Developer Dashboard) и создайте приложение.
2. Выберите продукт **MapKit SDK** (Mobile SDK) — не другой продукт Яндекса: ключ от другого продукта MapKit не примет.
3. Скопируйте API-ключ. В кабинете он должен иметь статус **«Активен» (Active)**.
4. Официальная инструкция: <https://yandex.ru/dev/mapkit/doc/ru/android/generated/getting_started>.

### 2.2. Прописать ключ локально

Ключ читается при сборке из **`local.properties`** в корне репозитория (приоритет) или из переменной окружения **`MAPKIT_API_KEY`**:

```properties
# local.properties (в .gitignore, в репозиторий не коммитится)
sdk.dir=D\:\\Android\\Sdk
MAPKIT_API_KEY=ваш_ключ_MapKit
```

```powershell
# вариант без local.properties — переменная окружения перед сборкой
$env:MAPKIT_API_KEY = "ваш_ключ_MapKit"
.\gradlew.bat :app:assembleDebug
```

Как это попадает в приложение (`app/build.gradle.kts`):

- `mapkitApiKey` = `MAPKIT_API_KEY` из `local.properties`, иначе из `System.getenv("MAPKIT_API_KEY")`, иначе пустая строка;
- значение записывается в `BuildConfig.MAPKIT_API_KEY` (`buildConfigField`, `buildFeatures.buildConfig = true`);
- `YandexConfig.apiKey` / `YandexConfig.hasApiKey` читают `BuildConfig.MAPKIT_API_KEY` (с `trim()`).

**Ключ — секрет.** `local.properties` уже в `.gitignore`; не коммитьте его, не вставляйте ключ в документацию, issue, логи CI и скриншоты. Поскольку значение вшивается в `BuildConfig` на этапе компиляции, **после смены ключа нужна пересборка** (`assembleDebug` / `assembleRelease` / `bundleRelease`), простого перезапуска недостаточно.

### 2.3. Ограничения ключа и активация

**Обязательна ли привязка к SHA-1?** Официальная документация MapKit не требует обязательной привязки ключа к SHA-1: в MapKit 4.45 целостность клиента проверяется через **Google Play Integrity**. В кабинете Яндекса может быть доступно **опциональное** ограничение по идентификаторам приложений (package name); если включаете его — указывайте package **`com.mapsd3`** (он один и тот же для debug и release, без суффиксов вроде `.debug`).

Если в вашей версии кабинета или форме создания ключа всё же потребуется ограничение по подписи, используйте справочные значения:

| Параметр | Значение |
| --- | --- |
| Package name | `com.mapsd3` (debug и release, без suffix) |
| SHA-1 debug-keystore (справочно) | `89:79:0C:CC:9A:4B:7B:40:88:A0:27:FB:93:41:DB:19:A3:5E:21:5D` |
| SHA-1 release-keystore (справочно) | `2D:49:ED:E2:87:F4:03:E1:B0:E7:20:BF:12:C1:80:60:E4:4B:EA:CF` |
| SHA-256 сертификата release | `5597bd7e7717c469f07a3ca49951b14d3712cc92b7e6429ba77feb8532bddb39` |

Замечания:

- SHA-1 debug-keystore принадлежит конкретной машине (`~/.android/debug.keystore`). У другого разработчика debug-ключ будет другим — если вы ограничиваете ключ по подписи, его SHA-1 нужно добавить в кабинет (или собрать debug с этим же keystore).
- Release-сборка подписывается ключом `mapsd3` (сертификат `CN=mapsd3, OU=Mobile, O=mapsd3, L=Moscow, C=RU`); при ограничении по подписи другой release-ключ не подойдёт.
- **Активация ключа занимает около 15 минут** (иногда дольше). Сразу после создания ключа карта/поиск могут отвечать ошибкой авторизации — подождите и пересоберите/перезапустите приложение.
- **Публичного HTTP-способа проверить ключ MapKit без устройства нет.** `MapKitFactory.setApiKey(...)` не валидирует ключ (просто сохраняет его), а внутренний init-эндпоинт подписывается самим SDK. Единственная надёжная проверка — запуск на устройстве или эмуляторе и `adb logcat` (ищите `Forbidden` / `Invalid client information` и другие ошибки авторизации MapKit).

### 2.4. Инициализация в коде

- `MapsD3Application.onCreate()` (указан в манифесте как `android:name=".MapsD3Application"`): если `YandexConfig.hasApiKey`, вызывает `MapKitFactory.setApiKey(YandexConfig.apiKey)`.
- `MainActivity.onCreate()`: если ключ есть, вызывает `MapKitFactory.initialize(this)` **до** `setContent { MapsD3App(vm) }` — нативные библиотеки MapKit загружаются раньше первого `MapView`.
- Без ключа ни `setApiKey`, ни `initialize` не вызываются — нативный SDK не трогается, приложение работает как офлайн-карта.
- Манифест объявляет разрешения `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_COARSE_LOCATION`, `ACCESS_FINE_LOCATION`. Транзитивные зависимости MapKit добавляют в итоговый манифест и свои разрешения (в собранном APK видны `ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE`, `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`).

---

## 3. Что умеет онлайн-слой

### 3.1. Карта России (`OnlineMapScreen`, `YandexMap`)

- Полноэкранная карта Яндекса (Compose-обёртка `YandexMap` над `MapView` через `AndroidView`). Стартовая камера — Москва, zoom 11.2.
- Верхний оверлей: бренд `mapsd3`, подпись «Яндекс Карты · Россия онлайн», кнопки пробок и настроек, строка поиска, чипсы городов.
- **14 городов** в `russiaCities`: Москва, Санкт-Петербург, Казань, Екатеринбург, Новосибирск, Нижний Новгород, Сочи, Владивосток, Калининград, Краснодар, Крым/Симферополь, Мурманск, Якутск, Владикавказ. На карте в верхний ряд вынесены первые 8 (`russiaCities.take(8)`), в листе поиска — все 14.
- Правые кнопки: «+», «−» (zoom в диапазоне 2–19), «Где я» (запрашивает разрешение и наводит камеру на последнюю известную точку, zoom 15.5), «Показать Россию» (`fitBounds` по 41.2…81 с.ш., 19…179 в.д. с отступами под оверлеи).
- Карточка выбранного места: название, адрес, категория, часы работы, координаты, «Открыть в Яндекс Картах» (открывает `https://yandex.ru/maps/?pt=<lon>,<lat>&z=16&l=map` через `LocalUriHandler`), «Маршрут» (передаёт `OnlineEndpoint` в планировщик: `vm.openOnlineRoute(...)` → вкладка «Маршрут») и «Закрыть».
- Карточка города: «Маршрут сюда» и «Искать».
- **Логотип и копирайт Яндекса** рисует сам MapKit (`Map.getLogo()`); скрывать или перекрывать их нельзя. Своего дубликата «© Яндекс» в UI нет. В `OnlineMapScreen` логотип сдвинут в свободную зону карты через `MapLogoPosition` (левый верхний угол с отступом 16 dp по горизонтали и 210 dp по вертикали — между чипсами городов и нижней карточкой), в `OnlineNavigationActiveView` — 16/260 dp (под верхней карточкой инструкции и над нижней карточкой).
- Ночной режим следует стилю карты и теме: `CITY` — всегда светло, `NIGHT` — всегда темно, иначе — как тема приложения (`darkTheme`).
- Пробки: кнопка на карте включает/выключает `TrafficLayer` и сохраняет выбор в `vm.trafficOnMap` (`traffic_on_map`).
- Синяя точка пользователя (`UserLocationLayer`) показывается, когда выдано разрешение на геолокацию.

### 3.2. Поиск по России (`OnlineSearchSheet`, `YandexSearchController`)

- `SearchFactory.getInstance().createSearchManager(SearchManagerType.ONLINE)`, `SearchOptions`: `searchTypes = GEO | BIZ`, `resultPageSize = 20`, `geometry = true`.
- Область поиска — прямоугольник России: **41…82 с.ш., 19…180 в.д.** (`russiaSearchBounds`). Чукотка за 180° отдельно не расширяется — она покрывается ранжированием Яндекса.
- Из `GeoObject` берутся: имя, адрес (`BusinessObjectMetadata` / `ToponymObjectMetadata` / `descriptionText`), координаты (точка, первый узел полилинии или центр bounding box), категория (до двух), часы работы, расстояние, URI, признак организации.
- Поведение листа: запрос короче 2 символов не отправляется; при вводе от 3 символов — debounce **600 мс**; поиск по клавише IME доступен уже с 2 символов; есть состояния загрузки (`ContainedLoadingIndicator`), ошибки и «Ничего не найдено»; при пустом поле — «Моё местоположение» (если разрешено/доступно), быстрые города и примеры запросов.
- Предыдущая сессия отменяется перед новым запросом и при закрытии листа (`DisposableEffect`).

### 3.3. Маршруты (`OnlineNavigatorScreen`, `YandexRouteController`)

- Точки «Откуда» и «Куда»: поиск по России, для «Откуда» доступно «Моё местоположение», есть обмен точек местами. По умолчанию «Откуда» — «Моё местоположение» (до получения координат — центр Москвы), «Куда» — **Санкт-Петербург, Дворцовая площадь**.
- Режимы: **Авто** (`DRIVING`), **Транспорт** (`TRANSIT`), **Пешком** (`WALKING`).
- Маршрутизация:
  - `DirectionsFactory.createDrivingRouter(DrivingRouterType.ONLINE)` → `DrivingSession`, `routesCount = 3` (до трёх вариантов; первый помечается как рекомендуемый, подпись «С учётом пробок» / «Свободно»);
  - `TransportFactory.createMasstransitRouter()` → `MasstransitRouter` (варианты общественного транспорта, число пересадок, пешком до остановки, шаги по секциям: транспорт, ожидание, переход, пешком);
  - `TransportFactory.createPedestrianRouter()` → `PedestrianRouter`.
- Перед новым запросом старые сессии отменяются, устаревшие колбэки отбрасываются по токену запроса (`requestToken`).
- Автопостроение запускается при смене точек, режима или нажатии «Повторить». Карта (300 dp) показывает выбранный маршрут сплошной линией, альтернативы — пунктиром, маркеры «А» и «Б», камеру по границам маршрута. Слой пробок на карте маршрута — только для «Авто» и при включённых пробках в настройках.
- Карточки вариантов (время, расстояние, пересадки), шаги маршрута, кнопка «Начать маршрут».
- **Активная навигация** (`OnlineNavigationActiveView`) — полноэкранная **симуляция** по реальной полилинии маршрута: маркер «Я» движется с постоянной скоростью (прогресс +0,0036 каждые 130 мс ≈ 36 с на маршрут), камера следует за ним (zoom 15.5), сверху — текущий шаг и прогресс, снизу — оставшееся время/расстояние, следующий шаг, «Завершить». Это не GPS-навигация: позиция не привязана к устройству, шаги переключаются пропорционально прогрессу.

### 3.4. Геолокация (`YandexLocation.kt`)

- `rememberLocationAccess()` — Compose-хелпер: проверяет `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` и по действию пользователя («Где я», «Моё местоположение») запрашивает оба разрешения через `RequestMultiplePermissions`.
- Одиночное обновление позиции запрашивается через `MapKitFactory.getInstance().createLocationManager().requestSingleUpdate(WeakReference(listener))`; последняя точка складывается в `YandexLocationHolder.lastPoint` (и `lastUpdatedAt`).
- Если разрешение есть, `YandexMap` показывает синюю точку (`UserLocationLayer`); `currentLocationEndpoint()` возвращает точку пользователя либо запасной вариант «Москва, центр».
- Разрешения не запрашиваются при старте приложения — только по явному действию.

### 3.5. Переключатель в настройках (`SettingsSheet`)

- Раздел **«Онлайн-карты»**: заголовок с индикатором (`Yandex MapKit` / `ключ не задан`), переключатель «Яндекс Карты (онлайн)» и поясняющий текст.
- Переключатель активен только при наличии ключа (`YandexConfig.hasApiKey`); состояние хранится в `AppViewModel.onlineMapsEnabled` (ключ `online_maps_enabled`, по умолчанию `true`).
- Выключение возвращает офлайн-карту и офлайн-планировщик; офлайн-метро, демо-транспорт и табло доступны в обоих режимах.
- В блоке «О программе» при наличии ключа показывается кнопка-ссылка **«Условия использования сервиса Яндекс.Карты»** → <https://yandex.ru/legal/maps_termsofuse>.

---

## 4. Архитектура файлов и потоков

### 4.1. Файлы

| Файл | Назначение |
| --- | --- |
| `app/src/main/java/com/mapsd3/MapsD3Application.kt` | `MapKitFactory.setApiKey(...)` при наличии ключа |
| `app/src/main/java/com/mapsd3/MainActivity.kt` | `MapKitFactory.initialize(this)` до Compose |
| `.../ui/yandex/YandexConfig.kt` | `hasApiKey/apiKey`, `GeoPoint`, `YandexPlace`, `GeoBounds`, `RussiaCity`, `russiaCities` (14), `russiaSearchBounds`, `moscowCenter` |
| `.../ui/yandex/YandexMap.kt` | `YandexMap` (Compose ↔ `MapView`), `rememberYandexMapController()`, `YandexMapController`, маркеры и полилинии, Canvas-битмапы и кэш `ImageProvider`, lifecycle, `fitBounds`, `boundsOf` |
| `.../ui/yandex/YandexSearch.kt` | `YandexSearchController` (поиск ONLINE), парсинг `GeoObject` → `YandexPlace`, `RussiaCity.toOnlineEndpoint()` |
| `.../ui/yandex/YandexRouting.kt` | `YandexRouteController`, `OnlineTravelMode`, `OnlineEndpoint`, `OnlineRouteStep`, `OnlineRoute`, парсинг маршрутов, `parseDurationMinutes`, `parseDistanceKm`, `formatKm`, `polylineLengthKm` |
| `.../ui/yandex/YandexLocation.kt` | `rememberLocationAccess()`, `YandexLocationHolder`, `currentLocationEndpoint()` |
| `.../ui/yandex/OnlineSearchSheet.kt` | `ModalBottomSheet` поиска по России (карта и выбор точек маршрута) |
| `.../ui/yandex/OnlineMapScreen.kt` | Главный онлайн-экран карты и его карточки (`OnlinePlaceCard`, `OnlineCityCard`, `OnlineHintCard`) |
| `.../ui/yandex/OnlineNavigatorScreen.kt` | Онлайн-планировщик, `OnlineNavigationActiveView`, `geoPointAlong` |
| `.../ui/screens/MapScreen.kt`, `NavigatorScreen.kt` | Обёртки: выбор онлайн- или офлайн-экрана |
| `.../ui/screens/SettingsSheet.kt` | Раздел «Онлайн-карты» |
| `app/src/main/java/com/mapsd3/AppViewModel.kt` | `onlineMapsEnabled`, `updateOnlineMaps`, `pendingOnlineDestination`, `openOnlineRoute`, `consumeOnlineDestination` |
| `app/src/test/java/com/mapsd3/yandex/OnlineHelpersTest.kt` | 33 теста чистых функций и моделей онлайн-слоя |

### 4.2. Кто кого вызывает

```text
MapScreen / NavigatorScreen (обёртки)
  ├─ !LocalInspectionMode && YandexConfig.hasApiKey && vm.onlineMapsEnabled
  │    ├─ OnlineMapScreen ──► YandexMap (YandexMapController)
  │    │      │                └─ MapView, маркеры/полилинии, TrafficLayer, UserLocationLayer
  │    │      ├─ OnlineSearchSheet ──► YandexSearchController ──► SearchManager (ONLINE)
  │    │      │        └─ YandexPlace ──► карточка места ──► «Маршрут»
  │    │      │              vm.openOnlineRoute(OnlineEndpoint) → AppTab.ROUTE
  │    │      └─ карточка города / подсказка
  │    └─ OnlineNavigatorScreen ──► YandexRouteController ──► Driving/Masstransit/PedestrianRouter
  │           ├─ OnlineSearchSheet (Откуда/Куда) ──► YandexSearchController
  │           ├─ YandexMap (маршрут, маркеры А/Б)
  │           └─ OnlineNavigationActiveView ──► YandexMap (симуляция по геометрии)
  └─ иначе ──► OfflineMapScreen / OfflineNavigatorScreen (Canvas, :core)
```

Ключевые потоки:

1. **Карта → поиск → карточка → маршрут.** `OnlineMapScreen` открывает `OnlineSearchSheet`; результат `YandexPlace` становится выбранным местом, `controller.moveTo(place.point, 16f)` наводит камеру. «Маршрут» в карточке вызывает `vm.openOnlineRoute(OnlineEndpoint)` — ViewModel кладёт пункт в `pendingOnlineDestination` и переключает вкладку на `ROUTE`. `OnlineNavigatorScreen` в `LaunchedEffect(vm.pendingOnlineDestination)` забирает пункт в «Куда» и вызывает `vm.consumeOnlineDestination()`.
2. **Планировщик → маршруты → карта.** `LaunchedEffect(from.point, to?.point, modeName, retryNonce)` вызывает `routeController.buildRoutes(...)`. При успехе выбирается рекомендуемый (или первый) маршрут, `LaunchedEffect(selectedRoute?.id, mapController.isReady, to?.point)` вписывает его границы в `YandexMap` через `fitBounds`. При уходе с экрана `routeController.cancel()` отменяет активные сессии.
3. **Онлайн ↔ офлайн.** Решение принимается в обёртках `MapScreen` и `NavigatorScreen`:

   ```kotlin
   val useOnline = !LocalInspectionMode.current && YandexConfig.hasApiKey && vm.onlineMapsEnabled
   ```

   `LocalInspectionMode` (Android Studio `@Preview` / layoutlib) принудительно включает офлайн-экраны: нативный рендерер MapKit в layoutlib не работает, а превью должны быть быстрыми и без сети. Три отдельных превью онлайн-экранов (`PreviewOnlineMap`, `PreviewOnlineNavigator`, `PreviewOnlineSearch`, всего в `PreviewGallery.kt` теперь 15 `@Preview`) вызывают онлайн-экраны напрямую, и внутри `YandexMap` при `LocalInspectionMode` рисуется заглушка «Yandex MapKit · онлайн-карта» вместо `MapView`.
   В `docs/screenshots/` лежат снимки этих превью `online-map.png`, `online-route.png`, `online-search.png`: Compose-оверлеи на них настоящие, а карта — заглушка, **не реальные тайлы Яндекса**. Остальные скриншоты (`map.png`, `route.png` и т. д.) показывают офлайн-демо-режим.

### 4.3. `YandexMapController` и `YandexMap`

- `YandexMap` создаёт `MapView(context)` в `remember`, привязывает `controller.attach(view, accentColor)` в `AndroidView(factory = …)`, а колбэки (`onMarkerTap`, `onMapTap`, `onCameraChanged`) прокидывает через `rememberUpdatedState`.
- Контроллер — императивный мост: `moveTo(point, zoom, animate)`, `zoomBy(delta)`, `fitBounds(bounds, paddingTopPx, paddingBottomPx, paddingSidePx, animate)`, `setNightMode`, `setTrafficVisible`, `setUserLocationVisible`, `setLogoPosition(MapLogoPosition)`, `submitObjects(markers, polylines)`.
- Вызовы до готовности карты складываются в `pendingCamera` / `pendingBounds` / `pendingObjects` и применяются в `attach`.
- `fitBounds` считает zoom по широте (через проекцию Меркатора) и долготе для доступной области за вычетом отступов под оверлеи (сверху/снизу/по бокам) и слегка сдвигает центр на юг, если нижний оверлей выше верхнего; zoom ограничен 2…17, затем −0.12 запаса.
- **Логотип.** `MapLogoPosition(horizontal, vertical, horizontalPaddingDp, verticalPaddingDp)` и `controller.setLogoPosition(...)` вызывают `map.logo.setAlignment(...)` и `map.logo.setPadding(...)` (dp переводятся в px по плотности экрана). Логотип/копирайт остаётся нативным элементом MapKit и всегда видим — экраны лишь перемещают его в свободную зону, чтобы его не закрывали карточки.
- **Lifecycle.** `DisposableEffect` слушает `LifecycleOwner`: на `ON_START` (однократно) — `MapKitFactory.getInstance().onStart()` и `mapView.onStart()`; на `ON_STOP` — `mapView.onStop()` и `MapKitFactory.getInstance().onStop()`; в `onDispose` — снятие наблюдателя, остановка (если ещё запущено), `controller.detach()` и `mapView.destroy()`.
- **Сильные ссылки на слушатели.** MapKit принимает `WeakReference` на `InputListener`, `CameraListener` и `MapObjectTapListener`, поэтому контроллер держит их в собственных полях (`inputListener`, `cameraListener`, `objectTapListeners`), а `YandexSearchController` и `YandexRouteController` хранят ссылки на активные сессии и listener'ы до завершения запроса. Без этого колбэки могли бы быть собраны GC.
- **Маркеры.** Стили `PLACE`, `SELECTED_PLACE`, `START`, `END`, `VEHICLE`, `STOP`, `CITY`. Битмапы рисуются вручную на `Canvas` (кружки с буквами/иконками, скруглённые плашки транспорта) и оборачиваются в `ImageProvider`; `YandexIconFactory` кэширует их по ключу `(стиль, подпись, цвет)`. Выбранный маркер выше по z-index; подпись (`placemark.setText`) показывается только при `showLabel = true` и перекрашивается под ночной режим.
- **Полилинии.** `YandexMapPolyline`: цвет, толщина, обводка, пунктир (`dashLength = 18`, `gapLength = 12`), z-index. При каждом обновлении `submitObjects` очищает `mapObjects` и добавляет объекты заново.

---

## 5. Сборка без ключа, R8 и размер APK

### 5.1. Без ключа = офлайн-режим

Если `MAPKIT_API_KEY` не задан (пустая строка), то:

- `BuildConfig.MAPKIT_API_KEY` пуст, `YandexConfig.hasApiKey == false`;
- `MapsD3Application` не вызывает `setApiKey`, `MainActivity` не вызывает `initialize`;
- `MapScreen` и `NavigatorScreen` показывают офлайн-экраны;
- в настройках переключатель «Яндекс Карты (онлайн)» неактивен с подсказкой добавить ключ.

Сборка, тесты и установка при этом работают как обычно. Именно так собирается **CI** (`.github/workflows/android.yml`): ключа в GitHub Actions нет, поэтому CI проверяет офлайн-вариант (плюс R8-сборку без подписи).

### 5.2. R8 / ProGuard

Собственный `app/proguard-rules.pro` пустой (только комментарий). Нужные keep-правила поставляет сам AAR `com.yandex.android:maps.mobile:4.45.0-full` — его `proguard.txt` автоматически подмешивается к конфигурации R8:

```proguard
-keep class com.yandex.runtime.** { *; }
-keep class com.yandex.mapkit.** { *; }
-keep class com.google.android.gms.location.DetectedActivity { public static *; }
```

В `app/build/outputs/mapping/release/configuration.txt` эти правила видны как извлечённые из `com.yandex.android:maps.mobile:4.45.0-full`. Не отключайте их и не удаляйте зависимость из consumer-правил: SDK общается с нативным слоем через JNI/reflection. Release 1.1.0 собран с `isMinifyEnabled = true` и `isShrinkResources = true`; `mapping-1.1.0.zip` приложен к релизу.

### 5.3. Почему APK большой

`maps.mobile:4.45.0-full` содержит нативные библиотеки `libmaps-mobile.so` для четырёх ABI. Универсальный APK 1.1.0 включает все четыре:

| ABI | `libmaps-mobile.so` (несжатый) | `libandroidx.graphics.path.so` |
| --- | --- | --- |
| `arm64-v8a` | 36 094 376 Б | 9 952 Б |
| `armeabi-v7a` | 25 675 928 Б | 7 224 Б |
| `x86` | 39 984 512 Б | 8 312 Б |
| `x86_64` | 39 290 992 Б | 10 104 Б |

Отсюда `mapsd3-1.1.0.apk` ≈ 143 МБ (136,8 МиБ). AAB меньше (≈ 65,8 МБ), потому что Google Play доставляет пользователю только нужный ему split по ABI. Для уменьшения APK вне Play можно использовать `splits.abi` или раздавать AAB — это пункт плана в [`ROADMAP.md`](ROADMAP.md).

MapKit 4.45 поддерживает **16-КБ страницы памяти**: сегменты `libmaps-mobile.so` для `arm64-v8a` и `x86_64` выровнены по 16 КБ (`p_align = 0x4000`), что важно для новых Android-устройств с 16-КБ страницами.

---

## 6. Лимиты, квоты и тарификация

MapKit — коммерческий сервис Яндекса: у ключа есть тариф, бесплатные объёмы и ограничения по числу запросов (тайлы карты, поиск, маршрутизация, геокодер и т. д.). **Конкретные цифры здесь намеренно не приводятся** — они зависят от тарифа, даты и типа продукта и могут измениться.

Что делать:

- смотрите раздел **«Тарифы» / «Лимиты»** (и статистику использования) в кабинете разработчика для своего ключа;
- сверяйтесь с актуальными условиями использования MapKit на сайте Яндекса и уточняйте у менеджера Яндекса, если нагрузка превышает бесплатный объём;
- следите за расходом запросов: поиск уходит при вводе (debounce 600 мс), маршруты — при каждой смене точек/режима (старые запросы отменяются, но уже отправленные могут тарифицироваться), карта и пробки — по мере работы экрана;
- ошибки квоты/лимита приходят в колбэки как ошибки сессии и показываются в UI сообщениями «Поиск Яндекс не ответил…» / «Не удалось построить…»; проверяйте статус ключа и лимиты в кабинете.

---

## 7. Troubleshooting

| Симптом | Вероятная причина | Что сделать |
| --- | --- | --- |
| Карта пустая / белая, в логах ошибки авторизации MapKit (`Forbidden`, `Invalid client information`) | Ключ ещё не активирован (активация ≈ 15 минут, иногда дольше), выпущен для другого продукта, неверно скопирован или не прошёл проверку Play Integrity/ограничения | Проверьте статус ключа (Active), продукт **MapKit SDK**, отсутствие пробелов/кавычек в `local.properties`, подождите активации, пересоберите приложение и проверьте `adb logcat` |
| Непонятно, валиден ли ключ, без устройства | Публичного HTTP-способа проверки нет: `setApiKey` ключ не валидирует, init-эндпоинт подписывается SDK | Проверяйте только запуском на устройстве/эмуляторе и `adb logcat` |
| Логотип Яндекса не виден или перекрыт | Логотип/копирайт рисует сам MapKit, его нельзя скрывать; экран сдвинул его под оверлей | Не убирайте `MapLogoPosition`/`setLogoPosition`; при изменении высоты верхних карточек поправьте `verticalPaddingDp` (210 dp на карте, 260 dp в активной навигации) |
| Работает офлайн, хотя ключ добавлен | Ключ не попал в сборку или переключатель выключен | Убедитесь, что `MAPKIT_API_KEY` в `local.properties` в корне проекта (не в `app/`), пересоберите; проверьте раздел «Онлайн-карты» в настройках |
| Ключ есть, но авторизация отклонена | Ограничение по package/SHA-1 не совпадает с подписью сборки | Package `com.mapsd3`; сверьте SHA-1 debug/release с таблицей в разделе 2.3; другой debug-keystore — добавьте его SHA-1 в кабинет |
| Поиск пишет «Поиск Яндекс не ответил. Проверьте интернет и API-ключ MapKit» | Нет сети, ключ не активен или исчерпан лимит | Проверьте интернет, статус ключа и лимиты в кабинете; повторите запрос |
| Поиск пишет «Поиск Яндекс недоступен…» | `SearchManager` не создался (SDK не инициализирован, нет ключа, ограничение ABI) | Пересоберите с ключом; проверьте, что `MainActivity` вызывает `MapKitFactory.initialize` (это происходит только при непустом ключе) |
| «Ничего не найдено» | Слишком короткий/неоднозначный запрос, объект вне области поиска | Введите минимум 2–3 символа, добавьте город («Казань, Кремль»); запрос ищет по России (41…82 с.ш., 19…180 в.д.) |
| Слишком мало/много результатов, странный zoom | Поиск идёт по огромному bbox России | Уточняйте запрос городом; после выбора места камера наводится на точку (zoom 16); для обзора страны используйте «Показать Россию» |
| Маршрут не строится | Нет сети, ошибка ключа/лимита, точки совпадают или вне покрытия | Нажмите «Повторить», проверьте интернет и ключ; для «Пешком» и «Транспорт» маршрут может отсутствовать между удалёнными точками — это нормально |
| «Где я» не наводит камеру | Не выдано разрешение или ещё нет фикса | Разрешите геолокацию; на эмуляторе задайте координаты; до появления фикса остаётся прежняя камера |
| Сборка падает с ошибкой резолва `com.yandex.android:maps.mobile` | Нет доступа к Maven Central или неверная версия | Проверьте `yandexMaps = "4.45.0-full"` в `gradle/libs.versions.toml` и доступ к `repo1.maven.org` |
| Release падает или падает на рантайме после R8 | Удалены keep-правила MapKit | Не отключайте consumer-правила AAR; проверьте `configuration.txt` из mapping |

Диагностика на устройстве: `adb logcat | Select-String -Pattern "mapkit|yandex|Runtime"` (или `adb logcat -s MapKit`). Полезные официальные материалы: [getting started](https://yandex.ru/dev/mapkit/doc/ru/android/generated/getting_started) и [демо-приложение](https://github.com/yandex/mapkit-android-demo).

---

## 8. Приватность и разрешения

- **Данные уходят Яндексу.** В онлайн-режиме приложение обращается к серверам Яндекса за тайлами и стилями карты, слоем пробок, результатами поиска, маршрутами (координаты «Откуда» и «Куда») и, при использовании геолокации, за определением позиции. Собственного backend, аналитики и трекинга у mapsd3 нет.
- **Разрешения.** В манифесте: `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_COARSE_LOCATION`, `ACCESS_FINE_LOCATION`. Разрешения на геолокацию запрашиваются только в рантайме и только по действию пользователя («Где я», «Моё местоположение»); отказ не ломает карту, поиск и маршруты — просто не будет синей точки и автоподстановки координат. Транзитивные библиотеки MapKit добавляют в объединённый манифест `ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE`, `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`.
- **Когда ничего не отправляется.** Без ключа, при выключенном переключателе «Яндекс Карты (онлайн)» и в `@Preview` используется офлайн-режим: сетевые запросы и запрос разрешений не выполняются.
- **Атрибуция и условия.** Логотип и копирайт Яндекса рисует сам MapKit (`Map.getLogo()`), они всегда видны на карте и не перекрываются оверлеями (см. раздел 3.1); своего дубликата «© Яндекс» нет. В настройках («О программе») при наличии ключа есть ссылка на [условия использования сервиса Яндекс.Карты](https://yandex.ru/legal/maps_termsofuse). Использование MapKit регулируется условиями Яндекса, включая требования к атрибуции и тарифу.
- **Ключ.** Ключ MapKit хранится только в `local.properties` / переменной окружения и вшивается в `BuildConfig` собранного APK; в репозиторий он не попадает.

---

## 9. Ссылки

- Официальная документация MapKit для Android (getting started): <https://yandex.ru/dev/mapkit/doc/ru/android/generated/getting_started>
- Официальное демо-приложение: <https://github.com/yandex/mapkit-android-demo>
- Release notes 1.1.0: [`releases/v1.1.0.md`](releases/v1.1.0.md)
- Архитектура проекта: [`ARCHITECTURE.md`](ARCHITECTURE.md#12-онлайн-слой-yandex-mapkit)
- Тестирование и ручной чек-лист онлайн-режима: [`TESTING.md`](TESTING.md#8-проверка-онлайн-режима-yandex-mapkit)
