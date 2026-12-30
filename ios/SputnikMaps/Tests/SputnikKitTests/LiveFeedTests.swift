import XCTest
@testable import SputnikKit

/// Проверки порта `LiveTransit.kt`: константы, форматирование времени, детерминизм,
/// инварианты машин и табло остановки.
final class LiveFeedTests: XCTestCase {
    private let data = AppData.bundled

    func testFormatClockWrapsAroundMidnight() {
        XCTAssertEqual(LiveFeed.formatClock(0), "00:00")
        XCTAssertEqual(LiveFeed.formatClock(9 * 60 + 5), "09:05")
        XCTAssertEqual(LiveFeed.formatClock(23 * 60 + 59), "23:59")
        XCTAssertEqual(LiveFeed.formatClock(24 * 60 + 7), "00:07")
        XCTAssertEqual(LiveFeed.formatClock(-1), "23:59")
    }

    func testConstantsMatchAndroid() {
        XCTAssertEqual(LiveFeed.halfCycleSeconds, 120.0)
        XCTAssertEqual(LiveFeed.worldUnitsPerMinute, 15.0)
        XCTAssertEqual(LiveFeed.maxStopETAMinutes, 30)
    }

    func testJavaStringHashCodeMatchesJVM() {
        XCTAssertEqual(LiveFeed.javaStringHashCode(""), 0)
        XCTAssertEqual(LiveFeed.javaStringHashCode("abc"), 96354)
        XCTAssertEqual(LiveFeed.javaStringHashCode("hello"), 99162322)
    }

    func testVehiclesAreDeterministicAndTwoPerRoute() {
        let epoch: TimeInterval = 1_700_000_000
        let first = LiveFeed.vehicles(epochSeconds: epoch, in: data.transit)
        let second = LiveFeed.vehicles(epochSeconds: epoch, in: data.transit)
        XCTAssertEqual(first, second)
        XCTAssertEqual(first.count, data.transit.routes.count * 2)

        for route in data.transit.routes {
            let ids = first.filter { $0.routeId == route.id }.map(\.id)
            XCTAssertEqual(ids, ["\(route.id)#0", "\(route.id)#1"])
        }
    }

    func testVehiclePositionsRepeatAfterFullCycle() {
        // Через полный цикл (2 × halfCycleSeconds) машины возвращаются в те же точки маршрута.
        // Скорость и заполненность салона зависят от абсолютного времени, поэтому сравниваем
        // только геометрию, направление, остановки и ETA.
        let epoch: TimeInterval = 1_700_000_000
        let first = LiveFeed.vehicles(epochSeconds: epoch, in: data.transit)
        let later = LiveFeed.vehicles(epochSeconds: epoch + LiveFeed.halfCycleSeconds * 2, in: data.transit)

        XCTAssertEqual(first.map(\.id), later.map(\.id))
        for (a, b) in zip(first, later) {
            XCTAssertEqual(a.x, b.x, accuracy: 1e-9, "x у \(a.id)")
            XCTAssertEqual(a.y, b.y, accuracy: 1e-9, "y у \(a.id)")
            XCTAssertEqual(a.progress, b.progress, accuracy: 1e-9, "progress у \(a.id)")
            XCTAssertEqual(a.directionForward, b.directionForward, "направление у \(a.id)")
            XCTAssertEqual(a.nextStopId, b.nextStopId, "следующая остановка у \(a.id)")
            XCTAssertEqual(a.destinationStopId, b.destinationStopId, "назначение у \(a.id)")
            XCTAssertEqual(a.etaNextStopMinutes, b.etaNextStopMinutes, "ETA следующей у \(a.id)")
            XCTAssertEqual(a.etaDestinationMinutes, b.etaDestinationMinutes, "ETA назначения у \(a.id)")
        }
    }

    func testVehiclesMoveBetweenTicks() {
        let epoch: TimeInterval = 1_700_000_000
        let a = LiveFeed.vehicles(epochSeconds: epoch, in: data.transit)
        let b = LiveFeed.vehicles(epochSeconds: epoch + 15, in: data.transit)
        XCTAssertNotEqual(a, b)
    }

    func testVehicleByIdAndByRoute() {
        let epoch: TimeInterval = 1_700_000_123
        let all = LiveFeed.vehicles(epochSeconds: epoch, in: data.transit)
        guard let sample = all.first, let route = data.transit.route(id: sample.routeId) else {
            return XCTFail("Нет машин или маршрутов")
        }
        XCTAssertEqual(LiveFeed.vehicle(id: sample.id, epochSeconds: epoch, in: data.transit), sample)
        XCTAssertNil(LiveFeed.vehicle(id: "нет-такой-машины", epochSeconds: epoch, in: data.transit))
        XCTAssertEqual(
            LiveFeed.vehicles(forRoute: route.id, epochSeconds: epoch, in: data.transit).map(\.id),
            ["\(route.id)#0", "\(route.id)#1"]
        )
    }

    func testVehicleValuesStayWithinBounds() {
        let vehicles = LiveFeed.vehicles(epochSeconds: 1_700_000_123, in: data.transit)
        XCTAssertFalse(vehicles.isEmpty)
        for vehicle in vehicles {
            XCTAssertTrue((0.0...1000.0).contains(vehicle.x), "x вне схемы у \(vehicle.id)")
            XCTAssertTrue((0.0...760.0).contains(vehicle.y), "y вне схемы у \(vehicle.id)")
            XCTAssertTrue((0.0...1.0).contains(vehicle.progress), "progress вне 0...1 у \(vehicle.id)")
            XCTAssertGreaterThanOrEqual(vehicle.etaNextStopMinutes, 0)
            XCTAssertGreaterThanOrEqual(vehicle.etaDestinationMinutes, 1)
            XCTAssertTrue((15...96).contains(vehicle.occupancyPercent), "occupancy у \(vehicle.id)")
            XCTAssertTrue((16...38).contains(vehicle.speedKmh), "speed у \(vehicle.id)")
        }
    }

    func testStopArrivalsAreSortedAndFormatted() {
        guard let stop = data.transit.stops.first(where: { stop in
            !data.transit.routes(forStop: stop.id).isEmpty
        }) else {
            return XCTFail("Нет остановок с маршрутами")
        }

        let arrivals = LiveFeed.stopArrivals(
            stopId: stop.id,
            epochSeconds: 1_700_000_000,
            minuteOfDay: 9 * 60,
            limit: 12,
            in: data.transit
        )
        XCTAssertFalse(arrivals.isEmpty)
        XCTAssertLessThanOrEqual(arrivals.count, data.transit.routes(forStop: stop.id).count)
        XCTAssertEqual(arrivals.map(\.etaMinutes), arrivals.map(\.etaMinutes).sorted())
        XCTAssertEqual(Set(arrivals.map(\.routeId)).count, arrivals.count)

        let clockPattern = #"^\d{2}:\d{2}$"#
        for arrival in arrivals {
            XCTAssertEqual(arrival.stopId, stop.id)
            XCTAssertTrue((0...30).contains(arrival.etaMinutes))
            XCTAssertEqual(arrival.followingTimes.count, 2)
            XCTAssertNotNil(arrival.clockTime.range(of: clockPattern, options: .regularExpression))
            XCTAssertTrue(arrival.isLive)
            XCTAssertFalse(arrival.destination.isEmpty)
        }
    }

    func testStopArrivalsRespectsLimitAndUnknownStop() {
        XCTAssertTrue(
            LiveFeed.stopArrivals(stopId: "нет-такой-остановки", epochSeconds: 0, minuteOfDay: 0, in: data.transit).isEmpty
        )
        guard let stop = data.transit.stops.first else { return XCTFail("Нет остановок") }
        let limited = LiveFeed.stopArrivals(
            stopId: stop.id,
            epochSeconds: 0,
            minuteOfDay: 0,
            limit: 1,
            in: data.transit
        )
        XCTAssertLessThanOrEqual(limited.count, 1)
        XCTAssertTrue(
            LiveFeed.stopArrivals(stopId: stop.id, epochSeconds: 0, minuteOfDay: 0, limit: 0, in: data.transit).isEmpty
        )
    }

    func testRoutePointsFollowStopOrder() {
        guard let route = data.transit.routes.first, let firstStopId = route.stops.first else {
            return XCTFail("Нет маршрутов")
        }
        let points = LiveFeed.routePoints(for: route, in: data.transit)
        XCTAssertEqual(points.count, route.stops.count)
        XCTAssertEqual(points.first?.x, data.transit.stop(id: firstStopId)?.x)
        XCTAssertEqual(points.first?.y, data.transit.stop(id: firstStopId)?.y)
    }
}
