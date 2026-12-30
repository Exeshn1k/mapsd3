import XCTest
@testable import SputnikKit

/// Проверки декодирования офлайн-данных и целостности ссылок между сущностями.
final class ModelsDecodingTests: XCTestCase {

    func testBundledDataCounts() {
        let data = AppData.bundled
        XCTAssertEqual(data.metro.lines.count, 14)
        XCTAssertEqual(data.metro.summaries.count, 14)
        XCTAssertEqual(data.metro.interchangeNames.count, 14)
        XCTAssertEqual(data.metro.totalStationCount, 156)
        XCTAssertEqual(data.metro.allStations.count, 156)

        XCTAssertEqual(data.transit.stops.count, 28)
        XCTAssertEqual(data.transit.routes.count, 10)

        XCTAssertEqual(data.map.width, 1000)
        XCTAssertEqual(data.map.height, 760)
        XCTAssertEqual(data.map.roads.count, 25)
        XCTAssertEqual(data.map.waterBodies.count, 5)
        XCTAssertEqual(data.map.parks.count, 8)
        XCTAssertEqual(data.map.blocks.count, 97)
        XCTAssertEqual(data.map.places.count, 38)
    }

    func testEveryRouteStopExists() {
        let transit = AppData.bundled.transit
        for route in transit.routes {
            for stopId in route.stops {
                XCTAssertNotNil(
                    transit.stop(id: stopId),
                    "Маршрут \(route.id) ссылается на неизвестную остановку \(stopId)"
                )
            }
        }
        XCTAssertEqual(transit.availableModes, [.bus, .tram, .trolleybus, .electricBus])
    }

    func testEveryStationLineReferenceExists() {
        let metro = AppData.bundled.metro
        for line in metro.lines {
            for station in line.stations {
                for lineId in station.lines {
                    XCTAssertNotNil(
                        metro.line(id: lineId),
                        "Станция \(station.id) ссылается на неизвестную линию \(lineId)"
                    )
                }
            }
            XCTAssertEqual(metro.summary(forLine: line.id)?.number, line.number)
        }
    }

    func testLineSummariesMatchLines() {
        let metro = AppData.bundled.metro
        for summary in metro.summaries {
            XCTAssertEqual(metro.line(id: summary.id)?.stations.count, summary.stationCount)
            XCTAssertEqual(metro.line(id: summary.id)?.color, summary.color)
        }
    }

    func testMapPointDecodesFromPair() throws {
        let point = try JSONDecoder().decode(MapPoint.self, from: Data("[12.5, 340]".utf8))
        XCTAssertEqual(point.x, 12.5)
        XCTAssertEqual(point.y, 340)

        let encoded = try JSONEncoder().encode(point)
        let text = String(data: encoded, encoding: .utf8)?.replacingOccurrences(of: " ", with: "")
        XCTAssertEqual(text, "[12.5,340]")
    }

    func testThemeSchemeDecodesAsFlatDictionary() throws {
        let json = #"{"primary":"#006B5E","onPrimary":"#FFFFFF"}"#
        let scheme = try JSONDecoder().decode(ThemeScheme.self, from: Data(json.utf8))
        XCTAssertEqual(scheme[.primary], "#006B5E")
        XCTAssertEqual(scheme.roles["onPrimary"], "#FFFFFF")
        XCTAssertFalse(scheme.isComplete)
        XCTAssertEqual(scheme.missingRoles.count, ThemeRole.allCases.count - 2)
    }

    func testPlaceCategoriesCoverData() {
        let places = AppData.bundled.map.places
        let categories = Set(places.map(\.category))
        XCTAssertEqual(categories, Set(PlaceCategory.allCases))
    }

    func testTransitModesTitle() {
        XCTAssertEqual(TransitMode.bus.title, "Автобус")
        XCTAssertEqual(TransitMode.tram.title, "Трамвай")
        XCTAssertEqual(TransitMode.trolleybus.title, "Троллейбус")
        XCTAssertEqual(TransitMode.electricBus.title, "Электробус")
        XCTAssertEqual(TransitMode.electricBus.rawValue, "ELECTRIC_BUS")
        XCTAssertEqual(TransitMode.allCases.count, 6)
    }
}
