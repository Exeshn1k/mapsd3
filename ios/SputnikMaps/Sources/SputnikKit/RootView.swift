import Foundation
import SwiftUI

/// Корневое представление приложения: `TabView` из четырёх вкладок, тема через environment
/// и лист настроек оформления.
///
/// Использование в приложении:
/// ```swift
/// @main
/// struct SputnikMapsApp: App {
///     var body: some Scene {
///         WindowGroup { RootView() }
///     }
/// }
/// ```
@MainActor
public struct RootView: View {
    @StateObject private var state: AppState
    @Environment(\.colorScheme) private var systemColorScheme

    /// - Parameter state: готовое состояние (для тестов и превью); по умолчанию создаётся `AppState()`.
    public init(state: AppState? = nil) {
        _state = StateObject(wrappedValue: state ?? AppState())
    }

    public var body: some View {
        let theme = state.resolvedTheme(systemIsDark: systemColorScheme == .dark)

        TabView(selection: $state.selectedTab) {
            MapTabView(state: state)
                .tabItem {
                    Label(AppTab.map.title, systemImage: AppTab.map.systemImage)
                }
                .tag(AppTab.map)

            RouteTabView(state: state)
                .tabItem {
                    Label(AppTab.route.title, systemImage: AppTab.route.systemImage)
                }
                .tag(AppTab.route)

            TransitTabView(state: state)
                .tabItem {
                    Label(AppTab.transit.title, systemImage: AppTab.transit.systemImage)
                }
                .tag(AppTab.transit)

            MetroTabView(state: state)
                .tabItem {
                    Label(AppTab.metro.title, systemImage: AppTab.metro.systemImage)
                }
                .tag(AppTab.metro)
        }
        .tint(state.dynamicColor ? Color.accentColor : theme.colors.primary)
        .toolbarBackground(theme.colors.surfaceContainer, for: .tabBar)
        .toolbarBackground(.visible, for: .tabBar)
        .environment(\.sputnikTheme, theme)
        .preferredColorScheme(state.themeMode.preferredColorScheme)
        .sheet(isPresented: $state.isSettingsPresented) {
            SettingsSheet(state: state)
                .environment(\.sputnikTheme, theme)
                .preferredColorScheme(state.themeMode.preferredColorScheme)
        }
        .onAppear {
            state.startLiveFeed()
        }
        .onDisappear {
            state.stopLiveFeed()
        }
    }
}

// MARK: - Настройки оформления

/// Лист настроек: выбор темы, режима, контраста и системного акцента.
/// Аналог Android `SettingsSheet.kt` (пока без стилей карты и переключателей слоёв).
@MainActor
struct SettingsSheet: View {
    @ObservedObject var state: AppState
    @Environment(\.sputnikTheme) private var theme

    private let themeColumns = [
        GridItem(.flexible(), spacing: 10),
        GridItem(.flexible(), spacing: 10),
    ]

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 22) {
                    ThemeHeroCard(theme: theme)
                    themeSection
                    modeSection
                    contrastSection
                    dynamicColorSection
                    aboutSection
                }
                .padding(.horizontal, 20)
                .padding(.top, 8)
                .padding(.bottom, 32)
            }
            .background(theme.colors.surface.ignoresSafeArea())
            .navigationTitle("Оформление")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button("Готово") {
                        state.isSettingsPresented = false
                    }
                    .font(SputnikTypography.labelLarge.emphasizedFont)
                    .foregroundStyle(theme.colors.primary)
                }
            }
        }
        .presentationDetents([.large])
        .presentationDragIndicator(.visible)
    }

    // MARK: Секции

    private var themeSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            sectionTitle("Цветовая тема", trailing: "\(ThemeId.allCases.count) тем")
            LazyVGrid(columns: themeColumns, spacing: 10) {
                ForEach(ThemeId.allCases) { id in
                    ThemePresetCard(
                        preset: state.themeCatalog.preset(for: id),
                        preview: state.previewTheme(for: id, isDark: theme.isDark),
                        selected: state.themeId == id
                    ) {
                        state.themeId = id
                    }
                }
            }
        }
    }

    private var modeSection: some View {
        VStack(alignment: .leading, spacing: 8) {
            sectionTitle("Режим", trailing: state.themeMode.title)
            Picker("Режим", selection: $state.themeMode) {
                ForEach(ThemeMode.allCases) { mode in
                    Text(mode.title).tag(mode)
                }
            }
            .pickerStyle(.segmented)
        }
    }

    private var contrastSection: some View {
        VStack(alignment: .leading, spacing: 8) {
            sectionTitle("Контраст", trailing: state.contrast.title)
            Picker("Контраст", selection: $state.contrast) {
                ForEach(ContrastLevel.allCases) { level in
                    Text(level.title).tag(level)
                }
            }
            .pickerStyle(.segmented)
            Text("\(state.contrast.hint). Контраст пересчитывает все цветовые роли темы.")
                .font(SputnikTypography.bodySmall.font)
                .foregroundStyle(theme.colors.onSurfaceVariant)
                .fixedSize(horizontal: false, vertical: true)
        }
    }

    private var dynamicColorSection: some View {
        SputnikCard(padding: 14) {
            Toggle(isOn: $state.dynamicColor) {
                VStack(alignment: .leading, spacing: 4) {
                    Text("Системный акцент")
                        .font(SputnikTypography.titleSmall.emphasizedFont)
                        .foregroundStyle(theme.colors.onSurface)
                    Text("Аналог Material You на iOS: tint элементов управления берётся из системного акцента, а цветовые роли темы остаются из DesignTokens.json.")
                        .font(SputnikTypography.bodySmall.font)
                        .foregroundStyle(theme.colors.onSurfaceVariant)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            .tint(theme.colors.primary)
        }
    }

    private var aboutSection: some View {
        SputnikCard(padding: 16) {
            VStack(alignment: .leading, spacing: 12) {
                HStack(spacing: 12) {
                    ZStack {
                        Circle()
                            .fill(theme.colors.primaryContainer)
                            .frame(width: 46, height: 46)
                        Image(systemName: "location.fill")
                            .font(.system(size: 18, weight: .bold))
                            .foregroundStyle(theme.colors.onPrimaryContainer)
                    }
                    VStack(alignment: .leading, spacing: 2) {
                        Text("Спутник · 1.0.0")
                            .font(SputnikTypography.titleMedium.emphasizedFont)
                            .foregroundStyle(theme.colors.onSurface)
                        Text("iOS-заготовка · офлайн-карта, навигатор, расписания и метро")
                            .font(SputnikTypography.bodySmall.font)
                            .foregroundStyle(theme.colors.onSurfaceVariant)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                }

                HStack(spacing: 8) {
                    InfoPill(title: "M3 Expressive")
                    InfoPill(title: "Offline-first")
                }

                Text(dataSummary)
                    .font(SputnikTypography.bodySmall.font)
                    .foregroundStyle(theme.colors.onSurfaceVariant)
                    .fixedSize(horizontal: false, vertical: true)

                Button {
                    state.resetAppearance()
                } label: {
                    Label("Сбросить оформление", systemImage: "arrow.counterclockwise")
                        .font(SputnikTypography.labelLarge.emphasizedFont)
                }
                .buttonStyle(.bordered)
                .tint(theme.colors.primary)
            }
        }
    }

    private var dataSummary: String {
        let metro = state.data.metro
        let transit = state.data.transit
        let map = state.data.map
        return "В комплекте: \(metro.lines.count) линий и \(metro.totalStationCount) станций метро, "
            + "\(transit.stops.count) остановок и \(transit.routes.count) маршрутов, "
            + "\(map.places.count) мест и \(map.roads.count) дорог."
    }

    private func sectionTitle(_ title: String, trailing: String? = nil) -> some View {
        HStack(alignment: .firstTextBaseline) {
            Text(title)
                .font(SputnikTypography.titleMedium.emphasizedFont)
                .foregroundStyle(theme.colors.onSurface)
            Spacer(minLength: 8)
            if let trailing = trailing {
                Text(trailing)
                    .font(SputnikTypography.labelMedium.font)
                    .foregroundStyle(theme.colors.onSurfaceVariant)
            }
        }
    }
}

/// Карточка-«герой» текущей темы: имя, слоган, seed и мини-превью.
@MainActor
struct ThemeHeroCard: View {
    let theme: ResolvedTheme

    var body: some View {
        ZStack(alignment: .topTrailing) {
            RoundedRectangle(cornerRadius: SputnikShape.large.cornerRadius, style: .continuous)
                .fill(
                    LinearGradient(
                        colors: [theme.colors.primaryContainer, theme.colors.surfaceContainerHigh],
                        startPoint: .topLeading,
                        endPoint: .bottomTrailing
                    )
                )

            Circle()
                .fill(theme.colors.primary.opacity(0.18))
                .frame(width: 150, height: 150)
                .offset(x: 42, y: -52)

            Circle()
                .fill(theme.colors.tertiary.opacity(0.16))
                .frame(width: 84, height: 84)
                .offset(x: -70, y: 70)

            VStack(alignment: .leading, spacing: 6) {
                Text("\(theme.preset.name) · \(theme.contrast.title.lowercased())")
                    .font(SputnikTypography.labelMedium.emphasizedFont)
                    .foregroundStyle(theme.colors.onPrimaryContainer.opacity(0.85))
                Text(theme.preset.tagline)
                    .font(SputnikTypography.headlineSmall.emphasizedFont)
                    .foregroundStyle(theme.colors.onPrimaryContainer)
                    .fixedSize(horizontal: false, vertical: true)
                HStack(spacing: 8) {
                    Circle()
                        .fill(Color(hex: theme.preset.seed))
                        .frame(width: 12, height: 12)
                        .overlay {
                            Circle().strokeBorder(theme.colors.onPrimaryContainer.opacity(0.35), lineWidth: 1)
                        }
                    Text("seed \(theme.preset.seed) · \(theme.isDark ? "тёмная" : "светлая") схема")
                        .font(SputnikTypography.labelSmall.font)
                        .foregroundStyle(theme.colors.onPrimaryContainer.opacity(0.85))
                }
            }
            .padding(20)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottomLeading)
        }
        .frame(height: 140)
        .clipShape(RoundedRectangle(cornerRadius: SputnikShape.large.cornerRadius, style: .continuous))
    }
}

/// Карточка темы в сетке выбора: превью из четырёх ролей, название, слоган и seed.
@MainActor
struct ThemePresetCard: View {
    let preset: ThemePreset
    let preview: ResolvedTheme
    let selected: Bool
    let onSelect: () -> Void
    @Environment(\.sputnikTheme) private var theme

    var body: some View {
        Button(action: onSelect) {
            VStack(alignment: .leading, spacing: 10) {
                HStack(spacing: 4) {
                    swatch(preview.colors.primary)
                    swatch(preview.colors.secondary)
                    swatch(preview.colors.tertiary)
                    swatch(preview.colors.primaryContainer)
                }
                VStack(alignment: .leading, spacing: 2) {
                    Text(preset.name)
                        .font(SputnikTypography.titleSmall.emphasizedFont)
                        .foregroundStyle(theme.colors.onSurface)
                    Text(preset.tagline)
                        .font(SputnikTypography.labelSmall.font)
                        .foregroundStyle(theme.colors.onSurfaceVariant)
                        .lineLimit(2, reservesSpace: true)
                        .multilineTextAlignment(.leading)
                }
                HStack(spacing: 6) {
                    Circle()
                        .fill(Color(hex: preset.seed))
                        .frame(width: 10, height: 10)
                    Text(preset.seed)
                        .font(SputnikTypography.labelSmall.font)
                        .foregroundStyle(theme.colors.onSurfaceVariant)
                    Spacer(minLength: 0)
                    if selected {
                        Image(systemName: "checkmark.circle.fill")
                            .font(.system(size: 16, weight: .semibold))
                            .foregroundStyle(theme.colors.primary)
                    }
                }
            }
            .padding(12)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(
                selected ? theme.colors.primaryContainer.opacity(0.55) : theme.colors.surfaceContainerLow,
                in: RoundedRectangle(cornerRadius: SputnikShape.medium.cornerRadius, style: .continuous)
            )
            .overlay {
                RoundedRectangle(cornerRadius: SputnikShape.medium.cornerRadius, style: .continuous)
                    .strokeBorder(
                        selected ? theme.colors.primary : theme.colors.outlineVariant.opacity(0.45),
                        lineWidth: selected ? 2 : 1
                    )
            }
        }
        .buttonStyle(.plain)
        .accessibilityLabel("Тема \(preset.name)")
        .accessibilityAddTraits(selected ? .isSelected : [])
    }

    private func swatch(_ color: Color) -> some View {
        Capsule()
            .fill(color)
            .frame(maxWidth: .infinity)
            .frame(height: 10)
    }
}
