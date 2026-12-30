import Foundation
import SwiftUI

// MARK: - Идентификаторы и режимы темы

/// Шесть фирменных тем «Спутника». Raw value совпадает с `id` в `DesignTokens.json`.
public enum ThemeId: String, CaseIterable, Codable, Hashable, Sendable, Identifiable {
    case emerald
    case lavender
    case sunset
    case ocean
    case mint
    case berry

    public var id: String { rawValue }
}

/// Уровень контраста. Raw value — индекс для UserDefaults (как `ContrastLevel.value` в Android),
/// `key` — ключ в `DesignTokens.json`.
public enum ContrastLevel: Int, CaseIterable, Codable, Hashable, Sendable, Identifiable {
    case standard = 0
    case medium = 1
    case high = 2

    public var id: Int { rawValue }

    /// Ключ схемы в `DesignTokens.json`: `standard` / `medium` / `high`.
    public var key: String {
        switch self {
        case .standard: return "standard"
        case .medium: return "medium"
        case .high: return "high"
        }
    }

    public var title: String {
        switch self {
        case .standard: return "Стандартный"
        case .medium: return "Средний"
        case .high: return "Высокий"
        }
    }

    public var hint: String {
        switch self {
        case .standard: return "Выразительный баланс"
        case .medium: return "Контраст не ниже 3:1"
        case .high: return "Контраст не ниже 7:1"
        }
    }
}

/// Режим оформления: как в системе, всегда светлый или всегда тёмный.
public enum ThemeMode: String, CaseIterable, Codable, Hashable, Sendable, Identifiable {
    case system
    case light
    case dark

    public var id: String { rawValue }

    public var title: String {
        switch self {
        case .system: return "Авто"
        case .light: return "Светлая"
        case .dark: return "Тёмная"
        }
    }

    /// Итоговая «тёмность» с учётом системной настройки.
    public func isDark(systemIsDark: Bool) -> Bool {
        switch self {
        case .system: return systemIsDark
        case .light: return false
        case .dark: return true
        }
    }
}

public extension ThemeMode {
    /// Значение для SwiftUI-модификатора `.preferredColorScheme(_:)`.
    var preferredColorScheme: ColorScheme? {
        switch self {
        case .system: return nil
        case .light: return .light
        case .dark: return .dark
        }
    }
}

// MARK: - Роли Material 3

/// 48 цветовых ролей Material 3 из `DesignTokens.json` (порядок совпадает с `tokens.roles`).
public enum ThemeRole: String, CaseIterable, Codable, Hashable, Sendable {
    case primary
    case onPrimary
    case primaryContainer
    case onPrimaryContainer
    case inversePrimary

    case secondary
    case onSecondary
    case secondaryContainer
    case onSecondaryContainer

    case tertiary
    case onTertiary
    case tertiaryContainer
    case onTertiaryContainer

    case background
    case onBackground
    case surface
    case onSurface
    case surfaceVariant
    case onSurfaceVariant
    case surfaceTint

    case inverseSurface
    case inverseOnSurface

    case error
    case onError
    case errorContainer
    case onErrorContainer

    case outline
    case outlineVariant
    case scrim

    case surfaceBright
    case surfaceContainer
    case surfaceContainerHigh
    case surfaceContainerHighest
    case surfaceContainerLow
    case surfaceContainerLowest
    case surfaceDim

    case primaryFixed
    case primaryFixedDim
    case onPrimaryFixed
    case onPrimaryFixedVariant

    case secondaryFixed
    case secondaryFixedDim
    case onSecondaryFixed
    case onSecondaryFixedVariant

    case tertiaryFixed
    case tertiaryFixedDim
    case onTertiaryFixed
    case onTertiaryFixedVariant
}

// MARK: - HEX → RGB / SwiftUI Color

/// Цвет в sRGB с компонентами 0...1. Чистая value-модель для разбора HEX,
/// смешивания (как `lerp` в Android `MapStyle.kt`) и расчёта контраста.
public struct RGB: Hashable, Sendable {
    public var red: Double
    public var green: Double
    public var blue: Double
    public var alpha: Double

    public init(red: Double, green: Double, blue: Double, alpha: Double = 1.0) {
        self.red = red
        self.green = green
        self.blue = blue
        self.alpha = alpha
    }

    /// Разбирает `#RRGGBB` или `RRGGBB` (регистр не важен). Для некорректной строки возвращает `nil`.
    public init?(hex: String) {
        var raw = hex.trimmingCharacters(in: .whitespacesAndNewlines)
        if raw.hasPrefix("#") {
            raw.removeFirst()
        }
        guard raw.count == 6,
              raw.allSatisfy({ $0.isHexDigit }),
              let value = UInt32(raw, radix: 16) else {
            return nil
        }
        self.init(
            red: Double((value >> 16) & 0xFF) / 255.0,
            green: Double((value >> 8) & 0xFF) / 255.0,
            blue: Double(value & 0xFF) / 255.0,
            alpha: 1.0
        )
    }

    public static let black = RGB(red: 0, green: 0, blue: 0)
    public static let white = RGB(red: 1, green: 1, blue: 1)
    /// Почти чёрный цвет текста «Спутника» (как `onSurface` светлой темы).
    public static let darkText = RGB(hex: "#101418") ?? .black

    /// SwiftUI-цвет в пространстве sRGB.
    public var color: Color {
        Color(.sRGB, red: red, green: green, blue: blue, opacity: alpha)
    }

    /// Линейное смешивание: `fraction = 0` — текущий цвет, `fraction = 1` — `other`.
    public func mixed(with other: RGB, fraction: Double) -> RGB {
        let t = min(max(fraction, 0.0), 1.0)
        return RGB(
            red: red + (other.red - red) * t,
            green: green + (other.green - green) * t,
            blue: blue + (other.blue - blue) * t,
            alpha: alpha + (other.alpha - alpha) * t
        )
    }

    /// Относительная яркость по WCAG 2.1: 0 — чёрный, 1 — белый.
    public var relativeLuminance: Double {
        func linear(_ channel: Double) -> Double {
            channel <= 0.04045 ? channel / 12.92 : pow((channel + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * linear(red) + 0.7152 * linear(green) + 0.0722 * linear(blue)
    }

    /// Подбирает цвет текста (белый или почти чёрный) с максимальным контрастом по WCAG.
    public var readableForeground: RGB {
        let luminance = relativeLuminance
        let whiteContrast = 1.05 / (luminance + 0.05)
        let darkContrast = (luminance + 0.05) / (RGB.darkText.relativeLuminance + 0.05)
        return whiteContrast >= darkContrast ? .white : .darkText
    }
}

public extension Color {
    /// Создаёт цвет из `#RRGGBB` / `RRGGBB`.
    /// Для некорректной строки возвращает `.clear` и фиксирует ошибку в DEBUG-сборке.
    init(hex: String) {
        if let rgb = RGB(hex: hex) {
            self = rgb.color
        } else {
            assertionFailure("Некорректный HEX-цвет: \(hex)")
            self = .clear
        }
    }
}

public extension ThemeScheme {
    /// Роль как `RGB` (для смешивания и расчёта контраста). При отсутствии роли — чёрный + assertion.
    func rgb(_ role: ThemeRole) -> RGB {
        guard let hex = roles[role.rawValue], let rgb = RGB(hex: hex) else {
            assertionFailure("В схеме отсутствует или некорректна роль \(role.rawValue)")
            return .black
        }
        return rgb
    }

    /// Роль как SwiftUI `Color`.
    func color(_ role: ThemeRole) -> Color {
        rgb(role).color
    }
}

/// Типизированный доступ к 48 ролям текущей схемы (аналог `MaterialTheme.colorScheme`).
public struct SputnikColors: Hashable, Sendable {
    public let scheme: ThemeScheme

    public init(scheme: ThemeScheme) {
        self.scheme = scheme
    }

    public subscript(role: ThemeRole) -> Color {
        scheme.color(role)
    }

    // Primary
    public var primary: Color { scheme.color(.primary) }
    public var onPrimary: Color { scheme.color(.onPrimary) }
    public var primaryContainer: Color { scheme.color(.primaryContainer) }
    public var onPrimaryContainer: Color { scheme.color(.onPrimaryContainer) }
    public var inversePrimary: Color { scheme.color(.inversePrimary) }

    // Secondary
    public var secondary: Color { scheme.color(.secondary) }
    public var onSecondary: Color { scheme.color(.onSecondary) }
    public var secondaryContainer: Color { scheme.color(.secondaryContainer) }
    public var onSecondaryContainer: Color { scheme.color(.onSecondaryContainer) }

    // Tertiary
    public var tertiary: Color { scheme.color(.tertiary) }
    public var onTertiary: Color { scheme.color(.onTertiary) }
    public var tertiaryContainer: Color { scheme.color(.tertiaryContainer) }
    public var onTertiaryContainer: Color { scheme.color(.onTertiaryContainer) }

    // Background / Surface
    public var background: Color { scheme.color(.background) }
    public var onBackground: Color { scheme.color(.onBackground) }
    public var surface: Color { scheme.color(.surface) }
    public var onSurface: Color { scheme.color(.onSurface) }
    public var surfaceVariant: Color { scheme.color(.surfaceVariant) }
    public var onSurfaceVariant: Color { scheme.color(.onSurfaceVariant) }
    public var surfaceTint: Color { scheme.color(.surfaceTint) }
    public var inverseSurface: Color { scheme.color(.inverseSurface) }
    public var inverseOnSurface: Color { scheme.color(.inverseOnSurface) }

    // Error
    public var error: Color { scheme.color(.error) }
    public var onError: Color { scheme.color(.onError) }
    public var errorContainer: Color { scheme.color(.errorContainer) }
    public var onErrorContainer: Color { scheme.color(.onErrorContainer) }

    // Outline / Scrim
    public var outline: Color { scheme.color(.outline) }
    public var outlineVariant: Color { scheme.color(.outlineVariant) }
    public var scrim: Color { scheme.color(.scrim) }

    // Surface containers
    public var surfaceBright: Color { scheme.color(.surfaceBright) }
    public var surfaceContainer: Color { scheme.color(.surfaceContainer) }
    public var surfaceContainerHigh: Color { scheme.color(.surfaceContainerHigh) }
    public var surfaceContainerHighest: Color { scheme.color(.surfaceContainerHighest) }
    public var surfaceContainerLow: Color { scheme.color(.surfaceContainerLow) }
    public var surfaceContainerLowest: Color { scheme.color(.surfaceContainerLowest) }
    public var surfaceDim: Color { scheme.color(.surfaceDim) }

    // Fixed accents
    public var primaryFixed: Color { scheme.color(.primaryFixed) }
    public var primaryFixedDim: Color { scheme.color(.primaryFixedDim) }
    public var onPrimaryFixed: Color { scheme.color(.onPrimaryFixed) }
    public var onPrimaryFixedVariant: Color { scheme.color(.onPrimaryFixedVariant) }

    public var secondaryFixed: Color { scheme.color(.secondaryFixed) }
    public var secondaryFixedDim: Color { scheme.color(.secondaryFixedDim) }
    public var onSecondaryFixed: Color { scheme.color(.onSecondaryFixed) }
    public var onSecondaryFixedVariant: Color { scheme.color(.onSecondaryFixedVariant) }

    public var tertiaryFixed: Color { scheme.color(.tertiaryFixed) }
    public var tertiaryFixedDim: Color { scheme.color(.tertiaryFixedDim) }
    public var onTertiaryFixed: Color { scheme.color(.onTertiaryFixed) }
    public var onTertiaryFixedVariant: Color { scheme.color(.onTertiaryFixedVariant) }
}

// MARK: - Разрешённая тема и каталог

/// Полностью разрешённая тема: тема × контраст × светло/тёмно.
public struct ResolvedTheme: Hashable, Sendable {
    public let id: ThemeId
    public let preset: ThemePreset
    public let contrast: ContrastLevel
    public let isDark: Bool
    public let scheme: ThemeScheme
    public let colors: SputnikColors

    public init(id: ThemeId, preset: ThemePreset, contrast: ContrastLevel, isDark: Bool) {
        let scheme = preset.schemes[contrast][isDark]
        self.id = id
        self.preset = preset
        self.contrast = contrast
        self.isDark = isDark
        self.scheme = scheme
        self.colors = SputnikColors(scheme: scheme)
    }
}

private struct SputnikThemeKey: EnvironmentKey {
    static let defaultValue: ResolvedTheme = ThemeCatalog.bundled.resolve(
        id: .emerald,
        contrast: .standard,
        isDark: false
    )
}

public extension EnvironmentValues {
    /// Текущая разрешённая тема. Устанавливается в `RootView` и читается экранами через `@Environment(\.sputnikTheme)`.
    var sputnikTheme: ResolvedTheme {
        get { self[SputnikThemeKey.self] }
        set { self[SputnikThemeKey.self] = newValue }
    }
}

/// Каталог тем, загруженный из `DesignTokens.json`.
public struct ThemeCatalog: Sendable {
    public let tokens: ThemeTokens

    public init(tokens: ThemeTokens) {
        precondition(!tokens.themes.isEmpty, "DesignTokens.json не содержит ни одной темы")
        self.tokens = tokens
    }

    public init(data: Data) throws {
        let tokens = try JSONDecoder().decode(ThemeTokens.self, from: data)
        self.init(tokens: tokens)
    }

    public var presets: [ThemePreset] { tokens.themes }

    /// Пресет по типизированному id (с откатом на первую тему, если данных нет).
    public func preset(for id: ThemeId) -> ThemePreset {
        tokens.themes.first { $0.id == id.rawValue } ?? tokens.themes[0]
    }

    /// Схема ролей для темы, контраста и режима.
    public func scheme(for id: ThemeId, contrast: ContrastLevel, isDark: Bool) -> ThemeScheme {
        preset(for: id).schemes[contrast][isDark]
    }

    /// Разрешает тему в `ResolvedTheme` (с готовым `SputnikColors`).
    public func resolve(id: ThemeId, contrast: ContrastLevel, isDark: Bool) -> ResolvedTheme {
        ResolvedTheme(id: id, preset: preset(for: id), contrast: contrast, isDark: isDark)
    }

    /// Каталог из ресурсов пакета (`Resources/DesignTokens.json`).
    public static let bundled: ThemeCatalog = {
        do {
            let tokens = try BundledResource.decode(ThemeTokens.self, from: "DesignTokens")
            return ThemeCatalog(tokens: tokens)
        } catch {
            fatalError("Не удалось загрузить DesignTokens.json из ресурсов SputnikKit: \(error)")
        }
    }()
}

// MARK: - Цвета моделей (HEX из JSON → SwiftUI Color)

public extension MetroLine {
    var tint: Color { Color(hex: color) }
    var onTint: Color { Color(hex: textColor) }
}

public extension MetroLineSummary {
    var tint: Color { Color(hex: color) }
}

public extension TransitRoute {
    var tint: Color { Color(hex: color) }
    /// Читаемый цвет текста для плашки маршрута (белый или почти чёрный).
    var onTint: Color { (RGB(hex: color)?.readableForeground ?? .white).color }
}

public extension TransitStop {
    /// Цвет остановки на карте — по первому виду транспорта.
    var tint: Color {
        guard let first = modes.first else { return Color(hex: "#4F6BED") }
        switch first {
        case .tram: return Color(hex: "#E5484D")
        case .trolleybus: return Color(hex: "#F4B400")
        case .electricBus: return Color(hex: "#2E9B62")
        case .metro: return Color(hex: "#E42320")
        case .mcc: return Color(hex: "#E5484D")
        case .bus: return Color(hex: "#4F6BED")
        }
    }
}

public extension LiveVehicle {
    var tint: Color { Color(hex: color) }
    var onTint: Color { (RGB(hex: color)?.readableForeground ?? .white).color }
}

public extension StopArrival {
    var tint: Color { Color(hex: color) }
    var onTint: Color { (RGB(hex: color)?.readableForeground ?? .white).color }
}

public extension PlaceCategory {
    /// Цвет маркера категории на карте (не зависит от темы, как POI-цвета в картах).
    var tint: Color {
        switch self {
        case .attraction: return Color(hex: "#E4572E")
        case .metro: return Color(hex: "#E42320")
        case .museum: return Color(hex: "#8E5BD9")
        case .cafe: return Color(hex: "#C97B2A")
        case .park: return Color(hex: "#2E9B62")
        case .shop: return Color(hex: "#C2478F")
        case .station: return Color(hex: "#4A6FA5")
        case .pharmacy: return Color(hex: "#1E9E8A")
        }
    }
}

// MARK: - Форма (M3 Expressive corner scale)

/// Шкала скруглений M3 Expressive: 8 / 12 / 20 / 28 / 36 pt (как `SputnikShapes` в Android).
public enum SputnikShape: CGFloat, CaseIterable, Sendable {
    case extraSmall = 8
    case small = 12
    case medium = 20
    case large = 28
    case extraLarge = 36

    /// Радиус скругления в пунктах.
    public var cornerRadius: CGFloat { rawValue }

    /// Готовый прямоугольник со скруглением и непрерывной кривизной (continuous).
    public var roundedRectangle: RoundedRectangle {
        RoundedRectangle(cornerRadius: rawValue, style: .continuous)
    }
}

// MARK: - Типографика (Display / Headline / Title / Body / Label + Emphasized)

/// Токен типографической шкалы M3: размер, обычный вес и вес emphasized-варианта.
public struct SputnikTypeStyle {
    public let size: CGFloat
    public let weight: Font.Weight
    public let emphasizedWeight: Font.Weight

    public init(size: CGFloat, weight: Font.Weight, emphasizedWeight: Font.Weight) {
        self.size = size
        self.weight = weight
        self.emphasizedWeight = emphasizedWeight
    }

    /// Обычное начертание.
    public var font: Font {
        .system(size: size, weight: weight)
    }

    /// Emphasized-начертание M3 Expressive: тот же размер, более жирный вес.
    public var emphasizedFont: Font {
        .system(size: size, weight: emphasizedWeight)
    }
}

/// Размеры типографики M3 (базовая шкала 2024) и emphasised-веса.
///
/// Пример: `.font(SputnikTypography.titleLarge.emphasizedFont)` или `.sputnikFont(.titleLarge, emphasized: true)`.
public enum SputnikTypography {
    // Display
    public static let displayLarge = SputnikTypeStyle(size: 57, weight: .regular, emphasizedWeight: .bold)
    public static let displayMedium = SputnikTypeStyle(size: 45, weight: .regular, emphasizedWeight: .bold)
    public static let displaySmall = SputnikTypeStyle(size: 36, weight: .regular, emphasizedWeight: .bold)

    // Headline
    public static let headlineLarge = SputnikTypeStyle(size: 32, weight: .regular, emphasizedWeight: .bold)
    public static let headlineMedium = SputnikTypeStyle(size: 28, weight: .regular, emphasizedWeight: .bold)
    public static let headlineSmall = SputnikTypeStyle(size: 24, weight: .regular, emphasizedWeight: .bold)

    // Title
    public static let titleLarge = SputnikTypeStyle(size: 22, weight: .regular, emphasizedWeight: .bold)
    public static let titleMedium = SputnikTypeStyle(size: 16, weight: .medium, emphasizedWeight: .semibold)
    public static let titleSmall = SputnikTypeStyle(size: 14, weight: .medium, emphasizedWeight: .semibold)

    // Body
    public static let bodyLarge = SputnikTypeStyle(size: 16, weight: .regular, emphasizedWeight: .medium)
    public static let bodyMedium = SputnikTypeStyle(size: 14, weight: .regular, emphasizedWeight: .medium)
    public static let bodySmall = SputnikTypeStyle(size: 12, weight: .regular, emphasizedWeight: .medium)

    // Label
    public static let labelLarge = SputnikTypeStyle(size: 14, weight: .medium, emphasizedWeight: .bold)
    public static let labelMedium = SputnikTypeStyle(size: 12, weight: .medium, emphasizedWeight: .bold)
    public static let labelSmall = SputnikTypeStyle(size: 11, weight: .medium, emphasizedWeight: .bold)
}

public extension View {
    /// Применяет шрифт из шкалы `SputnikTypography` (обычный или emphasized).
    func sputnikFont(_ style: SputnikTypeStyle, emphasized: Bool = false) -> some View {
        font(emphasized ? style.emphasizedFont : style.font)
    }
}
