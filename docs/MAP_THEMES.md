# Темы карт mapsd3

С версии 1.5.0 карта поддерживает **7 тем**, включая настоящую тёмную тему и игровые скины. Выбор находится в «Оформление → Карта» и сохраняется в `SharedPreferences` (`map_style`, ordinal `MapStyleMode`).

| Тема | `MapStyleMode` | `osmThemeId` | Характер | Тёмная |
| --- | --- | --- | --- | --- |
| Авто | `AUTO` (0) | — | Следует теме приложения: светлая → «Город», тёмная → «Тёмная» | по теме |
| Город | `CITY` (1) | `city` | Тёплая дневная карта, OSM/MapTiler | нет |
| Тёмная | `NIGHT` (2) | `night` | Настоящая тёмная карта: OpenFreeMap Dark (вектор), fallback — тонированные OSM-тайлы | да |
| Схема | `SCHEMA` (3) | `schema` | Минималистичная светлая схема | нет |
| Ретро-игра | `RETRO` (4) | `retro` | Game Boy-палитра: тёмно-зелёный фон, салатовые дороги | да |
| Неон | `NEON` (5) | `neon` | Киберпанк: почти чёрный фон, розовые/циановые магистрали | да |
| Пергамент | `PAPER` (6) | `paper` | Старинная карта-пергамент, сепия | нет |

## Как это работает

- **Offline Canvas-карта (`CityMap`)** получает готовую палитру из `rememberMapRenderStyle` (`ui/map/MapStyle.kt`): у каждой темы свои цвета земли, парков, воды, дорог, подписей и маршрутов. Игровые палитры (`RETRO`, `NEON`, `PAPER`) заданы явно и не зависят от темы приложения.
- **OSS-карта (`MapLibre`)**:
  - `GeoConfig.osmRasterStyleJsonFor(themeId)` строит локальный raster-стиль OSM с `raster-saturation`, `raster-contrast`, `raster-hue-rotate`, `raster-brightness-min/max` и фоном темы — работает без ключей и без векторных тайлов;
  - `GeoConfig.styleUrlFor("night")` возвращает `https://tiles.openfreemap.org/styles/dark` (OpenFreeMap, keyless) — настоящая тёмная векторная карта с подписями;
  - `OssMapController` при ошибке/таймауте загрузки URL-стиля автоматически переключается на `fallbackStyleJson` (растровый OSM в цветах темы), поэтому карта не остаётся пустой в офлайне;
  - для `CITY` при наличии `MAPTILER_API_KEY` используется MapTiler Streets v2, иначе OSM raster;
  - `RETRO`/`NEON`/`PAPER`/`SCHEMA` всегда используют локальный raster-стиль OSM с фильтрами;
  - атрибуция в `OssAttributionPill` зависит от темы: `© OpenStreetMap contributors` или `© OpenStreetMap contributors · OpenFreeMap`.
- **Виджет мини-карты** читает `map_style` из `mapsd3_prefs` и применяет ту же тему (светлая, тёмная, ретро, неон, пергамент) к мини-карте; при смене темы в приложении виджет обновляется.
- **Превью**: `PreviewMapRetro`, `PreviewMapNeon`, `PreviewMapNightBerry` (тёмная) и `PreviewMapThemes` (витрина выбора тем).

## Источники и ограничения

- OSM raster: `https://tile.openstreetmap.org/{z}/{x}/{y}.png`, атрибуция `© OpenStreetMap contributors`.
- OpenFreeMap Dark: `https://tiles.openfreemap.org/styles/dark` (проверено 30.12.2026: HTTP 200, keyless). При недоступности — fallback на локальный raster-стиль.
- MapTiler: только при заданном `MAPTILER_API_KEY`; ключ в репозиторий не входит.
- Растровые фильтры не инвертируют тайлы полностью (в MapLibre Style Spec нет `invert`), поэтому для тёмной темы основной источник — OpenFreeMap Dark, а raster-фильтр используется как аварийный fallback и для игровых скинов.
- Все новые фильтры/темы покрыты JVM-тестами (`GeoThemeTest`, `MapThemeTest`); визуальная проверка — через `@Preview` и на устройстве.
