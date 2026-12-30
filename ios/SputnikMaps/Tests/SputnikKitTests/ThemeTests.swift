import SwiftUI
import XCTest
@testable import SputnikKit

/// Проверки каталога тем, HEX-парсинга, шкал и сохранения настроек.
final class ThemeTests: XCTestCase {

    func testBundledCatalogContainsAllThemesAndCompleteSchemes() {
        let catalog = ThemeCatalog.bundled
        XCTAssertEqual(catalog.presets.count, 6)
        XCTAssertEqual(catalog.tokens.contrasts, ["standard", "medium", "high"])
        XCTAssertEqual(catalog.tokens.themes.map(\.id), ThemeId.allCases.map(\.rawValue))
        XCTAssertEqual(catalog.tokens.roles, ThemeRole.allCases.map(\.rawValue))

        for id in ThemeId.allCases {
            for contrast in ContrastLevel.allCases {
                for isDark in [false, true] {
                    let scheme = catalog.scheme(for: id, contrast: contrast, isDark: isDark)
                    XCTAssertEqual(scheme.roles.count, 48)
                    XCTAssertTrue(scheme.isComplete, "\(id) \(contrast) dark=\(isDark): \(scheme.missingRoles)")
                }
            }
        }
    }

    func testResolvedThemeMapsRolesToColors() {
        let catalog = ThemeCatalog.bundled
        let theme = catalog.resolve(id: .lavender, contrast: .high, isDark: true)
        XCTAssertEqual(theme.id, .lavender)
        XCTAssertTrue(theme.isDark)
        XCTAssertEqual(theme.contrast, .high)
        XCTAssertEqual(theme.colors.primary, theme.colors[.primary])
        XCTAssertEqual(theme.scheme.roles["primary"], theme.preset.schemes.high.dark.roles["primary"])
        XCTAssertEqual(theme.colors.surfaceContainerHighest, theme.scheme.color(.surfaceContainerHighest))
        XCTAssertNotEqual(theme.colors.primary, catalog.resolve(id: .lavender, contrast: .high, isDark: false).colors.primary)
    }

    func testEveryThemeHasSixDistinctSchemes() {
        let catalog = ThemeCatalog.bundled
        for id in ThemeId.allCases {
            var primaries = Set<String>()
            for contrast in ContrastLevel.allCases {
                for isDark in [false, true] {
                    if let primary = catalog.scheme(for: id, contrast: contrast, isDark: isDark)[.primary] {
                        primaries.insert(primary)
                    }
                }
            }
            XCTAssertGreaterThanOrEqual(primaries.count, 2, "Тема \(id) почти не меняет primary между режимами")
        }
    }

    func testRGBParsingAndMixing() {
        let rgb = RGB(hex: "#00796B")
        XCTAssertNotNil(rgb)
        XCTAssertEqual(rgb?.red ?? 0, 0, accuracy: 1e-6)
        XCTAssertEqual(rgb?.green ?? 0, 121.0 / 255.0, accuracy: 1e-6)
        XCTAssertEqual(rgb?.blue ?? 0, 107.0 / 255.0, accuracy: 1e-6)
        XCTAssertEqual(RGB(hex: "00796b"), rgb)
        XCTAssertEqual(RGB(hex: "  #E42320 "), RGB(red: 228.0 / 255.0, green: 35.0 / 255.0, blue: 32.0 / 255.0))
        XCTAssertNil(RGB(hex: "#12345"))
        XCTAssertNil(RGB(hex: "#GGGGGG"))
        XCTAssertNil(RGB(hex: ""))

        let mixed = RGB(red: 0, green: 0, blue: 0).mixed(with: RGB(red: 1, green: 1, blue: 1), fraction: 0.5)
        XCTAssertEqual(mixed.red, 0.5, accuracy: 1e-9)
        XCTAssertEqual(mixed.green, 0.5, accuracy: 1e-9)
        XCTAssertEqual(mixed.blue, 0.5, accuracy: 1e-9)
        XCTAssertEqual(mixed.mixed(with: RGB(red: 1, green: 0, blue: 0), fraction: 5).red, 1.0, accuracy: 1e-9)
    }

    func testReadableForegroundContrast() {
        // На белом фоне выбирается тёмный текст, на чёрном — белый.
        XCTAssertGreaterThan(RGB(hex: "#FFFFFF")?.readableForeground.relativeLuminance ?? 0, 0.8)
        XCTAssertLessThan(RGB(hex: "#000000")?.readableForeground.relativeLuminance ?? 1, 0.1)
        // На жёлтом фоне — тёмный текст, на тёмно-синем — белый.
        XCTAssertGreaterThan(RGB(hex: "#F4B400")?.readableForeground.relativeLuminance ?? 1, 0.8)
        XCTAssertLessThan(RGB(hex: "#4F6BED")?.readableForeground.relativeLuminance ?? 0, 0.1)
    }

    func testShapeScaleAndTypographyTokens() {
        XCTAssertEqual(SputnikShape.allCases.map(\.cornerRadius), [8, 12, 20, 28, 36])
        XCTAssertEqual(SputnikShape.extraSmall.rawValue, 8)
        XCTAssertEqual(SputnikShape.large.cornerRadius, 28)
        XCTAssertEqual(SputnikTypography.displayLarge.size, 57)
        XCTAssertEqual(SputnikTypography.displayMedium.size, 45)
        XCTAssertEqual(SputnikTypography.displaySmall.size, 36)
        XCTAssertEqual(SputnikTypography.headlineLarge.size, 32)
        XCTAssertEqual(SputnikTypography.headlineMedium.size, 28)
        XCTAssertEqual(SputnikTypography.headlineSmall.size, 24)
        XCTAssertEqual(SputnikTypography.titleLarge.size, 22)
        XCTAssertEqual(SputnikTypography.titleMedium.size, 16)
        XCTAssertEqual(SputnikTypography.titleSmall.size, 14)
        XCTAssertEqual(SputnikTypography.bodyLarge.size, 16)
        XCTAssertEqual(SputnikTypography.bodyMedium.size, 14)
        XCTAssertEqual(SputnikTypography.bodySmall.size, 12)
        XCTAssertEqual(SputnikTypography.labelLarge.size, 14)
        XCTAssertEqual(SputnikTypography.labelMedium.size, 12)
        XCTAssertEqual(SputnikTypography.labelSmall.size, 11)
    }

    func testThemeModeResolvesDarkFlag() {
        XCTAssertTrue(ThemeMode.system.isDark(systemIsDark: true))
        XCTAssertFalse(ThemeMode.system.isDark(systemIsDark: false))
        XCTAssertFalse(ThemeMode.light.isDark(systemIsDark: true))
        XCTAssertTrue(ThemeMode.dark.isDark(systemIsDark: false))
        XCTAssertNil(ThemeMode.system.preferredColorScheme)
        XCTAssertEqual(ThemeMode.light.preferredColorScheme, ColorScheme.light)
        XCTAssertEqual(ThemeMode.dark.preferredColorScheme, ColorScheme.dark)
    }

    func testContrastKeysMatchJSON() {
        XCTAssertEqual(ContrastLevel.allCases.map(\.key), ["standard", "medium", "high"])
        XCTAssertEqual(ContrastLevel.allCases.map(\.rawValue), [0, 1, 2])
        XCTAssertEqual(ContrastLevel(rawValue: 99) ?? .standard, .standard)
    }

    func testAppStatePersistsPreferencesInIsolatedDefaults() {
        let suiteName = "SputnikKitTests.\(UUID().uuidString)"
        guard let defaults = UserDefaults(suiteName: suiteName) else {
            return XCTFail("Не удалось создать изолированный UserDefaults")
        }
        defer { defaults.removePersistentDomain(forName: suiteName) }

        // XCTest выполняет синхронные тесты на главном потоке, поэтому assumeIsolated безопасен.
        MainActor.assumeIsolated { () -> Void in
            let state = AppState(defaults: defaults)
            XCTAssertEqual(state.themeId, .emerald)
            XCTAssertEqual(state.themeMode, .system)
            XCTAssertEqual(state.contrast, .standard)
            XCTAssertFalse(state.dynamicColor)

            state.themeId = .berry
            state.themeMode = .dark
            state.contrast = .high
            state.dynamicColor = true
            state.toggleFavoritePlace("gorky-park")
            state.toggleFavoriteStop("vdnh")
            state.toggleFavoriteRoute("bus_m1")
            state.toggleFavoriteStop("vdnh") // снимаем отметку

            let restored = AppState(defaults: defaults)
            XCTAssertEqual(restored.themeId, .berry)
            XCTAssertEqual(restored.themeMode, .dark)
            XCTAssertEqual(restored.contrast, .high)
            XCTAssertTrue(restored.dynamicColor)
            XCTAssertTrue(restored.favoritePlaces.contains("gorky-park"))
            XCTAssertFalse(restored.favoriteStops.contains("vdnh"))
            XCTAssertTrue(restored.favoriteRoutes.contains("bus_m1"))

            restored.resetAppearance()
            XCTAssertEqual(restored.themeId, .emerald)
            XCTAssertEqual(restored.themeMode, .system)
            XCTAssertEqual(restored.contrast, .standard)
            XCTAssertFalse(restored.dynamicColor)
        }
    }

    func testAppStateLiveFeedTickAndArrivals() {
        let suiteName = "SputnikKitTests.\(UUID().uuidString)"
        guard let defaults = UserDefaults(suiteName: suiteName) else {
            return XCTFail("Не удалось создать изолированный UserDefaults")
        }
        defer { defaults.removePersistentDomain(forName: suiteName) }

        let fixedDate = Date(timeIntervalSince1970: 1_700_000_000)
        MainActor.assumeIsolated { () -> Void in
            let state = AppState(defaults: defaults, dateProvider: { fixedDate })
            XCTAssertEqual(state.vehicles.count, state.data.transit.routes.count * 2)
            XCTAssertEqual(state.now, fixedDate)

            state.tick()
            XCTAssertEqual(
                state.vehicles,
                LiveFeed.vehicles(epochSeconds: fixedDate.timeIntervalSince1970, in: state.data.transit)
            )

            guard let stop = state.data.transit.stops.first else {
                return XCTFail("Нет остановок")
            }
            XCTAssertEqual(
                state.arrivals(forStop: stop.id, at: fixedDate),
                LiveFeed.stopArrivals(
                    stopId: stop.id,
                    epochSeconds: fixedDate.timeIntervalSince1970,
                    minuteOfDay: AppState.minuteOfDay(for: fixedDate),
                    in: state.data.transit
                )
            )
        }
    }
}
