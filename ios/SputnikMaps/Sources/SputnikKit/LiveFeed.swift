import Foundation

/// Детерминированный «живой» фид общественного транспорта — порт
/// `core/src/main/kotlin/com/sputnik/maps/data/LiveTransit.kt`.
///
/// Приложение offline-first, поэтому вместо сетевого сокета фид продвигает машины по геометрии
/// маршрута от `epochSeconds`: Android и iOS для одной и той же секунды получают одинаковые позиции.
/// Замена на реальный backend позже требует лишь подменить `vehicles(epochSeconds:in:)` и
/// `stopArrivals(...)` репозиторием, возвращающим те же модели `LiveVehicle` / `StopArrival`.
///
/// Все функции — чистые (без состояния и без обращений к системным часам): время передаётся
/// параметрами `epochSeconds` и `minuteOfDay`.
public enum LiveFeed {

    // MARK: - Константы (как в LiveTransit.kt)

    /// Время прохождения маршрута в одну сторону. Две машины на маршрут едут навстречу друг другу.
    /// В Android-версии — `HALF_CYCLE_SECONDS = 120.0`.
    public static let halfCycleSeconds: TimeInterval = 120.0

    /// Мировая скорость симуляции для расчёта ETA: 15 единиц схемы в минуту.
    /// В Android-версии — `WORLD_UNITS_PER_MINUTE = 15.0`.
    public static let worldUnitsPerMinute: Double = 15.0

    /// Верхняя граница ETA на табло остановки (`MAX_STOP_ETA_MINUTES = 30`).
    public static let maxStopETAMinutes = 30

    /// Допуск «машина уже прошла остановку» в единицах схемы (`tol = 0.75`).
    static let stopPassTolerance = 0.75

    // MARK: - Публичный API

    /// Все машины всех маршрутов на момент `epochSeconds`: по две на маршрут (в прямом и обратном направлении).
    public static func vehicles(epochSeconds: TimeInterval, in data: TransitData) -> [LiveVehicle] {
        let stops = stopsById(in: data)
        var result: [LiveVehicle] = []
        result.reserveCapacity(data.routes.count * 2)

        for (routeIndex, route) in data.routes.enumerated() {
            guard let geometry = RouteGeometry(route: route, stopsById: stops) else { continue }
            for vehicleIndex in 0..<2 {
                guard let motion = motion(
                    routeIndex: routeIndex,
                    vehicleIndex: vehicleIndex,
                    epochSeconds: epochSeconds,
                    geometry: geometry
                ) else { continue }
                result.append(makeVehicle(from: motion, epochSeconds: epochSeconds))
            }
        }
        return result
    }

    /// Машина по её id (`"<routeId>#<0|1>"`).
    public static func vehicle(id: String, epochSeconds: TimeInterval, in data: TransitData) -> LiveVehicle? {
        vehicles(epochSeconds: epochSeconds, in: data).first { $0.id == id }
    }

    /// Машины одного маршрута на момент `epochSeconds`.
    public static func vehicles(forRoute routeId: String, epochSeconds: TimeInterval, in data: TransitData) -> [LiveVehicle] {
        vehicles(epochSeconds: epochSeconds, in: data).filter { $0.routeId == routeId }
    }

    /// Мировая полилиния маршрута по его остановкам.
    public static func routePoints(for route: TransitRoute, in data: TransitData) -> [MapPoint] {
        let stops = stopsById(in: data)
        return route.stops.compactMap { stops[$0] }.map { MapPoint(x: $0.x, y: $0.y) }
    }

    /// Онлайн-табло остановки: каждый проходящий маршрут встречается один раз — с ближайшей машиной,
    /// её ETA в минутах, абсолютным временем прибытия и двумя следующими рейсами.
    ///
    /// - Parameters:
    ///   - stopId: id остановки из `transit.json`.
    ///   - epochSeconds: момент времени (секунды Unix), например `date.timeIntervalSince1970`.
    ///   - minuteOfDay: минуты от начала суток (0...1439) для расчёта `clockTime` и `followingTimes`.
    ///   - limit: максимум строк в ответе (по умолчанию 12, как в Android).
    ///   - data: справочник остановок и маршрутов.
    public static func stopArrivals(
        stopId: String,
        epochSeconds: TimeInterval,
        minuteOfDay: Int,
        limit: Int = 12,
        in data: TransitData
    ) -> [StopArrival] {
        let stops = stopsById(in: data)
        guard stops[stopId] != nil else { return [] }

        let routes = data.routes.filter { $0.stops.contains(stopId) }
        var arrivals: [StopArrival] = []
        arrivals.reserveCapacity(routes.count)

        for route in routes {
            guard let targetIndex = route.stops.firstIndex(of: stopId),
                  let geometry = RouteGeometry(route: route, stopsById: stops) else { continue }

            let best = bestArrivalCandidate(
                geometry: geometry,
                targetIndex: targetIndex,
                epochSeconds: epochSeconds
            )

            let interval = max(1, route.intervalMinutes)
            let eta: Int
            let vehicleId: String
            let destination: String

            if let candidate = best {
                eta = candidate.etaMinutes
                vehicleId = candidate.vehicleId
                destination = candidate.destination
            } else {
                // Обе машины только что прошли остановку: следующая уже едет от противоположного конца маршрута.
                let seed = fallbackSeed(routeId: route.id, stopId: stopId)
                eta = 2 + seed % interval
                vehicleId = "\(route.id)#\(seed % 2)"
                let reverseStopId = route.stops.first ?? stopId
                destination = stops[reverseStopId]?.name ?? reverseStopId
            }

            let etaMinutes = min(max(eta, 0), maxStopETAMinutes)
            arrivals.append(
                StopArrival(
                    stopId: stopId,
                    routeId: route.id,
                    routeNumber: route.number,
                    routeName: route.name,
                    mode: route.mode,
                    color: route.color,
                    destination: destination,
                    vehicleId: vehicleId,
                    etaMinutes: etaMinutes,
                    clockTime: formatClock(minuteOfDay + etaMinutes),
                    followingTimes: [
                        formatClock(minuteOfDay + etaMinutes + interval),
                        formatClock(minuteOfDay + etaMinutes + interval * 2),
                    ],
                    isLive: true
                )
            )
        }

        // Сортировка как в Android: compareBy({ etaMinutes }, { routeNumber }).
        arrivals.sort { lhs, rhs in
            if lhs.etaMinutes != rhs.etaMinutes {
                return lhs.etaMinutes < rhs.etaMinutes
            }
            return utf16Precedes(lhs.routeNumber, rhs.routeNumber)
        }
        return Array(arrivals.prefix(max(0, limit)))
    }

    /// Форматирует минуты от начала суток в `"HH:mm"` с заворачиванием через полночь.
    public static func formatClock(_ minuteOfDay: Int) -> String {
        let normalized = ((minuteOfDay % 1440) + 1440) % 1440
        let hours = normalized / 60
        let minutes = normalized % 60
        return String(format: "%02d:%02d", hours, minutes)
    }

    /// Порт `java.lang.String.hashCode()` / `kotlin.String.hashCode()`: `h = 31*h + UTF-16 code unit`
    /// с переполнением 32-битного целого. Нужен, чтобы fallback-ETA совпадал с Android
    /// (в Swift `Hasher` рандомизирован и для этого не подходит).
    static func javaStringHashCode(_ value: String) -> Int32 {
        var hash: Int32 = 0
        for unit in value.utf16 {
            hash = hash &* 31 &+ Int32(unit)
        }
        return hash
    }

    // MARK: - Внутренние типы

    /// Геометрия маршрута: полилиния остановок, накопленные длины и имена остановок.
    private struct RouteGeometry {
        let route: TransitRoute
        let path: [MapPoint]
        let cumulative: [Double]
        let total: Double
        let stopNames: [String: String]

        init?(route: TransitRoute, stopsById: [String: TransitStop]) {
            var path: [MapPoint] = []
            var names: [String: String] = [:]
            for stopId in route.stops {
                guard let stop = stopsById[stopId] else { continue }
                path.append(MapPoint(x: stop.x, y: stop.y))
                names[stopId] = stop.name
            }
            guard path.count >= 2 else { return nil }

            var cumulative = [Double](repeating: 0, count: path.count)
            for index in 1..<path.count {
                let dx = path[index].x - path[index - 1].x
                let dy = path[index].y - path[index - 1].y
                cumulative[index] = cumulative[index - 1] + hypot(dx, dy)
            }
            let total = cumulative[path.count - 1]
            guard total > 0 else { return nil }

            self.route = route
            self.path = path
            self.cumulative = cumulative
            self.total = total
            self.stopNames = names
        }
    }

    /// Состояние машины в цикле «туда-обратно» (2 × halfCycleSeconds).
    private struct Motion {
        let routeIndex: Int
        let vehicleIndex: Int
        let geometry: RouteGeometry
        let forward: Bool
        let progress: Double
    }

    private struct ArrivalCandidate {
        let etaMinutes: Int
        let vehicleId: String
        let destination: String
    }

    // MARK: - Движение машин

    /// Порт `motionFor(...)`: фаза зависит от индекса маршрута в справочнике и номера машины.
    private static func motion(
        routeIndex: Int,
        vehicleIndex: Int,
        epochSeconds: TimeInterval,
        geometry: RouteGeometry
    ) -> Motion? {
        guard geometry.path.count >= 2 else { return nil }
        let periodSeconds = Int64(halfCycleSeconds) * 2          // 240 с
        guard periodSeconds > 0 else { return nil }

        let seconds = Int64(epochSeconds.rounded(.down))
        let phase = (Int64(routeIndex) * 47 + Int64(vehicleIndex) * Int64(halfCycleSeconds)) % periodSeconds
        let shifted = (seconds + phase) % periodSeconds
        let wrapped = ((shifted % periodSeconds) + periodSeconds) % periodSeconds
        let t = Double(wrapped) / halfCycleSeconds

        let forward = t <= 1.0
        let progress = min(max(forward ? t : 2.0 - t, 0.0), 1.0)
        return Motion(
            routeIndex: routeIndex,
            vehicleIndex: vehicleIndex,
            geometry: geometry,
            forward: forward,
            progress: progress
        )
    }

    /// Порт `toVehicle(...)`: позиция на полилинии, следующая остановка, пункт назначения,
    /// ETA, скорость с «дрожанием» и заполненность салона.
    private static func makeVehicle(from motion: Motion, epochSeconds: TimeInterval) -> LiveVehicle {
        let route = motion.geometry.route
        let path = motion.geometry.path
        let cumulative = motion.geometry.cumulative
        let total = motion.geometry.total
        let travelled = motion.progress * total

        // Позиция на полилинии.
        var segment = 0
        var remainingInSegment = travelled
        for index in 0..<(path.count - 1) {
            let segmentLength = cumulative[index + 1] - cumulative[index]
            segment = index
            if remainingInSegment <= segmentLength || index == path.count - 2 { break }
            remainingInSegment -= segmentLength
        }
        let a = path[segment]
        let b = path[segment + 1]
        let segmentLength = max(1e-6, cumulative[segment + 1] - cumulative[segment])
        let fraction = min(max(remainingInSegment / segmentLength, 0.0), 1.0)
        let x = a.x + (b.x - a.x) * fraction
        let y = a.y + (b.y - a.y) * fraction

        // Следующая остановка и пункт назначения в текущем направлении движения.
        let stopCount = min(route.stops.count, path.count)
        var nextIndex = motion.forward ? stopCount - 1 : 0
        if motion.forward {
            for index in 0..<stopCount where cumulative[index] > travelled + stopPassTolerance {
                nextIndex = index
                break
            }
        } else {
            for index in stride(from: stopCount - 1, through: 0, by: -1) where cumulative[index] < travelled - stopPassTolerance {
                nextIndex = index
                break
            }
        }
        nextIndex = min(max(nextIndex, 0), stopCount - 1)
        let destinationIndex = motion.forward ? stopCount - 1 : 0

        let nextStopId = route.stops[nextIndex]
        let destinationStopId = route.stops[destinationIndex]
        let nextStopName = motion.geometry.stopNames[nextStopId] ?? nextStopId
        let destination = motion.geometry.stopNames[destinationStopId] ?? destinationStopId

        let etaNext = motion.forward ? cumulative[nextIndex] - travelled : travelled - cumulative[nextIndex]
        let etaDestination = motion.forward ? total - travelled : travelled
        let etaNextMinutes = max(0, Int(ceil(max(0.0, etaNext) / worldUnitsPerMinute)))
        let etaDestinationMinutes = max(1, Int(ceil(max(0.0, etaDestination) / worldUnitsPerMinute)))

        let baseSpeed: Double
        switch route.mode {
        case .bus: baseSpeed = 27
        case .tram: baseSpeed = 22
        case .trolleybus: baseSpeed = 24
        case .electricBus: baseSpeed = 26
        case .metro: baseSpeed = 42
        case .mcc: baseSpeed = 38
        }

        let wholeSeconds = Int64(epochSeconds.rounded(.down))
        let wobble = sin(
            (Double(wholeSeconds) / 7.0)
                + Double(motion.routeIndex) * 1.3
                + Double(motion.vehicleIndex) * 2.1
        ) * 4.0
        let speedKmh = min(max(Int((baseSpeed + wobble).rounded()), 16), 38)
        let slot = ((wholeSeconds / 25) + Int64(motion.routeIndex) * 3 + Int64(motion.vehicleIndex) * 5) % 11
        let occupancy = min(
            max(28 + ((motion.routeIndex * 17 + motion.vehicleIndex * 31) % 35) + Int(slot) * 2, 15),
            96
        )

        return LiveVehicle(
            id: "\(route.id)#\(motion.vehicleIndex)",
            routeId: route.id,
            routeNumber: route.number,
            routeName: route.name,
            mode: route.mode,
            color: route.color,
            x: x,
            y: y,
            destination: destination,
            destinationStopId: destinationStopId,
            nextStopId: nextStopId,
            nextStopName: nextStopName,
            etaNextStopMinutes: etaNextMinutes,
            etaDestinationMinutes: etaDestinationMinutes,
            progress: motion.progress,
            directionForward: motion.forward,
            speedKmh: speedKmh,
            occupancyPercent: occupancy
        )
    }

    // MARK: - Табло остановки

    /// Ближайшая к остановке машина маршрута: перебирает две машины и оставляет минимальную ETA
    /// (при равенстве — первую, как `minByOrNull` в Kotlin).
    ///
    /// Важно: `routeIndex` здесь всегда 0 — так же, как в `LiveTransit.stopArrivals`, поэтому
    /// фаза машин на табло не зависит от позиции маршрута в справочнике.
    private static func bestArrivalCandidate(
        geometry: RouteGeometry,
        targetIndex: Int,
        epochSeconds: TimeInterval
    ) -> ArrivalCandidate? {
        let clampedTarget = min(max(targetIndex, 0), geometry.cumulative.count - 1)
        let targetDistance = geometry.cumulative[clampedTarget]
        var best: ArrivalCandidate?

        for vehicleIndex in 0..<2 {
            guard let motion = motion(
                routeIndex: 0,
                vehicleIndex: vehicleIndex,
                epochSeconds: epochSeconds,
                geometry: geometry
            ) else { continue }

            let vehicle = makeVehicle(from: motion, epochSeconds: epochSeconds)
            let travelled = motion.progress * geometry.total
            let remaining = motion.forward ? targetDistance - travelled : travelled - targetDistance

            // Приближающейся считается только машина, которой ещё нужно доехать до остановки.
            guard remaining >= -stopPassTolerance else { continue }

            let eta = min(
                max(Int(ceil(max(remaining, 0.0) / worldUnitsPerMinute)), 0),
                maxStopETAMinutes
            )
            let candidate = ArrivalCandidate(
                etaMinutes: eta,
                vehicleId: vehicle.id,
                destination: vehicle.destination
            )
            if let current = best {
                if candidate.etaMinutes < current.etaMinutes {
                    best = candidate
                }
            } else {
                best = candidate
            }
        }
        return best
    }

    /// Детерминированный fallback, когда обе машины уже прошли остановку.
    /// `seed = (routeId.hashCode() * 31 + stopId.hashCode()) and 0x7fffffff` — как в Android.
    private static func fallbackSeed(routeId: String, stopId: String) -> Int {
        let mixed = javaStringHashCode(routeId) &* 31 &+ javaStringHashCode(stopId)
        return Int(mixed & 0x7FFF_FFFF)
    }

    /// Лексикографическое сравнение строк по UTF-16 code unit — эквивалент `String.compareTo` в JVM.
    private static func utf16Precedes(_ lhs: String, _ rhs: String) -> Bool {
        lhs.utf16.lexicographicallyPrecedes(rhs.utf16)
    }

    private static func stopsById(in data: TransitData) -> [String: TransitStop] {
        Dictionary(data.stops.map { ($0.id, $0) }, uniquingKeysWith: { first, _ in first })
    }
}
