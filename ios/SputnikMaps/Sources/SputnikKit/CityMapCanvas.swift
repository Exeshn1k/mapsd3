import SwiftUI

/// Карта города на `Canvas`: кварталы, парки, реки, дороги, пунктир маршрута, живые машины и места.
///
/// Вся отрисовка вынесена в независимый от актора `CityMapRenderer`, поэтому `Canvas` может
/// безопасно вызывать её из своего renderer-замыкания. Мировые координаты схемы: X 0...1000,
/// Y 0...760; Canvas вписывает их в свой размер с сохранением пропорций (letterbox).
@MainActor
struct CityMapCanvas: View {
    let map: MapData
    let places: [Place]
    let vehicles: [LiveVehicle]
    let favoritePlaceIds: Set<String>
    let theme: ResolvedTheme
    /// Пунктирная линия маршрута в мировых координатах (для заглушки навигатора).
    var route: [MapPoint] = []

    var body: some View {
        let renderer = CityMapRenderer(
            map: map,
            places: places,
            vehicles: vehicles,
            favoritePlaceIds: favoritePlaceIds,
            theme: theme,
            route: route
        )
        Canvas { context, size in
            renderer.draw(into: &context, size: size)
        }
        .allowsHitTesting(false)
        .accessibilityLabel("Карта Москвы: \(map.waterBodies.count) водоёмов, \(map.parks.count) парков, \(map.roads.count) дорог, \(places.count) мест, \(vehicles.count) машин на линии")
    }
}

/// Отрисовка схемы города в `GraphicsContext` (чистые функции без состояния UI).
struct CityMapRenderer: Sendable {
    let map: MapData
    let places: [Place]
    let vehicles: [LiveVehicle]
    let favoritePlaceIds: Set<String>
    let theme: ResolvedTheme
    let route: [MapPoint]

    /// Рисует карту в переданный контекст, вписывая мировые координаты в `size`.
    func draw(into context: inout GraphicsContext, size: CGSize) {
        let palette = MapPalette(theme: theme)
        let mapWidth = max(map.width, 1)
        let mapHeight = max(map.height, 1)
        let scale = min(size.width / mapWidth, size.height / mapHeight)
        // Один экранный пункт в мировых единицах — чтобы маркеры не зависели от размера Canvas.
        let unit = 1.0 / max(scale, 0.0001)
        let offsetX = (size.width - mapWidth * scale) / 2
        let offsetY = (size.height - mapHeight * scale) / 2

        context.fill(Path(CGRect(origin: .zero, size: size)), with: .color(palette.land))
        context.translateBy(x: offsetX, y: offsetY)
        context.scaleBy(x: scale, y: scale)

        drawBlocks(&context, palette: palette)
        drawParks(&context, palette: palette)
        drawWater(&context, palette: palette)
        drawRoads(&context, palette: palette)
        drawRoute(&context, unit: unit)
        drawVehicles(&context, unit: unit)
        drawPlaces(&context, unit: unit)
    }

    // MARK: - Слои карты

    private func drawBlocks(_ context: inout GraphicsContext, palette: MapPalette) {
        for block in map.blocks where block.w > 0 && block.h > 0 {
            let rect = CGRect(x: block.x, y: block.y, width: block.w, height: block.h)
            let path = Path(roundedRect: rect, cornerRadius: 1.6)
            context.fill(path, with: .color(palette.blockColor(for: block.kind)))
            context.stroke(path, with: .color(palette.blockStroke), lineWidth: 0.3)
        }
    }

    private func drawParks(_ context: inout GraphicsContext, palette: MapPalette) {
        for park in map.parks where park.points.count >= 3 {
            let path = closedPath(park.points)
            context.fill(path, with: .color(palette.park))
            context.stroke(
                path,
                with: .color(palette.parkStroke),
                style: StrokeStyle(lineWidth: 1.1, lineJoin: .round)
            )
        }
    }

    private func drawWater(_ context: inout GraphicsContext, palette: MapPalette) {
        for water in map.waterBodies where water.points.count >= 2 {
            let path = linePath(water.points)
            let bank = StrokeStyle(lineWidth: max(water.width + 2.6, 2.6), lineCap: .round, lineJoin: .round)
            let stream = StrokeStyle(lineWidth: max(water.width, 0.8), lineCap: .round, lineJoin: .round)
            let highlight = StrokeStyle(lineWidth: max(water.width * 0.3, 0.4), lineCap: .round, lineJoin: .round)
            context.stroke(path, with: .color(palette.waterStroke), style: bank)
            context.stroke(path, with: .color(palette.water), style: stream)
            context.stroke(path, with: .color(palette.waterHighlight.opacity(0.55)), style: highlight)
        }
    }

    private func drawRoads(_ context: inout GraphicsContext, palette: MapPalette) {
        // Сначала узкие улицы, поверх них — магистрали и шоссе (как на настоящей карте).
        let ordered = map.roads.sorted { roadPriority($0.kind) < roadPriority($1.kind) }

        // Подложка (casing).
        for road in ordered where road.points.count >= 2 {
            let path = linePath(road.points)
            let style = StrokeStyle(lineWidth: roadWidth(road.kind) + 2.2, lineCap: .round, lineJoin: .round)
            context.stroke(path, with: .color(palette.roadCasing), style: style)
        }
        // Полотно.
        for road in ordered where road.points.count >= 2 {
            let path = linePath(road.points)
            let style = StrokeStyle(lineWidth: roadWidth(road.kind), lineCap: .round, lineJoin: .round)
            context.stroke(path, with: .color(palette.roadColor(for: road.kind)), style: style)
        }
    }

    private func drawRoute(_ context: inout GraphicsContext, unit: CGFloat) {
        guard route.count >= 2 else { return }
        let path = linePath(route)
        let casing = StrokeStyle(lineWidth: 7.0 * unit, lineCap: .round, lineJoin: .round)
        let dashed = StrokeStyle(
            lineWidth: 4.0 * unit,
            lineCap: .round,
            lineJoin: .round,
            dash: [10.0 * unit, 8.0 * unit]
        )
        context.stroke(path, with: .color(theme.colors.surfaceContainerLowest.opacity(0.9)), style: casing)
        context.stroke(path, with: .color(theme.colors.primary), style: dashed)

        if let start = route.first {
            drawEndpoint(&context, at: start, fill: theme.colors.primary, stroke: theme.colors.onPrimary, unit: unit)
        }
        if let end = route.last {
            drawEndpoint(&context, at: end, fill: theme.colors.tertiary, stroke: theme.colors.onTertiary, unit: unit)
        }
    }

    private func drawEndpoint(_ context: inout GraphicsContext, at point: MapPoint, fill: Color, stroke: Color, unit: CGFloat) {
        let radius = 7.5 * unit
        let center = CGPoint(x: point.x, y: point.y)
        let circle = Path(ellipseIn: CGRect(
            x: center.x - radius,
            y: center.y - radius,
            width: radius * 2,
            height: radius * 2
        ))
        context.fill(circle, with: .color(fill))
        context.stroke(circle, with: .color(stroke), lineWidth: 2.4 * unit)
    }

    private func drawVehicles(_ context: inout GraphicsContext, unit: CGFloat) {
        for vehicle in vehicles {
            let radius = 7.5 * unit
            let center = CGPoint(x: vehicle.x, y: vehicle.y)
            let circle = Path(ellipseIn: CGRect(
                x: center.x - radius,
                y: center.y - radius,
                width: radius * 2,
                height: radius * 2
            ))
            context.fill(circle, with: .color(vehicle.tint))
            context.stroke(circle, with: .color(Color(hex: "#FFFFFF")), lineWidth: 2.2 * unit)
        }
    }

    private func drawPlaces(_ context: inout GraphicsContext, unit: CGFloat) {
        for place in places {
            let isFavorite = favoritePlaceIds.contains(place.id)
            let tint = place.category.tint
            let radius = (isFavorite ? 5.0 : 4.2) * unit
            let center = CGPoint(x: place.x, y: place.y)
            let marker = Path(ellipseIn: CGRect(
                x: center.x - radius,
                y: center.y - radius,
                width: radius * 2,
                height: radius * 2
            ))
            context.fill(marker, with: .color(tint))
            context.stroke(marker, with: .color(Color(hex: "#FFFFFF")), lineWidth: 1.6 * unit)

            if isFavorite {
                let ringRadius = 8.2 * unit
                let ring = Path(ellipseIn: CGRect(
                    x: center.x - ringRadius,
                    y: center.y - ringRadius,
                    width: ringRadius * 2,
                    height: ringRadius * 2
                ))
                context.stroke(ring, with: .color(tint), lineWidth: 1.6 * unit)
            }
        }
    }

    // MARK: - Геометрия

    private func linePath(_ points: [MapPoint]) -> Path {
        var path = Path()
        guard let first = points.first else { return path }
        path.move(to: CGPoint(x: first.x, y: first.y))
        for point in points.dropFirst() {
            path.addLine(to: CGPoint(x: point.x, y: point.y))
        }
        return path
    }

    private func closedPath(_ points: [MapPoint]) -> Path {
        var path = linePath(points)
        path.closeSubpath()
        return path
    }

    private func roadPriority(_ kind: RoadKind) -> Int {
        switch kind {
        case .street: return 0
        case .embankment: return 1
        case .arterial: return 2
        case .highway: return 3
        }
    }

    private func roadWidth(_ kind: RoadKind) -> CGFloat {
        switch kind {
        case .street: return 3.4
        case .embankment: return 2.6
        case .arterial: return 5.6
        case .highway: return 7.6
        }
    }
}

/// Палитра карты, выведенная из ролей Material 3 (порт `buildMapStyle` из Android `MapStyle.kt`).
struct MapPalette: Sendable {
    let land: Color
    let blockResidential: Color
    let blockCommercial: Color
    let blockIndustrial: Color
    let blockCultural: Color
    let blockStroke: Color
    let park: Color
    let parkStroke: Color
    let water: Color
    let waterHighlight: Color
    let waterStroke: Color
    let roadCasing: Color
    let roadHighway: Color
    let roadArterial: Color
    let roadStreet: Color
    let roadEmbankment: Color

    init(theme: ResolvedTheme) {
        let scheme = theme.scheme

        if theme.isDark {
            // Тёмная карта: фиксированные «ночные» цвета, слегка подкрашенные текущей темой.
            let landRGB = (RGB(hex: "#121A1D") ?? .black).mixed(with: scheme.rgb(.surfaceContainerLow), fraction: 0.25)
            let parkRGB = landRGB.mixed(with: RGB(hex: "#1D4739") ?? .black, fraction: 0.9)
            let waterRGB = landRGB.mixed(with: RGB(hex: "#153F5A") ?? .black, fraction: 0.95)

            land = landRGB.color
            blockResidential = Color(hex: "#253136")
            blockCommercial = (RGB(hex: "#3B3038") ?? .black).mixed(with: scheme.rgb(.tertiaryContainer), fraction: 0.16).color
            blockIndustrial = Color(hex: "#2D3238")
            blockCultural = (RGB(hex: "#24323C") ?? .black).mixed(with: scheme.rgb(.primaryContainer), fraction: 0.12).color
            blockStroke = Color(hex: "#3A474D").opacity(0.6)
            park = parkRGB.color
            parkStroke = Color(hex: "#3A7A60")
            water = waterRGB.color
            waterHighlight = Color(hex: "#28688F")
            waterStroke = Color(hex: "#3C87B5")
            roadCasing = Color(hex: "#0A1012")
            roadHighway = Color(hex: "#E7B65E")
            roadArterial = Color(hex: "#B7C5CA")
            roadStreet = Color(hex: "#66767D")
            roadEmbankment = Color(hex: "#8CA3AC")
        } else {
            // Светлая карта целиком выводится из ролей темы (как в Android).
            let landRGB = scheme.rgb(.surfaceContainerLow).mixed(with: scheme.rgb(.surfaceContainer), fraction: 0.35)
            let parkRGB = scheme.rgb(.surface).mixed(with: scheme.rgb(.secondaryContainer), fraction: 0.72)
            let waterRGB = scheme.rgb(.surface).mixed(with: scheme.rgb(.primaryContainer), fraction: 0.86)
            let casingRGB = scheme.rgb(.outlineVariant).mixed(with: scheme.rgb(.outline), fraction: 0.35)
            let highwayRGB = scheme.rgb(.surfaceContainerLowest).mixed(with: scheme.rgb(.tertiaryContainer), fraction: 0.2)
            let streetRGB = scheme.rgb(.surfaceContainerLowest).mixed(with: scheme.rgb(.surfaceContainerLow), fraction: 0.45)
            let embankmentRGB = scheme.rgb(.surfaceContainerLowest).mixed(with: scheme.rgb(.primaryContainer), fraction: 0.18)

            land = landRGB.color
            blockResidential = scheme.rgb(.surfaceContainerHighest).mixed(with: scheme.rgb(.outlineVariant), fraction: 0.16).color
            blockCommercial = scheme.rgb(.tertiaryContainer).mixed(with: scheme.rgb(.surfaceContainerHighest), fraction: 0.38).color
            blockIndustrial = scheme.rgb(.surfaceVariant).mixed(with: scheme.rgb(.surfaceContainerHighest), fraction: 0.3).color
            blockCultural = scheme.rgb(.primaryContainer).mixed(with: scheme.rgb(.surfaceContainerHighest), fraction: 0.46).color
            blockStroke = scheme.color(.outlineVariant).opacity(0.35)
            park = parkRGB.color
            parkStroke = parkRGB.mixed(with: scheme.rgb(.secondary), fraction: 0.28).color
            water = waterRGB.color
            waterHighlight = waterRGB.mixed(with: scheme.rgb(.surface), fraction: 0.34).color
            waterStroke = waterRGB.mixed(with: scheme.rgb(.primary), fraction: 0.3).color
            roadCasing = casingRGB.color
            roadHighway = highwayRGB.color
            roadArterial = scheme.color(.surfaceContainerLowest)
            roadStreet = streetRGB.color
            roadEmbankment = embankmentRGB.color
        }
    }

    func blockColor(for kind: BlockKind) -> Color {
        switch kind {
        case .residential: return blockResidential
        case .commercial: return blockCommercial
        case .industrial: return blockIndustrial
        case .cultural: return blockCultural
        }
    }

    func roadColor(for kind: RoadKind) -> Color {
        switch kind {
        case .highway: return roadHighway
        case .arterial: return roadArterial
        case .street: return roadStreet
        case .embankment: return roadEmbankment
        }
    }
}
