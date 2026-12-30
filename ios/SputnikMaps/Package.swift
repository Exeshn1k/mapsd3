// swift-tools-version: 5.9
// SputnikMaps — iOS-заготовка приложения «Спутник» (карты Москвы, транспорт, метро, M3 Expressive-темы).
//
// Пакет не требует внешних зависимостей. Ресурсы (DesignTokens.json, metro.json, transit.json,
// map-data.json) лежат внутри таргета SputnikKit, потому что SwiftPM разрешает ресурсы только
// внутри каталога таргета. Канонические файлы — в ios/Resources; синхронизация:
//   node ios/scripts/sync-resources.mjs

import PackageDescription

let package = Package(
    name: "SputnikMaps",
    platforms: [
        .iOS(.v17),
    ],
    products: [
        // Библиотека с моделями, живым фидом, темами и SwiftUI-каркасом.
        .library(name: "SputnikKit", targets: ["SputnikKit"]),
        // Демо-приложение, чтобы открыть Package.swift в Xcode и сразу запустить каркас.
        .executable(name: "SputnikMapsApp", targets: ["SputnikMapsApp"]),
    ],
    targets: [
        .target(
            name: "SputnikKit",
            resources: [
                .copy("Resources"),
            ]
        ),
        .executableTarget(
            name: "SputnikMapsApp",
            dependencies: ["SputnikKit"]
        ),
        .testTarget(
            name: "SputnikKitTests",
            dependencies: ["SputnikKit"]
        ),
    ]
)
