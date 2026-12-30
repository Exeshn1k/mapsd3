import Foundation

/// Ошибки загрузки офлайн-ресурсов из бандла пакета.
public enum ResourceLoadingError: Error, LocalizedError, Sendable {
    case missingResource(name: String)
    case decodingFailed(resource: String, message: String)

    public var errorDescription: String? {
        switch self {
        case .missingResource(let name):
            return "В бандле SputnikKit не найден ресурс \(name).json"
        case .decodingFailed(let resource, let message):
            return "Не удалось разобрать \(resource).json: \(message)"
        }
    }
}

/// Доступ к JSON-ресурсам таргета `SputnikKit` (папка `Resources` внутри таргета).
enum BundledResource {
    /// Ищет файл сначала в подпапке `Resources` (как кладёт `.copy("Resources")`),
    /// затем в корне бандла — на случай, если файлы добавлены в приложение напрямую.
    static func data(named name: String) throws -> Data {
        let url = Bundle.module.url(forResource: name, withExtension: "json", subdirectory: "Resources")
            ?? Bundle.module.url(forResource: name, withExtension: "json")
        guard let url else {
            throw ResourceLoadingError.missingResource(name: name)
        }
        return try Data(contentsOf: url)
    }

    static func decode<T: Decodable>(_ type: T.Type, from name: String) throws -> T {
        let data = try data(named: name)
        do {
            return try JSONDecoder().decode(type, from: data)
        } catch {
            throw ResourceLoadingError.decodingFailed(resource: name, message: String(describing: error))
        }
    }
}

/// Единый набор офлайн-данных приложения: метро, наземный транспорт и карта города.
///
/// Соответствует трём файлам, которые экспортирует Android-модуль (`./gradlew :core:exportIosData`):
/// `metro.json`, `transit.json`, `map-data.json`.
public struct AppData: Sendable {
    public let metro: MetroData
    public let transit: TransitData
    public let map: MapData

    public init(metro: MetroData, transit: TransitData, map: MapData) {
        self.metro = metro
        self.transit = transit
        self.map = map
    }

    /// Загружает `metro.json`, `transit.json` и `map-data.json` из ресурсов пакета.
    public static func loadBundled() throws -> AppData {
        AppData(
            metro: try BundledResource.decode(MetroData.self, from: "metro"),
            transit: try BundledResource.decode(TransitData.self, from: "transit"),
            map: try BundledResource.decode(MapData.self, from: "map-data")
        )
    }

    /// Ленивый singleton: JSON читается один раз за запуск приложения.
    public static let bundled: AppData = {
        do {
            return try loadBundled()
        } catch {
            fatalError("Не удалось загрузить офлайн-данные SputnikKit: \(error)")
        }
    }()
}
