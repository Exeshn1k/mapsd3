// swift-tools-version: 5.9
// MapsD3 — iOS-заготовка приложения «mapsd3» (карты Москвы, транспорт, метро, M3 Expressive-темы).
//
// Пакет не требует внешних зависимостей. Ресурсы (DesignTokens.json, metro.json, transit.json,
// map-data.json) лежат внутри таргета MapsD3Kit, потому что SwiftPM разрешает ресурсы только
// внутри каталога таргета. Канонические файлы — в ios/Resources; синхронизация:
//   node ios/scripts/sync-resources.mjs

import PackageDescription

let package = Package(
    name: "MapsD3",
    platforms: [
        .iOS(.v17),
    ],
    products: [
        // Библиотека с моделями, живым фидом, темами и SwiftUI-каркасом.
        .library(name: "MapsD3Kit", targets: ["MapsD3Kit"]),
        // Демо-приложение, чтобы открыть Package.swift в Xcode и сразу запустить каркас.
        .executable(name: "MapsD3App", targets: ["MapsD3App"]),
    ],
    targets: [
        .target(
            name: "MapsD3Kit",
            resources: [
                .copy("Resources"),
            ]
        ),
        .executableTarget(
            name: "MapsD3App",
            dependencies: ["MapsD3Kit"]
        ),
        .testTarget(
            name: "MapsD3KitTests",
            dependencies: ["MapsD3Kit"]
        ),
    ]
)
