# Перенос «Спутника» на iOS

## Заготовка iOS-приложения (`ios/`)

В `ios/` лежит некопиляемая на Windows основа SwiftUI-приложения (Swift Package `ios/SputnikMaps`, iOS 17+):
библиотека `SputnikKit` (модели данных, порт `LiveTransit.kt` → `LiveFeed.swift`, темы из `DesignTokens.json`,
`AppState`, каркас `RootView` и экраны-заглушки) и демо-таргет `SputnikMapsApp`.

- **Подробности, быстрый старт в Xcode, таблица соответствия Android ↔ SwiftUI и планы** — в [`ios/README.md`](../ios/README.md).
- **Данные** — в `ios/Resources/*.json` (экспорт `./gradlew :core:exportIosData`); копии для SwiftPM синхронизируются
  командой `node ios/scripts/sync-resources.mjs`.
- **Проверка без Xcode** — `node ios/scripts/check-ios.mjs` (схемы JSON, копии ресурсов, соответствие Codable-моделей
  и enum'ов, баланс скобок). Компиляция и запуск в Xcode ещё не выполнялись.
- **Готово:** модели, детерминированный живой фид, 6 тем × 3 контраста × light/dark, `AppState` с `UserDefaults`
  и секундным тикером, `TabView` с 4 вкладками, лист настроек, Canvas-карта города, табло остановок, список линий метро.
- **Осталось:** полный UI карты (жесты, поиск, стили), Canvas-схема метро, навигатор по дорогам, геолокация,
  фоновые обновления, замена офлайн-фида на реальный API, CI на macOS.
