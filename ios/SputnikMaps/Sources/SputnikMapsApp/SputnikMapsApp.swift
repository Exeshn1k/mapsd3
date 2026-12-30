import SputnikKit
import SwiftUI

/// Демо-приложение для запуска каркаса прямо из `Package.swift`.
///
/// В «боевом» Xcode-проекте создайте iOS App таргет (например, `SputnikMaps`) и подключите
/// локальный пакет `ios/SputnikMaps` (продукт `SputnikKit`), а затем используйте `RootView()`
/// в `WindowGroup` — как здесь.
@main
@MainActor
struct SputnikDemoApp: App {
    var body: some Scene {
        WindowGroup {
            RootView()
        }
    }
}
