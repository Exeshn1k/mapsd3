import MapsD3Kit
import SwiftUI

/// Демо-приложение для запуска каркаса прямо из `Package.swift`.
///
/// В «боевом» Xcode-проекте создайте iOS App таргет (например, `MapsD3`) и подключите
/// локальный пакет `ios/MapsD3` (продукт `MapsD3Kit`), а затем используйте `RootView()`
/// в `WindowGroup` — как здесь.
@main
@MainActor
struct mapsd3DemoApp: App {
    var body: some Scene {
        WindowGroup {
            RootView()
        }
    }
}
