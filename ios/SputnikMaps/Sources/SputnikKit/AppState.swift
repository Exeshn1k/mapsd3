import Combine
import Foundation
import SwiftUI

// MARK: - Вкладки

/// Четыре основные вкладки приложения (как `AppTab` в Android).
///
/// Объявлен на верхнем уровне файла, а не внутри `AppState`: вложенные в `@MainActor`-тип
/// типы наследуют изоляцию актора, что мешает неизолированным протоколам вроде `Identifiable`.
public enum AppTab: String, CaseIterable, Hashable, Sendable, Identifiable {
    case map
    case route
    case transit
    case metro

    public var id: String { rawValue }

    public var title: String {
        switch self {
        case .map: return "Карта"
        case .route: return "Маршрут"
        case .transit: return "Транспорт"
        case .metro: return "Метро"
        }
    }

    /// SF Symbol для вкладки.
    public var systemImage: String {
        switch self {
        case .map: return "map.fill"
        case .route: return "arrow.triangle.turn.up.right.diamond.fill"
        case .transit: return "bus.fill"
        case .metro: return "tram.fill"
        }
    }
}

/// Ключи `UserDefaults` (совпадают с Android `AppViewModel`).
private enum AppStateKeys {
    static let themeId = "theme_id"
    static let themeMode = "theme_mode"
    static let contrast = "contrast"
    static let dynamicColor = "dynamic_color"
    static let favoritePlaces = "favorite_places"
    static let favoriteStops = "favorite_stops"
    static let favoriteRoutes = "favorite_routes"
}

/// Единый источник состояния приложения: вкладки, оформление, живой фид и избранное.
///
/// Аналог Android `AppViewModel` + `PreferencesStore`: настройки сохраняются в `UserDefaults`
/// под теми же ключами, что и в Android (`theme_id`, `theme_mode`, `contrast`, `dynamic_color`,
/// `favorite_places`, `favorite_stops`, `favorite_routes`).
///
/// Живой фид обновляется таймером раз в секунду (`startLiveFeed()`): `now` и `vehicles`
/// пересчитываются из `LiveFeed`. Альтернатива для будущих экранов — `TimelineView(.periodic(from:by: 1))`,
/// который сам передаёт дату в `LiveFeed.stopArrivals(stopId:epochSeconds:minuteOfDay:in:)`.
@MainActor
public final class AppState: ObservableObject {

    // MARK: - Опубликованное состояние

    @Published public var selectedTab: AppTab = .map
    @Published public var isSettingsPresented = false

    @Published public var themeId: ThemeId {
        didSet { defaults.set(themeId.rawValue, forKey: AppStateKeys.themeId) }
    }

    @Published public var themeMode: ThemeMode {
        didSet { defaults.set(themeMode.rawValue, forKey: AppStateKeys.themeMode) }
    }

    @Published public var contrast: ContrastLevel {
        didSet { defaults.set(contrast.rawValue, forKey: AppStateKeys.contrast) }
    }

    /// Аналог Material You. На iOS системного «цвета обоев» для приложений нет, поэтому
    /// флаг переключает tint элементов управления на системный акцент (`Color.accentColor`),
    /// а цветовые роли темы остаются из `DesignTokens.json`.
    @Published public var dynamicColor: Bool {
        didSet { defaults.set(dynamicColor, forKey: AppStateKeys.dynamicColor) }
    }

    @Published public private(set) var favoritePlaces: Set<String>
    @Published public private(set) var favoriteStops: Set<String>
    @Published public private(set) var favoriteRoutes: Set<String>

    /// Момент последнего тика живого фида.
    @Published public private(set) var now: Date
    /// Позиции всех машин, пересчитанные на последнем тике.
    @Published public private(set) var vehicles: [LiveVehicle]

    // MARK: - Неизменяемые зависимости

    /// Офлайн-данные: метро, транспорт, карта.
    public let data: AppData
    /// Каталог тем из `DesignTokens.json`.
    public let themeCatalog: ThemeCatalog

    private let defaults: UserDefaults
    private let dateProvider: () -> Date
    private var ticker: Timer?

    // MARK: - Инициализация

    public init(
        data: AppData = .bundled,
        themeCatalog: ThemeCatalog = .bundled,
        defaults: UserDefaults = .standard,
        dateProvider: @escaping () -> Date = Date.init
    ) {
        self.data = data
        self.themeCatalog = themeCatalog
        self.defaults = defaults
        self.dateProvider = dateProvider

        let storedTheme = defaults.string(forKey: AppStateKeys.themeId).flatMap(ThemeId.init(rawValue:)) ?? .emerald
        let storedMode = defaults.string(forKey: AppStateKeys.themeMode).flatMap(ThemeMode.init(rawValue:)) ?? .system
        let storedContrast = ContrastLevel(rawValue: defaults.integer(forKey: AppStateKeys.contrast)) ?? .standard
        let storedDynamicColor = defaults.bool(forKey: AppStateKeys.dynamicColor)

        self.themeId = storedTheme
        self.themeMode = storedMode
        self.contrast = storedContrast
        self.dynamicColor = storedDynamicColor

        self.favoritePlaces = Set(defaults.stringArray(forKey: AppStateKeys.favoritePlaces) ?? [])
        self.favoriteStops = Set(defaults.stringArray(forKey: AppStateKeys.favoriteStops) ?? [])
        self.favoriteRoutes = Set(defaults.stringArray(forKey: AppStateKeys.favoriteRoutes) ?? [])

        let initialDate = dateProvider()
        self.now = initialDate
        self.vehicles = LiveFeed.vehicles(epochSeconds: initialDate.timeIntervalSince1970, in: data.transit)
    }

    // MARK: - Тема

    /// Разрешает текущие настройки в конкретную схему с учётом системной темы.
    public func resolvedTheme(systemIsDark: Bool) -> ResolvedTheme {
        let isDark = themeMode.isDark(systemIsDark: systemIsDark)
        return themeCatalog.resolve(id: themeId, contrast: contrast, isDark: isDark)
    }

    /// Предпросмотр произвольной темы с текущим контрастом и указанной «тёмностью».
    public func previewTheme(for id: ThemeId, isDark: Bool) -> ResolvedTheme {
        themeCatalog.resolve(id: id, contrast: contrast, isDark: isDark)
    }

    /// Сброс оформления к значениям по умолчанию (как `resetAppearance()` в Android).
    public func resetAppearance() {
        themeId = .emerald
        themeMode = .system
        contrast = .standard
        dynamicColor = false
    }

    // MARK: - Избранное

    public func isFavoritePlace(_ id: String) -> Bool {
        favoritePlaces.contains(id)
    }

    public func isFavoriteStop(_ id: String) -> Bool {
        favoriteStops.contains(id)
    }

    public func isFavoriteRoute(_ id: String) -> Bool {
        favoriteRoutes.contains(id)
    }

    public func toggleFavoritePlace(_ id: String) {
        favoritePlaces = favoritePlaces.toggling(id)
        persistFavorites()
    }

    public func toggleFavoriteStop(_ id: String) {
        favoriteStops = favoriteStops.toggling(id)
        persistFavorites()
    }

    public func toggleFavoriteRoute(_ id: String) {
        favoriteRoutes = favoriteRoutes.toggling(id)
        persistFavorites()
    }

    private func persistFavorites() {
        defaults.set(favoritePlaces.sorted(), forKey: AppStateKeys.favoritePlaces)
        defaults.set(favoriteStops.sorted(), forKey: AppStateKeys.favoriteStops)
        defaults.set(favoriteRoutes.sorted(), forKey: AppStateKeys.favoriteRoutes)
    }

    // MARK: - Живой фид

    /// Запускает секундный тикер (повторный вызов безопасен).
    public func startLiveFeed(interval: TimeInterval = 1.0) {
        guard ticker == nil else { return }
        tick()

        let timer = Timer(timeInterval: interval, repeats: true) { [weak self] _ in
            Task { @MainActor in
                self?.tick()
            }
        }
        RunLoop.main.add(timer, forMode: .common)
        ticker = timer
    }

    /// Останавливает тикер (например, при уходе корневого экрана).
    public func stopLiveFeed() {
        ticker?.invalidate()
        ticker = nil
    }

    /// Один шаг живого фида: обновляет `now` и пересчитывает машины.
    public func tick() {
        let date = dateProvider()
        now = date
        vehicles = LiveFeed.vehicles(epochSeconds: date.timeIntervalSince1970, in: data.transit)
    }

    /// Минуты от начала суток для текущего `now` (для `clockTime` на табло).
    public var minuteOfDay: Int {
        Self.minuteOfDay(for: now)
    }

    /// Минуты от начала суток для произвольной даты.
    public static func minuteOfDay(for date: Date, calendar: Calendar = .current) -> Int {
        let components = calendar.dateComponents([.hour, .minute], from: date)
        return (components.hour ?? 0) * 60 + (components.minute ?? 0)
    }

    /// Онлайн-табло остановки на момент `now` (или на переданную дату).
    public func arrivals(forStop stopId: String, at date: Date? = nil, limit: Int = 12) -> [StopArrival] {
        let moment = date ?? now
        return LiveFeed.stopArrivals(
            stopId: stopId,
            epochSeconds: moment.timeIntervalSince1970,
            minuteOfDay: Self.minuteOfDay(for: moment),
            limit: limit,
            in: data.transit
        )
    }

    /// Машины конкретного маршрута на последнем тике.
    public func vehicles(forRoute routeId: String) -> [LiveVehicle] {
        vehicles.filter { $0.routeId == routeId }
    }
}

private extension Set {
    func toggling(_ element: Element) -> Set<Element> {
        var copy = self
        if copy.contains(element) {
            copy.remove(element)
        } else {
            copy.insert(element)
        }
        return copy
    }
}
