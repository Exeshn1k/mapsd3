import Foundation
import SwiftUI

// =============================================================================
// Общие компоненты каркаса
// =============================================================================

/// Заголовок экрана с кнопкой открытия настроек.
@MainActor
struct ScreenHeader: View {
    let title: String
    let subtitle: String
    let onSettings: () -> Void
    @Environment(\.sputnikTheme) private var theme

    var body: some View {
        HStack(alignment: .center, spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(SputnikTypography.headlineMedium.emphasizedFont)
                    .foregroundStyle(theme.colors.onSurface)
                Text(subtitle)
                    .font(SputnikTypography.bodyMedium.font)
                    .foregroundStyle(theme.colors.onSurfaceVariant)
                    .fixedSize(horizontal: false, vertical: true)
            }
            Spacer(minLength: 8)
            Button(action: onSettings) {
                Image(systemName: "gearshape.fill")
                    .font(.system(size: 18, weight: .semibold))
                    .foregroundStyle(theme.colors.onSurface)
                    .frame(width: 44, height: 44)
                    .background(theme.colors.surfaceContainerHigh, in: Circle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel("Настройки оформления")
        }
        .padding(.top, 8)
    }
}

/// Базовая M3-карточка: surfaceContainerLow + скругление large (28 pt).
@MainActor
struct SputnikCard<Content: View>: View {
    private let padding: CGFloat
    private let content: Content
    @Environment(\.sputnikTheme) private var theme

    init(padding: CGFloat = 16, @ViewBuilder content: () -> Content) {
        self.padding = padding
        self.content = content()
    }

    var body: some View {
        content
            .padding(padding)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(
                theme.colors.surfaceContainerLow,
                in: RoundedRectangle(cornerRadius: SputnikShape.large.cornerRadius, style: .continuous)
            )
            .overlay {
                RoundedRectangle(cornerRadius: SputnikShape.large.cornerRadius, style: .continuous)
                    .strokeBorder(theme.colors.outlineVariant.opacity(0.4), lineWidth: 1)
            }
    }
}

/// Заголовок секции с необязательной подписью справа.
@MainActor
struct SectionTitle: View {
    let title: String
    var trailing: String? = nil
    @Environment(\.sputnikTheme) private var theme

    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: 8) {
            Text(title)
                .font(SputnikTypography.titleLarge.emphasizedFont)
                .foregroundStyle(theme.colors.onSurface)
            Spacer(minLength: 8)
            if let trailing = trailing {
                Text(trailing)
                    .font(SputnikTypography.labelMedium.font)
                    .foregroundStyle(theme.colors.onSurfaceVariant)
                    .multilineTextAlignment(.trailing)
            }
        }
    }
}

/// Чип-фильтр (аналог M3 FilterChip).
@MainActor
struct FilterChip: View {
    let title: String
    var systemImage: String? = nil
    let selected: Bool
    let action: () -> Void
    @Environment(\.sputnikTheme) private var theme

    var body: some View {
        Button(action: action) {
            HStack(spacing: 6) {
                if let systemImage = systemImage {
                    Image(systemName: systemImage)
                        .font(.system(size: 12, weight: .semibold))
                }
                Text(title)
                    .font(SputnikTypography.labelLarge.font)
                    .lineLimit(1)
            }
            .foregroundStyle(selected ? theme.colors.onPrimary : theme.colors.onSurfaceVariant)
            .padding(.horizontal, 14)
            .padding(.vertical, 9)
            .background(selected ? theme.colors.primary : theme.colors.surfaceContainerHigh, in: Capsule())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}

/// Кнопка-сердечко для избранного.
@MainActor
struct FavoriteButton: View {
    let isFavorite: Bool
    let action: () -> Void
    @Environment(\.sputnikTheme) private var theme

    var body: some View {
        Button(action: action) {
            Image(systemName: isFavorite ? "heart.fill" : "heart")
                .font(.system(size: 15, weight: .semibold))
                .foregroundStyle(isFavorite ? theme.colors.error : theme.colors.onSurfaceVariant)
                .frame(width: 36, height: 36)
                .background(theme.colors.surfaceContainerHigh, in: Circle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(isFavorite ? "Убрать из избранного" : "Добавить в избранное")
    }
}

/// Круглая плашка с номером линии или маршрута.
struct LineBadge: View {
    let text: String
    let background: Color
    let foreground: Color
    var size: CGFloat = 36

    var body: some View {
        Text(text)
            .font(.system(size: text.count > 2 ? size * 0.36 : size * 0.42, weight: .bold))
            .minimumScaleFactor(0.6)
            .lineLimit(1)
            .foregroundStyle(foreground)
            .frame(width: size, height: size)
            .background(background, in: Circle())
            .accessibilityLabel("Линия или маршрут \(text)")
    }
}

/// Маленькая информационная «пилюля».
@MainActor
struct InfoPill: View {
    let title: String
    @Environment(\.sputnikTheme) private var theme

    var body: some View {
        Text(title)
            .font(SputnikTypography.labelMedium.font)
            .foregroundStyle(theme.colors.onSecondaryContainer)
            .padding(.horizontal, 10)
            .padding(.vertical, 5)
            .background(theme.colors.secondaryContainer, in: Capsule())
    }
}

// =============================================================================
// Вкладка «Карта»
// =============================================================================

/// Экран карты: Canvas-схема города, машины в пути и карточки мест с избранным.
@MainActor
struct MapTabView: View {
    @ObservedObject var state: AppState
    @Environment(\.sputnikTheme) private var theme
    @State private var favoritesOnly = false

    private var cityMap: MapData { state.data.map }

    private var visiblePlaces: [Place] {
        guard favoritesOnly else { return cityMap.places }
        return cityMap.places.filter { state.favoritePlaces.contains($0.id) }
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 18) {
                ScreenHeader(
                    title: "Карта",
                    subtitle: "Москва · офлайн-схема \(Int(cityMap.width))×\(Int(cityMap.height))",
                    onSettings: { state.isSettingsPresented = true }
                )
                mapCard
                liveRow
                placesSection
            }
            .padding(.horizontal, 16)
            .padding(.bottom, 28)
        }
        .background(theme.colors.surface.ignoresSafeArea())
    }

    // MARK: Карта

    private var mapCard: some View {
        CityMapCanvas(
            map: cityMap,
            places: cityMap.places,
            vehicles: state.vehicles,
            favoritePlaceIds: state.favoritePlaces,
            theme: theme
        )
        .aspectRatio(CGFloat(cityMap.width / cityMap.height), contentMode: .fit)
        .clipShape(RoundedRectangle(cornerRadius: SputnikShape.large.cornerRadius, style: .continuous))
        .overlay {
            RoundedRectangle(cornerRadius: SputnikShape.large.cornerRadius, style: .continuous)
                .strokeBorder(theme.colors.outlineVariant.opacity(0.6), lineWidth: 1)
        }
        .overlay(alignment: .topLeading) {
            HStack(spacing: 6) {
                Circle()
                    .fill(Color(hex: "#2E9B62"))
                    .frame(width: 8, height: 8)
                Text("Онлайн · \(LiveFeed.formatClock(state.minuteOfDay))")
                    .font(SputnikTypography.labelMedium.font)
                    .monospacedDigit()
                    .foregroundStyle(theme.colors.onSurface)
                Text("\(state.vehicles.count) машин")
                    .font(SputnikTypography.labelMedium.font)
                    .foregroundStyle(theme.colors.onSurfaceVariant)
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 8)
            .background(theme.colors.surfaceContainerLowest.opacity(0.92), in: Capsule())
            .padding(12)
        }
        .overlay(alignment: .bottomTrailing) {
            mapLegend
                .padding(12)
        }
    }

    private var mapLegend: some View {
        HStack(spacing: 8) {
            legendDot(color: theme.colors.secondary, title: "Парк")
            legendDot(color: theme.colors.primary, title: "Вода")
            legendDot(color: Color(hex: "#E42320"), title: "Метро")
            legendDot(color: Color(hex: "#E4572E"), title: "Места")
        }
        .padding(.horizontal, 10)
        .padding(.vertical, 6)
        .background(theme.colors.surfaceContainerLowest.opacity(0.92), in: Capsule())
    }

    private func legendDot(color: Color, title: String) -> some View {
        HStack(spacing: 4) {
            Circle()
                .fill(color)
                .frame(width: 7, height: 7)
            Text(title)
                .font(SputnikTypography.labelSmall.font)
                .foregroundStyle(theme.colors.onSurfaceVariant)
        }
    }

    // MARK: Машины в пути

    private var liveRow: some View {
        VStack(alignment: .leading, spacing: 10) {
            SectionTitle(
                title: "Сейчас в пути",
                trailing: "\(state.vehicles.count) машин · \(LiveFeed.formatClock(state.minuteOfDay))"
            )
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 10) {
                    ForEach(state.vehicles) { vehicle in
                        VehicleChip(vehicle: vehicle)
                    }
                }
                .padding(.vertical, 2)
            }
        }
    }

    // MARK: Места

    private var placesSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            SectionTitle(title: "Места", trailing: "\(visiblePlaces.count) из \(cityMap.places.count)")
            HStack(spacing: 8) {
                FilterChip(title: "Все", selected: !favoritesOnly) {
                    favoritesOnly = false
                }
                FilterChip(title: "Избранное", systemImage: "heart.fill", selected: favoritesOnly) {
                    favoritesOnly = true
                }
                Spacer(minLength: 8)
                Text("\(state.favoritePlaces.count) в избранном")
                    .font(SputnikTypography.labelMedium.font)
                    .foregroundStyle(theme.colors.onSurfaceVariant)
            }

            if visiblePlaces.isEmpty {
                SputnikCard(padding: 14) {
                    Text("Пока нет избранных мест. Отметьте место сердечком в списке «Все», и оно появится здесь и на карте (с кольцом-маркером).")
                        .font(SputnikTypography.bodyMedium.font)
                        .foregroundStyle(theme.colors.onSurfaceVariant)
                        .fixedSize(horizontal: false, vertical: true)
                }
            } else {
                ScrollView(.horizontal, showsIndicators: false) {
                    LazyHStack(spacing: 12) {
                        ForEach(visiblePlaces) { place in
                            PlaceCard(
                                place: place,
                                isFavorite: state.favoritePlaces.contains(place.id),
                                onToggleFavorite: { state.toggleFavoritePlace(place.id) }
                            )
                        }
                    }
                    .padding(.vertical, 2)
                }
            }
        }
    }
}

/// Компактная карточка машины в ленте «Сейчас в пути».
@MainActor
struct VehicleChip: View {
    let vehicle: LiveVehicle
    @Environment(\.sputnikTheme) private var theme

    var body: some View {
        HStack(spacing: 10) {
            LineBadge(text: vehicle.routeNumber, background: vehicle.tint, foreground: vehicle.onTint, size: 30)
            VStack(alignment: .leading, spacing: 2) {
                Text("→ \(vehicle.nextStopName)")
                    .font(SputnikTypography.labelLarge.font)
                    .foregroundStyle(theme.colors.onSurface)
                    .lineLimit(1)
                Text("\(vehicle.etaNextStopMinutes) мин · \(vehicle.speedKmh) км/ч · \(vehicle.occupancyPercent)% салон")
                    .font(SputnikTypography.labelSmall.font)
                    .monospacedDigit()
                    .foregroundStyle(theme.colors.onSurfaceVariant)
                    .lineLimit(1)
            }
        }
        .padding(.horizontal, 10)
        .padding(.vertical, 8)
        .background(
            theme.colors.surfaceContainerLow,
            in: RoundedRectangle(cornerRadius: SputnikShape.medium.cornerRadius, style: .continuous)
        )
    }
}

/// Карточка места в горизонтальной ленте.
@MainActor
struct PlaceCard: View {
    let place: Place
    let isFavorite: Bool
    let onToggleFavorite: () -> Void
    @Environment(\.sputnikTheme) private var theme

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack(alignment: .top) {
                Image(systemName: place.category.symbolName)
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundStyle(place.category.tint)
                    .frame(width: 34, height: 34)
                    .background(place.category.tint.opacity(0.16), in: Circle())
                Spacer(minLength: 4)
                FavoriteButton(isFavorite: isFavorite, action: onToggleFavorite)
            }
            Text(place.name)
                .font(SputnikTypography.titleMedium.emphasizedFont)
                .foregroundStyle(theme.colors.onSurface)
                .lineLimit(2)
                .multilineTextAlignment(.leading)
                .fixedSize(horizontal: false, vertical: true)
            Text("\(place.category.title) · ★ \(ratingText)")
                .font(SputnikTypography.labelMedium.font)
                .foregroundStyle(theme.colors.onSurfaceVariant)
                .lineLimit(1)
            Text(place.address)
                .font(SputnikTypography.bodySmall.font)
                .foregroundStyle(theme.colors.onSurfaceVariant)
                .lineLimit(2)
                .multilineTextAlignment(.leading)
            Spacer(minLength: 0)
            Text("Открыто до \(place.openUntil)")
                .font(SputnikTypography.labelSmall.emphasizedFont)
                .foregroundStyle(theme.colors.primary)
        }
        .padding(14)
        .frame(width: 236, height: 190, alignment: .topLeading)
        .background(
            theme.colors.surfaceContainerLow,
            in: RoundedRectangle(cornerRadius: SputnikShape.large.cornerRadius, style: .continuous)
        )
        .overlay {
            RoundedRectangle(cornerRadius: SputnikShape.large.cornerRadius, style: .continuous)
                .strokeBorder(theme.colors.outlineVariant.opacity(0.45), lineWidth: 1)
        }
    }

    private var ratingText: String {
        String(format: "%.1f", place.rating)
    }
}

// =============================================================================
// Вкладка «Маршрут» (заглушка навигатора)
// =============================================================================

/// Оценка одного способа передвижения в заглушке навигатора.
private struct RouteEstimate: Sendable {
    let title: String
    let symbol: String
    let minutes: Int
    let detail: String
}

/// Заглушка навигатора: выбор точки назначения и демо-оценка по прямой.
///
/// Полный перенос `NavigatorScreen.kt` (маршруты по дорогам, шаги, сопровождение) — следующий этап.
@MainActor
struct RouteTabView: View {
    @ObservedObject var state: AppState
    @Environment(\.sputnikTheme) private var theme
    @State private var destinationId = ""

    private var cityMap: MapData { state.data.map }

    /// Стартовая точка демо-маршрута — Красная площадь (id из `map-data.json`).
    private var origin: Place {
        cityMap.place(id: "red-square") ?? cityMap.places[0]
    }

    private var destination: Place {
        cityMap.place(id: destinationId)
            ?? cityMap.places.first { $0.id != origin.id }
            ?? origin
    }

    private var chipsPlaces: [Place] {
        let favorites = cityMap.places.filter { state.favoritePlaces.contains($0.id) }
        let others = cityMap.places.filter { !state.favoritePlaces.contains($0.id) }
        return Array((favorites + others).prefix(12))
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 18) {
                ScreenHeader(
                    title: "Маршрут",
                    subtitle: "Демо-оценка поездки по схеме города",
                    onSettings: { state.isSettingsPresented = true }
                )
                destinationPicker
                routeMap
                estimatesCard
                noticeCard
            }
            .padding(.horizontal, 16)
            .padding(.bottom, 28)
        }
        .background(theme.colors.surface.ignoresSafeArea())
    }

    private var destinationPicker: some View {
        VStack(alignment: .leading, spacing: 10) {
            SectionTitle(title: "Куда поедем", trailing: "От: \(origin.name)")
            Text("Выберите точку назначения — избранные места идут первыми. Старт фиксирован: \(origin.name).")
                .font(SputnikTypography.bodySmall.font)
                .foregroundStyle(theme.colors.onSurfaceVariant)
                .fixedSize(horizontal: false, vertical: true)
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(chipsPlaces) { place in
                        FilterChip(
                            title: place.name,
                            systemImage: state.favoritePlaces.contains(place.id) ? "heart.fill" : nil,
                            selected: place.id == destination.id
                        ) {
                            destinationId = place.id
                        }
                    }
                }
                .padding(.vertical, 2)
            }
        }
    }

    private var routeMap: some View {
        CityMapCanvas(
            map: cityMap,
            places: cityMap.places,
            vehicles: state.vehicles,
            favoritePlaceIds: state.favoritePlaces,
            theme: theme,
            route: [
                MapPoint(x: origin.x, y: origin.y),
                MapPoint(x: destination.x, y: destination.y),
            ]
        )
        .aspectRatio(CGFloat(cityMap.width / cityMap.height), contentMode: .fit)
        .clipShape(RoundedRectangle(cornerRadius: SputnikShape.large.cornerRadius, style: .continuous))
        .overlay {
            RoundedRectangle(cornerRadius: SputnikShape.large.cornerRadius, style: .continuous)
                .strokeBorder(theme.colors.outlineVariant.opacity(0.6), lineWidth: 1)
        }
    }

    private var estimatesCard: some View {
        SputnikCard {
            VStack(alignment: .leading, spacing: 14) {
                HStack(alignment: .firstTextBaseline, spacing: 8) {
                    Text("\(origin.name) → \(destination.name)")
                        .font(SputnikTypography.titleMedium.emphasizedFont)
                        .foregroundStyle(theme.colors.onSurface)
                        .fixedSize(horizontal: false, vertical: true)
                    Spacer(minLength: 8)
                    Text(String(format: "%.1f км", directDistanceKm))
                        .font(SputnikTypography.labelLarge.emphasizedFont)
                        .monospacedDigit()
                        .foregroundStyle(theme.colors.primary)
                }
                ForEach(estimates, id: \.title) { estimate in
                    HStack(spacing: 12) {
                        Image(systemName: estimate.symbol)
                            .font(.system(size: 15, weight: .semibold))
                            .foregroundStyle(theme.colors.onSecondaryContainer)
                            .frame(width: 38, height: 38)
                            .background(theme.colors.secondaryContainer, in: Circle())
                        VStack(alignment: .leading, spacing: 2) {
                            Text(estimate.title)
                                .font(SputnikTypography.titleSmall.emphasizedFont)
                                .foregroundStyle(theme.colors.onSurface)
                            Text(estimate.detail)
                                .font(SputnikTypography.bodySmall.font)
                                .foregroundStyle(theme.colors.onSurfaceVariant)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                        Spacer(minLength: 8)
                        Text("≈ \(estimate.minutes) мин")
                            .font(SputnikTypography.titleMedium.emphasizedFont)
                            .monospacedDigit()
                            .foregroundStyle(theme.colors.onSurface)
                    }
                }
            }
        }
    }

    private var noticeCard: some View {
        SputnikCard(padding: 14) {
            HStack(alignment: .top, spacing: 10) {
                Image(systemName: "info.circle.fill")
                    .foregroundStyle(theme.colors.primary)
                Text("Заглушка навигатора: расстояние и время считаются по прямой (14 м на единицу схемы), без учёта дорог и пробок. Полный перенос NavigatorScreen.kt — построение маршрута, шаги, варианты «Авто / Транспорт / Пешком» и сопровождение — впереди.")
                    .font(SputnikTypography.bodySmall.font)
                    .foregroundStyle(theme.colors.onSurfaceVariant)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
    }

    // MARK: Оценка

    private var directDistanceKm: Double {
        let dx = destination.x - origin.x
        let dy = destination.y - origin.y
        return hypot(dx, dy) * MapData.metersPerUnit / 1000.0
    }

    private var estimates: [RouteEstimate] {
        let km = directDistanceKm
        let car = max(3, Int((km / 28.0 * 60.0).rounded()))
        let transit = max(5, Int((km / 22.0 * 60.0).rounded()) + 6)
        let walk = max(4, Int((km / 4.8 * 60.0).rounded()))
        return [
            RouteEstimate(title: "Авто", symbol: "car.fill", minutes: car, detail: "Оценка по прямой, ≈ 28 км/ч"),
            RouteEstimate(title: "Общественный транспорт", symbol: "bus.fill", minutes: transit, detail: "Оценка по прямой, ≈ 22 км/ч + 6 мин ожидания"),
            RouteEstimate(title: "Пешком", symbol: "figure.walk", minutes: walk, detail: "Оценка по прямой, ≈ 4,8 км/ч"),
        ]
    }
}

// =============================================================================
// Вкладка «Транспорт»
// =============================================================================

/// Наземный транспорт: фильтр по видам, онлайн-табло остановки из `LiveFeed` и список маршрутов.
@MainActor
struct TransitTabView: View {
    @ObservedObject var state: AppState
    @Environment(\.sputnikTheme) private var theme
    @State private var selectedStopId = ""
    @State private var modeFilter: TransitMode? = nil

    private var transit: TransitData { state.data.transit }

    private var selectedStop: TransitStop? {
        transit.stop(id: selectedStopId) ?? transit.stops.first
    }

    private var filteredStops: [TransitStop] {
        stops(for: modeFilter)
    }

    private var filteredRoutes: [TransitRoute] {
        guard let modeFilter = modeFilter else { return transit.routes }
        return transit.routes.filter { $0.mode == modeFilter }
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 18) {
                ScreenHeader(
                    title: "Транспорт",
                    subtitle: "\(transit.routes.count) маршрутов · \(transit.stops.count) остановок · онлайн-табло",
                    onSettings: { state.isSettingsPresented = true }
                )
                modeChips
                stopsSection
                arrivalBoard
                routesSection
            }
            .padding(.horizontal, 16)
            .padding(.bottom, 28)
        }
        .background(theme.colors.surface.ignoresSafeArea())
    }

    private func stops(for mode: TransitMode?) -> [TransitStop] {
        guard let mode = mode else { return transit.stops }
        return transit.stops.filter { $0.modes.contains(mode) }
    }

    private func selectMode(_ mode: TransitMode?) {
        modeFilter = mode
        let candidates = stops(for: mode)
        if let current = selectedStop, candidates.contains(where: { $0.id == current.id }) {
            return
        }
        selectedStopId = candidates.first?.id ?? ""
    }

    // MARK: Фильтр по видам транспорта

    private var modeChips: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                FilterChip(title: "Все виды", selected: modeFilter == nil) {
                    selectMode(nil)
                }
                ForEach(transit.availableModes) { mode in
                    FilterChip(title: mode.title, selected: modeFilter == mode) {
                        selectMode(mode)
                    }
                }
            }
            .padding(.vertical, 2)
        }
    }

    // MARK: Остановки

    private var stopsSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            SectionTitle(title: "Остановки", trailing: "\(filteredStops.count) шт.")
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(filteredStops) { stop in
                        FilterChip(title: stop.name, selected: selectedStop?.id == stop.id) {
                            selectedStopId = stop.id
                        }
                    }
                }
                .padding(.vertical, 2)
            }
        }
    }

    // MARK: Онлайн-табло

    @ViewBuilder
    private var arrivalBoard: some View {
        if let stop = selectedStop {
            let arrivals = state.arrivals(forStop: stop.id, limit: 8)
            SputnikCard {
                VStack(alignment: .leading, spacing: 12) {
                    HStack(alignment: .top, spacing: 10) {
                        VStack(alignment: .leading, spacing: 3) {
                            Text(stop.name)
                                .font(SputnikTypography.titleLarge.emphasizedFont)
                                .foregroundStyle(theme.colors.onSurface)
                            Text("\(stop.district) · \(stop.modes.map(\.title).joined(separator: ", "))")
                                .font(SputnikTypography.bodySmall.font)
                                .foregroundStyle(theme.colors.onSurfaceVariant)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                        Spacer(minLength: 8)
                        HStack(spacing: 5) {
                            Circle()
                                .fill(Color(hex: "#2E9B62"))
                                .frame(width: 7, height: 7)
                            Text(LiveFeed.formatClock(state.minuteOfDay))
                                .font(SputnikTypography.labelLarge.emphasizedFont)
                                .monospacedDigit()
                                .foregroundStyle(theme.colors.onSurface)
                        }
                        .padding(.horizontal, 10)
                        .padding(.vertical, 6)
                        .background(theme.colors.surfaceContainerHigh, in: Capsule())
                    }

                    if arrivals.isEmpty {
                        Text("Через эту остановку не проходят маршруты из справочника. Выберите другую остановку или вид транспорта.")
                            .font(SputnikTypography.bodyMedium.font)
                            .foregroundStyle(theme.colors.onSurfaceVariant)
                            .fixedSize(horizontal: false, vertical: true)
                    } else {
                        ForEach(arrivals) { arrival in
                            ArrivalRow(arrival: arrival)
                            if arrival.id != arrivals.last?.id {
                                Divider()
                                    .overlay(theme.colors.outlineVariant.opacity(0.4))
                            }
                        }
                    }
                }
            }
        }
    }

    // MARK: Маршруты

    private var routesSection: some View {
        VStack(alignment: .leading, spacing: 12) {
            SectionTitle(title: "Маршруты", trailing: "\(filteredRoutes.count) шт.")
            ForEach(filteredRoutes) { route in
                RouteCard(
                    route: route,
                    vehicles: state.vehicles(forRoute: route.id),
                    isFavorite: state.favoriteRoutes.contains(route.id),
                    onToggleFavorite: { state.toggleFavoriteRoute(route.id) }
                )
            }
        }
    }
}

/// Строка табло прибытий: плашка маршрута, направление, ETA, время и следующие рейсы.
@MainActor
struct ArrivalRow: View {
    let arrival: StopArrival
    @Environment(\.sputnikTheme) private var theme

    var body: some View {
        HStack(alignment: .center, spacing: 12) {
            LineBadge(text: arrival.routeNumber, background: arrival.tint, foreground: arrival.onTint, size: 40)
            VStack(alignment: .leading, spacing: 2) {
                Text(arrival.routeName)
                    .font(SputnikTypography.titleSmall.emphasizedFont)
                    .foregroundStyle(theme.colors.onSurface)
                    .lineLimit(2)
                    .multilineTextAlignment(.leading)
                Text("→ \(arrival.destination)")
                    .font(SputnikTypography.bodySmall.font)
                    .foregroundStyle(theme.colors.onSurfaceVariant)
                    .lineLimit(1)
                Text("следующие: \(arrival.followingTimes.joined(separator: ", "))")
                    .font(SputnikTypography.labelSmall.font)
                    .monospacedDigit()
                    .foregroundStyle(theme.colors.onSurfaceVariant)
                    .lineLimit(1)
            }
            Spacer(minLength: 8)
            VStack(alignment: .trailing, spacing: 2) {
                Text(etaText)
                    .font(SputnikTypography.titleMedium.emphasizedFont)
                    .monospacedDigit()
                    .foregroundStyle(arrival.etaMinutes <= 1 ? theme.colors.primary : theme.colors.onSurface)
                    .lineLimit(1)
                Text(arrival.clockTime)
                    .font(SputnikTypography.labelMedium.font)
                    .monospacedDigit()
                    .foregroundStyle(theme.colors.onSurfaceVariant)
            }
        }
        .padding(.vertical, 2)
    }

    private var etaText: String {
        switch arrival.etaMinutes {
        case 0: return "На остановке"
        case 1: return "Через 1 мин"
        default: return "Через \(arrival.etaMinutes) мин"
        }
    }
}

/// Карточка маршрута наземного транспорта.
@MainActor
struct RouteCard: View {
    let route: TransitRoute
    let vehicles: [LiveVehicle]
    let isFavorite: Bool
    let onToggleFavorite: () -> Void
    @Environment(\.sputnikTheme) private var theme

    var body: some View {
        SputnikCard(padding: 14) {
            VStack(alignment: .leading, spacing: 10) {
                HStack(alignment: .center, spacing: 12) {
                    LineBadge(text: route.number, background: route.tint, foreground: route.onTint, size: 42)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(route.name)
                            .font(SputnikTypography.titleMedium.emphasizedFont)
                            .foregroundStyle(theme.colors.onSurface)
                            .fixedSize(horizontal: false, vertical: true)
                        Text("\(route.mode.title) · интервал \(route.intervalMinutes) мин · \(route.fare) ₽")
                            .font(SputnikTypography.bodySmall.font)
                            .foregroundStyle(theme.colors.onSurfaceVariant)
                    }
                    Spacer(minLength: 4)
                    FavoriteButton(isFavorite: isFavorite, action: onToggleFavorite)
                }

                HStack(spacing: 6) {
                    Image(systemName: "clock")
                    Text("\(route.firstDeparture)–\(route.lastDeparture)")
                        .monospacedDigit()
                    if route.isNight {
                        Text("ночной")
                            .font(SputnikTypography.labelSmall.emphasizedFont)
                            .foregroundStyle(theme.colors.onTertiaryContainer)
                            .padding(.horizontal, 8)
                            .padding(.vertical, 3)
                            .background(theme.colors.tertiaryContainer, in: Capsule())
                    }
                    Spacer(minLength: 0)
                }
                .font(SputnikTypography.labelMedium.font)
                .foregroundStyle(theme.colors.onSurfaceVariant)

                HStack(alignment: .top, spacing: 6) {
                    Image(systemName: "dot.radiowaves.left.and.right")
                        .foregroundStyle(theme.colors.primary)
                    Text(vehiclesSummary)
                        .font(SputnikTypography.labelMedium.font)
                        .foregroundStyle(theme.colors.onSurfaceVariant)
                        .fixedSize(horizontal: false, vertical: true)
                }
                Text(scheduleSummary)
                    .font(SputnikTypography.labelSmall.font)
                    .foregroundStyle(theme.colors.onSurfaceVariant)
            }
        }
    }

    private var vehiclesSummary: String {
        guard let first = vehicles.first else {
            return "Сейчас на линии нет машин"
        }
        return "На линии: \(vehicles.count) · ближайшая до «\(first.nextStopName)» — \(first.etaNextStopMinutes) мин"
    }

    /// Расписание как в Android `scheduleForRoute`: выходные интервалы больше на 2 и 4 минуты.
    private var scheduleSummary: String {
        let base = route.intervalMinutes
        return "Будни: каждые \(base) мин · Сб: \(base + 2) мин · Вс: \(base + 4) мин"
    }
}

// =============================================================================
// Вкладка «Метро»
// =============================================================================

/// Разделы вкладки «Метро». Объявлен на верхнем уровне, чтобы не наследовать
/// `@MainActor`-изоляцию `MetroTabView` (иначе `Identifiable` конфликтует с актором).
private enum MetroSegment: String, CaseIterable, Hashable, Sendable, Identifiable {
    case lines
    case stations

    var id: String { rawValue }

    var title: String {
        switch self {
        case .lines: return "Линии"
        case .stations: return "Станции"
        }
    }
}

/// Метро: раскрывающиеся карточки линий и поиск по станциям.
/// Canvas-схема метро (`MetroMap.kt`) — следующий этап переноса.
@MainActor
struct MetroTabView: View {
    @ObservedObject var state: AppState
    @Environment(\.sputnikTheme) private var theme
    @State private var segment: MetroSegment = .lines
    @State private var expandedLineId: String? = nil
    @State private var query = ""

    private var metro: MetroData { state.data.metro }

    private var linesById: [String: MetroLine] {
        Dictionary(metro.lines.map { ($0.id, $0) }, uniquingKeysWith: { first, _ in first })
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 18) {
                ScreenHeader(
                    title: "Метро",
                    subtitle: "\(metro.lines.count) линий · \(metro.totalStationCount) станций · \(metro.interchangeNames.count) пересадочных узлов",
                    onSettings: { state.isSettingsPresented = true }
                )
                Picker("Раздел", selection: $segment) {
                    ForEach(MetroSegment.allCases) { item in
                        Text(item.title).tag(item)
                    }
                }
                .pickerStyle(.segmented)

                switch segment {
                case .lines:
                    linesSection
                case .stations:
                    stationsSection
                }
            }
            .padding(.horizontal, 16)
            .padding(.bottom, 28)
        }
        .background(theme.colors.surface.ignoresSafeArea())
    }

    // MARK: Линии

    @ViewBuilder
    private var linesSection: some View {
        VStack(alignment: .leading, spacing: 12) {
            SectionTitle(title: "Линии", trailing: "Нажмите, чтобы раскрыть станции")
            ForEach(metro.lines) { line in
                MetroLineCard(
                    line: line,
                    summary: metro.summary(forLine: line.id),
                    linesById: linesById,
                    isExpanded: expandedLineId == line.id,
                    onToggle: {
                        withAnimation(.spring(response: 0.45, dampingFraction: 0.82)) {
                            expandedLineId = expandedLineId == line.id ? nil : line.id
                        }
                    }
                )
            }
        }
        interchangeCard
    }

    private var interchangeCard: some View {
        SputnikCard {
            VStack(alignment: .leading, spacing: 10) {
                Text("Пересадочные узлы")
                    .font(SputnikTypography.titleMedium.emphasizedFont)
                    .foregroundStyle(theme.colors.onSurface)
                ForEach(Array(metro.interchangeNames.indices), id: \.self) { index in
                    HStack(alignment: .top, spacing: 8) {
                        Circle()
                            .fill(theme.colors.primary)
                            .frame(width: 5, height: 5)
                            .padding(.top, 6)
                        Text(metro.interchangeNames[index])
                            .font(SputnikTypography.bodySmall.font)
                            .foregroundStyle(theme.colors.onSurfaceVariant)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                }
            }
        }
    }

    // MARK: Станции

    private var allStationsSorted: [MetroStation] {
        metro.lines
            .flatMap(\.stations)
            .sorted { $0.name.localizedCaseInsensitiveCompare($1.name) == .orderedAscending }
    }

    private var filteredStations: [MetroStation] {
        let needle = normalize(query)
        guard !needle.isEmpty else { return allStationsSorted }
        return allStationsSorted.filter { station in
            if normalize(station.name).contains(needle) || normalize(station.district).contains(needle) {
                return true
            }
            return station.lines.contains { lineId in
                guard let line = linesById[lineId] else { return false }
                return normalize(line.name).contains(needle) || line.number.lowercased() == needle
            }
        }
    }

    private func normalize(_ value: String) -> String {
        value.trimmingCharacters(in: .whitespacesAndNewlines)
            .lowercased()
            .replacingOccurrences(of: "ё", with: "е")
    }

    private var stationsSection: some View {
        VStack(alignment: .leading, spacing: 12) {
            searchField
            SectionTitle(title: "Станции", trailing: "\(filteredStations.count) из \(metro.totalStationCount)")
            if filteredStations.isEmpty {
                SputnikCard(padding: 14) {
                    Text("Ничего не нашлось. Попробуйте название станции, район или линию.")
                        .font(SputnikTypography.bodyMedium.font)
                        .foregroundStyle(theme.colors.onSurfaceVariant)
                }
            } else {
                LazyVStack(alignment: .leading, spacing: 0) {
                    ForEach(filteredStations) { station in
                        MetroStationRow(station: station, linesById: linesById, showsDistrict: true)
                            .padding(.vertical, 9)
                        Divider()
                            .overlay(theme.colors.outlineVariant.opacity(0.35))
                    }
                }
                .padding(.horizontal, 14)
                .padding(.vertical, 6)
                .background(
                    theme.colors.surfaceContainerLow,
                    in: RoundedRectangle(cornerRadius: SputnikShape.large.cornerRadius, style: .continuous)
                )
            }
        }
    }

    private var searchField: some View {
        HStack(spacing: 8) {
            Image(systemName: "magnifyingglass")
                .foregroundStyle(theme.colors.onSurfaceVariant)
            TextField("Поиск станции, района или линии", text: $query)
                .font(SputnikTypography.bodyLarge.font)
                .foregroundStyle(theme.colors.onSurface)
                .autocorrectionDisabled()
                .textInputAutocapitalization(.never)
            if !query.isEmpty {
                Button {
                    query = ""
                } label: {
                    Image(systemName: "xmark.circle.fill")
                        .foregroundStyle(theme.colors.onSurfaceVariant)
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Очистить поиск")
            }
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 12)
        .background(
            theme.colors.surfaceContainerHigh,
            in: RoundedRectangle(cornerRadius: SputnikShape.medium.cornerRadius, style: .continuous)
        )
    }
}

/// Карточка линии метро с раскрывающимся списком станций.
@MainActor
struct MetroLineCard: View {
    let line: MetroLine
    let summary: MetroLineSummary?
    let linesById: [String: MetroLine]
    let isExpanded: Bool
    let onToggle: () -> Void
    @Environment(\.sputnikTheme) private var theme

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Button(action: onToggle) {
                HStack(alignment: .center, spacing: 12) {
                    LineBadge(text: line.number, background: line.tint, foreground: line.onTint, size: 42)
                    VStack(alignment: .leading, spacing: 3) {
                        Text(line.name)
                            .font(SputnikTypography.titleMedium.emphasizedFont)
                            .foregroundStyle(theme.colors.onSurface)
                            .multilineTextAlignment(.leading)
                            .fixedSize(horizontal: false, vertical: true)
                        Text(subtitle)
                            .font(SputnikTypography.bodySmall.font)
                            .foregroundStyle(theme.colors.onSurfaceVariant)
                            .multilineTextAlignment(.leading)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    Spacer(minLength: 6)
                    Image(systemName: "chevron.down")
                        .font(.system(size: 13, weight: .bold))
                        .foregroundStyle(theme.colors.onSurfaceVariant)
                        .rotationEffect(.degrees(isExpanded ? 180 : 0))
                }
                .contentShape(Rectangle())
                .padding(14)
            }
            .buttonStyle(.plain)
            .accessibilityLabel("\(line.name), \(line.stations.count) станций")
            .accessibilityHint(isExpanded ? "Свернуть список станций" : "Раскрыть список станций")

            if isExpanded {
                VStack(alignment: .leading, spacing: 10) {
                    Text(line.description)
                        .font(SputnikTypography.bodyMedium.font)
                        .foregroundStyle(theme.colors.onSurfaceVariant)
                        .fixedSize(horizontal: false, vertical: true)
                    Divider()
                        .overlay(theme.colors.outlineVariant.opacity(0.5))
                    ForEach(line.stations) { station in
                        MetroStationRow(station: station, linesById: linesById, leadingLineId: line.id)
                    }
                }
                .padding(.horizontal, 14)
                .padding(.bottom, 14)
            }
        }
        .background(
            theme.colors.surfaceContainerLow,
            in: RoundedRectangle(cornerRadius: SputnikShape.large.cornerRadius, style: .continuous)
        )
        .overlay {
            RoundedRectangle(cornerRadius: SputnikShape.large.cornerRadius, style: .continuous)
                .strokeBorder(
                    isExpanded ? line.tint.opacity(0.7) : theme.colors.outlineVariant.opacity(0.4),
                    lineWidth: isExpanded ? 1.5 : 1
                )
        }
    }

    private var subtitle: String {
        var parts: [String] = ["\(line.stations.count) станций"]
        if let summary = summary {
            parts.append("поезда \(summary.firstTrain)–\(summary.lastTrain)")
            parts.append("интервал ~\(summary.intervalSeconds) с")
        }
        if line.isCircle {
            parts.append("кольцевая")
        }
        return parts.joined(separator: " · ")
    }
}

/// Строка станции: название, признак пересадки, район (по желанию) и плашки линий.
@MainActor
struct MetroStationRow: View {
    let station: MetroStation
    let linesById: [String: MetroLine]
    var leadingLineId: String? = nil
    var showsDistrict: Bool = false
    @Environment(\.sputnikTheme) private var theme

    var body: some View {
        HStack(alignment: .top, spacing: 10) {
            if let leadingLineId = leadingLineId, let line = linesById[leadingLineId] {
                Circle()
                    .fill(line.tint)
                    .frame(width: 9, height: 9)
                    .padding(.top, 4)
            }
            VStack(alignment: .leading, spacing: 2) {
                HStack(spacing: 6) {
                    Text(station.name)
                        .font(SputnikTypography.bodyMedium.font)
                        .foregroundStyle(theme.colors.onSurface)
                        .fixedSize(horizontal: false, vertical: true)
                    if station.isInterchange {
                        Image(systemName: "arrow.left.arrow.right")
                            .font(.system(size: 10, weight: .bold))
                            .foregroundStyle(theme.colors.primary)
                            .accessibilityLabel("Пересадка")
                    }
                }
                if showsDistrict && !station.district.isEmpty {
                    Text(station.district)
                        .font(SputnikTypography.labelSmall.font)
                        .foregroundStyle(theme.colors.onSurfaceVariant)
                }
            }
            Spacer(minLength: 6)
            HStack(spacing: 4) {
                ForEach(station.lines, id: \.self) { lineId in
                    if let line = linesById[lineId] {
                        LineBadge(text: line.number, background: line.tint, foreground: line.onTint, size: 22)
                    }
                }
            }
        }
    }
}
