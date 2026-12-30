import Foundation

// MARK: - Метро (metro.json)

/// Корневой документ `metro.json`: схема линий и станций московского метро.
public struct MetroData: Codable, Hashable, Sendable {
    /// Служебное описание схемы, например «offline schematic scheme».
    public let roles: String
    public let lines: [MetroLine]
    public let summaries: [MetroLineSummary]
    /// Названия пересадочных узлов (станции, объединённые переходом).
    public let interchangeNames: [String]
}

/// Линия метро вместе со станциями в порядке следования.
public struct MetroLine: Codable, Hashable, Sendable, Identifiable {
    public let id: String
    public let number: String
    public let name: String
    /// HEX-цвет линии, например `#E42320`.
    public let color: String
    /// HEX-цвет текста на плашке линии.
    public let textColor: String
    public let isCircle: Bool
    public let description: String
    public let stations: [MetroStation]
}

/// Станция метро. Координаты — в мировых единицах схемы: X 0...1000, Y 0...760.
public struct MetroStation: Codable, Hashable, Sendable, Identifiable {
    public let id: String
    public let name: String
    public let x: Double
    public let y: Double
    /// Идентификаторы всех линий, проходящих через станцию (включая пересадочные).
    public let lines: [String]
    public let isInterchange: Bool
    public let district: String
}

/// Краткая карточка линии для списков и карточек.
public struct MetroLineSummary: Codable, Hashable, Sendable, Identifiable {
    public let id: String
    public let number: String
    public let name: String
    public let color: String
    public let stationCount: Int
    public let firstTrain: String
    public let lastTrain: String
    public let intervalSeconds: Int
    public let description: String
}

public extension MetroData {
    func line(id: String) -> MetroLine? {
        lines.first { $0.id == id }
    }

    func summary(forLine id: String) -> MetroLineSummary? {
        summaries.first { $0.id == id }
    }

    /// Все станции всех линий «как есть» (156 записей: пересадочные станции входят в каждую свою линию).
    var allStations: [MetroStation] {
        lines.flatMap(\.stations)
    }

    /// Суммарное число станционных записей по линиям (в справочнике — 156).
    var totalStationCount: Int {
        lines.reduce(0) { $0 + $1.stations.count }
    }
}

// MARK: - Наземный транспорт (transit.json)

/// Вид городского транспорта. Raw value совпадает со значениями в JSON.
public enum TransitMode: String, Codable, CaseIterable, Hashable, Sendable, Identifiable {
    case bus = "BUS"
    case tram = "TRAM"
    case trolleybus = "TROLLEYBUS"
    case metro = "METRO"
    case mcc = "MCC"
    case electricBus = "ELECTRIC_BUS"

    public var id: String { rawValue }

    /// Русская подпись (как в Android `TransitData.modeLabel`).
    public var title: String {
        switch self {
        case .bus: return "Автобус"
        case .tram: return "Трамвай"
        case .trolleybus: return "Троллейбус"
        case .metro: return "Метро"
        case .mcc: return "МЦК"
        case .electricBus: return "Электробус"
        }
    }
}

/// Корневой документ `transit.json`.
public struct TransitData: Codable, Hashable, Sendable {
    public let stops: [TransitStop]
    public let routes: [TransitRoute]
}

/// Остановка на условной схеме города. Координаты: X 0...1000, Y 0...760.
public struct TransitStop: Codable, Hashable, Sendable, Identifiable {
    public let id: String
    public let name: String
    public let x: Double
    public let y: Double
    public let modes: [TransitMode]
    public let district: String
}

/// Маршрут наземного транспорта. `stops` содержит id остановок в порядке следования.
public struct TransitRoute: Codable, Hashable, Sendable, Identifiable {
    public let id: String
    public let number: String
    public let mode: TransitMode
    public let name: String
    /// HEX-цвет маршрута, например `#14B8A6`.
    public let color: String
    public let stops: [String]
    public let intervalMinutes: Int
    public let firstDeparture: String
    public let lastDeparture: String
    public let fare: Int
    public let isNight: Bool
}

public extension TransitData {
    func stop(id: String) -> TransitStop? {
        stops.first { $0.id == id }
    }

    func route(id: String) -> TransitRoute? {
        routes.first { $0.id == id }
    }

    /// Все маршруты, проходящие через остановку, в порядке справочника.
    func routes(forStop stopId: String) -> [TransitRoute] {
        routes.filter { $0.stops.contains(stopId) }
    }

    /// Виды транспорта, встречающиеся среди маршрутов, в порядке справочника.
    var availableModes: [TransitMode] {
        var result: [TransitMode] = []
        for route in routes where !result.contains(route.mode) {
            result.append(route.mode)
        }
        return result
    }
}

// MARK: - Карта города (map-data.json)

/// Точка в мировых координатах схемы (X 0...1000, Y 0...760).
///
/// В JSON точки заданы парой `[x, y]`, поэтому decoding/encoding кастомные.
public struct MapPoint: Codable, Hashable, Sendable {
    public let x: Double
    public let y: Double

    public init(x: Double, y: Double) {
        self.x = x
        self.y = y
    }

    public init(from decoder: Decoder) throws {
        var container = try decoder.unkeyedContainer()
        self.x = try container.decode(Double.self)
        self.y = try container.decode(Double.self)
    }

    public func encode(to encoder: Encoder) throws {
        var container = encoder.unkeyedContainer()
        try container.encode(x)
        try container.encode(y)
    }
}

public enum RoadKind: String, Codable, CaseIterable, Hashable, Sendable {
    case highway = "HIGHWAY"
    case arterial = "ARTERIAL"
    case street = "STREET"
    case embankment = "EMBANKMENT"
}

public enum BlockKind: String, Codable, CaseIterable, Hashable, Sendable {
    case residential = "RESIDENTIAL"
    case commercial = "COMMERCIAL"
    case industrial = "INDUSTRIAL"
    case cultural = "CULTURAL"
}

public enum PlaceCategory: String, Codable, CaseIterable, Hashable, Sendable, Identifiable {
    case attraction = "ATTRACTION"
    case metro = "METRO"
    case museum = "MUSEUM"
    case cafe = "CAFE"
    case park = "PARK"
    case shop = "SHOP"
    case station = "STATION"
    case pharmacy = "PHARMACY"

    public var id: String { rawValue }

    /// Русская подпись (как в Android `PlaceCategory.label`).
    public var title: String {
        switch self {
        case .attraction: return "Достопримечательности"
        case .metro: return "Метро"
        case .museum: return "Музеи"
        case .cafe: return "Кафе и рестораны"
        case .park: return "Парки"
        case .shop: return "Торговые центры"
        case .station: return "Вокзалы"
        case .pharmacy: return "Аптеки"
        }
    }

    /// SF Symbol для маркера и карточки места.
    public var symbolName: String {
        switch self {
        case .attraction: return "star.fill"
        case .metro: return "tram.fill"
        case .museum: return "building.columns.fill"
        case .cafe: return "cup.and.saucer.fill"
        case .park: return "leaf.fill"
        case .shop: return "bag.fill"
        case .station: return "building.2.fill"
        case .pharmacy: return "cross.case.fill"
        }
    }
}

public struct Road: Codable, Hashable, Sendable {
    public let name: String
    public let kind: RoadKind
    public let points: [MapPoint]
}

public struct WaterBody: Codable, Hashable, Sendable {
    public let name: String
    public let width: Double
    public let points: [MapPoint]
}

public struct ParkArea: Codable, Hashable, Sendable {
    public let name: String
    public let points: [MapPoint]
}

public struct BuildingBlock: Codable, Hashable, Sendable {
    public let x: Double
    public let y: Double
    public let w: Double
    public let h: Double
    public let kind: BlockKind
}

public struct Place: Codable, Hashable, Sendable, Identifiable {
    public let id: String
    public let name: String
    public let category: PlaceCategory
    public let x: Double
    public let y: Double
    public let address: String
    public let rating: Double
    public let description: String
    public let openUntil: String
}

/// Корневой документ `map-data.json`: стилизованная схема Москвы.
public struct MapData: Codable, Hashable, Sendable {
    public let width: Double
    public let height: Double
    public let roads: [Road]
    public let waterBodies: [WaterBody]
    public let parks: [ParkArea]
    public let blocks: [BuildingBlock]
    public let places: [Place]
}

public extension MapData {
    /// Масштаб схемы (как `METERS_PER_UNIT` в Android `MapData.kt`): 14 метров на единицу.
    static let metersPerUnit: Double = 14.0

    func place(id: String) -> Place? {
        places.first { $0.id == id }
    }

    func places(in category: PlaceCategory?) -> [Place] {
        guard let category = category else { return places }
        return places.filter { $0.category == category }
    }
}

// MARK: - Живой транспорт (порт LiveVehicle / StopArrival из LiveTransit.kt)

/// Машина на маршруте в момент времени `epochSeconds`.
public struct LiveVehicle: Codable, Hashable, Sendable, Identifiable {
    public let id: String
    public let routeId: String
    public let routeNumber: String
    public let routeName: String
    public let mode: TransitMode
    public let color: String
    public let x: Double
    public let y: Double
    public let destination: String
    public let destinationStopId: String
    public let nextStopId: String
    public let nextStopName: String
    public let etaNextStopMinutes: Int
    public let etaDestinationMinutes: Int
    public let progress: Double
    public let directionForward: Bool
    public let speedKmh: Int
    public let occupancyPercent: Int

    public init(
        id: String,
        routeId: String,
        routeNumber: String,
        routeName: String,
        mode: TransitMode,
        color: String,
        x: Double,
        y: Double,
        destination: String,
        destinationStopId: String,
        nextStopId: String,
        nextStopName: String,
        etaNextStopMinutes: Int,
        etaDestinationMinutes: Int,
        progress: Double,
        directionForward: Bool,
        speedKmh: Int,
        occupancyPercent: Int
    ) {
        self.id = id
        self.routeId = routeId
        self.routeNumber = routeNumber
        self.routeName = routeName
        self.mode = mode
        self.color = color
        self.x = x
        self.y = y
        self.destination = destination
        self.destinationStopId = destinationStopId
        self.nextStopId = nextStopId
        self.nextStopName = nextStopName
        self.etaNextStopMinutes = etaNextStopMinutes
        self.etaDestinationMinutes = etaDestinationMinutes
        self.progress = progress
        self.directionForward = directionForward
        self.speedKmh = speedKmh
        self.occupancyPercent = occupancyPercent
    }
}

/// Строка табло прибытий на остановке: один маршрут — ближайшая машина и два следующих рейса.
public struct StopArrival: Codable, Hashable, Sendable, Identifiable {
    public let stopId: String
    public let routeId: String
    public let routeNumber: String
    public let routeName: String
    public let mode: TransitMode
    public let color: String
    public let destination: String
    public let vehicleId: String
    public let etaMinutes: Int
    public let clockTime: String
    public let followingTimes: [String]
    public let isLive: Bool

    /// Стабильный идентификатор строки для SwiftUI `ForEach` (на остановке маршрут встречается один раз).
    public var id: String { "\(stopId)-\(routeId)" }

    public init(
        stopId: String,
        routeId: String,
        routeNumber: String,
        routeName: String,
        mode: TransitMode,
        color: String,
        destination: String,
        vehicleId: String,
        etaMinutes: Int,
        clockTime: String,
        followingTimes: [String],
        isLive: Bool = true
    ) {
        self.stopId = stopId
        self.routeId = routeId
        self.routeNumber = routeNumber
        self.routeName = routeName
        self.mode = mode
        self.color = color
        self.destination = destination
        self.vehicleId = vehicleId
        self.etaMinutes = etaMinutes
        self.clockTime = clockTime
        self.followingTimes = followingTimes
        self.isLive = isLive
    }
}

// MARK: - Токены тем (DesignTokens.json)

/// Корневой документ `DesignTokens.json`.
public struct ThemeTokens: Codable, Hashable, Sendable {
    public let generatedBy: String
    public let colorSpace: String
    /// Порядок и список ролей Material 3 (48 ролей).
    public let roles: [String]
    /// Уровни контраста: standard, medium, high.
    public let contrasts: [String]
    public let themes: [ThemePreset]
}

/// Одна из шести цветовых тем: метаданные и все схемы (контраст × светло/темно).
public struct ThemePreset: Codable, Hashable, Sendable, Identifiable {
    public let id: String
    public let name: String
    public let tagline: String
    /// Исходный цвет, из которого сгенерированы палитры (HEX).
    public let seed: String
    public let schemes: ThemeContrastSchemes

    /// Типизированный идентификатор темы (если тема есть в `ThemeId`).
    public var themeId: ThemeId? { ThemeId(rawValue: id) }
}

/// Схемы для трёх уровней контраста.
public struct ThemeContrastSchemes: Codable, Hashable, Sendable {
    public let standard: ThemeModeSchemes
    public let medium: ThemeModeSchemes
    public let high: ThemeModeSchemes

    public subscript(contrast: ContrastLevel) -> ThemeModeSchemes {
        switch contrast {
        case .standard: return standard
        case .medium: return medium
        case .high: return high
        }
    }
}

/// Пара схем «светлая / тёмная» для одного уровня контраста.
public struct ThemeModeSchemes: Codable, Hashable, Sendable {
    public let light: ThemeScheme
    public let dark: ThemeScheme

    public subscript(isDark: Bool) -> ThemeScheme {
        isDark ? dark : light
    }
}

/// Цветовая схема Material 3: словарь «роль → HEX-цвет» (48 ролей).
///
/// В JSON схема — плоский объект `{ "primary": "#006B5E", ... }`, поэтому `Codable`
/// реализован через `singleValueContainer`.
public struct ThemeScheme: Codable, Hashable, Sendable {
    /// Соответствие «имя роли → HEX-цвет», например `["primary": "#006B5E", ...]`.
    public let roles: [String: String]

    public init(roles: [String: String]) {
        self.roles = roles
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.singleValueContainer()
        self.roles = try container.decode([String: String].self)
    }

    public func encode(to encoder: Encoder) throws {
        var container = encoder.singleValueContainer()
        try container.encode(roles)
    }

    /// HEX-строка роли (или `nil`, если роли нет в схеме).
    public subscript(role: ThemeRole) -> String? {
        roles[role.rawValue]
    }

    /// Роли, которых не хватает в схеме (для полной схемы должно быть пусто).
    public var missingRoles: [ThemeRole] {
        ThemeRole.allCases.filter { roles[$0.rawValue] == nil }
    }

    public var isComplete: Bool {
        missingRoles.isEmpty
    }
}
